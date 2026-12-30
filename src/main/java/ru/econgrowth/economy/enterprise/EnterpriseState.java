package ru.econgrowth.economy.enterprise;

import java.util.Objects;
import java.util.UUID;

/**
 * Persistent, chunk-independent lifecycle state for one virtual enterprise.
 * This class owns no Minecraft entity, inventory or UI object.
 */
public final class EnterpriseState {
    private final UUID id;
    private final UUID ownerId;
    private final String definitionId;
    private int level;
    private long cycleDurationTicks;
    private int outputMultiplierBasisPoints;
    private Status status;
    private StopReason stopReason;
    private long nextCycleTick;
    private Upgrade upgrade;

    public EnterpriseState(
            UUID id, UUID ownerId, String definitionId, int level,
            long cycleDurationTicks, int outputMultiplierBasisPoints, long currentServerTick) {
        this.id = Objects.requireNonNull(id, "id");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.definitionId = requireIdentifier(definitionId);
        if (level < 1 || cycleDurationTicks <= 0 || outputMultiplierBasisPoints < 10_000
                || currentServerTick < 0) {
            throw new IllegalArgumentException("Invalid enterprise initial state");
        }
        this.level = level;
        this.cycleDurationTicks = cycleDurationTicks;
        this.outputMultiplierBasisPoints = outputMultiplierBasisPoints;
        this.status = Status.STOPPED;
        this.stopReason = StopReason.DISABLED;
        this.nextCycleTick = -1;
    }

    public UUID id() { return id; }
    public UUID ownerId() { return ownerId; }
    public String definitionId() { return definitionId; }
    public int level() { return level; }
    public long cycleDurationTicks() { return cycleDurationTicks; }
    public int outputMultiplierBasisPoints() { return outputMultiplierBasisPoints; }
    public Status status() { return status; }
    public StopReason stopReason() { return stopReason; }
    public long nextCycleTick() { return nextCycleTick; }
    public boolean hasUpgradeInProgress() { return upgrade != null; }

    public boolean isCycleDue(long serverTick) {
        return status == Status.RUNNING && serverTick >= nextCycleTick;
    }

    /**
     * Starts/resumes production only when every prerequisite is currently met.
     * A fresh full cycle is scheduled; missed time is never replayed.
     */
    public ResumeResult resume(
            long serverTick,
            boolean funded,
            boolean inputsAvailable,
            boolean outputCapacityAvailable) {
        if (serverTick < 0) {
            throw new IllegalArgumentException("Invalid production schedule");
        }
        if (upgrade != null) {
            return ResumeResult.UPGRADE_IN_PROGRESS;
        }
        if (!funded) {
            stop(StopReason.INSUFFICIENT_FUNDS);
            return ResumeResult.INSUFFICIENT_FUNDS;
        }
        if (!inputsAvailable) {
            stop(StopReason.MISSING_INPUTS);
            return ResumeResult.MISSING_INPUTS;
        }
        if (!outputCapacityAvailable) {
            stop(StopReason.OUTPUT_FULL);
            return ResumeResult.OUTPUT_FULL;
        }
        if (status == Status.RUNNING) {
            return ResumeResult.ALREADY_RUNNING;
        }
        nextCycleTick = Math.addExact(serverTick, cycleDurationTicks);
        status = Status.RUNNING;
        stopReason = null;
        return ResumeResult.RESUMED;
    }

    /** Stops immediately and discards any pending cycle deadline. */
    public void stop(StopReason reason) {
        if (upgrade != null) {
            return;
        }
        status = Status.STOPPED;
        stopReason = Objects.requireNonNull(reason, "reason");
        nextCycleTick = -1;
    }

    /**
     * Called only after the production transaction has committed successfully.
     * The next deadline is based on the actual completion tick, not an old
     * deadline, so downtime never creates a catch-up production burst.
     */
    public void onCycleCommitted(long completionServerTick) {
        if (status != Status.RUNNING || upgrade != null) {
            throw new IllegalStateException("Enterprise is not producing");
        }
        if (completionServerTick < 0) {
            throw new IllegalArgumentException("Invalid production completion time");
        }
        if (completionServerTick < nextCycleTick) {
            throw new IllegalArgumentException("Production cycle cannot complete before its scheduled deadline");
        }
        nextCycleTick = Math.addExact(completionServerTick, cycleDurationTicks);
    }

    public boolean canBeginUpgrade(EnterpriseUpgradePlan plan) {
        Objects.requireNonNull(plan, "plan");
        return upgrade == null && status != Status.UPGRADING
                && plan.targetLevel() == level + 1;
    }

    /**
     * Applies the lifecycle transition after an external atomic payment
     * transaction has successfully consumed money and real resource stacks.
     */
    public void beginUpgrade(EnterpriseUpgradePlan plan, long serverTick) {
        Objects.requireNonNull(plan, "plan");
        if (!canBeginUpgrade(plan)) {
            throw new IllegalStateException("Enterprise cannot begin this upgrade");
        }
        long completesAt = plan.completionTick(serverTick);
        upgrade = new Upgrade(plan, completesAt);
        status = Status.UPGRADING;
        stopReason = null;
        nextCycleTick = -1;
    }

    /** Completes modernization once server game time reaches its deadline. */
    public boolean completeUpgradeIfDue(long serverTick) {
        if (upgrade == null || serverTick < upgrade.completesAtServerTick()) {
            return false;
        }
        level = upgrade.plan().targetLevel();
        cycleDurationTicks = upgrade.plan().nextCycleDurationTicks();
        outputMultiplierBasisPoints = upgrade.plan().outputMultiplierBasisPoints();
        upgrade = null;
        status = Status.STOPPED;
        stopReason = StopReason.WAITING_FOR_RESUME;
        nextCycleTick = -1;
        return true;
    }

    public Upgrade upgrade() {
        return upgrade;
    }

    public Snapshot snapshot() {
        return new Snapshot(id, ownerId, definitionId, level, cycleDurationTicks,
                outputMultiplierBasisPoints, status, stopReason, nextCycleTick, upgrade);
    }

    public static EnterpriseState fromSnapshot(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        EnterpriseState state = new EnterpriseState(
                snapshot.id(), snapshot.ownerId(), snapshot.definitionId(), snapshot.level(),
                snapshot.cycleDurationTicks(), snapshot.outputMultiplierBasisPoints(), 0);
        state.status = Objects.requireNonNull(snapshot.status(), "status");
        state.stopReason = snapshot.stopReason();
        state.nextCycleTick = snapshot.nextCycleTick();
        state.upgrade = snapshot.upgrade();
        state.validateRestoredState();
        return state;
    }

    private void validateRestoredState() {
        if (status == Status.RUNNING) {
            if (nextCycleTick < 0 || stopReason != null || upgrade != null) {
                throw new IllegalArgumentException("Invalid running enterprise snapshot");
            }
        } else if (status == Status.UPGRADING) {
            if (upgrade == null || nextCycleTick != -1 || stopReason != null
                    || upgrade.plan().targetLevel() != level + 1) {
                throw new IllegalArgumentException("Invalid upgrading enterprise snapshot");
            }
        } else if (nextCycleTick != -1 || upgrade != null || stopReason == null) {
            throw new IllegalArgumentException("Invalid stopped enterprise snapshot");
        }
    }

    private static String requireIdentifier(String value) {
        Objects.requireNonNull(value, "definitionId");
        if (value.isBlank() || !value.contains(":") || value.length() > 256) {
            throw new IllegalArgumentException("Enterprise definition must be a namespaced identifier");
        }
        return value;
    }

    public enum Status { RUNNING, STOPPED, UPGRADING }

    public enum StopReason {
        DISABLED,
        INSUFFICIENT_FUNDS,
        MISSING_INPUTS,
        OUTPUT_FULL,
        WAITING_FOR_RESUME
    }

    public enum ResumeResult {
        RESUMED,
        ALREADY_RUNNING,
        UPGRADE_IN_PROGRESS,
        INSUFFICIENT_FUNDS,
        MISSING_INPUTS,
        OUTPUT_FULL
    }

    public record Upgrade(EnterpriseUpgradePlan plan, long completesAtServerTick) {
        public Upgrade {
            Objects.requireNonNull(plan, "plan");
            if (completesAtServerTick < 0) {
                throw new IllegalArgumentException("Upgrade completion tick cannot be negative");
            }
        }
    }

    public record Snapshot(
            UUID id,
            UUID ownerId,
            String definitionId,
            int level,
            long cycleDurationTicks,
            int outputMultiplierBasisPoints,
            Status status,
            StopReason stopReason,
            long nextCycleTick,
            Upgrade upgrade) {
    }
}

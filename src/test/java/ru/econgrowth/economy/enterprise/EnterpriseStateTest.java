package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseStateTest {
    private static EnterpriseState enterprise() {
        return new EnterpriseState(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),
                "econgrowth:small_farm", 1, 200, 10_000, 0);
    }

    private static EnterpriseUpgradePlan upgrade() {
        return new EnterpriseUpgradePlan(
                2, 1_200, 800, 12_500, Money.of(500),
                Map.of("minecraft:iron_ingot", 8L, "minecraft:oak_planks", 32L));
    }

    @Test
    void resumesOnlyWhenFundingInputsAndCapacityAreAvailable() {
        EnterpriseState state = enterprise();

        assertEquals(EnterpriseState.ResumeResult.INSUFFICIENT_FUNDS,
                state.resume(100, false, true, true));
        assertEquals(EnterpriseState.StopReason.INSUFFICIENT_FUNDS, state.stopReason());
        assertEquals(EnterpriseState.ResumeResult.MISSING_INPUTS,
                state.resume(100, true, false, true));
        assertEquals(EnterpriseState.ResumeResult.OUTPUT_FULL,
                state.resume(100, true, true, false));

        assertEquals(EnterpriseState.ResumeResult.RESUMED,
                state.resume(100, true, true, true));
        assertEquals(300, state.nextCycleTick());
        assertTrue(state.isCycleDue(300));
        assertEquals(EnterpriseState.ResumeResult.ALREADY_RUNNING,
                state.resume(150, true, true, true));
    }

    @Test
    void stoppingPreservesLevelAndDoesNotScheduleCatchUp() {
        EnterpriseState state = enterprise();
        state.resume(100, true, true, true);
        state.stop(EnterpriseState.StopReason.INSUFFICIENT_FUNDS);

        assertEquals(EnterpriseState.Status.STOPPED, state.status());
        assertEquals(-1, state.nextCycleTick());
        assertFalse(state.isCycleDue(Long.MAX_VALUE));

        assertEquals(EnterpriseState.ResumeResult.RESUMED,
                state.resume(10_000, true, true, true));
        assertEquals(10_200, state.nextCycleTick());
    }

    @Test
    void nextCycleIsScheduledFromActualCommitTime() {
        EnterpriseState state = enterprise();
        state.resume(0, true, true, true);
        assertTrue(state.isCycleDue(200));
        assertThrows(IllegalArgumentException.class, () -> state.onCycleCommitted(199));

        state.onCycleCommitted(245);
        assertEquals(445, state.nextCycleTick());
        assertFalse(state.isCycleDue(444));
    }

    @Test
    void modernizationPausesProductionAndCompletesOnServerTick() {
        EnterpriseState state = enterprise();
        state.resume(0, true, true, true);
        EnterpriseUpgradePlan plan = upgrade();

        assertTrue(state.canBeginUpgrade(plan));
        state.beginUpgrade(plan, 500);
        assertEquals(EnterpriseState.Status.UPGRADING, state.status());
        assertEquals(-1, state.nextCycleTick());
        assertFalse(state.completeUpgradeIfDue(1_699));
        assertEquals(1, state.level());

        assertTrue(state.completeUpgradeIfDue(1_700));
        assertEquals(2, state.level());
        assertEquals(800, state.cycleDurationTicks());
        assertEquals(12_500, state.outputMultiplierBasisPoints());
        assertEquals(EnterpriseState.Status.STOPPED, state.status());
        assertEquals(EnterpriseState.StopReason.WAITING_FOR_RESUME, state.stopReason());
        assertFalse(state.completeUpgradeIfDue(1_800));
    }

    @Test
    void onlyOneSequentialUpgradeCanRunAtATime() {
        EnterpriseState state = enterprise();
        state.beginUpgrade(upgrade(), 0);

        assertFalse(state.canBeginUpgrade(upgrade()));
        assertThrows(IllegalStateException.class, () -> state.beginUpgrade(upgrade(), 1));
        assertEquals(EnterpriseState.ResumeResult.UPGRADE_IN_PROGRESS,
                state.resume(10_000, true, true, true));
    }

    @Test
    void snapshotRoundTripsRunningAndUpgradeStates() {
        EnterpriseState running = enterprise();
        running.resume(200, true, true, true);
        EnterpriseState restoredRunning = EnterpriseState.fromSnapshot(running.snapshot());
        assertEquals(400, restoredRunning.nextCycleTick());
        assertEquals(EnterpriseState.Status.RUNNING, restoredRunning.status());

        EnterpriseState upgrading = enterprise();
        upgrading.beginUpgrade(upgrade(), 50);
        EnterpriseState restoredUpgrade = EnterpriseState.fromSnapshot(upgrading.snapshot());
        assertEquals(upgrading.snapshot(), restoredUpgrade.snapshot());
    }

    @Test
    void rejectsMalformedDefinitionsAndUpgradeRequirements() {
        assertThrows(IllegalArgumentException.class, () ->
                new EnterpriseState(UUID.randomUUID(), UUID.randomUUID(), "farm", 1, 200, 10_000, 0));
        assertThrows(IllegalArgumentException.class, () ->
                new EnterpriseUpgradePlan(2, 0, 100, 10_000, Money.ZERO, Map.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new EnterpriseUpgradePlan(2, 100, 100, 9_999, Money.ZERO, Map.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new EnterpriseUpgradePlan(2, 100, 100, 10_000, Money.ZERO,
                        Map.of("minecraft:iron_ingot", 0L)));
    }

    @Test
    void upgradeDeadlineRejectsNegativeTimeAndOverflow() {
        EnterpriseUpgradePlan plan = upgrade();
        assertThrows(IllegalArgumentException.class, () -> plan.completionTick(-1));
        assertThrows(ArithmeticException.class, () -> plan.completionTick(Long.MAX_VALUE));
        assertEquals(1_200, plan.completionTick(0));
    }

    @Test
    void upgradeResourceRequirementsAreDefensivelyCopied() {
        Map<String, Long> resources = new java.util.HashMap<>();
        resources.put("minecraft:iron_ingot", 4L);
        EnterpriseUpgradePlan plan = new EnterpriseUpgradePlan(
                2, 100, 100, 10_000, Money.ZERO, resources);
        resources.put("minecraft:iron_ingot", 99L);
        resources.put("minecraft:diamond", 1L);

        assertEquals(Map.of("minecraft:iron_ingot", 4L), plan.resourceCosts());
        assertThrows(UnsupportedOperationException.class,
                () -> plan.resourceCosts().put("minecraft:gold_ingot", 1L));
    }

    @Test
    void upgradeMustAdvanceExactlyOneLevel() {
        EnterpriseState state = enterprise();
        EnterpriseUpgradePlan skippedLevel = new EnterpriseUpgradePlan(
                3, 100, 100, 10_000, Money.ZERO, Map.of());
        assertFalse(state.canBeginUpgrade(skippedLevel));
        assertThrows(IllegalStateException.class, () -> state.beginUpgrade(skippedLevel, 0));
    }

    @Test
    void rejectsInvalidRestoredLifecycleCombinations() {
        EnterpriseState state = enterprise();
        EnterpriseState.Snapshot invalid = new EnterpriseState.Snapshot(
                state.id(), state.ownerId(), state.definitionId(), 1, 200, 10_000,
                EnterpriseState.Status.RUNNING, EnterpriseState.StopReason.DISABLED,
                100, null);
        assertThrows(IllegalArgumentException.class, () -> EnterpriseState.fromSnapshot(invalid));

        EnterpriseState.Snapshot invalidUpgrade = new EnterpriseState.Snapshot(
                state.id(), state.ownerId(), state.definitionId(), 1, 200, 10_000,
                EnterpriseState.Status.UPGRADING, null, -1,
                new EnterpriseState.Upgrade(new EnterpriseUpgradePlan(
                        3, 1_200, 700, 13_000, Money.of(900), Map.of()), 500));
        assertThrows(IllegalArgumentException.class,
                () -> EnterpriseState.fromSnapshot(invalidUpgrade));
    }
}

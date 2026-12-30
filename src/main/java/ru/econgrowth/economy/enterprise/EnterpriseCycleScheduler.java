package ru.econgrowth.economy.enterprise;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * Ephemeral due-time index rebuilt from persistent production, upgrade and recovery deadlines.
 * The world save remains authoritative; stale queue entries are discarded
 * using per-enterprise task deadlines.
 */
public final class EnterpriseCycleScheduler {
    private final PriorityQueue<Task> queue = new PriorityQueue<>(
            Comparator.comparingLong(Task::dueAt)
                    .thenComparingInt(task -> switch (task.type()) {
                        case UPGRADE -> 0;
                        case PRODUCTION -> 1;
                        case RESUME_RETRY -> 2;
                    })
                    .thenComparing(task -> task.enterpriseId().toString()));
    private final Map<Key, Long> currentDeadlines = new HashMap<>();

    public void rebuild(List<EnterpriseState.Snapshot> snapshots) {
        rebuild(snapshots, 0);
    }

    public void rebuild(List<EnterpriseState.Snapshot> snapshots, long worldTime) {
        if (worldTime < 0) throw new IllegalArgumentException("Invalid world time");
        queue.clear();
        currentDeadlines.clear();
        for (EnterpriseState.Snapshot snapshot : snapshots) {
            if (snapshot.status() == EnterpriseState.Status.RUNNING) {
                schedule(snapshot.id(), TaskType.PRODUCTION, snapshot.nextCycleTick());
            } else if (snapshot.status() == EnterpriseState.Status.UPGRADING
                    && snapshot.upgrade() != null) {
                schedule(snapshot.id(), TaskType.UPGRADE, snapshot.upgrade().completesAtServerTick());
            } else if (snapshot.status() == EnterpriseState.Status.STOPPED
                    && snapshot.stopReason() != null
                    && snapshot.stopReason() != EnterpriseState.StopReason.DISABLED) {
                // WAITING_FOR_RESUME is also recoverable: it is used after a
                // completed upgrade and must survive a server restart.
                schedule(snapshot.id(), TaskType.RESUME_RETRY, Math.addExact(worldTime, 200L));
            }
        }
    }

    public void schedule(UUID enterpriseId, TaskType type, long dueAt) {
        if (enterpriseId == null || type == null || dueAt < 0) {
            throw new IllegalArgumentException("Invalid enterprise task");
        }
        Key key = new Key(enterpriseId, type);
        currentDeadlines.put(key, dueAt);
        queue.add(new Task(enterpriseId, type, dueAt));
        compactIfNeeded();
    }

    /**
     * Repeated deferrals leave stale priority-queue nodes behind. Compact
     * occasionally so transient failures cannot grow the queue without bound.
     */
    private void compactIfNeeded() {
        int liveEntries = currentDeadlines.size();
        int maximumQueueEntries = Math.max(64, liveEntries * 3);
        if (queue.size() <= maximumQueueEntries) return;
        queue.clear();
        currentDeadlines.forEach((key, dueAt) ->
                queue.add(new Task(key.enterpriseId(), key.type(), dueAt)));
    }

    /** Delays an unresolved production profile without changing persistent state. */
    public void defer(UUID enterpriseId, TaskType type, long dueAt) {
        schedule(enterpriseId, type, dueAt);
    }

    public List<Task> pollDue(long worldTime, int maximumTasks) {
        if (worldTime < 0 || maximumTasks < 0) {
            throw new IllegalArgumentException("Invalid scheduler bounds");
        }
        List<Task> due = new ArrayList<>(Math.min(maximumTasks, 16));
        while (due.size() < maximumTasks && !queue.isEmpty()
                && queue.peek().dueAt() <= worldTime) {
            Task task = queue.remove();
            Key key = new Key(task.enterpriseId(), task.type());
            Long current = currentDeadlines.get(key);
            if (current == null || current.longValue() != task.dueAt()) {
                continue;
            }
            currentDeadlines.remove(key);
            due.add(task);
        }
        return List.copyOf(due);
    }

    public int queuedTaskCount() {
        return currentDeadlines.size();
    }

    public enum TaskType { PRODUCTION, UPGRADE, RESUME_RETRY }

    public record Task(UUID enterpriseId, TaskType type, long dueAt) { }

    private record Key(UUID enterpriseId, TaskType type) { }
}

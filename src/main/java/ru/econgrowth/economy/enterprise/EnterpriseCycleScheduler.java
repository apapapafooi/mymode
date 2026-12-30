package ru.econgrowth.economy.enterprise;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * Ephemeral due-time index rebuilt from persistent enterprise deadlines.
 * The world save remains authoritative; stale queue entries are discarded
 * using per-enterprise task deadlines.
 */
public final class EnterpriseCycleScheduler {
    private final PriorityQueue<Task> queue = new PriorityQueue<>(
            Comparator.comparingLong(Task::dueAt)
                    .thenComparingInt(task -> task.type() == TaskType.UPGRADE ? 0 : 1)
                    .thenComparing(task -> task.enterpriseId().toString()));
    private final Map<Key, Long> currentDeadlines = new HashMap<>();

    public void rebuild(List<EnterpriseState.Snapshot> snapshots) {
        queue.clear();
        currentDeadlines.clear();
        for (EnterpriseState.Snapshot snapshot : snapshots) {
            if (snapshot.status() == EnterpriseState.Status.RUNNING) {
                schedule(snapshot.id(), TaskType.PRODUCTION, snapshot.nextCycleTick());
            } else if (snapshot.status() == EnterpriseState.Status.UPGRADING
                    && snapshot.upgrade() != null) {
                schedule(snapshot.id(), TaskType.UPGRADE, snapshot.upgrade().completesAtServerTick());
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

    public enum TaskType { PRODUCTION, UPGRADE }

    public record Task(UUID enterpriseId, TaskType type, long dueAt) { }

    private record Key(UUID enterpriseId, TaskType type) { }
}

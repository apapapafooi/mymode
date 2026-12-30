package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseCycleSchedulerTest {
    private static EnterpriseState state(UUID id, long start, long duration) {
        EnterpriseState state = new EnterpriseState(id,
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "econgrowth:test_enterprise", 1, duration, 10_000, start);
        state.resume(start, true, true, true);
        return state;
    }

    @Test
    void rebuildIndexesPersistedProductionUpgradeAndRecoveryDeadlines() {
        UUID runningId = UUID.fromString("00000000-0000-0000-0000-000000000010");
        UUID upgradeId = UUID.fromString("00000000-0000-0000-0000-000000000020");
        EnterpriseState running = state(runningId, 100, 200);
        EnterpriseState upgrading = state(upgradeId, 0, 100);
        upgrading.beginUpgrade(new EnterpriseUpgradePlan(
                2, 200, 80, 11_000,
                ru.econgrowth.economy.money.Money.ZERO, java.util.Map.of()), 100);

        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        scheduler.rebuild(List.of(running.snapshot(), upgrading.snapshot()));

        assertEquals(2, scheduler.queuedTaskCount());
        assertTrue(scheduler.pollDue(299, 10).isEmpty());
        List<EnterpriseCycleScheduler.Task> due = scheduler.pollDue(300, 10);
        assertEquals(2, due.size());
        assertEquals(EnterpriseCycleScheduler.TaskType.UPGRADE, due.get(0).type());
        assertEquals(EnterpriseCycleScheduler.TaskType.PRODUCTION, due.get(1).type());
        assertEquals(0, scheduler.queuedTaskCount());
    }

    @Test
    void taskProcessingIsBoundedAndDeterministic() {
        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID third = UUID.fromString("00000000-0000-0000-0000-000000000003");
        scheduler.schedule(third, EnterpriseCycleScheduler.TaskType.PRODUCTION, 10);
        scheduler.schedule(second, EnterpriseCycleScheduler.TaskType.PRODUCTION, 10);
        scheduler.schedule(first, EnterpriseCycleScheduler.TaskType.PRODUCTION, 10);

        List<EnterpriseCycleScheduler.Task> batch = scheduler.pollDue(10, 2);
        assertEquals(List.of(first, second),
                batch.stream().map(EnterpriseCycleScheduler.Task::enterpriseId).toList());
        assertEquals(1, scheduler.queuedTaskCount());
        assertEquals(third, scheduler.pollDue(10, 2).getFirst().enterpriseId());
    }

    @Test
    void retriesRecoverableStopsIncludingCompletedUpgradesAfterRestart() {
        UUID waitingId = UUID.fromString("00000000-0000-0000-0000-000000000031");
        UUID upgradeWaitingId = UUID.fromString("00000000-0000-0000-0000-000000000033");
        UUID disabledId = UUID.fromString("00000000-0000-0000-0000-000000000032");
        EnterpriseState waiting = state(waitingId, 0, 100);
        waiting.stop(EnterpriseState.StopReason.MISSING_INPUTS);
        EnterpriseState upgradeWaiting = state(upgradeWaitingId, 0, 100);
        upgradeWaiting.stop(EnterpriseState.StopReason.WAITING_FOR_RESUME);
        EnterpriseState disabled = state(disabledId, 0, 100);
        disabled.stop(EnterpriseState.StopReason.DISABLED);

        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        scheduler.rebuild(List.of(waiting.snapshot(), upgradeWaiting.snapshot(), disabled.snapshot()), 1_000);

        assertEquals(2, scheduler.queuedTaskCount());
        assertTrue(scheduler.pollDue(1_199, 10).isEmpty());
        List<EnterpriseCycleScheduler.Task> retries = scheduler.pollDue(1_200, 10);
        assertEquals(List.of(waitingId, upgradeWaitingId),
                retries.stream().map(EnterpriseCycleScheduler.Task::enterpriseId).toList());
        assertTrue(retries.stream().allMatch(task ->
                task.type() == EnterpriseCycleScheduler.TaskType.RESUME_RETRY));
    }

    @Test
    void processingOtherEnterpriseTasksDoesNotDiscardPendingRecoveryRetries() {
        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        UUID waiting = UUID.fromString("00000000-0000-0000-0000-000000000041");
        UUID running = UUID.fromString("00000000-0000-0000-0000-000000000042");
        scheduler.schedule(waiting, EnterpriseCycleScheduler.TaskType.RESUME_RETRY, 200);
        scheduler.schedule(running, EnterpriseCycleScheduler.TaskType.PRODUCTION, 100);

        assertEquals(running, scheduler.pollDue(100, 1).getFirst().enterpriseId());
        assertEquals(1, scheduler.queuedTaskCount());
        assertEquals(waiting, scheduler.pollDue(200, 1).getFirst().enterpriseId());
    }

    @Test
    void repeatedDeferralsKeepOnlyTheLatestDeadlineExecutable() {
        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000098");
        scheduler.schedule(id, EnterpriseCycleScheduler.TaskType.PRODUCTION, 1);
        for (int i = 2; i < 500; i++) {
            scheduler.defer(id, EnterpriseCycleScheduler.TaskType.PRODUCTION, i);
        }
        assertEquals(1, scheduler.queuedTaskCount());
        assertTrue(scheduler.pollDue(498, 10).isEmpty());
        assertEquals(499, scheduler.pollDue(499, 10).getFirst().dueAt());
        assertEquals(0, scheduler.queuedTaskCount());
    }

    @Test
    void reschedulingMakesOldQueueEntriesStale() {
        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000099");
        scheduler.schedule(id, EnterpriseCycleScheduler.TaskType.PRODUCTION, 100);
        scheduler.schedule(id, EnterpriseCycleScheduler.TaskType.PRODUCTION, 200);

        assertTrue(scheduler.pollDue(100, 10).isEmpty());
        assertEquals(1, scheduler.queuedTaskCount());
        assertEquals(200, scheduler.pollDue(200, 10).getFirst().dueAt());
    }


    @Test
    void rebuildDropsTransientQueueEntriesAndRebasesRecoveryOnCurrentWorldTime() {
        UUID staleId = UUID.fromString("00000000-0000-0000-0000-000000000051");
        UUID stoppedId = UUID.fromString("00000000-0000-0000-0000-000000000052");
        EnterpriseState stopped = state(stoppedId, 0, 100);
        stopped.stop(EnterpriseState.StopReason.MISSING_INPUTS);

        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        scheduler.schedule(staleId, EnterpriseCycleScheduler.TaskType.PRODUCTION, 10);
        scheduler.rebuild(List.of(stopped.snapshot()), 9_000);

        assertEquals(1, scheduler.queuedTaskCount());
        assertTrue(scheduler.pollDue(9_199, 10).isEmpty());
        List<EnterpriseCycleScheduler.Task> due = scheduler.pollDue(9_200, 10);
        assertEquals(1, due.size());
        assertEquals(stoppedId, due.getFirst().enterpriseId());
        assertEquals(EnterpriseCycleScheduler.TaskType.RESUME_RETRY, due.getFirst().type());
    }

    @Test
    void zeroTaskBudgetDoesNotConsumeAlreadyDueWork() {
        EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000053");
        scheduler.schedule(id, EnterpriseCycleScheduler.TaskType.PRODUCTION, 10);

        assertTrue(scheduler.pollDue(10, 0).isEmpty());
        assertEquals(1, scheduler.queuedTaskCount());
        assertEquals(id, scheduler.pollDue(10, 1).getFirst().enterpriseId());
    }

}

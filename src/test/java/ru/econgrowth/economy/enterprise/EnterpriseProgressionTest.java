package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseProgressionTest {
    @Test
    void emptyEnterpriseStartsAtFirstMilestones() {
        var overview = EnterpriseProgression.evaluate(EnterpriseBusinessStats.EMPTY);
        assertEquals(0, overview.mastery());
        assertEquals(10, overview.production().target());
        assertEquals(128, overview.sales().target());
        assertEquals(10_000, overview.profit().target());
    }

    @Test
    void completedMilestonesAdvanceToNextTargets() {
        var stats = new EnterpriseBusinessStats(50, 2_000, 0, 0, 1_024,
                200_000, 0);
        var overview = EnterpriseProgression.evaluate(stats);
        assertEquals(2, overview.production().completed());
        assertEquals(200, overview.production().target());
        assertEquals(2, overview.sales().completed());
        assertEquals(8_192, overview.sales().target());
        assertEquals(2, overview.profit().completed());
        assertEquals(1_000_000, overview.profit().target());
        assertEquals(6, overview.mastery());
    }

    @Test
    void negativeBusinessResultDoesNotCreateProfitProgress() {
        var stats = EnterpriseBusinessStats.EMPTY.recordProduction(10, 50_000);
        var overview = EnterpriseProgression.evaluate(stats);
        assertEquals(0, overview.profit().current());
        assertEquals(0, overview.profit().completed());
        assertEquals(0, overview.profit().percent());
    }

    @Test
    void completedTracksRemainAtMaximumAndReportFullProgress() {
        var stats = new EnterpriseBusinessStats(1_000, 0, 0, 0,
                65_536, 10_000_000, 0);
        var overview = EnterpriseProgression.evaluate(stats);
        assertEquals(4, overview.production().completed());
        assertEquals(100, overview.production().percent());
        assertEquals(4, overview.sales().completed());
        assertEquals(100, overview.sales().percent());
        assertEquals(4, overview.profit().completed());
        assertEquals(100, overview.profit().percent());
    }
}

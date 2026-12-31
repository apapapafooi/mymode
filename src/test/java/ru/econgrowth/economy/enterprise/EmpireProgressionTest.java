package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmpireProgressionTest {
    @Test
    void newOwnerStartsAtLevelOne() {
        var overview = EmpireProgression.evaluate(EnterprisePortfolioStats.from(java.util.List.of()));
        assertEquals(1, overview.level());
        assertEquals("Начинающий владелец", overview.title());
        assertEquals(1, overview.expansion().target());
    }

    @Test
    void portfolioMilestonesAdvanceEmpireLevel() {
        var portfolio = new EnterprisePortfolioStats(3, 100, 500, 400,
                10_000, 0, 1_200_000, 0);
        var overview = EmpireProgression.evaluate(portfolio);
        assertEquals(7, overview.level());
        assertEquals(2, overview.expansion().completed());
        assertEquals(2, overview.operations().completed());
        assertEquals(2, overview.turnover().completed());
        assertEquals("Промышленник", overview.title());
    }

    @Test
    void lossesDoNotAdvanceTurnoverTrack() {
        var portfolio = new EnterprisePortfolioStats(2, 20, 10, 10,
                1_000_000, 0, 100, 0);
        var overview = EmpireProgression.evaluate(portfolio);
        assertEquals(0, overview.turnover().completed());
        assertEquals(100_000, overview.turnover().target());
    }

    @Test
    void tracksCapAtTheirFinalMilestone() {
        var portfolio = new EnterprisePortfolioStats(10, 2_000, 0, 0,
                0, 0, 100_000_000, 0);
        var overview = EmpireProgression.evaluate(portfolio);
        assertEquals(13, overview.level());
        assertEquals(100, overview.turnover().percent());
        assertEquals(4, overview.expansion().completed());
    }
}

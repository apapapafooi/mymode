package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseBusinessStatsTest {
    @Test
    void accumulatesProductionProcurementAndSalesIntoNetResult() {
        EnterpriseBusinessStats stats = EnterpriseBusinessStats.EMPTY
                .recordProduction(12, 900)
                .recordProcurement(300)
                .recordSale(8, 2_000, 80)
                .recordSale(2, 500, 20);

        assertEquals(1, stats.completedCycles());
        assertEquals(12, stats.producedItems());
        assertEquals(10, stats.soldItems());
        assertEquals(900, stats.productionCostUnits());
        assertEquals(300, stats.procurementCostUnits());
        assertEquals(2_500, stats.grossSalesUnits());
        assertEquals(100, stats.commissionUnits());
        assertEquals(1_200, stats.netResultUnits());
    }

    @Test
    void netResultCanBeNegativeWhenEnterpriseIsNotProfitableYet() {
        EnterpriseBusinessStats stats = EnterpriseBusinessStats.EMPTY
                .recordProduction(2, 1_000)
                .recordProcurement(500)
                .recordSale(1, 200, 8);

        assertEquals(-1_308, stats.netResultUnits());
    }

    @Test
    void calculatesAverageResultAndNetMarginForBusinessDecisions() {
        EnterpriseBusinessStats profitable = EnterpriseBusinessStats.EMPTY
                .recordProduction(12, 900)
                .recordProcurement(300)
                .recordSale(10, 2_500, 100);

        assertEquals(1_200, profitable.averageNetResultPerCycleUnits());
        assertEquals(5_000, profitable.netMarginBasisPoints());

        EnterpriseBusinessStats lossMaking = EnterpriseBusinessStats.EMPTY
                .recordProduction(2, 1_000)
                .recordProcurement(500)
                .recordSale(1, 200, 8);
        assertEquals(-1_308, lossMaking.averageNetResultPerCycleUnits());
        assertTrue(lossMaking.netMarginBasisPoints() < 0);
    }

    @Test
    void zeroCyclesAndZeroSalesHaveSafeEfficiencyDefaults() {
        assertEquals(0, EnterpriseBusinessStats.EMPTY.averageNetResultPerCycleUnits());
        assertEquals(0, EnterpriseBusinessStats.EMPTY.netMarginBasisPoints());
    }

    @Test
    void cumulativeCountersSaturateInsteadOfBreakingCommittedGameplay() {
        EnterpriseBusinessStats stats = new EnterpriseBusinessStats(
                Long.MAX_VALUE, Long.MAX_VALUE, 0, 0, 0, 0, 0)
                .recordProduction(1, 0);

        assertEquals(Long.MAX_VALUE, stats.completedCycles());
        assertEquals(Long.MAX_VALUE, stats.producedItems());
    }

    @Test
    void rejectsImpossibleCommissionTotals() {
        assertThrows(IllegalArgumentException.class,
                () -> new EnterpriseBusinessStats(0, 0, 0, 0, 0, 10, 11));
    }
}

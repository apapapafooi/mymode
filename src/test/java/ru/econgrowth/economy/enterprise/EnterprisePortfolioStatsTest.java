package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnterprisePortfolioStatsTest {
    @Test
    void aggregatesOwnedEnterpriseLifetimeResults() {
        var first = EnterpriseBusinessStats.EMPTY.recordProduction(10, 500)
                .recordProcurement(200).recordSale(8, 1_000, 40);
        var second = EnterpriseBusinessStats.EMPTY.recordProduction(20, 700)
                .recordSale(15, 2_000, 100);
        var portfolio = EnterprisePortfolioStats.from(List.of(first, second));

        assertEquals(2, portfolio.enterpriseCount());
        assertEquals(2, portfolio.completedCycles());
        assertEquals(30, portfolio.producedItems());
        assertEquals(23, portfolio.soldItems());
        assertEquals(1_400, portfolio.totalCostsUnits());
        assertEquals(3_000, portfolio.grossSalesUnits());
        assertEquals(140, portfolio.commissionUnits());
        assertEquals(1_460, portfolio.netResultUnits());
    }

    @Test
    void emptyPortfolioHasZeroTotals() {
        var portfolio = EnterprisePortfolioStats.from(List.of());
        assertEquals(0, portfolio.enterpriseCount());
        assertEquals(0, portfolio.netResultUnits());
    }

    @Test
    void aggregateCountersSaturateInsteadOfOverflowing() {
        var huge = new EnterpriseBusinessStats(Long.MAX_VALUE, Long.MAX_VALUE,
                Long.MAX_VALUE, 0, Long.MAX_VALUE, Long.MAX_VALUE, 0);
        var portfolio = EnterprisePortfolioStats.from(List.of(huge, huge));
        assertEquals(Long.MAX_VALUE, portfolio.completedCycles());
        assertEquals(Long.MAX_VALUE, portfolio.producedItems());
        assertEquals(Long.MAX_VALUE, portfolio.totalCostsUnits());
    }

    @Test
    void portfolioCanReportLosses() {
        var loss = EnterpriseBusinessStats.EMPTY.recordProduction(1, 5_000)
                .recordSale(1, 1_000, 40);
        var portfolio = EnterprisePortfolioStats.from(List.of(loss));
        assertEquals(-4_040, portfolio.netResultUnits());
    }
}

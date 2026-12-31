package ru.econgrowth.economy.enterprise;

import java.util.Collection;

/** Aggregate lifetime performance across all enterprises owned by one player. */
public record EnterprisePortfolioStats(
        int enterpriseCount,
        long completedCycles,
        long producedItems,
        long soldItems,
        long productionCostUnits,
        long procurementCostUnits,
        long grossSalesUnits,
        long commissionUnits) {

    public static EnterprisePortfolioStats from(Collection<EnterpriseBusinessStats> enterprises) {
        if (enterprises == null) throw new NullPointerException("enterprises");
        int count = 0;
        long cycles = 0, produced = 0, sold = 0, productionCost = 0;
        long procurementCost = 0, sales = 0, commissions = 0;
        for (EnterpriseBusinessStats stats : enterprises) {
            if (stats == null) continue;
            count = count == Integer.MAX_VALUE ? count : count + 1;
            cycles = add(cycles, stats.completedCycles());
            produced = add(produced, stats.producedItems());
            sold = add(sold, stats.soldItems());
            productionCost = add(productionCost, stats.productionCostUnits());
            procurementCost = add(procurementCost, stats.procurementCostUnits());
            sales = add(sales, stats.grossSalesUnits());
            commissions = add(commissions, stats.commissionUnits());
        }
        return new EnterprisePortfolioStats(count, cycles, produced, sold,
                productionCost, procurementCost, sales, commissions);
    }

    public long totalCostsUnits() {
        return add(productionCostUnits, procurementCostUnits);
    }

    public long netResultUnits() {
        return subtract(subtract(grossSalesUnits, commissionUnits), totalCostsUnits());
    }

    public long netSalesUnits() {
        return subtract(grossSalesUnits, commissionUnits);
    }

    private static long add(long left, long right) {
        try { return Math.addExact(left, right); }
        catch (ArithmeticException ignored) { return Long.MAX_VALUE; }
    }

    private static long subtract(long left, long right) {
        try { return Math.subtractExact(left, right); }
        catch (ArithmeticException ignored) { return Long.MIN_VALUE; }
    }
}

package ru.econgrowth.economy.enterprise;

/**
 * Persistent lifetime performance counters for one enterprise.
 * Monetary totals are stored in the economy's smallest integer unit.
 */
public record EnterpriseBusinessStats(
        long completedCycles,
        long producedItems,
        long productionCostUnits,
        long procurementCostUnits,
        long soldItems,
        long grossSalesUnits,
        long commissionUnits) {

    public static final EnterpriseBusinessStats EMPTY =
            new EnterpriseBusinessStats(0, 0, 0, 0, 0, 0, 0);

    public EnterpriseBusinessStats {
        if (completedCycles < 0 || producedItems < 0 || productionCostUnits < 0
                || procurementCostUnits < 0 || soldItems < 0
                || grossSalesUnits < 0 || commissionUnits < 0
                || commissionUnits > grossSalesUnits) {
            throw new IllegalArgumentException("Invalid enterprise business statistics");
        }
    }

    public EnterpriseBusinessStats recordProduction(long outputItems, long costUnits) {
        if (outputItems < 0 || costUnits < 0) throw new IllegalArgumentException("Negative production totals");
        return new EnterpriseBusinessStats(
                add(completedCycles, 1),
                add(producedItems, outputItems),
                add(productionCostUnits, costUnits),
                procurementCostUnits, soldItems, grossSalesUnits, commissionUnits);
    }

    public EnterpriseBusinessStats recordProcurement(long costUnits) {
        if (costUnits < 0) throw new IllegalArgumentException("Negative procurement cost");
        return new EnterpriseBusinessStats(completedCycles, producedItems, productionCostUnits,
                add(procurementCostUnits, costUnits), soldItems, grossSalesUnits, commissionUnits);
    }

    public EnterpriseBusinessStats recordSale(long quantity, long grossUnits, long feeUnits) {
        if (quantity < 0 || grossUnits < 0 || feeUnits < 0 || feeUnits > grossUnits) {
            throw new IllegalArgumentException("Invalid enterprise sale totals");
        }
        return new EnterpriseBusinessStats(completedCycles, producedItems, productionCostUnits,
                procurementCostUnits, add(soldItems, quantity),
                add(grossSalesUnits, grossUnits),
                add(commissionUnits, feeUnits));
    }

    private static long add(long left, long right) {
        try { return Math.addExact(left, right); }
        catch (ArithmeticException ignored) { return Long.MAX_VALUE; }
    }

    private static long subtract(long left, long right) {
        try { return Math.subtractExact(left, right); }
        catch (ArithmeticException ignored) { return Long.MIN_VALUE; }
    }

    /** Net recorded cash flow; negative values mean recorded costs exceed net sales. */
    public long netResultUnits() {
        return subtract(subtract(grossSalesUnits, commissionUnits), add(productionCostUnits, procurementCostUnits));
    }

    /** Average recorded net cash result per completed production cycle. */
    public long averageNetResultPerCycleUnits() {
        return completedCycles == 0 ? 0 : netResultUnits() / completedCycles;
    }

    /**
     * Net result as basis points of sales after direct-sale commissions.
     * Negative values expose loss-making operations; zero sales has no margin.
     */
    public int netMarginBasisPoints() {
        long netSales = subtract(grossSalesUnits, commissionUnits);
        if (netSales <= 0) return 0;
        java.math.BigInteger margin = java.math.BigInteger.valueOf(netResultUnits())
                .multiply(java.math.BigInteger.valueOf(10_000))
                .divide(java.math.BigInteger.valueOf(netSales));
        if (margin.compareTo(java.math.BigInteger.valueOf(Integer.MAX_VALUE)) > 0) return Integer.MAX_VALUE;
        if (margin.compareTo(java.math.BigInteger.valueOf(Integer.MIN_VALUE)) < 0) return Integer.MIN_VALUE;
        return margin.intValue();
    }
}

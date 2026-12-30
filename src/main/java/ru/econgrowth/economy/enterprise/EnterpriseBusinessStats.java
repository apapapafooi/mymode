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
                Math.addExact(completedCycles, 1),
                Math.addExact(producedItems, outputItems),
                Math.addExact(productionCostUnits, costUnits),
                procurementCostUnits, soldItems, grossSalesUnits, commissionUnits);
    }

    public EnterpriseBusinessStats recordProcurement(long costUnits) {
        if (costUnits < 0) throw new IllegalArgumentException("Negative procurement cost");
        return new EnterpriseBusinessStats(completedCycles, producedItems, productionCostUnits,
                Math.addExact(procurementCostUnits, costUnits), soldItems, grossSalesUnits, commissionUnits);
    }

    public EnterpriseBusinessStats recordSale(long quantity, long grossUnits, long feeUnits) {
        if (quantity < 0 || grossUnits < 0 || feeUnits < 0 || feeUnits > grossUnits) {
            throw new IllegalArgumentException("Invalid enterprise sale totals");
        }
        return new EnterpriseBusinessStats(completedCycles, producedItems, productionCostUnits,
                procurementCostUnits, Math.addExact(soldItems, quantity),
                Math.addExact(grossSalesUnits, grossUnits),
                Math.addExact(commissionUnits, feeUnits));
    }

    /** Net recorded cash flow; negative values mean recorded costs exceed net sales. */
    public long netResultUnits() {
        return Math.subtractExact(Math.subtractExact(grossSalesUnits, commissionUnits),
                Math.addExact(productionCostUnits, procurementCostUnits));
    }
}

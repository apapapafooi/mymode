package ru.econgrowth.economy.enterprise;

/**
 * Owner-controlled guardrails for automatic sales from an enterprise warehouse.
 * The reserve is kept for each supported market good; the per-cycle cap is shared
 * across all goods sold by this enterprise.
 */
public record EnterpriseAutoSaleSettings(
        boolean enabled,
        int reservePerGood,
        int maximumItemsPerCycle) {

    public EnterpriseAutoSaleSettings {
        if (reservePerGood < 0 || reservePerGood > 1_000_000
                || maximumItemsPerCycle <= 0 || maximumItemsPerCycle > 1_000_000) {
            throw new IllegalArgumentException("Invalid automatic sale limits");
        }
    }

    public static EnterpriseAutoSaleSettings disabled() {
        return new EnterpriseAutoSaleSettings(false, 0, 64);
    }
}

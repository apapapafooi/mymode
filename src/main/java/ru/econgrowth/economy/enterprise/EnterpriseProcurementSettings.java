package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/** Persisted owner-controlled guardrails for market procurement and internal logistics. */
public record EnterpriseProcurementSettings(
        boolean enabled, boolean internalSupplyEnabled, Money maximumSpendPerCycle, int targetCycles) {
    public EnterpriseProcurementSettings {
        Objects.requireNonNull(maximumSpendPerCycle, "maximumSpendPerCycle");
        if (maximumSpendPerCycle.units() < 0 || targetCycles < 1 || targetCycles > 4) {
            throw new IllegalArgumentException("Invalid enterprise procurement settings");
        }
    }

    /** Compatibility constructor: previous versions used one switch for both supply paths. */
    public EnterpriseProcurementSettings(boolean enabled, Money maximumSpendPerCycle, int targetCycles) {
        this(enabled, enabled, maximumSpendPerCycle, targetCycles);
    }

    public static EnterpriseProcurementSettings disabled() {
        return new EnterpriseProcurementSettings(false, false, Money.ZERO, 1);
    }
}

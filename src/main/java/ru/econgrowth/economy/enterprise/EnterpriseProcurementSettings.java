package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/** Persisted owner-controlled guardrails for automatic enterprise restocking. */
public record EnterpriseProcurementSettings(boolean enabled, Money maximumSpendPerCycle, int targetCycles) {
    public EnterpriseProcurementSettings {
        Objects.requireNonNull(maximumSpendPerCycle, "maximumSpendPerCycle");
        if (maximumSpendPerCycle.units() < 0 || targetCycles < 1 || targetCycles > 4) {
            throw new IllegalArgumentException("Invalid enterprise procurement settings");
        }
    }

    public static EnterpriseProcurementSettings disabled() {
        return new EnterpriseProcurementSettings(false, Money.ZERO, 1);
    }
}

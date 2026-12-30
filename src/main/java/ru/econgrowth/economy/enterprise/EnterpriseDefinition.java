package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/** Data-driven, balance-owned definition for a purchasable virtual enterprise. */
public record EnterpriseDefinition(
        String id,
        Money purchaseCost,
        long initialCycleDurationTicks,
        int initialOutputMultiplierBasisPoints,
        int warehouseSlots) {

    public EnterpriseDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(purchaseCost, "purchaseCost");
        if (id.isBlank() || !id.contains(":") || id.length() > 256
                || initialCycleDurationTicks <= 0
                || initialOutputMultiplierBasisPoints < 10_000
                || warehouseSlots <= 0 || warehouseSlots > 256) {
            throw new IllegalArgumentException("Invalid enterprise definition");
        }
    }
}

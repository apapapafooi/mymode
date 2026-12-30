package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.Map;
import java.util.Objects;

/**
 * Data-driven description of one enterprise modernization step.
 * Resource identifiers and quantities are requirements only; the transaction
 * adapter is responsible for consuming the corresponding real ItemStacks.
 */
public record EnterpriseUpgradePlan(
        int targetLevel,
        long durationTicks,
        long nextCycleDurationTicks,
        int outputMultiplierBasisPoints,
        Money moneyCost,
        Map<String, Long> resourceCosts) {

    public EnterpriseUpgradePlan {
        Objects.requireNonNull(moneyCost, "moneyCost");
        Objects.requireNonNull(resourceCosts, "resourceCosts");
        if (targetLevel < 2 || durationTicks <= 0 || nextCycleDurationTicks <= 0) {
            throw new IllegalArgumentException("Invalid enterprise upgrade progression");
        }
        if (outputMultiplierBasisPoints < 10_000) {
            throw new IllegalArgumentException("Upgrade output multiplier cannot reduce production");
        }
        resourceCosts = Map.copyOf(resourceCosts);
        for (Map.Entry<String, Long> entry : resourceCosts.entrySet()) {
            String id = Objects.requireNonNull(entry.getKey(), "resource id");
            Long quantity = Objects.requireNonNull(entry.getValue(), "resource quantity");
            if (id.isBlank() || !id.contains(":") || quantity <= 0) {
                throw new IllegalArgumentException("Invalid enterprise upgrade resource requirement");
            }
        }
    }

    public long completionTick(long currentServerTick) {
        if (currentServerTick < 0) {
            throw new IllegalArgumentException("Server tick cannot be negative");
        }
        return Math.addExact(currentServerTick, durationTicks);
    }
}

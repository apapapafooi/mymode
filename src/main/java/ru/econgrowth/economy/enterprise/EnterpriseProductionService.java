package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.Objects;

/**
 * Atomic warehouse-side production transaction. The caller supplies a
 * server-authoritative payment adapter; failed validation never charges it.
 */
public final class EnterpriseProductionService {
    private EnterpriseProductionService() {
    }

    public static Result produce(
            EnterpriseWarehouse warehouse,
            EnterpriseRecipe recipe,
            Money cycleCost,
            CostPayer payer) {
        Objects.requireNonNull(warehouse, "warehouse");
        Objects.requireNonNull(recipe, "recipe");
        Objects.requireNonNull(cycleCost, "cycleCost");
        Objects.requireNonNull(payer, "payer");
        if (cycleCost.isZero()) {
            // Zero-cost cycles still pass through the same inventory transaction.
        }

        EnterpriseWarehouse simulated = new EnterpriseWarehouse(warehouse.slotCount());
        simulated.restore(warehouse.snapshot());

        for (EnterpriseRecipe.Ingredient ingredient : recipe.inputs()) {
            var prototype = ingredient.prototype();
            if (!simulated.contains(prototype, ingredient.quantity())) {
                return Result.rejected(Rejection.MISSING_INPUTS);
            }
            if (simulated.extract(prototype, ingredient.quantity()).isEmpty()) {
                return Result.rejected(Rejection.MISSING_INPUTS);
            }
        }

        List<net.minecraft.item.ItemStack> outputs = recipe.outputs();
        for (net.minecraft.item.ItemStack output : outputs) {
            net.minecraft.item.ItemStack remainder = simulated.insert(output);
            if (!remainder.isEmpty()) {
                return Result.rejected(Rejection.OUTPUT_CAPACITY);
            }
        }

        if (!payer.tryCharge(cycleCost)) {
            return Result.rejected(Rejection.INSUFFICIENT_FUNDS);
        }

        // All operations below are deterministic in the server-thread model:
        // the prevalidated simulated snapshot is the committed warehouse state.
        warehouse.restore(simulated.snapshot());
        return Result.accepted(recipe.id(), cycleCost);
    }

    @FunctionalInterface
    public interface CostPayer {
        boolean tryCharge(Money amount);
    }

    public enum Rejection {
        MISSING_INPUTS,
        OUTPUT_CAPACITY,
        INSUFFICIENT_FUNDS,
        WAREHOUSE_NOT_FOUND,
        CYCLE_NOT_DUE
    }

    public record Result(boolean accepted, String recipeId, Money charged, Rejection rejection) {
        private static Result accepted(String recipeId, Money charged) {
            return new Result(true, recipeId, charged, null);
        }

        public static Result rejected(Rejection rejection) {
            return new Result(false, "", Money.ZERO, rejection);
        }
    }
}

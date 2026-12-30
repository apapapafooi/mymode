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

    /** Validates a recipe against a warehouse without charging or mutating either. */
    public static Result preview(EnterpriseWarehouse warehouse, EnterpriseRecipe recipe) {
        Objects.requireNonNull(warehouse, "warehouse");
        Objects.requireNonNull(recipe, "recipe");
        EnterpriseWarehouse simulated = new EnterpriseWarehouse(warehouse.slotCount());
        simulated.restore(warehouse.snapshot());
        for (EnterpriseRecipe.Ingredient ingredient : recipe.inputs()) {
            if (!simulated.contains(ingredient.prototype(), ingredient.quantity())
                    || simulated.extract(ingredient.prototype(), ingredient.quantity()).isEmpty()) {
                return Result.rejected(Rejection.MISSING_INPUTS);
            }
        }
        for (net.minecraft.item.ItemStack output : recipe.outputs()) {
            if (!simulated.insert(output).isEmpty()) {
                return Result.rejected(Rejection.OUTPUT_CAPACITY);
            }
        }
        return Result.accepted(recipe.id(), Money.ZERO);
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

        // Apply the already-validated inventory delta first, then charge. If the
        // debit is rejected, restore the exact pre-transaction slot snapshot.
        // All work is confined to the server thread, so no observer can see
        // the intermediate state.
        List<net.minecraft.item.ItemStack> before = warehouse.snapshot();
        warehouse.restore(simulated.snapshot());
        boolean charged;
        try {
            charged = payer.tryCharge(cycleCost);
        } catch (RuntimeException exception) {
            warehouse.restore(before);
            throw exception;
        }
        if (!charged) {
            warehouse.restore(before);
            return Result.rejected(Rejection.INSUFFICIENT_FUNDS);
        }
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

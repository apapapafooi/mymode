package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Immutable recipe definition using real item stacks, including components. */
public final class EnterpriseRecipe {
    private final String id;
    private final List<Ingredient> inputs;
    private final List<ItemStack> outputs;

    public EnterpriseRecipe(String id, List<Ingredient> inputs, List<ItemStack> outputs) {
        this.id = requireId(id);
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputs, "outputs");
        if (inputs.isEmpty() || outputs.isEmpty()) {
            throw new IllegalArgumentException("Enterprise recipes need inputs and outputs");
        }
        // A warehouse has at most 256 slots; larger recipe lists add unbounded
        // per-cycle work while being impossible to represent in one warehouse.
        if (inputs.size() > 256 || outputs.size() > 256) {
            throw new IllegalArgumentException("Enterprise recipes cannot exceed 256 input or output entries");
        }
        this.inputs = List.copyOf(inputs);
        List<ItemStack> copiedOutputs = new ArrayList<>(outputs.size());
        for (ItemStack output : outputs) {
            Objects.requireNonNull(output, "output");
            if (output.isEmpty()) {
                throw new IllegalArgumentException("Recipe output cannot be empty");
            }
            copiedOutputs.add(output.copy());
        }
        this.outputs = List.copyOf(copiedOutputs);
    }

    public String id() {
        return id;
    }

    public List<Ingredient> inputs() {
        return inputs;
    }

    public List<ItemStack> outputs() {
        return outputs.stream().map(ItemStack::copy).toList();
    }

    /**
     * Returns a recipe copy with output quantities scaled by an enterprise's
     * persisted progression multiplier. Integer rounding is downward; each
     * produced stack is split at its item's legal maximum stack size.
     */
    public EnterpriseRecipe withOutputMultiplierBasisPoints(int multiplierBasisPoints) {
        if (multiplierBasisPoints < 10_000) {
            throw new IllegalArgumentException("Output multiplier cannot reduce base production");
        }
        List<ItemStack> scaled = new ArrayList<>();
        for (ItemStack output : outputs) {
            BigInteger amount = BigInteger.valueOf(output.getCount())
                    .multiply(BigInteger.valueOf(multiplierBasisPoints))
                    .divide(BigInteger.valueOf(10_000));
            int maxStack = output.getMaxCount();
            int remainingSlots = 256 - scaled.size();
            BigInteger maximumStorable = BigInteger.valueOf((long) maxStack)
                    .multiply(BigInteger.valueOf(remainingSlots));
            if (amount.signum() <= 0 || amount.compareTo(maximumStorable) > 0) {
                throw new IllegalArgumentException("Scaled recipe output exceeds maximum warehouse capacity");
            }
            int remaining = amount.intValueExact();
            while (remaining > 0) {
                int count = Math.min(remaining, maxStack);
                scaled.add(output.copyWithCount(count));
                remaining -= count;
            }
        }
        return new EnterpriseRecipe(id, inputs, scaled);
    }

    private static String requireId(String value) {
        Objects.requireNonNull(value, "id");
        if (value.isBlank() || !value.contains(":") || value.length() > 256) {
            throw new IllegalArgumentException("Recipe id must be namespaced");
        }
        return value;
    }

    public static final class Ingredient {
        private final ItemStack prototype;
        private final int quantity;

        public Ingredient(ItemStack prototype, int quantity) {
            Objects.requireNonNull(prototype, "prototype");
            if (prototype.isEmpty() || quantity <= 0) {
                throw new IllegalArgumentException("Invalid recipe ingredient");
            }
            this.prototype = prototype.copyWithCount(1);
            this.quantity = quantity;
        }

        public ItemStack prototype() {
            return prototype.copy();
        }

        public int quantity() {
            return quantity;
        }
    }
}

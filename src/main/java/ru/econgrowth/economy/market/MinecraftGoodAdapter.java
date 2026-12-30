package ru.econgrowth.economy.market;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Objects;
import java.util.Optional;

/**
 * Boundary adapter between Minecraft item stacks and the economy's stable
 * goods catalog. Keep registry access outside the economic core.
 */
public final class MinecraftGoodAdapter {
    private final GoodCatalog catalog;

    public MinecraftGoodAdapter(GoodCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /**
     * Resolves a non-empty stack to its configured economic good.
     * Stack count and components are intentionally not changed.
     */
    public Optional<GoodDefinition> resolve(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) {
            return Optional.empty();
        }

        String itemId = Registries.ITEM.getId(stack.getItem()).toString();
        return catalog.findByItem(itemId);
    }

    /**
     * Resolves a configured good to its registered Minecraft item.
     * Missing or malformed registry identifiers produce an empty result.
     */
    public Optional<Item> resolveItem(GoodDefinition good) {
        Objects.requireNonNull(good, "good");
        Identifier itemId = Identifier.tryParse(good.itemId());
        if (itemId == null) {
            return Optional.empty();
        }
        return Registries.ITEM.getOrEmpty(itemId);
    }

    public GoodCatalog catalog() {
        return catalog;
    }
}

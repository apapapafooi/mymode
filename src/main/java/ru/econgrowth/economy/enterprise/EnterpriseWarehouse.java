package ru.econgrowth.economy.enterprise;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fixed-slot warehouse containing real Minecraft ItemStacks.
 * Intended for server-thread use; never tied to a chunk or block entity.
 */
public final class EnterpriseWarehouse {
    private final DefaultedList<ItemStack> slots;

    public EnterpriseWarehouse(int slotCount) {
        if (slotCount <= 0 || slotCount > 256) {
            throw new IllegalArgumentException("Warehouse slot count must be between 1 and 256");
        }
        slots = DefaultedList.ofSize(slotCount, ItemStack.EMPTY);
    }

    public int slotCount() {
        return slots.size();
    }

    public ItemStack getStack(int slot) {
        checkSlot(slot);
        return slots.get(slot).copy();
    }

    public int count(ItemStack prototype) {
        Objects.requireNonNull(prototype, "prototype");
        if (prototype.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ItemStack stack : slots) {
            if (ItemStack.areItemsAndComponentsEqual(stack, prototype)) {
                total = Math.addExact(total, stack.getCount());
            }
        }
        return total;
    }

    public boolean contains(ItemStack prototype, int quantity) {
        return quantity >= 0 && count(prototype) >= quantity;
    }

    /** Inserts as many matching items as fit and returns the uninserted remainder. */
    public ItemStack insert(ItemStack offered) {
        Objects.requireNonNull(offered, "offered");
        if (offered.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = offered.copy();
        for (int i = 0; i < slots.size() && !remainder.isEmpty(); i++) {
            ItemStack existing = slots.get(i);
            if (!existing.isEmpty() && ItemStack.areItemsAndComponentsEqual(existing, remainder)) {
                int room = existing.getMaxCount() - existing.getCount();
                int moved = Math.min(room, remainder.getCount());
                if (moved > 0) {
                    existing.increment(moved);
                    remainder.decrement(moved);
                }
            }
        }
        for (int i = 0; i < slots.size() && !remainder.isEmpty(); i++) {
            if (slots.get(i).isEmpty()) {
                int moved = Math.min(remainder.getMaxCount(), remainder.getCount());
                ItemStack placed = remainder.copy();
                placed.setCount(moved);
                slots.set(i, placed);
                remainder.decrement(moved);
            }
        }
        return remainder;
    }

    /** Removes an exact quantity; returns EMPTY without mutation if unavailable. */
    public ItemStack extract(ItemStack prototype, int quantity) {
        Objects.requireNonNull(prototype, "prototype");
        if (quantity <= 0 || prototype.isEmpty() || !contains(prototype, quantity)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = prototype.copy();
        result.setCount(quantity);
        int remaining = quantity;
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            ItemStack existing = slots.get(i);
            if (!ItemStack.areItemsAndComponentsEqual(existing, prototype)) {
                continue;
            }
            int moved = Math.min(existing.getCount(), remaining);
            existing.decrement(moved);
            remaining -= moved;
            if (existing.isEmpty()) {
                slots.set(i, ItemStack.EMPTY);
            }
        }
        return result;
    }

    /**
     * Transfers items from the player's main inventory. All matching stacks
     * and destination capacity are checked before either side is mutated.
     */
    public int depositFromPlayer(PlayerInventory inventory, ItemStack prototype, int requested) {
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(prototype, "prototype");
        if (requested <= 0 || prototype.isEmpty()) {
            return 0;
        }
        int available = 0;
        for (ItemStack stack : inventory.main) {
            if (ItemStack.areItemsAndComponentsEqual(stack, prototype)) {
                available = Math.addExact(available, stack.getCount());
            }
        }
        int quantity = Math.min(requested, Math.min(available, insertableCount(prototype)));
        if (quantity <= 0) {
            return 0;
        }

        List<ItemStack> warehouseBefore = snapshot();
        List<ItemStack> inventoryBefore = new ArrayList<>(inventory.main.size());
        for (ItemStack stack : inventory.main) inventoryBefore.add(stack.copy());
        try {
            int remaining = quantity;
            for (int i = 0; i < inventory.main.size() && remaining > 0; i++) {
                ItemStack stack = inventory.main.get(i);
                if (!ItemStack.areItemsAndComponentsEqual(stack, prototype)) {
                    continue;
                }
                int moved = Math.min(stack.getCount(), remaining);
                stack.decrement(moved);
                remaining -= moved;
                if (stack.isEmpty()) {
                    inventory.main.set(i, ItemStack.EMPTY);
                }
            }
            if (remaining != 0) {
                throw new IllegalStateException("Player inventory changed during server-thread deposit");
            }

            ItemStack remainder = insert(prototype.copyWithCount(quantity));
            if (!remainder.isEmpty()) {
                throw new IllegalStateException("Warehouse capacity changed during server-thread transfer");
            }
            inventory.markDirty();
            return quantity;
        } catch (RuntimeException exception) {
            restore(warehouseBefore);
            restorePlayerInventory(inventory, inventoryBefore);
            throw exception;
        }
    }

    /** Transfers warehouse goods into player inventory, respecting inventory capacity. */
    public int withdrawToPlayer(PlayerInventory inventory, ItemStack prototype, int requested) {
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(prototype, "prototype");
        if (requested <= 0 || prototype.isEmpty()) {
            return 0;
        }
        int available = Math.min(requested, count(prototype));
        if (available == 0) {
            return 0;
        }
        // Snapshot both authoritative locations before touching either side.
        // If the warehouse debit ever diverges after inventory insertion, restore
        // exact slots rather than attempting an item-count compensation.
        List<ItemStack> warehouseBefore = snapshot();
        List<ItemStack> inventoryBefore = new ArrayList<>(inventory.main.size());
        for (ItemStack stack : inventory.main) inventoryBefore.add(stack.copy());
        try {
            int inventoryCountBefore = countPlayerItems(inventory, prototype);
            ItemStack toInsert = prototype.copyWithCount(available);
            inventory.insertStack(toInsert);
            // PlayerInventory may consume the offered stack without storing it in
            // creative mode. Count the actual inventory delta instead of trusting
            // the offered stack's remaining count, or warehouse items could vanish.
            int accepted = countPlayerItems(inventory, prototype) - inventoryCountBefore;
            if (accepted <= 0) {
                restorePlayerInventory(inventory, inventoryBefore);
                return 0;
            }
            if (accepted > available) {
                throw new IllegalStateException("Player inventory accepted more items than offered");
            }
            ItemStack removed = extract(prototype, accepted);
            if (removed.isEmpty() || removed.getCount() != accepted) {
                restore(warehouseBefore);
                restorePlayerInventory(inventory, inventoryBefore);
                throw new IllegalStateException("Warehouse changed during server-thread withdrawal");
            }
            inventory.markDirty();
            return accepted;
        } catch (RuntimeException exception) {
            restore(warehouseBefore);
            restorePlayerInventory(inventory, inventoryBefore);
            throw exception;
        }
    }

    private static int countPlayerItems(PlayerInventory inventory, ItemStack prototype) {
        int count = 0;
        for (ItemStack stack : inventory.main) {
            if (ItemStack.areItemsAndComponentsEqual(stack, prototype)) {
                count = Math.addExact(count, stack.getCount());
            }
        }
        return count;
    }

    private static void restorePlayerInventory(PlayerInventory inventory, List<ItemStack> snapshot) {
        if (snapshot.size() != inventory.main.size()) {
            throw new IllegalStateException("Player inventory slot count changed during warehouse withdrawal");
        }
        for (int slot = 0; slot < snapshot.size(); slot++) {
            inventory.main.set(slot, snapshot.get(slot).copy());
        }
        inventory.markDirty();
    }

    /** Maximum quantity that can be inserted for this exact item/components pair. */
    public int insertableCount(ItemStack prototype) {
        Objects.requireNonNull(prototype, "prototype");
        if (prototype.isEmpty()) {
            return 0;
        }
        int capacity = 0;
        for (ItemStack existing : slots) {
            if (existing.isEmpty()) {
                capacity = Math.addExact(capacity, prototype.getMaxCount());
            } else if (ItemStack.areItemsAndComponentsEqual(existing, prototype)) {
                capacity = Math.addExact(capacity, existing.getMaxCount() - existing.getCount());
            }
        }
        return capacity;
    }

    /** Deep immutable copy for transaction rollback and persistence adapters. */
    public List<ItemStack> snapshot() {
        List<ItemStack> copy = new ArrayList<>(slots.size());
        for (ItemStack stack : slots) {
            copy.add(stack.copy());
        }
        return List.copyOf(copy);
    }

    /** Restores a previously captured snapshot. */
    public void restore(List<ItemStack> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.size() != slots.size()) {
            throw new IllegalArgumentException("Warehouse snapshot slot count mismatch");
        }
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = Objects.requireNonNull(snapshot.get(i), "snapshot stack");
            if (!stack.isEmpty() && stack.getCount() > stack.getMaxCount()) {
                throw new IllegalArgumentException("Warehouse snapshot contains an oversized item stack at slot " + i);
            }
        }
        for (int i = 0; i < slots.size(); i++) {
            slots.set(i, snapshot.get(i).copy());
        }
    }

    private void checkSlot(int slot) {
        if (slot < 0 || slot >= slots.size()) {
            throw new IndexOutOfBoundsException("Invalid warehouse slot: " + slot);
        }
    }
}

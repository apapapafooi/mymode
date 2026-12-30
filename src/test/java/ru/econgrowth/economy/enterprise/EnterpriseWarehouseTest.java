package ru.econgrowth.economy.enterprise;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnterpriseWarehouseTest {
    private static PlayerInventory playerInventory(boolean creative) {
        PlayerEntity player = mock(PlayerEntity.class);
        when(player.isInCreativeMode()).thenReturn(creative);
        return new PlayerInventory(player);
    }

    private static PlayerInventory playerInventory() {
        return playerInventory(false);
    }

    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void insertsAndExtractsRealItemStacksAcrossSlots() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        ItemStack offered = new ItemStack(Items.WHEAT, 80);

        ItemStack remainder = warehouse.insert(offered);

        assertTrue(remainder.isEmpty());
        assertEquals(80, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(64, warehouse.getStack(0).getCount());
        assertEquals(16, warehouse.getStack(1).getCount());

        ItemStack extracted = warehouse.extract(new ItemStack(Items.WHEAT), 70);
        assertEquals(70, extracted.getCount());
        assertEquals(10, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void preservesUninsertedRemainderWhenWarehouseIsFull() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);
        ItemStack remainder = warehouse.insert(new ItemStack(Items.WHEAT, 70));

        assertEquals(6, remainder.getCount());
        assertEquals(64, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void refusesExtractionWithoutMutatingWarehouse() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);
        warehouse.insert(new ItemStack(Items.WHEAT, 10));

        assertTrue(warehouse.extract(new ItemStack(Items.WHEAT), 11).isEmpty());
        assertEquals(10, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void distinguishesStacksWithDifferentComponents() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(3);
        ItemStack wheat = new ItemStack(Items.WHEAT, 5);
        ItemStack bread = new ItemStack(Items.BREAD, 5);
        warehouse.insert(wheat);
        warehouse.insert(bread);

        assertEquals(5, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(5, warehouse.count(new ItemStack(Items.BREAD)));
        assertEquals(0, warehouse.count(new ItemStack(Items.APPLE)));
    }

    @Test
    void snapshotIsDeepAndCanRestoreWarehouse() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        warehouse.insert(new ItemStack(Items.WHEAT, 20));
        var snapshot = warehouse.snapshot();

        warehouse.extract(new ItemStack(Items.WHEAT), 20);
        warehouse.restore(snapshot);

        assertEquals(20, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(20, snapshot.get(0).getCount());
    }

    @Test
    void depositFromPlayerMovesOnlyWarehouseCapacityAndPreservesRemainder() {
        PlayerInventory inventory = playerInventory();
        inventory.main.set(0, new ItemStack(Items.WHEAT, 70));
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);

        int moved = warehouse.depositFromPlayer(inventory, new ItemStack(Items.WHEAT), 70);

        assertEquals(64, moved);
        assertEquals(64, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(6, inventory.main.get(0).getCount());
    }

    @Test
    void withdrawToPlayerRespectsPartialInventoryCapacity() {
        PlayerInventory inventory = playerInventory();
        for (int slot = 0; slot < inventory.main.size(); slot++) {
            inventory.main.set(slot, new ItemStack(Items.APPLE, 64));
        }
        inventory.main.set(0, new ItemStack(Items.WHEAT, 60));
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);
        warehouse.insert(new ItemStack(Items.WHEAT, 10));

        int moved = warehouse.withdrawToPlayer(inventory, new ItemStack(Items.WHEAT), 10);

        assertEquals(4, moved);
        assertEquals(64, inventory.main.get(0).getCount());
        assertEquals(6, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void withdrawToFullPlayerInventoryDoesNotMutateWarehouse() {
        PlayerInventory inventory = playerInventory();
        for (int slot = 0; slot < inventory.main.size(); slot++) {
            inventory.main.set(slot, new ItemStack(Items.APPLE, 64));
        }
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);
        warehouse.insert(new ItemStack(Items.WHEAT, 10));

        int moved = warehouse.withdrawToPlayer(inventory, new ItemStack(Items.WHEAT), 10);

        assertEquals(0, moved);
        assertEquals(10, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void creativeInventoryCannotConsumeWarehouseItemsWithoutStoringThem() {
        PlayerInventory inventory = playerInventory(true);
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(1);
        warehouse.insert(new ItemStack(Items.WHEAT, 10));

        int moved = warehouse.withdrawToPlayer(inventory, new ItemStack(Items.WHEAT), 10);

        int storedInInventory = inventory.main.stream()
                .filter(stack -> ItemStack.areItemsAndComponentsEqual(stack, new ItemStack(Items.WHEAT)))
                .mapToInt(ItemStack::getCount)
                .sum();
        assertEquals(storedInInventory, moved);
        assertEquals(10, storedInInventory + warehouse.count(new ItemStack(Items.WHEAT)),
                "A creative inventory must not cause items to be lost or duplicated.");
    }

    @Test
    void rejectsInvalidSlotCountAndSnapshotSize() {
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseWarehouse(0));
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        assertThrows(IllegalArgumentException.class, () -> warehouse.restore(java.util.List.of()));
        assertThrows(IllegalArgumentException.class, () -> warehouse.restore(java.util.List.of(
                new ItemStack(Items.WHEAT, 65), ItemStack.EMPTY)));
        assertTrue(warehouse.getStack(0).isEmpty(), "Invalid snapshots must not partially mutate the warehouse.");
    }
}

package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseWarehouseTest {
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
    void rejectsInvalidSlotCountAndSnapshotSize() {
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseWarehouse(0));
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        assertThrows(IllegalArgumentException.class, () -> warehouse.restore(java.util.List.of()));
        assertThrows(IllegalArgumentException.class, () -> warehouse.restore(java.util.List.of(
                new ItemStack(Items.WHEAT, 65), ItemStack.EMPTY)));
        assertTrue(warehouse.getStack(0).isEmpty(), "Invalid snapshots must not partially mutate the warehouse.");
    }
}

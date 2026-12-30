package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseProductionServiceTest {
    private static void assertWarehouseMatches(List<ItemStack> expected, EnterpriseWarehouse actual) {
        assertEquals(expected.size(), actual.slotCount());
        for (int slot = 0; slot < expected.size(); slot++) {
            ItemStack expectedStack = expected.get(slot);
            ItemStack actualStack = actual.getStack(slot);
            assertTrue(ItemStack.areItemsAndComponentsEqual(expectedStack, actualStack),
                    "Item/components differ at warehouse slot " + slot);
            assertEquals(expectedStack.getCount(), actualStack.getCount(),
                    "Count differs at warehouse slot " + slot);
        }
    }

    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    private static EnterpriseRecipe breadRecipe() {
        return new EnterpriseRecipe("econgrowth:bread_batch",
                List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                List.of(new ItemStack(Items.BREAD, 1)));
    }

    @Test
    void consumesInputsProducesRealOutputsAndChargesOnlyOnSuccess() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(3);
        warehouse.insert(new ItemStack(Items.WHEAT, 6));
        AtomicLong charged = new AtomicLong();

        var result = EnterpriseProductionService.produce(
                warehouse, breadRecipe(), Money.of(7),
                amount -> { charged.addAndGet(amount.units()); return true; });

        assertTrue(result.accepted());
        assertEquals(7, charged.get());
        assertEquals(3, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(1, warehouse.count(new ItemStack(Items.BREAD)));
    }

    @Test
    void missingInputsDoNotChargeOrMutateWarehouse() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        warehouse.insert(new ItemStack(Items.WHEAT, 2));
        AtomicLong charged = new AtomicLong();

        var result = EnterpriseProductionService.produce(
                warehouse, breadRecipe(), Money.of(7),
                amount -> { charged.addAndGet(amount.units()); return true; });

        assertFalse(result.accepted());
        assertEquals(EnterpriseProductionService.Rejection.MISSING_INPUTS, result.rejection());
        assertEquals(0, charged.get());
        assertEquals(2, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void fullOutputWarehouseDoesNotConsumeInputsOrCharge() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        warehouse.insert(new ItemStack(Items.WHEAT, 4));
        warehouse.insert(new ItemStack(Items.APPLE, 64));
        AtomicLong charged = new AtomicLong();

        var result = EnterpriseProductionService.produce(
                warehouse, breadRecipe(), Money.of(7),
                amount -> { charged.addAndGet(amount.units()); return true; });

        assertEquals(EnterpriseProductionService.Rejection.OUTPUT_CAPACITY, result.rejection());
        assertEquals(4, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(0, charged.get());
    }

    @Test
    void insufficientFundsRollsBackAllInventoryChanges() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        warehouse.insert(new ItemStack(Items.WHEAT, 3));
        var before = warehouse.snapshot();

        var result = EnterpriseProductionService.produce(
                warehouse, breadRecipe(), Money.of(7), amount -> false);

        assertEquals(EnterpriseProductionService.Rejection.INSUFFICIENT_FUNDS, result.rejection());
        assertWarehouseMatches(before, warehouse);
        assertEquals(3, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(0, warehouse.count(new ItemStack(Items.BREAD)));
    }

    @Test
    void previewValidatesWithoutMutatingWarehouseOrCharging() {
        EnterpriseWarehouse warehouse = new EnterpriseWarehouse(2);
        warehouse.insert(new ItemStack(Items.WHEAT, 3));
        var before = warehouse.snapshot();

        var result = EnterpriseProductionService.preview(warehouse, breadRecipe());

        assertTrue(result.accepted());
        assertWarehouseMatches(before, warehouse);
    }

    @Test
    void recipeDefensivelyCopiesStacksAndValidatesDefinitions() {
        ItemStack output = new ItemStack(Items.BREAD, 1);
        EnterpriseRecipe recipe = new EnterpriseRecipe("econgrowth:test",
                List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 1)),
                List.of(output));
        output.setCount(5);
        assertEquals(1, recipe.outputs().get(0).getCount());
        assertThrows(IllegalArgumentException.class, () ->
                new EnterpriseRecipe("bad", List.of(new EnterpriseRecipe.Ingredient(
                        new ItemStack(Items.WHEAT), 1)), List.of(new ItemStack(Items.BREAD))));
    }
}

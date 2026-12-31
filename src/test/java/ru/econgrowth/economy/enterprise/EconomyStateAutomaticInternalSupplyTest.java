package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.econgrowth.persistence.EconomyState;
import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateAutomaticInternalSupplyTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void suppliesOnlyOneCycleDeficitFromAnotherOwnedWarehouse() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(true, Money.ZERO, 1)));
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 20));
        bakery.insert(new ItemStack(Items.WHEAT, 1));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.TRANSFERRED, result.status());
        assertEquals(2L, result.movedItems());
        assertEquals(1, result.sourceEnterprises());
        assertEquals(18, farm.count(new ItemStack(Items.WHEAT)));
        assertEquals(3, bakery.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void fillsConfiguredMultiCycleTargetStock() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(true, Money.ZERO, 2)));
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 10));
        bakery.insert(new ItemStack(Items.WHEAT, 1));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(5L, result.movedItems());
        assertEquals(6, bakery.count(new ItemStack(Items.WHEAT)));
        assertEquals(5, farm.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void internalLogisticsCanRunWithoutMarketProcurement() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1)));
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 8));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.TRANSFERRED, result.status());
        assertEquals(3L, result.movedItems());
        assertEquals(5, farm.count(new ItemStack(Items.WHEAT)));
        assertEquals(3, bakery.count(new ItemStack(Items.WHEAT)));
        assertFalse(economy.procurementSettings(owner, bakeryId).enabled(),
                "Market procurement remains disabled while internal logistics is enabled");
    }

    @Test
    void preferredSupplierIsUsedBeforeOtherOwnedWarehouses() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID fallbackFarmId = UUID.fromString("00000000-0000-0000-0000-000000000101");
        UUID preferredFarmId = UUID.fromString("00000000-0000-0000-0000-000000000102");
        UUID bakeryId = UUID.fromString("00000000-0000-0000-0000-000000000103");
        economy.addEnterprise(new EnterpriseState(
                fallbackFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                preferredFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, fallbackFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, preferredFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1, preferredFarmId)));
        var fallback = economy.enterpriseWarehouse(owner, fallbackFarmId).orElseThrow();
        var preferred = economy.enterpriseWarehouse(owner, preferredFarmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        fallback.insert(new ItemStack(Items.WHEAT, 3));
        preferred.insert(new ItemStack(Items.WHEAT, 3));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.TRANSFERRED, result.status());
        assertEquals(1, result.sourceEnterprises());
        assertEquals(0, preferred.count(new ItemStack(Items.WHEAT)),
                "Preferred supplier should be consumed first");
        assertEquals(3, fallback.count(new ItemStack(Items.WHEAT)),
                "Other warehouses are fallback suppliers");
        assertEquals(3, bakery.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void strictPreferredSupplierNeverFallsBackToOtherWarehouses() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID fallbackFarmId = UUID.fromString("00000000-0000-0000-0000-000000000111");
        UUID preferredFarmId = UUID.fromString("00000000-0000-0000-0000-000000000112");
        UUID bakeryId = UUID.fromString("00000000-0000-0000-0000-000000000113");
        economy.addEnterprise(new EnterpriseState(
                fallbackFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                preferredFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, fallbackFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, preferredFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1, preferredFarmId, false)));
        var fallback = economy.enterpriseWarehouse(owner, fallbackFarmId).orElseThrow();
        var preferred = economy.enterpriseWarehouse(owner, preferredFarmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        fallback.insert(new ItemStack(Items.WHEAT, 8));
        preferred.insert(new ItemStack(Items.WHEAT, 2));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.TRANSFERRED, result.status());
        assertEquals(2L, result.movedItems());
        assertEquals(1, result.sourceEnterprises());
        assertEquals(0, preferred.count(new ItemStack(Items.WHEAT)));
        assertEquals(8, fallback.count(new ItemStack(Items.WHEAT)),
                "Strict routing must never consume fallback stock");
        assertEquals(2, bakery.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void fallbackPrefersLargestAvailableSurplusAfterPreferredSupplierPriority() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID smallFarmId = UUID.fromString("00000000-0000-0000-0000-000000000121");
        UUID largeFarmId = UUID.fromString("00000000-0000-0000-0000-000000000122");
        UUID bakeryId = UUID.fromString("00000000-0000-0000-0000-000000000123");
        economy.addEnterprise(new EnterpriseState(
                smallFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                largeFarmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, smallFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, largeFarmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1)));
        var small = economy.enterpriseWarehouse(owner, smallFarmId).orElseThrow();
        var large = economy.enterpriseWarehouse(owner, largeFarmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        small.insert(new ItemStack(Items.WHEAT, 3));
        large.insert(new ItemStack(Items.WHEAT, 12));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.TRANSFERRED, result.status());
        assertEquals(1, result.sourceEnterprises());
        assertEquals(3, small.count(new ItemStack(Items.WHEAT)),
                "Smaller fallback stock should remain available for other destinations");
        assertEquals(9, large.count(new ItemStack(Items.WHEAT)),
                "The best-stocked fallback supplier should satisfy the transfer");
        assertEquals(3, bakery.count(new ItemStack(Items.WHEAT)));
    }

    @AfterEach
    void clearRecipeCatalog() {
        EnterpriseRecipeCatalog.global().clear();
    }

    @Test
    void preservesDonorWarehouseInputsForItsOwnNextCycle() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(true, Money.ZERO, 2)));
        EnterpriseRecipe farmRecipe = new EnterpriseRecipe("econgrowth:test_farm_recipe",
                List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                List.of(new ItemStack(Items.BREAD)));
        EnterpriseRecipeCatalog.global().register("econgrowth:farm", farmRecipe, Money.ZERO);
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 8));
        bakery.insert(new ItemStack(Items.WHEAT, 1));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bakery_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(5L, result.movedItems());
        assertEquals(6, bakery.count(new ItemStack(Items.WHEAT)));
        assertEquals(3, farm.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void honorsConfiguredMultiCycleDonorReserve() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1, null, true, 1)));
        assertTrue(economy.setProcurementSettings(owner, farmId,
                new EnterpriseProcurementSettings(false, true, Money.ZERO, 1, null, true, 2)));
        EnterpriseRecipe farmRecipe = new EnterpriseRecipe("econgrowth:test_farm_recipe",
                List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                List.of(new ItemStack(Items.BREAD)));
        EnterpriseRecipeCatalog.global().register("econgrowth:farm", farmRecipe, Money.ZERO);
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        var bakery = economy.enterpriseWarehouse(owner, bakeryId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 8));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bakery_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(2L, result.movedItems());
        assertEquals(6, farm.count(new ItemStack(Items.WHEAT)),
                "Two donor cycles must remain reserved");
        assertEquals(2, bakery.count(new ItemStack(Items.WHEAT)),
                "Only stock above the configured donor reserve may move");
    }

    @Test
    void neverMovesGoodsFromAnotherPlayersWarehouse() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID otherOwner = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        UUID foreignFarmId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                foreignFarmId, otherOwner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        assertTrue(economy.installEnterpriseWarehouse(otherOwner, foreignFarmId, 4));
        assertTrue(economy.setProcurementSettings(owner, bakeryId,
                new EnterpriseProcurementSettings(true, Money.ZERO, 1)));
        var foreignFarm = economy.enterpriseWarehouse(otherOwner, foreignFarmId).orElseThrow();
        foreignFarm.insert(new ItemStack(Items.WHEAT, 12));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.NO_STOCK, result.status());
        assertEquals(12, foreignFarm.count(new ItemStack(Items.WHEAT)));
        assertEquals(0, economy.enterpriseWarehouse(owner, bakeryId).orElseThrow()
                .count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void disabledAutoSupplyDoesNotMoveItems() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        UUID bakeryId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                farmId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new EnterpriseState(
                bakeryId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, farmId, 4));
        assertTrue(economy.installEnterpriseWarehouse(owner, bakeryId, 4));
        var farm = economy.enterpriseWarehouse(owner, farmId).orElseThrow();
        farm.insert(new ItemStack(Items.WHEAT, 12));

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, bakeryId,
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.DISABLED, result.status());
        assertEquals(12, farm.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void reportsMissingDestinationWithoutMutation() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();

        var result = economy.transferRecipeInputsFromOwnedEnterprises(owner, UUID.randomUUID(),
                new EnterpriseRecipe("econgrowth:test_bread",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(EconomyState.EnterpriseInternalSupplyStatus.DESTINATION_NOT_FOUND, result.status());
        assertEquals(0L, result.movedItems());
    }
}

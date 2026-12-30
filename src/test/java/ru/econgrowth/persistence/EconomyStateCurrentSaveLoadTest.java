package ru.econgrowth.persistence;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.economy.enterprise.MinecraftTestBootstrap;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class EconomyStateCurrentSaveLoadTest {
    @Test
    void currentSaveRestoresBalancesGrantLedgerTurnoverAndMarketSignals() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID playerId = UUID.fromString("00000000-0000-0000-0000-000000000201");
        original.ensurePlayerAccount(playerId);
        original.chargePlayer(playerId, Money.of(1_250));
        original.recordSuccessfulTurnover(
                RollingTurnover.Category.MANUAL_MARKET_SALE, 4, Money.of(900));
        original.recordMarketDemand("econgrowth:wheat", 7);
        original.recordMarketSupply("econgrowth:wheat", 3);
        original.setMarketPeriodIndex(12);
        original.recordMarketContractCompletion(playerId, 20);
        original.recordMarketContractCompletion(playerId, 21);
        original.recordMarketContractCompletion(playerId, 22);

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(Money.of(EconomyState.STARTER_GRANT_UNITS - 1_250),
                restored.balanceOfPlayer(playerId));
        assertFalse(restored.ensurePlayerAccount(playerId),
                "A current-version save must preserve the starter-grant ledger");
        assertEquals(4, restored.turnoverDay());
        assertEquals(Money.of(900),
                restored.turnoverOf(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(12, restored.marketPeriodIndex());
        assertEquals(7, restored.marketSignalsSnapshot().get("econgrowth:wheat").demand());
        assertEquals(3, restored.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertEquals(3, restored.marketReputation(playerId).completedContracts());
        assertEquals(3, restored.marketReputation(playerId).currentStreak());
        assertEquals(360, restored.marketReputation(playerId).points());
        assertEquals(22, restored.marketReputation(playerId).lastCompletedDay());
    }

    @Test
    void currentSaveRestoresEnterpriseProcurementSettings() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000209");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000210");
        UUID supplierId = UUID.fromString("00000000-0000-0000-0000-000000000214");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                supplierId, ownerId, "econgrowth:sawmill", 1, 12_000, 10_000, 0));
        var settings = new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                true, false, Money.of(375), 3, supplierId, false, 3);
        assertTrue(original.setProcurementSettings(ownerId, enterpriseId, settings));

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(settings, restored.procurementSettings(ownerId, enterpriseId));
    }

    @Test
    void versionSixteenProcurementDefaultsToFallbackEnabled() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000260");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000261");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        original.setProcurementSettings(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                        true, true, Money.of(250), 2));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        saved.putInt("data_version", 16);
        NbtList settings = saved.getList("enterprise_procurement", NbtElement.COMPOUND_TYPE);
        settings.getCompound(0).remove("fallback_sources_enabled");

        var restored = EconomyState.fromNbt(saved, registries)
                .procurementSettings(ownerId, enterpriseId);
        assertTrue(restored.fallbackSourcesEnabled());
    }

    @Test
    void versionTwelveSaveDefaultsAutomaticSalesToDisabled() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000280");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000281");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.setAutoSaleSettings(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseAutoSaleSettings(true, 8, 24)));

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        saved.putInt("data_version", 12);
        saved.remove("enterprise_auto_sale");

        var restored = EconomyState.fromNbt(saved, registries)
                .autoSaleSettings(ownerId, enterpriseId);
        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseAutoSaleSettings.disabled(), restored);
    }

    @Test
    void versionSeventeenProcurementDefaultsDonorReserveToOneCycle() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000270");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000271");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        original.setProcurementSettings(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                        true, true, Money.of(250), 2, null, false));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        saved.putInt("data_version", 17);
        NbtList settings = saved.getList("enterprise_procurement", NbtElement.COMPOUND_TYPE);
        settings.getCompound(0).remove("donor_reserve_cycles");

        var restored = EconomyState.fromNbt(saved, registries)
                .procurementSettings(ownerId, enterpriseId);
        assertFalse(restored.fallbackSourcesEnabled());
        assertEquals(1, restored.donorReserveCycles());
    }

    @Test
    void legacyProcurementSettingKeepsBothOldSupplyPathsEnabled() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000250");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000251");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        original.setProcurementSettings(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                        true, Money.of(250), 2));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        saved.putInt("data_version", 14);
        NbtList settings = saved.getList("enterprise_procurement", NbtElement.COMPOUND_TYPE);
        settings.getCompound(0).remove("internal_supply_enabled");

        EconomyState restored = EconomyState.fromNbt(saved, registries);
        var setting = restored.procurementSettings(ownerId, enterpriseId);
        assertTrue(setting.enabled());
        assertTrue(setting.internalSupplyEnabled());
        assertEquals(Money.of(250), setting.maximumSpendPerCycle());
        assertEquals(2, setting.targetCycles());
    }

    @Test
    void currentSaveRestoresEnterpriseBusinessStatistics() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000240");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000241");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        NbtList stats = new NbtList();
        NbtCompound entry = new NbtCompound();
        entry.putString("enterprise_id", enterpriseId.toString());
        entry.putLong("completed_cycles", 17);
        entry.putLong("produced_items", 340);
        entry.putLong("production_cost", 1_700);
        entry.putLong("procurement_cost", 900);
        entry.putLong("sold_items", 250);
        entry.putLong("gross_sales", 5_000);
        entry.putLong("commissions", 200);
        stats.add(entry);
        saved.put("enterprise_business_stats", stats);
        saved.putInt("data_version", 14);

        EconomyState restored = EconomyState.fromNbt(saved, registries);
        var result = restored.enterpriseBusinessStats(ownerId, enterpriseId);

        assertEquals(17, result.completedCycles());
        assertEquals(340, result.producedItems());
        assertEquals(1_700, result.productionCostUnits());
        assertEquals(900, result.procurementCostUnits());
        assertEquals(250, result.soldItems());
        assertEquals(5_000, result.grossSalesUnits());
        assertEquals(200, result.commissionUnits());
        assertEquals(2_200, result.netResultUnits());
    }

    @Test
    void currentSaveRestoresEnterpriseDirectSaleTariff() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000270");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000271");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.setEnterpriseSaleTariff(ownerId, enterpriseId,
                ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.PREMIUM));

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.PREMIUM,
                restored.enterpriseSaleTariff(ownerId, enterpriseId));
        assertEquals(800, restored.enterpriseDirectSaleCommission(ownerId, enterpriseId)
                .rateBasisPoints(Money.ZERO));
    }

    @Test
    void versionEighteenSaveDefaultsEnterpriseTariffToEconomy() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000272");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000273");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        saved.putInt("data_version", 18);
        saved.remove("enterprise_sale_tariffs");

        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY,
                restored.enterpriseSaleTariff(ownerId, enterpriseId));
    }

    @Test
    void foreignOwnerCannotChangeEnterpriseSaleTariff() {
        EconomyState economy = new EconomyState();
        UUID ownerId = UUID.randomUUID();
        UUID otherOwnerId = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));

        assertFalse(economy.setEnterpriseSaleTariff(otherOwnerId, enterpriseId,
                ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.PREMIUM));
        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY,
                economy.enterpriseSaleTariff(ownerId, enterpriseId));
    }

    @Test
    void currentSaveRestoresEnterpriseAutomaticSaleSettings() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000230");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000231");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        var settings = new ru.econgrowth.economy.enterprise.EnterpriseAutoSaleSettings(
                true, 12, 96);
        assertTrue(original.setAutoSaleSettings(ownerId, enterpriseId, settings));

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        assertEquals(settings, restored.autoSaleSettings(ownerId, enterpriseId));
    }

    @Test
    void procurementSettingsRejectForeignPreferredSupplier() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID otherOwner = UUID.randomUUID();
        UUID destinationId = UUID.randomUUID();
        UUID foreignSupplierId = UUID.randomUUID();
        economy.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                destinationId, owner, "econgrowth:bakery", 1, 12_000, 10_000, 0));
        economy.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                foreignSupplierId, otherOwner, "econgrowth:farm", 1, 12_000, 10_000, 0));

        assertFalse(economy.setProcurementSettings(owner, destinationId,
                new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                        false, true, Money.ZERO, 1, foreignSupplierId)));
        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings.disabled(),
                economy.procurementSettings(owner, destinationId));
    }

    @Test
    void procurementSettingsCannotBeChangedByAnotherOwner() {
        EconomyState economy = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000211");
        UUID otherOwnerId = UUID.fromString("00000000-0000-0000-0000-000000000212");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000213");
        economy.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        var settings = new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                true, Money.of(100), 2);

        assertFalse(economy.setProcurementSettings(otherOwnerId, enterpriseId, settings));
        assertEquals(ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings.disabled(),
                economy.procurementSettings(ownerId, enterpriseId));
    }
    @Test
    void currentSaveRestoresEnterpriseWarehouseSlotLayout() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000202");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000203");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.installEnterpriseWarehouse(ownerId, enterpriseId, 18));

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        var warehouse = restored.enterpriseWarehouse(ownerId, enterpriseId).orElseThrow();
        assertEquals(18, warehouse.slotCount());
        assertTrue(warehouse.snapshot().stream().allMatch(net.minecraft.item.ItemStack::isEmpty));
    }

    @Test
    void currentSaveRejectsWarehouseEntriesForMissingEnterprises() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        NbtList warehouses = saved.getList("enterprise_warehouses", NbtElement.COMPOUND_TYPE);
        NbtCompound orphan = new NbtCompound();
        orphan.putString("enterprise_id", "00000000-0000-0000-0000-000000000204");
        NbtList slots = new NbtList();
        slots.add(new NbtCompound());
        orphan.put("slots", slots);
        warehouses.add(orphan);
        saved.put("enterprise_warehouses", warehouses);

        assertThrows(IllegalStateException.class, () -> EconomyState.fromNbt(saved, registries));
    }

    @Test
    void currentSaveRejectsDuplicateWarehouseEntries() {
        RegistryWrapper.WrapperLookup registries = mock(RegistryWrapper.WrapperLookup.class);
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000205");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000206");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.installEnterpriseWarehouse(ownerId, enterpriseId, 9));
        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        NbtList warehouses = saved.getList("enterprise_warehouses", NbtElement.COMPOUND_TYPE);
        warehouses.add(warehouses.getCompound(0).copy());
        saved.put("enterprise_warehouses", warehouses);

        assertThrows(IllegalStateException.class, () -> EconomyState.fromNbt(saved, registries));
    }

    @Test
    void currentSaveRestoresRealWarehouseItemStacks() {
        MinecraftTestBootstrap.initialize();
        RegistryWrapper.WrapperLookup registries = BuiltinRegistries.createWrapperLookup();
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000207");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000208");
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.installEnterpriseWarehouse(ownerId, enterpriseId, 9));
        var warehouse = original.enterpriseWarehouse(ownerId, enterpriseId).orElseThrow();
        assertTrue(warehouse.insert(new ItemStack(Items.WHEAT, 23)).isEmpty());
        assertTrue(warehouse.insert(new ItemStack(Items.BREAD, 7)).isEmpty());

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        var restoredWarehouse = restored.enterpriseWarehouse(ownerId, enterpriseId).orElseThrow();
        assertEquals(23, restoredWarehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(7, restoredWarehouse.count(new ItemStack(Items.BREAD)));
    }

    @Test
    void currentSaveRestoresProcurementJournal() {
        MinecraftTestBootstrap.initialize();
        RegistryWrapper.WrapperLookup registries = BuiltinRegistries.createWrapperLookup();
        EconomyState original = new EconomyState();
        UUID ownerId = UUID.fromString("00000000-0000-0000-0000-000000000221");
        UUID enterpriseId = UUID.fromString("00000000-0000-0000-0000-000000000222");
        original.ensurePlayerAccount(ownerId);
        original.addEnterprise(new ru.econgrowth.economy.enterprise.EnterpriseState(
                enterpriseId, ownerId, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(original.installEnterpriseWarehouse(ownerId, enterpriseId, 3));
        assertTrue(original.setProcurementSettings(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                        true, Money.of(500), 2)));
        original.procureEnterpriseInputs(ownerId, enterpriseId,
                new ru.econgrowth.economy.enterprise.EnterpriseRecipe(
                        "econgrowth:test_recipe",
                        java.util.List.of(new ru.econgrowth.economy.enterprise.EnterpriseRecipe.Ingredient(
                                new ItemStack(Items.WHEAT), 3)),
                        java.util.List.of(new ItemStack(Items.BREAD))), 36_000L);

        NbtCompound saved = original.writeNbt(new NbtCompound(), registries);
        EconomyState restored = EconomyState.fromNbt(saved, registries);

        var events = restored.procurementEvents(ownerId, enterpriseId, 3);
        assertEquals(1, events.size());
        assertEquals(36_000L, events.get(0).worldTime());
        assertEquals(EconomyState.ProcurementStop.MARKET_UNAVAILABLE, events.get(0).stop());
        assertEquals(48_000L, restored.procurementNextAllowedTick(ownerId, enterpriseId));
    }
}

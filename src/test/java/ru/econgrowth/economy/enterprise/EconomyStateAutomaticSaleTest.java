package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.market.BetaMarketService;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateAutomaticSaleTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void empireScaleExpandsSaleAllowanceWithoutBreakingWarehouseReserves() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 9));
        assertTrue(economy.setAutoSaleSettings(owner, enterpriseId,
                new EnterpriseAutoSaleSettings(true, 5, 6)));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.BREAD, 12));
        warehouse.insert(new ItemStack(Items.WHEAT, 20));
        installMarket(economy, 10_000);

        var result = economy.autoSellEnterpriseSurplus(owner, enterpriseId,
                CoreGoodCatalog.catalog(),
                economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                BetaMarketService.enterpriseDirectSaleCommission(), 0);

        assertEquals(EconomyState.EnterpriseAutoSaleStatus.SOLD, result.status());
        assertEquals(22L, result.soldItems());
        assertEquals(2, result.goodsSold());
        assertEquals(5, warehouse.count(new ItemStack(Items.BREAD)));
        assertEquals(20, warehouse.count(new ItemStack(Items.WHEAT)));
        assertTrue(result.netProceeds().units() > 0);
        var stats = economy.enterpriseBusinessStats(owner, enterpriseId);
        assertEquals(22L, stats.soldItems());
        assertTrue(stats.grossSalesUnits() > stats.commissionUnits());
        assertEquals(result.netProceeds().units(),
                stats.grossSalesUnits() - stats.commissionUnits());
        assertEquals(93L, economy.marketPeriod().remainingDemand("econgrowth:bread"));
    }

    @Test
    void preservesConfiguredReserveForEveryGoodIndependently() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 9));
        assertTrue(economy.setAutoSaleSettings(owner, enterpriseId,
                new EnterpriseAutoSaleSettings(true, 5, 100)));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.BREAD, 12));
        warehouse.insert(new ItemStack(Items.WHEAT, 20));
        installMarket(economy, 10_000);

        var result = economy.autoSellEnterpriseSurplus(owner, enterpriseId,
                CoreGoodCatalog.catalog(),
                economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                BetaMarketService.enterpriseDirectSaleCommission(), 0);

        assertEquals(EconomyState.EnterpriseAutoSaleStatus.SOLD, result.status());
        assertEquals(22L, result.soldItems());
        assertEquals(2, result.goodsSold());
        assertEquals(5, warehouse.count(new ItemStack(Items.BREAD)));
        assertEquals(5, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void respectsMarketCashBudgetAndLeavesStockUntouchedWhenNothingCanSell() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 9));
        assertTrue(economy.setAutoSaleSettings(owner, enterpriseId,
                new EnterpriseAutoSaleSettings(true, 0, 20)));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.WHEAT, 10));
        installMarket(economy, 1);

        var result = economy.autoSellEnterpriseSurplus(owner, enterpriseId,
                CoreGoodCatalog.catalog(),
                economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                BetaMarketService.enterpriseDirectSaleCommission(), 0);

        assertEquals(EconomyState.EnterpriseAutoSaleStatus.NO_SURPLUS, result.status());
        assertEquals(0L, result.soldItems());
        assertEquals(10, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    @Test
    void sharedCashBudgetIsNotOverspentAcrossDifferentGoods() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 9));
        assertTrue(economy.setAutoSaleSettings(owner, enterpriseId,
                new EnterpriseAutoSaleSettings(true, 0, 20)));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.BREAD, 2));
        warehouse.insert(new ItemStack(Items.WHEAT, 2));
        installMarket(economy, 250);

        var result = economy.autoSellEnterpriseSurplus(owner, enterpriseId,
                CoreGoodCatalog.catalog(),
                economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                BetaMarketService.enterpriseDirectSaleCommission(), 0);

        assertEquals(EconomyState.EnterpriseAutoSaleStatus.SOLD, result.status());
        assertEquals(1L, result.soldItems());
        assertEquals(1, result.goodsSold());
        assertEquals(1, warehouse.count(new ItemStack(Items.BREAD)));
        assertEquals(2, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(50L, economy.marketPeriod().remainingCashBudget().units());
    }

    @Test
    void disabledAndForeignOwnerSettingsCannotTriggerAutomaticSale() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID otherOwner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 9));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.WHEAT, 10));
        installMarket(economy, 10_000);

        assertFalse(economy.setAutoSaleSettings(otherOwner, enterpriseId,
                new EnterpriseAutoSaleSettings(true, 0, 10)));
        var result = economy.autoSellEnterpriseSurplus(owner, enterpriseId,
                CoreGoodCatalog.catalog(),
                economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                BetaMarketService.enterpriseDirectSaleCommission(), 0);

        assertEquals(EconomyState.EnterpriseAutoSaleStatus.DISABLED, result.status());
        assertEquals(10, warehouse.count(new ItemStack(Items.WHEAT)));
    }

    private static void installMarket(EconomyState economy, long cashBudget) {
        economy.replaceMarketPriceBook(new MarketPriceBook(0, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(100), 100),
                new MarketQuote("econgrowth:bread", Money.of(200), 100),
                new MarketQuote("econgrowth:carrot", Money.of(100), 100),
                new MarketQuote("econgrowth:potato", Money.of(100), 100),
                new MarketQuote("econgrowth:oak_log", Money.of(100), 100),
                new MarketQuote("econgrowth:stone", Money.of(100), 100),
                new MarketQuote("econgrowth:iron_ingot", Money.of(100), 100),
                new MarketQuote("econgrowth:copper_ingot", Money.of(100), 100))));
        economy.replaceMarketPeriod(new MarketPeriod(Map.of(
                "econgrowth:wheat", 100L,
                "econgrowth:bread", 100L,
                "econgrowth:carrot", 100L,
                "econgrowth:potato", 100L,
                "econgrowth:oak_log", 100L,
                "econgrowth:stone", 100L,
                "econgrowth:iron_ingot", 100L,
                "econgrowth:copper_ingot", 100L), Money.of(cashBudget)));
    }
}

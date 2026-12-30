package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateAutomaticProcurementTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    @Test
    void buysOnlyTheDeficitUpToConfiguredTargetAndSpendLimit() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.WHEAT, 2));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(2), 100))));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(10), 2)));

        Money before = economy.balanceOfPlayer(owner);
        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(4L, result.purchasedItems());
        assertEquals(Money.of(9), result.spent(), "2.5% fee rounds up to one smallest currency unit");
        assertEquals(6, warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(before.minus(Money.of(9)), economy.balanceOfPlayer(owner));
        assertEquals(16, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertEquals(4, economy.marketSignalsSnapshot().get("econgrowth:wheat").demand());
        assertEquals(Money.of(8), economy.turnoverOf(
                ru.econgrowth.economy.commission.RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
        assertEquals(Money.ZERO, economy.turnoverOf(
                ru.econgrowth.economy.commission.RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(Money.ZERO, economy.turnoverOf(
                ru.econgrowth.economy.commission.RollingTurnover.Category.ENTERPRISE_DIRECT_SALE));
    }

    @Test
    void disabledProcurementLeavesFundsWarehouseAndMarketUntouched() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 2));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(2), 100))));

        Money before = economy.balanceOfPlayer(owner);
        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(0L, result.purchasedItems());
        assertEquals(Money.ZERO, result.spent());
        assertEquals(EconomyState.ProcurementStop.DISABLED, result.stop());
        assertEquals(before, economy.balanceOfPlayer(owner));
        assertEquals(0, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertEquals(20, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
    }

    @Test
    void neverExceedsConfiguredSpendLimit() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(3), 100))));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(5), 2)));

        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(1L, result.purchasedItems());
        assertEquals(Money.of(4), result.spent(), "gross cost plus the minimum 2.5% procurement fee");
        assertEquals(1, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertTrue(result.spent().compareTo(Money.of(5)) <= 0);
    }

    @Test
    void insufficientFundsForProcurementFeeRollsBackWholePurchase() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.recordMarketSupply("econgrowth:carrot", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(10), 100),
                new MarketQuote("econgrowth:carrot", Money.of(1), 100))));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(100), 1)));
        // The wallet covers neither the full wheat batch nor the later carrot purchase.
        assertTrue(economy.chargePlayer(owner, Money.of(
                EconomyState.STARTER_GRANT_UNITS - 30L)));
        Money before = economy.balanceOfPlayer(owner);

        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3),
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.CARROT), 1)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(0L, result.purchasedItems());
        assertEquals(EconomyState.ProcurementStop.INSUFFICIENT_FUNDS, result.stop());
        assertEquals(before, economy.balanceOfPlayer(owner));
        assertEquals(0, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertEquals(0, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.CARROT)));
        assertEquals(20, economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertEquals(20, economy.marketSignalsSnapshot().get("econgrowth:carrot").supply());
        assertEquals(Money.ZERO, economy.turnoverOf(
                ru.econgrowth.economy.commission.RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));

        var retry = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3),
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.CARROT), 1)),
                        List.of(new ItemStack(Items.BREAD))), 200L);
        assertEquals(EconomyState.ProcurementStop.COOLDOWN, retry.stop());
        assertEquals(1, economy.procurementEvents(owner, enterpriseId, 3).size(),
                "A failed funding attempt must not generate repeated journal entries during cooldown");
        assertEquals(before, economy.balanceOfPlayer(owner));
    }

    @Test
    void laterIngredientUsesWalletBalanceAfterEarlierPurchaseWasDebited() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.recordMarketSupply("econgrowth:carrot", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(10), 100),
                new MarketQuote("econgrowth:carrot", Money.of(1), 100))));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(100), 1)));
        // Wheat costs 30 + 1 fee; carrot costs 1 + 1 fee.
        assertTrue(economy.chargePlayer(owner, Money.of(
                EconomyState.STARTER_GRANT_UNITS - 33L)));

        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3),
                                new EnterpriseRecipe.Ingredient(new ItemStack(Items.CARROT), 1)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(4L, result.purchasedItems());
        assertEquals(Money.of(33), result.spent());
        assertEquals(Money.ZERO, economy.balanceOfPlayer(owner));
        assertEquals(3, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.WHEAT)));
        assertEquals(1, economy.enterpriseWarehouse(owner, enterpriseId)
                .orElseThrow().count(new ItemStack(Items.CARROT)));
    }

    @Test
    void procurementFeeIsIncludedWhenFittingQuantityToSpendLimit() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        economy.recordMarketSupply("econgrowth:wheat", 20);
        economy.replaceMarketPriceBook(new MarketPriceBook(1, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(2), 100))));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(4), 2)));

        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))));

        assertEquals(1L, result.purchasedItems(),
                "Two items cost 4 gross plus a 1-unit minimum fee, exceeding the cap");
        assertEquals(Money.of(3), result.spent());
        assertEquals(Money.of(2), economy.turnoverOf(
                ru.econgrowth.economy.commission.RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
    }

    @Test
    void recordsMarketUnavailableReasonForPlayerJournal() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(10), 2)));

        var result = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))), 24_000L);

        assertEquals(EconomyState.ProcurementStop.MARKET_UNAVAILABLE, result.stop());
        var events = economy.procurementEvents(owner, enterpriseId, 3);
        assertEquals(1, events.size());
        assertEquals(24_000L, events.get(0).worldTime());
        assertEquals(EconomyState.ProcurementStop.MARKET_UNAVAILABLE, events.get(0).stop());
        var retry = economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))), 24_200L);
        assertEquals(EconomyState.ProcurementStop.COOLDOWN, retry.stop());
        assertEquals(1, economy.procurementEvents(owner, enterpriseId, 3).size(),
                "Repeated short scheduler retries must not flood the journal or spend another cycle budget");
    }

    @Test
    void procurementJournalIsOwnerScoped() {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID otherOwner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12000L, 10000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 3));
        assertTrue(economy.setProcurementSettings(owner, enterpriseId,
                new EnterpriseProcurementSettings(true, Money.of(10), 2)));
        economy.procureEnterpriseInputs(owner, enterpriseId,
                new EnterpriseRecipe("econgrowth:test_recipe",
                        List.of(new EnterpriseRecipe.Ingredient(new ItemStack(Items.WHEAT), 3)),
                        List.of(new ItemStack(Items.BREAD))), 24_000L);

        assertTrue(economy.procurementEvents(otherOwner, enterpriseId, 3).isEmpty());
        assertEquals(1, economy.procurementEvents(owner, enterpriseId, 3).size());
    }
}

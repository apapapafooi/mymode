package ru.econgrowth.economy.enterprise;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.market.MarketTradeService;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateEnterpriseSaleTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        MinecraftTestBootstrap.initialize();
    }

    private static CommissionPolicy commission() {
        return new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(0, 400)), Money.of(1));
    }

    private static TestFixture fixture(long marketCash) {
        EconomyState economy = new EconomyState();
        UUID owner = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        economy.ensurePlayerAccount(owner);
        economy.addEnterprise(new EnterpriseState(
                enterpriseId, owner, "econgrowth:farm", 1, 12_000, 10_000, 0));
        assertTrue(economy.installEnterpriseWarehouse(owner, enterpriseId, 4));
        var warehouse = economy.enterpriseWarehouse(owner, enterpriseId).orElseThrow();
        warehouse.insert(new ItemStack(Items.WHEAT, 10));
        economy.replaceMarketPriceBook(new MarketPriceBook(0, CoreGoodCatalog.catalog(), List.of(
                new MarketQuote("econgrowth:wheat", Money.of(100), 10))));
        economy.replaceMarketPeriod(new MarketPeriod(
                Map.of("econgrowth:wheat", 10L), Money.of(marketCash)));
        return new TestFixture(economy, owner, enterpriseId, warehouse);
    }

    @Test
    void successfulSaleDebitsWarehouseCreditsNetAndRecordsMarketSupply() {
        TestFixture fixture = fixture(1_000);
        Money balanceBefore = fixture.economy.balanceOfPlayer(fixture.owner);

        MarketTradeService.SaleResult result = fixture.economy.sellEnterpriseWarehouseGoods(
                fixture.owner, fixture.enterpriseId, new ItemStack(Items.WHEAT),
                "econgrowth:wheat", 5, CoreGoodCatalog.catalog(),
                fixture.economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                commission(), 0);

        assertTrue(result.accepted());
        assertEquals(Money.of(500), result.gross());
        assertEquals(Money.of(20), result.commission());
        assertEquals(Money.of(480), result.netProceeds());
        assertEquals(balanceBefore.plus(Money.of(480)),
                fixture.economy.balanceOfPlayer(fixture.owner));
        assertEquals(5, fixture.warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(5, fixture.economy.marketSignalsSnapshot().get("econgrowth:wheat").supply());
        assertEquals(Money.of(500), fixture.economy.enterpriseDirectSaleTurnover());
        assertEquals(5, fixture.economy.marketPeriod().remainingDemand("econgrowth:wheat"));
    }

    @Test
    void ownerSelectedTariffControlsManualEnterpriseSaleCommission() {
        EnterpriseSaleTariff[] tariffs = {
                EnterpriseSaleTariff.ECONOMY,
                EnterpriseSaleTariff.STANDARD,
                EnterpriseSaleTariff.PREMIUM
        };
        long[] expectedFees = {20, 30, 40};
        for (int i = 0; i < tariffs.length; i++) {
            TestFixture fixture = fixture(1_000);
            assertTrue(fixture.economy.setEnterpriseSaleTariff(
                    fixture.owner, fixture.enterpriseId, tariffs[i]));

            MarketTradeService.SaleResult result = fixture.economy.sellEnterpriseWarehouseGoods(
                    fixture.owner, fixture.enterpriseId, new ItemStack(Items.WHEAT),
                    "econgrowth:wheat", 5, CoreGoodCatalog.catalog(),
                    fixture.economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                    fixture.economy.enterpriseDirectSaleCommission(fixture.owner, fixture.enterpriseId), 0);

            assertTrue(result.accepted());
            assertEquals(Money.of(expectedFees[i]), result.commission(), tariffs[i].id());
        }
    }

    @Test
    void rejectedSaleRestoresWarehouseAndDoesNotCreditOrRecordSupply() {
        TestFixture fixture = fixture(100);
        Money balanceBefore = fixture.economy.balanceOfPlayer(fixture.owner);

        MarketTradeService.SaleResult result = fixture.economy.sellEnterpriseWarehouseGoods(
                fixture.owner, fixture.enterpriseId, new ItemStack(Items.WHEAT),
                "econgrowth:wheat", 5, CoreGoodCatalog.catalog(),
                fixture.economy.marketPriceBook(CoreGoodCatalog.catalog()).orElseThrow(),
                commission(), 0);

        assertFalse(result.accepted());
        assertEquals(MarketTradeService.Rejection.CASH_BUDGET, result.rejection());
        assertEquals(balanceBefore, fixture.economy.balanceOfPlayer(fixture.owner));
        assertEquals(10, fixture.warehouse.count(new ItemStack(Items.WHEAT)));
        assertEquals(0, fixture.economy.marketSignalsSnapshot()
                .getOrDefault("econgrowth:wheat", new ru.econgrowth.economy.market.MarketSignals.Signal(0, 0))
                .supply());
        assertEquals(Money.ZERO, fixture.economy.enterpriseDirectSaleTurnover());
        assertEquals(10, fixture.economy.marketPeriod().remainingDemand("econgrowth:wheat"));
    }

    private record TestFixture(
            EconomyState economy, UUID owner, UUID enterpriseId, EnterpriseWarehouse warehouse) {}
}

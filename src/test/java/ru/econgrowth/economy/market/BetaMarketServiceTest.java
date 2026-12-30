package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BetaMarketServiceTest {
    @Test
    void everyCoreGoodHasMarketBalanceAndPricePolicy() {
        var catalogIds = CoreGoodCatalog.catalog().all().stream()
                .map(GoodDefinition::id)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(42, catalogIds.size());
        assertEquals(catalogIds, BetaMarketService.balancedGoodIds());
    }

    @Test
    void olderWorldPriceBooksAreBackfilledWithoutResettingExistingQuotes() {
        var oldSnapshot = new MarketPriceBook.Snapshot(7, java.util.List.of(
                new MarketQuote("econgrowth:wheat", Money.of(222), 77),
                new MarketQuote("legacy:removed_good", Money.of(333), 55)));
        var allowances = CoreGoodCatalog.catalog().all().stream()
                .collect(java.util.stream.Collectors.toMap(
                        GoodDefinition::id, ignored -> 100L));

        MarketPriceBook migrated = BetaMarketService.migratePriceBook(
                oldSnapshot, java.util.Map.of("econgrowth:bricks", 31L), allowances);

        assertEquals(42, migrated.size());
        assertEquals(7, migrated.revision());
        assertEquals(Money.of(222), migrated.quote("econgrowth:wheat").orElseThrow().unitPrice());
        assertEquals(77, migrated.quote("econgrowth:wheat").orElseThrow().availableDemand());
        assertEquals(Money.of(650), migrated.quote("econgrowth:bricks").orElseThrow().unitPrice());
        assertEquals(31, migrated.quote("econgrowth:bricks").orElseThrow().availableDemand());
        assertTrue(migrated.quote("legacy:removed_good").isEmpty());
    }

    @Test
    void olderWorldDemandBucketsAreBackfilledWithoutResettingCashOrConsumedDemand() {
        var allowances = CoreGoodCatalog.catalog().all().stream()
                .collect(java.util.stream.Collectors.toMap(
                        GoodDefinition::id, ignored -> 100L));
        var oldPeriod = new MarketPeriod.Snapshot(
                java.util.Map.of("econgrowth:wheat", 5L, "legacy:removed_good", 9L),
                Money.of(777));

        MarketPeriod migrated = BetaMarketService.migrateMarketPeriod(oldPeriod, allowances);

        assertEquals(42, migrated.goodCount());
        assertEquals(5L, migrated.remainingDemand("econgrowth:wheat"));
        assertEquals(100L, migrated.remainingDemand("econgrowth:bricks"));
        assertEquals(Money.of(777), migrated.remainingCashBudget());
        assertEquals(0L, migrated.remainingDemand("legacy:removed_good"));
    }

    @Test
    void marketEventChangesOnlyAffectedGoodsPurchaseAllowances() {
        var base = java.util.Map.of(
                "econgrowth:wheat", 1_000L,
                "econgrowth:bread", 900L,
                "econgrowth:stone", 2_000L);
        var event = MarketEventCatalog.forPeriod(1);

        var adjusted = BetaMarketService.eventAdjustedAllowances(base, event);

        assertEquals(1_050L, adjusted.get("econgrowth:wheat"));
        assertEquals(927L, adjusted.get("econgrowth:bread"));
        assertEquals(2_000L, adjusted.get("econgrowth:stone"));
    }

    @Test
    void enterpriseDirectSaleUsesItsOwnDefaultEconomyTariff() {
        var policy = BetaMarketService.enterpriseDirectSaleCommission();

        assertEquals(400, policy.rateBasisPoints(Money.ZERO));
        assertEquals(400, policy.rateBasisPoints(Money.of(1_000_000)));
        assertEquals(Money.of(4), policy.fee(Money.of(100), Money.ZERO));
    }

    @Test
    void manualMarketTurnoverDiscountDoesNotLeakIntoEnterpriseDirectSales() {
        var manualPolicy = BetaMarketService.manualSaleCommission();
        var enterprisePolicy = BetaMarketService.enterpriseDirectSaleCommission();
        Money highTurnover = Money.of(1_000_000);

        assertEquals(250, manualPolicy.rateBasisPoints(highTurnover));
        assertEquals(400, enterprisePolicy.rateBasisPoints(highTurnover));
    }
}

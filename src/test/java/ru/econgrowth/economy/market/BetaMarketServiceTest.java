package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BetaMarketServiceTest {
    @Test
    void everyCoreGoodHasMarketBalanceAndPricePolicy() {
        var catalogIds = CoreGoodCatalog.catalog().all().stream()
                .map(GoodDefinition::id)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(17, catalogIds.size());
        assertEquals(catalogIds, BetaMarketService.balancedGoodIds());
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

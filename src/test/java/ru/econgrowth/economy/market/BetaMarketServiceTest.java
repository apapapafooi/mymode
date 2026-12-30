package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BetaMarketServiceTest {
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

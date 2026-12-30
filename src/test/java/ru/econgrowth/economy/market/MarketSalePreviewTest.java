package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarketSalePreviewTest {
    private static CommissionPolicy policy() {
        return new CommissionPolicy(
                List.of(
                        new CommissionPolicy.Tier(0, 400),
                        new CommissionPolicy.Tier(100, 250)),
                Money.of(1));
    }

    @Test
    void calculatesGrossCommissionAndNetWithoutMutatingMarket() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 20L), Money.of(500));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 15);

        MarketSalePreview.Result result = MarketSalePreview.calculate(
                quote, market, policy(), Money.ZERO, 5);

        assertTrue(result.accepted());
        assertEquals(Money.of(50), result.gross());
        assertEquals(Money.of(2), result.commission());
        assertEquals(Money.of(48), result.netProceeds());
        assertEquals(20, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(500), market.remainingCashBudget());
    }

    @Test
    void appliesLowerCommissionTierUsingRollingTurnover() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 20L), Money.of(500));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 20);

        MarketSalePreview.Result lowTurnover = MarketSalePreview.calculate(
                quote, market, policy(), Money.ZERO, 5);
        MarketSalePreview.Result highTurnover = MarketSalePreview.calculate(
                quote, market, policy(), Money.of(100), 5);

        assertEquals(Money.of(2), lowTurnover.commission());
        assertEquals(Money.of(2), highTurnover.commission());
        // A 2.5% fee on 50 rounds upward to 2 units; use a larger gross to
        // distinguish the tier while retaining integer-only accounting.
        MarketQuote largerQuote = new MarketQuote("minecraft:wheat", Money.of(100), 20);
        MarketPeriod largerMarket = new MarketPeriod(
                Map.of("minecraft:wheat", 20L), Money.of(5_000));
        MarketSalePreview.Result largerLow = MarketSalePreview.calculate(
                largerQuote, largerMarket, policy(), Money.ZERO, 5);
        MarketSalePreview.Result largerHigh = MarketSalePreview.calculate(
                largerQuote, largerMarket, policy(), Money.of(100), 5);
        assertEquals(Money.of(20), largerLow.commission());
        assertEquals(Money.of(13), largerHigh.commission());
    }

    @Test
    void respectsBothQuoteAndLiveMarketDemand() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 4L), Money.of(500));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 8);

        MarketSalePreview.Result result = MarketSalePreview.calculate(
                quote, market, policy(), Money.ZERO, 5);

        assertFalse(result.accepted());
        assertEquals(MarketSalePreview.Rejection.DEMAND_LIMIT, result.rejection());
        assertEquals(4, market.remainingDemand("minecraft:wheat"));
    }

    @Test
    void rejectsQuantityBeyondQuoteEvenWhenLiveDemandAllowsIt() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 20L), Money.of(500));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 3);

        MarketSalePreview.Result result = MarketSalePreview.calculate(
                quote, market, policy(), Money.ZERO, 4);

        assertEquals(MarketSalePreview.Rejection.DEMAND_LIMIT, result.rejection());
    }

    @Test
    void rejectsCashBudgetAndOverflowWithoutChangingMarket() {
        MarketPeriod lowBudget = new MarketPeriod(
                Map.of("minecraft:wheat", 20L), Money.of(49));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 10);

        assertEquals(MarketSalePreview.Rejection.CASH_BUDGET,
                MarketSalePreview.calculate(quote, lowBudget, policy(), Money.ZERO, 5).rejection());
        assertEquals(20, lowBudget.remainingDemand("minecraft:wheat"));

        MarketPeriod large = new MarketPeriod(
                Map.of("minecraft:wheat", Long.MAX_VALUE), Money.of(Long.MAX_VALUE));
        MarketQuote expensive = new MarketQuote(
                "minecraft:wheat", Money.of(Long.MAX_VALUE), Long.MAX_VALUE);
        assertEquals(MarketSalePreview.Rejection.AMOUNT_OVERFLOW,
                MarketSalePreview.calculate(
                        expensive, large, policy(), Money.ZERO, Long.MAX_VALUE).rejection());
        assertEquals(Long.MAX_VALUE, large.remainingDemand("minecraft:wheat"));
    }

    @Test
    void rejectsNonPositiveQuantity() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 20L), Money.of(500));
        MarketQuote quote = new MarketQuote("minecraft:wheat", Money.of(10), 10);

        assertEquals(MarketSalePreview.Rejection.INVALID_QUANTITY,
                MarketSalePreview.calculate(quote, market, policy(), Money.ZERO, 0).rejection());
    }
}

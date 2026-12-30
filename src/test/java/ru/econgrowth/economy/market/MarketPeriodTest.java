package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarketPeriodTest {
    @Test
    void saleConsumesDemandAndAggregateCashBudget() {
        MarketPeriod market = new MarketPeriod(
                Map.of("minecraft:wheat", 10L, "minecraft:iron_ingot", 5L),
                Money.of(100));

        MarketPeriod.SaleResult result = market.sell("minecraft:wheat", 4, Money.of(12));

        assertTrue(result.accepted());
        assertEquals(4, result.quantity());
        assertEquals(Money.of(48), result.gross());
        assertEquals(6, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(52), market.remainingCashBudget());
    }

    @Test
    void demandAndCashBudgetAreIndependentLimits() {
        MarketPeriod demandLimited = new MarketPeriod(Map.of("minecraft:wheat", 2L), Money.of(1000));
        assertEquals(MarketPeriod.Rejection.DEMAND_LIMIT,
                demandLimited.sell("minecraft:wheat", 3, Money.of(1)).rejection());
        assertEquals(2, demandLimited.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(1000), demandLimited.remainingCashBudget());

        MarketPeriod cashLimited = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(9));
        assertEquals(MarketPeriod.Rejection.CASH_BUDGET,
                cashLimited.sell("minecraft:wheat", 2, Money.of(5)).rejection());
        assertEquals(10, cashLimited.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(9), cashLimited.remainingCashBudget());
    }

    @Test
    void failedOrOverflowingSaleDoesNotMutateState() {
        MarketPeriod market = new MarketPeriod(
                Map.of("minecraft:diamond", Long.MAX_VALUE), Money.of(Long.MAX_VALUE));

        assertEquals(MarketPeriod.Rejection.AMOUNT_OVERFLOW,
                market.sell("minecraft:diamond", Long.MAX_VALUE, Money.of(2)).rejection());
        assertEquals(Long.MAX_VALUE, market.remainingDemand("minecraft:diamond"));
        assertEquals(Money.of(Long.MAX_VALUE), market.remainingCashBudget());
    }

    @Test
    void unknownGoodsAndInvalidQuantitiesAreRejected() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(100));

        assertEquals(MarketPeriod.Rejection.NO_MARKET_DEMAND,
                market.sell("minecraft:carrot", 1, Money.of(1)).rejection());
        assertEquals(MarketPeriod.Rejection.INVALID_REQUEST,
                market.sell("minecraft:wheat", 0, Money.of(1)).rejection());
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(100), market.remainingCashBudget());
    }

    @Test
    void snapshotRoundTripPreservesConsumedDemandAndCash() {
        MarketPeriod original = new MarketPeriod(
                Map.of("minecraft:wheat", 10L, "minecraft:iron_ingot", 5L), Money.of(100));
        assertTrue(original.sell("minecraft:wheat", 3, Money.of(7)).accepted());

        MarketPeriod restored = MarketPeriod.fromSnapshot(original.snapshot());

        assertEquals(7, restored.remainingDemand("minecraft:wheat"));
        assertEquals(5, restored.remainingDemand("minecraft:iron_ingot"));
        assertEquals(Money.of(79), restored.remainingCashBudget());
        assertTrue(restored.sell("minecraft:wheat", 2, Money.of(7)).accepted());
        assertEquals(5, restored.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(65), restored.remainingCashBudget());
    }

    @Test
    void snapshotDefensivelyCopiesAndValidatesDemand() {
        Map<String, Long> source = new java.util.HashMap<>();
        source.put("minecraft:wheat", 4L);
        MarketPeriod.Snapshot snapshot = new MarketPeriod.Snapshot(source, Money.of(20));
        source.put("minecraft:wheat", 0L);
        assertEquals(4L, snapshot.remainingDemand().get("minecraft:wheat"));
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.remainingDemand().put("minecraft:wheat", 0L));
        assertThrows(IllegalArgumentException.class,
                () -> new MarketPeriod.Snapshot(Map.of("minecraft:wheat", -1L), Money.of(1)));
    }

    @Test
    void snapshotCannotMutateMarketState() {
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(100));
        assertThrows(UnsupportedOperationException.class,
                () -> market.snapshotRemainingDemand().put("minecraft:wheat", 0L));
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
    }
}

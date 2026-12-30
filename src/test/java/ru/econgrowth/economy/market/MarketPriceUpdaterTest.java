package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarketPriceUpdaterTest {
    private static final MarketPriceUpdater.Policy POLICY =
            new MarketPriceUpdater.Policy(1, 1_000_000, 2_000, 500);

    private static MarketPriceUpdater.PriceSignal signal(
            long price, long demand, long supply, int event, long available) {
        return new MarketPriceUpdater.PriceSignal(
                new MarketQuote("econgrowth:wheat", Money.of(price), available),
                demand, supply, event);
    }

    @Test
    void strongerDemandRaisesPriceWithinConfiguredBound() {
        MarketQuote updated = MarketPriceUpdater.updateOne(signal(100, 300, 100, 0, 40), POLICY);
        assertEquals(Money.of(120), updated.unitPrice());
        assertEquals(40, updated.availableDemand());
    }

    @Test
    void strongerSupplyLowersPrice() {
        MarketQuote updated = MarketPriceUpdater.updateOne(signal(100, 100, 300, 0, 40), POLICY);
        assertEquals(Money.of(80), updated.unitPrice());
    }

    @Test
    void eventModifierIsCappedAndCombinedChangeIsBounded() {
        MarketQuote updated = MarketPriceUpdater.updateOne(signal(100, 1_000, 0, 50_000, 40), POLICY);
        assertEquals(Money.of(120), updated.unitPrice());
        MarketQuote down = MarketPriceUpdater.updateOne(signal(100, 0, 1_000, -50_000, 40), POLICY);
        assertEquals(Money.of(80), down.unitPrice());
    }

    @Test
    void noSignalsLeavesPriceStable() {
        MarketQuote updated = MarketPriceUpdater.updateOne(signal(77, 0, 0, 0, 19), POLICY);
        assertEquals(Money.of(77), updated.unitPrice());
    }

    @Test
    void priceFloorAndCeilingAreEnforced() {
        MarketQuote floor = MarketPriceUpdater.updateOne(signal(2, 0, 1_000, 0, 0), POLICY);
        assertEquals(Money.of(1), floor.unitPrice());
        var cappedPolicy = new MarketPriceUpdater.Policy(1, 105, 2_000, 500);
        MarketQuote ceiling = MarketPriceUpdater.updateOne(signal(100, 1_000, 0, 0, 0), cappedPolicy);
        assertEquals(Money.of(105), ceiling.unitPrice());
    }

    @Test
    void largeSignalsDoNotOverflow() {
        MarketQuote updated = MarketPriceUpdater.updateOne(
                signal(100, Long.MAX_VALUE, Long.MAX_VALUE / 2, 0, 3), POLICY);
        assertTrue(updated.unitPrice().units() > 100);
    }

    @Test
    void batchRejectsDuplicateGoodsAndReturnsImmutableResults() {
        var signal = signal(100, 10, 5, 0, 7);
        List<MarketQuote> result = MarketPriceUpdater.updateBatch(List.of(signal), POLICY);
        assertEquals(1, result.size());
        assertThrows(UnsupportedOperationException.class, () -> result.clear());
        assertThrows(IllegalArgumentException.class,
                () -> MarketPriceUpdater.updateBatch(List.of(signal, signal), POLICY));
    }

    @Test
    void rejectsInvalidSignalsAndPolicy() {
        assertThrows(IllegalArgumentException.class,
                () -> new MarketPriceUpdater.PriceSignal(
                        new MarketQuote("econgrowth:wheat", Money.of(1), 0), -1, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new MarketPriceUpdater.Policy(1, 100, 0, 0));
    }
}

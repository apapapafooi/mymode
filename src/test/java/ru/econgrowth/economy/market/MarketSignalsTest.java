package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarketSignalsTest {
    @Test
    void aggregatesCommittedDemandAndSupplyByGood() {
        MarketSignals signals = new MarketSignals(1_000);
        signals.recordDemand("econgrowth:wheat", 12);
        signals.recordDemand("econgrowth:wheat", 8);
        signals.recordSupply("econgrowth:wheat", 7);
        assertEquals(new MarketSignals.Signal(20, 7), signals.snapshot().get("econgrowth:wheat"));
    }

    @Test
    void countersAreCappedWithoutOverflow() {
        MarketSignals signals = new MarketSignals(100);
        signals.recordDemand("econgrowth:bread", Long.MAX_VALUE);
        signals.recordDemand("econgrowth:bread", 10);
        assertEquals(100, signals.snapshot().get("econgrowth:bread").demand());
    }

    @Test
    void windowCanBeResetAndSnapshotIsImmutable() {
        MarketSignals signals = new MarketSignals(100);
        signals.recordSupply("econgrowth:stone", 5);
        Map<String, MarketSignals.Signal> snapshot = signals.snapshot();
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        signals.beginNextWindow();
        assertTrue(signals.snapshot().isEmpty());
        assertEquals(5, snapshot.get("econgrowth:stone").supply());
    }

    @Test
    void marketPurchaseConsumesStockAndAddsDemandAtomically() {
        MarketSignals signals = new MarketSignals(100);
        signals.recordSupply("econgrowth:wheat", 30);

        assertTrue(signals.purchaseFromMarket("econgrowth:wheat", 12));
        assertEquals(new MarketSignals.Signal(12, 18), signals.snapshot().get("econgrowth:wheat"));
        assertFalse(signals.purchaseFromMarket("econgrowth:wheat", 19));
        assertEquals(new MarketSignals.Signal(12, 18), signals.snapshot().get("econgrowth:wheat"));
    }

    @Test
    void marketPurchaseRejectsDemandOverflowWithoutConsumingStock() {
        MarketSignals signals = new MarketSignals(20);
        signals.recordDemand("econgrowth:bread", 15);
        signals.recordSupply("econgrowth:bread", 10);

        assertFalse(signals.purchaseFromMarket("econgrowth:bread", 6));
        assertEquals(new MarketSignals.Signal(15, 10), signals.snapshot().get("econgrowth:bread"));
    }

    @Test
    void marketPurchaseCanBeRolledBackExactly() {
        MarketSignals signals = new MarketSignals(100);
        signals.recordSupply("econgrowth:stone", 25);
        assertTrue(signals.purchaseFromMarket("econgrowth:stone", 9));

        signals.rollbackMarketPurchase("econgrowth:stone", 9);

        assertEquals(new MarketSignals.Signal(0, 25), signals.snapshot().get("econgrowth:stone"));
    }

    @Test
    void snapshotRestoreValidatesCapAndIdentifiers() {
        var source = Map.of("econgrowth:iron", new MarketSignals.Signal(9, 4));
        MarketSignals restored = MarketSignals.fromSnapshot(20, source);
        assertEquals(source, restored.snapshot());
        assertThrows(IllegalArgumentException.class, () -> MarketSignals.fromSnapshot(
                5, source));
        assertThrows(IllegalArgumentException.class, () -> signalsBadId());
    }

    private static void signalsBadId() {
        MarketSignals.fromSnapshot(10, Map.of("bad", new MarketSignals.Signal(1, 1)));
    }
}

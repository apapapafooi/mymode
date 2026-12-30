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

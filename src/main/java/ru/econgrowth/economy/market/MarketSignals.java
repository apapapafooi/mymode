package ru.econgrowth.economy.market;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded aggregate demand/supply counters for the shared offline world market.
 * No NPC, entity, chunk or inventory scans are performed by this class.
 * Counters are explicitly recorded by committed economic operations.
 */
public final class MarketSignals {
    private final long maximumPerGood;
    private final Map<String, Counters> byGood = new HashMap<>();

    public MarketSignals(long maximumPerGood) {
        if (maximumPerGood <= 0) throw new IllegalArgumentException("Maximum signal must be positive");
        this.maximumPerGood = maximumPerGood;
    }

    public void recordDemand(String goodId, long amount) {
        record(goodId, amount, true);
    }

    public void recordSupply(String goodId, long amount) {
        record(goodId, amount, false);
    }

    /** Available abstract market stock for a good in the current pricing window. */
    public long availableSupply(String goodId) {
        validateGoodId(goodId);
        Counters counters = byGood.get(goodId);
        return counters == null ? 0L : counters.supply;
    }

    /**
     * Atomically turns available market supply into realized player demand.
     * Both counters are bounded; no stock is consumed if the demand window
     * cannot represent the corresponding purchase.
     */
    public boolean purchaseFromMarket(String goodId, long amount) {
        validateGoodId(goodId);
        if (amount <= 0) return false;
        Counters counters = byGood.get(goodId);
        if (counters == null || counters.supply < amount
                || amount > maximumPerGood - counters.demand) {
            return false;
        }
        counters.supply -= amount;
        counters.demand += amount;
        return true;
    }

    /** Exact inverse used only if the inventory adapter cannot complete insertion. */
    public void rollbackMarketPurchase(String goodId, long amount) {
        validateGoodId(goodId);
        if (amount <= 0) throw new IllegalArgumentException("Rollback amount must be positive");
        Counters counters = byGood.get(goodId);
        if (counters == null || counters.demand < amount
                || amount > maximumPerGood - counters.supply) {
            throw new IllegalStateException("Cannot roll back market purchase counters");
        }
        counters.demand -= amount;
        counters.supply += amount;
    }

    private void record(String goodId, long amount, boolean demand) {
        validateGoodId(goodId);
        if (amount <= 0) throw new IllegalArgumentException("Signal amount must be positive");
        Counters counters = byGood.computeIfAbsent(goodId, ignored -> new Counters());
        if (demand) counters.demand = saturatingAdd(counters.demand, amount);
        else counters.supply = saturatingAdd(counters.supply, amount);
    }

    /** Returns an immutable signal snapshot for one price-update batch. */
    public Map<String, Signal> snapshot() {
        Map<String, Signal> copy = new HashMap<>();
        byGood.forEach((id, counters) -> copy.put(id, new Signal(counters.demand, counters.supply)));
        return Collections.unmodifiableMap(copy);
    }

    /** Clears only the completed aggregation window; no history is retained. */
    public void beginNextWindow() {
        byGood.clear();
    }

    public static MarketSignals fromSnapshot(long maximumPerGood, Map<String, Signal> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        MarketSignals restored = new MarketSignals(maximumPerGood);
        snapshot.forEach((id, signal) -> {
            validateGoodId(id);
            Objects.requireNonNull(signal, "signal");
            if (signal.demand() > maximumPerGood || signal.supply() > maximumPerGood) {
                throw new IllegalArgumentException("Persisted market signal exceeds configured cap");
            }
            Counters counters = new Counters();
            counters.demand = signal.demand();
            counters.supply = signal.supply();
            restored.byGood.put(id, counters);
        });
        return restored;
    }

    public long maximumPerGood() {
        return maximumPerGood;
    }

    private long saturatingAdd(long current, long amount) {
        if (current >= maximumPerGood || amount >= maximumPerGood - current) return maximumPerGood;
        return current + amount;
    }

    private static void validateGoodId(String id) {
        if (id == null || id.isBlank() || id.length() > 256 || !id.contains(":")) {
            throw new IllegalArgumentException("Good id must be namespaced");
        }
    }

    private static final class Counters {
        private long demand;
        private long supply;
    }

    public record Signal(long demand, long supply) {
        public Signal {
            if (demand < 0 || supply < 0) throw new IllegalArgumentException("Signals cannot be negative");
        }
    }
}

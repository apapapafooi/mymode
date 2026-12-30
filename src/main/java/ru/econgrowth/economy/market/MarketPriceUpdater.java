package ru.econgrowth.economy.market;

import ru.econgrowth.economy.money.Money;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic, batch-oriented price updater.
 *
 * <p>It consumes aggregate demand/supply signals; it never scans entities,
 * inventories, chunks or individual NPCs. All tuning values are supplied by
 * the caller so this engine does not silently establish unapproved balance.</p>
 */
public final class MarketPriceUpdater {
    private static final BigInteger BASIS_POINTS = BigInteger.valueOf(10_000);

    private MarketPriceUpdater() {}

    public static List<MarketQuote> updateBatch(List<PriceSignal> signals, Policy policy) {
        Objects.requireNonNull(signals, "signals");
        Objects.requireNonNull(policy, "policy");
        List<MarketQuote> updated = new ArrayList<>(signals.size());
        Set<String> seen = new HashSet<>();
        for (PriceSignal signal : signals) {
            Objects.requireNonNull(signal, "signal");
            if (!seen.add(signal.currentQuote().goodId())) {
                throw new IllegalArgumentException("Duplicate price signal: " + signal.currentQuote().goodId());
            }
            updated.add(updateOne(signal, policy));
        }
        return List.copyOf(updated);
    }

    public static MarketQuote updateOne(PriceSignal signal, Policy policy) {
        Objects.requireNonNull(signal, "signal");
        Objects.requireNonNull(policy, "policy");

        BigInteger demand = BigInteger.valueOf(signal.demandSignal());
        BigInteger supply = BigInteger.valueOf(signal.supplySignal());
        BigInteger total = demand.add(supply);

        long pressureChange = 0;
        if (total.signum() > 0) {
            BigInteger difference = demand.subtract(supply);
            pressureChange = difference
                    .multiply(BigInteger.valueOf(policy.maximumChangeBasisPoints()))
                    .divide(total)
                    .longValueExact();
        }

        long eventChange = Math.max(-policy.maximumEventModifierBasisPoints(),
                Math.min(policy.maximumEventModifierBasisPoints(), signal.eventModifierBasisPoints()));
        long combinedChange = Math.max(-policy.maximumChangeBasisPoints(),
                Math.min(policy.maximumChangeBasisPoints(), pressureChange + eventChange));

        BigInteger adjusted = BigInteger.valueOf(signal.currentQuote().unitPrice().units())
                .multiply(BASIS_POINTS.add(BigInteger.valueOf(combinedChange)))
                .divide(BASIS_POINTS);
        long price = adjusted.max(BigInteger.valueOf(policy.minimumPriceUnits()))
                .min(BigInteger.valueOf(policy.maximumPriceUnits()))
                .longValueExact();

        return new MarketQuote(signal.currentQuote().goodId(), Money.of(price),
                signal.currentQuote().availableDemand());
    }

    /** Aggregate signals are sampled once per scheduled market update. */
    public record PriceSignal(
            MarketQuote currentQuote,
            long demandSignal,
            long supplySignal,
            int eventModifierBasisPoints) {
        public PriceSignal {
            Objects.requireNonNull(currentQuote, "currentQuote");
            if (demandSignal < 0 || supplySignal < 0) {
                throw new IllegalArgumentException("Demand and supply signals must be non-negative");
            }
        }
    }

    /** Explicit tuning boundary; no default economy balance is implied. */
    public record Policy(
            long minimumPriceUnits,
            long maximumPriceUnits,
            int maximumChangeBasisPoints,
            int maximumEventModifierBasisPoints) {
        public Policy {
            if (minimumPriceUnits <= 0 || maximumPriceUnits < minimumPriceUnits
                    || maximumChangeBasisPoints <= 0 || maximumChangeBasisPoints > 9_000
                    || maximumEventModifierBasisPoints < 0
                    || maximumEventModifierBasisPoints > maximumChangeBasisPoints) {
                throw new IllegalArgumentException("Invalid market price policy");
            }
        }
    }
}

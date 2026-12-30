package ru.econgrowth.economy.market;

import ru.econgrowth.economy.money.Money;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Mutable accounting for one shared global-market period.
 *
 * <p>All methods are intended to be called on the logical server thread.
 * This class deliberately does not decide how prices, demand allowances or
 * the cash budget are generated. Those values are supplied by market policy.</p>
 */
public final class MarketPeriod {
    private final Map<String, GoodDemand> demandByGood;
    private Money remainingCashBudget;

    public MarketPeriod(Map<String, Long> demandAllowances, Money cashBudget) {
        Objects.requireNonNull(demandAllowances, "demandAllowances");
        this.remainingCashBudget = Objects.requireNonNull(cashBudget, "cashBudget");
        Map<String, GoodDemand> copy = new HashMap<>();
        demandAllowances.forEach((goodId, amount) -> {
            validateGoodId(goodId);
            if (amount == null || amount < 0) {
                throw new IllegalArgumentException("Demand allowance must be non-negative");
            }
            if (copy.put(goodId, new GoodDemand(amount)) != null) {
                throw new IllegalArgumentException("Duplicate good: " + goodId);
            }
        });
        this.demandByGood = copy;
    }

    /** Restores a market period from a validated immutable persistence snapshot. */
    public static MarketPeriod fromSnapshot(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        return new MarketPeriod(snapshot.remainingDemand(), snapshot.remainingCashBudget());
    }

    /** Returns an immutable snapshot suitable for world persistence. */
    public Snapshot snapshot() {
        return new Snapshot(snapshotRemainingDemand(), remainingCashBudget);
    }

    /**
     * Attempts to sell goods to the shared market.
     * Both per-good demand and the aggregate cash budget are consumed atomically.
     */
    public SaleResult sell(String goodId, long quantity, Money unitPrice) {
        validateGoodId(goodId);
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (quantity <= 0 || unitPrice.units() <= 0) {
            return SaleResult.rejected(Rejection.INVALID_REQUEST);
        }

        GoodDemand demand = demandByGood.get(goodId);
        if (demand == null) {
            return SaleResult.rejected(Rejection.NO_MARKET_DEMAND);
        }
        if (quantity > demand.remaining) {
            return SaleResult.rejected(Rejection.DEMAND_LIMIT);
        }

        final Money gross;
        try {
            gross = unitPrice.multipliedBy(quantity);
        } catch (ArithmeticException exception) {
            return SaleResult.rejected(Rejection.AMOUNT_OVERFLOW);
        }

        if (gross.units() > remainingCashBudget.units()) {
            return SaleResult.rejected(Rejection.CASH_BUDGET);
        }

        // Mutate only after every validation and checked calculation succeeded.
        demand.remaining -= quantity;
        remainingCashBudget = remainingCashBudget.minus(gross);
        return SaleResult.accepted(quantity, gross);
    }

    public long remainingDemand(String goodId) {
        GoodDemand demand = demandByGood.get(goodId);
        return demand == null ? 0L : demand.remaining;
    }

    public Money remainingCashBudget() {
        return remainingCashBudget;
    }

    /** Number of goods with an installed demand bucket; used for cheap catalogue migration checks. */
    public int goodCount() {
        return demandByGood.size();
    }

    public Map<String, Long> snapshotRemainingDemand() {
        Map<String, Long> snapshot = new HashMap<>();
        demandByGood.forEach((id, demand) -> snapshot.put(id, demand.remaining));
        return Collections.unmodifiableMap(snapshot);
    }

    public record Snapshot(Map<String, Long> remainingDemand, Money remainingCashBudget) {
        public Snapshot {
            Objects.requireNonNull(remainingDemand, "remainingDemand");
            Objects.requireNonNull(remainingCashBudget, "remainingCashBudget");
            Map<String, Long> copy = new HashMap<>();
            remainingDemand.forEach((goodId, amount) -> {
                validateGoodId(goodId);
                if (amount == null || amount < 0) {
                    throw new IllegalArgumentException("Remaining demand must be non-negative");
                }
                if (copy.put(goodId, amount) != null) {
                    throw new IllegalArgumentException("Duplicate good: " + goodId);
                }
            });
            remainingDemand = Collections.unmodifiableMap(copy);
        }
    }

    private static void validateGoodId(String goodId) {
        if (goodId == null || goodId.isBlank() || goodId.length() > 256
                || !goodId.contains(":")) {
            throw new IllegalArgumentException("Good id must be a namespaced identifier");
        }
    }

    private static final class GoodDemand {
        private long remaining;

        private GoodDemand(long remaining) {
            this.remaining = remaining;
        }
    }

    public enum Rejection {
        INVALID_REQUEST,
        NO_MARKET_DEMAND,
        DEMAND_LIMIT,
        CASH_BUDGET,
        AMOUNT_OVERFLOW
    }

    public record SaleResult(boolean accepted, long quantity, Money gross, Rejection rejection) {
        private static SaleResult accepted(long quantity, Money gross) {
            return new SaleResult(true, quantity, gross, null);
        }

        private static SaleResult rejected(Rejection rejection) {
            return new SaleResult(false, 0, Money.ZERO, rejection);
        }
    }
}

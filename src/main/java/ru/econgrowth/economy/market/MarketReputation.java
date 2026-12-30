package ru.econgrowth.economy.market;

import ru.econgrowth.economy.money.Money;

import java.math.BigInteger;

/**
 * Persistent market standing earned through fulfilled delivery contracts.
 * Progress is deliberately compact: no per-trade history or ticking simulation.
 */
public record MarketReputation(long points, long completedContracts, int currentStreak, long lastCompletedDay) {
    public static final MarketReputation NEWCOMER = new MarketReputation(0, 0, 0, -1);

    public MarketReputation {
        if (points < 0 || completedContracts < 0 || currentStreak < 0 || lastCompletedDay < -1
                || (completedContracts == 0) != (lastCompletedDay == -1)
                || (completedContracts == 0 && (currentStreak != 0 || points != 0))
                || (completedContracts > 0 && (currentStreak == 0 || points == 0))) {
            throw new IllegalArgumentException("Invalid market reputation");
        }
    }

    /** Records at most one progression step per strictly increasing in-game day. */
    public MarketReputation recordCompletion(long day) {
        if (day < 0) throw new IllegalArgumentException("Day cannot be negative");
        if (day <= lastCompletedDay) return this;
        int nextStreak = lastCompletedDay == day - 1
                ? (currentStreak == Integer.MAX_VALUE ? Integer.MAX_VALUE : currentStreak + 1)
                : 1;
        long pointsEarned = 100L + Math.min(nextStreak, 10) * 10L;
        return new MarketReputation(saturatingAdd(points, pointsEarned),
                saturatingAdd(completedContracts, 1), nextStreak, day);
    }

    /** Five reputation ranks, each requiring five ordinary completed contracts. */
    public int rank() {
        return (int) Math.min(5, points / 500);
    }

    public String rankId() {
        return switch (rank()) {
            case 0 -> "newcomer";
            case 1 -> "supplier";
            case 2 -> "trader";
            case 3 -> "partner";
            case 4 -> "magnate";
            default -> "legend";
        };
    }

    /** Rank and short streak bonuses increase the next contract reward by at most 20%. */
    public int nextRewardBonusBasisPoints() {
        return rank() * 300 + Math.min(currentStreak, 5) * 100;
    }

    public Money applyRewardBonus(Money baseReward) {
        if (baseReward == null) throw new NullPointerException("baseReward");
        BigInteger adjusted = BigInteger.valueOf(baseReward.units())
                .multiply(BigInteger.valueOf(10_000L + nextRewardBonusBasisPoints()))
                .divide(BigInteger.valueOf(10_000L));
        if (adjusted.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
            throw new ArithmeticException("Market reputation reward overflow");
        }
        return Money.of(adjusted.longValueExact());
    }

    private static long saturatingAdd(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}

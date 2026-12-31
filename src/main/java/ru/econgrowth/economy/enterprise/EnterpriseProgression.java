package ru.econgrowth.economy.enterprise;

/**
 * Lightweight, save-derived development milestones for an enterprise.
 *
 * Milestones are calculated from the already persisted lifetime business counters:
 * no extra NBT state, claim flags, ticking tasks, or reward exploits are introduced.
 */
public final class EnterpriseProgression {
    private static final long[] CYCLE_TARGETS = {10, 50, 200, 1_000};
    private static final long[] SALES_TARGETS = {128, 1_024, 8_192, 65_536};
    private static final long[] PROFIT_TARGETS = {10_000, 100_000, 1_000_000, 10_000_000};

    private EnterpriseProgression() {}

    public record Track(long current, long target, int completed, int total) {
        public Track {
            if (current < 0 || target <= 0 || completed < 0 || total <= 0 || completed > total) {
                throw new IllegalArgumentException("Invalid enterprise progression track");
            }
        }

        public int percent() {
            if (completed == total) return 100;
            return java.math.BigInteger.valueOf(current).multiply(java.math.BigInteger.valueOf(100))
                    .divide(java.math.BigInteger.valueOf(target)).min(java.math.BigInteger.valueOf(99)).intValue();
        }

        public long remaining() {
            return Math.max(0, target - current);
        }
    }

    public record Overview(Track production, Track sales, Track profit, int mastery) {}

    public static Overview evaluate(EnterpriseBusinessStats stats) {
        if (stats == null) throw new NullPointerException("stats");
        Track production = track(stats.completedCycles(), CYCLE_TARGETS);
        Track sales = track(stats.soldItems(), SALES_TARGETS);
        Track profit = track(Math.max(0, stats.netResultUnits()), PROFIT_TARGETS);
        int mastery = production.completed() + sales.completed() + profit.completed();
        return new Overview(production, sales, profit, mastery);
    }

    private static Track track(long value, long[] targets) {
        int completed = 0;
        for (long target : targets) {
            if (value < target) break;
            completed++;
        }
        long target = completed == targets.length ? targets[targets.length - 1]
                : targets[completed];
        return new Track(value, target, completed, targets.length);
    }
}

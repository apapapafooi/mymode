package ru.econgrowth.economy.enterprise;

public final class EmpireProgression {
    private static final long[] ENTERPRISE_TARGETS = {1, 3, 5, 10};
    private static final long[] CYCLE_TARGETS = {10, 100, 500, 2_000};
    private static final long[] TURNOVER_TARGETS = {100_000, 1_000_000, 10_000_000, 100_000_000};

    private EmpireProgression() {}

    public record Track(long current, long target, int completed, int total) {
        public int percent() {
            if (completed >= total) return 100;
            return java.math.BigInteger.valueOf(current).multiply(java.math.BigInteger.valueOf(100))
                    .divide(java.math.BigInteger.valueOf(target))
                    .min(java.math.BigInteger.valueOf(99)).intValue();
        }
        public long remaining() { return Math.max(0, target - current); }
    }

    public record Overview(Track expansion, Track operations, Track turnover, int level, String title) {}

    public static Overview evaluate(EnterprisePortfolioStats portfolio) {
        if (portfolio == null) throw new NullPointerException("portfolio");
        Track expansion = track(portfolio.enterpriseCount(), ENTERPRISE_TARGETS);
        Track operations = track(portfolio.completedCycles(), CYCLE_TARGETS);
        Track turnover = track(Math.max(0, portfolio.netSalesUnits()), TURNOVER_TARGETS);
        int score = expansion.completed() + operations.completed() + turnover.completed();
        String title = switch (score / 2) {
            case 0 -> "Начинающий владелец";
            case 1 -> "Предприниматель";
            case 2 -> "Управляющий";
            case 3 -> "Промышленник";
            case 4 -> "Крупный бизнес";
            case 5 -> "Магнат";
            default -> "Экономическая империя";
        };
        return new Overview(expansion, operations, turnover, 1 + score, title);
    }

    private static Track track(long value, long[] targets) {
        int completed = 0;
        for (long target : targets) {
            if (value < target) break;
            completed++;
        }
        long target = completed == targets.length ? targets[targets.length - 1] : targets[completed];
        return new Track(value, target, completed, targets.length);
    }
}

package ru.econgrowth.economy.commission;

import ru.econgrowth.economy.money.Money;

import java.util.EnumMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Tracks successful monetary turnover by operation category over a rolling
 * window of in-game days. This class deliberately does not choose fee rates
 * or turnover thresholds.
 *
 * <p>All methods are intended to run on the logical server thread.</p>
 */
public final class RollingTurnover {
    public static final long DEFAULT_WINDOW_DAYS = 30;

    private final long windowDays;
    private final Map<Category, NavigableMap<Long, Money>> dailyTurnover =
            new EnumMap<>(Category.class);
    private long currentDay;

    public RollingTurnover(long initialDay) {
        this(initialDay, DEFAULT_WINDOW_DAYS);
    }

    public RollingTurnover(long initialDay, long windowDays) {
        if (initialDay < 0) {
            throw new IllegalArgumentException("Initial day cannot be negative");
        }
        if (windowDays <= 0) {
            throw new IllegalArgumentException("Window must contain at least one day");
        }
        this.currentDay = initialDay;
        this.windowDays = windowDays;
        for (Category category : Category.values()) {
            dailyTurnover.put(category, new TreeMap<>());
        }
    }

    /**
     * Advances the accounting clock and removes entries outside the window.
     * Time is monotonic; server shutdown naturally pauses this in-game clock.
     */
    public void advanceTo(long inGameDay) {
        if (inGameDay < currentDay) {
            throw new IllegalArgumentException("In-game day cannot move backwards");
        }
        currentDay = inGameDay;
        long firstIncludedDay = firstIncludedDay();
        for (NavigableMap<Long, Money> entries : dailyTurnover.values()) {
            entries.headMap(firstIncludedDay, false).clear();
        }
    }

    /**
     * Records the value of a successfully completed operation.
     * Callers must invoke this only after the underlying transaction commits.
     */
    public void recordSuccessful(Category category, long inGameDay, Money value) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(value, "value");
        if (value.isZero()) {
            throw new IllegalArgumentException("Turnover value must be positive");
        }
        advanceTo(inGameDay);
        NavigableMap<Long, Money> entries = dailyTurnover.get(category);
        entries.merge(inGameDay, value, Money::plus);
    }

    public Money turnover(Category category) {
        Objects.requireNonNull(category, "category");
        NavigableMap<Long, Money> entries = dailyTurnover.get(category);
        Money total = Money.ZERO;
        for (Money value : entries.tailMap(firstIncludedDay(), true).values()) {
            total = total.plus(value);
        }
        return total;
    }

    public long currentDay() {
        return currentDay;
    }

    public long windowDays() {
        return windowDays;
    }

    private long firstIncludedDay() {
        return currentDay >= windowDays - 1 ? currentDay - windowDays + 1 : 0;
    }

    public enum Category {
        MANUAL_MARKET_SALE,
        ENTERPRISE_INPUT_PURCHASE,
        ENTERPRISE_DIRECT_SALE
    }
}

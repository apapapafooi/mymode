package ru.econgrowth.economy.commission;

import ru.econgrowth.economy.money.Money;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Tracks successful monetary turnover by operation category over a rolling
 * window of in-game days.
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
        // World time may be moved backwards by commands or save restoration.
        // Keep the accounting clock monotonic rather than breaking later transactions.
        if (inGameDay <= currentDay) {
            return;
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
        entries.merge(currentDay, value, Money::plus);
    }

    /**
     * Checks whether a successful operation can be recorded without mutating
     * the clock or buckets. Call before committing a multi-part transaction.
     */
    public void validateRecord(Category category, long inGameDay, Money value) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(value, "value");
        if (value.isZero()) {
            throw new IllegalArgumentException("Turnover value must be positive");
        }
        long effectiveDay = Math.max(currentDay, inGameDay);
        long firstIncluded = effectiveDay >= windowDays - 1
                ? effectiveDay - windowDays + 1 : 0;
        Money total = value;
        NavigableMap<Long, Money> entries = dailyTurnover.get(category);
        for (Map.Entry<Long, Money> entry : entries.tailMap(firstIncluded, true).entrySet()) {
            if (entry.getKey() <= effectiveDay) {
                total = total.plus(entry.getValue());
            }
        }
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

    /** Returns a deeply immutable snapshot suitable for persistence or testing. */
    public Snapshot snapshot() {
        Map<Category, Map<Long, Money>> copy = new EnumMap<>(Category.class);
        dailyTurnover.forEach((category, entries) ->
                copy.put(category, Map.copyOf(entries)));
        return new Snapshot(currentDay, windowDays, copy);
    }

    /** Restores trusted persisted data while revalidating all invariants. */
    public static RollingTurnover fromSnapshot(Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        RollingTurnover restored = new RollingTurnover(
                snapshot.currentDay(), snapshot.windowDays());
        long firstIncludedDay = restored.firstIncludedDay();
        snapshot.dailyTurnover().forEach((category, entries) -> {
            Objects.requireNonNull(category, "snapshot category");
            entries.forEach((day, value) -> {
                if (day == null || day < firstIncludedDay || day > snapshot.currentDay()) {
                    throw new IllegalArgumentException("Turnover day is outside the rolling window");
                }
                if (value == null || value.isZero()) {
                    throw new IllegalArgumentException("Persisted turnover must be positive");
                }
                restored.dailyTurnover.get(category).put(day, value);
            });
        });
        return restored;
    }

    private long firstIncludedDay() {
        return currentDay >= windowDays - 1 ? currentDay - windowDays + 1 : 0;
    }

    public enum Category {
        MANUAL_MARKET_SALE,
        ENTERPRISE_INPUT_PURCHASE,
        ENTERPRISE_DIRECT_SALE
    }

    public record Snapshot(
            long currentDay,
            long windowDays,
            Map<Category, Map<Long, Money>> dailyTurnover) {
        public Snapshot {
            if (currentDay < 0 || windowDays <= 0) {
                throw new IllegalArgumentException("Invalid turnover snapshot clock");
            }
            Objects.requireNonNull(dailyTurnover, "dailyTurnover");
            Map<Category, Map<Long, Money>> copy = new EnumMap<>(Category.class);
            dailyTurnover.forEach((category, entries) -> {
                Objects.requireNonNull(category, "snapshot category");
                Objects.requireNonNull(entries, "snapshot entries");
                copy.put(category, Collections.unmodifiableMap(new HashMap<>(entries)));
            });
            dailyTurnover = Collections.unmodifiableMap(copy);
        }
    }
}

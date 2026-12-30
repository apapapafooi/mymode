package ru.econgrowth.economy.money;

/**
 * An exact, non-negative monetary amount in the economy's smallest
 * internal accounting unit.
 *
 * This type deliberately has no currency name, display format, exchange
 * rate, or denomination conversion. Those rules have not been selected yet.
 * Floating-point values must not be used for persistent money state.
 */
public record Money(long units) implements Comparable<Money> {
    public static final Money ZERO = new Money(0);

    public Money {
        if (units < 0) {
            throw new IllegalArgumentException("Money cannot be negative");
        }
    }

    public static Money of(long units) {
        return units == 0 ? ZERO : new Money(units);
    }

    public Money plus(Money other) {
        return of(Math.addExact(units, other.units));
    }

    public Money minus(Money other) {
        if (other.units > units) {
            throw new IllegalArgumentException("Insufficient money");
        }
        return of(units - other.units);
    }

    public Money multipliedBy(long quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative");
        }
        return of(Math.multiplyExact(units, quantity));
    }

    public boolean isZero() {
        return units == 0;
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(units, other.units);
    }
}

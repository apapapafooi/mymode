package ru.econgrowth.economy.market;

import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/**
 * A stable market offer for one good during the current pricing period.
 * The quote is data only; it does not reserve demand or cash budget.
 */
public record MarketQuote(String goodId, Money unitPrice, long availableDemand) {
    public MarketQuote {
        if (goodId == null || goodId.isBlank() || goodId.length() > 256 || !goodId.contains(":")) {
            throw new IllegalArgumentException("Good id must be a namespaced identifier");
        }
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (unitPrice.isZero()) {
            throw new IllegalArgumentException("Unit price must be positive");
        }
        if (availableDemand < 0) {
            throw new IllegalArgumentException("Available demand cannot be negative");
        }
    }
}

package ru.econgrowth.economy.market;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable snapshot of market prices and displayed demand for one pricing
 * revision. Replacing the book is an explicit batch operation; trades do not
 * recalculate prices.
 */
public final class MarketPriceBook {
    private final long revision;
    private final Map<String, MarketQuote> quotes;

    public MarketPriceBook(long revision, GoodCatalog catalog, Collection<MarketQuote> quotes) {
        if (revision < 0) {
            throw new IllegalArgumentException("Revision cannot be negative");
        }
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(quotes, "quotes");

        Map<String, MarketQuote> copy = new LinkedHashMap<>();
        for (MarketQuote quote : quotes) {
            Objects.requireNonNull(quote, "quote");
            if (catalog.findGood(quote.goodId()).isEmpty()) {
                throw new IllegalArgumentException("Quote references unknown good: " + quote.goodId());
            }
            if (copy.putIfAbsent(quote.goodId(), quote) != null) {
                throw new IllegalArgumentException("Duplicate quote: " + quote.goodId());
            }
        }

        this.revision = revision;
        this.quotes = Collections.unmodifiableMap(copy);
    }

    public Snapshot snapshot() {
        return new Snapshot(revision, java.util.List.copyOf(quotes.values()));
    }

    public static MarketPriceBook fromSnapshot(GoodCatalog catalog, Snapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        return new MarketPriceBook(snapshot.revision(), catalog, snapshot.quotes());
    }

    public record Snapshot(long revision, java.util.List<MarketQuote> quotes) {
        public Snapshot {
            if (revision < 0) {
                throw new IllegalArgumentException("Revision cannot be negative");
            }
            Objects.requireNonNull(quotes, "quotes");
            quotes = java.util.List.copyOf(quotes);
        }
    }

    public long revision() {
        return revision;
    }

    public Optional<MarketQuote> quote(String goodId) {
        return Optional.ofNullable(quotes.get(goodId));
    }

    public Collection<MarketQuote> all() {
        return quotes.values();
    }

    public int size() {
        return quotes.size();
    }
}

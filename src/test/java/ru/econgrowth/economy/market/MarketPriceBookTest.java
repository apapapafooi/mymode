package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarketPriceBookTest {
    private static GoodCatalog catalog() {
        return GoodCatalog.of(List.of(
                new GoodDefinition("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.wheat"),
                new GoodDefinition("econgrowth:iron", "minecraft:iron_ingot", "item.econgrowth.iron")));
    }

    @Test
    void storesQuotesAsImmutableRevisionedSnapshot() {
        MarketQuote wheat = new MarketQuote("econgrowth:wheat", Money.of(12), 500);
        MarketPriceBook book = new MarketPriceBook(4, catalog(), List.of(wheat));

        assertEquals(4, book.revision());
        assertEquals(wheat, book.quote("econgrowth:wheat").orElseThrow());
        assertTrue(book.quote("econgrowth:iron").isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> book.all().clear());
    }

    @Test
    void rejectsUnknownAndDuplicateQuotes() {
        assertThrows(IllegalArgumentException.class, () -> new MarketPriceBook(1, catalog(), List.of(
                new MarketQuote("econgrowth:unknown", Money.of(1), 1))));

        MarketQuote quote = new MarketQuote("econgrowth:wheat", Money.of(12), 500);
        assertThrows(IllegalArgumentException.class,
                () -> new MarketPriceBook(1, catalog(), List.of(quote, quote)));
    }

    @Test
    void rejectsInvalidQuoteValuesAndRevision() {
        assertThrows(IllegalArgumentException.class,
                () -> new MarketQuote("econgrowth:wheat", Money.ZERO, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new MarketQuote("econgrowth:wheat", Money.of(1), -1));
        assertThrows(IllegalArgumentException.class,
                () -> new MarketPriceBook(-1, catalog(), List.of()));
    }
}

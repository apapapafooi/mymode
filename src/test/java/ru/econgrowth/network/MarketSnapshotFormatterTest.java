package ru.econgrowth.network;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.money.Money;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarketSnapshotFormatterTest {
    @Test
    void formatsPricesAndLiveRemainingDemand() {
        MarketPriceBook.Snapshot prices = new MarketPriceBook.Snapshot(3, List.of(
                new MarketQuote("econgrowth:wheat", Money.of(12), 500)));
        MarketPeriod period = new MarketPeriod(Map.of("econgrowth:wheat", 120L), Money.of(900));

        String result = MarketSnapshotFormatter.format(prices, period);

        assertTrue(result.contains("ревизия 3"));
        assertTrue(result.contains("Пшеница"));
        assertTrue(result.contains("0.12 мон."));
        assertTrue(result.contains("лимит спроса: 120"));
        assertTrue(result.contains("9.00 мон."));
    }

    @Test
    void includesUpcomingMarketEventsWhenPeriodIsKnown() {
        MarketPriceBook.Snapshot prices = new MarketPriceBook.Snapshot(3, List.of(
                new MarketQuote("econgrowth:wheat", Money.of(12), 500)));
        MarketPeriod period = new MarketPeriod(Map.of("econgrowth:wheat", 120L), Money.of(900));

        String result = MarketSnapshotFormatter.format(prices, period, Map.of(), 0L);

        assertTrue(result.contains("ПРОГНОЗ РЫНКА"));
        assertTrue(result.contains("Период 1: Неурожай"));
        assertTrue(result.contains("Период 2: Строительный бум"));
    }

    @Test
    void showsAggregateMarketPressureForPlanning() {
        MarketPriceBook.Snapshot prices = new MarketPriceBook.Snapshot(4, List.of(
                new MarketQuote("econgrowth:wheat", Money.of(12), 500),
                new MarketQuote("econgrowth:bread", Money.of(20), 300)));
        MarketPeriod period = new MarketPeriod(Map.of(
                "econgrowth:wheat", 120L, "econgrowth:bread", 80L), Money.of(900));
        Map<String, ru.econgrowth.economy.market.MarketSignals.Signal> signals = Map.of(
                "econgrowth:wheat", new ru.econgrowth.economy.market.MarketSignals.Signal(900, 400),
                "econgrowth:bread", new ru.econgrowth.economy.market.MarketSignals.Signal(300, 700));

        String result = MarketSnapshotFormatter.format(prices, period, signals);

        assertTrue(result.contains("спрос выше предложения"));
        assertTrue(result.contains("избыток предложения"));
        assertTrue(result.contains("лимит спроса"));
    }

    @Test
    void includesAllFortyTwoReleaseGoodsWithStableItemIdentifiers() {
        var catalog = ru.econgrowth.economy.market.CoreGoodCatalog.catalog();
        List<MarketQuote> quotes = catalog.all().stream()
                .map(good -> new MarketQuote(good.id(), Money.of(100), 1_000))
                .toList();
        Map<String, Long> demand = new HashMap<>();
        catalog.all().forEach(good -> demand.put(good.id(), 1_000L));
        var prices = new MarketPriceBook.Snapshot(9, quotes);
        var period = new MarketPeriod(demand, Money.of(1_000_000));

        String result = MarketSnapshotFormatter.format(prices, period);

        assertEquals(42, catalog.size());
        for (var good : catalog.all()) {
            assertTrue(result.contains(good.id() + "\\t" + good.itemId()),
                    "Missing selectable market item " + good.id());
        }
        assertTrue(result.contains("Сырая курятина"));
        assertTrue(result.contains("Грибной суп"));
    }

    @Test
    void formatsMissingMarketConfiguration() {
        String result = MarketSnapshotFormatter.format(null, null);
        assertTrue(result.contains("Рынок загружается"));
        assertTrue(result.contains("бюджет пока не настроен"));
    }

    @Test
    void outputIsBoundedForLargeMarketSnapshots() {
        List<MarketQuote> quotes = new ArrayList<>();
        Map<String, Long> demand = new HashMap<>();
        for (int i = 0; i < 200; i++) {
            String id = "econgrowth:commodity_" + i + "_" + "x".repeat(200);
            quotes.add(new MarketQuote(id, Money.of(100), 1_000));
            demand.put(id, 1_000L);
        }
        MarketPriceBook.Snapshot prices = new MarketPriceBook.Snapshot(8, quotes);
        MarketPeriod period = new MarketPeriod(demand, Money.of(1_000_000));

        String result = MarketSnapshotFormatter.format(prices, period);

        assertTrue(result.length() <= MarketSnapshotFormatter.MAX_TEXT_LENGTH);
        assertTrue(result.contains("показаны первые"));
        assertTrue(result.contains("ревизия 8"));
    }
}

package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarketEventCatalogTest {
    @Test
    void rotationIsDeterministicAndContainsThirteenPeriods() {
        assertEquals("Спокойный рынок", MarketEventCatalog.forPeriod(0).name());
        assertEquals(MarketEventCatalog.forPeriod(1), MarketEventCatalog.forPeriod(14));
        assertEquals(MarketEventCatalog.forPeriod(12), MarketEventCatalog.forPeriod(25));
        assertNotEquals(MarketEventCatalog.forPeriod(0), MarketEventCatalog.forPeriod(1));
        assertEquals(13, java.util.stream.LongStream.range(0, 13)
                .mapToObj(MarketEventCatalog::forPeriod)
                .map(MarketEventCatalog.MarketEvent::name)
                .distinct().count());
    }

    @Test
    void eventModifiersOnlyTargetKnownGoodsAndStayBounded() {
        var knownGoods = CoreGoodCatalog.catalog().all().stream()
                .map(GoodDefinition::id).collect(java.util.stream.Collectors.toSet());
        for (long period = 0; period < 13; period++) {
            var event = MarketEventCatalog.forPeriod(period);
            assertTrue(knownGoods.containsAll(event.modifiersBasisPoints().keySet()));
            assertTrue(event.modifiersBasisPoints().values().stream()
                    .allMatch(value -> Math.abs(value) <= 600));
        }
    }

    @Test
    void forecastListsUpcomingEventsWithoutChangingRotation() {
        var forecast = MarketEventCatalog.forecastAfter(0, 3);

        assertEquals(3, forecast.size());
        assertEquals(1, forecast.get(0).periodIndex());
        assertEquals(MarketEventCatalog.forPeriod(1), forecast.get(0).event());
        assertEquals(MarketEventCatalog.forPeriod(3), forecast.get(2).event());
        assertThrows(UnsupportedOperationException.class, () -> forecast.clear());
        assertThrows(IllegalArgumentException.class,
                () -> MarketEventCatalog.forecastAfter(0, 17));
    }

    @Test
    void negativePeriodIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> MarketEventCatalog.forPeriod(-1));
    }
}

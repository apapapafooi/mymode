package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarketEventCatalogTest {
    @Test
    void rotationIsDeterministicAndContainsElevenPeriods() {
        assertEquals("Спокойный рынок", MarketEventCatalog.forPeriod(0).name());
        assertEquals(MarketEventCatalog.forPeriod(1), MarketEventCatalog.forPeriod(12));
        assertEquals(MarketEventCatalog.forPeriod(10), MarketEventCatalog.forPeriod(21));
        assertNotEquals(MarketEventCatalog.forPeriod(0), MarketEventCatalog.forPeriod(1));
        assertEquals(11, java.util.stream.LongStream.range(0, 11)
                .mapToObj(MarketEventCatalog::forPeriod)
                .map(MarketEventCatalog.MarketEvent::name)
                .distinct().count());
    }

    @Test
    void eventModifiersOnlyTargetKnownGoodsAndStayBounded() {
        var knownGoods = java.util.Set.of(
                "econgrowth:wheat", "econgrowth:bread", "econgrowth:carrot",
                "econgrowth:potato", "econgrowth:oak_log", "econgrowth:stone",
                "econgrowth:iron_ingot", "econgrowth:copper_ingot", "econgrowth:bricks",
                "econgrowth:glass", "econgrowth:charcoal", "econgrowth:paper", "econgrowth:stone_bricks",
                "econgrowth:clay_ball", "econgrowth:sand", "econgrowth:coal", "econgrowth:sugar_cane");
        for (long period = 0; period < 11; period++) {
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

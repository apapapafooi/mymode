package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarketEventCatalogTest {
    @Test
    void rotationIsDeterministicAndContainsEightPeriods() {
        assertEquals("Спокойный рынок", MarketEventCatalog.forPeriod(0).name());
        assertEquals(MarketEventCatalog.forPeriod(1), MarketEventCatalog.forPeriod(9));
        assertEquals(MarketEventCatalog.forPeriod(7), MarketEventCatalog.forPeriod(15));
        assertNotEquals(MarketEventCatalog.forPeriod(0), MarketEventCatalog.forPeriod(1));
        assertEquals(8, java.util.stream.LongStream.range(0, 8)
                .mapToObj(MarketEventCatalog::forPeriod)
                .map(MarketEventCatalog.MarketEvent::name)
                .distinct().count());
    }

    @Test
    void eventModifiersOnlyTargetKnownGoodsAndStayBounded() {
        var knownGoods = java.util.Set.of(
                "econgrowth:wheat", "econgrowth:bread", "econgrowth:carrot",
                "econgrowth:potato", "econgrowth:oak_log", "econgrowth:stone",
                "econgrowth:iron_ingot", "econgrowth:copper_ingot");
        for (long period = 0; period < 8; period++) {
            var event = MarketEventCatalog.forPeriod(period);
            assertTrue(knownGoods.containsAll(event.modifiersBasisPoints().keySet()));
            assertTrue(event.modifiersBasisPoints().values().stream()
                    .allMatch(value -> Math.abs(value) <= 600));
        }
    }

    @Test
    void negativePeriodIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> MarketEventCatalog.forPeriod(-1));
    }
}

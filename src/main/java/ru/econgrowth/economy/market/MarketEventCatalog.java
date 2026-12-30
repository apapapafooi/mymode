package ru.econgrowth.economy.market;

import java.util.Map;

/**
 * Lightweight, deterministic world-market events.
 *
 * <p>One event overlays the next scheduled pricing batch. Events affect only
 * aggregate price calculation; they do not create stock, money, or per-tick
 * simulation. The eight-period rotation is stable across reloads.</p>
 */
public final class MarketEventCatalog {
    private static final MarketEvent CALM = new MarketEvent(
            "Спокойный рынок", "На рынке нет необычных экономических событий.",
            Map.of(), false);

    private static final MarketEvent[] ROTATION = {
            CALM,
            event("Неурожай", "Спрос на продовольствие вырос: рынок испытывает нехватку урожая.",
                    Map.of("econgrowth:wheat", 500, "econgrowth:bread", 300,
                            "econgrowth:carrot", 200, "econgrowth:potato", 250)),
            event("Строительный бум", "Строительство ускорилось: вырос спрос на древесину и камень.",
                    Map.of("econgrowth:oak_log", 500, "econgrowth:stone", 450)),
            event("Металлический ажиотаж", "Ремесленникам требуется больше металла.",
                    Map.of("econgrowth:iron_ingot", 600, "econgrowth:copper_ingot", 450)),
            event("Праздник урожая", "Праздничные закупки подняли спрос на продукты.",
                    Map.of("econgrowth:bread", 550, "econgrowth:carrot", 350,
                            "econgrowth:potato", 300)),
            event("Избыток урожая", "На рынок поступило много сельхозпродукции: цены испытывают давление вниз.",
                    Map.of("econgrowth:wheat", -450, "econgrowth:carrot", -350,
                            "econgrowth:potato", -400)),
            event("Избыток древесины", "Большие поставки древесины снизили рыночную цену дубовых брёвен.",
                    Map.of("econgrowth:oak_log", -500)),
            event("Горнодобывающий заказ", "Крупный заказ на стройматериалы и металлы увеличил спрос.",
                    Map.of("econgrowth:stone", 250, "econgrowth:iron_ingot", 400,
                            "econgrowth:copper_ingot", 350))
    };

    private MarketEventCatalog() {}

    /** Returns the same event for a given market period, including after reload. */
    public static MarketEvent forPeriod(long periodIndex) {
        if (periodIndex < 0) throw new IllegalArgumentException("Market period cannot be negative");
        return ROTATION[(int) Math.floorMod(periodIndex, ROTATION.length)];
    }

    private static MarketEvent event(String name, String announcement, Map<String, Integer> modifiers) {
        return new MarketEvent(name, announcement, modifiers, true);
    }

    public record MarketEvent(
            String name,
            String announcement,
            Map<String, Integer> modifiersBasisPoints,
            boolean active) {
        public MarketEvent {
            if (name == null || name.isBlank() || announcement == null || announcement.isBlank()) {
                throw new IllegalArgumentException("Market event text cannot be blank");
            }
            modifiersBasisPoints = Map.copyOf(modifiersBasisPoints);
            for (Map.Entry<String, Integer> entry : modifiersBasisPoints.entrySet()) {
                if (entry.getKey() == null || !entry.getKey().contains(":")
                        || entry.getValue() == null || Math.abs(entry.getValue()) > 600) {
                    throw new IllegalArgumentException("Invalid market event modifier");
                }
            }
        }
    }
}

package ru.econgrowth.economy.market;

import java.util.Map;

/**
 * Lightweight, deterministic world-market events.
 *
 * <p>One event overlays the next scheduled pricing batch. Events affect only
 * aggregate price calculation; they do not create stock, money, or per-tick
 * simulation. The thirteen-period rotation is stable across reloads.</p>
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
                    Map.of("econgrowth:iron_ingot", 600, "econgrowth:copper_ingot", 450,
                            "econgrowth:raw_iron", 350, "econgrowth:raw_copper", 300,
                            "econgrowth:raw_gold", 250, "econgrowth:gold_ingot", 300)),
            event("Праздник урожая", "Праздничные закупки подняли спрос на продукты.",
                    Map.of("econgrowth:bread", 550, "econgrowth:carrot", 350,
                            "econgrowth:potato", 300, "econgrowth:cookie", 350,
                            "econgrowth:cooked_beef", 300, "econgrowth:cooked_cod", 300,
                            "econgrowth:mushroom_stew", 250, "econgrowth:pumpkin_pie", 300)),
            event("Избыток урожая", "На рынок поступило много сельхозпродукции: цены испытывают давление вниз.",
                    Map.of("econgrowth:wheat", -450, "econgrowth:carrot", -350,
                            "econgrowth:potato", -400)),
            event("Избыток древесины", "Большие поставки древесины снизили рыночную цену дубовых брёвен.",
                    Map.of("econgrowth:oak_log", -500)),
            event("Горнодобывающий заказ", "Крупный заказ на стройматериалы и металлы увеличил спрос.",
                    Map.of("econgrowth:stone", 250, "econgrowth:iron_ingot", 400,
                            "econgrowth:copper_ingot", 350)),
            event("Строительство квартала", "Новый жилой район увеличил закупки кирпича, стекла и камня.",
                    Map.of("econgrowth:bricks", 500, "econgrowth:glass", 350,
                            "econgrowth:stone_bricks", 400, "econgrowth:clay_ball", 400,
                            "econgrowth:sand", 350, "econgrowth:brick", 350,
                            "econgrowth:flower_pot", 250)),
            event("Издательский заказ", "Издательства и торговцы закупают больше бумаги.",
                    Map.of("econgrowth:paper", 550, "econgrowth:sugar_cane", 300, "econgrowth:book", 450)),
            event("Топливный дефицит", "Ремесленные мастерские увеличили закупки древесного угля.",
                    Map.of("econgrowth:charcoal", 500, "econgrowth:coal", 450)),
            event("Текстильная ярмарка", "Швейные мастерские и торговцы тканями увеличили закупки шерсти и ковров.",
                    Map.of("econgrowth:white_wool", 450, "econgrowth:white_carpet", 500,
                            "econgrowth:leather", 250)),
            event("Городской гастрономический заказ", "Кухни и лавки закупают больше готовой еды и грибных блюд.",
                    Map.of("econgrowth:cooked_beef", 400, "econgrowth:cooked_cod", 400,
                            "econgrowth:mushroom_stew", 350, "econgrowth:pumpkin_pie", 400,
                            "econgrowth:cookie", 300))
    };

    private MarketEventCatalog() {}

    /** Returns the same event for a given market period, including after reload. */
    public static MarketEvent forPeriod(long periodIndex) {
        if (periodIndex < 0) throw new IllegalArgumentException("Market period cannot be negative");
        return ROTATION[(int) Math.floorMod(periodIndex, ROTATION.length)];
    }

    /**
     * Produces a small deterministic forecast for the next market periods.
     * The current period is excluded; callers can safely display this in a
     * market bulletin without persisting duplicate forecast state.
     */
    public static java.util.List<EventForecast> forecastAfter(long currentPeriod, int periodsAhead) {
        if (currentPeriod < 0) throw new IllegalArgumentException("Market period cannot be negative");
        if (periodsAhead < 0 || periodsAhead > 16) {
            throw new IllegalArgumentException("Forecast horizon must be between 0 and 16 periods");
        }
        java.util.List<EventForecast> forecast = new java.util.ArrayList<>(periodsAhead);
        for (int offset = 1; offset <= periodsAhead; offset++) {
            long period = Math.addExact(currentPeriod, offset);
            forecast.add(new EventForecast(period, forPeriod(period)));
        }
        return java.util.List.copyOf(forecast);
    }

    public record EventForecast(long periodIndex, MarketEvent event) {
        public EventForecast {
            if (periodIndex < 0) throw new IllegalArgumentException("Forecast period cannot be negative");
            java.util.Objects.requireNonNull(event, "event");
        }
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

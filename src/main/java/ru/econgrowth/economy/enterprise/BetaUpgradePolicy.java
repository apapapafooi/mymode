package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.Map;
import java.util.Optional;

/** Upgrade tuning for the complete 17-enterprise release catalogue. */
public final class BetaUpgradePolicy {
    private static final Map<String, long[]> COSTS = Map.ofEntries(
            Map.entry("econgrowth:farm", new long[]{7_200, 10_800}),
            Map.entry("econgrowth:sawmill", new long[]{10_800, 16_200}),
            Map.entry("econgrowth:bakery", new long[]{39_000, 58_500}),
            Map.entry("econgrowth:brickworks", new long[]{13_200, 19_800}),
            Map.entry("econgrowth:glassworks", new long[]{14_400, 21_600}),
            Map.entry("econgrowth:charcoal_kiln", new long[]{9_600, 14_400}),
            Map.entry("econgrowth:paper_mill", new long[]{11_400, 17_100}),
            Map.entry("econgrowth:stoneworks", new long[]{12_600, 18_900}),
            Map.entry("econgrowth:sugar_refinery", new long[]{12_600, 18_900}),
            Map.entry("econgrowth:confectionery", new long[]{16_800, 25_200}),
            Map.entry("econgrowth:smokehouse", new long[]{19_200, 28_800}),
            Map.entry("econgrowth:fish_smokehouse", new long[]{15_600, 23_400}),
            Map.entry("econgrowth:textile_mill", new long[]{14_400, 21_600}),
            Map.entry("econgrowth:pottery", new long[]{10_800, 16_200}),
            Map.entry("econgrowth:bookbindery", new long[]{18_000, 27_000}),
            Map.entry("econgrowth:mushroom_kitchen", new long[]{10_200, 15_300}),
            Map.entry("econgrowth:gold_smelter", new long[]{26_400, 39_600}));

    private static final Map<String, Long> L2_RESOURCES = Map.of(
            "minecraft:oak_log", 16L,
            "minecraft:cobblestone", 8L);
    private static final Map<String, Long> L3_RESOURCES = Map.of(
            "minecraft:oak_log", 24L,
            "minecraft:stone", 16L,
            "minecraft:iron_ingot", 4L);

    private BetaUpgradePolicy() {}

    public static Optional<EnterpriseUpgradePlan> nextPlan(String enterpriseId, int targetLevel) {
        long[] costs = COSTS.get(enterpriseId);
        if (costs == null || targetLevel < 2 || targetLevel > 3) return Optional.empty();

        boolean levelTwo = targetLevel == 2;
        long cost = costs[targetLevel - 2];
        long nextCycleTicks = levelTwo ? 11_100L : 10_200L;
        int outputMultiplier = levelTwo ? 12_000 : 14_000;
        long durationTicks = levelTwo ? 12_000L : 18_000L;
        Map<String, Long> resources = levelTwo ? L2_RESOURCES : L3_RESOURCES;

        return Optional.of(new EnterpriseUpgradePlan(
                targetLevel,
                durationTicks,
                nextCycleTicks,
                outputMultiplier,
                Money.of(cost),
                resources));
    }
}

package ru.econgrowth.economy.market;

import java.util.List;

/** Stable first-beta commodity identities; prices and demand remain world policy inputs. */
public final class CoreGoodCatalog {
    private static final GoodCatalog CATALOG = GoodCatalog.of(List.of(
            new GoodDefinition("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.good.wheat"),
            new GoodDefinition("econgrowth:bread", "minecraft:bread", "item.econgrowth.good.bread"),
            new GoodDefinition("econgrowth:carrot", "minecraft:carrot", "item.econgrowth.good.carrot"),
            new GoodDefinition("econgrowth:potato", "minecraft:potato", "item.econgrowth.good.potato"),
            new GoodDefinition("econgrowth:oak_log", "minecraft:oak_log", "item.econgrowth.good.oak_log"),
            new GoodDefinition("econgrowth:stone", "minecraft:stone", "item.econgrowth.good.stone"),
            new GoodDefinition("econgrowth:iron_ingot", "minecraft:iron_ingot", "item.econgrowth.good.iron_ingot"),
            new GoodDefinition("econgrowth:copper_ingot", "minecraft:copper_ingot", "item.econgrowth.good.copper_ingot"),
            new GoodDefinition("econgrowth:bricks", "minecraft:bricks", "item.econgrowth.good.bricks"),
            new GoodDefinition("econgrowth:glass", "minecraft:glass", "item.econgrowth.good.glass"),
            new GoodDefinition("econgrowth:charcoal", "minecraft:charcoal", "item.econgrowth.good.charcoal"),
            new GoodDefinition("econgrowth:paper", "minecraft:paper", "item.econgrowth.good.paper"),
            new GoodDefinition("econgrowth:stone_bricks", "minecraft:stone_bricks", "item.econgrowth.good.stone_bricks"),
            new GoodDefinition("econgrowth:clay_ball", "minecraft:clay_ball", "item.econgrowth.good.clay_ball"),
            new GoodDefinition("econgrowth:sand", "minecraft:sand", "item.econgrowth.good.sand"),
            new GoodDefinition("econgrowth:coal", "minecraft:coal", "item.econgrowth.good.coal"),
            new GoodDefinition("econgrowth:sugar_cane", "minecraft:sugar_cane", "item.econgrowth.good.sugar_cane")
    ));

    private CoreGoodCatalog() {}

    public static GoodCatalog catalog() {
        return CATALOG;
    }
}

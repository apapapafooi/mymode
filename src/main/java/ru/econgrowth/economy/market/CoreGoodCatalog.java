package ru.econgrowth.economy.market;

import java.util.List;

/** Stable Release 2.0 commodity identities; prices and demand remain world policy inputs. */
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
            new GoodDefinition("econgrowth:sugar_cane", "minecraft:sugar_cane", "item.econgrowth.good.sugar_cane"),
            new GoodDefinition("econgrowth:raw_iron", "minecraft:raw_iron", "item.econgrowth.good.raw_iron"),
            new GoodDefinition("econgrowth:raw_copper", "minecraft:raw_copper", "item.econgrowth.good.raw_copper"),
            new GoodDefinition("econgrowth:raw_gold", "minecraft:raw_gold", "item.econgrowth.good.raw_gold"),
            new GoodDefinition("econgrowth:gold_ingot", "minecraft:gold_ingot", "item.econgrowth.good.gold_ingot"),
            new GoodDefinition("econgrowth:cocoa_beans", "minecraft:cocoa_beans", "item.econgrowth.good.cocoa_beans"),
            new GoodDefinition("econgrowth:sugar", "minecraft:sugar", "item.econgrowth.good.sugar"),
            new GoodDefinition("econgrowth:cookie", "minecraft:cookie", "item.econgrowth.good.cookie"),
            new GoodDefinition("econgrowth:beef", "minecraft:beef", "item.econgrowth.good.beef"),
            new GoodDefinition("econgrowth:cooked_beef", "minecraft:cooked_beef", "item.econgrowth.good.cooked_beef"),
            new GoodDefinition("econgrowth:cod", "minecraft:cod", "item.econgrowth.good.cod"),
            new GoodDefinition("econgrowth:cooked_cod", "minecraft:cooked_cod", "item.econgrowth.good.cooked_cod"),
            new GoodDefinition("econgrowth:white_wool", "minecraft:white_wool", "item.econgrowth.good.white_wool"),
            new GoodDefinition("econgrowth:white_carpet", "minecraft:white_carpet", "item.econgrowth.good.white_carpet"),
            new GoodDefinition("econgrowth:brick", "minecraft:brick", "item.econgrowth.good.brick"),
            new GoodDefinition("econgrowth:flower_pot", "minecraft:flower_pot", "item.econgrowth.good.flower_pot"),
            new GoodDefinition("econgrowth:leather", "minecraft:leather", "item.econgrowth.good.leather"),
            new GoodDefinition("econgrowth:book", "minecraft:book", "item.econgrowth.good.book"),
            new GoodDefinition("econgrowth:red_mushroom", "minecraft:red_mushroom", "item.econgrowth.good.red_mushroom"),
            new GoodDefinition("econgrowth:brown_mushroom", "minecraft:brown_mushroom", "item.econgrowth.good.brown_mushroom"),
            new GoodDefinition("econgrowth:bowl", "minecraft:bowl", "item.econgrowth.good.bowl"),
            new GoodDefinition("econgrowth:mushroom_stew", "minecraft:mushroom_stew", "item.econgrowth.good.mushroom_stew"),
            new GoodDefinition("econgrowth:egg", "minecraft:egg", "item.econgrowth.good.egg"),
            new GoodDefinition("econgrowth:pumpkin", "minecraft:pumpkin", "item.econgrowth.good.pumpkin"),
            new GoodDefinition("econgrowth:pumpkin_pie", "minecraft:pumpkin_pie", "item.econgrowth.good.pumpkin_pie"),
            new GoodDefinition("econgrowth:chicken", "minecraft:chicken", "item.econgrowth.good.chicken")
    ));

    private CoreGoodCatalog() {}

    public static GoodCatalog catalog() {
        return CATALOG;
    }
}

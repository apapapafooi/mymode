package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoreGoodCatalogTest {
    @Test
    void exposesFortyTwoOrdinaryEconomicGoods() {
        GoodCatalog catalog = CoreGoodCatalog.catalog();
        assertEquals(42, catalog.size());
        assertTrue(catalog.findByItem("minecraft:wheat").isPresent());
        assertTrue(catalog.findByItem("minecraft:bread").isPresent());
        assertTrue(catalog.findByItem("minecraft:iron_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:copper_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:bricks").isPresent());
        assertTrue(catalog.findByItem("minecraft:glass").isPresent());
        assertTrue(catalog.findByItem("minecraft:charcoal").isPresent());
        assertTrue(catalog.findByItem("minecraft:paper").isPresent());
        assertTrue(catalog.findByItem("minecraft:stone_bricks").isPresent());
        assertTrue(catalog.findByItem("minecraft:clay_ball").isPresent());
        assertTrue(catalog.findByItem("minecraft:sand").isPresent());
        assertTrue(catalog.findByItem("minecraft:coal").isPresent());
        assertTrue(catalog.findByItem("minecraft:sugar_cane").isPresent());
        assertTrue(catalog.findByItem("minecraft:raw_iron").isPresent());
        assertTrue(catalog.findByItem("minecraft:raw_copper").isPresent());
        assertTrue(catalog.findByItem("minecraft:raw_gold").isPresent());
        assertTrue(catalog.findByItem("minecraft:gold_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:cocoa_beans").isPresent());
        assertTrue(catalog.findByItem("minecraft:sugar").isPresent());
        assertTrue(catalog.findByItem("minecraft:cookie").isPresent());
        assertTrue(catalog.findByItem("minecraft:beef").isPresent());
        assertTrue(catalog.findByItem("minecraft:cooked_beef").isPresent());
        assertTrue(catalog.findByItem("minecraft:cod").isPresent());
        assertTrue(catalog.findByItem("minecraft:cooked_cod").isPresent());
        assertTrue(catalog.findByItem("minecraft:white_wool").isPresent());
        assertTrue(catalog.findByItem("minecraft:white_carpet").isPresent());
        assertTrue(catalog.findByItem("minecraft:brick").isPresent());
        assertTrue(catalog.findByItem("minecraft:flower_pot").isPresent());
        assertTrue(catalog.findByItem("minecraft:leather").isPresent());
        assertTrue(catalog.findByItem("minecraft:book").isPresent());
        assertTrue(catalog.findByItem("minecraft:red_mushroom").isPresent());
        assertTrue(catalog.findByItem("minecraft:brown_mushroom").isPresent());
        assertTrue(catalog.findByItem("minecraft:bowl").isPresent());
        assertTrue(catalog.findByItem("minecraft:mushroom_stew").isPresent());
        assertTrue(catalog.findByItem("minecraft:egg").isPresent());
        assertTrue(catalog.findByItem("minecraft:pumpkin").isPresent());
        assertTrue(catalog.findByItem("minecraft:pumpkin_pie").isPresent());
        assertTrue(catalog.findByItem("minecraft:chicken").isPresent());
        assertTrue(catalog.findByItem("minecraft:diamond").isEmpty());
    }
}

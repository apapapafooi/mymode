package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoreGoodCatalogTest {
    @Test
    void exposesSeventeenOrdinaryEconomicGoods() {
        GoodCatalog catalog = CoreGoodCatalog.catalog();
        assertEquals(17, catalog.size());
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
        assertTrue(catalog.findByItem("minecraft:diamond").isEmpty());
    }
}

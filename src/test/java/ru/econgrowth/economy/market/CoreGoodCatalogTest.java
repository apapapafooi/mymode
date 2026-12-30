package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoreGoodCatalogTest {
    @Test
    void exposesThirteenOrdinaryEconomicGoods() {
        GoodCatalog catalog = CoreGoodCatalog.catalog();
        assertEquals(13, catalog.size());
        assertTrue(catalog.findByItem("minecraft:wheat").isPresent());
        assertTrue(catalog.findByItem("minecraft:bread").isPresent());
        assertTrue(catalog.findByItem("minecraft:iron_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:copper_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:bricks").isPresent());
        assertTrue(catalog.findByItem("minecraft:glass").isPresent());
        assertTrue(catalog.findByItem("minecraft:charcoal").isPresent());
        assertTrue(catalog.findByItem("minecraft:paper").isPresent());
        assertTrue(catalog.findByItem("minecraft:stone_bricks").isPresent());
        assertTrue(catalog.findByItem("minecraft:diamond").isEmpty());
    }
}

package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CoreGoodCatalogTest {
    @Test
    void exposesEightOrdinaryEconomicGoods() {
        GoodCatalog catalog = CoreGoodCatalog.catalog();
        assertEquals(8, catalog.size());
        assertTrue(catalog.findByItem("minecraft:wheat").isPresent());
        assertTrue(catalog.findByItem("minecraft:bread").isPresent());
        assertTrue(catalog.findByItem("minecraft:iron_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:copper_ingot").isPresent());
        assertTrue(catalog.findByItem("minecraft:diamond").isEmpty());
    }
}

package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GoodCatalogTest {
    private static GoodDefinition good(String id, String item, String key) {
        return new GoodDefinition(id, item, key);
    }

    @Test
    void resolvesGoodAndMinecraftItemIdentifiers() {
        GoodDefinition wheat = good("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.wheat");
        GoodCatalog catalog = GoodCatalog.of(List.of(wheat));

        assertEquals(wheat, catalog.findGood("econgrowth:wheat").orElseThrow());
        assertEquals(wheat, catalog.findByItem("minecraft:wheat").orElseThrow());
        assertEquals(1, catalog.size());
    }

    @Test
    void rejectsDuplicateEconomicGoodIds() {
        assertThrows(IllegalArgumentException.class, () -> GoodCatalog.of(List.of(
                good("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.wheat"),
                good("econgrowth:wheat", "minecraft:hay_block", "item.econgrowth.wheat_alt"))));
    }

    @Test
    void rejectsAmbiguousMinecraftItemMapping() {
        assertThrows(IllegalArgumentException.class, () -> GoodCatalog.of(List.of(
                good("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.wheat"),
                good("econgrowth:grain", "minecraft:wheat", "item.econgrowth.grain"))));
    }

    @Test
    void catalogIsImmutableAndUnknownIdsAreEmpty() {
        GoodCatalog catalog = GoodCatalog.of(List.of(
                good("econgrowth:wheat", "minecraft:wheat", "item.econgrowth.wheat")));

        assertTrue(catalog.findGood("econgrowth:unknown").isEmpty());
        assertTrue(catalog.findByItem("minecraft:stone").isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> catalog.all().clear());
    }

    @Test
    void rejectsMalformedIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> good("wheat", "minecraft:wheat", "item.econgrowth.wheat"));
        assertThrows(IllegalArgumentException.class,
                () -> good("econgrowth:wheat", "wheat", "item.econgrowth.wheat"));
    }
}

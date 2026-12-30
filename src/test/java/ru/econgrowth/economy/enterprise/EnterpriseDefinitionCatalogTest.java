package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseDefinitionCatalogTest {
    private static EnterpriseDefinition definition(String id) {
        return new EnterpriseDefinition(id, Money.of(100), 200, 10_000, 12);
    }

    @Test
    void replacementIsAtomicAndAdvancesRevisionOnce() {
        EnterpriseDefinitionCatalog catalog = new EnterpriseDefinitionCatalog();
        EnterpriseDefinition original = definition("econgrowth:old");
        catalog.replaceAll(List.of(original));
        long before = catalog.revision();

        assertThrows(IllegalArgumentException.class, () -> catalog.replaceAll(List.of(
                definition("econgrowth:new"), definition("econgrowth:new"))));

        assertTrue(catalog.find("econgrowth:old").isPresent());
        assertTrue(catalog.find("econgrowth:new").isEmpty());
        assertEquals(before, catalog.revision());

        catalog.replaceAll(List.of(definition("econgrowth:new")));
        assertTrue(catalog.find("econgrowth:old").isEmpty());
        assertTrue(catalog.find("econgrowth:new").isPresent());
        assertEquals(before + 1, catalog.revision());
    }

    @Test
    void emptyReloadClearsDefinitions() {
        EnterpriseDefinitionCatalog catalog = new EnterpriseDefinitionCatalog();
        catalog.replaceAll(List.of(definition("econgrowth:old")));
        long before = catalog.revision();

        catalog.replaceAll(List.of());

        assertTrue(catalog.all().isEmpty());
        assertEquals(before + 1, catalog.revision());
    }
}

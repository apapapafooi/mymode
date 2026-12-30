package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseRecipeCatalogTest {
    @Test
    void emptyReplacementAtomicallyClearsProfilesAndAdvancesRevision() {
        EnterpriseRecipeCatalog catalog = new EnterpriseRecipeCatalog();
        long before = catalog.revision();

        catalog.replaceAll(Map.of());

        assertTrue(catalog.find("econgrowth:missing").isEmpty());
        assertEquals(before + 1, catalog.revision());
    }

    @Test
    void invalidReplacementLeavesPreviousSnapshotUntouched() {
        EnterpriseRecipeCatalog catalog = new EnterpriseRecipeCatalog();
        long before = catalog.revision();

        assertThrows(IllegalArgumentException.class, () ->
                catalog.replaceAll(Map.of("not_namespaced", null)));

        assertTrue(catalog.find("econgrowth:missing").isEmpty());
        assertEquals(before, catalog.revision());
    }
}

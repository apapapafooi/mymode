package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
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

        Map<String, EnterpriseRecipeCatalog.Profile> invalid = new HashMap<>();
        invalid.put("not_namespaced", null);
        assertThrows(IllegalArgumentException.class, () -> catalog.replaceAll(invalid));

        assertTrue(catalog.find("econgrowth:missing").isEmpty());
        assertEquals(before, catalog.revision());
    }
}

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

    @Test
    void duplicateRegisterRejectsReplacementAndPreservesExistingProfile() {
        EnterpriseRecipeCatalog catalog = new EnterpriseRecipeCatalog();
        EnterpriseRecipe firstRecipe = org.mockito.Mockito.mock(EnterpriseRecipe.class);
        EnterpriseRecipe secondRecipe = org.mockito.Mockito.mock(EnterpriseRecipe.class);
        EnterpriseRecipeCatalog.Profile first = new EnterpriseRecipeCatalog.Profile(
                firstRecipe, ru.econgrowth.economy.money.Money.of(10));
        EnterpriseRecipeCatalog.Profile second = new EnterpriseRecipeCatalog.Profile(
                secondRecipe, ru.econgrowth.economy.money.Money.of(20));

        catalog.register("econgrowth:test", first.recipe(), first.cycleCost());
        long before = catalog.revision();

        assertThrows(IllegalArgumentException.class,
                () -> catalog.register("econgrowth:test", second.recipe(), second.cycleCost()));

        assertSame(firstRecipe, catalog.find("econgrowth:test").orElseThrow().recipe());
        assertEquals(first.cycleCost(), catalog.find("econgrowth:test").orElseThrow().cycleCost());
        assertEquals(before, catalog.revision());
    }
}

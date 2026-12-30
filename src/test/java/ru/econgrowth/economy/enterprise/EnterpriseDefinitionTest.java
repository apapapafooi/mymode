package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseDefinitionTest {
    @AfterEach
    void clearGlobalCatalog() {
        EnterpriseDefinitionCatalog.global().clear();
    }

    @Test
    void acceptsValidDefinitionWithoutInventingBalanceValues() {
        EnterpriseDefinition definition = new EnterpriseDefinition(
                "econgrowth:test_sawmill", Money.of(12_500),
                2_400, 10_000, 18);

        assertEquals("econgrowth:test_sawmill", definition.id());
        assertEquals(12_500, definition.purchaseCost().units());
        assertEquals(2_400, definition.initialCycleDurationTicks());
        assertEquals(10_000, definition.initialOutputMultiplierBasisPoints());
        assertEquals(18, definition.warehouseSlots());
    }

    @Test
    void rejectsInvalidDefinitionBounds() {
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseDefinition(
                "test_sawmill", Money.ZERO, 2_400, 10_000, 18));
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseDefinition(
                "econgrowth:test_sawmill", Money.ZERO, 0, 10_000, 18));
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseDefinition(
                "econgrowth:test_sawmill", Money.ZERO, 2_400, 9_999, 18));
        assertThrows(IllegalArgumentException.class, () -> new EnterpriseDefinition(
                "econgrowth:test_sawmill", Money.ZERO, 2_400, 10_000, 257));
    }

    @Test
    void catalogRejectsDuplicateDefinitionsAndTracksRevision() {
        EnterpriseDefinitionCatalog catalog = EnterpriseDefinitionCatalog.global();
        EnterpriseDefinition definition = new EnterpriseDefinition(
                "econgrowth:test_sawmill", Money.of(10), 100, 10_000, 9);

        long before = catalog.revision();
        catalog.register(definition);
        assertEquals(before + 1, catalog.revision());
        assertEquals(definition, catalog.find(definition.id()).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> catalog.register(definition));

        catalog.clear();
        assertTrue(catalog.find(definition.id()).isEmpty());
    }
}

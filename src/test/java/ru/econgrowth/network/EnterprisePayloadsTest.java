package ru.econgrowth.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnterprisePayloadsTest {
    @Test
    void warehouseTransferRejectsInvalidQuantitiesAndOversizedIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.WarehouseTransferRequest(
                        "00000000-0000-0000-0000-000000000000", "minecraft:wheat", 0, true));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.WarehouseTransferRequest(
                        "00000000-0000-0000-0000-000000000000", "minecraft:wheat", 1_000_001, true));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.WarehouseTransferRequest(
                        "x".repeat(37), "minecraft:wheat", 1, true));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.WarehouseTransferRequest(
                        "00000000-0000-0000-0000-000000000000", "x".repeat(257), 1, true));
    }

    @Test
    void warehouseTransferAcceptsBoundaryQuantity() {
        assertDoesNotThrow(() -> new EnterprisePayloads.WarehouseTransferRequest(
                "00000000-0000-0000-0000-000000000000", "minecraft:wheat", 1_000_000, false));
    }

    @Test
    void purchaseRequestRejectsMissingOrOversizedDefinitionIds() {
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.PurchaseRequest(""));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.PurchaseRequest("econgrowth:" + "x".repeat(250)));
        assertDoesNotThrow(() -> new EnterprisePayloads.PurchaseRequest("econgrowth:farm"));
    }

    @Test
    void procurementSettingsCarryStrictSupplierRoutingAndValidateLimits() {
        var request = new EnterprisePayloads.ProcurementSettingsRequest(
                "00000000-0000-0000-0000-000000000001", true, true,
                "00000000-0000-0000-0000-000000000002", false, 1, 25_000L, 3);
        assertFalse(request.fallbackSourcesEnabled());
        assertEquals("00000000-0000-0000-0000-000000000002",
                request.preferredSourceEnterpriseId());
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.ProcurementSettingsRequest(
                        "00000000-0000-0000-0000-000000000001", true, true,
                        "x".repeat(37), false, 1, 25_000L, 3));
    }

    @Test
    void saleTariffRequestRejectsInvalidIdentifiers() {
        assertDoesNotThrow(() -> new EnterprisePayloads.SaleTariffRequest(
                "00000000-0000-0000-0000-000000000001", "premium"));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.SaleTariffRequest("", "premium"));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.SaleTariffRequest(
                        "00000000-0000-0000-0000-000000000001", "x".repeat(17)));
    }

    @Test
    void snapshotsEnforcePresentationSizeLimits() {
        assertDoesNotThrow(() -> new EnterprisePayloads.Snapshot("x".repeat(30000)));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.Snapshot("x".repeat(30001)));
        assertDoesNotThrow(() -> new EnterprisePayloads.CatalogSnapshot("x".repeat(4096)));
        assertThrows(IllegalArgumentException.class,
                () -> new EnterprisePayloads.CatalogSnapshot("x".repeat(4097)));
    }
}

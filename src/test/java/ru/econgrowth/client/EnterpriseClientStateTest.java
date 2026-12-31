package ru.econgrowth.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnterpriseClientStateTest {
    @AfterEach
    void resetState() {
        EnterpriseClientState.reset();
    }

    @Test
    void paginationMakesEveryCatalogEntryReachable() {
        StringBuilder catalog = new StringBuilder();
        for (int i = 0; i < 17; i++) {
            catalog.append("econgrowth:enterprise_").append(i).append("\t")
                    .append(12_000L + i).append("\n");
        }
        EnterpriseClientState.updateCatalog(catalog.toString());

        assertEquals(5, EnterpriseClientState.catalogPageCount(4));
        assertEquals(0, EnterpriseClientState.selectedCatalogPage(4));

        EnterpriseClientState.nextCatalogPage(4);
        assertEquals(1, EnterpriseClientState.selectedCatalogPage(4));
        for (int i = 0; i < 20; i++) {
            EnterpriseClientState.nextCatalogPage(4);
        }
        assertEquals(4, EnterpriseClientState.selectedCatalogPage(4));

        EnterpriseClientState.previousCatalogPage(4);
        assertEquals(3, EnterpriseClientState.selectedCatalogPage(4));
    }

    @Test
    void catalogPageClampsWhenViewportPageSizeChanges() {
        StringBuilder catalog = new StringBuilder();
        for (int i = 0; i < 17; i++) {
            catalog.append("econgrowth:enterprise_").append(i).append("\t")
                    .append(12_000L + i).append("\n");
        }
        EnterpriseClientState.updateCatalog(catalog.toString());
        for (int i = 0; i < 20; i++) {
            EnterpriseClientState.nextCatalogPage(2);
        }

        assertEquals(2, EnterpriseClientState.selectedCatalogPage(8));
        assertEquals(3, EnterpriseClientState.catalogPageCount(8));
    }
}

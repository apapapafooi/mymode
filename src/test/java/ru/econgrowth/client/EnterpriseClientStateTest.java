package ru.econgrowth.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnterpriseClientStateTest {
    @Test
    void paginationMakesEveryCatalogEntryReachable() {
        EnterpriseCatalogPagination pagination = new EnterpriseCatalogPagination();

        assertEquals(5, pagination.pageCount(17, 4));
        assertEquals(0, pagination.selectedPage(17, 4));

        pagination.next(17, 4);
        assertEquals(1, pagination.selectedPage(17, 4));
        for (int i = 0; i < 20; i++) pagination.next(17, 4);
        assertEquals(4, pagination.selectedPage(17, 4));

        pagination.previous(17, 4);
        assertEquals(3, pagination.selectedPage(17, 4));
    }

    @Test
    void pageSelectionClampsWhenViewportSizeChanges() {
        EnterpriseCatalogPagination pagination = new EnterpriseCatalogPagination();
        for (int i = 0; i < 20; i++) pagination.next(17, 2);

        assertEquals(8, pagination.selectedPage(17, 2));
        assertEquals(2, pagination.selectedPage(17, 8));
        assertEquals(3, pagination.pageCount(17, 8));
    }

    @Test
    void invalidPageSizesAndCatalogSizesRemainBounded() {
        EnterpriseCatalogPagination pagination = new EnterpriseCatalogPagination();

        assertEquals(1, pagination.pageCount(-4, 0));
        assertEquals(3, pagination.pageCount(17, 100));
        assertEquals(0, pagination.selectedPage(0, 4));
    }
}

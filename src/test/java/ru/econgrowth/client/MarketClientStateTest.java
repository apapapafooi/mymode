package ru.econgrowth.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarketClientStateTest {
    @AfterEach
    void resetState() {
        MarketClientState.reset();
    }

    @Test
    void paginationAdaptsToViewportWithoutHidingCatalogEntries() {
        StringBuilder snapshot = new StringBuilder();
        for (int i = 0; i < 42; i++) {
            snapshot.append("Товар ").append(i)
                    .append("\tecongrowth:good_").append(i)
                    .append("\tminecraft:stone\n");
        }
        MarketClientState.update(snapshot.toString());

        assertEquals(6, MarketClientState.pageCount(7));
        assertEquals(9, MarketClientState.pageCount(5));
        assertEquals(21, MarketClientState.pageCount(2));

        MarketClientState.nextPage(2);
        assertEquals(1, MarketClientState.selectedPage(2));
        for (int i = 0; i < 100; i++) {
            MarketClientState.nextPage(2);
        }
        assertEquals(20, MarketClientState.selectedPage(2));
        MarketClientState.nextPage(2);
        assertEquals(20, MarketClientState.selectedPage(2));

        MarketClientState.previousPage(2);
        assertEquals(19, MarketClientState.selectedPage(2));
    }

    @Test
    void filteredPaginationUsesVisibleResultCountAndSortCycles() {
        StringBuilder snapshot = new StringBuilder();
        for (int i = 0; i < 42; i++) {
            snapshot.append("Товар ").append(i)
                    .append("\\tecongrowth:good_").append(i)
                    .append("\\tminecraft:stone\\n");
        }
        MarketClientState.update(snapshot.toString());

        assertEquals(9, MarketClientState.pageCount(5, 41));
        MarketClientState.nextPage(5, 41);
        assertEquals(8, MarketClientState.selectedPage(5, 41));
        assertEquals(0, MarketClientState.selectedPage(5, 12));

        assertEquals(0, MarketClientState.sortMode());
        assertEquals("Название А–Я", MarketClientState.sortLabel());
        MarketClientState.cycleSortMode();
        assertEquals(1, MarketClientState.sortMode());
        assertEquals("Цена ↑", MarketClientState.sortLabel());
        MarketClientState.cycleSortMode();
        assertEquals(2, MarketClientState.sortMode());
        assertEquals("Спрос ↓", MarketClientState.sortLabel());
        MarketClientState.cycleSortMode();
        assertEquals(0, MarketClientState.sortMode());
    }

    @Test
    void pageSizeChangesClampPreviouslySelectedPage() {
        StringBuilder snapshot = new StringBuilder();
        for (int i = 0; i < 42; i++) {
            snapshot.append("Товар ").append(i)
                    .append("\tecongrowth:good_").append(i)
                    .append("\tminecraft:stone\n");
        }
        MarketClientState.update(snapshot.toString());
        for (int i = 0; i < 20; i++) {
            MarketClientState.nextPage(2);
        }

        assertEquals(5, MarketClientState.selectedPage(7));
    }
}

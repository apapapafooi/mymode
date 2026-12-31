package ru.econgrowth.client;

/**
 * Small UI-independent pagination model for the enterprise catalog.
 * Kept in the shared source set so pagination bounds can be tested without
 * bootstrapping Minecraft's client classes.
 */
public final class EnterpriseCatalogPagination {
    private int selectedPage;

    public int selectedPage(int catalogSize, int pageSize) {
        int pages = pageCount(catalogSize, pageSize);
        selectedPage = Math.max(0, Math.min(selectedPage, pages - 1));
        return selectedPage;
    }

    public int pageCount(int catalogSize, int pageSize) {
        int safeSize = Math.max(1, Math.min(8, pageSize));
        return Math.max(1, (Math.max(0, catalogSize) + safeSize - 1) / safeSize);
    }

    public void next(int catalogSize, int pageSize) {
        selectedPage = Math.min(pageCount(catalogSize, pageSize) - 1,
                selectedPage(catalogSize, pageSize) + 1);
    }

    public void previous(int catalogSize, int pageSize) {
        selectedPage = Math.max(0, selectedPage(catalogSize, pageSize) - 1);
    }

    public void reset() {
        selectedPage = 0;
    }
}

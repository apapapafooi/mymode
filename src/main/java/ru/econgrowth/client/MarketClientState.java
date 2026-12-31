package ru.econgrowth.client;

/** Last server-confirmed global market snapshot shown by the client UI. */
public final class MarketClientState {
    private static String snapshot = "Запрашиваем данные рынка…";
    private static String selectedGoodItemId = "minecraft:wheat";
    private static int selectedPage;
    private static int sortMode;
    private static String searchQuery = "";

    private MarketClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void reset() {
        snapshot = "Запрашиваем данные рынка…";
        selectedPage = 0;
    }

    public static String searchQuery() { return searchQuery; }

    public static void setSearchQuery(String value) {
        searchQuery = value == null ? "" : value.substring(0, Math.min(32, value.length()));
        selectedPage = 0;
    }

    public static String snapshot() {
        return snapshot;
    }

    public static String selectedGoodItemId() {
        return selectedGoodItemId;
    }

    public static int selectedPage() {
        return selectedPage(7);
    }

    public static int selectedPage(int pageSize) {
        return selectedPage(pageSize, marketGoodCount());
    }

    public static int selectedPage(int pageSize, int visibleGoods) {
        selectedPage = Math.min(selectedPage, Math.max(0, pageCount(pageSize, visibleGoods) - 1));
        return selectedPage;
    }

    public static int pageCount() {
        return pageCount(7);
    }

    public static int pageCount(int pageSize) {
        return pageCount(pageSize, marketGoodCount());
    }

    public static int pageCount(int pageSize, int visibleGoods) {
        int safePageSize = Math.max(1, Math.min(42, pageSize));
        return Math.max(1, (Math.max(0, visibleGoods) + safePageSize - 1) / safePageSize);
    }

    private static int marketGoodCount() {
        int goods = 0;
        for (String line : snapshot.split("\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length >= 3 && fields[1].startsWith("econgrowth:")
                    && fields[2].startsWith("minecraft:")) goods++;
        }
        return goods;
    }

    public static void previousPage() {
        previousPage(7);
    }

    public static void previousPage(int pageSize) {
        previousPage(pageSize, marketGoodCount());
    }

    public static void previousPage(int pageSize, int visibleGoods) {
        selectedPage = Math.max(0, selectedPage(pageSize, visibleGoods) - 1);
    }

    public static void nextPage() {
        nextPage(7);
    }

    public static void nextPage(int pageSize) {
        nextPage(pageSize, marketGoodCount());
    }

    public static void nextPage(int pageSize, int visibleGoods) {
        selectedPage = Math.min(pageCount(pageSize, visibleGoods) - 1,
                selectedPage(pageSize, visibleGoods) + 1);
    }


    /** 0=name, 1=price ascending, 2=demand descending. */
    public static int sortMode() {
        return sortMode;
    }

    public static void cycleSortMode() {
        sortMode = (sortMode + 1) % 3;
        selectedPage = 0;
    }

    public static String sortLabel() {
        return switch (sortMode) {
            case 1 -> "Цена ↑";
            case 2 -> "Спрос ↓";
            default -> "Название А–Я";
        };
    }

    public static void selectGoodItemId(String itemId) {
        if (itemId != null && itemId.startsWith("minecraft:") && itemId.length() <= 128) {
            selectedGoodItemId = itemId;
        }
    }
}

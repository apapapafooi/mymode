package ru.econgrowth.client;

/** Last server-confirmed global market snapshot shown by the client UI. */
public final class MarketClientState {
    private static String snapshot = "Запрашиваем данные рынка…";
    private static String selectedGoodItemId = "minecraft:wheat";
    private static int selectedPage;
    private static int sortMode;

    private MarketClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void reset() {
        snapshot = "Запрашиваем данные рынка…";
        selectedPage = 0;
        sortMode = 0;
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
        selectedPage = Math.min(selectedPage, Math.max(0, pageCount(pageSize) - 1));
        return selectedPage;
    }

    public static int pageCount() {
        return pageCount(7);
    }

    public static int pageCount(int pageSize) {
        int safePageSize = Math.max(1, Math.min(42, pageSize));
        int goods = 0;
        for (String line : snapshot.split("\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length >= 3 && fields[1].startsWith("econgrowth:")
                    && fields[2].startsWith("minecraft:")) goods++;
        }
        return Math.max(1, (goods + safePageSize - 1) / safePageSize);
    }

    public static void previousPage() {
        previousPage(7);
    }

    public static void previousPage(int pageSize) {
        selectedPage = Math.max(0, selectedPage(pageSize) - 1);
    }

    public static void nextPage() {
        nextPage(7);
    }

    public static void nextPage(int pageSize) {
        selectedPage = Math.min(pageCount(pageSize) - 1, selectedPage(pageSize) + 1);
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

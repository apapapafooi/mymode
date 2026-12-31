package ru.econgrowth.client;

/** Last server-confirmed global market snapshot shown by the client UI. */
public final class MarketClientState {
    private static String snapshot = "Запрашиваем данные рынка…";
    private static String selectedGoodItemId = "minecraft:wheat";
    private static int selectedPage;

    private MarketClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void reset() {
        snapshot = "Запрашиваем данные рынка…";
        selectedPage = 0;
    }

    public static String snapshot() {
        return snapshot;
    }

    public static String selectedGoodItemId() {
        return selectedGoodItemId;
    }

    public static int selectedPage() {
        selectedPage = Math.min(selectedPage, Math.max(0, pageCount() - 1));
        return selectedPage;
    }

    public static int pageCount() {
        int goods = 0;
        for (String line : snapshot.split("\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length >= 3 && fields[1].startsWith("econgrowth:")
                    && fields[2].startsWith("minecraft:")) goods++;
        }
        return Math.max(1, (goods + 7) / 8);
    }

    public static void previousPage() {
        selectedPage = Math.max(0, selectedPage() - 1);
    }

    public static void nextPage() {
        selectedPage = Math.min(pageCount() - 1, selectedPage() + 1);
    }

    public static void selectGoodItemId(String itemId) {
        if (itemId != null && itemId.startsWith("minecraft:") && itemId.length() <= 128) {
            selectedGoodItemId = itemId;
        }
    }
}

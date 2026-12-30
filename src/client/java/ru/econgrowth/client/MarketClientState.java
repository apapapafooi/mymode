package ru.econgrowth.client;

/** Last server-confirmed global market snapshot shown by the client UI. */
public final class MarketClientState {
    private static String snapshot = "Запрашиваем данные рынка…";
    private static String selectedGoodItemId = "minecraft:wheat";

    private MarketClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void reset() {
        snapshot = "Запрашиваем данные рынка…";
    }

    public static String snapshot() {
        return snapshot;
    }

    public static String selectedGoodItemId() {
        return selectedGoodItemId;
    }

    public static void selectGoodItemId(String itemId) {
        if (itemId != null && itemId.startsWith("minecraft:") && itemId.length() <= 128) {
            selectedGoodItemId = itemId;
        }
    }
}

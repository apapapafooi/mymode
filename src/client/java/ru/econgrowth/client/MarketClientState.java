package ru.econgrowth.client;

/** Last server-confirmed global market snapshot shown by the client UI. */
public final class MarketClientState {
    private static String snapshot = "Запрашиваем данные рынка…";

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
}

package ru.econgrowth.client;

/** Last server-confirmed enterprise list displayed by the client. */
public final class EnterpriseClientState {
    private static String snapshot = "Запрашиваем предприятия…";

    private EnterpriseClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void reset() {
        snapshot = "Запрашиваем предприятия…";
    }

    public static String snapshot() {
        return snapshot;
    }
}

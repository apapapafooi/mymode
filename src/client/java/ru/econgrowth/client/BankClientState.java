package ru.econgrowth.client;

/** Last server-confirmed bank snapshot shown by the client UI. */
public final class BankClientState {
    private static long balance;
    private static String message = "Подключение к банковскому счёту…";

    private BankClientState() {}

    public static long balance() {
        return balance;
    }

    public static String message() {
        return message;
    }

    public static void update(long newBalance, String newMessage) {
        balance = newBalance;
        message = newMessage;
    }

    public static void reset() {
        balance = 0;
        message = "Подключение к банковскому счёту…";
    }
}

package ru.econgrowth.client;

import java.util.ArrayList;
import java.util.List;

/** Last server-confirmed enterprise data displayed by the client. */
public final class EnterpriseClientState {
    private static String snapshot = "Запрашиваем предприятия…";
    private static List<PurchaseOption> catalog = List.of();

    private EnterpriseClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
    }

    public static void updateCatalog(String encoded) {
        List<PurchaseOption> parsed = new ArrayList<>();
        if (encoded != null && !encoded.isBlank()) {
            for (String line : encoded.split("\\n")) {
                String[] fields = line.split("\\t", 2);
                if (fields.length != 2 || !fields[0].contains(":")) continue;
                try {
                    long cost = Long.parseLong(fields[1]);
                    if (cost >= 0) parsed.add(new PurchaseOption(fields[0], cost));
                } catch (NumberFormatException ignored) {
                    // Ignore malformed server presentation rows.
                }
            }
        }
        catalog = List.copyOf(parsed);
    }

    public static void reset() {
        snapshot = "Запрашиваем предприятия…";
        catalog = List.of();
    }

    public static String snapshot() {
        return snapshot;
    }

    public static List<PurchaseOption> catalog() {
        return catalog;
    }

    /** Returns the first owned enterprise ID from the last server-confirmed snapshot. */
    public static java.util.Optional<java.util.UUID> firstEnterpriseId() {
        for (String line : snapshot.split("\\n")) {
            if (!line.startsWith("ID: ")) continue;
            try {
                return java.util.Optional.of(java.util.UUID.fromString(line.substring(4).trim()));
            } catch (IllegalArgumentException ignored) {
                return java.util.Optional.empty();
            }
        }
        return java.util.Optional.empty();
    }

    public record PurchaseOption(String id, long cost) {}
}

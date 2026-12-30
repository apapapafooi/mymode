package ru.econgrowth.client;

import java.util.ArrayList;
import java.util.List;

/** Last server-confirmed enterprise data displayed by the client. */
public final class EnterpriseClientState {
    private static String snapshot = "Запрашиваем предприятия…";
    private static List<PurchaseOption> catalog = List.of();
    private static int selectedEnterpriseIndex;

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
        selectedEnterpriseIndex = 0;
    }

    public static String snapshot() {
        return snapshot;
    }

    public static List<PurchaseOption> catalog() {
        return catalog;
    }

    /** Returns the currently selected owner-scoped enterprise from the last server snapshot. */
    public static java.util.Optional<java.util.UUID> firstEnterpriseId() {
        List<java.util.UUID> ids = ownedEnterpriseIds();
        if (ids.isEmpty()) return java.util.Optional.empty();
        selectedEnterpriseIndex = Math.floorMod(selectedEnterpriseIndex, ids.size());
        return java.util.Optional.of(ids.get(selectedEnterpriseIndex));
    }

    public static void nextEnterprise() {
        int count = ownedEnterpriseIds().size();
        if (count > 0) selectedEnterpriseIndex = (selectedEnterpriseIndex + 1) % count;
    }

    public static int selectedEnterpriseNumber() {
        return ownedEnterpriseIds().isEmpty() ? 0
                : Math.floorMod(selectedEnterpriseIndex, ownedEnterpriseIds().size()) + 1;
    }

    public static int ownedEnterpriseCount() {
        return ownedEnterpriseIds().size();
    }

    private static List<java.util.UUID> ownedEnterpriseIds() {
        List<java.util.UUID> ids = new ArrayList<>();
        for (String line : snapshot.split("\\n")) {
            if (!line.startsWith("ID: ")) continue;
            try {
                ids.add(java.util.UUID.fromString(line.substring(4).trim()));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed presentation rows.
            }
        }
        return ids;
    }

    public static String displayName(String id) {
        return switch (id) {
            case "econgrowth:farm" -> "Ферма";
            case "econgrowth:sawmill" -> "Лесопилка";
            case "econgrowth:bakery" -> "Пекарня";
            default -> id;
        };
    }

    public static String displayCost(long units) {
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    public record PurchaseOption(String id, long cost) {}
}

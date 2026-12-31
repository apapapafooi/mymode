package ru.econgrowth.client;

import java.util.ArrayList;
import java.util.List;

/** Last server-confirmed enterprise data displayed by the client. */
public final class EnterpriseClientState {
    private static String snapshot = "Запрашиваем предприятия…";
    private static List<PurchaseOption> catalog = List.of();
    private static List<java.util.UUID> ownedIds = List.of();
    private static boolean selectedDetailOnly;
    private static int selectedEnterpriseIndex;
    private static int selectedLogisticsDestinationIndex = -1;
    private static final ru.econgrowth.client.EnterpriseCatalogPagination CATALOG_PAGINATION =
            new ru.econgrowth.client.EnterpriseCatalogPagination();
    private static String selectedWarehouseItemId = "";

    private EnterpriseClientState() {}

    public static void update(String value) {
        snapshot = value == null ? "" : value;
        selectedDetailOnly = snapshot.contains("SELECTED_DETAIL\ttrue");
    }

    public static void updateOwnedIndex(String encoded) {
        List<java.util.UUID> parsed = new ArrayList<>();
        if (encoded != null && !encoded.isBlank()) {
            for (String line : encoded.split("\\n")) {
                try {
                    parsed.add(java.util.UUID.fromString(line.trim()));
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed IDs; the server remains authoritative.
                }
            }
        }
        ownedIds = List.copyOf(parsed);
        if (!ownedIds.isEmpty()) selectedEnterpriseIndex = Math.floorMod(selectedEnterpriseIndex, ownedIds.size());
    }

    public static boolean needsSelectedDetail() {
        if (selectedDetailOnly || ownedIds.isEmpty()) return false;
        int detailCount = 0;
        for (String line : snapshot.split("\\n")) {
            if (line.startsWith("ID: ")) detailCount++;
        }
        return selectedEnterpriseIndex >= detailCount && selectedEnterpriseIndex < ownedIds.size();
    }

    public static void updateCatalog(String encoded) {
        List<PurchaseOption> parsed = new ArrayList<>();
        if (encoded != null && !encoded.isBlank()) {
            for (String line : encoded.split("\n")) {
                String[] fields = line.split("\t", 2);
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
        CATALOG_PAGINATION.reset();
    }

    public static void reset() {
        snapshot = "Запрашиваем предприятия…";
        catalog = List.of();
        ownedIds = List.of();
        selectedDetailOnly = false;
        selectedEnterpriseIndex = 0;
        selectedLogisticsDestinationIndex = -1;
        CATALOG_PAGINATION.reset();
        selectedWarehouseItemId = "";
    }

    public static String snapshot() {
        return snapshot;
    }

    /** Catalog pagination is independent from owned-enterprise selection. */
    public static int selectedCatalogPage(int pageSize) {
        return CATALOG_PAGINATION.selectedPage(catalog.size(), pageSize);
    }

    public static int catalogPageCount(int pageSize) {
        return CATALOG_PAGINATION.pageCount(catalog.size(), pageSize);
    }

    public static void nextCatalogPage(int pageSize) {
        CATALOG_PAGINATION.next(catalog.size(), pageSize);
    }

    public static void previousCatalogPage(int pageSize) {
        CATALOG_PAGINATION.previous(catalog.size(), pageSize);
    }

    public static void selectWarehouseItemId(String itemId) {
        selectedWarehouseItemId = itemId == null ? "" : itemId;
    }

    public static String selectedWarehouseItemId() {
        return selectedWarehouseItemId;
    }

    /** Returns only the currently selected enterprise block for a compact screen. */
    public static String selectedSnapshot() {
        String[] lines = snapshot.split("\n");
        List<Integer> idLines = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith("ID: ")) idLines.add(i);
        }
        if (idLines.isEmpty()) return snapshot;
        int selected = Math.floorMod(selectedEnterpriseIndex, idLines.size());
        int idLine = idLines.get(selected);
        int start = Math.max(0, idLine - 1);
        int end = selected + 1 < idLines.size()
                ? Math.max(start + 1, idLines.get(selected + 1) - 1)
                : lines.length;
        return String.join("\n", java.util.Arrays.copyOfRange(lines, start, end));
    }

    public static ProcurementView selectedProcurement() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length != 4 || !fields[0].equals("PROCUREMENT")) continue;
            try {
                long spend = Long.parseLong(fields[2]);
                int cycles = Integer.parseInt(fields[3]);
                if (spend < 0 || cycles < 1 || cycles > 4) break;
                return new ProcurementView(Boolean.parseBoolean(fields[1]), spend, cycles);
            } catch (NumberFormatException ignored) {
                break;
            }
        }
        return new ProcurementView(false, 0L, 1);
    }

    public record ProcurementView(boolean enabled, long maximumSpendUnits, int targetCycles) {}

    public static java.util.Optional<java.util.UUID> selectedPreferredSourceId() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length == 2 && fields[0].equals("INTERNAL_SOURCE") && !fields[1].isBlank()) {
                try {
                    return java.util.Optional.of(java.util.UUID.fromString(fields[1]));
                } catch (IllegalArgumentException ignored) {
                    return java.util.Optional.empty();
                }
            }
        }
        return java.util.Optional.empty();
    }

    public static String selectedPreferredSourceLabel() {
        var preferred = selectedPreferredSourceId();
        if (preferred.isEmpty()) return "Приоритет: авто";
        String id = preferred.get().toString();
        String[] lines = snapshot.split("\\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].equals("ID: " + id)) {
                String name = i > 0 ? lines[i - 1].trim() : "";
                int levelMarker = name.indexOf("  •");
                if (levelMarker > 0) name = name.substring(0, levelMarker).trim();
                if (!name.isBlank()) return "Поставщик: " + name;
            }
        }
        return "Приоритет: задан";
    }

    /** Cycles through owned suppliers and finally returns to automatic source ordering. */
    public static String nextPreferredSourceChoice() {
        List<java.util.UUID> candidates = new ArrayList<>(ownedEnterpriseIds());
        java.util.Optional<java.util.UUID> selected = firstEnterpriseId();
        selected.ifPresent(candidates::remove);
        if (candidates.isEmpty()) return "";
        java.util.Optional<java.util.UUID> current = selectedPreferredSourceId();
        if (current.isEmpty() || !candidates.contains(current.get())) return candidates.get(0).toString();
        int next = candidates.indexOf(current.get()) + 1;
        return next >= candidates.size() ? "" : candidates.get(next).toString();
    }

    public static int selectedDonorReserveCycles() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("DONOR_RESERVE")) {
                try {
                    int value = Integer.parseInt(fields[1]);
                    return value >= 1 && value <= 4 ? value : 1;
                } catch (NumberFormatException ignored) {
                    return 1;
                }
            }
        }
        return 1;
    }

    public static boolean selectedFallbackSourcesEnabled() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("INTERNAL_FALLBACK")) {
                return Boolean.parseBoolean(fields[1]);
            }
        }
        return true;
    }

    public static boolean selectedInternalSupplyEnabled() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("INTERNAL_SUPPLY")) {
                return Boolean.parseBoolean(fields[1]);
            }
        }
        return false;
    }

    public static ru.econgrowth.economy.enterprise.EnterpriseSaleTariff selectedSaleTariff() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("DIRECT_SALE_TARIFF")) {
                return ru.econgrowth.economy.enterprise.EnterpriseSaleTariff
                        .fromId(fields[1]).orElse(
                                ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY);
            }
        }
        return ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY;
    }

    public static String selectedSpecializationId() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("SPECIALIZATION")) {
                return ru.econgrowth.economy.enterprise.EnterpriseSpecialization
                        .fromId(fields[1]).map(ru.econgrowth.economy.enterprise.EnterpriseSpecialization::id)
                        .orElse("standard");
            }
        }
        return "standard";
    }

    public static String nextSpecializationId() {
        String[] ids = {"standard", "expansion", "economy", "quality"};
        String current = selectedSpecializationId();
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(current)) return ids[(i + 1) % ids.length];
        }
        return ids[0];
    }

    public static String specializationLabel(String id) {
        return ru.econgrowth.economy.enterprise.EnterpriseSpecialization.fromId(id)
                .map(ru.econgrowth.economy.enterprise.EnterpriseSpecialization::displayName)
                .orElse("Стандарт");
    }

    public static AutoSaleView selectedAutoSale() {
        for (String line : selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t");
            if (fields.length != 4 || !fields[0].equals("AUTO_SALE")) continue;
            try {
                int reserve = Integer.parseInt(fields[2]);
                int maximum = Integer.parseInt(fields[3]);
                if (reserve < 0 || maximum <= 0) break;
                return new AutoSaleView(Boolean.parseBoolean(fields[1]), reserve, maximum);
            } catch (NumberFormatException ignored) {
                break;
            }
        }
        return new AutoSaleView(false, 0, 64);
    }

    public record AutoSaleView(boolean enabled, int reservePerGood, int maximumItemsPerCycle) {}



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

    /** Returns the currently chosen owned logistics destination, excluding the source enterprise. */
    public static java.util.Optional<java.util.UUID> logisticsDestinationId() {
        List<java.util.UUID> ids = ownedEnterpriseIds();
        if (ids.size() < 2) return java.util.Optional.empty();
        int source = Math.floorMod(selectedEnterpriseIndex, ids.size());
        if (selectedLogisticsDestinationIndex < 0
                || selectedLogisticsDestinationIndex >= ids.size()
                || selectedLogisticsDestinationIndex == source) {
            selectedLogisticsDestinationIndex = (source + 1) % ids.size();
        }
        return java.util.Optional.of(ids.get(selectedLogisticsDestinationIndex));
    }

    /** Cycles through every other owned enterprise as the logistics recipient. */
    public static void cycleLogisticsDestination() {
        List<java.util.UUID> ids = ownedEnterpriseIds();
        if (ids.size() < 2) return;
        logisticsDestinationId();
        int source = Math.floorMod(selectedEnterpriseIndex, ids.size());
        int next = selectedLogisticsDestinationIndex;
        do {
            next = (next + 1) % ids.size();
        } while (next == source);
        selectedLogisticsDestinationIndex = next;
    }

    public static int logisticsDestinationNumber() {
        List<java.util.UUID> ids = ownedEnterpriseIds();
        return logisticsDestinationId().isEmpty() ? 0 : selectedLogisticsDestinationIndex + 1;
    }

    /** Backward-compatible default route used by the compact overview. */
    public static java.util.Optional<java.util.UUID> nextEnterpriseId() {
        return logisticsDestinationId();
    }

    public static int selectedEnterpriseNumber() {
        return ownedEnterpriseIds().isEmpty() ? 0
                : Math.floorMod(selectedEnterpriseIndex, ownedEnterpriseIds().size()) + 1;
    }

    public static int ownedEnterpriseCount() {
        return ownedEnterpriseIds().size();
    }

    private static List<java.util.UUID> ownedEnterpriseIds() {
        if (!ownedIds.isEmpty()) return ownedIds;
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
            case "econgrowth:brickworks" -> "Кирпичный завод";
            case "econgrowth:glassworks" -> "Стекольная мастерская";
            case "econgrowth:charcoal_kiln" -> "Угольная печь";
            case "econgrowth:paper_mill" -> "Бумажная фабрика";
            case "econgrowth:stoneworks" -> "Каменотёсная мастерская";
            case "econgrowth:sugar_refinery" -> "Сахарный завод";
            case "econgrowth:confectionery" -> "Кондитерская";
            case "econgrowth:smokehouse" -> "Коптильня";
            case "econgrowth:fish_smokehouse" -> "Рыбная коптильня";
            case "econgrowth:textile_mill" -> "Текстильная фабрика";
            case "econgrowth:pottery" -> "Гончарная мастерская";
            case "econgrowth:bookbindery" -> "Переплётная мастерская";
            case "econgrowth:mushroom_kitchen" -> "Грибная кухня";
            case "econgrowth:gold_smelter" -> "Золотоплавильня";
            default -> id;
        };
    }

    public static String displayCost(long units) {
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    public record PurchaseOption(String id, long cost) {}
}

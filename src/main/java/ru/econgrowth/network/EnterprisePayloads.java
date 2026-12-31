package ru.econgrowth.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Read-only enterprise list request and bounded server-authoritative presentation snapshot. */
public final class EnterprisePayloads {
    private EnterprisePayloads() {}

    public record RequestSnapshot() implements CustomPayload {
        public static final Id<RequestSnapshot> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_snapshot_request"));
        public static final PacketCodec<PacketByteBuf, RequestSnapshot> CODEC =
                PacketCodec.unit(new RequestSnapshot());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Requests one owner-authorized enterprise detail block without retransmitting the full portfolio. */
    public record SelectedSnapshotRequest(String enterpriseId) implements CustomPayload {
        public static final Id<SelectedSnapshotRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_selected_snapshot_request"));
        public static final PacketCodec<PacketByteBuf, SelectedSnapshotRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, SelectedSnapshotRequest::enterpriseId,
                        SelectedSnapshotRequest::new);

        public SelectedSnapshotRequest {
            if (enterpriseId == null || enterpriseId.isBlank() || enterpriseId.length() > 36) {
                throw new IllegalArgumentException("Invalid selected enterprise snapshot request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Complete compact list of owner enterprise IDs, independent of detail snapshot size. */
    public record OwnedEnterpriseIndexSnapshot(String entries) implements CustomPayload {
        public static final Id<OwnedEnterpriseIndexSnapshot> ID =
                new Id<>(Identifier.of("econgrowth", "owned_enterprise_index"));
        public static final PacketCodec<PacketByteBuf, OwnedEnterpriseIndexSnapshot> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, OwnedEnterpriseIndexSnapshot::entries,
                        OwnedEnterpriseIndexSnapshot::new);

        public OwnedEnterpriseIndexSnapshot {
            if (entries == null || entries.length() > 4096) {
                throw new IllegalArgumentException("Invalid owned enterprise index");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record Snapshot(String text) implements CustomPayload {
        public static final Id<Snapshot> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_snapshot"));
        public static final PacketCodec<PacketByteBuf, Snapshot> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, Snapshot::text, Snapshot::new);

        public Snapshot {
            if (text == null || text.length() > 30_000) {
                throw new IllegalArgumentException("Invalid enterprise snapshot text");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record PurchaseRequest(String definitionId) implements CustomPayload {
        public static final Id<PurchaseRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_purchase_request"));
        public static final PacketCodec<PacketByteBuf, PurchaseRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, PurchaseRequest::definitionId, PurchaseRequest::new);

        public PurchaseRequest {
            if (definitionId == null || definitionId.isBlank() || definitionId.length() > 256
                    || !definitionId.contains(":")) {
                throw new IllegalArgumentException("Invalid enterprise definition ID");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record CatalogSnapshot(String entries) implements CustomPayload {
        public static final Id<CatalogSnapshot> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_catalog_snapshot"));
        public static final PacketCodec<PacketByteBuf, CatalogSnapshot> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, CatalogSnapshot::entries, CatalogSnapshot::new);

        public CatalogSnapshot {
            if (entries == null || entries.length() > 4096) {
                throw new IllegalArgumentException("Invalid enterprise catalog snapshot");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record WarehouseTransferRequest(
            String enterpriseId, String itemId, int quantity, boolean deposit) implements CustomPayload {
        public static final Id<WarehouseTransferRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_warehouse_transfer"));
        public static final PacketCodec<PacketByteBuf, WarehouseTransferRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, WarehouseTransferRequest::enterpriseId,
                        PacketCodecs.STRING, WarehouseTransferRequest::itemId,
                        PacketCodecs.VAR_INT, WarehouseTransferRequest::quantity,
                        PacketCodecs.BOOL, WarehouseTransferRequest::deposit,
                        WarehouseTransferRequest::new);

        public WarehouseTransferRequest {
            if (enterpriseId == null || enterpriseId.length() > 36
                    || itemId == null || itemId.length() > 256
                    || quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid warehouse transfer request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record UpgradeRequest(String enterpriseId) implements CustomPayload {
        public static final Id<UpgradeRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_upgrade_request"));
        public static final PacketCodec<PacketByteBuf, UpgradeRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, UpgradeRequest::enterpriseId, UpgradeRequest::new);

        public UpgradeRequest {
            if (enterpriseId == null || enterpriseId.length() > 36) {
                throw new IllegalArgumentException("Invalid enterprise ID");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Owner-authorized operating profile selection for a modernized enterprise. */
    public record SpecializationRequest(String enterpriseId, String specializationId) implements CustomPayload {
        public static final Id<SpecializationRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_specialization"));
        public static final PacketCodec<PacketByteBuf, SpecializationRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, SpecializationRequest::enterpriseId,
                        PacketCodecs.STRING, SpecializationRequest::specializationId,
                        SpecializationRequest::new);

        public SpecializationRequest {
            if (enterpriseId == null || enterpriseId.isBlank() || enterpriseId.length() > 36
                    || specializationId == null || specializationId.isBlank() || specializationId.length() > 24) {
                throw new IllegalArgumentException("Invalid enterprise specialization request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record StartRequest(String enterpriseId) implements CustomPayload {
        public static final Id<StartRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_start_request"));
        public static final PacketCodec<PacketByteBuf, StartRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, StartRequest::enterpriseId, StartRequest::new);

        public StartRequest {
            if (enterpriseId == null || enterpriseId.length() > 36) {
                throw new IllegalArgumentException("Invalid enterprise ID");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Owner-authorized automatic procurement configuration; all limits are revalidated server-side. */
    public record ProcurementSettingsRequest(
            String enterpriseId, boolean enabled, boolean internalSupplyEnabled,
            String preferredSourceEnterpriseId, boolean fallbackSourcesEnabled, int donorReserveCycles,
            long maximumSpendUnits, int targetCycles)
            implements CustomPayload {
        public static final Id<ProcurementSettingsRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_procurement_settings"));
        private SupplierRoute supplierRoute() {
            return new SupplierRoute(preferredSourceEnterpriseId, fallbackSourcesEnabled, donorReserveCycles);
        }

        private static ProcurementSettingsRequest fromCodec(
                String enterpriseId, boolean enabled, boolean internalSupplyEnabled,
                SupplierRoute route, long maximumSpendUnits, int targetCycles) {
            return new ProcurementSettingsRequest(enterpriseId, enabled, internalSupplyEnabled,
                    route.preferredSourceEnterpriseId(), route.fallbackSourcesEnabled(), route.donorReserveCycles(),
                    maximumSpendUnits, targetCycles);
        }

        public static final PacketCodec<PacketByteBuf, ProcurementSettingsRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, ProcurementSettingsRequest::enterpriseId,
                        PacketCodecs.BOOL, ProcurementSettingsRequest::enabled,
                        PacketCodecs.BOOL, ProcurementSettingsRequest::internalSupplyEnabled,
                        PacketCodec.tuple(PacketCodecs.STRING, SupplierRoute::preferredSourceEnterpriseId,
                                PacketCodecs.BOOL, SupplierRoute::fallbackSourcesEnabled,
                                PacketCodecs.VAR_INT, SupplierRoute::donorReserveCycles,
                                SupplierRoute::new), ProcurementSettingsRequest::supplierRoute,
                        PacketCodecs.VAR_LONG, ProcurementSettingsRequest::maximumSpendUnits,
                        PacketCodecs.VAR_INT, ProcurementSettingsRequest::targetCycles,
                        ProcurementSettingsRequest::fromCodec);

        private record SupplierRoute(String preferredSourceEnterpriseId, boolean fallbackSourcesEnabled,
                                     int donorReserveCycles) {}

        public ProcurementSettingsRequest {
            if (enterpriseId == null || enterpriseId.length() > 36
                    || preferredSourceEnterpriseId == null || preferredSourceEnterpriseId.length() > 36
                    || donorReserveCycles < 1 || donorReserveCycles > 4
                    || maximumSpendUnits < 0 || maximumSpendUnits > 1_000_000_000L
                    || targetCycles < 1 || targetCycles > 4) {
                throw new IllegalArgumentException("Invalid enterprise procurement settings request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Owner-authorized direct-sale tariff selection for one enterprise. */
    public record SaleTariffRequest(String enterpriseId, String tariffId) implements CustomPayload {
        public static final Id<SaleTariffRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_sale_tariff"));
        public static final PacketCodec<PacketByteBuf, SaleTariffRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, SaleTariffRequest::enterpriseId,
                        PacketCodecs.STRING, SaleTariffRequest::tariffId,
                        SaleTariffRequest::new);

        public SaleTariffRequest {
            if (enterpriseId == null || enterpriseId.isBlank() || enterpriseId.length() > 36
                    || tariffId == null || tariffId.isBlank() || tariffId.length() > 16) {
                throw new IllegalArgumentException("Invalid enterprise sale tariff request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Owner-authorized automatic sale configuration with bounded stock and cycle limits. */
    public record AutoSaleSettingsRequest(
            String enterpriseId, boolean enabled, int reservePerGood, int maximumItemsPerCycle)
            implements CustomPayload {
        public static final Id<AutoSaleSettingsRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_auto_sale_settings"));
        public static final PacketCodec<PacketByteBuf, AutoSaleSettingsRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, AutoSaleSettingsRequest::enterpriseId,
                        PacketCodecs.BOOL, AutoSaleSettingsRequest::enabled,
                        PacketCodecs.VAR_INT, AutoSaleSettingsRequest::reservePerGood,
                        PacketCodecs.VAR_INT, AutoSaleSettingsRequest::maximumItemsPerCycle,
                        AutoSaleSettingsRequest::new);

        public AutoSaleSettingsRequest {
            if (enterpriseId == null || enterpriseId.length() > 36
                    || reservePerGood < 0 || reservePerGood > 1_000_000
                    || maximumItemsPerCycle <= 0 || maximumItemsPerCycle > 1_000_000) {
                throw new IllegalArgumentException("Invalid enterprise automatic sale settings");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Requests a server-calculated, non-mutating sale quote for warehouse goods. */
    public record WarehouseSalePreviewRequest(
            String enterpriseId, String itemId, int quantity) implements CustomPayload {
        public static final Id<WarehouseSalePreviewRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_sale_preview"));
        public static final PacketCodec<PacketByteBuf, WarehouseSalePreviewRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, WarehouseSalePreviewRequest::enterpriseId,
                        PacketCodecs.STRING, WarehouseSalePreviewRequest::itemId,
                        PacketCodecs.VAR_INT, WarehouseSalePreviewRequest::quantity,
                        WarehouseSalePreviewRequest::new);

        public WarehouseSalePreviewRequest {
            if (enterpriseId == null || enterpriseId.length() > 36
                    || itemId == null || itemId.isBlank() || itemId.length() > 256
                    || !itemId.contains(":") || quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid warehouse sale preview");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Confirms a warehouse sale; the server repeats every validation before commit. */
    public record WarehouseSaleRequest(
            String enterpriseId, String itemId, int quantity) implements CustomPayload {
        public static final Id<WarehouseSaleRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_sale_request"));
        public static final PacketCodec<PacketByteBuf, WarehouseSaleRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, WarehouseSaleRequest::enterpriseId,
                        PacketCodecs.STRING, WarehouseSaleRequest::itemId,
                        PacketCodecs.VAR_INT, WarehouseSaleRequest::quantity,
                        WarehouseSaleRequest::new);

        public WarehouseSaleRequest {
            if (enterpriseId == null || enterpriseId.length() > 36
                    || itemId == null || itemId.isBlank() || itemId.length() > 256
                    || !itemId.contains(":") || quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid warehouse sale request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Moves goods from one owned enterprise warehouse to another without a market transaction. */
    public record InterEnterpriseTransferRequest(
            String sourceEnterpriseId, String destinationEnterpriseId, String itemId, int quantity)
            implements CustomPayload {
        public static final Id<InterEnterpriseTransferRequest> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_interwarehouse_transfer"));
        public static final PacketCodec<PacketByteBuf, InterEnterpriseTransferRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, InterEnterpriseTransferRequest::sourceEnterpriseId,
                        PacketCodecs.STRING, InterEnterpriseTransferRequest::destinationEnterpriseId,
                        PacketCodecs.STRING, InterEnterpriseTransferRequest::itemId,
                        PacketCodecs.VAR_INT, InterEnterpriseTransferRequest::quantity,
                        InterEnterpriseTransferRequest::new);

        public InterEnterpriseTransferRequest {
            if (sourceEnterpriseId == null || sourceEnterpriseId.length() > 36
                    || destinationEnterpriseId == null || destinationEnterpriseId.length() > 36
                    || itemId == null || itemId.isBlank() || itemId.length() > 256
                    || !itemId.contains(":") || quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid inter-enterprise warehouse transfer");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }
}

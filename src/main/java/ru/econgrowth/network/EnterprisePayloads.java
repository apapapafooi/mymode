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

    public record Snapshot(String text) implements CustomPayload {
        public static final Id<Snapshot> ID =
                new Id<>(Identifier.of("econgrowth", "enterprise_snapshot"));
        public static final PacketCodec<PacketByteBuf, Snapshot> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, Snapshot::text, Snapshot::new);

        public Snapshot {
            if (text == null || text.length() > 8192) {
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
}

package ru.econgrowth.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Identifier;

/** Client requests and server snapshots for the shared global market. */
public final class MarketPayloads {
    private MarketPayloads() {}

    public record RequestSnapshot() implements CustomPayload {
        public static final Id<RequestSnapshot> ID =
                new Id<>(Identifier.of("econgrowth", "market_snapshot_request"));
        public static final PacketCodec<PacketByteBuf, RequestSnapshot> CODEC =
                PacketCodec.unit(new RequestSnapshot());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record SellRequest(int quantity) implements CustomPayload {
        public static final Id<SellRequest> ID =
                new Id<>(Identifier.of("econgrowth", "market_sell_request"));
        public static final PacketCodec<PacketByteBuf, SellRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.VAR_INT, SellRequest::quantity, SellRequest::new);

        public SellRequest {
            if (quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid market sale quantity");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Purchase a catalog item; the server resolves its authoritative price and stock. */
    public record BuyRequest(String itemId, int quantity) implements CustomPayload {
        public static final Id<BuyRequest> ID =
                new Id<>(Identifier.of("econgrowth", "market_buy_request"));
        public static final PacketCodec<PacketByteBuf, BuyRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, BuyRequest::itemId,
                        PacketCodecs.VAR_INT, BuyRequest::quantity, BuyRequest::new);

        public BuyRequest {
            if (itemId == null || itemId.isBlank() || itemId.length() > 256
                    || !itemId.contains(":") || quantity <= 0 || quantity > 1_000_000) {
                throw new IllegalArgumentException("Invalid market purchase request");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() { return ID; }
    }

    public record ContractFulfillRequest() implements CustomPayload {
        public static final Id<ContractFulfillRequest> ID =
                new Id<>(Identifier.of("econgrowth", "market_contract_fulfill"));
        public static final PacketCodec<PacketByteBuf, ContractFulfillRequest> CODEC =
                PacketCodec.unit(new ContractFulfillRequest());
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }

    /** Plain bounded presentation data; the client never supplies market state. */
    public record Snapshot(String text) implements CustomPayload {
        public static final Id<Snapshot> ID =
                new Id<>(Identifier.of("econgrowth", "market_snapshot"));
        public static final PacketCodec<PacketByteBuf, Snapshot> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, Snapshot::text, Snapshot::new);

        public Snapshot {
            if (text == null || text.length() > 8192) {
                throw new IllegalArgumentException("Invalid market snapshot text");
            }
        }

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}

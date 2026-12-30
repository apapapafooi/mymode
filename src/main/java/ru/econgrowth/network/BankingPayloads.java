package ru.econgrowth.network;

import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Network messages for the server-authoritative bank UI. */
public final class BankingPayloads {
    private BankingPayloads() {}

    public record RequestBalance() implements CustomPayload {
        public static final Id<RequestBalance> ID = new Id<>(net.minecraft.util.Identifier.of("econgrowth", "request_balance"));
        public static final PacketCodec<net.minecraft.network.PacketByteBuf, RequestBalance> CODEC =
                PacketCodec.unit(new RequestBalance());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record TransferRequest(String recipientName, long amount) implements CustomPayload {
        public static final Id<TransferRequest> ID = new Id<>(net.minecraft.util.Identifier.of("econgrowth", "transfer_request"));
        public static final PacketCodec<net.minecraft.network.PacketByteBuf, TransferRequest> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, TransferRequest::recipientName,
                        PacketCodecs.VAR_LONG, TransferRequest::amount, TransferRequest::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record BankUpdate(long balance, String message) implements CustomPayload {
        public static final Id<BankUpdate> ID = new Id<>(net.minecraft.util.Identifier.of("econgrowth", "bank_update"));
        public static final PacketCodec<net.minecraft.network.PacketByteBuf, BankUpdate> CODEC =
                PacketCodec.tuple(PacketCodecs.VAR_LONG, BankUpdate::balance,
                        PacketCodecs.STRING, BankUpdate::message, BankUpdate::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}

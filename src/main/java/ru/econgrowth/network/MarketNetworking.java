package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.persistence.EconomyState;

/** Server-authoritative read-only market snapshot synchronization. */
public final class MarketNetworking {
    private MarketNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                MarketPayloads.RequestSnapshot.ID, MarketPayloads.RequestSnapshot.CODEC);
        PayloadTypeRegistry.playS2C().register(
                MarketPayloads.Snapshot.ID, MarketPayloads.Snapshot.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.RequestSnapshot.ID,
                (payload, context) -> sendSnapshot(context.player()));
    }

    private static void sendSnapshot(net.minecraft.server.network.ServerPlayerEntity player) {
        EconomyState economy = EconomyState.get(player.getServer());
        MarketPeriod period = economy.marketPeriod();
        String snapshot = MarketSnapshotFormatter.format(
                economy.marketPriceSnapshot().orElse(null), period);
        ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(snapshot));
    }
}

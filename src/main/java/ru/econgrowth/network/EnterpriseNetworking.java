package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import ru.econgrowth.persistence.EconomyState;

/** Owner-scoped enterprise UI synchronization. No economic mutation is client-authoritative. */
public final class EnterpriseNetworking {
    private EnterpriseNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.RequestSnapshot.ID, EnterprisePayloads.RequestSnapshot.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.Snapshot.ID, EnterprisePayloads.Snapshot.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.RequestSnapshot.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getWorld().getTime())));
                });
    }
}

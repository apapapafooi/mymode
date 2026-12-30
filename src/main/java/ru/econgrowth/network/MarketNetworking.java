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
        MarketPeriod period = EconomyState.get(player.getServer()).marketPeriod();
        if (period == null) {
            ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(
                    "Глобальный рынок пока не настроен.\n"
                    + "Котировки и лимиты появятся после загрузки рыночной конфигурации."));
            return;
        }

        StringBuilder text = new StringBuilder();
        text.append("Остаток бюджета рынка: ")
                .append(period.remainingCashBudget().units()).append('\n');
        text.append("Остаток спроса по товарам:\n");
        period.snapshotRemainingDemand().entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .limit(128)
                .forEach(entry -> text.append(entry.getKey())
                        .append(" — ").append(entry.getValue()).append('\n'));
        if (period.snapshotRemainingDemand().size() > 128) {
            text.append("… список сокращён до 128 товаров");
        }
        ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(text.toString()));
    }
}

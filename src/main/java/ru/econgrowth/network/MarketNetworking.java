package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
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
        java.util.Optional<MarketPriceBook.Snapshot> priceSnapshot = economy.marketPriceSnapshot();
        if (period == null && priceSnapshot.isEmpty()) {
            ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(
                    "Глобальный рынок пока не настроен.\n"
                    + "Котировки и лимиты появятся после загрузки рыночной конфигурации."));
            return;
        }

        StringBuilder text = new StringBuilder();
        if (priceSnapshot.isPresent()) {
            MarketPriceBook.Snapshot prices = priceSnapshot.get();
            text.append("Котировки (ревизия ").append(prices.revision()).append("):\\n");
            prices.quotes().stream()
                    .sorted(java.util.Comparator.comparing(
                            ru.econgrowth.economy.market.MarketQuote::goodId))
                    .limit(64)
                    .forEach(quote -> text.append(quote.goodId())
                            .append(" — цена: ").append(quote.unitPrice().units())
                            .append(", спрос: ")
                            .append(period == null ? quote.availableDemand()
                                    : period.remainingDemand(quote.goodId()))
                            .append('\\n'));
            if (prices.quotes().size() > 64) {
                text.append("… показаны первые 64 товара\\n");
            }
        } else {
            text.append("Котировки ещё не настроены.\\n");
        }
        if (period == null) {
            text.append("Рыночный бюджет и лимиты пока не настроены.");
            ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(text.toString()));
            return;
        }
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

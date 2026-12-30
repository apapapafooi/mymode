package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import ru.econgrowth.economy.market.BetaMarketService;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.InventoryMarketSaleService;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MinecraftGoodAdapter;
import ru.econgrowth.persistence.EconomyState;

/** Server-authoritative market snapshots and manual inventory sales. */
public final class MarketNetworking {
    private MarketNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                MarketPayloads.RequestSnapshot.ID, MarketPayloads.RequestSnapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                MarketPayloads.SellRequest.ID, MarketPayloads.SellRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                MarketPayloads.BuyRequest.ID, MarketPayloads.BuyRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                MarketPayloads.ContractFulfillRequest.ID, MarketPayloads.ContractFulfillRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                MarketPayloads.Snapshot.ID, MarketPayloads.Snapshot.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.ContractFulfillRequest.ID,
                (payload, context) -> handleContract(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.RequestSnapshot.ID,
                (payload, context) -> sendSnapshot(context.player()));

        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.SellRequest.ID,
                (payload, context) -> handleSale(context.player(), payload.quantity()));
        ServerPlayNetworking.registerGlobalReceiver(MarketPayloads.BuyRequest.ID,
                (payload, context) -> handlePurchase(context.player(), payload.itemId(), payload.quantity()));
    }

    private static void handleContract(ServerPlayerEntity player) {
        EconomyState economy = EconomyState.get(player.getServer());
        long day = player.getServer().getOverworld().getTime() / 24_000L;
        var contract = economy.dailyMarketContract(player.getUuid(), day).orElse(null);
        var result = economy.fulfillDailyMarketContract(player.getUuid(), player.getInventory(), day);
        String message = switch (result) {
            case COMPLETED -> "Контракт выполнен! Получено "
                    + (contract.reward().units() / 100) + "."
                    + String.format(java.util.Locale.ROOT, "%02d", contract.reward().units() % 100)
                    + " монет.";
            case ALREADY_COMPLETED -> "Сегодняшний контракт уже выполнен. Новый появится завтра.";
            case UNAVAILABLE -> "Контракт сейчас недоступен: дождись обновления рынка.";
            case ACCOUNT_NOT_READY -> "Банковский счёт не готов.";
            case INSUFFICIENT_ITEMS -> "Не хватает предметов для выполнения контракта.";
            case INVENTORY_CHANGED -> "Инвентарь изменился. Повтори попытку.";
            case REWARD_OVERFLOW -> "Невозможно зачислить награду: превышен лимит баланса.";
        };
        sendResult(player, message);
        sendSnapshot(player);
    }

    private static void handlePurchase(ServerPlayerEntity player, String itemId, int quantity) {
        EconomyState economy = EconomyState.get(player.getServer());
        var good = CoreGoodCatalog.catalog().findByItem(itemId).orElse(null);
        var prices = economy.marketPriceBook(CoreGoodCatalog.catalog()).orElse(null);
        if (good == null || prices == null) {
            sendResult(player, "Этот товар сейчас недоступен для покупки.");
            sendSnapshot(player);
            return;
        }
        var quote = prices.quote(good.id()).orElse(null);
        var itemIdentifier = net.minecraft.util.Identifier.tryParse(itemId);
        var item = itemIdentifier == null ? null
                : net.minecraft.registry.Registries.ITEM.getOrEmpty(itemIdentifier).orElse(null);
        if (quote == null || item == null) {
            sendResult(player, "Не удалось получить предложение на этот товар.");
            sendSnapshot(player);
            return;
        }

        var result = economy.purchasePlayerGoods(player.getUuid(), good.id(), quantity,
                quote.unitPrice(), new net.minecraft.item.ItemStack(item), player.getInventory());
        String message = switch (result.status()) {
            case PURCHASED -> "Куплено: " + quantity + " шт. Списано " + money(result.totalCost()) + ".";
            case INVALID_REQUEST -> "Укажи корректное количество.";
            case INVALID_GOOD -> "Этот товар не продаётся на рынке.";
            case ACCOUNT_NOT_READY -> "Банковский счёт не готов.";
            case INSUFFICIENT_FUNDS -> "Недостаточно денег для покупки.";
            case INSUFFICIENT_STOCK -> "Товар закончился на складе рынка.";
            case INVENTORY_FULL -> "Недостаточно места в инвентаре.";
            case AMOUNT_OVERFLOW -> "Сумма покупки слишком велика.";
        };
        sendResult(player, message);
        sendSnapshot(player);
    }

    private static void handleSale(ServerPlayerEntity player, int quantity) {
        EconomyState economy = EconomyState.get(player.getServer());
        MarketPeriod period = economy.marketPeriod();
        var prices = economy.marketPriceBook(CoreGoodCatalog.catalog()).orElse(null);
        if (period == null || prices == null) {
            sendResult(player, "Рынок ещё запускается. Попробуй через секунду.");
            return;
        }

        InventoryMarketSaleService.Result result = InventoryMarketSaleService.sell(
                player,
                economy,
                new MinecraftGoodAdapter(CoreGoodCatalog.catalog()),
                prices,
                period,
                BetaMarketService.manualSaleCommission(),
                quantity,
                player.getServer().getOverworld().getTime() / 24_000L);

        if (result.accepted()) {
            var sale = result.sale();
            sendResult(player, "Продано: " + sale.quantity()
                    + " шт. Выручка " + money(sale.gross())
                    + ", комиссия " + money(sale.commission())
                    + ", получено " + money(sale.netProceeds()) + ".");
        } else {
            sendResult(player, rejectionMessage(result.rejection()));
        }
        sendSnapshot(player);
    }

    private static String rejectionMessage(InventoryMarketSaleService.Rejection rejection) {
        return switch (rejection) {
            case INVALID_QUANTITY -> "Укажи корректное количество.";
            case UNSUPPORTED_ITEM -> "Этот предмет не торгуется на рынке.";
            case NO_QUOTE -> "Для этого товара нет котировки.";
            case QUOTE_DEMAND_LIMIT, DEMAND_LIMIT -> "На этот товар временно исчерпан спрос.";
            case INSUFFICIENT_ITEMS -> "В инвентаре недостаточно таких предметов.";
            case INVENTORY_CHANGED -> "Инвентарь изменился. Повтори операцию.";
            case ACCOUNT_NOT_READY -> "Банковский счёт не готов.";
            case NO_DEMAND -> "На рынке сейчас нет спроса на этот товар.";
            case MARKET_CASH_LIMIT -> "У рынка закончился денежный бюджет на этот период.";
            case AMOUNT_OVERFLOW -> "Сумма сделки слишком велика.";
            case INVALID_REQUEST -> "Сделка отклонена.";
        };
    }

    private static String money(ru.econgrowth.economy.money.Money amount) {
        long units = amount.units();
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    private static void sendResult(ServerPlayerEntity player, String message) {
        long balance = EconomyState.get(player.getServer()).balanceOfPlayer(player.getUuid()).units();
        player.sendMessage(net.minecraft.text.Text.literal(message), false);
        ServerPlayNetworking.send(player, new BankingPayloads.BankUpdate(balance, message));
    }

    private static void sendSnapshot(ServerPlayerEntity player) {
        EconomyState economy = EconomyState.get(player.getServer());
        MarketPeriod period = economy.marketPeriod();
        String snapshot = MarketSnapshotFormatter.format(
                economy.marketPriceSnapshot().orElse(null), period,
                economy.marketSignalsSnapshot(), economy.marketPeriodIndex());
        long day = player.getServer().getOverworld().getTime() / 24_000L;
        var contract = economy.dailyMarketContract(player.getUuid(), day).orElse(null);
        if (contract != null) {
            String state = economy.hasCompletedDailyMarketContract(player.getUuid(), day) ? "COMPLETED" : "OPEN";
            String translationKey = CoreGoodCatalog.catalog().findGood(contract.goodId())
                    .map(ru.econgrowth.economy.market.GoodDefinition::translationKey).orElse("item.minecraft.air");
            String row = "DAILY_CONTRACT\\t" + contract.goodId() + "\\t"
                    + contract.quantity() + "\\t" + contract.reward().units() + "\\t"
                    + state + "\\t" + translationKey + "\\n";
            snapshot = row + snapshot;
        }
        var reputation = economy.marketReputation(player.getUuid());
        String reputationRow = "MARKET_REPUTATION\\t" + reputation.points() + "\\t"
                + reputation.completedContracts() + "\\t" + reputation.currentStreak() + "\\t"
                + reputation.rankId() + "\\t" + reputation.nextRewardBonusBasisPoints() + "\\n";
        snapshot = snapshot.replaceFirst("\\n", "\\n" + reputationRow);
        ServerPlayNetworking.send(player, new MarketPayloads.Snapshot(snapshot));
    }
}

package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import ru.econgrowth.economy.ledger.TransferResult;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

/** Server-authoritative bank requests. The sender identity always comes from the connection. */
public final class BankingNetworking {
    private BankingNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                BankingPayloads.RequestBalance.ID, BankingPayloads.RequestBalance.CODEC);
        PayloadTypeRegistry.playC2S().register(
                BankingPayloads.TransferRequest.ID, BankingPayloads.TransferRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                BankingPayloads.BankUpdate.ID, BankingPayloads.BankUpdate.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(BankingPayloads.RequestBalance.ID,
                (payload, context) -> sendBalance(context.player(), "Баланс обновлён."));

        ServerPlayNetworking.registerGlobalReceiver(BankingPayloads.TransferRequest.ID,
                (payload, context) -> handleTransfer(context.player(), payload));
    }

    private static void handleTransfer(ServerPlayerEntity sender,
                                       BankingPayloads.TransferRequest request) {
        String recipientName = request.recipientName().trim();
        if (recipientName.isEmpty() || recipientName.length() > 16) {
            sendBalance(sender, "Укажи корректный ник получателя.");
            return;
        }
        if (request.amount() <= 0) {
            sendBalance(sender, "Сумма должна быть больше нуля.");
            return;
        }

        ServerPlayerEntity recipient = sender.getServer().getPlayerManager().getPlayer(recipientName);
        if (recipient == null) {
            sendBalance(sender, "Получатель должен быть в сети.");
            return;
        }
        if (recipient.getUuid().equals(sender.getUuid())) {
            sendBalance(sender, "Нельзя переводить деньги самому себе.");
            return;
        }

        EconomyState state = EconomyState.get(sender.getServer());
        try {
            TransferResult result = state.transferBetweenPlayers(
                    sender.getUuid(), recipient.getUuid(), Money.of(request.amount()));
            if (!result.succeeded()) {
                sendBalance(sender, result.status() == TransferResult.Status.INSUFFICIENT_FUNDS
                        ? "Недостаточно средств."
                        : "Не удалось найти банковский счёт.");
                return;
            }

            sendBalance(sender, "Перевод выполнен: " + money(request.amount()) + " → " + recipientName + ".");
            sendBalance(recipient, "Получен перевод от " + sender.getGameProfile().getName()
                    + ": " + money(request.amount()) + ".");
        } catch (ArithmeticException | IllegalArgumentException exception) {
            sendBalance(sender, "Перевод отклонён: проверь сумму и баланс.");
        }
    }

    private static String money(long units) {
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    private static void sendBalance(ServerPlayerEntity player, String message) {
        long balance = EconomyState.get(player.getServer()).balanceOfPlayer(player.getUuid()).units();
        ServerPlayNetworking.send(player, new BankingPayloads.BankUpdate(balance, message));
    }
}

package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import ru.econgrowth.persistence.EconomyState;
import ru.econgrowth.economy.enterprise.BetaUpgradePolicy;

/** Owner-scoped enterprise UI synchronization. No economic mutation is client-authoritative. */
public final class EnterpriseNetworking {
    private EnterpriseNetworking() {}

    private static java.util.UUID parseUuid(String value) {
        try {
            return java.util.UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.RequestSnapshot.ID, EnterprisePayloads.RequestSnapshot.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.Snapshot.ID, EnterprisePayloads.Snapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.PurchaseRequest.ID, EnterprisePayloads.PurchaseRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.CatalogSnapshot.ID, EnterprisePayloads.CatalogSnapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.WarehouseTransferRequest.ID, EnterprisePayloads.WarehouseTransferRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.StartRequest.ID, EnterprisePayloads.StartRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.UpgradeRequest.ID, EnterprisePayloads.UpgradeRequest.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.RequestSnapshot.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getServer().getOverworld().getTime())));
                    StringBuilder catalog = new StringBuilder();
                    var definitions = ru.econgrowth.economy.enterprise.EnterpriseDefinitionCatalog.global()
                            .all().stream()
                            .sorted(java.util.Comparator.comparing(
                                    ru.econgrowth.economy.enterprise.EnterpriseDefinition::id))
                            .toList();
                    for (var definition : definitions) {
                        String row = definition.id() + "\t" + definition.purchaseCost().units();
                        int separatorLength = catalog.isEmpty() ? 0 : 1;
                        if (catalog.length() + separatorLength + row.length() > 4096) {
                            break;
                        }
                        if (separatorLength != 0) {
                            catalog.append('\n');
                        }
                        catalog.append(row);
                    }
                    ServerPlayNetworking.send(player,
                            new EnterprisePayloads.CatalogSnapshot(catalog.toString()));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.PurchaseRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    var result = economy.purchaseEnterprise(
                            player.getUuid(), payload.definitionId(), player.getServer().getOverworld().getTime());
                    String messageKey = switch (result.status()) {
                        case PURCHASED -> "message.econgrowth.enterprise_purchase.success";
                        case NOT_AVAILABLE -> "message.econgrowth.enterprise_purchase.unavailable";
                        case ACCOUNT_NOT_READY -> "message.econgrowth.enterprise_purchase.account";
                        case INSUFFICIENT_FUNDS -> "message.econgrowth.enterprise_purchase.funds";
                        case LIMIT_REACHED -> "message.econgrowth.enterprise_purchase.limit";
                        case INVALID_DEFINITION, INVALID_REQUEST ->
                                "message.econgrowth.enterprise_purchase.invalid";
                    };
                    player.sendMessage(net.minecraft.text.Text.translatable(
                            messageKey, payload.definitionId()), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getServer().getOverworld().getTime())));
                });

        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.WarehouseTransferRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    var itemId = net.minecraft.util.Identifier.tryParse(payload.itemId());
                    if (enterpriseId == null || itemId == null) {
                        player.sendMessage(net.minecraft.text.Text.translatable(
                                "message.econgrowth.enterprise_transfer.invalid"), false);
                        return;
                    }
                    var item = net.minecraft.registry.Registries.ITEM.getOrEmpty(itemId).orElse(null);
                    if (item == null) {
                        player.sendMessage(net.minecraft.text.Text.translatable(
                                "message.econgrowth.enterprise_transfer.invalid"), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    int moved = payload.deposit()
                            ? economy.depositToEnterprise(player.getUuid(), enterpriseId,
                                    player.getInventory(), new net.minecraft.item.ItemStack(item), payload.quantity())
                            : economy.withdrawFromEnterprise(player.getUuid(), enterpriseId,
                                    player.getInventory(), new net.minecraft.item.ItemStack(item), payload.quantity());
                    player.sendMessage(net.minecraft.text.Text.translatable(
                            moved > 0 ? "message.econgrowth.enterprise_transfer.success"
                                    : "message.econgrowth.enterprise_transfer.failed",
                            moved, payload.itemId()), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getServer().getOverworld().getTime())));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.StartRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    if (enterpriseId == null) {
                        player.sendMessage(net.minecraft.text.Text.translatable(
                                "message.econgrowth.enterprise_start.invalid"), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    var enterprise = economy.enterprise(player.getUuid(), enterpriseId);
                    if (enterprise.isEmpty()) {
                        player.sendMessage(net.minecraft.text.Text.translatable(
                                "message.econgrowth.enterprise_start.not_found"), false);
                        return;
                    }
                    var profile = ru.econgrowth.economy.enterprise.EnterpriseRecipeCatalog.global()
                            .find(enterprise.get().definitionId());
                    if (profile.isEmpty()) {
                        player.sendMessage(net.minecraft.text.Text.translatable(
                                "message.econgrowth.enterprise_start.no_recipe"), false);
                        return;
                    }
                    var status = economy.resumeEnterprise(player.getUuid(), enterpriseId,
                            profile.get().recipe(), profile.get().cycleCost(), player.getServer().getOverworld().getTime());
                    String key = switch (status) {
                        case RESUMED, ALREADY_RUNNING -> "message.econgrowth.enterprise_start.success";
                        case INSUFFICIENT_FUNDS -> "message.econgrowth.enterprise_start.funds";
                        case MISSING_INPUTS -> "message.econgrowth.enterprise_start.inputs";
                        case OUTPUT_FULL -> "message.econgrowth.enterprise_start.output_full";
                        case UPGRADE_IN_PROGRESS -> "message.econgrowth.enterprise_start.upgrading";
                        case ENTERPRISE_NOT_FOUND, WAREHOUSE_NOT_FOUND ->
                                "message.econgrowth.enterprise_start.not_found";
                    };
                    player.sendMessage(net.minecraft.text.Text.translatable(key), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getServer().getOverworld().getTime())));
                });

        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.UpgradeRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    if (enterpriseId == null) {
                        player.sendMessage(net.minecraft.text.Text.literal("Не удалось определить предприятие."), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    var enterprise = economy.enterprise(player.getUuid(), enterpriseId);
                    if (enterprise.isEmpty()) {
                        player.sendMessage(net.minecraft.text.Text.literal("Предприятие не найдено."), false);
                        return;
                    }
                    int targetLevel = enterprise.get().level() + 1;
                    var plan = BetaUpgradePolicy.nextPlan(enterprise.get().definitionId(), targetLevel);
                    if (plan.isEmpty()) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "В Beta-1 достигнут максимальный уровень этого предприятия."), false);
                        return;
                    }
                    var result = economy.purchaseEnterpriseUpgrade(
                            player.getUuid(), enterpriseId, player.getInventory(), plan.get(),
                            player.getServer().getOverworld().getTime());
                    String message = switch (result) {
                        case SUCCESS -> "Модернизация началась. Производство временно остановлено.";
                        case ENTERPRISE_NOT_FOUND -> "Предприятие не найдено.";
                        case NOT_AVAILABLE -> "Сейчас это улучшение недоступно.";
                        case INVALID_PLAN, INVALID_RESOURCE -> "План модернизации некорректен.";
                        case INSUFFICIENT_FUNDS -> "Недостаточно денег для модернизации.";
                        case MISSING_RESOURCES -> "Не хватает ресурсов для модернизации.";
                    };
                    player.sendMessage(net.minecraft.text.Text.literal(message), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
                });
    }
}

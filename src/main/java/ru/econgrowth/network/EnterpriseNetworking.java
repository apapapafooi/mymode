package ru.econgrowth.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import ru.econgrowth.persistence.EconomyState;
import ru.econgrowth.economy.enterprise.BetaUpgradePolicy;
import ru.econgrowth.economy.market.BetaMarketService;
import ru.econgrowth.economy.market.CoreGoodCatalog;
import ru.econgrowth.economy.market.MarketSalePreview;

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

    private static void sendOwnedIndex(net.minecraft.server.network.ServerPlayerEntity player,
                                       EconomyState economy) {
        String entries = economy.enterprisesOf(player.getUuid()).stream()
                .map(enterprise -> enterprise.id().toString())
                .collect(java.util.stream.Collectors.joining("\\n"));
        ServerPlayNetworking.send(player, new EnterprisePayloads.OwnedEnterpriseIndexSnapshot(entries));
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.RequestSnapshot.ID, EnterprisePayloads.RequestSnapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.SelectedSnapshotRequest.ID, EnterprisePayloads.SelectedSnapshotRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.OwnedEnterpriseIndexSnapshot.ID,
                EnterprisePayloads.OwnedEnterpriseIndexSnapshot.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.Snapshot.ID, EnterprisePayloads.Snapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.PurchaseRequest.ID, EnterprisePayloads.PurchaseRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.CatalogSnapshot.ID, EnterprisePayloads.CatalogSnapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.WarehouseTransferRequest.ID, EnterprisePayloads.WarehouseTransferRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.InterEnterpriseTransferRequest.ID,
                EnterprisePayloads.InterEnterpriseTransferRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.StartRequest.ID, EnterprisePayloads.StartRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.WarehouseSalePreviewRequest.ID, EnterprisePayloads.WarehouseSalePreviewRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.WarehouseSaleRequest.ID, EnterprisePayloads.WarehouseSaleRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.UpgradeRequest.ID, EnterprisePayloads.UpgradeRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.ProcurementSettingsRequest.ID,
                EnterprisePayloads.ProcurementSettingsRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.AutoSaleSettingsRequest.ID,
                EnterprisePayloads.AutoSaleSettingsRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.SaleTariffRequest.ID,
                EnterprisePayloads.SaleTariffRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.SpecializationRequest.ID,
                EnterprisePayloads.SpecializationRequest.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.SaleTariffRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    var tariff = ru.econgrowth.economy.enterprise.EnterpriseSaleTariff
                            .fromId(payload.tariffId()).orElse(null);
                    if (enterpriseId == null || tariff == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Тариф не изменён: некорректный запрос."), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    if (!economy.setEnterpriseSaleTariff(player.getUuid(), enterpriseId, tariff)) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Тариф не изменён: предприятие не найдено или принадлежит другому игроку."), false);
                    } else {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Тариф прямой продажи: " + tariff.displayName()
                                        + " (" + (tariff.feeBasisPoints() / 100.0) + "%)."), false);
                    }
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.SpecializationRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    var specialization = ru.econgrowth.economy.enterprise.EnterpriseSpecialization
                            .fromId(payload.specializationId()).orElse(null);
                    EconomyState economy = EconomyState.get(player.getServer());
                    String message;
                    if (enterpriseId == null || specialization == null) {
                        message = "Специализация не изменена: некорректный запрос.";
                    } else {
                        var result = economy.setEnterpriseSpecialization(
                                player.getUuid(), enterpriseId, specialization);
                        message = switch (result) {
                            case CHANGED -> "Новая специализация: " + specialization.displayName()
                                    + ". Она применяется к следующим производственным циклам.";
                            case UNCHANGED -> "Эта специализация уже выбрана.";
                            case ENTERPRISE_NOT_FOUND -> "Предприятие не найдено или принадлежит другому игроку.";
                            case MODERNIZATION_REQUIRED -> "Специализации открываются после модернизации до 2 уровня.";
                            case ACCOUNT_NOT_READY -> "Счёт игрока недоступен.";
                            case INSUFFICIENT_FUNDS -> "Недостаточно средств для смены специализации.";
                        };
                    }
                    player.sendMessage(net.minecraft.text.Text.literal(message), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.AutoSaleSettingsRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    if (enterpriseId == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Не удалось определить предприятие для настройки автопродажи."), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    var settings = new ru.econgrowth.economy.enterprise.EnterpriseAutoSaleSettings(
                            payload.enabled(), payload.reservePerGood(), payload.maximumItemsPerCycle());
                    if (!economy.setAutoSaleSettings(player.getUuid(), enterpriseId, settings)) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Настройки автопродажи не изменены: предприятие не найдено или принадлежит другому игроку."), false);
                    } else {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                payload.enabled() ? "Автопродажа включена." : "Автопродажа выключена."), false);
                    }
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.ProcurementSettingsRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    if (enterpriseId == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Не удалось определить предприятие для настройки снабжения."), false);
                        return;
                    }
                    java.util.UUID preferredSource = payload.preferredSourceEnterpriseId().isBlank()
                            ? null : parseUuid(payload.preferredSourceEnterpriseId());
                    if (!payload.preferredSourceEnterpriseId().isBlank() && preferredSource == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Некорректный ID приоритетного поставщика."), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    var settings = new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                            payload.enabled(), payload.internalSupplyEnabled(),
                            ru.econgrowth.economy.money.Money.of(payload.maximumSpendUnits()),
                            payload.targetCycles(), preferredSource, payload.fallbackSourcesEnabled(),
                            payload.donorReserveCycles());
                    if (!economy.setProcurementSettings(player.getUuid(), enterpriseId, settings)) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Настройки снабжения не изменены: предприятие не найдено или принадлежит другому игроку."), false);
                    } else {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                payload.enabled() || payload.internalSupplyEnabled()
                                ? "Настройки снабжения сохранены."
                                : "Оба режима снабжения выключены."), false);
                    }
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
                });

        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.RequestSnapshot.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    sendOwnedIndex(player, economy);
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
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.SelectedSnapshotRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var enterpriseId = parseUuid(payload.enterpriseId());
                    if (enterpriseId == null) return;
                    EconomyState economy = EconomyState.get(player.getServer());
                    boolean owned = economy.enterprisesOf(player.getUuid()).stream()
                            .anyMatch(enterprise -> enterprise.id().equals(enterpriseId));
                    if (!owned) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Предприятие не найдено или принадлежит другому игроку."), false);
                        return;
                    }
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.formatSelected(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime(), enterpriseId)));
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
                    sendOwnedIndex(player, economy);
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
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.InterEnterpriseTransferRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    var sourceId = parseUuid(payload.sourceEnterpriseId());
                    var destinationId = parseUuid(payload.destinationEnterpriseId());
                    var itemId = net.minecraft.util.Identifier.tryParse(payload.itemId());
                    if (sourceId == null || destinationId == null || itemId == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Не удалось выполнить перемещение: неверные данные."), false);
                        return;
                    }
                    var item = net.minecraft.registry.Registries.ITEM.getOrEmpty(itemId).orElse(null);
                    if (item == null) {
                        player.sendMessage(net.minecraft.text.Text.literal(
                                "Не удалось выполнить перемещение: предмет не найден."), false);
                        return;
                    }
                    EconomyState economy = EconomyState.get(player.getServer());
                    var result = economy.transferBetweenEnterpriseWarehouses(
                            player.getUuid(), sourceId, destinationId,
                            new net.minecraft.item.ItemStack(item), payload.quantity());
                    String message = switch (result.status()) {
                        case TRANSFERRED -> "Перемещено " + result.quantity() + " предметов между складами.";
                        case INVALID_REQUEST -> "Перемещение невозможно: неверный запрос.";
                        case ENTERPRISE_NOT_FOUND -> "Перемещение невозможно: предприятие не найдено или не принадлежит вам.";
                        case INSUFFICIENT_STOCK -> "На исходном складе недостаточно предметов.";
                        case DESTINATION_FULL -> "На целевом складе недостаточно места.";
                    };
                    player.sendMessage(net.minecraft.text.Text.literal(message), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                                    player.getServer().getOverworld().getTime())));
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

        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.WarehouseSalePreviewRequest.ID,
                (payload, context) -> handleWarehouseSalePreview(
                        context.player(), payload.enterpriseId(), payload.itemId(), payload.quantity()));
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.WarehouseSaleRequest.ID,
                (payload, context) -> handleWarehouseSale(
                        context.player(), payload.enterpriseId(), payload.itemId(), payload.quantity()));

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

    /** Sends the same server-confirmed result to chat and the shared in-mod notification surface. */
    private static void notify(net.minecraft.server.network.ServerPlayerEntity player,
                               net.minecraft.text.Text message, boolean overlay) {
        player.sendMessage(message, overlay);
        long balance = EconomyState.get(player.getServer()).balanceOfPlayer(player.getUuid()).units();
        ServerPlayNetworking.send(player, new BankingPayloads.BankUpdate(balance, message.getString()));
    }

    private static void handleWarehouseSalePreview(
            net.minecraft.server.network.ServerPlayerEntity player,
            String enterpriseIdValue, String itemId, int quantity) {
        var enterpriseId = parseUuid(enterpriseIdValue);
        var itemIdentifier = net.minecraft.util.Identifier.tryParse(itemId);
        if (enterpriseId == null || itemIdentifier == null || quantity <= 0) {
            player.sendMessage(net.minecraft.text.Text.literal("Не удалось подготовить продажу: неверный запрос."), false);
            return;
        }
        var item = net.minecraft.registry.Registries.ITEM.getOrEmpty(itemIdentifier).orElse(null);
        var good = CoreGoodCatalog.catalog().findByItem(itemId).orElse(null);
        EconomyState economy = EconomyState.get(player.getServer());
        var warehouse = economy.enterpriseWarehouse(player.getUuid(), enterpriseId).orElse(null);
        var prices = economy.marketPriceBook(CoreGoodCatalog.catalog()).orElse(null);
        var period = economy.marketPeriod();
        if (item == null || good == null || warehouse == null || prices == null || period == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                    "Этот предмет нельзя продать с выбранного склада."), false);
            return;
        }
        var prototype = new net.minecraft.item.ItemStack(item);
        if (!warehouse.contains(prototype, quantity)) {
            player.sendMessage(net.minecraft.text.Text.literal(
                    "На складе недостаточно этого товара."), false);
            return;
        }
        var quote = prices.quote(good.id()).orElse(null);
        if (quote == null) {
            player.sendMessage(net.minecraft.text.Text.literal("Для товара нет рыночной цены."), false);
            return;
        }
        var preview = MarketSalePreview.calculate(
                quote, period, economy.enterpriseDirectSaleCommission(player.getUuid(), enterpriseId),
                economy.enterpriseDirectSaleTurnover(), quantity);
        if (!preview.accepted()) {
            player.sendMessage(net.minecraft.text.Text.literal(previewRejection(preview.rejection())), false);
            return;
        }
        player.sendMessage(net.minecraft.text.Text.literal(
                "Предпросмотр продажи: " + quantity + " шт. × " + money(preview.unitPrice())
                        + " = " + money(preview.gross())
                        + " · комиссия " + money(preview.commission())
                        + " · к получению " + money(preview.netProceeds())
                        + ". Нажми «Продать со склада» для подтверждения."), false);
    }

    private static void handleWarehouseSale(
            net.minecraft.server.network.ServerPlayerEntity player,
            String enterpriseIdValue, String itemId, int quantity) {
        var enterpriseId = parseUuid(enterpriseIdValue);
        var itemIdentifier = net.minecraft.util.Identifier.tryParse(itemId);
        if (enterpriseId == null || itemIdentifier == null || quantity <= 0) {
            player.sendMessage(net.minecraft.text.Text.literal("Продажа отклонена: неверный запрос."), false);
            return;
        }
        var item = net.minecraft.registry.Registries.ITEM.getOrEmpty(itemIdentifier).orElse(null);
        var good = CoreGoodCatalog.catalog().findByItem(itemId).orElse(null);
        EconomyState economy = EconomyState.get(player.getServer());
        var prices = economy.marketPriceBook(CoreGoodCatalog.catalog()).orElse(null);
        if (item == null || good == null || prices == null) {
            player.sendMessage(net.minecraft.text.Text.literal(
                    "Этот предмет сейчас нельзя продать на рынке."), false);
            return;
        }
        var result = economy.sellEnterpriseWarehouseGoods(
                player.getUuid(), enterpriseId, new net.minecraft.item.ItemStack(item),
                good.id(), quantity, CoreGoodCatalog.catalog(), prices,
                economy.enterpriseDirectSaleCommission(player.getUuid(), enterpriseId),
                player.getServer().getOverworld().getTime() / 24_000L);
        String message;
        if (result.accepted()) {
            message = "Со склада продано: " + result.quantity() + " шт. Выручка "
                    + money(result.gross()) + ", комиссия " + money(result.commission())
                    + ", получено " + money(result.netProceeds()) + ".";
        } else {
            message = saleRejection(result.rejection());
        }
        player.sendMessage(net.minecraft.text.Text.literal(message), false);
        ServerPlayNetworking.send(player, new BankingPayloads.BankUpdate(
                economy.balanceOfPlayer(player.getUuid()).units(), message));
        ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                EnterpriseSnapshotFormatter.format(economy, player.getUuid(),
                        player.getServer().getOverworld().getTime())));
    }

    private static String previewRejection(MarketSalePreview.Rejection rejection) {
        return switch (rejection) {
            case INVALID_QUANTITY -> "Укажи корректное количество.";
            case DEMAND_LIMIT -> "На рынке недостаточно спроса для такого объёма.";
            case CASH_BUDGET -> "У рынка закончился денежный бюджет на этот период.";
            case AMOUNT_OVERFLOW -> "Сумма сделки слишком велика.";
        };
    }

    private static String saleRejection(
            ru.econgrowth.economy.market.MarketTradeService.Rejection rejection) {
        return switch (rejection) {
            case WAREHOUSE_NOT_FOUND -> "Предприятие или его склад не найдены.";
            case INSUFFICIENT_STOCK -> "На складе недостаточно товара.";
            case MARKET_UNAVAILABLE -> "Рынок ещё запускается. Попробуй позже.";
            case ACCOUNT_NOT_FOUND -> "Банковский счёт не готов.";
            case NO_MARKET_DEMAND, DEMAND_LIMIT -> "На рынке временно недостаточно спроса.";
            case CASH_BUDGET -> "У рынка закончился денежный бюджет на этот период.";
            case AMOUNT_OVERFLOW -> "Сумма сделки слишком велика.";
            case INVALID_REQUEST -> "Продажа отклонена: неверный товар или количество.";
        };
    }

    private static String money(ru.econgrowth.economy.money.Money amount) {
        long units = amount.units();
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }
}

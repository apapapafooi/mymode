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
        PayloadTypeRegistry.playC2S().register(
                EnterprisePayloads.PurchaseRequest.ID, EnterprisePayloads.PurchaseRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(
                EnterprisePayloads.CatalogSnapshot.ID, EnterprisePayloads.CatalogSnapshot.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.RequestSnapshot.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getWorld().getTime())));
                    String catalog = ru.econgrowth.economy.enterprise.EnterpriseDefinitionCatalog.global()
                            .all().stream()
                            .sorted(java.util.Comparator.comparing(
                                    ru.econgrowth.economy.enterprise.EnterpriseDefinition::id))
                            .map(definition -> definition.id() + "\\t"
                                    + definition.purchaseCost().units())
                            .collect(java.util.stream.Collectors.joining("\\n"));
                    ServerPlayNetworking.send(player, new EnterprisePayloads.CatalogSnapshot(catalog));
                });
        ServerPlayNetworking.registerGlobalReceiver(EnterprisePayloads.PurchaseRequest.ID,
                (payload, context) -> {
                    var player = context.player();
                    EconomyState economy = EconomyState.get(player.getServer());
                    var result = economy.purchaseEnterprise(
                            player.getUuid(), payload.definitionId(), player.getWorld().getTime());
                    String messageKey = switch (result.status()) {
                        case PURCHASED -> "message.econgrowth.enterprise_purchase.success";
                        case NOT_AVAILABLE -> "message.econgrowth.enterprise_purchase.unavailable";
                        case ACCOUNT_NOT_READY -> "message.econgrowth.enterprise_purchase.account";
                        case INSUFFICIENT_FUNDS -> "message.econgrowth.enterprise_purchase.funds";
                        case INVALID_DEFINITION, INVALID_REQUEST ->
                                "message.econgrowth.enterprise_purchase.invalid";
                    };
                    player.sendMessage(net.minecraft.text.Text.translatable(
                            messageKey, payload.definitionId()), false);
                    ServerPlayNetworking.send(player, new EnterprisePayloads.Snapshot(
                            EnterpriseSnapshotFormatter.format(economy, player.getUuid(), player.getWorld().getTime())));
                });
    }
}

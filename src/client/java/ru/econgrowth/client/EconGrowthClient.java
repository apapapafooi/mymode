package ru.econgrowth.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.econgrowth.network.BankingPayloads;
import ru.econgrowth.network.MarketPayloads;
import ru.econgrowth.network.EnterprisePayloads;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import ru.econgrowth.EconGrowth;
import ru.econgrowth.client.screen.EconGrowthScreen;

/** Client-only registration for EconGrowth screens and controls. */
public final class EconGrowthClient implements ClientModInitializer {
    private static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(BankingPayloads.BankUpdate.ID,
                (payload, context) -> BankClientState.update(payload.balance(), payload.message()));
        ClientPlayNetworking.registerGlobalReceiver(MarketPayloads.Snapshot.ID,
                (payload, context) -> MarketClientState.update(payload.text()));
        ClientPlayNetworking.registerGlobalReceiver(EnterprisePayloads.OwnedEnterpriseIndexSnapshot.ID,
                (payload, context) -> EnterpriseClientState.updateOwnedIndex(payload.entries()));
        ClientPlayNetworking.registerGlobalReceiver(EnterprisePayloads.Snapshot.ID,
                (payload, context) -> {
                    EnterpriseClientState.update(payload.text());
                    if (EnterpriseClientState.needsSelectedDetail()) {
                        EnterpriseClientState.firstEnterpriseId().ifPresent(id ->
                                ClientPlayNetworking.send(new EnterprisePayloads.SelectedSnapshotRequest(
                                        id.toString())));
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(EnterprisePayloads.CatalogSnapshot.ID,
                (payload, context) -> EnterpriseClientState.updateCatalog(payload.entries()));
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.econgrowth.open_menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                "category.econgrowth"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                if (client.player != null) {
                    BankClientState.reset();
                    client.setScreen(new EconGrowthScreen());
                }
            }
        });

        EconGrowth.LOGGER.info("EconGrowth client initialized.");
    }
}

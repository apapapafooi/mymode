package ru.econgrowth.client;

import net.fabricmc.api.ClientModInitializer;
import ru.econgrowth.EconGrowth;

/**
 * Client-only entrypoint. Keep rendering and screen registration here
 * so dedicated servers never load client-only classes.
 */
public final class EconGrowthClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EconGrowth.LOGGER.info("EconGrowth client initialized.");
    }
}

package ru.econgrowth;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint for EconGrowth.
 *
 * Keep Minecraft-facing initialization here; the economic domain model
 * will be implemented in separate packages without direct world/entity
 * dependencies wherever practical.
 */
public final class EconGrowth implements ModInitializer {
    public static final String MOD_ID = "econgrowth";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("EconGrowth initialized.");
    }
}

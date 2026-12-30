package ru.econgrowth.economy.enterprise;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;

/** Initializes the vanilla registries needed by ItemStack-based unit tests. */
public final class MinecraftTestBootstrap {
    private static boolean initialized;

    private MinecraftTestBootstrap() {}

    public static synchronized void initialize() {
        if (initialized) return;
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        initialized = true;
    }
}

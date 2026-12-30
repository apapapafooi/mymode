package ru.econgrowth.economy.enterprise;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import ru.econgrowth.persistence.EconomyState;

/**
 * Low-frequency world-scoped enterprise maintenance.
 * Production deadlines remain stored in world state; this ticker only performs
 * inexpensive upgrade completion checks once per in-game second.
 */
public final class EnterpriseWorldTicker {
    private EnterpriseWorldTicker() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getTime() % 20L != 0L) {
                return;
            }
            EconomyState.get(world.getServer()).advanceEnterpriseUpgrades(world.getTime());
        });
    }
}

package ru.econgrowth.economy.enterprise;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.World;
import net.minecraft.server.MinecraftServer;
import ru.econgrowth.persistence.EconomyState;

import java.util.WeakHashMap;

/**
 * Bounded, world-scoped enterprise scheduler.
 * Persistent deadlines are authoritative; the priority queue is rebuilt after
 * load or a schedule/catalog revision and never scans all enterprises per tick.
 */
public final class EnterpriseWorldTicker {
    private static final int MAX_TASKS_PER_SECOND = 16;
    private static final WeakHashMap<MinecraftServer, RuntimeState> RUNTIMES = new WeakHashMap<>();

    private EnterpriseWorldTicker() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (!world.getRegistryKey().equals(World.OVERWORLD)
                    || world.getTime() % 20L != 0L) {
                return;
            }
            tick(world.getServer(), world.getTime());
        });
    }

    private static void tick(MinecraftServer server, long worldTime) {
        EconomyState economy = EconomyState.get(server);
        EnterpriseRecipeCatalog catalog = EnterpriseRecipeCatalog.global();
        RuntimeState runtime = RUNTIMES.computeIfAbsent(server, ignored -> new RuntimeState());

        if (runtime.economyRevision != economy.enterpriseScheduleRevision()
                || runtime.catalogRevision != catalog.revision()) {
            runtime.scheduler.rebuild(economy.enterpriseScheduleSnapshot());
            runtime.economyRevision = economy.enterpriseScheduleRevision();
            runtime.catalogRevision = catalog.revision();
        }

        for (EnterpriseCycleScheduler.Task task :
                runtime.scheduler.pollDue(worldTime, MAX_TASKS_PER_SECOND)) {
            var found = economy.enterpriseForScheduler(task.enterpriseId());
            if (found.isEmpty()) continue;
            EnterpriseState enterprise = found.get();

            if (task.type() == EnterpriseCycleScheduler.TaskType.UPGRADE) {
                economy.completeEnterpriseUpgrade(task.enterpriseId(), worldTime);
                continue;
            }

            var profile = catalog.find(enterprise.definitionId());
            if (profile.isEmpty()) {
                // A definition may be registered after the world is loaded.
                // Keep the task bounded and retry at the next maintenance slice.
                runtime.scheduler.defer(task.enterpriseId(),
                        EnterpriseCycleScheduler.TaskType.PRODUCTION, worldTime + 20L);
                continue;
            }
            economy.completeDueEnterpriseCycle(
                    enterprise.ownerId(), enterprise.id(),
                    profile.get().recipe(), profile.get().cycleCost(), worldTime);
        }

        if (runtime.economyRevision != economy.enterpriseScheduleRevision()
                || runtime.catalogRevision != catalog.revision()) {
            runtime.scheduler.rebuild(economy.enterpriseScheduleSnapshot());
            runtime.economyRevision = economy.enterpriseScheduleRevision();
            runtime.catalogRevision = catalog.revision();
        }
    }

    private static final class RuntimeState {
        private final EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        private long economyRevision = -1;
        private long catalogRevision = -1;
    }
}

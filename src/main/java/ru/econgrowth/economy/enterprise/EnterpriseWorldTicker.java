package ru.econgrowth.economy.enterprise;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.World;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import ru.econgrowth.persistence.EconomyState;

import java.util.WeakHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bounded, world-scoped enterprise scheduler.
 * Persistent deadlines are authoritative; the priority queue is rebuilt after
 * load or a schedule/catalog revision and never scans all enterprises per tick.
 */
public final class EnterpriseWorldTicker {
    private static final int MAX_TASKS_PER_SECOND = 16;
    private static final Logger LOGGER = LoggerFactory.getLogger("EconGrowth/EnterpriseTicker");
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
            runtime.scheduler.rebuild(economy.enterpriseScheduleSnapshot(), worldTime);
            runtime.economyRevision = economy.enterpriseScheduleRevision();
            runtime.catalogRevision = catalog.revision();
        }

        for (EnterpriseCycleScheduler.Task task :
                runtime.scheduler.pollDue(worldTime, MAX_TASKS_PER_SECOND)) {
            var found = economy.enterpriseForScheduler(task.enterpriseId());
            if (found.isEmpty()) continue;
            EnterpriseState enterprise = found.get();
            try {
            if (task.type() == EnterpriseCycleScheduler.TaskType.UPGRADE) {
                if (economy.completeEnterpriseUpgrade(task.enterpriseId(), worldTime)) {
                    var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
                    if (player != null) {
                        player.sendMessage(Text.translatable(
                                "message.econgrowth.enterprise_upgrade_complete",
                                enterprise.definitionId()), false);
                    }
                }
                continue;
            }

            var profile = catalog.find(enterprise.definitionId());
            if (profile.isEmpty()) {
                // A definition may be registered after the world is loaded.
                // Keep the task bounded and retry at the next maintenance slice.
                runtime.scheduler.defer(task.enterpriseId(), task.type(), worldTime + 20L);
                continue;
            }
            if (task.type() == EnterpriseCycleScheduler.TaskType.RESUME_RETRY) {
                EconomyState.EnterpriseResumeStatus status = economy.resumeEnterprise(
                        enterprise.ownerId(), enterprise.id(), profile.get().recipe(),
                        profile.get().cycleCost(), worldTime);
                if (status == EconomyState.EnterpriseResumeStatus.RESUMED) {
                    var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
                    if (player != null) {
                        player.sendMessage(Text.translatable(
                                "message.econgrowth.enterprise_resumed",
                                enterprise.definitionId()), false);
                    }
                }
                continue;
            }
            EnterpriseProductionService.Result production = economy.completeDueEnterpriseCycle(
                    enterprise.ownerId(), enterprise.id(),
                    profile.get().recipe(), profile.get().cycleCost(), worldTime);
            if (!production.accepted()) {
                var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
                if (player != null) {
                    String reasonKey = switch (production.rejection()) {
                        case MISSING_INPUTS -> "message.econgrowth.enterprise_reason.missing_inputs";
                        case OUTPUT_CAPACITY -> "message.econgrowth.enterprise_reason.output_full";
                        case INSUFFICIENT_FUNDS -> "message.econgrowth.enterprise_reason.insufficient_funds";
                        case WAREHOUSE_NOT_FOUND, CYCLE_NOT_DUE ->
                                "message.econgrowth.enterprise_reason.unavailable";
                    };
                    player.sendMessage(Text.translatable(
                            "message.econgrowth.enterprise_stopped",
                            enterprise.definitionId(), Text.translatable(reasonKey)), false);
                }
            }
            } catch (RuntimeException exception) {
                LOGGER.error("Enterprise task {} failed for {}", task.type(), task.enterpriseId(), exception);
                runtime.scheduler.defer(task.enterpriseId(), task.type(), Math.addExact(worldTime, 20L));
            }
        }

        if (runtime.economyRevision != economy.enterpriseScheduleRevision()
                || runtime.catalogRevision != catalog.revision()) {
            runtime.scheduler.rebuild(economy.enterpriseScheduleSnapshot(), worldTime);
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

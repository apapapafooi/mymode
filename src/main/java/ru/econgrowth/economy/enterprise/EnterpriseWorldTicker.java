package ru.econgrowth.economy.enterprise;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.econgrowth.persistence.EconomyState;
import ru.econgrowth.economy.market.BetaMarketService;
import ru.econgrowth.economy.market.CoreGoodCatalog;

import java.util.WeakHashMap;

/**
 * Bounded, world-scoped enterprise scheduler.
 * Persistent deadlines are authoritative; the priority queue is rebuilt after
 * external state/catalog changes and then updated incrementally per completed task.
 */
public final class EnterpriseWorldTicker {
    private static final int MAX_TASKS_PER_SECOND = 16;
    private static final long RETRY_DELAY_TICKS = 200L;
    private static final long ERROR_RETRY_DELAY_TICKS = 200L;
    private static final long MISSING_PROFILE_RETRY_DELAY_TICKS = 1_200L;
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
                        // Modernization deliberately leaves the enterprise stopped.
                        // Queue the normal prerequisite check so it resumes automatically
                        // when its funding, inputs and output capacity are all valid.
                        runtime.scheduler.schedule(task.enterpriseId(),
                                EnterpriseCycleScheduler.TaskType.RESUME_RETRY, worldTime);
                    } else if (enterprise.status() == EnterpriseState.Status.UPGRADING
                            && enterprise.upgrade() != null) {
                        runtime.scheduler.schedule(task.enterpriseId(), task.type(),
                                enterprise.upgrade().completesAtServerTick());
                    }
                    continue;
                }

                var profile = catalog.find(enterprise.definitionId());
                if (profile.isEmpty()) {
                    // A definition may be registered after the world is loaded.
                    runtime.scheduler.defer(task.enterpriseId(), task.type(),
                            Math.addExact(worldTime, MISSING_PROFILE_RETRY_DELAY_TICKS));
                    continue;
                }

                if (task.type() == EnterpriseCycleScheduler.TaskType.RESUME_RETRY) {
                    EconomyState.EnterpriseInternalSupplyResult internalSupply =
                            economy.transferRecipeInputsFromOwnedEnterprises(
                                    enterprise.ownerId(), enterprise.id(), profile.get().recipe());
                    notifyInternalSupply(server, enterprise, internalSupply);
                    EconomyState.EnterpriseProcurementResult procurement = economy.procureEnterpriseInputs(
                            enterprise.ownerId(), enterprise.id(), profile.get().recipe(), worldTime);
                    notifyProcurement(server, enterprise, procurement);
                    EconomyState.EnterpriseResumeStatus status = economy.resumeEnterprise(
                            enterprise.ownerId(), enterprise.id(), profile.get().recipe(),
                            profile.get().cycleCost(), worldTime);
                    if (status == EconomyState.EnterpriseResumeStatus.RESUMED) {
                        runtime.scheduler.schedule(enterprise.id(),
                                EnterpriseCycleScheduler.TaskType.PRODUCTION,
                                enterprise.nextCycleTick());
                        var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
                        if (player != null) {
                            player.sendMessage(Text.translatable(
                                    "message.econgrowth.enterprise_resumed",
                                    enterprise.definitionId()), false);
                        }
                    } else {
                        scheduleRecoveryRetry(runtime, enterprise, worldTime);
                    }
                    continue;
                }

                EconomyState.EnterpriseInternalSupplyResult internalSupply =
                        economy.transferRecipeInputsFromOwnedEnterprises(
                                enterprise.ownerId(), enterprise.id(), profile.get().recipe());
                notifyInternalSupply(server, enterprise, internalSupply);
                EconomyState.EnterpriseProcurementResult procurement = economy.procureEnterpriseInputs(
                        enterprise.ownerId(), enterprise.id(), profile.get().recipe(), worldTime);
                notifyProcurement(server, enterprise, procurement);
                EnterpriseProductionService.Result production = economy.completeDueEnterpriseCycle(
                        enterprise.ownerId(), enterprise.id(),
                        profile.get().recipe(), profile.get().cycleCost(), worldTime);
                if (production.accepted()) {
                    EconomyState.EnterpriseAutoSaleResult autoSale = economy.autoSellEnterpriseSurplus(
                            enterprise.ownerId(), enterprise.id(), CoreGoodCatalog.catalog(),
                            economy.marketPriceBook(CoreGoodCatalog.catalog()).orElse(null),
                            economy.enterpriseDirectSaleCommission(
                                    enterprise.ownerId(), enterprise.id()), worldTime / 24_000L);
                    notifyAutoSale(server, enterprise, autoSale);
                    runtime.scheduler.schedule(enterprise.id(),
                            EnterpriseCycleScheduler.TaskType.PRODUCTION,
                            enterprise.nextCycleTick());
                } else {
                    scheduleRecoveryRetry(runtime, enterprise, worldTime);
                    notifyProductionStop(server, enterprise, production);
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Enterprise task {} failed for {}", task.type(), task.enterpriseId(), exception);
                scheduleAfterError(runtime, enterprise, task, worldTime);
            }
        }

        // Every mutation during this method was reflected in the per-task queue
        // above. Advance the revision marker without rebuilding unrelated deadlines.
        runtime.economyRevision = economy.enterpriseScheduleRevision();
        runtime.catalogRevision = catalog.revision();
    }

    private static void scheduleAfterError(
            RuntimeState runtime, EnterpriseState enterprise,
            EnterpriseCycleScheduler.Task task, long worldTime) {
        long retryAt = Math.addExact(worldTime, ERROR_RETRY_DELAY_TICKS);
        if (task.type() == EnterpriseCycleScheduler.TaskType.PRODUCTION
                && enterprise.status() == EnterpriseState.Status.RUNNING) {
            retryAt = Math.max(retryAt, enterprise.nextCycleTick());
        } else if (task.type() == EnterpriseCycleScheduler.TaskType.UPGRADE
                && enterprise.status() == EnterpriseState.Status.UPGRADING
                && enterprise.upgrade() != null) {
            retryAt = Math.max(retryAt, enterprise.upgrade().completesAtServerTick());
        }
        runtime.scheduler.defer(task.enterpriseId(), task.type(), retryAt);
    }

    private static void scheduleRecoveryRetry(
            RuntimeState runtime, EnterpriseState enterprise, long worldTime) {
        if (enterprise.status() != EnterpriseState.Status.STOPPED
                || enterprise.stopReason() == null
                || enterprise.stopReason() == EnterpriseState.StopReason.DISABLED
                || enterprise.stopReason() == EnterpriseState.StopReason.WAITING_FOR_RESUME) {
            return;
        }
        runtime.scheduler.schedule(enterprise.id(),
                EnterpriseCycleScheduler.TaskType.RESUME_RETRY,
                Math.addExact(worldTime, RETRY_DELAY_TICKS));
    }

    private static void notifyInternalSupply(
            MinecraftServer server, EnterpriseState enterprise,
            EconomyState.EnterpriseInternalSupplyResult supply) {
        if (supply.movedItems() <= 0) return;
        var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
        if (player == null) return;
        player.sendMessage(Text.literal("Внутреннее снабжение: доставлено "
                + supply.movedItems() + " предметов с " + supply.sourceEnterprises()
                + " собственных предприятий."), false);
    }

    private static void notifyProcurement(
            MinecraftServer server, EnterpriseState enterprise,
            EconomyState.EnterpriseProcurementResult procurement) {
        if (procurement.stop() == EconomyState.ProcurementStop.NONE
                || procurement.stop() == EconomyState.ProcurementStop.DISABLED
                || procurement.stop() == EconomyState.ProcurementStop.COOLDOWN) {
            return;
        }
        var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
        if (player == null) return;
        String reason = switch (procurement.stop()) {
            case NONE, DISABLED, COOLDOWN -> "";
            case ENTERPRISE_NOT_FOUND -> "предприятие не найдено";
            case MARKET_UNAVAILABLE -> "рынок недоступен";
            case GOOD_NOT_TRADED -> "ресурс не торгуется";
            case INVALID_TARGET -> "некорректный целевой запас";
            case QUOTE_UNAVAILABLE -> "нет актуальной цены";
            case SPEND_LIMIT -> "достигнут лимит расходов";
            case MARKET_OUT_OF_STOCK -> "на рынке закончился товар";
            case INSUFFICIENT_FUNDS -> "недостаточно средств";
            case WAREHOUSE_FULL -> "склад заполнен";
            case ACCOUNT_NOT_READY -> "счёт предприятия недоступен";
            case PURCHASE_REJECTED -> "рынок отклонил закупку";
        };
        String message;
        if (procurement.purchasedItems() > 0) {
            message = "Автоснабжение: куплено " + procurement.purchasedItems()
                    + " предметов за " + String.format(java.util.Locale.ROOT, "%.2f",
                    procurement.spent().units() / 100.0) + " монет.";
            if (procurement.stop() != EconomyState.ProcurementStop.NONE) {
                message += " Не всё удалось закупить: " + reason + ".";
            }
        } else {
            message = "Автоснабжение не выполнено: " + reason + ".";
        }
        player.sendMessage(Text.literal(message), false);
    }

    private static void notifyAutoSale(
            MinecraftServer server, EnterpriseState enterprise,
            EconomyState.EnterpriseAutoSaleResult autoSale) {
        if (autoSale.soldItems() <= 0) return;
        var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
        if (player == null) return;
        String proceeds = String.format(java.util.Locale.ROOT, "%.2f",
                autoSale.netProceeds().units() / 100.0);
        player.sendMessage(Text.literal("Автопродажа: продано "
                + autoSale.soldItems() + " предметов (" + autoSale.goodsSold()
                + " видов) на " + proceeds + " монет после комиссии."), false);
    }

    private static void notifyProductionStop(
            MinecraftServer server, EnterpriseState enterprise,
            EnterpriseProductionService.Result production) {
        var player = server.getPlayerManager().getPlayer(enterprise.ownerId());
        if (player == null) return;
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

    private static final class RuntimeState {
        private final EnterpriseCycleScheduler scheduler = new EnterpriseCycleScheduler();
        private long economyRevision = -1;
        private long catalogRevision = -1;
    }
}

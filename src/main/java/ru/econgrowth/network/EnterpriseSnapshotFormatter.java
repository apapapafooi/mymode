package ru.econgrowth.network;

import net.minecraft.item.ItemStack;
import ru.econgrowth.economy.enterprise.EnterpriseState;
import ru.econgrowth.economy.enterprise.EnterpriseWarehouse;
import ru.econgrowth.persistence.EconomyState;

import java.util.List;
import java.util.UUID;

/**
 * Formats only the requesting owner's persisted enterprise data for the UI.
 * The wire representation is deliberately compact: the screen renders at most
 * twelve warehouse slots, so sending the remaining slot payload is wasted traffic.
 */
final class EnterpriseSnapshotFormatter {
    private static final int MAX_SNAPSHOT_CHARS = 7_800;
    private static final int VISIBLE_WAREHOUSE_SLOTS = 12;

    private EnterpriseSnapshotFormatter() {}

    static String format(EconomyState economy, UUID ownerId, long worldTime) {
        List<EnterpriseState.Snapshot> enterprises = economy.enterprisesOf(ownerId);
        if (enterprises.isEmpty()) {
            return "Пока нет предприятий.\nПриобретённые предприятия появятся здесь.";
        }

        StringBuilder text = new StringBuilder("ВАШИ ПРЕДПРИЯТИЯ\n");
        for (EnterpriseState.Snapshot enterprise : enterprises) {
            StringBuilder block = new StringBuilder();
            block.append("\n").append(displayName(enterprise.definitionId()))
                    .append("  •  ур. ").append(enterprise.level())
                    .append("\nID: ").append(enterprise.id());
            var procurement = economy.procurementSettings(ownerId, enterprise.id());
            block.append("\nPROCUREMENT").append((char) 9).append(procurement.enabled())
                    .append((char) 9).append(procurement.maximumSpendPerCycle().units())
                    .append((char) 9).append(procurement.targetCycles())
                    .append("\nАвтоснабжение: ").append(procurement.enabled() ? "включено" : "выключено")
                    .append(" • лимит ").append(procurement.maximumSpendPerCycle().units())
                    .append(" • запас ").append(procurement.targetCycles()).append(" цикла(ов)")
                    .append("\nСтатус: ").append(status(enterprise))
                    .append("\nЦикл: ");
            if (enterprise.status() == EnterpriseState.Status.RUNNING) {
                long remainingTicks = Math.max(0, enterprise.nextCycleTick() - worldTime);
                long elapsedTicks = Math.max(0, enterprise.cycleDurationTicks()
                        - Math.min(enterprise.cycleDurationTicks(), remainingTicks));
                long progressPercent = elapsedTicks * 100 / enterprise.cycleDurationTicks();
                block.append("следующий через ").append(remainingTicks)
                        .append(" тиков мира")
                        .append("\nПрогресс цикла: ").append(progressPercent).append("%");
            } else if (enterprise.status() == EnterpriseState.Status.UPGRADING) {
                block.append("модернизация до ")
                        .append(enterprise.upgrade().plan().targetLevel())
                        .append(" ур.");
            } else {
                block.append("остановлен — ").append(enterprise.stopReason());
            }

            economy.enterpriseWarehouse(ownerId, enterprise.id()).ifPresent(
                    warehouse -> appendWarehouse(block, warehouse));
            block.append("\n");

            if (text.length() + block.length() > MAX_SNAPSHOT_CHARS) {
                text.append("\n…список сокращён: откройте предприятия повторно для обновления");
                break;
            }
            text.append(block);
        }
        return text.toString();
    }

    private static void appendWarehouse(StringBuilder text, EnterpriseWarehouse warehouse) {
        List<ItemStack> slots = warehouse.snapshot();
        int occupied = 0;
        for (ItemStack stack : slots) {
            if (!stack.isEmpty()) occupied++;
        }
        int shown = 0;
        text.append("\nСклад: ");
        for (ItemStack stack : slots) {
            if (stack.isEmpty()) continue;
            if (shown > 0) text.append(", ");
            if (shown == 5) {
                text.append("…");
                break;
            }
            String itemName = stack.getName().getString();
            if (itemName.length() > 64) itemName = itemName.substring(0, 61) + "…";
            text.append(itemName).append(" ×").append(stack.getCount());
            shown++;
        }
        if (occupied == 0) text.append("пуст");
        text.append("\nWAREHOUSE_SIZE\t").append(slots.size())
                .append("\nWAREHOUSE_OCCUPIED\t").append(occupied);

        int limit = Math.min(slots.size(), VISIBLE_WAREHOUSE_SLOTS);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty()) continue;
            text.append("\nWAREHOUSE_SLOT\t")
                    .append(net.minecraft.registry.Registries.ITEM.getId(stack.getItem()))
                    .append((char) 9).append(stack.getCount())
                    .append((char) 9).append(i);
        }
    }

    private static String displayName(String id) {
        return switch (id) {
            case "econgrowth:farm" -> "Ферма";
            case "econgrowth:sawmill" -> "Лесопилка";
            case "econgrowth:bakery" -> "Пекарня";
            default -> id;
        };
    }

    private static String status(EnterpriseState.Snapshot enterprise) {
        return switch (enterprise.status()) {
            case RUNNING -> "работает";
            case STOPPED -> "остановлено";
            case UPGRADING -> "модернизация";
        };
    }
}

package ru.econgrowth.network;

import net.minecraft.item.ItemStack;
import ru.econgrowth.economy.enterprise.EnterpriseState;
import ru.econgrowth.economy.enterprise.EnterpriseWarehouse;
import ru.econgrowth.persistence.EconomyState;

import java.util.List;
import java.util.UUID;

/** Formats only the requesting owner's persisted enterprise data for the UI. */
final class EnterpriseSnapshotFormatter {
    private EnterpriseSnapshotFormatter() {}

    static String format(EconomyState economy, UUID ownerId, long worldTime) {
        List<EnterpriseState.Snapshot> enterprises = economy.enterprisesOf(ownerId);
        if (enterprises.isEmpty()) {
            return "Пока нет предприятий.\nПриобретённые предприятия появятся здесь.";
        }
        StringBuilder text = new StringBuilder("ВАШИ ПРЕДПРИЯТИЯ\n");
        for (EnterpriseState.Snapshot enterprise : enterprises) {
            if (text.length() > 6500) {
                text.append("\n…список сокращён");
                break;
            }
            text.append("\n").append(displayName(enterprise.definitionId()))
                    .append("  •  ур. ").append(enterprise.level())
                    .append("\nID: ").append(enterprise.id())
                    .append("\nСтатус: ").append(status(enterprise))
                    .append("\nЦикл: ");
            if (enterprise.status() == EnterpriseState.Status.RUNNING) {
                long remainingTicks = Math.max(0, enterprise.nextCycleTick() - worldTime);
                long elapsedTicks = Math.max(0, enterprise.cycleDurationTicks()
                        - Math.min(enterprise.cycleDurationTicks(), remainingTicks));
                long progressPercent = elapsedTicks * 100 / enterprise.cycleDurationTicks();
                text.append("следующий через ").append(remainingTicks)
                        .append(" тиков мира")
                        .append("\nПрогресс цикла: ").append(progressPercent).append("%");
            } else if (enterprise.status() == EnterpriseState.Status.UPGRADING) {
                text.append("модернизация до ")
                        .append(enterprise.upgrade().plan().targetLevel())
                        .append(" ур.");
            } else {
                text.append("остановлен — ").append(enterprise.stopReason());
            }
            economy.enterpriseWarehouse(ownerId, enterprise.id()).ifPresent(warehouse ->
                    appendWarehouse(text, warehouse));
            text.append("\n");
        }
        return text.toString();
    }

    private static void appendWarehouse(StringBuilder text, EnterpriseWarehouse warehouse) {
        List<ItemStack> slots = warehouse.snapshot();
        int shown = 0;
        text.append("\nСклад: ");
        for (ItemStack stack : slots) {
            if (stack.isEmpty()) continue;
            if (shown++ >= 5) {
                text.append("…");
                break;
            }
            text.append(stack.getName().getString()).append(" ×").append(stack.getCount()).append("; ");
        }
        if (shown == 0) text.append("пуст");
        text.append("\nWAREHOUSE_SIZE\t").append(slots.size());
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty()) {
                text.append("\nWAREHOUSE_EMPTY\t").append(i);
            } else {
                text.append("\nWAREHOUSE_SLOT\t")
                        .append(net.minecraft.registry.Registries.ITEM.getId(stack.getItem()))
                        .append((char) 9).append(stack.getCount())
                        .append((char) 9).append(i);
            }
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

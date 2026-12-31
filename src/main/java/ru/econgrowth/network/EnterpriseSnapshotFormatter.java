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
 * The snapshot budget is large enough to retain a substantially bigger owner portfolio.
 */
final class EnterpriseSnapshotFormatter {
    private static final int MAX_SNAPSHOT_CHARS = 30_000;
    private static final int VISIBLE_WAREHOUSE_SLOTS = 12;

    private EnterpriseSnapshotFormatter() {}

    static String format(EconomyState economy, UUID ownerId, long worldTime) {
        return format(economy, ownerId, worldTime, null);
    }

    static String formatSelected(EconomyState economy, UUID ownerId, long worldTime, UUID selectedEnterpriseId) {
        return format(economy, ownerId, worldTime, selectedEnterpriseId);
    }

    private static String format(EconomyState economy, UUID ownerId, long worldTime, UUID selectedEnterpriseId) {
        List<EnterpriseState.Snapshot> allEnterprises = economy.enterprisesOf(ownerId);
        if (allEnterprises.isEmpty()) {
            return "Пока нет предприятий.\nПриобретённые предприятия появятся здесь.";
        }
        List<EnterpriseState.Snapshot> enterprises = selectedEnterpriseId == null
                ? allEnterprises
                : allEnterprises.stream().filter(enterprise ->
                        enterprise.id().equals(selectedEnterpriseId)).toList();
        if (enterprises.isEmpty()) {
            return "Предприятие не найдено или принадлежит другому игроку.";
        }

        var portfolio = ru.econgrowth.economy.enterprise.EnterprisePortfolioStats.from(
                allEnterprises.stream().map(enterprise ->
                        economy.enterpriseBusinessStats(ownerId, enterprise.id())).toList());
        var empire = ru.econgrowth.economy.enterprise.EmpireProgression.evaluate(portfolio);
        StringBuilder text = new StringBuilder("ВАША ЭКОНОМИЧЕСКАЯ ИМПЕРИЯ\n")
                .append("Уровень ").append(empire.level()).append(" • ").append(empire.title())
                .append("\nРазвитие: предприятия ").append(trackProgress(empire.expansion()))
                .append("\nОперации: ").append(trackProgress(empire.operations()))
                .append("\nОборот: ").append(trackProgress(empire.turnover()))
                .append("\nБонус империи: скидка на производственные расходы ")
                .append(ru.econgrowth.economy.enterprise.EmpireBenefits
                        .operatingCostDiscountBasisPoints(portfolio) / 100.0).append("%")
                .append("\nКомиссия автозакупки: ")
                .append(ru.econgrowth.economy.enterprise.EmpireBenefits
                        .procurementCommissionBasisPoints(portfolio) / 100.0).append("%")
                .append("\nДоп. пропускная способность автопродажи: +")
                .append(ru.econgrowth.economy.enterprise.EmpireBenefits
                        .automaticSaleCapacityBonus(portfolio)).append(" предметов/цикл")
                .append("\nБонус внутренней логистики: до ")
                .append(ru.econgrowth.economy.enterprise.EmpireBenefits
                        .effectiveInternalSupplyTargetCycles(1, portfolio))
                .append(" циклов запаса")
                .append("\nПредприятий: ").append(portfolio.enterpriseCount())
                .append(" • циклов: ").append(portfolio.completedCycles())
                .append(" • произведено: ").append(portfolio.producedItems())
                .append(" • продано: ").append(portfolio.soldItems())
                .append("\nВыручка: ").append(formatMoney(portfolio.grossSalesUnits()))
                .append(" • комиссии: ").append(formatMoney(portfolio.commissionUnits()))
                .append("\nЗатраты: ").append(formatMoney(portfolio.totalCostsUnits()))
                .append(" • чистый результат: ").append(formatSignedMoney(portfolio.netResultUnits()))
                .append("\n\nВАШИ ПРЕДПРИЯТИЯ\n");
        if (selectedEnterpriseId != null) {
            text.append("SELECTED_DETAIL\\ttrue\\n");
        }
        for (EnterpriseState.Snapshot enterprise : enterprises) {
            StringBuilder block = new StringBuilder();
            block.append("\n").append(displayName(enterprise.definitionId()))
                    .append("  •  ур. ").append(enterprise.level())
                    .append("\nID: ").append(enterprise.id());
            var specialization = economy.enterpriseSpecialization(ownerId, enterprise.id());
            block.append("\nSPECIALIZATION").append((char) 9).append(specialization.id())
                    .append("\nСпециализация: ").append(specialization.displayName())
                    .append(" • выпуск ").append(specialization.outputMultiplierBasisPoints() / 100.0)
                    .append("% • расходы ").append(specialization.costMultiplierBasisPoints() / 100.0)
                    .append("%");
            var procurement = economy.procurementSettings(ownerId, enterprise.id());
            block.append("\nPROCUREMENT").append((char) 9).append(procurement.enabled())
                    .append((char) 9).append(procurement.maximumSpendPerCycle().units())
                    .append((char) 9).append(procurement.targetCycles())
                    .append("\nINTERNAL_SUPPLY").append((char) 9).append(procurement.internalSupplyEnabled())
                    .append("\nINTERNAL_SOURCE").append((char) 9)
                    .append(procurement.preferredSourceEnterpriseId() == null
                            ? "" : procurement.preferredSourceEnterpriseId().toString())
                    .append("\nINTERNAL_FALLBACK").append((char) 9)
                    .append(procurement.fallbackSourcesEnabled())
                    .append("\nDONOR_RESERVE").append((char) 9)
                    .append(procurement.donorReserveCycles())
                    .append("\nЗакупка на рынке: ").append(procurement.enabled() ? "включена" : "выключена")
                    .append(" • лимит ").append(String.format(java.util.Locale.ROOT, "%.2f",
                            procurement.maximumSpendPerCycle().units() / 100.0))
                    .append(" • запас ")
                    .append(ru.econgrowth.economy.enterprise.EmpireBenefits
                            .effectiveInternalSupplyTargetCycles(procurement.targetCycles(), portfolio))
                    .append(" цикла(ов) с учётом империи")
                    .append("\nВнутренняя логистика: ")
                    .append(procurement.internalSupplyEnabled() ? "включена" : "выключена");
            var autoSale = economy.autoSaleSettings(ownerId, enterprise.id());
            block.append("\nAUTO_SALE").append((char) 9).append(autoSale.enabled())
                    .append((char) 9).append(autoSale.reservePerGood())
                    .append((char) 9).append(autoSale.maximumItemsPerCycle())
                    .append("\nАвтопродажа: ").append(autoSale.enabled() ? "включена" : "выключена")
                    .append(" • резерв ").append(autoSale.reservePerGood())
                    .append(" • лимит ").append(autoSale.maximumItemsPerCycle()).append(" предметов за цикл");
            var saleTariff = economy.enterpriseSaleTariff(ownerId, enterprise.id());
            block.append("\nDIRECT_SALE_TARIFF").append((char) 9).append(saleTariff.id())
                    .append("\nТариф прямой продажи: ").append(saleTariff.displayName())
                    .append(" • комиссия ").append(saleTariff.feeBasisPoints() / 100.0).append("%");
            var businessStats = economy.enterpriseBusinessStats(ownerId, enterprise.id());
            block.append("\nФинансы за всё время: циклов ").append(businessStats.completedCycles())
                    .append(" • произведено ").append(businessStats.producedItems())
                    .append(" • продано ").append(businessStats.soldItems())
                    .append("\nЗатраты: производство ")
                    .append(formatMoney(businessStats.productionCostUnits()))
                    .append(" + закупки ").append(formatMoney(businessStats.procurementCostUnits()))
                    .append("\nПродажи: ").append(formatMoney(businessStats.grossSalesUnits()))
                    .append(" • комиссия ").append(formatMoney(businessStats.commissionUnits()))
                    .append(" • результат ").append(formatSignedMoney(businessStats.netResultUnits()));
            block.append("\nЭффективность: средний результат за цикл ")
                    .append(formatSignedMoney(businessStats.averageNetResultPerCycleUnits()))
                    .append(" • маржа ")
                    .append(String.format(java.util.Locale.ROOT, "%+.2f%%",
                            businessStats.netMarginBasisPoints() / 100.0));
            var progression = ru.econgrowth.economy.enterprise.EnterpriseProgression.evaluate(businessStats);
            block.append("\nРАЗВИТИЕ ПРЕДПРИЯТИЯ")
                    .append("\nМастерство: ").append(progression.mastery()).append("/12")
                    .append("\nПроизводство: ").append(trackProgress(progression.production()))
                    .append("\nПродажи: ").append(trackProgress(progression.sales()))
                    .append("\nПрибыль: ").append(trackProgress(progression.profit()));
            block.append("\nРекомендация: ")
                    .append(operatingAdvice(enterprise, businessStats));
            block.append("\nBUSINESS_SUMMARY").append((char) 9)
                    .append(businessStats.completedCycles()).append((char) 9)
                    .append(businessStats.producedItems()).append((char) 9)
                    .append(businessStats.soldItems()).append((char) 9)
                    .append(businessStats.netResultUnits());
            var latestProcurement = economy.procurementEvents(ownerId, enterprise.id(), 1);
            if (!latestProcurement.isEmpty()) {
                var event = latestProcurement.get(0);
                block.append("\nЗакупки: ");
                if (event.purchasedItems() > 0) {
                    block.append("куплено ").append(event.purchasedItems()).append(" • ")
                            .append(String.format(java.util.Locale.ROOT, "%.2f", event.spent().units() / 100.0));
                } else {
                    block.append(procurementReason(event.stop()));
                }
            }
            appendRecipeSummary(block, enterprise);
            block.append("\nСтатус: ").append(status(enterprise))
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
            var recentProcurement = economy.procurementEvents(ownerId, enterprise.id(), 3);
            if (!recentProcurement.isEmpty()) {
                block.append("\nПОСЛЕДНИЕ ЗАКУПКИ");
                for (var event : recentProcurement) {
                    block.append("\nPROCUREMENT_EVENT").append((char) 9)
                            .append(event.worldTime()).append((char) 9)
                            .append(event.purchasedItems()).append((char) 9)
                            .append(event.spent().units()).append((char) 9)
                            .append(event.stop().name());
                    block.append("\n• ");
                    if (event.purchasedItems() > 0) {
                        block.append("куплено ").append(event.purchasedItems())
                                .append(", потрачено ")
                                .append(String.format(java.util.Locale.ROOT, "%.2f",
                                        event.spent().units() / 100.0));
                    } else {
                        block.append("закупка не выполнена: ").append(procurementReason(event.stop()));
                    }
                }
            }
            block.append("\n");

            if (text.length() + block.length() > MAX_SNAPSHOT_CHARS) {
                text.append("\n…список сокращён: откройте предприятия повторно для обновления");
                break;
            }
            text.append(block);
        }
        return text.toString();
    }


    /**
     * Adds a compact, localized recipe preview to the owner-only enterprise snapshot.
     * The preview is presentation data only; production continues to resolve recipes
     * on the server from the authoritative catalog.
     */
    private static void appendRecipeSummary(StringBuilder block, EnterpriseState.Snapshot enterprise) {
        var profile = ru.econgrowth.economy.enterprise.EnterpriseRecipeCatalog.global()
                .find(enterprise.definitionId());
        if (profile.isEmpty()) return;
        var recipe = profile.get().recipe()
                .withOutputMultiplierBasisPoints(enterprise.outputMultiplierBasisPoints());
        StringBuilder inputs = new StringBuilder();
        for (var ingredient : recipe.inputs()) {
            if (!inputs.isEmpty()) inputs.append(", ");
            ItemStack item = ingredient.prototype();
            inputs.append(item.getName().getString()).append(" ×").append(ingredient.quantity());
            if (inputs.length() > 150) {
                inputs.append("…");
                break;
            }
        }
        StringBuilder outputs = new StringBuilder();
        for (ItemStack item : recipe.outputs()) {
            if (!outputs.isEmpty()) outputs.append(", ");
            outputs.append(item.getName().getString()).append(" ×").append(item.getCount());
            if (outputs.length() > 100) {
                outputs.append("…");
                break;
            }
        }
        block.append("\nRECIPE\t").append(inputs).append((char) 9).append(outputs);
    }

    private static String trackProgress(
            ru.econgrowth.economy.enterprise.EnterpriseProgression.Track track) {
        return track.completed() + "/" + track.total() + " этапов • "
                + track.percent() + "% • до цели " + track.remaining();
    }

    private static String trackProgress(
            ru.econgrowth.economy.enterprise.EmpireProgression.Track track) {
        return track.completed() + "/" + track.total() + " этапов • "
                + track.percent() + "% • до цели " + track.remaining();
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


    private static String operatingAdvice(
            EnterpriseState.Snapshot enterprise,
            ru.econgrowth.economy.enterprise.EnterpriseBusinessStats stats) {
        if (stats.completedCycles() == 0) {
            return "соберите статистику после первых производственных циклов";
        }
        if (enterprise.status() == EnterpriseState.Status.STOPPED) {
            return switch (enterprise.stopReason()) {
                case MISSING_INPUTS -> "пополните склад или настройте автоматическое снабжение";
                case OUTPUT_FULL -> "освободите склад или настройте автопродажу";
                case INSUFFICIENT_FUNDS -> "проверьте расходы и доступный баланс";
                case WAITING_FOR_RESUME -> "модернизация завершена — запустите производство";
                case DISABLED -> "запустите предприятие, когда будете готовы";
            };
        }
        if (stats.netResultUnits() < 0) {
            return "операция пока убыточна — проверьте закупочные цены, расходы и тариф продажи";
        }
        if (stats.netMarginBasisPoints() < 1_000) {
            return "низкая маржа — попробуйте снизить расходы или изменить объём автозакупки";
        }
        if (stats.netMarginBasisPoints() >= 3_000) {
            return "прибыльность высокая — рассмотрите расширение или модернизацию";
        }
        return "сохраняйте текущий режим и следите за спросом рынка";
    }
    private static String formatMoney(long units) {
        return String.format(java.util.Locale.ROOT, "%.2f", units / 100.0);
    }

    private static String formatSignedMoney(long units) {
        return String.format(java.util.Locale.ROOT, "%+.2f", units / 100.0);
    }

    private static String procurementReason(EconomyState.ProcurementStop stop) {
        return switch (stop) {
            case NONE -> "ресурсы уже в наличии";
            case DISABLED -> "автоснабжение выключено";
            case COOLDOWN -> "ожидание следующего цикла";
            case ENTERPRISE_NOT_FOUND -> "предприятие не найдено";
            case MARKET_UNAVAILABLE -> "рынок недоступен";
            case GOOD_NOT_TRADED -> "товар не торгуется";
            case INVALID_TARGET -> "некорректная цель запаса";
            case QUOTE_UNAVAILABLE -> "нет рыночной котировки";
            case SPEND_LIMIT -> "достигнут лимит расходов";
            case MARKET_OUT_OF_STOCK -> "нет товара на рынке";
            case INSUFFICIENT_FUNDS -> "недостаточно средств";
            case WAREHOUSE_FULL -> "склад заполнен";
            case ACCOUNT_NOT_READY -> "счёт предприятия недоступен";
            case PURCHASE_REJECTED -> "рынок отклонил покупку";
        };
    }

    private static String displayName(String id) {
        return switch (id) {
            case "econgrowth:farm" -> "Ферма";
            case "econgrowth:sawmill" -> "Лесопилка";
            case "econgrowth:bakery" -> "Пекарня";
            case "econgrowth:brickworks" -> "Кирпичный завод";
            case "econgrowth:glassworks" -> "Стекольная мастерская";
            case "econgrowth:charcoal_kiln" -> "Угольная печь";
            case "econgrowth:paper_mill" -> "Бумажная фабрика";
            case "econgrowth:stoneworks" -> "Каменотёсная мастерская";
            case "econgrowth:sugar_refinery" -> "Сахарный завод";
            case "econgrowth:confectionery" -> "Кондитерская";
            case "econgrowth:smokehouse" -> "Коптильня";
            case "econgrowth:fish_smokehouse" -> "Рыбная коптильня";
            case "econgrowth:textile_mill" -> "Текстильная фабрика";
            case "econgrowth:pottery" -> "Гончарная мастерская";
            case "econgrowth:bookbindery" -> "Переплётная мастерская";
            case "econgrowth:mushroom_kitchen" -> "Грибная кухня";
            case "econgrowth:gold_smelter" -> "Золотоплавильня";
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

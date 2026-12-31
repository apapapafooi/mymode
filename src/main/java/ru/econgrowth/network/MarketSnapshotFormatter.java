package ru.econgrowth.network;

import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.market.MarketEventCatalog;
import ru.econgrowth.economy.market.CoreGoodCatalog;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;

/** Builds a bounded, player-readable snapshot of the shared beta market. */
public final class MarketSnapshotFormatter {
    public static final int MAX_TEXT_LENGTH = 7_500;
    private static final int MAX_QUOTES = 42;

    private MarketSnapshotFormatter() {}

    public static String format(MarketPriceBook.Snapshot prices, MarketPeriod period) {
        return format(prices, period, Map.of());
    }

    public static String format(
            MarketPriceBook.Snapshot prices, MarketPeriod period,
            Map<String, ru.econgrowth.economy.market.MarketSignals.Signal> signals) {
        return format(prices, period, signals, -1L);
    }

    public static String format(
            MarketPriceBook.Snapshot prices, MarketPeriod period,
            Map<String, ru.econgrowth.economy.market.MarketSignals.Signal> signals,
            long currentPeriodIndex) {
        StringBuilder text = new StringBuilder();
        if (prices == null) {
            append(text, "Рынок загружается…\n");
        } else {
            append(text, "ТОВАРЫ И ЦЕНЫ · ревизия " + prices.revision() + "\n");
            var orderedQuotes = prices.quotes().stream()
                    .sorted(Comparator.comparing(MarketQuote::goodId)).toList();
            int shownQuotes = 0;
            for (MarketQuote quote : orderedQuotes) {
                if (shownQuotes >= MAX_QUOTES) break;
                var signal = signals.get(quote.goodId());
                long stock = signal == null ? 0L : signal.supply();
                long demandSignal = signal == null ? 0L : signal.demand();
                String pressure = signal == null || demandSignal == stock ? "баланс"
                        : demandSignal > stock ? "спрос выше предложения" : "избыток предложения";
                var definition = CoreGoodCatalog.catalog().findGood(quote.goodId()).orElse(null);
                String itemId = definition == null ? "" : definition.itemId();
                String row = goodName(quote.goodId())
                        + "  ·  " + money(quote.unitPrice().units())
                        + "  ·  лимит спроса: " + (period == null
                        ? quote.availableDemand()
                        : period.remainingDemand(quote.goodId()))
                        + "  ·  запас: " + stock + "  ·  " + pressure
                        + "\\t" + quote.goodId() + "\\t" + itemId + "\\n";
                // Reserve room for an explicit truncation notice and the market footer.
                if (text.length() + row.length() + 96 > MAX_TEXT_LENGTH) break;
                append(text, row);
                shownQuotes++;
            }
            if (shownQuotes < orderedQuotes.size()) {
                append(text, "… показаны первые " + shownQuotes + " из "
                        + orderedQuotes.size() + " товаров\\n");
            }
        });
            if (prices.quotes().size() > MAX_QUOTES) {
                append(text, "… показаны первые " + MAX_QUOTES + " товаров\n");
            }
        }

        if (period == null) {
            append(text, "Рыночный бюджет пока не настроен.");
            return text.toString();
        }

        append(text, "\nБюджет рынка: " + money(period.remainingCashBudget().units()) + "\n");
        append(text, "Лимиты спроса обновляются каждые 10 минут.");
        if (currentPeriodIndex >= 0) {
            append(text, "\n\nПРОГНОЗ РЫНКА");
            for (MarketEventCatalog.EventForecast forecast
                    : MarketEventCatalog.forecastAfter(currentPeriodIndex, 2)) {
                append(text, "\nПериод " + forecast.periodIndex() + ": "
                        + forecast.event().name() + " — " + forecast.event().announcement());
            }
        }
        return text.toString();
    }

    private static String goodName(String id) {
        return switch (id) {
            case "econgrowth:wheat" -> "Пшеница";
            case "econgrowth:bread" -> "Хлеб";
            case "econgrowth:carrot" -> "Морковь";
            case "econgrowth:potato" -> "Картофель";
            case "econgrowth:oak_log" -> "Дубовое бревно";
            case "econgrowth:stone" -> "Камень";
            case "econgrowth:iron_ingot" -> "Железный слиток";
            case "econgrowth:copper_ingot" -> "Медный слиток";
            case "econgrowth:bricks" -> "Кирпичи";
            case "econgrowth:glass" -> "Стекло";
            case "econgrowth:charcoal" -> "Древесный уголь";
            case "econgrowth:paper" -> "Бумага";
            case "econgrowth:stone_bricks" -> "Каменные кирпичи";
            case "econgrowth:clay_ball" -> "Глиняные шарики";
            case "econgrowth:sand" -> "Песок";
            case "econgrowth:coal" -> "Уголь";
            case "econgrowth:sugar_cane" -> "Сахарный тростник";
            case "econgrowth:raw_iron" -> "Необработанное железо";
            case "econgrowth:raw_copper" -> "Необработанная медь";
            case "econgrowth:raw_gold" -> "Необработанное золото";
            case "econgrowth:gold_ingot" -> "Золотой слиток";
            case "econgrowth:cocoa_beans" -> "Какао-бобы";
            case "econgrowth:sugar" -> "Сахар";
            case "econgrowth:cookie" -> "Печенье";
            case "econgrowth:beef" -> "Сырая говядина";
            case "econgrowth:cooked_beef" -> "Жареная говядина";
            case "econgrowth:cod" -> "Сырая треска";
            case "econgrowth:cooked_cod" -> "Жареная треска";
            case "econgrowth:white_wool" -> "Белая шерсть";
            case "econgrowth:white_carpet" -> "Белый ковёр";
            case "econgrowth:brick" -> "Кирпич";
            case "econgrowth:flower_pot" -> "Цветочный горшок";
            case "econgrowth:leather" -> "Кожа";
            case "econgrowth:book" -> "Книга";
            case "econgrowth:red_mushroom" -> "Красный гриб";
            case "econgrowth:brown_mushroom" -> "Коричневый гриб";
            case "econgrowth:bowl" -> "Миска";
            case "econgrowth:mushroom_stew" -> "Грибной суп";
            case "econgrowth:egg" -> "Яйцо";
            case "econgrowth:pumpkin" -> "Тыква";
            case "econgrowth:pumpkin_pie" -> "Тыквенный пирог";
            case "econgrowth:chicken" -> "Сырая курятина";
            default -> id;
        };
    }

    private static String money(long units) {
        return (units / 100) + "." + String.format(Locale.ROOT, "%02d", units % 100) + " мон.";
    }

    private static void append(StringBuilder target, String value) {
        if (target.length() >= MAX_TEXT_LENGTH) return;
        int remaining = MAX_TEXT_LENGTH - target.length();
        if (value.length() <= remaining) target.append(value);
        else if (remaining > 1) target.append(value, 0, remaining - 1).append('…');
    }
}

package ru.econgrowth.network;

import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketQuote;

import java.util.Comparator;
import java.util.Map;

/** Builds a bounded market screen snapshot without unbounded packet growth. */
public final class MarketSnapshotFormatter {
    public static final int MAX_TEXT_LENGTH = 7_500;
    private static final int MAX_QUOTES = 12;
    private static final int MAX_DEMAND_ENTRIES = 12;

    private MarketSnapshotFormatter() {}

    public static String format(
            MarketPriceBook.Snapshot prices,
            MarketPeriod period) {
        StringBuilder text = new StringBuilder();
        if (prices == null) {
            append(text, "Котировки ещё не настроены.\n");
        } else {
            append(text, "Котировки (ревизия " + prices.revision() + "):\n");
            prices.quotes().stream()
                    .sorted(Comparator.comparing(MarketQuote::goodId))
                    .limit(MAX_QUOTES)
                    .forEach(quote -> append(text, quote.goodId()
                            + " — цена: " + quote.unitPrice().units()
                            + ", спрос: " + (period == null
                            ? quote.availableDemand()
                            : period.remainingDemand(quote.goodId())) + "\n"));
            if (prices.quotes().size() > MAX_QUOTES) {
                append(text, "… показаны первые " + MAX_QUOTES + " товаров\n");
            }
        }

        if (period == null) {
            append(text, "Рыночный бюджет и лимиты пока не настроены.");
            return text.toString();
        }

        append(text, "Остаток бюджета рынка: "
                + period.remainingCashBudget().units() + "\n");
        append(text, "Остаток спроса по товарам:\n");
        Map<String, Long> demand = period.snapshotRemainingDemand();
        demand.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .limit(MAX_DEMAND_ENTRIES)
                .forEach(entry -> append(text,
                        entry.getKey() + " — " + entry.getValue() + "\n"));
        if (demand.size() > MAX_DEMAND_ENTRIES) {
            append(text, "… список сокращён до " + MAX_DEMAND_ENTRIES + " товаров");
        }
        return text.toString();
    }

    private static void append(StringBuilder target, String value) {
        if (target.length() >= MAX_TEXT_LENGTH) {
            return;
        }
        int remaining = MAX_TEXT_LENGTH - target.length();
        if (value.length() <= remaining) {
            target.append(value);
        } else if (remaining > 1) {
            target.append(value, 0, remaining - 1).append('…');
        }
    }
}

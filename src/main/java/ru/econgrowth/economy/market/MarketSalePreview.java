package ru.econgrowth.economy.market;

import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/**
 * Calculates the exact player-facing result of a manual market sale without
 * reserving demand or changing the market. The authoritative commit still
 * happens through MarketTradeService after the player confirms.
 */
public final class MarketSalePreview {
    private MarketSalePreview() {
    }

    public static Result calculate(
            MarketQuote quote,
            MarketPeriod marketPeriod,
            CommissionPolicy commissionPolicy,
            Money rollingTurnover,
            long quantity) {
        Objects.requireNonNull(quote, "quote");
        Objects.requireNonNull(marketPeriod, "marketPeriod");
        Objects.requireNonNull(commissionPolicy, "commissionPolicy");
        Objects.requireNonNull(rollingTurnover, "rollingTurnover");

        if (quantity <= 0) {
            return Result.rejected(Rejection.INVALID_QUANTITY);
        }
        if (quantity > quote.availableDemand()
                || quantity > marketPeriod.remainingDemand(quote.goodId())) {
            return Result.rejected(Rejection.DEMAND_LIMIT);
        }

        try {
            Money gross = quote.unitPrice().multipliedBy(quantity);
            if (gross.compareTo(marketPeriod.remainingCashBudget()) > 0) {
                return Result.rejected(Rejection.CASH_BUDGET);
            }
            Money commission = commissionPolicy.fee(gross, rollingTurnover);
            Money net = gross.minus(commission);
            return Result.accepted(quantity, quote.unitPrice(), gross, commission, net);
        } catch (ArithmeticException exception) {
            return Result.rejected(Rejection.AMOUNT_OVERFLOW);
        }
    }

    public enum Rejection {
        INVALID_QUANTITY,
        DEMAND_LIMIT,
        CASH_BUDGET,
        AMOUNT_OVERFLOW
    }

    public record Result(
            boolean accepted,
            long quantity,
            Money unitPrice,
            Money gross,
            Money commission,
            Money netProceeds,
            Rejection rejection) {
        private static Result accepted(
                long quantity, Money unitPrice, Money gross, Money commission, Money net) {
            return new Result(true, quantity, unitPrice, gross, commission, net, null);
        }

        private static Result rejected(Rejection rejection) {
            return new Result(false, 0, Money.ZERO, Money.ZERO,
                    Money.ZERO, Money.ZERO, rejection);
        }
    }
}

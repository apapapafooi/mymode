package ru.econgrowth.economy.market;

import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.ledger.AccountId;
import ru.econgrowth.economy.ledger.Ledger;
import ru.econgrowth.economy.money.Money;

import java.util.Objects;

/**
 * Executes a player-to-global-market sale as one server-thread transaction.
 * Demand and the market cash budget are checked by MarketPeriod; commission
 * is deducted from gross proceeds and only the net amount reaches the player.
 */
public final class MarketTradeService {
    private MarketTradeService() {
    }

    public static SaleResult sellPlayerGoods(
            Ledger ledger, RollingTurnover turnover, AccountId seller,
            MarketPeriod marketPeriod, String goodId, long quantity,
            Money unitPrice, CommissionPolicy commissionPolicy, long inGameDay) {
        return sellGoods(ledger, turnover, seller, marketPeriod, goodId, quantity,
                unitPrice, commissionPolicy, inGameDay, RollingTurnover.Category.MANUAL_MARKET_SALE);
    }

    /** Direct sale from enterprise storage uses its own turnover/commission category. */
    public static SaleResult sellEnterpriseGoods(
            Ledger ledger, RollingTurnover turnover, AccountId seller,
            MarketPeriod marketPeriod, String goodId, long quantity,
            Money unitPrice, CommissionPolicy commissionPolicy, long inGameDay) {
        return sellGoods(ledger, turnover, seller, marketPeriod, goodId, quantity,
                unitPrice, commissionPolicy, inGameDay, RollingTurnover.Category.ENTERPRISE_DIRECT_SALE);
    }

    private static SaleResult sellGoods(
            Ledger ledger,
            RollingTurnover turnover,
            AccountId seller,
            MarketPeriod marketPeriod,
            String goodId,
            long quantity,
            Money unitPrice,
            CommissionPolicy commissionPolicy,
            long inGameDay,
            RollingTurnover.Category category) {
        Objects.requireNonNull(ledger, "ledger");
        Objects.requireNonNull(turnover, "turnover");
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(marketPeriod, "marketPeriod");
        Objects.requireNonNull(unitPrice, "unitPrice");
        Objects.requireNonNull(commissionPolicy, "commissionPolicy");

        if (!ledger.hasAccount(seller)) {
            return SaleResult.rejected(Rejection.ACCOUNT_NOT_FOUND);
        }
        if (quantity <= 0 || unitPrice.isZero()) {
            return SaleResult.rejected(Rejection.INVALID_REQUEST);
        }

        final Money gross;
        final Money fee;
        final Money net;
        final Money newBalance;
        try {
            gross = unitPrice.multipliedBy(quantity);
            fee = commissionPolicy.fee(gross,
                    turnover.turnover(category));
            net = gross.minus(fee);
            // Preflight both arithmetic operations before consuming market limits.
            newBalance = ledger.balanceOf(seller).plus(net);
            turnover.validateRecord(category, inGameDay, gross);
        } catch (ArithmeticException exception) {
            return SaleResult.rejected(Rejection.AMOUNT_OVERFLOW);
        } catch (IllegalArgumentException exception) {
            return SaleResult.rejected(Rejection.INVALID_REQUEST);
        }

        MarketPeriod.SaleResult marketResult = marketPeriod.sell(goodId, quantity, unitPrice);
        if (!marketResult.accepted()) {
            return SaleResult.rejected(mapRejection(marketResult.rejection()));
        }

        // All operations below were prevalidated and are deterministic on the server thread.
        ledger.credit(seller, net);
        turnover.recordSuccessful(
                category, inGameDay, gross);
        return SaleResult.accepted(quantity, gross, fee, net, newBalance);
    }

    private static Rejection mapRejection(MarketPeriod.Rejection rejection) {
        return switch (rejection) {
            case INVALID_REQUEST -> Rejection.INVALID_REQUEST;
            case NO_MARKET_DEMAND -> Rejection.NO_MARKET_DEMAND;
            case DEMAND_LIMIT -> Rejection.DEMAND_LIMIT;
            case CASH_BUDGET -> Rejection.CASH_BUDGET;
            case AMOUNT_OVERFLOW -> Rejection.AMOUNT_OVERFLOW;
        };
    }

    public enum Rejection {
        INVALID_REQUEST,
        WAREHOUSE_NOT_FOUND,
        INSUFFICIENT_STOCK,
        MARKET_UNAVAILABLE,
        ACCOUNT_NOT_FOUND,
        NO_MARKET_DEMAND,
        DEMAND_LIMIT,
        CASH_BUDGET,
        AMOUNT_OVERFLOW
    }

    public record SaleResult(
            boolean accepted,
            long quantity,
            Money gross,
            Money commission,
            Money netProceeds,
            Money sellerBalanceAfter,
            Rejection rejection) {
        private static SaleResult accepted(
                long quantity, Money gross, Money commission, Money net, Money balance) {
            return new SaleResult(true, quantity, gross, commission, net, balance, null);
        }

        public static SaleResult rejected(Rejection rejection) {
            return new SaleResult(false, 0, Money.ZERO, Money.ZERO, Money.ZERO, null, rejection);
        }
    }
}

package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.ledger.AccountId;
import ru.econgrowth.economy.ledger.Ledger;
import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MarketTradeServiceTest {
    private static final AccountId SELLER = new AccountId("player:alice");

    private CommissionPolicy policy() {
        return new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(0, 400)), Money.ZERO);
    }

    private Ledger ledger(long balance) {
        Ledger ledger = new Ledger();
        ledger.createAccount(SELLER, Money.of(balance));
        return ledger;
    }

    @Test
    void successfulSaleConsumesMarketLimitsAndCreditsNetAfterCommission() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 20L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 5, Money.of(10), policy(), 10);

        assertTrue(result.accepted());
        assertEquals(Money.of(50), result.gross());
        assertEquals(Money.of(2), result.commission());
        assertEquals(Money.of(48), result.netProceeds());
        assertEquals(Money.of(48), ledger.balanceOf(SELLER));
        assertEquals(Money.of(50), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(15, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(450), market.remainingCashBudget());
    }

    @Test
    void rejectedDemandDoesNotCreditOrRecordTurnover() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 1L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 2, Money.of(10), policy(), 10);

        assertFalse(result.accepted());
        assertEquals(MarketTradeService.Rejection.DEMAND_LIMIT, result.rejection());
        assertEquals(Money.ZERO, ledger.balanceOf(SELLER));
        assertEquals(Money.ZERO, turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(1, market.remainingDemand("minecraft:wheat"));
    }

    @Test
    void recipientBalanceOverflowDoesNotConsumeMarketLimits() {
        Ledger ledger = ledger(Long.MAX_VALUE);
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 1, Money.of(10), policy(), 10);

        assertFalse(result.accepted());
        assertEquals(MarketTradeService.Rejection.AMOUNT_OVERFLOW, result.rejection());
        assertEquals(Money.of(Long.MAX_VALUE), ledger.balanceOf(SELLER));
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(500), market.remainingCashBudget());
        assertEquals(Money.ZERO, turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
    }

    @Test
    void failedTurnoverPreflightDoesNotConsumeMarketLimits() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 10, Money.of(Long.MAX_VALUE));
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 1, Money.of(10), policy(), 10);

        assertFalse(result.accepted());
        assertEquals(MarketTradeService.Rejection.AMOUNT_OVERFLOW, result.rejection());
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.ZERO, ledger.balanceOf(SELLER));
    }

    @Test
    void enterpriseSaleUsesItsOwnTurnoverCategory() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 10, Money.of(900));
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellEnterpriseGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 2, Money.of(10), policy(), 10);

        assertTrue(result.accepted());
        assertEquals(Money.of(20), turnover.turnover(RollingTurnover.Category.ENTERPRISE_DIRECT_SALE));
        assertEquals(Money.of(900), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(Money.of(19), result.netProceeds());
    }

    @Test
    void cashBudgetRejectionLeavesBalanceTurnoverAndDemandUntouched() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(10));

        MarketTradeService.SaleResult result = MarketTradeService.sellEnterpriseGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 2, Money.of(10), policy(), 10);

        assertFalse(result.accepted());
        assertEquals(MarketTradeService.Rejection.CASH_BUDGET, result.rejection());
        assertEquals(Money.ZERO, ledger.balanceOf(SELLER));
        assertEquals(Money.ZERO, turnover.turnover(RollingTurnover.Category.ENTERPRISE_DIRECT_SALE));
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(10), market.remainingCashBudget());
    }

    @Test
    void invalidQuantityAndZeroPriceAreRejectedWithoutMarketMutation() {
        Ledger ledger = ledger(0);
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(500));

        var zeroQuantity = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 0, Money.of(10), policy(), 10);
        var zeroPrice = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 1, Money.ZERO, policy(), 10);

        assertEquals(MarketTradeService.Rejection.INVALID_REQUEST, zeroQuantity.rejection());
        assertEquals(MarketTradeService.Rejection.INVALID_REQUEST, zeroPrice.rejection());
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
        assertEquals(Money.of(500), market.remainingCashBudget());
        assertEquals(Money.ZERO, ledger.balanceOf(SELLER));
    }

    @Test
    void rejectsUnknownSellerWithoutMutatingMarket() {
        Ledger ledger = new Ledger();
        RollingTurnover turnover = new RollingTurnover(10);
        MarketPeriod market = new MarketPeriod(Map.of("minecraft:wheat", 10L), Money.of(500));

        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, SELLER, market, "minecraft:wheat", 1, Money.of(10), policy(), 10);

        assertEquals(MarketTradeService.Rejection.ACCOUNT_NOT_FOUND, result.rejection());
        assertEquals(10, market.remainingDemand("minecraft:wheat"));
    }
}

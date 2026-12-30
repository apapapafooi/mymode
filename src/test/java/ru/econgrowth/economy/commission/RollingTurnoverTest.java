package ru.econgrowth.economy.commission;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.*;

class RollingTurnoverTest {
    @Test
    void aggregatesSuccessfulValuesWithinCategoryAndDay() {
        RollingTurnover turnover = new RollingTurnover(10);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 10, Money.of(100));
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 10, Money.of(50));
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 11, Money.of(25));

        assertEquals(Money.of(175), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
    }

    @Test
    void keepsOperationCategoriesIndependent() {
        RollingTurnover turnover = new RollingTurnover(2);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 2, Money.of(100));
        turnover.recordSuccessful(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE, 2, Money.of(40));

        assertEquals(Money.of(100), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        assertEquals(Money.of(40), turnover.turnover(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
        assertEquals(Money.ZERO, turnover.turnover(RollingTurnover.Category.ENTERPRISE_DIRECT_SALE));
    }

    @Test
    void expiresValuesOutsideRollingWindow() {
        RollingTurnover turnover = new RollingTurnover(1, 3);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 1, Money.of(10));
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 2, Money.of(20));
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 3, Money.of(30));
        turnover.advanceTo(4);

        assertEquals(Money.of(50), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        turnover.advanceTo(5);
        assertEquals(Money.of(50), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
        turnover.advanceTo(6);
        assertEquals(Money.of(30), turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
    }

    @Test
    void rejectsInvalidTimeAndValues() {
        RollingTurnover turnover = new RollingTurnover(5);
        assertThrows(IllegalArgumentException.class, () -> turnover.advanceTo(4));
        assertThrows(IllegalArgumentException.class, () ->
                turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 4, Money.of(1)));
        assertThrows(IllegalArgumentException.class, () ->
                turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 5, Money.ZERO));
    }

    @Test
    void detectsTurnoverOverflowWithoutCorruptingPreviousValue() {
        RollingTurnover turnover = new RollingTurnover(0);
        turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 0,
                Money.of(Long.MAX_VALUE));
        assertThrows(ArithmeticException.class, () ->
                turnover.recordSuccessful(RollingTurnover.Category.MANUAL_MARKET_SALE, 0, Money.of(1)));
        assertEquals(Money.of(Long.MAX_VALUE),
                turnover.turnover(RollingTurnover.Category.MANUAL_MARKET_SALE));
    }
}

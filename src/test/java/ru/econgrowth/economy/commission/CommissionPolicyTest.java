package ru.econgrowth.economy.commission;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommissionPolicyTest {
    private CommissionPolicy policy() {
        return new CommissionPolicy(List.of(
                new CommissionPolicy.Tier(200, 300),
                new CommissionPolicy.Tier(0, 400),
                new CommissionPolicy.Tier(500, 250)
        ), Money.of(2));
    }

    @Test
    void selectsTheHighestReachedTurnoverTier() {
        CommissionPolicy policy = policy();

        assertEquals(400, policy.rateBasisPoints(Money.ZERO));
        assertEquals(400, policy.rateBasisPoints(Money.of(199)));
        assertEquals(300, policy.rateBasisPoints(Money.of(200)));
        assertEquals(300, policy.rateBasisPoints(Money.of(499)));
        assertEquals(250, policy.rateBasisPoints(Money.of(500)));
    }

    @Test
    void roundsFeesUpToAvoidSplittingDiscounts() {
        CommissionPolicy policy = new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(0, 400)), Money.ZERO);

        assertEquals(Money.of(1), policy.fee(Money.of(1), Money.ZERO));
        assertEquals(Money.of(2), policy.fee(Money.of(26), Money.ZERO));
        assertEquals(Money.of(3), policy.fee(Money.of(51), Money.ZERO));
    }

    @Test
    void appliesMinimumFeeButNeverChargesMoreThanGross() {
        CommissionPolicy policy = policy();

        assertEquals(Money.of(2), policy.fee(Money.of(10), Money.ZERO));
        assertEquals(Money.of(1), policy.fee(Money.of(1), Money.ZERO));
        assertEquals(Money.ZERO, policy.fee(Money.ZERO, Money.ZERO));
    }

    @Test
    void supportsMaximumMoneyWithoutMultiplicationOverflow() {
        CommissionPolicy policy = new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(0, 10_000)), Money.ZERO);

        assertEquals(Money.of(Long.MAX_VALUE),
                policy.fee(Money.of(Long.MAX_VALUE), Money.ZERO));
    }

    @Test
    void rejectsSchedulesThatCanIncreaseOrHaveAmbiguousThresholds() {
        assertThrows(IllegalArgumentException.class, () -> new CommissionPolicy(List.of(
                new CommissionPolicy.Tier(0, 300),
                new CommissionPolicy.Tier(100, 400)
        ), Money.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new CommissionPolicy(List.of(
                new CommissionPolicy.Tier(0, 400),
                new CommissionPolicy.Tier(0, 300)
        ), Money.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(10, 400)), Money.ZERO));
    }

    @Test
    void rejectsInvalidRatesAndThresholds() {
        assertThrows(IllegalArgumentException.class,
                () -> new CommissionPolicy.Tier(0, 10_001));
        assertThrows(IllegalArgumentException.class,
                () -> new CommissionPolicy.Tier(-1, 100));
    }
}

package ru.econgrowth.economy.market;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.*;

class MarketReputationTest {
    @Test
    void consecutiveCompletionsBuildStreakAndRank() {
        MarketReputation reputation = MarketReputation.NEWCOMER;
        for (long day = 10; day < 15; day++) {
            reputation = reputation.recordCompletion(day);
        }
        assertEquals(5, reputation.completedContracts());
        assertEquals(5, reputation.currentStreak());
        assertEquals(600, reputation.points());
        assertEquals(1, reputation.rank());
        assertEquals("supplier", reputation.rankId());
        assertEquals(800, reputation.nextRewardBonusBasisPoints());
    }

    @Test
    void missedDayResetsStreakButNotLifetimeStanding() {
        MarketReputation reputation = MarketReputation.NEWCOMER.recordCompletion(2)
                .recordCompletion(3).recordCompletion(8);
        assertEquals(1, reputation.currentStreak());
        assertEquals(3, reputation.completedContracts());
        assertEquals(340, reputation.points());
    }

    @Test
    void duplicateOrOlderDayCannotGrantProgressTwice() {
        MarketReputation reputation = MarketReputation.NEWCOMER.recordCompletion(5);
        assertSame(reputation, reputation.recordCompletion(5));
        assertSame(reputation, reputation.recordCompletion(4));
        assertEquals(1, reputation.completedContracts());
    }

    @Test
    void rewardBonusIsBoundedAndUsesExactIntegerArithmetic() {
        MarketReputation reputation = MarketReputation.NEWCOMER;
        for (long day = 0; day < 40; day++) reputation = reputation.recordCompletion(day);
        assertEquals(5, reputation.rank());
        assertEquals(20_000, reputation.nextRewardBonusBasisPoints());
        assertEquals(Money.of(1_200), reputation.applyRewardBonus(Money.of(1_000)));
    }

    @Test
    void invalidPersistedStatesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MarketReputation(1, 0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new MarketReputation(100, 1, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> MarketReputation.NEWCOMER.recordCompletion(-1));
    }
}

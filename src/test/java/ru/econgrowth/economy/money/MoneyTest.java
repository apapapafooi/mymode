package ru.econgrowth.economy.money;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    @Test
    void zeroIsSharedAndHasNoValue() {
        assertSame(Money.ZERO, Money.of(0));
        assertTrue(Money.ZERO.isZero());
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException.class, () -> Money.of(-1));
    }

    @Test
    void addsExactly() {
        assertEquals(Money.of(42), Money.of(19).plus(Money.of(23)));
    }

    @Test
    void detectsAdditionOverflow() {
        assertThrows(ArithmeticException.class,
                () -> Money.of(Long.MAX_VALUE).plus(Money.of(1)));
    }

    @Test
    void subtractsWithoutAllowingNegativeBalances() {
        assertEquals(Money.of(7), Money.of(10).minus(Money.of(3)));
        assertThrows(IllegalArgumentException.class,
                () -> Money.of(2).minus(Money.of(3)));
    }

    @Test
    void multipliesExactly() {
        assertEquals(Money.of(36), Money.of(9).multipliedBy(4));
    }

    @Test
    void rejectsNegativeQuantityAndDetectsOverflow() {
        assertThrows(IllegalArgumentException.class,
                () -> Money.of(9).multipliedBy(-1));
        assertThrows(ArithmeticException.class,
                () -> Money.of(Long.MAX_VALUE).multipliedBy(2));
    }

    @Test
    void comparesByExactUnits() {
        assertTrue(Money.of(2).compareTo(Money.of(3)) < 0);
        assertEquals(0, Money.of(5).compareTo(Money.of(5)));
    }
}

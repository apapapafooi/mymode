package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmpireBenefitsTest {
    @Test
    void startingEmpireHasNoHiddenCostModifier() {
        var portfolio = EnterprisePortfolioStats.from(List.of());
        assertEquals(0, EmpireBenefits.operatingCostDiscountBasisPoints(portfolio));
        assertEquals(Money.of(1_000), EmpireBenefits.applyOperatingCostDiscount(Money.of(1_000), portfolio));
    }

    @Test
    void milestonesUnlockSmallOperationalDiscount() {
        var portfolio = new EnterprisePortfolioStats(3, 100, 0, 0, 0, 0, 1_000_000, 0);
        assertEquals(300, EmpireBenefits.operatingCostDiscountBasisPoints(portfolio));
        assertEquals(Money.of(970), EmpireBenefits.applyOperatingCostDiscount(Money.of(1_000), portfolio));
    }

    @Test
    void discountIsCappedAndNeverRaisesCost() {
        var portfolio = new EnterprisePortfolioStats(10, 2_000, 0, 0, 0, 0, 100_000_000, 0);
        assertEquals(500, EmpireBenefits.operatingCostDiscountBasisPoints(portfolio));
        assertEquals(Money.of(950), EmpireBenefits.applyOperatingCostDiscount(Money.of(1_000), portfolio));
        assertEquals(Money.ZERO, EmpireBenefits.applyOperatingCostDiscount(Money.ZERO, portfolio));
    }
}

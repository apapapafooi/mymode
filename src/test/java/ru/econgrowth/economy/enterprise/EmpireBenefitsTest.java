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
    void empireScaleReducesAutomaticProcurementCommission() {
        var starter = EnterprisePortfolioStats.from(List.of());
        var growing = new EnterprisePortfolioStats(3, 100, 0, 0, 0, 0, 1_000_000, 0);
        var mature = new EnterprisePortfolioStats(10, 2_000, 0, 0, 0, 0, 100_000_000, 0);
        assertEquals(250, EmpireBenefits.procurementCommissionBasisPoints(starter));
        assertEquals(190, EmpireBenefits.procurementCommissionBasisPoints(growing));
        assertEquals(150, EmpireBenefits.procurementCommissionBasisPoints(mature));
    }

    @Test
    void empireScaleExpandsAutomaticSaleThroughputWithoutReducingConfiguredLimit() {
        var starter = EnterprisePortfolioStats.from(List.of());
        var growing = new EnterprisePortfolioStats(3, 100, 0, 0, 0, 0, 1_000_000, 0);
        var mature = new EnterprisePortfolioStats(10, 2_000, 0, 0, 0, 0, 100_000_000, 0);
        assertEquals(0, EmpireBenefits.automaticSaleCapacityBonus(starter));
        assertEquals(96, EmpireBenefits.automaticSaleCapacityBonus(growing));
        assertEquals(192, EmpireBenefits.automaticSaleCapacityBonus(mature));
        assertEquals(64, EmpireBenefits.effectiveAutomaticSaleLimit(64, starter));
        assertEquals(160, EmpireBenefits.effectiveAutomaticSaleLimit(64, growing));
        assertEquals(256, EmpireBenefits.effectiveAutomaticSaleLimit(64, mature));
        assertEquals(1_000_000, EmpireBenefits.effectiveAutomaticSaleLimit(1_000_000, mature));
    }

    @Test
    void empireScaleImprovesInternalSupplyBufferWithinFourCycleCeiling() {
        var starter = EnterprisePortfolioStats.from(List.of());
        var growing = new EnterprisePortfolioStats(3, 100, 0, 0, 0, 0, 1_000_000, 0);
        var mature = new EnterprisePortfolioStats(10, 2_000, 0, 0, 0, 0, 100_000_000, 0);
        assertEquals(1, EmpireBenefits.effectiveInternalSupplyTargetCycles(1, starter));
        assertEquals(3, EmpireBenefits.effectiveInternalSupplyTargetCycles(1, growing));
        assertEquals(4, EmpireBenefits.effectiveInternalSupplyTargetCycles(1, mature));
        assertEquals(4, EmpireBenefits.effectiveInternalSupplyTargetCycles(3, mature));
        assertThrows(IllegalArgumentException.class,
                () -> EmpireBenefits.effectiveInternalSupplyTargetCycles(0, starter));
    }

    @Test
    void discountIsCappedAndNeverRaisesCost() {
        var portfolio = new EnterprisePortfolioStats(10, 2_000, 0, 0, 0, 0, 100_000_000, 0);
        assertEquals(500, EmpireBenefits.operatingCostDiscountBasisPoints(portfolio));
        assertEquals(Money.of(950), EmpireBenefits.applyOperatingCostDiscount(Money.of(1_000), portfolio));
        assertEquals(Money.ZERO, EmpireBenefits.applyOperatingCostDiscount(Money.ZERO, portfolio));
    }
}

package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.math.BigInteger;

/** Small, bounded operational advantages unlocked by owner-wide empire growth. */
public final class EmpireBenefits {
    private static final int BASIS_POINTS_PER_LEVEL = 50;
    private static final int MAX_DISCOUNT_BASIS_POINTS = 500;

    private EmpireBenefits() {}

    public static int operatingCostDiscountBasisPoints(EnterprisePortfolioStats portfolio) {
        int level = EmpireProgression.evaluate(portfolio).level();
        return Math.min(MAX_DISCOUNT_BASIS_POINTS,
                Math.max(0, level - 1) * BASIS_POINTS_PER_LEVEL);
    }

    /**
     * Each completed empire level adds sixteen items to the configured
     * automatic-sale throughput allowance, up to 192 bonus items per cycle.
     * The configured limit remains a floor; empire progression never reduces it.
     */
    public static long automaticSaleCapacityBonus(EnterprisePortfolioStats portfolio) {
        if (portfolio == null) throw new NullPointerException("portfolio");
        int level = EmpireProgression.evaluate(portfolio).level();
        return Math.min(192L, Math.max(0, level - 1) * 16L);
    }

    /**
     * Growing empires coordinate larger internal input buffers. One extra
     * target cycle is unlocked per three empire levels, while the global
     * four-cycle ceiling and the owner's configured minimum are preserved.
     */
    public static int effectiveInternalSupplyTargetCycles(
            int configuredCycles, EnterprisePortfolioStats portfolio) {
        if (configuredCycles < 1 || configuredCycles > 4) {
            throw new IllegalArgumentException("configuredCycles must be between 1 and 4");
        }
        if (portfolio == null) throw new NullPointerException("portfolio");
        int level = EmpireProgression.evaluate(portfolio).level();
        int coordinationBonus = Math.max(0, (level - 1) / 3);
        return Math.min(4, configuredCycles + coordinationBonus);
    }

    public static long effectiveAutomaticSaleLimit(
            int configuredLimit, EnterprisePortfolioStats portfolio) {
        if (configuredLimit <= 0) throw new IllegalArgumentException("configuredLimit must be positive");
        return Math.min(1_000_000L,
                (long) configuredLimit + automaticSaleCapacityBonus(portfolio));
    }

    /**
     * Empire purchasing scale lowers the automatic-procurement commission.
     * The rate starts at 2.5%, falls by 0.1 percentage point per level,
     * and bottoms out at 1.5%; the minimum transaction fee remains unchanged.
     */
    public static int procurementCommissionBasisPoints(EnterprisePortfolioStats portfolio) {
        if (portfolio == null) throw new NullPointerException("portfolio");
        int level = EmpireProgression.evaluate(portfolio).level();
        return Math.max(150, 250 - Math.min(100, Math.max(0, level - 1) * 10));
    }

    /** Applies a floor-rounded discount; the result can never exceed the original cost. */
    public static Money applyOperatingCostDiscount(Money baseCost, EnterprisePortfolioStats portfolio) {
        if (baseCost == null || portfolio == null) throw new NullPointerException();
        int discount = operatingCostDiscountBasisPoints(portfolio);
        long adjusted = BigInteger.valueOf(baseCost.units())
                .multiply(BigInteger.valueOf(10_000L - discount))
                .divide(BigInteger.valueOf(10_000L))
                .longValueExact();
        return Money.of(adjusted);
    }
}

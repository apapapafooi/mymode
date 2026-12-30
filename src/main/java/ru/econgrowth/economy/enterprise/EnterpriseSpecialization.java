package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Optional;

/**
 * Persistent operating profiles unlocked by enterprise modernization.
 * Multipliers are applied to the real recipe output and cycle operating cost.
 */
public enum EnterpriseSpecialization {
    STANDARD("standard", "Стандарт", 10_000, 10_000, 0),
    EXPANSION("expansion", "Расширение", 12_500, 13_000, 1_200),
    ECONOMY("economy", "Экономия", 10_000, 7_500, 1_200),
    QUALITY("quality", "Качество", 11_000, 10_500, 1_800);

    private final String id;
    private final String displayName;
    private final int outputMultiplierBasisPoints;
    private final int costMultiplierBasisPoints;
    private final long initialChangeFeeUnits;

    EnterpriseSpecialization(
            String id, String displayName, int outputMultiplierBasisPoints,
            int costMultiplierBasisPoints, long initialChangeFeeUnits) {
        this.id = id;
        this.displayName = displayName;
        this.outputMultiplierBasisPoints = outputMultiplierBasisPoints;
        this.costMultiplierBasisPoints = costMultiplierBasisPoints;
        this.initialChangeFeeUnits = initialChangeFeeUnits;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int outputMultiplierBasisPoints() { return outputMultiplierBasisPoints; }
    public int costMultiplierBasisPoints() { return costMultiplierBasisPoints; }
    public Money initialChangeFee() { return Money.of(initialChangeFeeUnits); }

    public Money applyCycleCost(Money baseCost) {
        BigInteger scaled = BigInteger.valueOf(baseCost.units())
                .multiply(BigInteger.valueOf(costMultiplierBasisPoints))
                .divide(BigInteger.valueOf(10_000));
        return Money.of(scaled.longValueExact());
    }

    public int combineOutputMultiplier(int enterpriseMultiplierBasisPoints) {
        if (enterpriseMultiplierBasisPoints < 10_000) {
            throw new IllegalArgumentException("Enterprise output multiplier cannot be below 100%");
        }
        return BigInteger.valueOf(enterpriseMultiplierBasisPoints)
                .multiply(BigInteger.valueOf(outputMultiplierBasisPoints))
                .divide(BigInteger.valueOf(10_000)).intValueExact();
    }

    public static Optional<EnterpriseSpecialization> fromId(String id) {
        if (id == null) return Optional.empty();
        return Arrays.stream(values()).filter(value -> value.id.equals(id)).findFirst();
    }
}

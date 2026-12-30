package ru.econgrowth.economy.commission;

import ru.econgrowth.economy.money.Money;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Configurable turnover-based commission schedule for one operation category.
 *
 * <p>Rates are integer basis points (100 = 1%). Fee rounding is upward to
 * prevent transaction splitting from reducing the total fee. A configured
 * minimum fee is applied to every positive transaction, but never exceeds
 * the transaction gross.</p>
 *
 * <p>This class contains no built-in rates or currency thresholds. The
 * caller supplies a schedule after the game's balance values are approved.</p>
 */
public final class CommissionPolicy {
    private static final BigInteger BASIS_POINT_DENOMINATOR = BigInteger.valueOf(10_000);

    private final List<Tier> tiers;
    private final Money minimumFee;

    public CommissionPolicy(List<Tier> tiers, Money minimumFee) {
        Objects.requireNonNull(tiers, "tiers");
        this.minimumFee = Objects.requireNonNull(minimumFee, "minimumFee");
        if (tiers.isEmpty()) {
            throw new IllegalArgumentException("At least one commission tier is required");
        }

        List<Tier> sorted = new ArrayList<>(tiers);
        sorted.sort(Comparator.comparingLong(Tier::minimumRollingTurnover));
        if (sorted.get(0).minimumRollingTurnover() != 0) {
            throw new IllegalArgumentException("The first commission tier must start at zero turnover");
        }
        for (int i = 1; i < sorted.size(); i++) {
            Tier previous = sorted.get(i - 1);
            Tier current = sorted.get(i);
            if (previous.minimumRollingTurnover() == current.minimumRollingTurnover()) {
                throw new IllegalArgumentException("Duplicate commission turnover threshold");
            }
            if (current.rateBasisPoints() > previous.rateBasisPoints()) {
                throw new IllegalArgumentException("Commission rate cannot increase with turnover");
            }
        }
        this.tiers = List.copyOf(sorted);
    }

    public int rateBasisPoints(Money rollingTurnover) {
        Objects.requireNonNull(rollingTurnover, "rollingTurnover");
        Tier selected = tiers.get(0);
        for (Tier tier : tiers) {
            if (tier.minimumRollingTurnover() > rollingTurnover.units()) {
                break;
            }
            selected = tier;
        }
        return selected.rateBasisPoints();
    }

    /** Calculates a fee for a positive gross amount using exact integer arithmetic. */
    public Money fee(Money gross, Money rollingTurnover) {
        Objects.requireNonNull(gross, "gross");
        if (gross.isZero()) {
            return Money.ZERO;
        }
        int rate = rateBasisPoints(rollingTurnover);
        BigInteger numerator = BigInteger.valueOf(gross.units())
                .multiply(BigInteger.valueOf(rate));
        BigInteger[] division = numerator.divideAndRemainder(BASIS_POINT_DENOMINATOR);
        BigInteger roundedUp = division[1].signum() == 0
                ? division[0] : division[0].add(BigInteger.ONE);
        BigInteger minimum = BigInteger.valueOf(minimumFee.units());
        BigInteger calculated = roundedUp.max(minimum)
                .min(BigInteger.valueOf(gross.units()));
        return Money.of(calculated.longValueExact());
    }

    public List<Tier> tiers() {
        return tiers;
    }

    public Money minimumFee() {
        return minimumFee;
    }

    public record Tier(long minimumRollingTurnover, int rateBasisPoints) {
        public Tier {
            if (minimumRollingTurnover < 0) {
                throw new IllegalArgumentException("Turnover threshold cannot be negative");
            }
            if (rateBasisPoints < 0 || rateBasisPoints > 10_000) {
                throw new IllegalArgumentException("Commission rate must be between 0% and 100%");
            }
        }
    }
}

package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.money.Money;

import java.util.List;
import java.util.Optional;

/** Player-selected fee tier for direct sales from this enterprise's warehouse. */
public enum EnterpriseSaleTariff {
    ECONOMY("economy", "Эконом", 400),
    STANDARD("standard", "Стандарт", 600),
    PREMIUM("premium", "Премиум", 800);

    private final String id;
    private final String displayName;
    private final int feeBasisPoints;

    EnterpriseSaleTariff(String id, String displayName, int feeBasisPoints) {
        this.id = id;
        this.displayName = displayName;
        this.feeBasisPoints = feeBasisPoints;
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int feeBasisPoints() { return feeBasisPoints; }

    /** Direct-sale tariff is isolated from ordinary player market-sale turnover. */
    public CommissionPolicy commissionPolicy() {
        return new CommissionPolicy(
                List.of(new CommissionPolicy.Tier(0, feeBasisPoints)), Money.of(1));
    }

    public Optional<EnterpriseSaleTariff> byId(String value) {
        return Optional.ofNullable(value).flatMap(id ->
                java.util.Arrays.stream(values()).filter(tariff -> tariff.id.equals(id)).findFirst());
    }

    public static Optional<EnterpriseSaleTariff> fromId(String value) {
        return java.util.Arrays.stream(values())
                .filter(tariff -> tariff.id.equals(value)).findFirst();
    }

    public EnterpriseSaleTariff next() {
        return values()[(ordinal() + 1) % values().length];
    }
}

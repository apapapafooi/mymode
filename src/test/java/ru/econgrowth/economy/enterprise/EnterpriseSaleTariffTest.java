package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnterpriseSaleTariffTest {
    @Test
    void tariffsUseTheirApprovedFeeRates() {
        assertEquals(400, EnterpriseSaleTariff.ECONOMY.commissionPolicy()
                .rateBasisPoints(Money.ZERO));
        assertEquals(600, EnterpriseSaleTariff.STANDARD.commissionPolicy()
                .rateBasisPoints(Money.ZERO));
        assertEquals(800, EnterpriseSaleTariff.PREMIUM.commissionPolicy()
                .rateBasisPoints(Money.ZERO));
    }

    @Test
    void feeCalculationRoundsUpToSmallestCurrencyUnit() {
        assertEquals(Money.of(1), EnterpriseSaleTariff.ECONOMY.commissionPolicy()
                .fee(Money.of(1), Money.ZERO));
        assertEquals(Money.of(600), EnterpriseSaleTariff.STANDARD.commissionPolicy()
                .fee(Money.of(10_000), Money.ZERO));
        assertEquals(Money.of(800), EnterpriseSaleTariff.PREMIUM.commissionPolicy()
                .fee(Money.of(10_000), Money.ZERO));
    }

    @Test
    void tariffCycleIsDeterministic() {
        assertEquals(EnterpriseSaleTariff.STANDARD, EnterpriseSaleTariff.ECONOMY.next());
        assertEquals(EnterpriseSaleTariff.PREMIUM, EnterpriseSaleTariff.STANDARD.next());
        assertEquals(EnterpriseSaleTariff.ECONOMY, EnterpriseSaleTariff.PREMIUM.next());
    }
}

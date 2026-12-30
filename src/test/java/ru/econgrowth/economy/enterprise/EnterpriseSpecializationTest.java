package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseSpecializationTest {
    @Test
    void profilesApplyDistinctOutputAndOperatingCostTradeoffs() {
        assertEquals(17_500, EnterpriseSpecialization.EXPANSION.combineOutputMultiplier(14_000));
        assertEquals(14_000, EnterpriseSpecialization.ECONOMY.combineOutputMultiplier(14_000));
        assertEquals(15_400, EnterpriseSpecialization.QUALITY.combineOutputMultiplier(14_000));

        assertEquals(Money.of(1_300), EnterpriseSpecialization.EXPANSION.applyCycleCost(Money.of(1_000)));
        assertEquals(Money.of(750), EnterpriseSpecialization.ECONOMY.applyCycleCost(Money.of(1_000)));
        assertEquals(Money.of(1_050), EnterpriseSpecialization.QUALITY.applyCycleCost(Money.of(1_000)));
        assertEquals(Money.of(1_000), EnterpriseSpecialization.STANDARD.applyCycleCost(Money.of(1_000)));
    }

    @Test
    void invalidOutputMultiplierIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> EnterpriseSpecialization.EXPANSION.combineOutputMultiplier(9_999));
    }

    @Test
    void identifiersAreStableAndUnknownProfilesAreRejected() {
        for (EnterpriseSpecialization specialization : EnterpriseSpecialization.values()) {
            assertEquals(specialization, EnterpriseSpecialization.fromId(specialization.id()).orElseThrow());
        }
        assertTrue(EnterpriseSpecialization.fromId("unknown").isEmpty());
        assertTrue(EnterpriseSpecialization.fromId(null).isEmpty());
    }
}

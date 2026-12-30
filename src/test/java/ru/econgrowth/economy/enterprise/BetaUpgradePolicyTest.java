package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BetaUpgradePolicyTest {
    @Test
    void farmLevelTwoUsesApprovedMoneyAndResourceCosts() {
        EnterpriseUpgradePlan plan = BetaUpgradePolicy.nextPlan("econgrowth:farm", 2).orElseThrow();

        assertEquals(2, plan.targetLevel());
        assertEquals(7_200, plan.moneyCost().units());
        assertEquals(12_000, plan.outputMultiplierBasisPoints());
        assertEquals(11_100, plan.nextCycleDurationTicks());
        assertEquals(12_000, plan.durationTicks());
        assertEquals(16L, plan.resourceCosts().get("minecraft:oak_log"));
        assertEquals(8L, plan.resourceCosts().get("minecraft:cobblestone"));
    }

    @Test
    void levelThreeIsAvailableButLevelFourIsNotPartOfBeta() {
        EnterpriseUpgradePlan plan = BetaUpgradePolicy.nextPlan("econgrowth:sawmill", 3).orElseThrow();

        assertEquals(3, plan.targetLevel());
        assertEquals(14_000, plan.outputMultiplierBasisPoints());
        assertEquals(16_200, plan.moneyCost().units());
        assertEquals(24L, plan.resourceCosts().get("minecraft:oak_log"));
        assertEquals(16L, plan.resourceCosts().get("minecraft:stone"));
        assertEquals(4L, plan.resourceCosts().get("minecraft:iron_ingot"));

        assertTrue(BetaUpgradePolicy.nextPlan("econgrowth:sawmill", 4).isEmpty());
    }

    @Test
    void expandedProductionBusinessesHaveLevelTwoAndThreePlans() {
        for (String id : java.util.List.of(
                "econgrowth:farm", "econgrowth:sawmill", "econgrowth:bakery",
                "econgrowth:brickworks", "econgrowth:glassworks",
                "econgrowth:charcoal_kiln", "econgrowth:paper_mill",
                "econgrowth:stoneworks", "econgrowth:sugar_refinery",
                "econgrowth:confectionery", "econgrowth:smokehouse",
                "econgrowth:fish_smokehouse", "econgrowth:textile_mill",
                "econgrowth:pottery", "econgrowth:bookbindery",
                "econgrowth:mushroom_kitchen", "econgrowth:gold_smelter")) {
            assertTrue(BetaUpgradePolicy.nextPlan(id, 2).isPresent(), id);
            assertTrue(BetaUpgradePolicy.nextPlan(id, 3).isPresent(), id);
            assertTrue(BetaUpgradePolicy.nextPlan(id, 4).isEmpty(), id);
        }
    }

    @Test
    void onlyShippedBetaEnterprisesCanBeUpgraded() {
        assertTrue(BetaUpgradePolicy.nextPlan("econgrowth:unknown", 2).isEmpty());
        assertTrue(BetaUpgradePolicy.nextPlan("econgrowth:bakery", 1).isEmpty());
    }
}

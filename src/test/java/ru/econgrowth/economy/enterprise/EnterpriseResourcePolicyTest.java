package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseResourcePolicyTest {
    @Test
    void allowsOrdinaryFoodAndMaterials() {
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput("minecraft:wheat"));
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput("minecraft:bread"));
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput("minecraft:iron_ingot"));
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput("minecraft:copper_ingot"));
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput("minecraft:oak_planks"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("some_mod:processed_fiber"));
        assertTrue(EnterpriseResourcePolicy.isAllowedOutput(
                "some_mod:processed_fiber", java.util.Set.of("some_mod:processed_fiber")));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput(
                "some_mod:diamond_generator", java.util.Set.of("some_mod:processed_fiber")));
    }

    @Test
    void blocksRareProgressionAndCombatRewards() {
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:diamond"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:diamond_pickaxe"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:emerald_block"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:ancient_debris"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:netherite_ingot"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:netherite_sword"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:elytra"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:ender_pearl"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:deepslate_diamond_ore"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:deepslate_emerald_ore"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:wither_skeleton_skull"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:echo_shard"));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("minecraft:ominous_trial_key"));
    }

    @Test
    void rejectsMissingIdentifiers() {
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput(null));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput(""));
        assertFalse(EnterpriseResourcePolicy.isAllowedOutput("   "));
    }
}

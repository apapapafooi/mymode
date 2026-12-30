package ru.econgrowth.economy.enterprise;

import java.util.Set;

/**
 * Prevents virtual enterprises from manufacturing progression-skipping goods.
 * The policy is deliberately applied to recipe outputs: enterprises may supply
 * ordinary resources and processed goods, but must not generate rare rewards.
 */
public final class EnterpriseResourcePolicy {
    private static final Set<String> FORBIDDEN_EXACT = Set.of(
            "minecraft:diamond",
            "minecraft:emerald",
            "minecraft:ancient_debris",
            "minecraft:netherite_scrap",
            "minecraft:netherite_ingot",
            "minecraft:netherite_block",
            "minecraft:nether_star",
            "minecraft:elytra",
            "minecraft:totem_of_undying",
            "minecraft:shulker_shell",
            "minecraft:dragon_egg",
            "minecraft:dragon_head",
            "minecraft:ender_pearl",
            "minecraft:ender_eye",
            "minecraft:blaze_rod",
            "minecraft:ghast_tear",
            "minecraft:heart_of_the_sea",
            "minecraft:conduit",
            "minecraft:beacon",
            "minecraft:enchanted_golden_apple",
            "minecraft:trident",
            "minecraft:heavy_core",
            "minecraft:mace",
            "minecraft:deepslate_diamond_ore",
            "minecraft:deepslate_emerald_ore",
            "minecraft:wither_skeleton_skull",
            "minecraft:skeleton_skull",
            "minecraft:creeper_head",
            "minecraft:zombie_head",
            "minecraft:piglin_head",
            "minecraft:player_head",
            "minecraft:disc_fragment_5",
            "minecraft:echo_shard",
            "minecraft:trial_key",
            "minecraft:ominous_trial_key"
    );

    private EnterpriseResourcePolicy() {}

    public static boolean isAllowedOutput(String itemId) {
        if (itemId == null || itemId.isBlank()) return false;
        if (FORBIDDEN_EXACT.contains(itemId)) return false;
        // Third-party items are denied by default. A reviewed content pack must
        // explicitly opt them in through the overload below.
        if (!itemId.startsWith("minecraft:")) return false;

        String path = itemId.substring("minecraft:".length());
        return !path.startsWith("diamond_")
                && !path.startsWith("emerald_")
                && !path.startsWith("netherite_")
                && !path.endsWith("_smithing_template");
    }

    /** Explicit opt-in for modded outputs after deliberate content review. */
    public static boolean isAllowedOutput(String itemId, Set<String> reviewedModdedItems) {
        if (itemId == null || itemId.isBlank()) return false;
        if (itemId.startsWith("minecraft:")) return isAllowedOutput(itemId);
        return reviewedModdedItems != null && reviewedModdedItems.contains(itemId);
    }
}

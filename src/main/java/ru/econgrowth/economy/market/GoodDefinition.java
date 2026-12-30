package ru.econgrowth.economy.market;

import java.util.Objects;

/**
 * Stable definition of a tradable economic good.
 *
 * <p>Identifiers are stored as namespaced strings so the economic core does
 * not depend on Minecraft registry objects or loaded world state.</p>
 */
public record GoodDefinition(String id, String itemId, String translationKey) {
    public GoodDefinition {
        validateIdentifier(id, "good id");
        validateIdentifier(itemId, "item id");
        if (translationKey == null || translationKey.isBlank() || translationKey.length() > 256) {
            throw new IllegalArgumentException("Invalid translation key");
        }
    }

    private static void validateIdentifier(String value, String label) {
        Objects.requireNonNull(value, label);
        if (value.isBlank() || value.length() > 256 || !value.contains(":")) {
            throw new IllegalArgumentException(label + " must be a namespaced identifier");
        }
    }
}

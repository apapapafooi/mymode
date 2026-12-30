package ru.econgrowth.economy.enterprise;

import ru.econgrowth.economy.money.Money;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Server-side resolver for production profiles. Profiles are registered by
 * stable enterprise definition ID; the scheduler never accepts client recipes.
 * The catalog intentionally contains no invented beta recipes or prices.
 */
public final class EnterpriseRecipeCatalog {
    private static final EnterpriseRecipeCatalog GLOBAL = new EnterpriseRecipeCatalog();

    private Map<String, Profile> profiles = new HashMap<>();
    private long revision;

    public static EnterpriseRecipeCatalog global() {
        return GLOBAL;
    }

    public void register(String definitionId, EnterpriseRecipe recipe, Money cycleCost) {
        String id = requireId(definitionId);
        Profile profile = new Profile(recipe, cycleCost);
        if (profiles.putIfAbsent(id, profile) != null) {
            throw new IllegalArgumentException("Duplicate enterprise profile: " + id);
        }
        revision = Math.addExact(revision, 1);
    }

    public void clear() {
        if (!profiles.isEmpty()) {
            profiles.clear();
            revision = Math.addExact(revision, 1);
        }
    }

    /** Atomically replaces all loaded profiles after a datapack reload. */
    public void replaceAll(Map<String, Profile> replacements) {
        Objects.requireNonNull(replacements, "replacements");
        Map<String, Profile> next = new HashMap<>();
        replacements.forEach((id, profile) -> {
            String validId = requireId(id);
            Objects.requireNonNull(profile, "profile");
            if (next.putIfAbsent(validId, profile) != null) {
                throw new IllegalArgumentException("Duplicate enterprise profile: " + validId);
            }
        });
        profiles = next;
        revision = Math.addExact(revision, 1);
    }

    public boolean unregister(String definitionId) {
        boolean removed = profiles.remove(requireId(definitionId)) != null;
        if (removed) revision = Math.addExact(revision, 1);
        return removed;
    }

    public Optional<Profile> find(String definitionId) {
        return Optional.ofNullable(profiles.get(requireId(definitionId)));
    }

    public long revision() {
        return revision;
    }

    private static String requireId(String value) {
        Objects.requireNonNull(value, "definitionId");
        if (value.isBlank() || !value.contains(":") || value.length() > 256) {
            throw new IllegalArgumentException("Definition ID must be namespaced");
        }
        return value;
    }

    public record Profile(EnterpriseRecipe recipe, Money cycleCost) {
        public Profile {
            Objects.requireNonNull(recipe, "recipe");
            Objects.requireNonNull(cycleCost, "cycleCost");
        }
    }
}

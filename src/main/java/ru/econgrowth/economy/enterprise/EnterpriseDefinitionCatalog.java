package ru.econgrowth.economy.enterprise;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Server-side registry of data-pack enterprise definitions. */
public final class EnterpriseDefinitionCatalog {
    private static final EnterpriseDefinitionCatalog GLOBAL = new EnterpriseDefinitionCatalog();
    private Map<String, EnterpriseDefinition> definitions = new LinkedHashMap<>();
    private long revision;

    public static EnterpriseDefinitionCatalog global() {
        return GLOBAL;
    }

    public void clear() {
        if (!definitions.isEmpty()) {
            definitions.clear();
            revision = Math.addExact(revision, 1);
        }
    }

    public void register(EnterpriseDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        if (definitions.putIfAbsent(definition.id(), definition) != null) {
            throw new IllegalArgumentException("Duplicate enterprise definition: " + definition.id());
        }
        revision = Math.addExact(revision, 1);
    }

    /** Atomically replaces the complete datapack snapshot and advances its revision once. */
    public void replaceAll(Collection<EnterpriseDefinition> replacements) {
        Objects.requireNonNull(replacements, "replacements");
        Map<String, EnterpriseDefinition> next = new LinkedHashMap<>();
        for (EnterpriseDefinition definition : replacements) {
            Objects.requireNonNull(definition, "definition");
            if (next.putIfAbsent(definition.id(), definition) != null) {
                throw new IllegalArgumentException("Duplicate enterprise definition: " + definition.id());
            }
        }
        definitions = next;
        revision = Math.addExact(revision, 1);
    }

    public Optional<EnterpriseDefinition> find(String id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public Collection<EnterpriseDefinition> all() {
        return Collections.unmodifiableCollection(definitions.values());
    }

    public long revision() {
        return revision;
    }
}

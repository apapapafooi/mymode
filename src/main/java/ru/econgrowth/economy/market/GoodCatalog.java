package ru.econgrowth.economy.market;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable catalog connecting stable economic good IDs to Minecraft item IDs.
 * Registration is performed during initialization, never in a tick loop.
 */
public final class GoodCatalog {
    private final Map<String, GoodDefinition> byGoodId;
    private final Map<String, GoodDefinition> byItemId;

    private GoodCatalog(Collection<GoodDefinition> definitions) {
        Map<String, GoodDefinition> goods = new LinkedHashMap<>();
        Map<String, GoodDefinition> items = new LinkedHashMap<>();

        for (GoodDefinition definition : definitions) {
            Objects.requireNonNull(definition, "definition");
            if (goods.putIfAbsent(definition.id(), definition) != null) {
                throw new IllegalArgumentException("Duplicate good id: " + definition.id());
            }
            if (items.putIfAbsent(definition.itemId(), definition) != null) {
                throw new IllegalArgumentException("Minecraft item is already mapped: " + definition.itemId());
            }
        }

        this.byGoodId = Collections.unmodifiableMap(goods);
        this.byItemId = Collections.unmodifiableMap(items);
    }

    public static GoodCatalog of(Collection<GoodDefinition> definitions) {
        Objects.requireNonNull(definitions, "definitions");
        return new GoodCatalog(definitions);
    }

    public Optional<GoodDefinition> findGood(String goodId) {
        return Optional.ofNullable(byGoodId.get(goodId));
    }

    public Optional<GoodDefinition> findByItem(String itemId) {
        return Optional.ofNullable(byItemId.get(itemId));
    }

    public Collection<GoodDefinition> all() {
        return byGoodId.values();
    }

    public int size() {
        return byGoodId.size();
    }
}

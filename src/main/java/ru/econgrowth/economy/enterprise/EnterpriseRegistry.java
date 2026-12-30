package ru.econgrowth.economy.enterprise;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * World-scoped index of virtual enterprises. Ownership checks are performed
 * here so UI and networking adapters do not need to trust client-supplied IDs.
 * All access is intended to remain on the Minecraft server thread.
 */
public final class EnterpriseRegistry {
    private final Map<UUID, EnterpriseState> enterprises = new HashMap<>();

    public void add(EnterpriseState enterprise) {
        Objects.requireNonNull(enterprise, "enterprise");
        if (enterprises.putIfAbsent(enterprise.id(), enterprise) != null) {
            throw new IllegalArgumentException("Duplicate enterprise id: " + enterprise.id());
        }
    }

    public Optional<EnterpriseState> find(UUID enterpriseId) {
        return Optional.ofNullable(enterprises.get(Objects.requireNonNull(enterpriseId, "enterpriseId")));
    }

    /** Returns an enterprise only when it belongs to the requesting player. */
    public Optional<EnterpriseState> findOwned(UUID ownerId, UUID enterpriseId) {
        Objects.requireNonNull(ownerId, "ownerId");
        return find(enterpriseId).filter(enterprise -> enterprise.ownerId().equals(ownerId));
    }

    public boolean removeOwned(UUID ownerId, UUID enterpriseId) {
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(enterpriseId, "enterpriseId");
        EnterpriseState existing = enterprises.get(enterpriseId);
        if (existing == null || !existing.ownerId().equals(ownerId)) {
            return false;
        }
        enterprises.remove(enterpriseId);
        return true;
    }

    /** Stable owner-filtered view for UI snapshots; no internal map is exposed. */
    public List<EnterpriseState.Snapshot> snapshotsForOwner(UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId");
        return enterprises.values().stream()
                .filter(enterprise -> enterprise.ownerId().equals(ownerId))
                .map(EnterpriseState::snapshot)
                .sorted(Comparator.comparing(snapshot -> snapshot.id().toString()))
                .toList();
    }

    public List<EnterpriseState.Snapshot> snapshot() {
        return enterprises.values().stream()
                .map(EnterpriseState::snapshot)
                .sorted(Comparator.comparing(snapshot -> snapshot.id().toString()))
                .toList();
    }

    public int size() {
        return enterprises.size();
    }

    public static EnterpriseRegistry fromSnapshot(List<EnterpriseState.Snapshot> snapshots) {
        Objects.requireNonNull(snapshots, "snapshots");
        EnterpriseRegistry registry = new EnterpriseRegistry();
        for (EnterpriseState.Snapshot snapshot : snapshots) {
            registry.add(EnterpriseState.fromSnapshot(snapshot));
        }
        return registry;
    }
}

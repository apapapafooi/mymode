package ru.econgrowth.economy.enterprise;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EnterpriseRegistryTest {
    private static EnterpriseState enterprise(UUID id, UUID owner) {
        return new EnterpriseState(id, owner, "econgrowth:small_farm", 1, 200, 10_000, 0);
    }

    @Test
    void enforcesOwnerScopeForLookupAndRemoval() {
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        UUID enterpriseId = UUID.randomUUID();
        EnterpriseRegistry registry = new EnterpriseRegistry();
        registry.add(enterprise(enterpriseId, owner));

        assertTrue(registry.findOwned(owner, enterpriseId).isPresent());
        assertTrue(registry.findOwned(stranger, enterpriseId).isEmpty());
        assertFalse(registry.removeOwned(stranger, enterpriseId));
        assertEquals(1, registry.size());
        assertTrue(registry.removeOwned(owner, enterpriseId));
        assertTrue(registry.find(enterpriseId).isEmpty());
    }

    @Test
    void returnsStableImmutableOwnerSnapshots() {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        EnterpriseRegistry registry = new EnterpriseRegistry();
        registry.add(enterprise(UUID.fromString("00000000-0000-0000-0000-000000000002"), owner));
        registry.add(enterprise(UUID.fromString("00000000-0000-0000-0000-000000000001"), owner));
        registry.add(enterprise(UUID.randomUUID(), other));

        List<EnterpriseState.Snapshot> snapshots = registry.snapshotsForOwner(owner);
        assertEquals(2, snapshots.size());
        assertEquals("00000000-0000-0000-0000-000000000001",
                snapshots.get(0).id().toString());
        assertThrows(UnsupportedOperationException.class, snapshots::clear);
    }

    @Test
    void rejectsDuplicateIdsAndRoundTripsSnapshots() {
        UUID owner = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        EnterpriseRegistry registry = new EnterpriseRegistry();
        registry.add(enterprise(id, owner));
        assertThrows(IllegalArgumentException.class, () -> registry.add(enterprise(id, owner)));

        EnterpriseRegistry restored = EnterpriseRegistry.fromSnapshot(registry.snapshot());
        assertEquals(1, restored.size());
        assertEquals(owner, restored.find(id).orElseThrow().ownerId());
        assertThrows(IllegalArgumentException.class,
                () -> EnterpriseRegistry.fromSnapshot(List.of(
                        enterprise(id, owner).snapshot(), enterprise(id, owner).snapshot())));
    }
}

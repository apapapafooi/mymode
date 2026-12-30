package ru.econgrowth.persistence;

import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.ledger.AccountId;
import ru.econgrowth.economy.money.Money;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateStarterGrantMigrationTest {
    @Test
    void legacyPlayerAccountsAreMarkedAsAlreadyGranted() {
        UUID existingPlayer = UUID.fromString("00000000-0000-0000-0000-000000000123");
        Map<AccountId, Money> balances = Map.of(
                new AccountId("player:" + existingPlayer), Money.of(4_200),
                new AccountId("system:market"), Money.of(10_000));
        Set<UUID> granted = new HashSet<>();

        EconomyState.migrateLegacyStarterGrants(balances, granted);

        assertEquals(Set.of(existingPlayer), granted);
    }

    @Test
    void migrationPreservesExistingGrantRecordsAndDoesNotInventPlayers() {
        UUID existingPlayer = UUID.fromString("00000000-0000-0000-0000-000000000456");
        UUID alreadyRecorded = UUID.fromString("00000000-0000-0000-0000-000000000789");
        Map<AccountId, Money> balances = Map.of(
                new AccountId("player:" + existingPlayer), Money.of(0));
        Set<UUID> granted = new HashSet<>(Set.of(alreadyRecorded));

        EconomyState.migrateLegacyStarterGrants(balances, granted);

        assertEquals(Set.of(existingPlayer, alreadyRecorded), granted);
    }

    @Test
    void malformedLegacyPlayerAccountFailsClosed() {
        Map<AccountId, Money> balances = new HashMap<>();
        balances.put(new AccountId("player:not-a-uuid"), Money.of(100));

        assertThrows(IllegalStateException.class,
                () -> EconomyState.migrateLegacyStarterGrants(balances, new HashSet<>()));
    }
}

package ru.econgrowth.persistence;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import org.junit.jupiter.api.Test;
import ru.econgrowth.economy.money.Money;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyStateLegacySaveLoadTest {
    @Test
    void versionFiveSaveMigratesFundedAndZeroBalanceAccountsWithoutDuplication() {
        UUID fundedPlayer = UUID.fromString("00000000-0000-0000-0000-000000000101");
        UUID zeroBalancePlayer = UUID.fromString("00000000-0000-0000-0000-000000000102");
        NbtCompound legacySave = legacyVersionFiveSave(
                fundedPlayer, 4_200L, zeroBalancePlayer, 0L);

        EconomyState loaded = EconomyState.fromNbt(legacySave, null);

        assertEquals(Money.of(4_200), loaded.balanceOfPlayer(fundedPlayer));
        assertEquals(Money.ZERO, loaded.balanceOfPlayer(zeroBalancePlayer));
        assertFalse(loaded.ensurePlayerAccount(fundedPlayer),
                "A funded legacy account must not receive a duplicate starter grant");
        assertEquals(Money.of(4_200), loaded.balanceOfPlayer(fundedPlayer));

        assertTrue(loaded.ensurePlayerAccount(zeroBalancePlayer),
                "A zero-balance legacy account remains eligible for the first-beta grant");
        assertEquals(Money.of(EconomyState.STARTER_GRANT_UNITS),
                loaded.balanceOfPlayer(zeroBalancePlayer));
        assertFalse(loaded.ensurePlayerAccount(zeroBalancePlayer),
                "The migrated starter grant must be issued only once");
    }

    private static NbtCompound legacyVersionFiveSave(
            UUID firstPlayer, long firstBalance, UUID secondPlayer, long secondBalance) {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("data_version", 5);

        NbtList accounts = new NbtList();
        accounts.add(account(firstPlayer, firstBalance));
        accounts.add(account(secondPlayer, secondBalance));
        nbt.put("accounts", accounts);

        nbt.putLong("turnover_current_day", 0);
        nbt.putLong("turnover_window_days", 30);
        nbt.put("turnover", new NbtList());
        nbt.put("enterprises", new NbtList());
        nbt.putBoolean("market_price_book_present", false);
        nbt.putBoolean("market_period_present", false);
        return nbt;
    }

    private static NbtCompound account(UUID playerId, long balance) {
        NbtCompound account = new NbtCompound();
        account.putString("id", "player:" + playerId);
        account.putLong("balance", balance);
        return account;
    }
}

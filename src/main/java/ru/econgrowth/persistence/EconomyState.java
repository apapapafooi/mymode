package ru.econgrowth.persistence;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.PersistentState;
import ru.econgrowth.economy.ledger.AccountId;
import ru.econgrowth.economy.ledger.Ledger;
import ru.econgrowth.economy.ledger.TransferResult;
import ru.econgrowth.economy.money.Money;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World-persistent account balances.
 *
 * New player accounts start at zero. This deliberately does not define or
 * implement a money-issuance policy; that remains a gameplay decision.
 */
public final class EconomyState extends PersistentState {
    private static final int DATA_VERSION = 1;
    private static final String STORAGE_ID = "econgrowth_economy";
    private static final Type<EconomyState> TYPE =
            new Type<>(EconomyState::new, EconomyState::fromNbt, DataFixTypes.LEVEL);

    private Ledger ledger = new Ledger();

    public static EconomyState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STORAGE_ID);
    }

    public boolean ensurePlayerAccount(ServerPlayerEntity player) {
        return ensurePlayerAccount(player.getUuid());
    }

    /** Creates a zero-balance player account if it does not exist. */
    public boolean ensurePlayerAccount(UUID playerId) {
        AccountId id = accountId(playerId);
        if (ledger.hasAccount(id)) {
            return false;
        }
        ledger.createAccount(id, Money.ZERO);
        markDirty();
        return true;
    }

    public Money balanceOfPlayer(UUID playerId) {
        AccountId id = accountId(playerId);
        if (!ledger.hasAccount(id)) {
            return Money.ZERO;
        }
        return ledger.balanceOf(id);
    }

    /**
     * Transfers funds between two player-owned accounts.
     * Account IDs are derived here from UUIDs so callers cannot select system accounts.
     * Both accounts must already exist; the caller must authenticate the sender.
     */
    public TransferResult transferBetweenPlayers(UUID senderId, UUID recipientId, Money amount) {
        if (senderId.equals(recipientId)) {
            throw new IllegalArgumentException("A player cannot transfer money to themselves");
        }
        AccountId sender = accountId(senderId);
        AccountId recipient = accountId(recipientId);
        if (!ledger.hasAccount(sender) || !ledger.hasAccount(recipient)) {
            return TransferResult.failed(
                    TransferResult.Status.ACCOUNT_NOT_FOUND, sender, recipient, amount);
        }

        TransferResult result = ledger.transfer(sender, recipient, amount);
        if (result.succeeded()) {
            markDirty();
        }
        return result;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putInt("data_version", DATA_VERSION);
        NbtList accounts = new NbtList();
        for (Map.Entry<AccountId, Money> entry : ledger.snapshotBalances().entrySet()) {
            NbtCompound account = new NbtCompound();
            account.putString("id", entry.getKey().value());
            account.putLong("balance", entry.getValue().units());
            accounts.add(account);
        }
        nbt.put("accounts", accounts);
        return nbt;
    }

    private static EconomyState fromNbt(
            NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        int version = nbt.getInt("data_version");
        if (version != DATA_VERSION) {
            throw new IllegalStateException("Unsupported EconGrowth data version: " + version);
        }

        EconomyState state = new EconomyState();
        NbtList accounts = nbt.getList("accounts", NbtElement.COMPOUND_TYPE);
        Map<AccountId, Money> balances = new HashMap<>();
        for (int i = 0; i < accounts.size(); i++) {
            NbtCompound account = accounts.getCompound(i);
            AccountId id = new AccountId(account.getString("id"));
            long units = account.getLong("balance");
            if (units < 0) {
                throw new IllegalStateException("Negative persisted balance for " + id.value());
            }
            if (balances.putIfAbsent(id, Money.of(units)) != null) {
                throw new IllegalStateException("Duplicate persisted account: " + id.value());
            }
        }
        state.ledger = Ledger.fromSnapshot(balances);
        return state;
    }

    private static AccountId accountId(UUID playerId) {
        return new AccountId("player:" + playerId);
    }
}

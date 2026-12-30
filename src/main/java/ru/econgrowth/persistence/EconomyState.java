package ru.econgrowth.persistence;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.PersistentState;
import ru.econgrowth.economy.commission.RollingTurnover;
import ru.econgrowth.economy.ledger.AccountId;
import ru.econgrowth.economy.ledger.Ledger;
import ru.econgrowth.economy.ledger.TransferResult;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.economy.market.MarketPeriod;
import ru.econgrowth.economy.market.MarketTradeService;
import ru.econgrowth.economy.commission.CommissionPolicy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World-persistent account balances and successful transaction turnover.
 *
 * New player accounts start at zero. This deliberately does not define or
 * implement a money-issuance policy; that remains a gameplay decision.
 */
public final class EconomyState extends PersistentState {
    private static final int DATA_VERSION = 2;
    private static final String STORAGE_ID = "econgrowth_economy";
    private static final Type<EconomyState> TYPE =
            new Type<>(EconomyState::new, EconomyState::fromNbt, DataFixTypes.LEVEL);

    private Ledger ledger = new Ledger();
    private RollingTurnover turnover = new RollingTurnover(0);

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

    /** Advances the shared in-world accounting clock and persists expired-bucket cleanup. */
    public void advanceTurnoverDay(long inGameDay) {
        long previousDay = turnover.currentDay();
        turnover.advanceTo(inGameDay);
        if (turnover.currentDay() != previousDay) {
            markDirty();
        }
    }

    /**
     * Records turnover after a successful transaction has committed.
     * Failed, cancelled or rejected operations must never call this method.
     */
    public void recordSuccessfulTurnover(
            RollingTurnover.Category category, long inGameDay, Money grossValue) {
        turnover.recordSuccessful(category, inGameDay, grossValue);
        markDirty();
    }

    /**
     * Executes a manual player sale against the shared market.
     * The account UUID is server-derived; clients never choose ledger IDs.
     */
    public MarketTradeService.SaleResult sellPlayerGoodsToMarket(
            UUID playerId,
            MarketPeriod marketPeriod,
            String goodId,
            long quantity,
            Money unitPrice,
            CommissionPolicy commissionPolicy,
            long inGameDay) {
        MarketTradeService.SaleResult result = MarketTradeService.sellPlayerGoods(
                ledger, turnover, accountId(playerId), marketPeriod, goodId,
                quantity, unitPrice, commissionPolicy, inGameDay);
        if (result.accepted()) {
            markDirty();
        }
        return result;
    }

    public Money turnoverOf(RollingTurnover.Category category) {
        return turnover.turnover(category);
    }

    public long turnoverDay() {
        return turnover.currentDay();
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

        RollingTurnover.Snapshot snapshot = turnover.snapshot();
        nbt.putLong("turnover_current_day", snapshot.currentDay());
        nbt.putLong("turnover_window_days", snapshot.windowDays());
        NbtList turnoverEntries = new NbtList();
        snapshot.dailyTurnover().forEach((category, dailyValues) ->
                dailyValues.forEach((day, value) -> {
                    NbtCompound entry = new NbtCompound();
                    entry.putString("category", category.name());
                    entry.putLong("day", day);
                    entry.putLong("value", value.units());
                    turnoverEntries.add(entry);
                }));
        nbt.put("turnover", turnoverEntries);
        return nbt;
    }

    private static EconomyState fromNbt(
            NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        int version = nbt.getInt("data_version");
        if (version != 1 && version != DATA_VERSION) {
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

        if (version >= 2) {
            long currentDay = nbt.getLong("turnover_current_day");
            long windowDays = nbt.getLong("turnover_window_days");
            if (currentDay < 0 || windowDays <= 0) {
                throw new IllegalStateException("Invalid persisted turnover clock");
            }
            NbtList entries = nbt.getList("turnover", NbtElement.COMPOUND_TYPE);
            Map<RollingTurnover.Category, Map<Long, Money>> daily = new java.util.EnumMap<>(
                    RollingTurnover.Category.class);
            for (int i = 0; i < entries.size(); i++) {
                NbtCompound entry = entries.getCompound(i);
                final RollingTurnover.Category category;
                try {
                    category = RollingTurnover.Category.valueOf(entry.getString("category"));
                } catch (IllegalArgumentException exception) {
                    throw new IllegalStateException("Unknown persisted turnover category", exception);
                }
                long day = entry.getLong("day");
                long value = entry.getLong("value");
                if (value <= 0) {
                    throw new IllegalStateException("Persisted turnover value must be positive");
                }
                Money previous = daily.computeIfAbsent(category, ignored -> new HashMap<>())
                        .putIfAbsent(day, Money.of(value));
                if (previous != null) {
                    throw new IllegalStateException("Duplicate persisted turnover bucket");
                }
            }
            try {
                state.turnover = RollingTurnover.fromSnapshot(
                        new RollingTurnover.Snapshot(currentDay, windowDays, daily));
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid persisted turnover data", exception);
            }
        }
        return state;
    }

    private static AccountId accountId(UUID playerId) {
        return new AccountId("player:" + playerId);
    }
}

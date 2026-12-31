package ru.econgrowth.persistence;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.entity.player.PlayerInventory;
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
import ru.econgrowth.economy.market.MarketPriceBook;
import ru.econgrowth.economy.market.MarketSignals;
import ru.econgrowth.economy.market.MarketPriceUpdater;
import ru.econgrowth.economy.market.MarketQuote;
import ru.econgrowth.economy.market.GoodCatalog;
import ru.econgrowth.economy.market.GoodDefinition;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.enterprise.EnterpriseRegistry;
import ru.econgrowth.economy.enterprise.EnterpriseState;
import ru.econgrowth.economy.enterprise.EnterpriseUpgradePlan;
import ru.econgrowth.economy.enterprise.EnterpriseWarehouse;
import ru.econgrowth.economy.enterprise.EnterpriseRecipe;
import ru.econgrowth.economy.enterprise.EnterpriseRecipeCatalog;
import ru.econgrowth.economy.enterprise.EnterpriseAutoSaleSettings;
import ru.econgrowth.economy.enterprise.EnterpriseBusinessStats;
import ru.econgrowth.economy.enterprise.EnterpriseProductionService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * World-persistent account balances and successful transaction turnover.
 *
 * New player accounts receive one persisted first-beta starter grant.
 */
public final class EconomyState extends PersistentState {
    private static final Logger LOGGER = LoggerFactory.getLogger("EconGrowth/EconomyState");
    private static final int DATA_VERSION = 22;
    /** First-beta onboarding grant in the smallest currency unit. Granted once per player per world. */
    public static final long STARTER_GRANT_UNITS = 7_500L;
    private static final String STORAGE_ID = "econgrowth_economy";
    private static final Type<EconomyState> TYPE =
            new Type<>(EconomyState::new, EconomyState::fromNbt, DataFixTypes.LEVEL);

    private Ledger ledger = new Ledger();
    private RollingTurnover turnover = new RollingTurnover(0);
    private MarketPeriod marketPeriod;
    private MarketPriceBook.Snapshot marketPriceSnapshot;
    private MarketSignals marketSignals = new MarketSignals(1_000_000_000L);
    private EnterpriseRegistry enterprises = new EnterpriseRegistry();
    private final Map<UUID, EnterpriseWarehouse> enterpriseWarehouses = new HashMap<>();
    private final Map<UUID, ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings> procurementSettings = new HashMap<>();
    private final Map<UUID, EnterpriseAutoSaleSettings> autoSaleSettings = new HashMap<>();
    private final Map<UUID, ru.econgrowth.economy.enterprise.EnterpriseSaleTariff> enterpriseSaleTariffs = new HashMap<>();
    private final Map<UUID, EnterpriseBusinessStats> enterpriseBusinessStats = new HashMap<>();
    private final Map<UUID, ru.econgrowth.economy.enterprise.EnterpriseSpecialization> enterpriseSpecializations = new HashMap<>();
    private final Map<UUID, Long> completedMarketContractDays = new HashMap<>();
    private final Map<UUID, ru.econgrowth.economy.market.MarketReputation> marketReputations = new HashMap<>();
    private static final int MAX_PROCUREMENT_EVENTS = 128;
    private final java.util.ArrayDeque<ProcurementEvent> procurementEvents = new java.util.ArrayDeque<>();
    private final Map<UUID, Long> procurementNextAllowedTick = new HashMap<>();
    private final Set<UUID> starterGrantsIssued = new HashSet<>();
    private long enterpriseScheduleRevision;
    private long marketPeriodIndex = -1;

    public static EconomyState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STORAGE_ID);
    }

    public boolean ensurePlayerAccount(ServerPlayerEntity player) {
        return ensurePlayerAccount(player.getUuid());
    }

    /**
     * Ensures the account exists and issues the first-beta onboarding grant exactly once.
     * The grant is persisted per player, so reconnecting or restarting cannot duplicate it.
     * Existing zero-balance accounts from earlier development builds receive the grant once.
     */
    public boolean ensurePlayerAccount(UUID playerId) {
        AccountId id = accountId(playerId);
        if (!ledger.hasAccount(id)) {
            ledger.createAccount(id, Money.ZERO);
        }
        if (!starterGrantsIssued.add(playerId)) {
            return false;
        }
        ledger.credit(id, Money.of(STARTER_GRANT_UNITS));
        markDirty();
        return true;
    }

    /**
     * Charges a player's personal account for a server-authorized enterprise
     * operation. No credit or negative balance is permitted.
     */
    public boolean chargePlayer(UUID playerId, Money amount) {
        AccountId id = accountId(playerId);
        if (!ledger.hasAccount(id)) {
            return false;
        }
        boolean charged = ledger.debit(id, amount);
        if (charged && !amount.isZero()) {
            markDirty();
        }
        return charged;
    }

    public Money balanceOfPlayer(UUID playerId) {
        AccountId id = accountId(playerId);
        if (!ledger.hasAccount(id)) {
            return Money.ZERO;
        }
        return ledger.balanceOf(id);
    }

    /** Current deterministic daily delivery contract for this player. */
    public java.util.Optional<ru.econgrowth.economy.market.MarketContract> dailyMarketContract(
            UUID playerId, long inGameDay) {
        if (playerId == null || inGameDay < 0 || marketPriceSnapshot == null) return java.util.Optional.empty();
        try {
            var contract = ru.econgrowth.economy.market.MarketContract.generate(
                    playerId, inGameDay, marketPriceSnapshot);
            return java.util.Optional.of(contract.withReward(
                    marketReputation(playerId).applyRewardBonus(contract.reward())));
        } catch (IllegalStateException | ArithmeticException exception) {
            return java.util.Optional.empty();
        }
    }

    public ru.econgrowth.economy.market.MarketReputation marketReputation(UUID playerId) {
        if (playerId == null) return ru.econgrowth.economy.market.MarketReputation.NEWCOMER;
        return marketReputations.getOrDefault(
                playerId, ru.econgrowth.economy.market.MarketReputation.NEWCOMER);
    }

    void recordMarketContractCompletion(UUID playerId, long day) {
        var current = marketReputation(playerId);
        var updated = current.recordCompletion(day);
        if (updated != current) {
            marketReputations.put(playerId, updated);
            markDirty();
        }
    }

    public boolean hasCompletedDailyMarketContract(UUID playerId, long inGameDay) {
        return completedMarketContractDays.getOrDefault(playerId, -1L) == inGameDay;
    }

    /**
     * Delivers the complete daily order from the main inventory and credits its
     * fixed reward. Inventory, balance and completion marker commit on the server thread.
     */
    public MarketContractResult fulfillDailyMarketContract(
            UUID playerId, PlayerInventory inventory, long inGameDay) {
        java.util.Objects.requireNonNull(playerId, "playerId");
        java.util.Objects.requireNonNull(inventory, "inventory");
        if (inGameDay < 0 || marketPriceSnapshot == null) return MarketContractResult.UNAVAILABLE;
        if (hasCompletedDailyMarketContract(playerId, inGameDay)) return MarketContractResult.ALREADY_COMPLETED;
        var contract = dailyMarketContract(playerId, inGameDay).orElse(null);
        if (contract == null) return MarketContractResult.UNAVAILABLE;
        var itemId = Identifier.tryParse(contract.itemId());
        var item = itemId == null ? null : Registries.ITEM.getOrEmpty(itemId).orElse(null);
        if (item == null) return MarketContractResult.UNAVAILABLE;
        AccountId account = accountId(playerId);
        if (!ledger.hasAccount(account)) return MarketContractResult.ACCOUNT_NOT_READY;
        try {
            ledger.balanceOf(account).plus(contract.reward());
        } catch (ArithmeticException exception) {
            return MarketContractResult.REWARD_OVERFLOW;
        }
        long available = 0;
        for (ItemStack stack : inventory.main) {
            if (!stack.isEmpty() && stack.isOf(item)) available += stack.getCount();
        }
        if (available < contract.quantity()) return MarketContractResult.INSUFFICIENT_ITEMS;

        List<ItemStack> before = new java.util.ArrayList<>(inventory.main.size());
        for (ItemStack stack : inventory.main) before.add(stack.copy());
        long remaining = contract.quantity();
        for (int slot = 0; slot < inventory.main.size() && remaining > 0; slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (stack.isEmpty() || !stack.isOf(item)) continue;
            int take = (int) Math.min(remaining, stack.getCount());
            ItemStack removed = inventory.removeStack(slot, take);
            if (removed.getCount() != take || !removed.isOf(item)) {
                for (int restore = 0; restore < before.size(); restore++) {
                    inventory.setStack(restore, before.get(restore).copy());
                }
                inventory.markDirty();
                return MarketContractResult.INVENTORY_CHANGED;
            }
            remaining -= take;
        }
        try {
            ledger.credit(account, contract.reward());
        } catch (ArithmeticException exception) {
            for (int restore = 0; restore < before.size(); restore++) {
                inventory.setStack(restore, before.get(restore).copy());
            }
            inventory.markDirty();
            return MarketContractResult.REWARD_OVERFLOW;
        }
        completedMarketContractDays.put(playerId, inGameDay);
        recordMarketContractCompletion(playerId, inGameDay);
        marketSignals.recordDemand(contract.goodId(), contract.quantity());
        inventory.markDirty();
        markDirty();
        return MarketContractResult.COMPLETED;
    }

    public enum MarketContractResult {
        COMPLETED, ALREADY_COMPLETED, UNAVAILABLE, ACCOUNT_NOT_READY,
        INSUFFICIENT_ITEMS, INVENTORY_CHANGED, REWARD_OVERFLOW
    }

    /** Rolling turnover used by the enterprise direct-sale preview. */
    public Money enterpriseDirectSaleTurnover() {
        return turnover.turnover(RollingTurnover.Category.ENTERPRISE_DIRECT_SALE);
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
            recordMarketSupply(goodId, quantity);
            markDirty();
        }
        return result;
    }

    /**
     * Buys real catalog goods from the abstract global market. Stock is drawn
     * from the persisted aggregate supply window; money, stock and inventory
     * are committed together on the logical server thread.
     */
    public MarketPurchaseResult purchasePlayerGoods(
            UUID playerId, String goodId, long quantity, Money unitPrice,
            ItemStack prototype, PlayerInventory inventory) {
        java.util.Objects.requireNonNull(playerId, "playerId");
        java.util.Objects.requireNonNull(unitPrice, "unitPrice");
        java.util.Objects.requireNonNull(prototype, "prototype");
        java.util.Objects.requireNonNull(inventory, "inventory");
        if (goodId == null || goodId.isBlank() || !goodId.contains(":")
                || quantity <= 0 || quantity > 1_000_000L
                || unitPrice.units() <= 0 || prototype.isEmpty()) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INVALID_REQUEST, Money.ZERO);
        }
        var good = ru.econgrowth.economy.market.CoreGoodCatalog.catalog().findGood(goodId);
        if (good.isEmpty() || !good.get().itemId().equals(
                Registries.ITEM.getId(prototype.getItem()).toString())) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INVALID_GOOD, Money.ZERO);
        }

        long capacity = 0;
        for (ItemStack existing : inventory.main) {
            if (existing.isEmpty()) {
                capacity = Math.min(Long.MAX_VALUE, capacity + prototype.getMaxCount());
            } else if (ItemStack.areItemsAndComponentsEqual(existing, prototype)) {
                capacity = Math.min(Long.MAX_VALUE,
                        capacity + existing.getMaxCount() - existing.getCount());
            }
        }
        if (capacity < quantity) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INVENTORY_FULL, Money.ZERO);
        }

        AccountId account = accountId(playerId);
        if (!ledger.hasAccount(account)) {
            return new MarketPurchaseResult(MarketPurchaseStatus.ACCOUNT_NOT_READY, Money.ZERO);
        }
        final Money total;
        try {
            total = unitPrice.multipliedBy(quantity);
        } catch (ArithmeticException exception) {
            return new MarketPurchaseResult(MarketPurchaseStatus.AMOUNT_OVERFLOW, Money.ZERO);
        }
        if (ledger.balanceOf(account).compareTo(total) < 0) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INSUFFICIENT_FUNDS, Money.ZERO);
        }
        if (marketSignals.availableSupply(goodId) < quantity) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INSUFFICIENT_STOCK, Money.ZERO);
        }
        if (!ledger.debit(account, total)) {
            return new MarketPurchaseResult(MarketPurchaseStatus.INSUFFICIENT_FUNDS, Money.ZERO);
        }
        if (!marketSignals.purchaseFromMarket(goodId, quantity)) {
            ledger.credit(account, total);
            return new MarketPurchaseResult(MarketPurchaseStatus.INSUFFICIENT_STOCK, Money.ZERO);
        }

        // Preserve the exact inventory slots before insertion. PlayerInventory may
        // merge into existing stacks, so removing "matching items" is not a safe
        // rollback: it could consume items the player owned before this purchase.
        List<ItemStack> inventoryBefore = new java.util.ArrayList<>(inventory.main.size());
        for (ItemStack stack : inventory.main) inventoryBefore.add(stack.copy());
        try {
            int remaining = Math.toIntExact(quantity);
            while (remaining > 0) {
                int batch = Math.min(prototype.getMaxCount(), remaining);
                int inventoryCountBefore = countPlayerItems(inventory, prototype);
                ItemStack offered = prototype.copyWithCount(batch);
                inventory.insertStack(offered);
                int accepted = countPlayerItems(inventory, prototype) - inventoryCountBefore;
                // PlayerInventory may consume the offered stack without storing it
                // in creative mode. Commit only when the actual inventory delta
                // equals this batch; otherwise roll back money, stock and slots.
                if (!offered.isEmpty() || accepted != batch) {
                    restoreInventory(inventory, inventoryBefore);
                    marketSignals.rollbackMarketPurchase(goodId, quantity);
                    ledger.credit(account, total);
                    return new MarketPurchaseResult(MarketPurchaseStatus.INVENTORY_FULL, Money.ZERO);
                }
                remaining -= batch;
            }
        } catch (RuntimeException exception) {
            restoreInventory(inventory, inventoryBefore);
            marketSignals.rollbackMarketPurchase(goodId, quantity);
            ledger.credit(account, total);
            throw exception;
        }
        inventory.markDirty();
        markDirty();
        return new MarketPurchaseResult(MarketPurchaseStatus.PURCHASED, total);
    }

    /**
     * Buys real market goods directly into an owned enterprise warehouse.
     * Price, stock, ownership and capacity are checked on the server thread;
     * account, market supply and warehouse slots roll back together on failure.
     */
    public EnterpriseMarketPurchaseResult purchaseEnterpriseGoods(
            UUID ownerId, UUID enterpriseId, String goodId, long quantity,
            Money unitPrice, ItemStack prototype) {
        return purchaseEnterpriseGoods(ownerId, enterpriseId, goodId, quantity,
                unitPrice, prototype, null, 0L);
    }

    /** Automatic procurement overload: charges its own commission category atomically. */
    private EnterpriseMarketPurchaseResult purchaseEnterpriseGoods(
            UUID ownerId, UUID enterpriseId, String goodId, long quantity,
            Money unitPrice, ItemStack prototype, CommissionPolicy commissionPolicy, long inGameDay) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(enterpriseId, "enterpriseId");
        java.util.Objects.requireNonNull(unitPrice, "unitPrice");
        java.util.Objects.requireNonNull(prototype, "prototype");
        if (goodId == null || goodId.isBlank() || !goodId.contains(":")
                || quantity <= 0 || quantity > Integer.MAX_VALUE
                || unitPrice.units() <= 0 || prototype.isEmpty()) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INVALID_REQUEST, Money.ZERO);
        }
        var good = ru.econgrowth.economy.market.CoreGoodCatalog.catalog().findGood(goodId);
        if (good.isEmpty() || !good.get().itemId().equals(
                Registries.ITEM.getId(prototype.getItem()).toString())) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INVALID_GOOD, Money.ZERO);
        }
        var found = enterpriseWarehouse(ownerId, enterpriseId);
        if (found.isEmpty()) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.ENTERPRISE_NOT_FOUND, Money.ZERO);
        }
        EnterpriseWarehouse warehouse = found.get();
        if (warehouse.insertableCount(prototype) < quantity) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.WAREHOUSE_FULL, Money.ZERO);
        }
        AccountId account = accountId(ownerId);
        if (!ledger.hasAccount(account)) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.ACCOUNT_NOT_READY, Money.ZERO);
        }
        final Money gross;
        final Money commission;
        final Money total;
        try {
            gross = unitPrice.multipliedBy(quantity);
            commission = commissionPolicy == null ? Money.ZERO : commissionPolicy.fee(
                    gross, turnover.turnover(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
            total = gross.plus(commission);
            if (commissionPolicy != null) {
                turnover.validateRecord(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE,
                        inGameDay, gross);
            }
        } catch (ArithmeticException exception) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.AMOUNT_OVERFLOW, Money.ZERO);
        } catch (IllegalArgumentException exception) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INVALID_REQUEST, Money.ZERO);
        }
        if (ledger.balanceOf(account).compareTo(total) < 0) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INSUFFICIENT_FUNDS, Money.ZERO);
        }
        if (marketSignals.availableSupply(goodId) < quantity) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INSUFFICIENT_STOCK, Money.ZERO);
        }

        java.util.List<ItemStack> warehouseBefore = warehouse.snapshot();
        if (!ledger.debit(account, total)) {
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INSUFFICIENT_FUNDS, Money.ZERO);
        }
        if (!marketSignals.purchaseFromMarket(goodId, quantity)) {
            ledger.credit(account, total);
            return new EnterpriseMarketPurchaseResult(
                    EnterpriseMarketPurchaseStatus.INSUFFICIENT_STOCK, Money.ZERO);
        }
        try {
            ItemStack remainder = warehouse.insert(prototype.copyWithCount((int) quantity));
            if (!remainder.isEmpty()) {
                warehouse.restore(warehouseBefore);
                marketSignals.rollbackMarketPurchase(goodId, quantity);
                ledger.credit(account, total);
                return new EnterpriseMarketPurchaseResult(
                        EnterpriseMarketPurchaseStatus.WAREHOUSE_FULL, Money.ZERO);
            }
        } catch (RuntimeException exception) {
            warehouse.restore(warehouseBefore);
            marketSignals.rollbackMarketPurchase(goodId, quantity);
            ledger.credit(account, total);
            throw exception;
        }
        if (commissionPolicy != null) {
            turnover.recordSuccessful(
                    RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE, inGameDay, gross);
        }
        markDirty();
        return new EnterpriseMarketPurchaseResult(
                EnterpriseMarketPurchaseStatus.PURCHASED, total);
    }

    public enum EnterpriseMarketPurchaseStatus {
        PURCHASED, INVALID_REQUEST, INVALID_GOOD, ENTERPRISE_NOT_FOUND,
        ACCOUNT_NOT_READY, INSUFFICIENT_FUNDS, INSUFFICIENT_STOCK,
        WAREHOUSE_FULL, AMOUNT_OVERFLOW
    }

    public record EnterpriseMarketPurchaseResult(
            EnterpriseMarketPurchaseStatus status, Money totalCost) {
        public boolean purchased() {
            return status == EnterpriseMarketPurchaseStatus.PURCHASED;
        }
    }

    private static int countPlayerItems(PlayerInventory inventory, ItemStack prototype) {
        int count = 0;
        for (ItemStack stack : inventory.main) {
            if (ItemStack.areItemsAndComponentsEqual(stack, prototype)) {
                count = Math.addExact(count, stack.getCount());
            }
        }
        return count;
    }

    private static void restoreInventory(PlayerInventory inventory, List<ItemStack> snapshot) {
        if (snapshot.size() != inventory.main.size()) {
            throw new IllegalStateException("Player inventory slot count changed during market purchase");
        }
        for (int slot = 0; slot < snapshot.size(); slot++) {
            inventory.main.set(slot, snapshot.get(slot).copy());
        }
        inventory.markDirty();
    }

    public enum MarketPurchaseStatus {
        PURCHASED, INVALID_REQUEST, INVALID_GOOD, ACCOUNT_NOT_READY,
        INSUFFICIENT_FUNDS, INSUFFICIENT_STOCK, INVENTORY_FULL, AMOUNT_OVERFLOW
    }

    public record MarketPurchaseResult(MarketPurchaseStatus status, Money totalCost) {
        public boolean purchased() { return status == MarketPurchaseStatus.PURCHASED; }
    }

    /** Returns the configured shared market period, or null until market policy installs one. */
    public MarketPeriod marketPeriod() {
        return marketPeriod;
    }

    /**
     * Installs/replaces the shared market period after market policy has produced
     * its demand and cash limits. No defaults or issuance rules are invented here.
     */
    public void replaceMarketPeriod(MarketPeriod nextPeriod) {
        this.marketPeriod = java.util.Objects.requireNonNull(nextPeriod, "nextPeriod");
        markDirty();
    }

    public long marketPeriodIndex() {
        return marketPeriodIndex;
    }

    public void setMarketPeriodIndex(long nextIndex) {
        if (nextIndex < 0) throw new IllegalArgumentException("Market period index cannot be negative");
        if (marketPeriodIndex != nextIndex) {
            marketPeriodIndex = nextIndex;
            markDirty();
        }
    }

    /** Stores the immutable quote revision with the world save. */
    public void replaceMarketPriceBook(MarketPriceBook priceBook) {
        java.util.Objects.requireNonNull(priceBook, "priceBook");
        this.marketPriceSnapshot = priceBook.snapshot();
        markDirty();
    }

    /** Records aggregate baseline/customer demand supplied by the offline world model. */
    public void recordMarketDemand(String goodId, long quantity) {
        marketSignals.recordDemand(goodId, quantity);
        markDirty();
    }

    /** Records newly produced ordinary goods for the next market pricing window. */
    public void recordMarketSupply(String goodId, long quantity) {
        marketSignals.recordSupply(goodId, quantity);
        markDirty();
    }

    public java.util.Map<String, MarketSignals.Signal> marketSignalsSnapshot() {
        return marketSignals.snapshot();
    }

    /**
     * Applies one deterministic batch price update to the persisted quote book.
     * Event modifiers are supplied by the active event system; no cadence or
     * balance policy is silently selected here.
     */
    public boolean updateMarketPrices(
            GoodCatalog catalog,
            MarketPriceUpdater.Policy policy,
            java.util.Map<String, Integer> eventModifiersBasisPoints) {
        java.util.Objects.requireNonNull(catalog, "catalog");
        java.util.Objects.requireNonNull(policy, "policy");
        java.util.Objects.requireNonNull(eventModifiersBasisPoints, "eventModifiersBasisPoints");
        if (marketPriceSnapshot == null) return false;
        MarketPriceBook current = MarketPriceBook.fromSnapshot(catalog, marketPriceSnapshot);
        java.util.Map<String, MarketSignals.Signal> aggregateSnapshot = marketSignals.snapshot();
        java.util.List<MarketPriceUpdater.PriceSignal> signals = new java.util.ArrayList<>();
        for (MarketQuote quote : current.all()) {
            MarketSignals.Signal aggregate = aggregateSnapshot.getOrDefault(
                    quote.goodId(), new MarketSignals.Signal(0, 0));
            int eventModifier = eventModifiersBasisPoints.getOrDefault(quote.goodId(), 0);
            signals.add(new MarketPriceUpdater.PriceSignal(
                    quote, aggregate.demand(), aggregate.supply(), eventModifier));
        }
        java.util.List<MarketQuote> updated = MarketPriceUpdater.updateBatch(signals, policy);
        replaceMarketPriceBook(new MarketPriceBook(Math.addExact(current.revision(), 1), catalog, updated));
        marketSignals.beginNextWindow();
        markDirty();
        return true;
    }

    /** Applies per-good bounded price policies in one deterministic batch. */
    public boolean updateMarketPrices(
            GoodCatalog catalog,
            java.util.Map<String, MarketPriceUpdater.Policy> policies,
            java.util.Map<String, Integer> eventModifiersBasisPoints) {
        java.util.Objects.requireNonNull(catalog, "catalog");
        java.util.Objects.requireNonNull(policies, "policies");
        java.util.Objects.requireNonNull(eventModifiersBasisPoints, "eventModifiersBasisPoints");
        if (marketPriceSnapshot == null) return false;
        MarketPriceBook current = MarketPriceBook.fromSnapshot(catalog, marketPriceSnapshot);
        java.util.Map<String, MarketSignals.Signal> aggregateSnapshot = marketSignals.snapshot();
        java.util.List<MarketQuote> updated = new java.util.ArrayList<>();
        for (MarketQuote quote : current.all()) {
            MarketPriceUpdater.Policy policy = policies.get(quote.goodId());
            if (policy == null) {
                throw new IllegalArgumentException("Missing price policy for " + quote.goodId());
            }
            MarketSignals.Signal aggregate = aggregateSnapshot.getOrDefault(
                    quote.goodId(), new MarketSignals.Signal(0, 0));
            int eventModifier = eventModifiersBasisPoints.getOrDefault(quote.goodId(), 0);
            updated.add(MarketPriceUpdater.updateOne(
                    new MarketPriceUpdater.PriceSignal(
                            quote, aggregate.demand(), aggregate.supply(), eventModifier),
                    policy));
        }
        replaceMarketPriceBook(new MarketPriceBook(
                Math.addExact(current.revision(), 1), catalog, updated));
        marketSignals.beginNextWindow();
        markDirty();
        return true;
    }

    /** Returns the immutable persisted quote snapshot for server-side presentation. */
    public java.util.Optional<MarketPriceBook.Snapshot> marketPriceSnapshot() {
        return java.util.Optional.ofNullable(marketPriceSnapshot);
    }

    /** Rebuilds the validated price book using the currently registered goods catalog. */
    public java.util.Optional<MarketPriceBook> marketPriceBook(GoodCatalog catalog) {
        if (marketPriceSnapshot == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(MarketPriceBook.fromSnapshot(catalog, marketPriceSnapshot));
    }

    /** Adds a newly purchased virtual enterprise to this world save. */
    public void addEnterprise(EnterpriseState enterprise) {
        enterprises.add(enterprise);
        markEnterpriseScheduleChanged();
    }

    /**
     * Purchases a data-pack-defined enterprise using the owner's personal
     * account. The enterprise and its warehouse are created as one rollback-
     * protected server-thread operation.
     */
    public EnterprisePurchaseResult purchaseEnterprise(UUID ownerId, String definitionId, long worldTime) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(definitionId, "definitionId");
        if (worldTime < 0) return new EnterprisePurchaseResult(
                EnterprisePurchaseStatus.INVALID_REQUEST, null);
        if (enterprises.snapshotsForOwner(ownerId).size() >= 40) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.LIMIT_REACHED, null);
        }

        var definition = ru.econgrowth.economy.enterprise.EnterpriseDefinitionCatalog
                .global().find(definitionId);
        if (definition.isEmpty()
                || ru.econgrowth.economy.enterprise.EnterpriseRecipeCatalog.global()
                .find(definitionId).isEmpty()) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.NOT_AVAILABLE, null);
        }

        AccountId account = accountId(ownerId);
        if (!ledger.hasAccount(account)) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.ACCOUNT_NOT_READY, null);
        }
        Money cost = definition.get().purchaseCost();
        if (ledger.balanceOf(account).compareTo(cost) < 0) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.INSUFFICIENT_FUNDS, null);
        }

        UUID enterpriseId = UUID.randomUUID();
        EnterpriseState enterprise;
        try {
            enterprise = new EnterpriseState(
                    enterpriseId, ownerId, definition.get().id(), 1,
                    definition.get().initialCycleDurationTicks(),
                    definition.get().initialOutputMultiplierBasisPoints(), worldTime);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.INVALID_DEFINITION, null);
        }

        if (!ledger.debit(account, cost)) {
            return new EnterprisePurchaseResult(EnterprisePurchaseStatus.INSUFFICIENT_FUNDS, null);
        }
        try {
            enterprises.add(enterprise);
            if (!installEnterpriseWarehouse(ownerId, enterpriseId, definition.get().warehouseSlots())) {
                throw new IllegalStateException("Could not install enterprise warehouse");
            }
        } catch (RuntimeException exception) {
            enterprises.removeOwned(ownerId, enterpriseId);
            enterpriseWarehouses.remove(enterpriseId);
            ledger.credit(account, cost);
            markDirty();
            throw exception;
        }
        markEnterpriseScheduleChanged();
        return new EnterprisePurchaseResult(EnterprisePurchaseStatus.PURCHASED, enterpriseId);
    }

    public enum EnterprisePurchaseStatus {
        PURCHASED,
        NOT_AVAILABLE,
        ACCOUNT_NOT_READY,
        INSUFFICIENT_FUNDS,
        INVALID_DEFINITION,
        LIMIT_REACHED,
        INVALID_REQUEST
    }

    public record EnterprisePurchaseResult(EnterprisePurchaseStatus status, UUID enterpriseId) {
        public boolean purchased() {
            return status == EnterprisePurchaseStatus.PURCHASED;
        }
    }


    /**
     * Installs a real ItemStack warehouse for an owned enterprise.
     * Slot capacity is supplied by the enterprise definition/configuration.
     */
    public boolean installEnterpriseWarehouse(UUID ownerId, UUID enterpriseId, int slotCount) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()
                || enterpriseWarehouses.containsKey(enterpriseId)) {
            return false;
        }
        enterpriseWarehouses.put(enterpriseId, new EnterpriseWarehouse(slotCount));
        markDirty();
        return true;
    }

    /** Returns owner-scoped procurement guardrails, disabled by default. */
    public ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings procurementSettings(UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings.disabled();
        return procurementSettings.getOrDefault(enterpriseId, ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings.disabled());
    }

    /** Updates procurement guardrails only for the enterprise owner. */
    public boolean setProcurementSettings(UUID ownerId, UUID enterpriseId, ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings settings) {
        java.util.Objects.requireNonNull(settings, "settings");
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return false;
        UUID preferredSource = settings.preferredSourceEnterpriseId();
        if (preferredSource != null && (preferredSource.equals(enterpriseId)
                || enterprises.findOwned(ownerId, preferredSource).isEmpty())) return false;
        procurementSettings.put(enterpriseId, settings);
        markDirty();
        return true;
    }
    /** Returns owner-scoped automatic sale limits, disabled by default. */
    public EnterpriseAutoSaleSettings autoSaleSettings(UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) {
            return EnterpriseAutoSaleSettings.disabled();
        }
        return autoSaleSettings.getOrDefault(enterpriseId, EnterpriseAutoSaleSettings.disabled());
    }

    /** Updates automatic sale limits only for the enterprise owner. */
    public boolean setAutoSaleSettings(
            UUID ownerId, UUID enterpriseId, EnterpriseAutoSaleSettings settings) {
        java.util.Objects.requireNonNull(settings, "settings");
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return false;
        autoSaleSettings.put(enterpriseId, settings);
        markDirty();
        return true;
    }

    /** Owner-scoped direct-sale tariff; older worlds default to Economy. */
    public ru.econgrowth.economy.enterprise.EnterpriseSaleTariff enterpriseSaleTariff(
            UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) {
            return ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY;
        }
        return enterpriseSaleTariffs.getOrDefault(enterpriseId,
                ru.econgrowth.economy.enterprise.EnterpriseSaleTariff.ECONOMY);
    }

    /** Updates the direct-sale tariff only for the enterprise owner. */
    public boolean setEnterpriseSaleTariff(
            UUID ownerId, UUID enterpriseId,
            ru.econgrowth.economy.enterprise.EnterpriseSaleTariff tariff) {
        java.util.Objects.requireNonNull(tariff, "tariff");
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return false;
        enterpriseSaleTariffs.put(enterpriseId, tariff);
        markDirty();
        return true;
    }

    /** Resolves the selected enterprise tariff to its isolated commission policy. */
    public ru.econgrowth.economy.commission.CommissionPolicy enterpriseDirectSaleCommission(
            UUID ownerId, UUID enterpriseId) {
        return enterpriseSaleTariff(ownerId, enterpriseId).commissionPolicy();
    }

    /** Returns the owner's real warehouse; never exposes another player's storage. */
    public java.util.Optional<EnterpriseWarehouse> enterpriseWarehouse(UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.ofNullable(enterpriseWarehouses.get(enterpriseId));
    }

    /** Moves matching real item stacks from the owner's main inventory into storage. */
    public int depositToEnterprise(
            UUID ownerId, UUID enterpriseId, PlayerInventory inventory,
            ItemStack prototype, int requested) {
        java.util.Optional<EnterpriseWarehouse> warehouse = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouse.isEmpty()) {
            return 0;
        }
        int moved = warehouse.get().depositFromPlayer(inventory, prototype, requested);
        if (moved > 0) {
            markDirty();
        }
        return moved;
    }

    /** Retrieves real item stacks from storage into the owner's inventory. */
    public int withdrawFromEnterprise(
            UUID ownerId, UUID enterpriseId, PlayerInventory inventory,
            ItemStack prototype, int requested) {
        java.util.Optional<EnterpriseWarehouse> warehouse = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouse.isEmpty()) {
            return 0;
        }
        int moved = warehouse.get().withdrawToPlayer(inventory, prototype, requested);
        if (moved > 0) {
            markDirty();
        }
        return moved;
    }

    /**
     * Tops up recipe inputs from the current market quote before a scheduled
     * production/recovery attempt. Work is bounded by the recipe (max 256
     * ingredients), targetCycles (1..4), available market stock and spend cap.
     * Each actual purchase uses the same rollback-protected transaction as a
     * manual enterprise procurement operation.
     */
    /**
     * Moves real goods directly between two warehouses owned by the same player.
     * Both sides are snapshotted so a failed insert restores exact contents.
     */
    public EnterpriseWarehouseTransferResult transferBetweenEnterpriseWarehouses(
            UUID ownerId, UUID sourceEnterpriseId, UUID destinationEnterpriseId,
            ItemStack prototype, int quantity) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(sourceEnterpriseId, "sourceEnterpriseId");
        java.util.Objects.requireNonNull(destinationEnterpriseId, "destinationEnterpriseId");
        java.util.Objects.requireNonNull(prototype, "prototype");
        if (sourceEnterpriseId.equals(destinationEnterpriseId) || prototype.isEmpty()
                || quantity <= 0 || quantity > 1_000_000) {
            return new EnterpriseWarehouseTransferResult(
                    EnterpriseWarehouseTransferStatus.INVALID_REQUEST, 0);
        }
        var sourceOptional = enterpriseWarehouse(ownerId, sourceEnterpriseId);
        var destinationOptional = enterpriseWarehouse(ownerId, destinationEnterpriseId);
        if (sourceOptional.isEmpty() || destinationOptional.isEmpty()) {
            return new EnterpriseWarehouseTransferResult(
                    EnterpriseWarehouseTransferStatus.ENTERPRISE_NOT_FOUND, 0);
        }
        EnterpriseWarehouse source = sourceOptional.get();
        EnterpriseWarehouse destination = destinationOptional.get();
        if (!source.contains(prototype, quantity)) {
            return new EnterpriseWarehouseTransferResult(
                    EnterpriseWarehouseTransferStatus.INSUFFICIENT_STOCK, 0);
        }
        if (destination.insertableCount(prototype) < quantity) {
            return new EnterpriseWarehouseTransferResult(
                    EnterpriseWarehouseTransferStatus.DESTINATION_FULL, 0);
        }
        List<ItemStack> sourceBefore = source.snapshot();
        List<ItemStack> destinationBefore = destination.snapshot();
        try {
            ItemStack moved = source.extract(prototype, quantity);
            if (moved.isEmpty() || moved.getCount() != quantity) {
                source.restore(sourceBefore);
                return new EnterpriseWarehouseTransferResult(
                        EnterpriseWarehouseTransferStatus.INSUFFICIENT_STOCK, 0);
            }
            ItemStack remainder = destination.insert(moved);
            if (!remainder.isEmpty()) {
                source.restore(sourceBefore);
                destination.restore(destinationBefore);
                return new EnterpriseWarehouseTransferResult(
                        EnterpriseWarehouseTransferStatus.DESTINATION_FULL, 0);
            }
        } catch (RuntimeException exception) {
            source.restore(sourceBefore);
            destination.restore(destinationBefore);
            throw exception;
        }
        markDirty();
        return new EnterpriseWarehouseTransferResult(
                EnterpriseWarehouseTransferStatus.TRANSFERRED, quantity);
    }

    public enum EnterpriseWarehouseTransferStatus {
        TRANSFERRED, INVALID_REQUEST, ENTERPRISE_NOT_FOUND, INSUFFICIENT_STOCK, DESTINATION_FULL
    }

    public record EnterpriseWarehouseTransferResult(
            EnterpriseWarehouseTransferStatus status, int quantity) {
        public boolean transferred() {
            return status == EnterpriseWarehouseTransferStatus.TRANSFERRED;
        }
    }

    /**
     * Before a production attempt, tops up recipe inputs from the owner's other
     * enterprise warehouses. It moves only the deficit for one cycle, in stable
     * enterprise-id order, and never creates or destroys goods or money.
     */
    public EnterpriseInternalSupplyResult transferRecipeInputsFromOwnedEnterprises(
            UUID ownerId, UUID destinationEnterpriseId, EnterpriseRecipe recipe) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(destinationEnterpriseId, "destinationEnterpriseId");
        java.util.Objects.requireNonNull(recipe, "recipe");
        var destinationOptional = enterpriseWarehouse(ownerId, destinationEnterpriseId);
        if (destinationOptional.isEmpty()) {
            return new EnterpriseInternalSupplyResult(0, 0,
                    EnterpriseInternalSupplyStatus.DESTINATION_NOT_FOUND);
        }
        var supplySettings = procurementSettings(ownerId, destinationEnterpriseId);
        if (!supplySettings.internalSupplyEnabled()) {
            return new EnterpriseInternalSupplyResult(0, 0,
                    EnterpriseInternalSupplyStatus.DISABLED);
        }
        EnterpriseWarehouse destination = destinationOptional.get();
        long movedItems = 0L;
        Set<UUID> sourcesUsed = new HashSet<>();
        List<EnterpriseState.Snapshot> ownedEnterprises = enterprises.snapshotsForOwner(ownerId);
        var ownerPortfolio = ru.econgrowth.economy.enterprise.EnterprisePortfolioStats.from(
                ownedEnterprises.stream().map(snapshot ->
                        enterpriseBusinessStats.getOrDefault(snapshot.id(), EnterpriseBusinessStats.EMPTY)).toList());
        int effectiveTargetCycles = ru.econgrowth.economy.enterprise.EmpireBenefits
                .effectiveInternalSupplyTargetCycles(supplySettings.targetCycles(), ownerPortfolio);
        UUID preferredSource = supplySettings.preferredSourceEnterpriseId();
        List<EnterpriseState.Snapshot> orderedSources = new java.util.ArrayList<>(ownedEnterprises);
        if (preferredSource != null) {
            orderedSources.sort(java.util.Comparator
                    .comparing((EnterpriseState.Snapshot source) -> !source.id().equals(preferredSource))
                    .thenComparing(EnterpriseState.Snapshot::id));
        }
        if (!supplySettings.fallbackSourcesEnabled()) {
            if (preferredSource == null) orderedSources.clear();
            else orderedSources.removeIf(source -> !source.id().equals(preferredSource));
        }
        for (EnterpriseRecipe.Ingredient ingredient : recipe.inputs()) {
            ItemStack prototype = ingredient.prototype();
            int totalRequired = 0;
            for (EnterpriseRecipe.Ingredient required : recipe.inputs()) {
                if (ItemStack.areItemsAndComponentsEqual(prototype, required.prototype())) {
                    totalRequired = Math.addExact(totalRequired, required.quantity());
                }
            }
            long targetStock = (long) totalRequired * effectiveTargetCycles;
            int deficit = (int) Math.min(Integer.MAX_VALUE,
                    Math.max(0L, targetStock - destination.count(prototype)));
            if (deficit == 0) continue;
            List<EnterpriseState.Snapshot> ingredientSources = new java.util.ArrayList<>(orderedSources);
            ingredientSources.sort(java.util.Comparator
                    .comparing((EnterpriseState.Snapshot source) ->
                            preferredSource != null && !source.id().equals(preferredSource))
                    .thenComparing(java.util.Comparator.comparingInt(
                            (EnterpriseState.Snapshot source) ->
                                    availableInternalSupplySurplus(ownerId, source, prototype)).reversed())
                    .thenComparing(EnterpriseState.Snapshot::id));
            for (EnterpriseState.Snapshot sourceState : ingredientSources) {
                if (sourceState.id().equals(destinationEnterpriseId)) continue;
                EnterpriseWarehouse source = enterpriseWarehouses.get(sourceState.id());
                if (source == null) continue;
                int availableSurplus = availableInternalSupplySurplus(ownerId, sourceState, prototype);
                int quantity = Math.min(deficit,
                        Math.min(availableSurplus, destination.insertableCount(prototype)));
                if (quantity <= 0) continue;
                List<ItemStack> sourceBefore = source.snapshot();
                List<ItemStack> destinationBefore = destination.snapshot();
                try {
                    ItemStack extracted = source.extract(prototype, quantity);
                    if (extracted.isEmpty() || extracted.getCount() != quantity) {
                        source.restore(sourceBefore);
                        destination.restore(destinationBefore);
                        continue;
                    }
                    ItemStack remainder = destination.insert(extracted);
                    if (!remainder.isEmpty()) {
                        source.restore(sourceBefore);
                        destination.restore(destinationBefore);
                        continue;
                    }
                } catch (RuntimeException exception) {
                    source.restore(sourceBefore);
                    destination.restore(destinationBefore);
                    throw exception;
                }
                movedItems = Math.addExact(movedItems, quantity);
                sourcesUsed.add(sourceState.id());
                deficit -= quantity;
                if (deficit == 0) break;
            }
        }
        if (movedItems > 0) markDirty();
        return new EnterpriseInternalSupplyResult(movedItems, sourcesUsed.size(),
                movedItems > 0 ? EnterpriseInternalSupplyStatus.TRANSFERRED
                        : EnterpriseInternalSupplyStatus.NO_STOCK);
    }

    /** Available stock after protecting the donor's configured production reserve. */
    private int availableInternalSupplySurplus(
            UUID ownerId, EnterpriseState.Snapshot source, ItemStack prototype) {
        EnterpriseWarehouse warehouse = enterpriseWarehouses.get(source.id());
        if (warehouse == null) return 0;
        return Math.max(0, warehouse.count(prototype)
                - reservedForNextSourceCycle(ownerId, source, prototype));
    }

    /**
     * Keeps enough matching inputs in a donor warehouse for its own next
     * production cycle. Donor stock above that reserve remains transferable.
     */
    private int reservedForNextSourceCycle(
            UUID ownerId, EnterpriseState.Snapshot source, ItemStack prototype) {
        var profile = EnterpriseRecipeCatalog.global().find(source.definitionId()).orElse(null);
        if (profile == null) return 0;
        int requiredPerCycle = 0;
        for (EnterpriseRecipe.Ingredient ingredient : profile.recipe().inputs()) {
            if (ItemStack.areItemsAndComponentsEqual(prototype, ingredient.prototype())) {
                requiredPerCycle = Math.addExact(requiredPerCycle, ingredient.quantity());
            }
        }
        if (requiredPerCycle == 0) return 0;
        var settings = procurementSettings(ownerId, source.id());
        int reserveCycles = settings.donorReserveCycles();
        long reserve = (long) requiredPerCycle * reserveCycles;
        return (int) Math.min(Integer.MAX_VALUE, reserve);
    }

    public enum EnterpriseInternalSupplyStatus {
        TRANSFERRED, NO_STOCK, DISABLED, DESTINATION_NOT_FOUND
    }

    public record EnterpriseInternalSupplyResult(
            long movedItems, int sourceEnterprises, EnterpriseInternalSupplyStatus status) {}

    public EnterpriseProcurementResult procureEnterpriseInputs(
            UUID ownerId, UUID enterpriseId, EnterpriseRecipe recipe) {
        return procureEnterpriseInputs(ownerId, enterpriseId, recipe, 0L);
    }

    public EnterpriseProcurementResult procureEnterpriseInputs(
            UUID ownerId, UUID enterpriseId, EnterpriseRecipe recipe, long worldTime) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(enterpriseId, "enterpriseId");
        java.util.Objects.requireNonNull(recipe, "recipe");
        var settings = procurementSettings(ownerId, enterpriseId);
        if (!settings.enabled()) {
            return new EnterpriseProcurementResult(0, Money.ZERO, ProcurementStop.DISABLED);
        }
        EnterpriseState procurementEnterprise = enterprises.findOwned(ownerId, enterpriseId).orElse(null);
        if (procurementEnterprise == null) {
            return new EnterpriseProcurementResult(0, Money.ZERO, ProcurementStop.ENTERPRISE_NOT_FOUND);
        }
        long nextAllowed = procurementNextAllowedTick.getOrDefault(enterpriseId, 0L);
        if (worldTime < nextAllowed) {
            return new EnterpriseProcurementResult(0, Money.ZERO, ProcurementStop.COOLDOWN);
        }
        long cooldown;
        try {
            cooldown = Math.addExact(worldTime, procurementEnterprise.cycleDurationTicks());
        } catch (ArithmeticException exception) {
            cooldown = Long.MAX_VALUE;
        }
        procurementNextAllowedTick.put(enterpriseId, cooldown);
        markDirty();
        var warehouseOptional = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouseOptional.isEmpty()) {
            return recordProcurementEvent(ownerId, enterpriseId, worldTime,
                    new EnterpriseProcurementResult(0, Money.ZERO, ProcurementStop.ENTERPRISE_NOT_FOUND));
        }
        var priceBook = marketPriceBook(ru.econgrowth.economy.market.CoreGoodCatalog.catalog()).orElse(null);
        if (priceBook == null) {
            return recordProcurementEvent(ownerId, enterpriseId, worldTime,
                    new EnterpriseProcurementResult(0, Money.ZERO, ProcurementStop.MARKET_UNAVAILABLE));
        }

        EnterpriseWarehouse warehouse = warehouseOptional.get();
        Money spent = Money.ZERO;
        long purchasedGoods = 0L;
        ProcurementStop stop = ProcurementStop.NONE;
        var ownerPortfolio = ru.econgrowth.economy.enterprise.EnterprisePortfolioStats.from(
                enterprises.snapshotsForOwner(ownerId).stream().map(snapshot ->
                        enterpriseBusinessStats.getOrDefault(snapshot.id(), EnterpriseBusinessStats.EMPTY)).toList());
        CommissionPolicy procurementCommission = new CommissionPolicy(List.of(
                new CommissionPolicy.Tier(0,
                        ru.econgrowth.economy.enterprise.EmpireBenefits
                                .procurementCommissionBasisPoints(ownerPortfolio))), Money.of(1));
        for (EnterpriseRecipe.Ingredient ingredient : recipe.inputs()) {
            ItemStack prototype = ingredient.prototype();
            String itemId = Registries.ITEM.getId(prototype.getItem()).toString();
            var good = ru.econgrowth.economy.market.CoreGoodCatalog.catalog()
                    .findByItem(itemId).orElse(null);
            if (good == null) {
                stop = ProcurementStop.GOOD_NOT_TRADED;
                continue;
            }
            final long target;
            try {
                target = Math.multiplyExact((long) ingredient.quantity(), settings.targetCycles());
            } catch (ArithmeticException exception) {
                stop = ProcurementStop.INVALID_TARGET;
                continue;
            }
            long current = warehouse.count(prototype);
            if (current >= target) continue;
            long deficit = target - current;
            var quote = priceBook.quote(good.id()).orElse(null);
            if (quote == null) {
                stop = ProcurementStop.QUOTE_UNAVAILABLE;
                continue;
            }
            long remainingBudget = settings.maximumSpendPerCycle().units() - spent.units();
            if (remainingBudget <= 0) {
                stop = ProcurementStop.SPEND_LIMIT;
                break;
            }
            long affordable = remainingBudget / quote.unitPrice().units();
            long available = marketSignals.availableSupply(good.id());
            long quantity = Math.min(deficit, Math.min(available, Math.min(affordable, Integer.MAX_VALUE)));
            quantity = maximumAffordableProcurementQuantity(
                    quantity, quote.unitPrice(), Money.of(remainingBudget), procurementCommission,
                    turnover.turnover(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
            if (quantity <= 0) {
                stop = available <= 0 ? ProcurementStop.MARKET_OUT_OF_STOCK : ProcurementStop.SPEND_LIMIT;
                continue;
            }

            // Successful earlier purchases have already been debited from the
            // wallet, so its current balance is the true remaining funding.
            // Keep each ingredient purchase atomic: do not buy a smaller batch
            // merely because the player's wallet cannot cover the planned batch.
            long remainingFunds = balanceOfPlayer(ownerId).units();
            long walletAffordable = maximumAffordableProcurementQuantity(
                    quantity, quote.unitPrice(), Money.of(Math.max(0L, remainingFunds)),
                    procurementCommission,
                    turnover.turnover(RollingTurnover.Category.ENTERPRISE_INPUT_PURCHASE));
            if (walletAffordable < quantity) {
                stop = ProcurementStop.INSUFFICIENT_FUNDS;
                break;
            }
            var purchase = purchaseEnterpriseGoods(
                    ownerId, enterpriseId, good.id(), quantity, quote.unitPrice(), prototype,
                    procurementCommission, Math.max(0L, worldTime) / 24_000L);
            if (purchase.status() == EnterpriseMarketPurchaseStatus.PURCHASED) {
                spent = spent.plus(purchase.totalCost());
                purchasedGoods = Math.addExact(purchasedGoods, quantity);
            } else {
                stop = switch (purchase.status()) {
                    case INSUFFICIENT_FUNDS -> ProcurementStop.INSUFFICIENT_FUNDS;
                    case INSUFFICIENT_STOCK -> ProcurementStop.MARKET_OUT_OF_STOCK;
                    case WAREHOUSE_FULL -> ProcurementStop.WAREHOUSE_FULL;
                    case ACCOUNT_NOT_READY -> ProcurementStop.ACCOUNT_NOT_READY;
                    default -> ProcurementStop.PURCHASE_REJECTED;
                };
                if (stop == ProcurementStop.INSUFFICIENT_FUNDS) {
                    break;
                }
            }
        }
        return recordProcurementEvent(ownerId, enterpriseId, worldTime,
                new EnterpriseProcurementResult(purchasedGoods, spent, stop));
    }

    private static long maximumAffordableProcurementQuantity(
            long maximumQuantity, Money unitPrice, Money budget,
            CommissionPolicy commissionPolicy, Money rollingTurnover) {
        long low = 0L;
        long high = maximumQuantity;
        while (low < high) {
            long candidate = low + (high - low + 1L) / 2L;
            boolean affordable;
            try {
                Money gross = unitPrice.multipliedBy(candidate);
                Money total = gross.plus(commissionPolicy.fee(gross, rollingTurnover));
                affordable = total.compareTo(budget) <= 0;
            } catch (ArithmeticException exception) {
                affordable = false;
            }
            if (affordable) {
                low = candidate;
            } else {
                high = candidate - 1L;
            }
        }
        return low;
    }

    private EnterpriseProcurementResult recordProcurementEvent(
            UUID ownerId, UUID enterpriseId, long worldTime, EnterpriseProcurementResult result) {
        if (result.purchased()) {
            updateEnterpriseStats(enterpriseId, enterpriseBusinessStats.getOrDefault(
                    enterpriseId, EnterpriseBusinessStats.EMPTY).recordProcurement(result.spent().units()));

        }
        if (result.purchased() || result.stop() != ProcurementStop.NONE) {
            procurementEvents.addFirst(new ProcurementEvent(
                    ownerId, enterpriseId, Math.max(0L, worldTime),
                    result.purchasedItems(), result.spent(), result.stop()));
            while (procurementEvents.size() > MAX_PROCUREMENT_EVENTS) procurementEvents.removeLast();
            markDirty();
        }
        return result;
    }

    public record ProcurementEvent(
            UUID ownerId, UUID enterpriseId, long worldTime, long purchasedItems,
            Money spent, ProcurementStop stop) {
        public ProcurementEvent {
            java.util.Objects.requireNonNull(ownerId, "ownerId");
            java.util.Objects.requireNonNull(enterpriseId, "enterpriseId");
            java.util.Objects.requireNonNull(spent, "spent");
            java.util.Objects.requireNonNull(stop, "stop");
            if (worldTime < 0 || purchasedItems < 0) {
                throw new IllegalArgumentException("Invalid procurement event values");
            }
        }
    }

    public long procurementNextAllowedTick(UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return 0L;
        return procurementNextAllowedTick.getOrDefault(enterpriseId, 0L);
    }

    public List<ProcurementEvent> procurementEvents(UUID ownerId, UUID enterpriseId, int limit) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(enterpriseId, "enterpriseId");
        if (limit < 1 || limit > 20) throw new IllegalArgumentException("Invalid event limit");
        if (enterprises.find(enterpriseId).filter(e -> e.ownerId().equals(ownerId)).isEmpty()) {
            return List.of();
        }
        return procurementEvents.stream()
                .filter(event -> event.ownerId().equals(ownerId) && event.enterpriseId().equals(enterpriseId))
                .limit(limit).toList();
    }

    public enum ProcurementStop {
        NONE, DISABLED, COOLDOWN, ENTERPRISE_NOT_FOUND, MARKET_UNAVAILABLE, GOOD_NOT_TRADED,
        INVALID_TARGET, QUOTE_UNAVAILABLE, SPEND_LIMIT, MARKET_OUT_OF_STOCK,
        INSUFFICIENT_FUNDS, WAREHOUSE_FULL, ACCOUNT_NOT_READY, PURCHASE_REJECTED
    }

    public record EnterpriseProcurementResult(long purchasedItems, Money spent, ProcurementStop stop) {
        public EnterpriseProcurementResult {
            if (purchasedItems < 0) throw new IllegalArgumentException("Purchased item count cannot be negative");
            java.util.Objects.requireNonNull(spent, "spent");
            java.util.Objects.requireNonNull(stop, "stop");
        }
        public boolean purchased() { return purchasedItems > 0; }
    }

    /** Runs one validated production transaction against the persistent world warehouse. */
    public EnterpriseProductionService.Result produceEnterprise(
            UUID ownerId, UUID enterpriseId, EnterpriseRecipe recipe, Money cycleCost) {
        java.util.Optional<EnterpriseWarehouse> warehouse = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouse.isEmpty()) {
            return new EnterpriseProductionService.Result(false, "", Money.ZERO,
                    EnterpriseProductionService.Rejection.WAREHOUSE_NOT_FOUND);
        }
        EnterpriseProductionService.Result result = EnterpriseProductionService.produce(
                warehouse.get(), recipe, cycleCost, amount -> chargePlayer(ownerId, amount));
        if (result.accepted()) {
            markDirty();
        }
        return result;
    }

    /**
     * Directly sells real warehouse items through the global market. The
     * warehouse is restored exactly if market demand, cash or payment rejects.
     */
    public MarketTradeService.SaleResult sellEnterpriseWarehouseGoods(
            UUID ownerId, UUID enterpriseId, ItemStack prototype, String goodId,
            long quantity, GoodCatalog catalog, MarketPriceBook priceBook,
            CommissionPolicy commissionPolicy, long inGameDay) {
        java.util.Objects.requireNonNull(prototype, "prototype");
        java.util.Objects.requireNonNull(commissionPolicy, "commissionPolicy");
        if (quantity <= 0 || quantity > Integer.MAX_VALUE) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.INVALID_REQUEST);
        }
        java.util.Optional<EnterpriseWarehouse> found = enterpriseWarehouse(ownerId, enterpriseId);
        if (found.isEmpty()) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.WAREHOUSE_NOT_FOUND);
        }
        if (marketPeriod == null) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.MARKET_UNAVAILABLE);
        }
        if (catalog == null || goodId == null
                || catalog.findGood(goodId).filter(definition ->
                        definition.itemId().equals(Registries.ITEM.getId(prototype.getItem()).toString()))
                        .isEmpty()) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.INVALID_REQUEST);
        }
        java.util.Optional<ru.econgrowth.economy.market.MarketQuote> quote =
                priceBook == null ? java.util.Optional.empty() : priceBook.quote(goodId);
        if (quote.isEmpty() || quantity <= 0) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.INVALID_REQUEST);
        }
        if (quantity > quote.get().availableDemand()) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.DEMAND_LIMIT);
        }

        EnterpriseWarehouse warehouse = found.get();
        if (!warehouse.contains(prototype, (int) quantity)) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.INSUFFICIENT_STOCK);
        }
        java.util.List<ItemStack> before = warehouse.snapshot();
        ItemStack removed = warehouse.extract(prototype, (int) quantity);
        if (removed.isEmpty()) {
            return MarketTradeService.SaleResult.rejected(
                    MarketTradeService.Rejection.INSUFFICIENT_STOCK);
        }

        MarketTradeService.SaleResult result = MarketTradeService.sellEnterpriseGoods(
                ledger, turnover, accountId(ownerId), marketPeriod, goodId, quantity,
                quote.get().unitPrice(), commissionPolicy, inGameDay);
        if (!result.accepted()) {
            warehouse.restore(before);
            return result;
        }
        recordMarketSupply(goodId, quantity);
        updateEnterpriseStats(enterpriseId, enterpriseBusinessStats.getOrDefault(
                enterpriseId, EnterpriseBusinessStats.EMPTY).recordSale(
                        result.quantity(), result.gross().units(), result.commission().units()));
        markDirty();
        return result;
    }

    /**
     * Sells only supported market goods above the configured warehouse reserve.
     * The per-cycle item cap, remaining demand and global market cash budget are
     * all applied before each existing atomic sale transaction.
     */
    public EnterpriseAutoSaleResult autoSellEnterpriseSurplus(
            UUID ownerId, UUID enterpriseId, GoodCatalog catalog,
            MarketPriceBook priceBook, CommissionPolicy commissionPolicy, long inGameDay) {
        EnterpriseAutoSaleSettings settings = autoSaleSettings(ownerId, enterpriseId);
        if (!settings.enabled()) {
            return new EnterpriseAutoSaleResult(0L, Money.ZERO, 0,
                    EnterpriseAutoSaleStatus.DISABLED);
        }
        var warehouseOptional = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouseOptional.isEmpty()) {
            return new EnterpriseAutoSaleResult(0L, Money.ZERO, 0,
                    EnterpriseAutoSaleStatus.ENTERPRISE_NOT_FOUND);
        }
        if (marketPeriod == null || catalog == null || priceBook == null || commissionPolicy == null) {
            return new EnterpriseAutoSaleResult(0L, Money.ZERO, 0,
                    EnterpriseAutoSaleStatus.MARKET_UNAVAILABLE);
        }

        EnterpriseWarehouse warehouse = warehouseOptional.get();
        var ownerPortfolio = ru.econgrowth.economy.enterprise.EnterprisePortfolioStats.from(
                enterprises.snapshotsForOwner(ownerId).stream().map(snapshot ->
                        enterpriseBusinessStats.getOrDefault(snapshot.id(), EnterpriseBusinessStats.EMPTY)).toList());
        long remainingLimit = ru.econgrowth.economy.enterprise.EmpireBenefits
                .effectiveAutomaticSaleLimit(settings.maximumItemsPerCycle(), ownerPortfolio);
        long soldItems = 0L;
        Money netProceeds = Money.ZERO;
        int goodsSold = 0;
        List<GoodDefinition> orderedGoods = catalog.all().stream()
                .sorted(java.util.Comparator.comparing(GoodDefinition::id)).toList();
        for (GoodDefinition good : orderedGoods) {
            if (remainingLimit <= 0) break;
            var itemId = Identifier.tryParse(good.itemId());
            if (itemId == null) continue;
            var item = Registries.ITEM.getOrEmpty(itemId).orElse(null);
            if (item == null) continue;

            ItemStack prototype = new ItemStack(item);
            long surplus = Math.max(0L, (long) warehouse.count(prototype) - settings.reservePerGood());
            if (surplus <= 0) continue;
            var quote = priceBook.quote(good.id());
            if (quote.isEmpty() || quote.get().unitPrice().units() <= 0) continue;
            long demand = Math.min(quote.get().availableDemand(), marketPeriod.remainingDemand(good.id()));
            long cashCapacity = marketPeriod.remainingCashBudget().units()
                    / quote.get().unitPrice().units();
            long quantity = Math.min(surplus,
                    Math.min(remainingLimit, Math.min(demand, cashCapacity)));
            if (quantity <= 0) continue;

            MarketTradeService.SaleResult sale = sellEnterpriseWarehouseGoods(
                    ownerId, enterpriseId, prototype, good.id(), quantity,
                    catalog, priceBook, commissionPolicy, inGameDay);
            if (!sale.accepted()) continue;
            soldItems = Math.addExact(soldItems, sale.quantity());
            remainingLimit -= sale.quantity();
            netProceeds = netProceeds.plus(sale.netProceeds());
            goodsSold++;
        }
        return new EnterpriseAutoSaleResult(soldItems, netProceeds, goodsSold,
                soldItems > 0 ? EnterpriseAutoSaleStatus.SOLD : EnterpriseAutoSaleStatus.NO_SURPLUS);
    }

    public enum EnterpriseAutoSaleStatus {
        SOLD, NO_SURPLUS, DISABLED, ENTERPRISE_NOT_FOUND, MARKET_UNAVAILABLE
    }

    public record EnterpriseAutoSaleResult(
            long soldItems, Money netProceeds, int goodsSold, EnterpriseAutoSaleStatus status) {
        public EnterpriseAutoSaleResult {
            java.util.Objects.requireNonNull(netProceeds, "netProceeds");
            java.util.Objects.requireNonNull(status, "status");
        }
    }

    /** Returns the owner's selected operating profile, defaulting old saves to standard. */
    public ru.econgrowth.economy.enterprise.EnterpriseSpecialization enterpriseSpecialization(
            UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) {
            return ru.econgrowth.economy.enterprise.EnterpriseSpecialization.STANDARD;
        }
        return enterpriseSpecializations.getOrDefault(
                enterpriseId, ru.econgrowth.economy.enterprise.EnterpriseSpecialization.STANDARD);
    }

    /**
     * Changes an enterprise operating profile after modernization. The first
     * selection costs 12 coins; subsequent reconfiguration costs 18 coins.
     */
    public EnterpriseSpecializationResult setEnterpriseSpecialization(
            UUID ownerId, UUID enterpriseId,
            ru.econgrowth.economy.enterprise.EnterpriseSpecialization specialization) {
        java.util.Objects.requireNonNull(ownerId, "ownerId");
        java.util.Objects.requireNonNull(specialization, "specialization");
        EnterpriseState enterprise = enterprises.findOwned(ownerId, enterpriseId).orElse(null);
        if (enterprise == null) return EnterpriseSpecializationResult.ENTERPRISE_NOT_FOUND;
        if (enterprise.level() < 2) return EnterpriseSpecializationResult.MODERNIZATION_REQUIRED;
        var current = enterpriseSpecializations.getOrDefault(
                enterpriseId, ru.econgrowth.economy.enterprise.EnterpriseSpecialization.STANDARD);
        if (current == specialization) return EnterpriseSpecializationResult.UNCHANGED;
        AccountId account = accountId(ownerId);
        if (!ledger.hasAccount(account)) return EnterpriseSpecializationResult.ACCOUNT_NOT_READY;
        Money fee = enterpriseSpecializations.containsKey(enterpriseId)
                ? Money.of(1_800) : specialization.initialChangeFee();
        if (!ledger.debit(account, fee)) return EnterpriseSpecializationResult.INSUFFICIENT_FUNDS;
        enterpriseSpecializations.put(enterpriseId, specialization);
        markDirty();
        return EnterpriseSpecializationResult.CHANGED;
    }

    public enum EnterpriseSpecializationResult {
        CHANGED, UNCHANGED, ENTERPRISE_NOT_FOUND, MODERNIZATION_REQUIRED,
        ACCOUNT_NOT_READY, INSUFFICIENT_FUNDS
    }

    /** Owner-scoped lifetime performance summary for an enterprise. */
    public EnterpriseBusinessStats enterpriseBusinessStats(UUID ownerId, UUID enterpriseId) {
        if (enterprises.findOwned(ownerId, enterpriseId).isEmpty()) return EnterpriseBusinessStats.EMPTY;
        return enterpriseBusinessStats.getOrDefault(enterpriseId, EnterpriseBusinessStats.EMPTY);
    }

    private void updateEnterpriseStats(UUID enterpriseId, EnterpriseBusinessStats next) {
        EnterpriseBusinessStats current = enterpriseBusinessStats.getOrDefault(
                enterpriseId, EnterpriseBusinessStats.EMPTY);
        if (!next.equals(current)) {
            enterpriseBusinessStats.put(enterpriseId, next);
            markDirty();
        }
    }

    /** Owner-scoped lookup; access is restricted to the enterprise owner. */
    public java.util.Optional<EnterpriseState> enterprise(UUID ownerId, UUID enterpriseId) {
        return enterprises.findOwned(ownerId, enterpriseId);
    }

    public java.util.List<EnterpriseState.Snapshot> enterprisesOf(UUID ownerId) {
        return enterprises.snapshotsForOwner(ownerId);
    }

    public boolean removeEnterprise(UUID ownerId, UUID enterpriseId) {
        boolean removed = enterprises.removeOwned(ownerId, enterpriseId);
        if (removed) {
            enterpriseWarehouses.remove(enterpriseId);
            procurementSettings.remove(enterpriseId);
            autoSaleSettings.remove(enterpriseId);
            enterpriseSaleTariffs.remove(enterpriseId);
            enterpriseBusinessStats.remove(enterpriseId);
            enterpriseSpecializations.remove(enterpriseId);
            procurementNextAllowedTick.remove(enterpriseId);
            procurementEvents.removeIf(event -> event.enterpriseId().equals(enterpriseId));
            markEnterpriseScheduleChanged();
        }
        return removed;
    }

    /**
     * Must be called after mutating an EnterpriseState obtained through
     * enterprise(); this keeps PersistentState dirty tracking explicit.
     */
    public void markEnterpriseChanges() {
        markEnterpriseScheduleChanged();
    }

    /** Monotonic in-memory invalidation token for the ephemeral due-time index. */
    public long enterpriseScheduleRevision() {
        return enterpriseScheduleRevision;
    }

    public java.util.List<EnterpriseState.Snapshot> enterpriseScheduleSnapshot() {
        return enterprises.snapshot();
    }

    /** Internal server-thread lookup used by the scheduler, never exposed to clients. */
    public java.util.Optional<EnterpriseState> enterpriseForScheduler(UUID enterpriseId) {
        return enterprises.find(enterpriseId);
    }

    public void markEnterpriseScheduleChanged() {
        enterpriseScheduleRevision = Math.addExact(enterpriseScheduleRevision, 1);
        markDirty();
    }

    public boolean completeEnterpriseUpgrade(UUID enterpriseId, long worldTime) {
        java.util.Optional<EnterpriseState> found = enterprises.find(enterpriseId);
        if (found.isEmpty() || !found.get().completeUpgradeIfDue(worldTime)) {
            return false;
        }
        markEnterpriseScheduleChanged();
        return true;
    }

    /**
     * Executes a due production cycle on persistent world time. A successful
     * cycle schedules the next one from its actual completion time; failures
     * stop the enterprise without charging or consuming inputs.
     */
    public EnterpriseProductionService.Result completeDueEnterpriseCycle(
            UUID ownerId, UUID enterpriseId, EnterpriseRecipe recipe,
            Money cycleCost, long worldTime) {
        java.util.Optional<EnterpriseState> enterprise = enterprises.findOwned(ownerId, enterpriseId);
        if (enterprise.isEmpty()) {
            return EnterpriseProductionService.Result.rejected(
                    EnterpriseProductionService.Rejection.WAREHOUSE_NOT_FOUND);
        }
        EnterpriseState state = enterprise.get();
        if (!state.isCycleDue(worldTime)) {
            return EnterpriseProductionService.Result.rejected(
                    EnterpriseProductionService.Rejection.CYCLE_NOT_DUE);
        }
        var ownerPortfolio = ru.econgrowth.economy.enterprise.EnterprisePortfolioStats.from(
                enterprises.snapshotsForOwner(ownerId).stream().map(snapshot ->
                        enterpriseBusinessStats.getOrDefault(snapshot.id(), EnterpriseBusinessStats.EMPTY)).toList());
        var specialization = enterpriseSpecializations.getOrDefault(
                enterpriseId, ru.econgrowth.economy.enterprise.EnterpriseSpecialization.STANDARD);
        final EnterpriseRecipe progressedRecipe;
        final Money specializedCycleCost;
        try {
            int combinedOutputMultiplier = specialization.combineOutputMultiplier(
                    state.outputMultiplierBasisPoints());
            progressedRecipe = recipe.withOutputMultiplierBasisPoints(combinedOutputMultiplier);
            specializedCycleCost = ru.econgrowth.economy.enterprise.EmpireBenefits
                    .applyOperatingCostDiscount(specialization.applyCycleCost(cycleCost), ownerPortfolio);
        } catch (IllegalArgumentException | ArithmeticException exception) {
            state.stop(EnterpriseState.StopReason.OUTPUT_FULL);
            markEnterpriseScheduleChanged();
            return EnterpriseProductionService.Result.rejected(
                    EnterpriseProductionService.Rejection.OUTPUT_CAPACITY);
        }
        EnterpriseProductionService.Result result = produceEnterprise(
                ownerId, enterpriseId, progressedRecipe, specializedCycleCost);
        if (result.accepted()) {
            state.onCycleCommitted(worldTime);
            long producedItems = 0L;
            for (ItemStack output : progressedRecipe.outputs()) {
                producedItems = producedItems > Long.MAX_VALUE - output.getCount()
                        ? Long.MAX_VALUE : producedItems + output.getCount();
            }
            final long cycleProducedItems = producedItems;
            final long cycleCostUnits = result.charged().units();
            updateEnterpriseStats(enterpriseId, enterpriseBusinessStats.getOrDefault(
                    enterpriseId, EnterpriseBusinessStats.EMPTY).recordProduction(
                            cycleProducedItems, cycleCostUnits));
            GoodCatalog coreGoods = ru.econgrowth.economy.market.CoreGoodCatalog.catalog();
            for (ItemStack output : progressedRecipe.outputs()) {
                String itemId = Registries.ITEM.getId(output.getItem()).toString();
                coreGoods.findByItem(itemId).ifPresent(good ->
                        marketSignals.recordSupply(good.id(), output.getCount()));
            }
        } else {
            EnterpriseState.StopReason reason = switch (result.rejection()) {
                case MISSING_INPUTS -> EnterpriseState.StopReason.MISSING_INPUTS;
                case OUTPUT_CAPACITY -> EnterpriseState.StopReason.OUTPUT_FULL;
                case INSUFFICIENT_FUNDS -> EnterpriseState.StopReason.INSUFFICIENT_FUNDS;
                case WAREHOUSE_NOT_FOUND, CYCLE_NOT_DUE -> EnterpriseState.StopReason.WAITING_FOR_RESUME;
            };
            state.stop(reason);
        }
        markEnterpriseScheduleChanged();
        return result;
    }

    /**
     * Purchases an upgrade using the player's real inventory resources and
     * personal balance. All requirements are preflighted before any mutation.
     */
    public UpgradePurchaseResult purchaseEnterpriseUpgrade(
            UUID ownerId, UUID enterpriseId, PlayerInventory inventory,
            EnterpriseUpgradePlan plan, long worldTime) {
        java.util.Objects.requireNonNull(inventory, "inventory");
        java.util.Objects.requireNonNull(plan, "plan");
        java.util.Optional<EnterpriseState> found = enterprises.findOwned(ownerId, enterpriseId);
        if (found.isEmpty()) {
            return UpgradePurchaseResult.ENTERPRISE_NOT_FOUND;
        }
        EnterpriseState enterprise = found.get();
        if (!enterprise.canBeginUpgrade(plan)) {
            return UpgradePurchaseResult.NOT_AVAILABLE;
        }
        try {
            plan.completionTick(worldTime);
        } catch (ArithmeticException | IllegalArgumentException exception) {
            return UpgradePurchaseResult.INVALID_PLAN;
        }

        AccountId account = accountId(ownerId);
        if (!ledger.hasAccount(account) || ledger.balanceOf(account).compareTo(plan.moneyCost()) < 0) {
            return UpgradePurchaseResult.INSUFFICIENT_FUNDS;
        }

        Map<net.minecraft.item.Item, Long> requirements = new HashMap<>();
        for (Map.Entry<String, Long> entry : plan.resourceCosts().entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            if (id == null) {
                return UpgradePurchaseResult.INVALID_RESOURCE;
            }
            net.minecraft.item.Item item = Registries.ITEM.getOrEmpty(id).orElse(null);
            if (item == null) {
                return UpgradePurchaseResult.INVALID_RESOURCE;
            }
            requirements.merge(item, entry.getValue(), Math::addExact);
        }

        for (Map.Entry<net.minecraft.item.Item, Long> requirement : requirements.entrySet()) {
            long available = 0;
            for (ItemStack stack : inventory.main) {
                if (!stack.isEmpty() && stack.isOf(requirement.getKey())) {
                    available += stack.getCount();
                }
            }
            if (available < requirement.getValue()) {
                return UpgradePurchaseResult.MISSING_RESOURCES;
            }
        }

        List<ItemStack> inventoryBefore = inventory.main.stream().map(ItemStack::copy).toList();
        if (!ledger.debit(account, plan.moneyCost())) {
            return UpgradePurchaseResult.INSUFFICIENT_FUNDS;
        }
        try {
            for (Map.Entry<net.minecraft.item.Item, Long> requirement : requirements.entrySet()) {
                long remaining = requirement.getValue();
                for (ItemStack stack : inventory.main) {
                    if (remaining == 0) break;
                    if (!stack.isEmpty() && stack.isOf(requirement.getKey())) {
                        int taken = (int) Math.min(remaining, stack.getCount());
                        stack.decrement(taken);
                        remaining -= taken;
                    }
                }
                if (remaining != 0) {
                    throw new IllegalStateException("Upgrade resource preflight diverged from inventory");
                }
            }
            enterprise.beginUpgrade(plan, worldTime);
        } catch (RuntimeException exception) {
            for (int slot = 0; slot < inventoryBefore.size(); slot++) {
                inventory.main.set(slot, inventoryBefore.get(slot).copy());
            }
            inventory.markDirty();
            ledger.credit(account, plan.moneyCost());
            throw exception;
        }
        inventory.markDirty();
        markEnterpriseScheduleChanged();
        return UpgradePurchaseResult.SUCCESS;
    }

    /**
     * Resumes a stopped enterprise only after checking its actual warehouse,
     * output capacity and the owner's ability to pay the next cycle.
     */
    public EnterpriseResumeStatus resumeEnterprise(
            UUID ownerId, UUID enterpriseId, EnterpriseRecipe recipe,
            Money cycleCost, long worldTime) {
        java.util.Optional<EnterpriseState> found = enterprises.findOwned(ownerId, enterpriseId);
        if (found.isEmpty()) return EnterpriseResumeStatus.ENTERPRISE_NOT_FOUND;
        EnterpriseState enterprise = found.get();
        java.util.Optional<EnterpriseWarehouse> warehouse = enterpriseWarehouse(ownerId, enterpriseId);
        if (warehouse.isEmpty()) return EnterpriseResumeStatus.WAREHOUSE_NOT_FOUND;

        boolean funded = balanceOfPlayer(ownerId).compareTo(cycleCost) >= 0;
        final EnterpriseRecipe progressedRecipe;
        try {
            progressedRecipe = recipe.withOutputMultiplierBasisPoints(
                    enterprise.outputMultiplierBasisPoints());
        } catch (IllegalArgumentException | ArithmeticException exception) {
            enterprise.stop(EnterpriseState.StopReason.OUTPUT_FULL);
            markEnterpriseScheduleChanged();
            return EnterpriseResumeStatus.OUTPUT_FULL;
        }
        EnterpriseProductionService.Result readiness =
                EnterpriseProductionService.preview(warehouse.get(), progressedRecipe);
        boolean inputsAvailable = readiness.rejection()
                != EnterpriseProductionService.Rejection.MISSING_INPUTS;
        boolean outputCapacityAvailable = readiness.rejection()
                != EnterpriseProductionService.Rejection.OUTPUT_CAPACITY;

        EnterpriseState.ResumeResult result = enterprise.resume(
                worldTime, funded, inputsAvailable, outputCapacityAvailable);
        if (result != EnterpriseState.ResumeResult.ALREADY_RUNNING) {
            markEnterpriseScheduleChanged();
        }
        return switch (result) {
            case RESUMED -> EnterpriseResumeStatus.RESUMED;
            case ALREADY_RUNNING -> EnterpriseResumeStatus.ALREADY_RUNNING;
            case UPGRADE_IN_PROGRESS -> EnterpriseResumeStatus.UPGRADE_IN_PROGRESS;
            case INSUFFICIENT_FUNDS -> EnterpriseResumeStatus.INSUFFICIENT_FUNDS;
            case MISSING_INPUTS -> EnterpriseResumeStatus.MISSING_INPUTS;
            case OUTPUT_FULL -> EnterpriseResumeStatus.OUTPUT_FULL;
        };
    }

    public enum EnterpriseResumeStatus {
        RESUMED,
        ALREADY_RUNNING,
        UPGRADE_IN_PROGRESS,
        INSUFFICIENT_FUNDS,
        MISSING_INPUTS,
        OUTPUT_FULL,
        ENTERPRISE_NOT_FOUND,
        WAREHOUSE_NOT_FOUND
    }

    public enum UpgradePurchaseResult {
        SUCCESS,
        ENTERPRISE_NOT_FOUND,
        NOT_AVAILABLE,
        INSUFFICIENT_FUNDS,
        MISSING_RESOURCES,
        INVALID_RESOURCE,
        INVALID_PLAN
    }

    /**
     * Completes due upgrades using persistent world time. Called at a bounded
     * cadence by the world ticker; no enterprise entities or chunk loads needed.
     */
    public int advanceEnterpriseUpgrades(long worldTime) {
        int completed = 0;
        for (EnterpriseState.Snapshot snapshot : enterprises.snapshot()) {
            java.util.Optional<EnterpriseState> current = enterprises.find(snapshot.id());
            if (current.isPresent() && current.get().completeUpgradeIfDue(worldTime)) {
                completed++;
            }
        }
        if (completed > 0) {
            markDirty();
        }
        return completed;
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
        nbt.putLong("market_period_index", marketPeriodIndex);

        NbtList accounts = new NbtList();
        for (Map.Entry<AccountId, Money> entry : ledger.snapshotBalances().entrySet()) {
            NbtCompound account = new NbtCompound();
            account.putString("id", entry.getKey().value());
            account.putLong("balance", entry.getValue().units());
            accounts.add(account);
        }
        nbt.put("accounts", accounts);

        NbtList starterGrants = new NbtList();
        starterGrantsIssued.stream().sorted().forEach(playerId -> {
            NbtCompound entry = new NbtCompound();
            entry.putString("player_id", playerId.toString());
            starterGrants.add(entry);
        });
        nbt.put("starter_grants_issued", starterGrants);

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

        nbt.putLong("market_signal_maximum", marketSignals.maximumPerGood());
        NbtList marketSignalsNbt = new NbtList();
        marketSignals.snapshot().forEach((goodId, signal) -> {
            NbtCompound entry = new NbtCompound();
            entry.putString("good_id", goodId);
            entry.putLong("demand", signal.demand());
            entry.putLong("supply", signal.supply());
            marketSignalsNbt.add(entry);
        });
        nbt.put("market_signals", marketSignalsNbt);

        if (marketPriceSnapshot != null) {
            nbt.putLong("market_price_revision", marketPriceSnapshot.revision());
            NbtList quotes = new NbtList();
            for (ru.econgrowth.economy.market.MarketQuote quote : marketPriceSnapshot.quotes()) {
                NbtCompound entry = new NbtCompound();
                entry.putString("good_id", quote.goodId());
                entry.putLong("unit_price", quote.unitPrice().units());
                entry.putLong("available_demand", quote.availableDemand());
                quotes.add(entry);
            }
            nbt.put("market_price_quotes", quotes);
            nbt.putBoolean("market_price_book_present", true);
        }

        NbtList procurementEntries = new NbtList();
        procurementSettings.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            NbtCompound setting = new NbtCompound();
            setting.putString("enterprise_id", entry.getKey().toString());
            setting.putBoolean("enabled", entry.getValue().enabled());
            setting.putBoolean("internal_supply_enabled", entry.getValue().internalSupplyEnabled());
            setting.putString("preferred_source_id", entry.getValue().preferredSourceEnterpriseId() == null
                    ? "" : entry.getValue().preferredSourceEnterpriseId().toString());
            setting.putBoolean("fallback_sources_enabled", entry.getValue().fallbackSourcesEnabled());
            setting.putInt("donor_reserve_cycles", entry.getValue().donorReserveCycles());
            setting.putLong("maximum_spend", entry.getValue().maximumSpendPerCycle().units());
            setting.putInt("target_cycles", entry.getValue().targetCycles());
            procurementEntries.add(setting);
        });
        nbt.put("enterprise_procurement", procurementEntries);
        NbtList autoSaleEntries = new NbtList();
        autoSaleSettings.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            NbtCompound setting = new NbtCompound();
            setting.putString("enterprise_id", entry.getKey().toString());
            setting.putBoolean("enabled", entry.getValue().enabled());
            setting.putInt("reserve_per_good", entry.getValue().reservePerGood());
            setting.putInt("maximum_items_per_cycle", entry.getValue().maximumItemsPerCycle());
            autoSaleEntries.add(setting);
        });
        nbt.put("enterprise_auto_sale", autoSaleEntries);
        NbtList tariffEntries = new NbtList();
        enterpriseSaleTariffs.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            NbtCompound setting = new NbtCompound();
            setting.putString("enterprise_id", entry.getKey().toString());
            setting.putString("tariff", entry.getValue().id());
            tariffEntries.add(setting);
        });
        nbt.put("enterprise_sale_tariffs", tariffEntries);
        NbtList specializationEntries = new NbtList();
        enterpriseSpecializations.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            NbtCompound setting = new NbtCompound();
            setting.putString("enterprise_id", entry.getKey().toString());
            setting.putString("specialization", entry.getValue().id());
            specializationEntries.add(setting);
        });
        nbt.put("enterprise_specializations", specializationEntries);
        NbtList completedContracts = new NbtList();
        completedMarketContractDays.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            NbtCompound completed = new NbtCompound();
            completed.putString("player_id", entry.getKey().toString());
            completed.putLong("day", entry.getValue());
            completedContracts.add(completed);
        });
        nbt.put("completed_market_contracts", completedContracts);
        NbtList reputationEntries = new NbtList();
        marketReputations.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            var reputation = entry.getValue();
            NbtCompound saved = new NbtCompound();
            saved.putString("player_id", entry.getKey().toString());
            saved.putLong("points", reputation.points());
            saved.putLong("completed_contracts", reputation.completedContracts());
            saved.putInt("current_streak", reputation.currentStreak());
            saved.putLong("last_completed_day", reputation.lastCompletedDay());
            reputationEntries.add(saved);
        });
        nbt.put("market_reputations", reputationEntries);
        NbtList businessStatsEntries = new NbtList();
        enterpriseBusinessStats.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            EnterpriseBusinessStats stats = entry.getValue();
            NbtCompound saved = new NbtCompound();
            saved.putString("enterprise_id", entry.getKey().toString());
            saved.putLong("completed_cycles", stats.completedCycles());
            saved.putLong("produced_items", stats.producedItems());
            saved.putLong("production_cost", stats.productionCostUnits());
            saved.putLong("procurement_cost", stats.procurementCostUnits());
            saved.putLong("sold_items", stats.soldItems());
            saved.putLong("gross_sales", stats.grossSalesUnits());
            saved.putLong("commissions", stats.commissionUnits());
            businessStatsEntries.add(saved);
        });
        nbt.put("enterprise_business_stats", businessStatsEntries);
        NbtList enterpriseEntries = new NbtList();
        for (EnterpriseState.Snapshot enterprise : enterprises.snapshot()) {
            NbtCompound entry = new NbtCompound();
            entry.putString("id", enterprise.id().toString());
            entry.putString("owner_id", enterprise.ownerId().toString());
            entry.putString("definition_id", enterprise.definitionId());
            entry.putInt("level", enterprise.level());
            entry.putLong("cycle_duration_ticks", enterprise.cycleDurationTicks());
            entry.putInt("output_multiplier_bps", enterprise.outputMultiplierBasisPoints());
            entry.putString("status", enterprise.status().name());
            if (enterprise.stopReason() != null) {
                entry.putString("stop_reason", enterprise.stopReason().name());
            }
            entry.putLong("next_cycle_tick", enterprise.nextCycleTick());
            EnterpriseState.Upgrade upgrade = enterprise.upgrade();
            if (upgrade != null) {
                EnterpriseUpgradePlan plan = upgrade.plan();
                entry.putBoolean("upgrade_present", true);
                entry.putInt("upgrade_target_level", plan.targetLevel());
                entry.putLong("upgrade_duration_ticks", plan.durationTicks());
                entry.putLong("upgrade_cycle_duration_ticks", plan.nextCycleDurationTicks());
                entry.putInt("upgrade_output_multiplier_bps", plan.outputMultiplierBasisPoints());
                entry.putLong("upgrade_money_cost", plan.moneyCost().units());
                entry.putLong("upgrade_completes_at", upgrade.completesAtServerTick());
                NbtList resourceCosts = new NbtList();
                plan.resourceCosts().forEach((resourceId, quantity) -> {
                    NbtCompound resource = new NbtCompound();
                    resource.putString("id", resourceId);
                    resource.putLong("quantity", quantity);
                    resourceCosts.add(resource);
                });
                entry.put("upgrade_resources", resourceCosts);
            }
            enterpriseEntries.add(entry);
        }
        nbt.put("enterprises", enterpriseEntries);

        NbtList warehouseEntries = new NbtList();
        var registryOps = RegistryOps.of(NbtOps.INSTANCE, registries);
        enterpriseWarehouses.forEach((enterpriseId, warehouse) -> {
            NbtCompound warehouseEntry = new NbtCompound();
            warehouseEntry.putString("enterprise_id", enterpriseId.toString());
            NbtList stacks = new NbtList();
            for (ItemStack stack : warehouse.snapshot()) {
                stacks.add(stack.isEmpty()
                        ? new NbtCompound()
                        : ItemStack.CODEC.encodeStart(registryOps, stack).getOrThrow());
            }
            warehouseEntry.put("slots", stacks);
            warehouseEntries.add(warehouseEntry);
        });
        nbt.put("enterprise_warehouses", warehouseEntries);

        NbtList procurementHistory = new NbtList();
        for (ProcurementEvent event : procurementEvents) {
            NbtCompound entry = new NbtCompound();
            entry.putString("owner_id", event.ownerId().toString());
            entry.putString("enterprise_id", event.enterpriseId().toString());
            entry.putLong("world_time", event.worldTime());
            entry.putLong("purchased_items", event.purchasedItems());
            entry.putLong("spent", event.spent().units());
            entry.putString("stop", event.stop().name());
            procurementHistory.add(entry);
        }
        nbt.put("enterprise_procurement_history", procurementHistory);

        NbtList procurementCooldowns = new NbtList();
        procurementNextAllowedTick.forEach((enterpriseId, nextAllowedTick) -> {
            NbtCompound entry = new NbtCompound();
            entry.putString("enterprise_id", enterpriseId.toString());
            entry.putLong("next_allowed_tick", nextAllowedTick);
            procurementCooldowns.add(entry);
        });
        nbt.put("enterprise_procurement_cooldowns", procurementCooldowns);

        if (marketPeriod != null) {
            MarketPeriod.Snapshot marketSnapshot = marketPeriod.snapshot();
            nbt.putLong("market_cash_remaining", marketSnapshot.remainingCashBudget().units());
            NbtList marketDemand = new NbtList();
            marketSnapshot.remainingDemand().forEach((goodId, remaining) -> {
                NbtCompound entry = new NbtCompound();
                entry.putString("good_id", goodId);
                entry.putLong("remaining", remaining);
                marketDemand.add(entry);
            });
            nbt.put("market_demand", marketDemand);
            nbt.putBoolean("market_period_present", true);
        }
        return nbt;
    }

    static EconomyState fromNbt(
            NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        int version = nbt.getInt("data_version");
        if (version < 1 || version > DATA_VERSION) {
            throw new IllegalStateException("Unsupported EconGrowth data version: " + version);
        }

        EconomyState state = new EconomyState();
        if (version >= 9) {
            long savedPeriodIndex = nbt.getLong("market_period_index");
            if (savedPeriodIndex < -1) throw new IllegalStateException("Invalid market period index");
            state.marketPeriodIndex = savedPeriodIndex;
        }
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

        if (version >= 8) {
            NbtList starterGrants = nbt.getList("starter_grants_issued", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < starterGrants.size(); i++) {
                UUID playerId = UUID.fromString(starterGrants.getCompound(i).getString("player_id"));
                if (!balances.containsKey(accountId(playerId)) || !state.starterGrantsIssued.add(playerId)) {
                    throw new IllegalStateException("Invalid or duplicate starter grant record: " + playerId);
                }
            }
        } else {
            // Before data version 8, player accounts were created together with the
            // earlier development starter grant, but the grant ledger was not stored.
            // Treat every legacy player account as already granted so migration never
            // issues a second onboarding payment on the next login.
            migrateLegacyStarterGrants(balances, state.starterGrantsIssued);
        }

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

        if (version >= 7) {
            long maximumSignal = nbt.getLong("market_signal_maximum");
            NbtList signalEntries = nbt.getList("market_signals", NbtElement.COMPOUND_TYPE);
            Map<String, MarketSignals.Signal> signalSnapshot = new HashMap<>();
            for (int i = 0; i < signalEntries.size(); i++) {
                NbtCompound entry = signalEntries.getCompound(i);
                String goodId = entry.getString("good_id");
                MarketSignals.Signal signal = new MarketSignals.Signal(
                        entry.getLong("demand"), entry.getLong("supply"));
                if (signalSnapshot.putIfAbsent(goodId, signal) != null) {
                    throw new IllegalStateException("Duplicate persisted market signal: " + goodId);
                }
            }
            try {
                state.marketSignals = MarketSignals.fromSnapshot(maximumSignal, signalSnapshot);
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid persisted market signals", exception);
            }
        }

        if (version >= 5) {
            NbtList enterpriseEntries = nbt.getList("enterprises", NbtElement.COMPOUND_TYPE);
            java.util.List<EnterpriseState.Snapshot> enterpriseSnapshots = new java.util.ArrayList<>();
            java.util.Set<UUID> enterpriseIds = new java.util.HashSet<>();
            for (int i = 0; i < enterpriseEntries.size(); i++) {
                NbtCompound entry = enterpriseEntries.getCompound(i);
                try {
                    UUID id = UUID.fromString(entry.getString("id"));
                    UUID ownerId = UUID.fromString(entry.getString("owner_id"));
                    String definitionId = entry.getString("definition_id");
                    int level = entry.getInt("level");
                    long cycleDurationTicks = entry.getLong("cycle_duration_ticks");
                    int outputMultiplierBasisPoints = entry.getInt("output_multiplier_bps");
                    EnterpriseState.Status status = EnterpriseState.Status.valueOf(entry.getString("status"));
                    String reasonValue = entry.getString("stop_reason");
                    EnterpriseState.StopReason reason = reasonValue.isBlank()
                            ? null : EnterpriseState.StopReason.valueOf(reasonValue);
                    long nextCycleTick = entry.getLong("next_cycle_tick");
                    EnterpriseState.Upgrade upgrade = null;
                    if (entry.getBoolean("upgrade_present")) {
                        NbtList resourceEntries = entry.getList("upgrade_resources", NbtElement.COMPOUND_TYPE);
                        Map<String, Long> resourceCosts = new HashMap<>();
                        for (int j = 0; j < resourceEntries.size(); j++) {
                            NbtCompound resource = resourceEntries.getCompound(j);
                            String resourceId = resource.getString("id");
                            long quantity = resource.getLong("quantity");
                            if (resourceCosts.putIfAbsent(resourceId, quantity) != null) {
                                throw new IllegalStateException("Duplicate enterprise upgrade resource");
                            }
                        }
                        EnterpriseUpgradePlan plan = new EnterpriseUpgradePlan(
                                entry.getInt("upgrade_target_level"),
                                entry.getLong("upgrade_duration_ticks"),
                                entry.getLong("upgrade_cycle_duration_ticks"),
                                entry.getInt("upgrade_output_multiplier_bps"),
                                Money.of(entry.getLong("upgrade_money_cost")),
                                resourceCosts);
                        upgrade = new EnterpriseState.Upgrade(
                                plan, entry.getLong("upgrade_completes_at"));
                    }
                    if (!enterpriseIds.add(id)) {
                        throw new IllegalStateException("Duplicate persisted enterprise id: " + id);
                    }
                    enterpriseSnapshots.add(new EnterpriseState.Snapshot(
                            id, ownerId, definitionId, level, cycleDurationTicks,
                            outputMultiplierBasisPoints, status, reason, nextCycleTick, upgrade));
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise state", exception);
                }
            }
            try {
                state.enterprises = EnterpriseRegistry.fromSnapshot(enterpriseSnapshots);
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid persisted enterprise registry", exception);
            }
        }

        if (version >= 6) {
            NbtList warehouseEntries = nbt.getList("enterprise_warehouses", NbtElement.COMPOUND_TYPE);
            var registryOps = RegistryOps.of(NbtOps.INSTANCE, registries);
            for (int i = 0; i < warehouseEntries.size(); i++) {
                NbtCompound entry = warehouseEntries.getCompound(i);
                UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                if (state.enterprises.find(enterpriseId).isEmpty()
                        || state.enterpriseWarehouses.containsKey(enterpriseId)) {
                    throw new IllegalStateException("Warehouse references a missing or duplicate enterprise");
                }
                NbtList stacks = entry.getList("slots", NbtElement.COMPOUND_TYPE);
                if (stacks.isEmpty() || stacks.size() > 256) {
                    throw new IllegalStateException("Invalid persisted enterprise warehouse size");
                }
                EnterpriseWarehouse warehouse = new EnterpriseWarehouse(stacks.size());
                java.util.List<ItemStack> decoded = new java.util.ArrayList<>(stacks.size());
                for (int slot = 0; slot < stacks.size(); slot++) {
                    final int slotIndex = slot;
                    NbtCompound stackNbt = stacks.getCompound(slot);
                    if (stackNbt.isEmpty()) {
                        decoded.add(ItemStack.EMPTY);
                    } else {
                        ItemStack stack = ItemStack.CODEC.parse(registryOps, stackNbt)
                                .resultOrPartial(message -> LOGGER.error(
                                        "Failed to decode enterprise warehouse item: enterprise={}, slot={}, error={}",
                                        enterpriseId, slotIndex, message))
                                .orElseThrow(() -> new IllegalStateException(
                                        "Invalid item stack in enterprise warehouse "
                                                + enterpriseId + " slot " + slotIndex));
                        if (stack.isEmpty()) {
                            throw new IllegalStateException("Unexpected empty encoded item stack");
                        }
                        decoded.add(stack);
                    }
                }
                warehouse.restore(decoded);
                state.enterpriseWarehouses.put(enterpriseId, warehouse);
            }
        }

        if (version >= 10) {
            NbtList settings = nbt.getList("enterprise_procurement", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < settings.size(); i++) {
                NbtCompound entry = settings.getCompound(i);
                try {
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    long maximumSpend = entry.getLong("maximum_spend");
                    int targetCycles = entry.getInt("target_cycles");
                    boolean marketProcurementEnabled = entry.getBoolean("enabled");
                    boolean internalSupplyEnabled = version >= 15
                            ? entry.getBoolean("internal_supply_enabled") : marketProcurementEnabled;
                    UUID preferredSource = version >= 16 && !entry.getString("preferred_source_id").isBlank()
                            ? UUID.fromString(entry.getString("preferred_source_id")) : null;
                    boolean fallbackSourcesEnabled = version < 17
                            || entry.getBoolean("fallback_sources_enabled");
                    int donorReserveCycles = version >= 18 ? entry.getInt("donor_reserve_cycles") : 1;
                    var setting = new ru.econgrowth.economy.enterprise.EnterpriseProcurementSettings(
                            marketProcurementEnabled, internalSupplyEnabled, Money.of(maximumSpend),
                            targetCycles, preferredSource, fallbackSourcesEnabled, donorReserveCycles);
                    if (state.enterprises.find(enterpriseId).isEmpty() || maximumSpend < 0
                            || (preferredSource != null && (preferredSource.equals(enterpriseId)
                            || state.enterprises.findOwned(state.enterprises.find(enterpriseId)
                                    .orElseThrow().ownerId(), preferredSource).isEmpty()))
                            || state.procurementSettings.putIfAbsent(enterpriseId, setting) != null) {
                        throw new IllegalStateException("Invalid or duplicate enterprise procurement setting");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise procurement setting", exception);
                }
            }
        }
        if (version >= 14) {
            NbtList entries = nbt.getList("enterprise_business_stats", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < entries.size(); i++) {
                NbtCompound entry = entries.getCompound(i);
                try {
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    EnterpriseBusinessStats stats = new EnterpriseBusinessStats(
                            entry.getLong("completed_cycles"), entry.getLong("produced_items"),
                            entry.getLong("production_cost"), entry.getLong("procurement_cost"),
                            entry.getLong("sold_items"), entry.getLong("gross_sales"),
                            entry.getLong("commissions"));
                    if (state.enterprises.find(enterpriseId).isEmpty()
                            || state.enterpriseBusinessStats.putIfAbsent(enterpriseId, stats) != null) {
                        throw new IllegalStateException("Invalid or duplicate enterprise business statistics");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise business statistics", exception);
                }
            }
        }
        if (version >= 13) {
            NbtList settings = nbt.getList("enterprise_auto_sale", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < settings.size(); i++) {
                NbtCompound entry = settings.getCompound(i);
                try {
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    EnterpriseAutoSaleSettings setting = new EnterpriseAutoSaleSettings(
                            entry.getBoolean("enabled"), entry.getInt("reserve_per_good"),
                            entry.getInt("maximum_items_per_cycle"));
                    if (state.enterprises.find(enterpriseId).isEmpty()
                            || state.autoSaleSettings.putIfAbsent(enterpriseId, setting) != null) {
                        throw new IllegalStateException("Invalid or duplicate enterprise auto-sale setting");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise auto-sale setting", exception);
                }
            }
        }
        if (version >= 19) {
            NbtList settings = nbt.getList("enterprise_sale_tariffs", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < settings.size(); i++) {
                NbtCompound entry = settings.getCompound(i);
                try {
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    var tariff = ru.econgrowth.economy.enterprise.EnterpriseSaleTariff
                            .fromId(entry.getString("tariff")).orElse(null);
                    if (tariff == null || state.enterprises.find(enterpriseId).isEmpty()
                            || state.enterpriseSaleTariffs.putIfAbsent(enterpriseId, tariff) != null) {
                        throw new IllegalStateException("Invalid or duplicate enterprise direct-sale tariff");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise direct-sale tariff", exception);
                }
            }
        }
        if (version >= 21) {
            NbtList completed = nbt.getList("completed_market_contracts", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < completed.size(); i++) {
                NbtCompound entry = completed.getCompound(i);
                try {
                    UUID playerId = UUID.fromString(entry.getString("player_id"));
                    long day = entry.getLong("day");
                    if (day < 0 || !state.ledger.hasAccount(accountId(playerId))
                            || state.completedMarketContractDays.putIfAbsent(playerId, day) != null) {
                        throw new IllegalStateException("Invalid or duplicate completed market contract");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted completed market contract", exception);
                }
            }
        }

        if (version >= 22) {
            NbtList entries = nbt.getList("market_reputations", NbtElement.COMPOUND_TYPE);
            if (entries.size() > 100_000) {
                throw new IllegalStateException("Too many persisted market reputation records");
            }
            for (int i = 0; i < entries.size(); i++) {
                NbtCompound entry = entries.getCompound(i);
                try {
                    UUID playerId = UUID.fromString(entry.getString("player_id"));
                    var reputation = new ru.econgrowth.economy.market.MarketReputation(
                            entry.getLong("points"), entry.getLong("completed_contracts"),
                            entry.getInt("current_streak"), entry.getLong("last_completed_day"));
                    if (!state.ledger.hasAccount(accountId(playerId))
                            || reputation.completedContracts() == 0
                            || reputation.lastCompletedDay() < 0
                            || state.marketReputations.putIfAbsent(playerId, reputation) != null) {
                        throw new IllegalStateException("Invalid or duplicate market reputation");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted market reputation", exception);
                }
            }
        }

        if (version >= 20) {
            NbtList settings = nbt.getList("enterprise_specializations", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < settings.size(); i++) {
                NbtCompound entry = settings.getCompound(i);
                try {
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    var specialization = ru.econgrowth.economy.enterprise.EnterpriseSpecialization
                            .fromId(entry.getString("specialization")).orElse(null);
                    var enterprise = state.enterprises.find(enterpriseId).orElse(null);
                    if (specialization == null || enterprise == null || enterprise.level() < 2
                            || state.enterpriseSpecializations.putIfAbsent(enterpriseId, specialization) != null) {
                        throw new IllegalStateException("Invalid or duplicate enterprise specialization");
                    }
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted enterprise specialization", exception);
                }
            }
        }

        if (version >= 11) {
            NbtList history = nbt.getList("enterprise_procurement_history", NbtElement.COMPOUND_TYPE);
            if (history.size() > MAX_PROCUREMENT_EVENTS) {
                throw new IllegalStateException("Too many persisted procurement history events");
            }
            for (int i = 0; i < history.size(); i++) {
                NbtCompound entry = history.getCompound(i);
                try {
                    UUID ownerId = UUID.fromString(entry.getString("owner_id"));
                    UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                    long worldTime = entry.getLong("world_time");
                    long purchasedItems = entry.getLong("purchased_items");
                    long spent = entry.getLong("spent");
                    ProcurementStop stop = ProcurementStop.valueOf(entry.getString("stop"));
                    if (state.enterprises.find(enterpriseId)
                            .filter(enterprise -> enterprise.ownerId().equals(ownerId)).isEmpty()
                            || worldTime < 0 || purchasedItems < 0 || spent < 0) {
                        throw new IllegalStateException("Invalid procurement history event");
                    }
                    state.procurementEvents.addLast(new ProcurementEvent(
                            ownerId, enterpriseId, worldTime, purchasedItems, Money.of(spent), stop));
                } catch (IllegalArgumentException | NullPointerException exception) {
                    throw new IllegalStateException("Invalid persisted procurement history", exception);
                }
            }
        }

        if (version >= 12) {
            NbtList cooldowns = nbt.getList("enterprise_procurement_cooldowns", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < cooldowns.size(); i++) {
                NbtCompound entry = cooldowns.getCompound(i);
                UUID enterpriseId = UUID.fromString(entry.getString("enterprise_id"));
                long nextAllowedTick = entry.getLong("next_allowed_tick");
                if (state.enterprises.find(enterpriseId).isEmpty() || nextAllowedTick < 0
                        || state.procurementNextAllowedTick.putIfAbsent(enterpriseId, nextAllowedTick) != null) {
                    throw new IllegalStateException("Invalid or duplicate enterprise procurement cooldown");
                }
            }
        }

        if (version >= 4 && nbt.getBoolean("market_price_book_present")) {
            long revision = nbt.getLong("market_price_revision");
            NbtList quoteEntries = nbt.getList("market_price_quotes", NbtElement.COMPOUND_TYPE);
            java.util.List<ru.econgrowth.economy.market.MarketQuote> quotes = new java.util.ArrayList<>();
            java.util.Set<String> seenGoods = new java.util.HashSet<>();
            for (int i = 0; i < quoteEntries.size(); i++) {
                NbtCompound entry = quoteEntries.getCompound(i);
                String goodId = entry.getString("good_id");
                long unitPrice = entry.getLong("unit_price");
                long demand = entry.getLong("available_demand");
                if (goodId.isBlank() || !goodId.contains(":") || unitPrice <= 0 || demand < 0
                        || !seenGoods.add(goodId)) {
                    throw new IllegalStateException("Invalid persisted market quote");
                }
                quotes.add(new ru.econgrowth.economy.market.MarketQuote(
                        goodId, Money.of(unitPrice), demand));
            }
            try {
                state.marketPriceSnapshot = new MarketPriceBook.Snapshot(revision, quotes);
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid persisted market price book", exception);
            }
        }

        if (version >= 3 && nbt.getBoolean("market_period_present")) {
            long cashRemaining = nbt.getLong("market_cash_remaining");
            if (cashRemaining < 0) {
                throw new IllegalStateException("Negative persisted market cash budget");
            }
            NbtList demandEntries = nbt.getList("market_demand", NbtElement.COMPOUND_TYPE);
            Map<String, Long> remainingDemand = new HashMap<>();
            for (int i = 0; i < demandEntries.size(); i++) {
                NbtCompound entry = demandEntries.getCompound(i);
                String goodId = entry.getString("good_id");
                long remaining = entry.getLong("remaining");
                if (goodId.isBlank() || !goodId.contains(":") || remaining < 0
                        || remainingDemand.putIfAbsent(goodId, remaining) != null) {
                    throw new IllegalStateException("Invalid persisted market demand entry");
                }
            }
            try {
                state.marketPeriod = MarketPeriod.fromSnapshot(
                        new MarketPeriod.Snapshot(remainingDemand, Money.of(cashRemaining)));
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid persisted market period", exception);
            }
        }
        return state;
    }

    /**
     * Legacy saves predate the persisted grant ledger. Preserve non-zero legacy
     * player accounts without paying them again; zero-balance accounts remain
     * eligible for the explicitly approved first-beta onboarding grant.
     */
    static void migrateLegacyStarterGrants(
            Map<AccountId, Money> balances, Set<UUID> grantedPlayers) {
        for (Map.Entry<AccountId, Money> entry : balances.entrySet()) {
            String value = entry.getKey().value();
            if (!value.startsWith("player:")) continue;
            try {
                UUID playerId = UUID.fromString(value.substring("player:".length()));
                if (!entry.getValue().isZero()) {
                    grantedPlayers.add(playerId);
                }
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid legacy player account id: " + value, exception);
            }
        }
    }

    private static AccountId accountId(UUID playerId) {
        return new AccountId("player:" + playerId);
    }
}


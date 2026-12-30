package ru.econgrowth.economy.market;

import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Minecraft inventory boundary for ordinary player market sales.
 *
 * <p>Only the player's main inventory is sellable; armor and offhand slots
 * are intentionally excluded. The complete quantity is preflighted before
 * the economic transaction, then removed on the same logical server thread
 * only after the market accepts and pays for the sale.</p>
 */
public final class InventoryMarketSaleService {
    private InventoryMarketSaleService() {
    }

    public static Result sell(
            ServerPlayerEntity player,
            EconomyState economy,
            MinecraftGoodAdapter goods,
            MarketPriceBook prices,
            MarketPeriod marketPeriod,
            CommissionPolicy commissionPolicy,
            long quantity,
            long inGameDay) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(economy, "economy");
        Objects.requireNonNull(goods, "goods");
        Objects.requireNonNull(prices, "prices");
        Objects.requireNonNull(marketPeriod, "marketPeriod");
        Objects.requireNonNull(commissionPolicy, "commissionPolicy");

        if (quantity <= 0) {
            return Result.rejected(Rejection.INVALID_QUANTITY);
        }

        // Resolve the item from the player's selected main-hand stack.
        ItemStack selected = player.getMainHandStack();
        if (selected.isEmpty()) {
            return Result.rejected(Rejection.UNSUPPORTED_ITEM);
        }
        // Keep an immutable comparison prototype: the selected stack itself
        // may be one of the stacks removed during the commit phase.
        ItemStack prototype = selected.copy();
        GoodDefinition good = goods.resolve(prototype).orElse(null);
        if (good == null) {
            return Result.rejected(Rejection.UNSUPPORTED_ITEM);
        }

        MarketQuote quote = prices.quote(good.id()).orElse(null);
        if (quote == null) {
            return Result.rejected(Rejection.NO_QUOTE);
        }
        if (quantity > quote.availableDemand()) {
            return Result.rejected(Rejection.QUOTE_DEMAND_LIMIT);
        }

        List<SlotRemoval> removals = new ArrayList<>();
        long remaining = quantity;
        for (int slot = 0; slot < player.getInventory().main.size() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().main.get(slot);
            if (stack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(prototype, stack)) {
                continue;
            }
            int take = (int) Math.min(remaining, stack.getCount());
            removals.add(new SlotRemoval(slot, take));
            remaining -= take;
        }
        if (remaining > 0) {
            return Result.rejected(Rejection.INSUFFICIENT_ITEMS);
        }

        // Remove first, then perform the economic commit. If the transaction is
        // rejected, restore exact stack snapshots to their original slots.
        // This method is server-thread confined, so no other inventory action
        // can interleave between preflight, removal and rollback.
        List<RemovedStack> removedStacks = new ArrayList<>();
        for (SlotRemoval removal : removals) {
            ItemStack current = player.getInventory().getStack(removal.slot());
            if (current.getCount() < removal.count()
                    || !ItemStack.areItemsAndComponentsEqual(prototype, current)) {
                restore(player, removedStacks);
                return Result.rejected(Rejection.INVENTORY_CHANGED);
            }
            ItemStack removed = player.getInventory().removeStack(removal.slot(), removal.count());
            if (removed.getCount() != removal.count()
                    || !ItemStack.areItemsAndComponentsEqual(prototype, removed)) {
                removedStacks.add(new RemovedStack(removal.slot(), removed));
                restore(player, removedStacks);
                return Result.rejected(Rejection.INVENTORY_CHANGED);
            }
            removedStacks.add(new RemovedStack(removal.slot(), removed));
        }

        MarketTradeService.SaleResult sale = economy.sellPlayerGoodsToMarket(
                player.getUuid(), marketPeriod, good.id(), quantity,
                quote.unitPrice(), commissionPolicy, inGameDay);
        if (!sale.accepted()) {
            restore(player, removedStacks);
            return Result.rejected(map(sale.rejection()));
        }

        player.getInventory().markDirty();
        return Result.accepted(sale);
    }

    /**
     * Produces a non-mutating preview for the selected good in the player's
     * main hand. The preview checks the actual main-inventory quantity and
     * current world market limits; it never reserves stock or changes balances.
     */
    public static PreviewResult preview(
            ServerPlayerEntity player,
            EconomyState economy,
            MinecraftGoodAdapter goods,
            MarketPriceBook prices,
            MarketPeriod marketPeriod,
            CommissionPolicy commissionPolicy,
            long quantity) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(economy, "economy");
        Objects.requireNonNull(goods, "goods");
        Objects.requireNonNull(prices, "prices");
        Objects.requireNonNull(marketPeriod, "marketPeriod");
        Objects.requireNonNull(commissionPolicy, "commissionPolicy");

        if (quantity <= 0) {
            return PreviewResult.rejected(Rejection.INVALID_QUANTITY);
        }
        ItemStack selected = player.getMainHandStack();
        if (selected.isEmpty()) {
            return PreviewResult.rejected(Rejection.UNSUPPORTED_ITEM);
        }
        ItemStack prototype = selected.copy();
        GoodDefinition good = goods.resolve(prototype).orElse(null);
        if (good == null) {
            return PreviewResult.rejected(Rejection.UNSUPPORTED_ITEM);
        }
        MarketQuote quote = prices.quote(good.id()).orElse(null);
        if (quote == null) {
            return PreviewResult.rejected(Rejection.NO_QUOTE);
        }

        long availableItems = 0;
        for (ItemStack stack : player.getInventory().main) {
            if (!stack.isEmpty() && ItemStack.areItemsAndComponentsEqual(prototype, stack)) {
                availableItems = Math.min(Long.MAX_VALUE, availableItems + stack.getCount());
            }
        }
        if (quantity > availableItems) {
            return PreviewResult.rejected(Rejection.INSUFFICIENT_ITEMS);
        }

        MarketSalePreview.Result calculation = MarketSalePreview.calculate(
                quote, marketPeriod, commissionPolicy,
                economy.turnoverOf(ru.econgrowth.economy.commission.RollingTurnover.Category.MANUAL_MARKET_SALE),
                quantity);
        if (!calculation.accepted()) {
            return PreviewResult.rejected(switch (calculation.rejection()) {
                case INVALID_QUANTITY -> Rejection.INVALID_QUANTITY;
                case DEMAND_LIMIT -> Rejection.DEMAND_LIMIT;
                case CASH_BUDGET -> Rejection.MARKET_CASH_LIMIT;
                case AMOUNT_OVERFLOW -> Rejection.AMOUNT_OVERFLOW;
            });
        }
        return PreviewResult.accepted(good.id(), calculation);
    }

    private static void restore(ServerPlayerEntity player, List<RemovedStack> removedStacks) {
        for (int i = removedStacks.size() - 1; i >= 0; i--) {
            RemovedStack removed = removedStacks.get(i);
            ItemStack current = player.getInventory().getStack(removed.slot());
            if (current.isEmpty()) {
                player.getInventory().setStack(removed.slot(), removed.stack());
            } else if (ItemStack.areItemsAndComponentsEqual(current, removed.stack())
                    && current.getCount() + removed.stack().getCount() <= current.getMaxCount()) {
                current.increment(removed.stack().getCount());
            } else {
                throw new IllegalStateException("Cannot restore inventory after rejected market sale");
            }
        }
        player.getInventory().markDirty();
    }

    private static Rejection map(MarketTradeService.Rejection rejection) {
        return switch (rejection) {
            case INVALID_REQUEST, WAREHOUSE_NOT_FOUND, INSUFFICIENT_STOCK, MARKET_UNAVAILABLE
                    -> Rejection.INVALID_REQUEST;
            case ACCOUNT_NOT_FOUND -> Rejection.ACCOUNT_NOT_READY;
            case NO_MARKET_DEMAND -> Rejection.NO_DEMAND;
            case DEMAND_LIMIT -> Rejection.DEMAND_LIMIT;
            case CASH_BUDGET -> Rejection.MARKET_CASH_LIMIT;
            case AMOUNT_OVERFLOW -> Rejection.AMOUNT_OVERFLOW;
        };
    }

    private record SlotRemoval(int slot, int count) {
    }

    private record RemovedStack(int slot, ItemStack stack) {
    }

    public enum Rejection {
        INVALID_QUANTITY,
        UNSUPPORTED_ITEM,
        NO_QUOTE,
        QUOTE_DEMAND_LIMIT,
        INSUFFICIENT_ITEMS,
        INVENTORY_CHANGED,
        ACCOUNT_NOT_READY,
        NO_DEMAND,
        DEMAND_LIMIT,
        MARKET_CASH_LIMIT,
        AMOUNT_OVERFLOW,
        INVALID_REQUEST
    }

    public record PreviewResult(
            boolean accepted, String goodId, MarketSalePreview.Result preview, Rejection rejection) {
        private static PreviewResult accepted(String goodId, MarketSalePreview.Result preview) {
            return new PreviewResult(true, goodId, preview, null);
        }

        private static PreviewResult rejected(Rejection rejection) {
            return new PreviewResult(false, null, null, rejection);
        }
    }

    public record Result(boolean accepted, MarketTradeService.SaleResult sale, Rejection rejection) {
        private static Result accepted(MarketTradeService.SaleResult sale) {
            return new Result(true, sale, null);
        }

        private static Result rejected(Rejection rejection) {
            return new Result(false, null, rejection);
        }
    }
}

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
        GoodDefinition good = goods.resolve(selected).orElse(null);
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
            if (stack.isEmpty() || !ItemStack.areItemsAndComponentsEqual(selected, stack)) {
                continue;
            }
            int take = (int) Math.min(remaining, stack.getCount());
            removals.add(new SlotRemoval(slot, take));
            remaining -= take;
        }
        if (remaining > 0) {
            return Result.rejected(Rejection.INSUFFICIENT_ITEMS);
        }

        MarketTradeService.SaleResult sale = economy.sellPlayerGoodsToMarket(
                player.getUuid(), marketPeriod, good.id(), quantity,
                quote.unitPrice(), commissionPolicy, inGameDay);
        if (!sale.accepted()) {
            return Result.rejected(map(sale.rejection()));
        }

        // Inventory has not yielded between preflight and commit: this method
        // is called synchronously on the server thread.
        for (SlotRemoval removal : removals) {
            ItemStack removed = player.getInventory().removeStack(removal.slot(), removal.count());
            if (removed.getCount() != removal.count()
                    || !ItemStack.areItemsAndComponentsEqual(selected, removed)) {
                throw new IllegalStateException(
                        "Player inventory changed during an atomic market sale");
            }
        }
        player.getInventory().markDirty();
        return Result.accepted(sale);
    }

    private static Rejection map(MarketTradeService.Rejection rejection) {
        return switch (rejection) {
            case INVALID_REQUEST -> Rejection.INVALID_REQUEST;
            case ACCOUNT_NOT_FOUND -> Rejection.ACCOUNT_NOT_READY;
            case NO_MARKET_DEMAND -> Rejection.NO_DEMAND;
            case DEMAND_LIMIT -> Rejection.DEMAND_LIMIT;
            case CASH_BUDGET -> Rejection.MARKET_CASH_LIMIT;
            case AMOUNT_OVERFLOW -> Rejection.AMOUNT_OVERFLOW;
        };
    }

    private record SlotRemoval(int slot, int count) {
    }

    public enum Rejection {
        INVALID_QUANTITY,
        UNSUPPORTED_ITEM,
        NO_QUOTE,
        QUOTE_DEMAND_LIMIT,
        INSUFFICIENT_ITEMS,
        ACCOUNT_NOT_READY,
        NO_DEMAND,
        DEMAND_LIMIT,
        MARKET_CASH_LIMIT,
        AMOUNT_OVERFLOW,
        INVALID_REQUEST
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

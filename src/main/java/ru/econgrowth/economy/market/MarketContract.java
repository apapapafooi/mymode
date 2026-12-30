package ru.econgrowth.economy.market;

import ru.econgrowth.economy.money.Money;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Deterministic per-player daily delivery order, derived only from the stable goods catalogue. */
public record MarketContract(long day, String goodId, String itemId, long quantity, Money reward) {
    public MarketContract {
        if (day < 0 || goodId == null || !goodId.contains(":")
                || itemId == null || !itemId.contains(":")
                || quantity <= 0 || quantity > 256 || reward == null || reward.isZero()) {
            throw new IllegalArgumentException("Invalid market contract");
        }
    }

    public MarketContract withReward(Money adjustedReward) {
        return new MarketContract(day, goodId, itemId, quantity, adjustedReward);
    }

    public static MarketContract generate(UUID playerId, long day, MarketPriceBook.Snapshot prices) {
        if (playerId == null || day < 0 || prices == null) throw new IllegalArgumentException("Invalid contract inputs");
        List<GoodDefinition> goods = CoreGoodCatalog.catalog().all().stream()
                .sorted(Comparator.comparing(GoodDefinition::id)).toList();
        long seed = playerId.getMostSignificantBits() ^ Long.rotateLeft(playerId.getLeastSignificantBits(), 17)
                ^ (day * 0x9E3779B97F4A7C15L);
        int start = Math.floorMod(Long.hashCode(seed), goods.size());
        for (int offset = 0; offset < goods.size(); offset++) {
            GoodDefinition good = goods.get((start + offset) % goods.size());
            MarketQuote quote = prices.quotes().stream()
                    .filter(candidate -> candidate.goodId().equals(good.id())).findFirst().orElse(null);
            if (quote == null || quote.unitPrice().isZero()) continue;
            long quantity = 16L + Math.floorMod(Long.rotateRight(seed, offset % 63), 4) * 16L;
            long base = quote.unitPrice().multipliedBy(quantity).units();
            long reward = Math.addExact(base, Math.max(1L, Math.multiplyExact(base, 35L) / 100L));
            return new MarketContract(day, good.id(), good.itemId(), quantity, Money.of(reward));
        }
        throw new IllegalStateException("No priced goods available for daily contract");
    }
}

package ru.econgrowth.economy.market;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import ru.econgrowth.economy.commission.CommissionPolicy;
import ru.econgrowth.economy.money.Money;
import ru.econgrowth.persistence.EconomyState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Release global market policy. All values are server-owned and persisted
 * through EconomyState; work runs once per 12,000 world ticks, never per NPC.
 */
public final class BetaMarketService {
    public static final long PERIOD_TICKS = 12_000L;
    /** Tenfold market depth: both trade volume and abstract stock scale together. */
    private static final long MARKET_VOLUME_SCALE = 10L;
    private static final GoodCatalog GOODS = CoreGoodCatalog.catalog();
    private static final Map<String, GoodBalance> BALANCE = createBalance();
    private static final Map<String, MarketPriceUpdater.Policy> PRICE_POLICIES = createPricePolicies();
    private static final CommissionPolicy MANUAL_SALE_COMMISSION = new CommissionPolicy(
            List.of(
                    new CommissionPolicy.Tier(0, 400),
                    new CommissionPolicy.Tier(50_000, 375),
                    new CommissionPolicy.Tier(200_000, 350),
                    new CommissionPolicy.Tier(500_000, 300),
                    new CommissionPolicy.Tier(1_000_000, 250)),
            Money.of(1));
    /**
     * Default Economy tariff for direct enterprise sales. It deliberately does
     * not reuse the manual-market turnover schedule: enterprise tariffs are a
     * separate player-facing service choice and will be persisted per enterprise.
     */
    private static final CommissionPolicy ENTERPRISE_DIRECT_SALE_COMMISSION =
            new CommissionPolicy(List.of(new CommissionPolicy.Tier(0, 400)), Money.of(1));

    private BetaMarketService() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(BetaMarketService::tick);
    }

    public static CommissionPolicy manualSaleCommission() {
        return MANUAL_SALE_COMMISSION;
    }

    /** Default Economy tariff until the owner selects another enterprise tariff. */
    public static CommissionPolicy enterpriseDirectSaleCommission() {
        return ENTERPRISE_DIRECT_SALE_COMMISSION;
    }

    static java.util.Set<String> balancedGoodIds() {
        return java.util.Set.copyOf(BALANCE.keySet());
    }

    private static void tick(ServerWorld world) {
        if (!world.getRegistryKey().equals(World.OVERWORLD)) return;
        EconomyState economy = EconomyState.get(world.getServer());
        long worldTime = world.getTime();
        long currentPeriod = worldTime / PERIOD_TICKS;

        // Existing saves may contain an earlier, smaller commodity catalogue.
        // Backfill new quotes and demand buckets without resetting player prices,
        // consumed demand or the remaining shared cash budget.
        ensureCurrentCatalogue(economy);

        if (economy.marketPeriod() == null) {
            economy.replaceMarketPeriod(new MarketPeriod(allowances(economy), marketBudget(economy)));
            recordBaselineSignals(economy);
            economy.setMarketPeriodIndex(currentPeriod);
            return;
        }

        if (economy.marketPeriodIndex() < 0) {
            economy.setMarketPeriodIndex(currentPeriod);
            return;
        }

        if (currentPeriod > economy.marketPeriodIndex()) {
            // No offline catch-up: one fresh period is installed at the first live tick.
            advancePeriod(world, economy, currentPeriod);
        }
    }

    private static void ensureCurrentCatalogue(EconomyState economy) {
        var snapshot = economy.marketPriceSnapshot();
        MarketPeriod activePeriod = economy.marketPeriod();
        boolean missingQuotes = snapshot.isEmpty()
                || snapshot.get().quotes().size() != GOODS.size();
        boolean missingDemand = activePeriod != null && activePeriod.goodCount() != GOODS.size();
        Map<String, Long> savedDemand = missingDemand
                ? activePeriod.snapshotRemainingDemand() : Map.of();
        if (!missingQuotes && !missingDemand) {
            return;
        }

        Map<String, Long> currentAllowances = allowances(economy);
        if (snapshot.isEmpty()) {
            List<MarketQuote> initialQuotes = BALANCE.values().stream()
                    .map(good -> new MarketQuote(good.id(), Money.of(good.basePriceUnits()),
                            savedDemand.getOrDefault(good.id(), currentAllowances.get(good.id()))))
                    .toList();
            economy.replaceMarketPriceBook(new MarketPriceBook(0, GOODS, initialQuotes));
        } else if (missingQuotes) {
            MarketPriceBook migrated = migratePriceBook(snapshot.get(), savedDemand, currentAllowances);
            economy.replaceMarketPriceBook(migrated);
        }

        if (missingDemand) {
            economy.replaceMarketPeriod(migrateMarketPeriod(
                    activePeriod.snapshot(), currentAllowances));
        }
    }

    static MarketPeriod migrateMarketPeriod(
            MarketPeriod.Snapshot snapshot, Map<String, Long> currentAllowances) {
        Map<String, Long> demand = new LinkedHashMap<>();
        snapshot.remainingDemand().forEach((goodId, remaining) -> {
            if (GOODS.findGood(goodId).isPresent()) {
                demand.put(goodId, remaining);
            }
        });
        for (GoodBalance good : BALANCE.values()) {
            demand.putIfAbsent(good.id(), currentAllowances.get(good.id()));
        }
        return new MarketPeriod(demand, snapshot.remainingCashBudget());
    }

    static MarketPriceBook migratePriceBook(
            MarketPriceBook.Snapshot snapshot,
            Map<String, Long> remainingDemand,
            Map<String, Long> currentAllowances) {
        Map<String, MarketQuote> merged = new LinkedHashMap<>();
        for (MarketQuote quote : snapshot.quotes()) {
            if (GOODS.findGood(quote.goodId()).isPresent()) {
                merged.putIfAbsent(quote.goodId(), quote);
            }
        }
        for (GoodBalance good : BALANCE.values()) {
            merged.putIfAbsent(good.id(), new MarketQuote(
                    good.id(), Money.of(good.basePriceUnits()),
                    remainingDemand.getOrDefault(good.id(), currentAllowances.get(good.id()))));
        }
        return new MarketPriceBook(snapshot.revision(), GOODS, merged.values());
    }

    private static void advancePeriod(ServerWorld world, EconomyState economy, long periodIndex) {
        MarketEventCatalog.MarketEvent event = MarketEventCatalog.forPeriod(periodIndex);
        economy.updateMarketPrices(GOODS, PRICE_POLICIES, event.modifiersBasisPoints());

        MarketPriceBook current = economy.marketPriceBook(GOODS)
                .orElseThrow(() -> new IllegalStateException("Beta market price book disappeared"));
        Map<String, Long> nextAllowances = eventAdjustedAllowances(allowances(economy), event);
        List<MarketQuote> refreshedQuotes = current.all().stream()
                .map(quote -> new MarketQuote(quote.goodId(), quote.unitPrice(),
                        nextAllowances.getOrDefault(quote.goodId(), 0L)))
                .toList();

        economy.replaceMarketPriceBook(new MarketPriceBook(
                current.revision(), GOODS, refreshedQuotes));
        economy.replaceMarketPeriod(new MarketPeriod(nextAllowances, marketBudget(economy)));
        recordBaselineSignals(economy);
        economy.setMarketPeriodIndex(periodIndex);
        if (event.active()) {
            world.getServer().getPlayerManager().broadcast(
                    Text.literal("§6[Рынок] §e" + event.name() + "§r — " + event.announcement()),
                    false);
        }
    }

    /**
     * Market events also alter how much of each commodity the market is
     * willing to buy during the coming period. Positive demand shocks expand
     * the sale allowance; negative shocks contract it. Unaffected goods retain
     * their normal allowance.
     */
    static Map<String, Long> eventAdjustedAllowances(
            Map<String, Long> baseAllowances, MarketEventCatalog.MarketEvent event) {
        Map<String, Long> adjusted = new LinkedHashMap<>(baseAllowances);
        event.modifiersBasisPoints().forEach((goodId, modifier) -> {
            Long base = baseAllowances.get(goodId);
            if (base == null) return;
            long factor = Math.addExact(10_000L, modifier);
            long value = Math.multiplyExact(base, factor) / 10_000L;
            adjusted.put(goodId, Math.max(0L, value));
        });
        return Map.copyOf(adjusted);
    }

    private static Map<String, Long> allowances(EconomyState economy) {
        long enterpriseLevels = economy.enterpriseScheduleSnapshot().stream()
                .mapToLong(snapshot -> snapshot.level()).sum();
        long multiplierBasisPoints = Math.min(13_000L,
                Math.addExact(10_000L, Math.multiplyExact(150L, enterpriseLevels)));
        Map<String, Long> result = new LinkedHashMap<>();
        BALANCE.values().forEach(good -> result.put(good.id(),
                Math.multiplyExact(Math.multiplyExact(good.baseAllowance(), MARKET_VOLUME_SCALE), multiplierBasisPoints) / 10_000L));
        return Map.copyOf(result);
    }

    private static Money marketBudget(EconomyState economy) {
        long enterpriseLevels = economy.enterpriseScheduleSnapshot().stream()
                .mapToLong(snapshot -> snapshot.level()).sum();
        long coins = Math.multiplyExact(
                Math.addExact(1_500L, Math.multiplyExact(60L, enterpriseLevels)), MARKET_VOLUME_SCALE);
        return Money.of(Math.multiplyExact(coins, 100L));
    }

    /**
     * Equal baseline demand and supply anchor each commodity at its base price.
     * Player production/sales then create the actual pressure signal.
     */
    private static void recordBaselineSignals(EconomyState economy) {
        BALANCE.values().forEach(good -> {
            long baselineVolume = Math.multiplyExact(good.baselineVolume(), MARKET_VOLUME_SCALE);
            economy.recordMarketDemand(good.id(), baselineVolume);
            economy.recordMarketSupply(good.id(), baselineVolume);
        });
    }

    private static Map<String, GoodBalance> createBalance() {
        Map<String, GoodBalance> values = new LinkedHashMap<>();
        add(values, "econgrowth:wheat", 200, 12, 8);
        add(values, "econgrowth:bread", 1_300, 9, 6);
        add(values, "econgrowth:carrot", 220, 6, 4);
        add(values, "econgrowth:potato", 160, 16, 10);
        add(values, "econgrowth:oak_log", 300, 12, 8);
        add(values, "econgrowth:stone", 160, 36, 24);
        add(values, "econgrowth:iron_ingot", 1_800, 24, 16);
        add(values, "econgrowth:copper_ingot", 450, 24, 16);
        add(values, "econgrowth:bricks", 650, 18, 12);
        add(values, "econgrowth:glass", 500, 24, 16);
        add(values, "econgrowth:charcoal", 450, 24, 16);
        add(values, "econgrowth:paper", 350, 30, 20);
        add(values, "econgrowth:stone_bricks", 420, 20, 14);
        add(values, "econgrowth:clay_ball", 80, 120, 80);
        add(values, "econgrowth:sand", 40, 200, 140);
        add(values, "econgrowth:coal", 120, 200, 140);
        add(values, "econgrowth:sugar_cane", 90, 160, 100);
        add(values, "econgrowth:raw_iron", 200, 24, 16);
        add(values, "econgrowth:raw_copper", 120, 24, 16);
        add(values, "econgrowth:raw_gold", 850, 12, 8);
        add(values, "econgrowth:gold_ingot", 1_250, 12, 8);
        add(values, "econgrowth:cocoa_beans", 150, 60, 40);
        add(values, "econgrowth:sugar", 200, 100, 70);
        add(values, "econgrowth:cookie", 150, 90, 60);
        add(values, "econgrowth:beef", 350, 60, 40);
        add(values, "econgrowth:cooked_beef", 500, 50, 35);
        add(values, "econgrowth:cod", 250, 80, 55);
        add(values, "econgrowth:cooked_cod", 380, 70, 50);
        add(values, "econgrowth:white_wool", 200, 40, 28);
        add(values, "econgrowth:white_carpet", 250, 40, 28);
        add(values, "econgrowth:brick", 100, 100, 70);
        add(values, "econgrowth:flower_pot", 600, 30, 20);
        add(values, "econgrowth:leather", 400, 50, 35);
        add(values, "econgrowth:book", 1_800, 30, 20);
        add(values, "econgrowth:red_mushroom", 80, 60, 40);
        add(values, "econgrowth:brown_mushroom", 80, 60, 40);
        add(values, "econgrowth:bowl", 30, 100, 70);
        add(values, "econgrowth:mushroom_stew", 350, 50, 35);
        add(values, "econgrowth:egg", 70, 100, 70);
        add(values, "econgrowth:pumpkin", 200, 60, 40);
        add(values, "econgrowth:pumpkin_pie", 600, 40, 28);
        add(values, "econgrowth:chicken", 250, 60, 40);
        return Map.copyOf(values);
    }

    private static void add(Map<String, GoodBalance> target,
                            String id, long basePrice, long allowance, long baselineVolume) {
        target.put(id, new GoodBalance(id, basePrice, allowance, baselineVolume));
    }

    private static Map<String, MarketPriceUpdater.Policy> createPricePolicies() {
        Map<String, MarketPriceUpdater.Policy> policies = new LinkedHashMap<>();
        BALANCE.values().forEach(good -> policies.put(good.id(),
                new MarketPriceUpdater.Policy(
                        Math.max(1L, good.basePriceUnits() * 55L / 100L),
                        Math.max(1L, good.basePriceUnits() * 125L / 100L),
                        1_200, 600)));
        return Map.copyOf(policies);
    }

    private record GoodBalance(
            String id, long basePriceUnits, long baseAllowance, long baselineVolume) {}
}

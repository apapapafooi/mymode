# EconGrowth market data model

This document describes the implemented market foundations and explicitly separates them from balance decisions that are still open.

## First-beta commodity identities

`CoreGoodCatalog` provides stable IDs for eight ordinary goods:

- `econgrowth:wheat` → `minecraft:wheat`
- `econgrowth:bread` → `minecraft:bread`
- `econgrowth:carrot` → `minecraft:carrot`
- `econgrowth:potato` → `minecraft:potato`
- `econgrowth:oak_log` → `minecraft:oak_log`
- `econgrowth:stone` → `minecraft:stone`
- `econgrowth:iron_ingot` → `minecraft:iron_ingot`
- `econgrowth:copper_ingot` → `minecraft:copper_ingot`

These are identities only. `BetaMarketService` supplies the active Beta-1 prices, demand allowances, baseline market stock and cash budget for these goods.

## Aggregate market signals

`MarketSignals` stores demand and supply counters per good. Counters are updated by explicit committed economic operations, not by scanning NPCs, entities, chunks or inventories. Each counter has a hard technical cap to prevent overflow and runaway accumulation. The snapshot is immutable and can be reset at the end of a pricing window.

`EconomyState` persists the current aggregate counters in world NBT (data version 7). It exposes server-side methods to record demand and supply, inspect a snapshot, and apply a price update batch.

Successful enterprise production contributes its produced quantities to supply counters for goods present in `CoreGoodCatalog`. Failed production does not change supply counters.

## Price update

`MarketPriceUpdater` is a deterministic integer-only batch algorithm. It combines aggregate demand/supply pressure with optional per-good event modifiers. The result is bounded by an explicit policy containing:

- minimum and maximum unit price;
- maximum percentage movement per update, in basis points;
- maximum event modifier, in basis points.

The updater preserves each quote's available-demand field. It does not replenish market cash, reset market demand, create money or decide update cadence.

`EconomyState.updateMarketPrices` applies the updater to the persisted price book, increments its revision, persists the new quote snapshot and clears the just-consumed aggregate signal window. The caller must supply the active event modifiers and an approved policy.

## Scheduled market events

The first gameplay event rotation is implemented in `MarketEventCatalog`.
It selects one deterministic event from the market-period index, so the same
world period always produces the same event after reload. The rotation includes
a calm period plus seven short economic situations: harvest shortage, building
boom, metal demand, harvest festival, agricultural surplus, timber surplus and
a mining-material order.

Events apply bounded per-good basis-point modifiers to the next normal price
batch and adjust the following period's per-good market purchase allowances in
the same direction. Positive demand shocks let players sell more of an affected
good to the market; negative shocks reduce that outlet. They do not create or
consume physical stock, change market cash, or run per tick. When an active event begins, online players receive one global market
announcement. `MarketEventCatalog.forecastAfter` exposes an immutable, deterministic
forecast of up to 16 upcoming periods for a future market bulletin UI; it derives
forecasts from the same period index and stores no duplicate state. The server
market snapshot now includes the next two event announcements in its market
bulletin, so players can plan production without external information. The
bulletin also compares aggregate demand and supply signals for each good,
labeling balanced markets, demand pressure and excess supply. This gives
players a strategic indicator without exposing or simulating individual NPCs. Event
modifiers remain inside the existing price updater caps.

## Intentionally not hardcoded

The repository does not yet choose:
- opening prices or relative price ratios beyond the current Beta-1 profile;
- balance values beyond the current Beta-1 market profile, including later population scaling and additional autonomous supply/demand sources;
- additional event catalogue entries, multi-period event durations, random event probabilities or further modifiers; the current Beta-1 rotation is fixed at one event per market period.
- a money-issuance/source-and-sink model.

The Beta-1 profile currently uses a 10× market-depth scale for per-good demand allowances, baseline demand/supply signals and the period cash budget. The demand allowances still receive the existing enterprise-level multiplier. These values are tuning choices, not limits of the market engine. Further changes require gameplay balance review; the APIs accept them without rewriting the market core.

## Performance properties

- O(number of affected goods) counter updates.
- One immutable map snapshot per batch.
- No per-NPC, per-entity, per-chunk or per-tick economy simulation.
- Bounded counters and bounded price movement.
- Persistent state is compact: one pair of counters per good.

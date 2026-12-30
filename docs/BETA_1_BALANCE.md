# EconGrowth 2.0 — Beta-1 balance and playable scope

Status: implementation baseline for the first playable beta  
Target: Minecraft 1.21.1 · Fabric · Java 21  
Primary mode: singleplayer / world-persistent simulation

## Enterprise operating profiles

Modernized enterprises (level 2+) may choose one operating profile. The profile applies to every recipe cycle and is persisted per enterprise:

| Profile | Output | Operating cost | First selection |
|---|---:|---:|---:|
| Standard | 100% | 100% | Free baseline |
| Expansion | 125% | 130% | 12 coins |
| Economy | 100% | 75% | 12 coins |
| Quality | 110% | 105% | 18 coins |

Reconfiguring an already selected profile costs 18 coins. These multipliers affect actual item output and the cycle charge, not market prices. Standard is the default for existing saves.

## Daily market delivery contract

One personal delivery contract is generated per player per in-game day from the current market catalogue and quote book. The requested quantity is 16–64 items; the base reward is 135% of the quoted market value. The complete quantity must be present in the player's main inventory. The server removes the items, credits the reward and persists the daily completion marker. One completion per player per in-game day. Contract deliveries add to aggregate market demand.

Successful deliveries also grant market reputation. Five ranks are earned through accumulated points; consecutive-day completion streaks provide a smaller bonus. Rank and streak bonuses increase future contract rewards by at most 20% above the base contract reward. Reputation, lifetime completions, streak and last completion day persist in world data.

## 1. Approved starting economy

- Starting grant: **75.00 coins = 7,500 smallest units**.
- 1 coin = 100 smallest units.
- Grant is issued once per player UUID per world and persisted.
- The first enterprise costs more than the starting grant. The player must earn the difference by gathering ordinary Minecraft resources and selling them manually.
- Existing development worlds that already received 50,000 units are not retroactively debited; legitimate later income/spending cannot be separated safely from the original grant.

## 2. Beta market

The release market trades all 42 ordinary goods defined in `CoreGoodCatalog`. The original eight retain their Beta-1 prices; additional raw resources, factory inputs and processed goods support the expanded production catalogue.

| Good | Base price | Demand per 10-minute period | Price floor | Price ceiling |
|---|---:|---:|---:|---:|
| Wheat | 2.00 | 120 | 1.10 | 2.50 |
| Bread | 13.00 | 90 | 7.15 | 16.25 |
| Carrot | 2.20 | 60 | 1.21 | 2.75 |
| Potato | 1.60 | 160 | 0.88 | 2.00 |
| Oak log | 3.00 | 120 | 1.65 | 3.75 |
| Stone | 1.60 | 360 | 0.88 | 2.00 |
| Iron ingot | 18.00 | 240 | 9.90 | 22.50 |
| Copper ingot | 4.50 | 240 | 2.47 | 5.62 |
| Bricks | 6.50 | 180 | 3.57 | 8.12 |
| Glass | 5.00 | 240 | 2.75 | 6.25 |
| Charcoal | 4.50 | 240 | 2.47 | 5.62 |
| Paper | 3.50 | 300 | 1.92 | 4.37 |
| Stone bricks | 4.20 | 200 | 2.31 | 5.25 |
| Clay balls | 0.80 | 1,200 | 0.44 | 1.00 |
| Sand | 0.40 | 2,000 | 0.22 | 0.50 |
| Coal | 1.20 | 2,000 | 0.66 | 1.50 |
| Sugar cane | 0.90 | 1,600 | 0.49 | 1.12 |
| Raw iron | 2.00 | 240 | 1.10 | 2.50 |
| Raw copper | 1.20 | 240 | 0.66 | 1.50 |
| Raw gold | 8.50 | 120 | 4.67 | 10.62 |
| Gold ingot | 12.50 | 120 | 6.87 | 15.62 |
| Cocoa beans | 1.50 | 600 | 0.82 | 1.87 |
| Sugar | 2.00 | 1,000 | 1.10 | 2.50 |
| Cookie | 1.50 | 900 | 0.82 | 1.87 |
| Raw beef | 3.50 | 600 | 1.92 | 4.37 |
| Cooked beef | 5.00 | 500 | 2.75 | 6.25 |
| Raw cod | 2.50 | 800 | 1.37 | 3.12 |
| Cooked cod | 3.80 | 700 | 2.09 | 4.75 |
| White wool | 2.00 | 400 | 1.10 | 2.50 |
| White carpet | 2.50 | 400 | 1.37 | 3.12 |
| Brick | 1.00 | 1,000 | 0.55 | 1.25 |
| Flower pot | 6.00 | 300 | 3.30 | 7.50 |
| Leather | 4.00 | 500 | 2.20 | 5.00 |
| Book | 18.00 | 300 | 9.90 | 22.50 |
| Red mushroom | 0.80 | 600 | 0.44 | 1.00 |
| Brown mushroom | 0.80 | 600 | 0.44 | 1.00 |
| Bowl | 0.30 | 1,000 | 0.16 | 0.37 |
| Mushroom stew | 3.50 | 500 | 1.92 | 4.37 |
| Egg | 0.70 | 1,000 | 0.38 | 0.87 |
| Pumpkin | 2.00 | 600 | 1.10 | 2.50 |
| Pumpkin pie | 6.00 | 400 | 3.30 | 7.50 |
| Raw chicken | 2.50 | 600 | 1.37 | 3.12 |

All prices are stored in the smallest unit. Price limits are calculated from the base price using integer arithmetic.

### Market cadence and budget

- One market period: 12,000 world ticks (10 minutes at 20 TPS).
- Price update: once at a period boundary.
- Maximum price movement: ±1,200 basis points (±12%) per update.
- Per-good price range: 55%–125% of base price.
- Event modifier allowance in the pricing engine: up to ±600 basis points. Thirteen deterministic market events rotate by market period.
- Market cash budget: `10 × (1,500 + 60 × E) coins` per period, where `E` is the sum of all owned enterprise levels in the world. The market's per-good demand allowances and baseline abstract supply/demand volumes are also scaled by 10×, so the larger demand is backed by proportionally deeper stock and cash capacity.
- Per-good demand allowance: `floor(baseAllowance × min(1.30, 1 + 0.015 × E))`.
- Unused demand and budget expire at the end of the period.
- The current market period, quote book, signal window and period index are persisted. Older worlds are migrated by adding missing commodity quotes and demand buckets while preserving existing prices, already-consumed demand and remaining cash budget.
- The scheduler uses overworld world time; no production or market catch-up runs while the server is shut down.

### Price stability anchor

The balance draft contained one-sided baseline signals for several goods (for example, wheat demand without baseline supply). Feeding those values into the existing price formula would steadily push prices toward the ceiling even when no player activity occurs. The current baseline anchor is equal demand and supply per commodity; its volume is now 10× the former tuning value, preserving the same neutral price pressure while giving the market a much deeper initial stock and signal buffer.

For Beta-1, the baseline population anchor therefore records equal demand and supply volumes for each commodity. This keeps prices stable in an otherwise inactive world. Player production and player sales add supply pressure; actual purchases/demand sources can add demand pressure in later beta updates.

This is an intentional correction to the assistant-generated draft, not a change to the underlying `MarketPriceUpdater` formula.

### Manual sale commission

Manual market sales use the existing rolling 30-in-game-day turnover model:

| Rolling turnover | Rate |
|---:|---:|
| 0 coins | 4.00% |
| 500 coins | 3.75% |
| 2,000 coins | 3.50% |
| 5,000 coins | 3.00% |
| 10,000 coins | 2.50% |

- Fee rounds upward to the smallest currency unit.
- Minimum fee: 1 smallest unit.
- A successful sale consumes both per-good demand and the shared market cash budget.
- The player sells from the main inventory by holding a supported item; the requested quantity is removed only after server-side validation and restored if the transaction is rejected.
- Successful manual sales are recorded as market supply for the next price update.

## 3. Shipped enterprise catalogue

All enterprises are virtual, world-persistent businesses. Warehouses contain real Minecraft item stacks.

| Enterprise | Purchase price | Cycle | Inputs per cycle | Outputs per cycle | Cycle cost |
|---|---:|---:|---|---|---:|
| Farm | 120 coins | 10 min | 4 wheat seeds | 8 wheat + 4 carrots | 9 coins |
| Sawmill | 180 coins | 10 min | 2 oak saplings | 8 oak logs | 6 coins |
| Bakery | 650 coins | 10 min | 18 wheat | 6 bread | 10 coins |
| Brickworks | 225 coins | 10 min | 8 clay balls + 2 coal | 8 bricks | 8.50 coins |
| Glassworks | 240 coins | 10 min | 8 sand + 2 coal | 8 glass | 9 coins |
| Charcoal kiln | 170 coins | 10 min | 4 oak logs | 4 charcoal | 2.50 coins |
| Paper mill | 195 coins | 10 min | 12 sugar cane | 12 paper | 7 coins |
| Stoneworks | 210 coins | 10 min | 8 stone | 8 stone bricks | 7.50 coins |
| Sugar refinery | 210 coins | 10 min | 8 sugar cane | 8 sugar | 4 coins |
| Confectionery | 280 coins | 10 min | 4 wheat + 2 cocoa beans | 16 cookies | 5 coins |
| Smokehouse | 320 coins | 10 min | 8 beef + 2 coal | 8 cooked beef | 6 coins |
| Fish smokehouse | 260 coins | 10 min | 8 cod + 2 coal | 8 cooked cod | 4 coins |
| Textile mill | 240 coins | 10 min | 8 white wool | 12 white carpets | 6 coins |
| Pottery | 180 coins | 10 min | 9 bricks | 3 flower pots | 2.50 coins |
| Bookbindery | 300 coins | 10 min | 3 paper + 1 leather | 1 book | 2 coins |
| Mushroom kitchen | 170 coins | 10 min | 1 red + 1 brown mushroom + 1 bowl | 1 stew + 1 bowl | 1.50 coins |
| Gold smelter | 480 coins | 10 min | 4 raw gold + 2 coal | 4 gold ingots | 6 coins |

All seventeen definitions and recipes are bundled under `data/econgrowth/enterprises` and `data/econgrowth/enterprise_recipes`.
- Per-player enterprise cap: 40.

### Beta production loop

1. Player buys an enterprise.
2. Player deposits the required real Minecraft input items into its warehouse.
3. Player starts production.
4. The server scheduler completes the cycle when due.
5. The cycle atomically consumes inputs and operating money, then stores output items.
6. Player withdraws outputs to the inventory and sells supported goods at the market.

No individual NPC wallets or physical NPC business entities are simulated. Enterprises stop without debt when they cannot pay or satisfy production prerequisites. Missed cycles are not backfilled.

## 4. Beta upgrades

The release content pack ships levels 1–3 for all seventeen included enterprises.

| Level | Output multiplier | Cycle duration | Upgrade duration |
|---|---:|---:|---:|
| 1 | 1.00× | 12,000 ticks | — |
| 2 | 1.20× | 11,100 ticks | 12,000 ticks |
| 3 | 1.40× | 10,200 ticks | 18,000 ticks |

Upgrade money costs:

| Enterprise | Level 2 | Level 3 |
|---|---:|---:|
| Farm | 72 coins | 108 coins |
| Sawmill | 108 coins | 162 coins |
| Bakery | 390 coins | 585 coins |
| Brickworks | 132 coins | 198 coins |
| Glassworks | 144 coins | 216 coins |
| Charcoal kiln | 96 coins | 144 coins |
| Paper mill | 114 coins | 171 coins |
| Stoneworks | 126 coins | 189 coins |
| Sugar refinery | 126 coins | 189 coins |
| Confectionery | 168 coins | 252 coins |
| Smokehouse | 192 coins | 288 coins |
| Fish smokehouse | 156 coins | 234 coins |
| Textile mill | 144 coins | 216 coins |
| Pottery | 108 coins | 162 coins |
| Bookbindery | 180 coins | 270 coins |
| Mushroom kitchen | 102 coins | 153 coins |
| Gold smelter | 264 coins | 396 coins |

Resource costs:
- Level 2: 16 oak logs + 8 cobblestone.
- Level 3: 24 oak logs + 16 stone + 4 iron ingots.

An upgrade consumes the money and real inventory resources atomically, pauses production during modernization, and completes on server world time. Production must then be resumed by the player. Levels 4–5 and the broader enterprise catalogue are outside Beta-1.

## 5. Deliberately excluded from Beta-1

These mechanics remain post-beta or require another balance pass:
- T3/T4 daily maintenance taxes and seasonal simulation.
- Deeper progression gates beyond enterprise level 3.
- Profitability smart-pause based on forecast market revenue.

The current playable scope expands the original beta loop while keeping the economy batch-oriented and the production catalogue deliberately bounded.

## 6. Validation boundaries

- Unit tests and CI builds validate code contracts and compilation.
- They do not prove the live Minecraft datapack reload, inventory transactions, world-save migration, or screen behavior.
- Those require the owner's in-game beta test.
- The first-beta balance values are a starting tuning baseline. They may be adjusted after observing actual player progression and market saturation.

# EconGrowth 2.0 — Project Context

> Durable handoff document and source of truth for explicitly accepted project decisions. Proposals and unresolved questions are marked separately. Updated 2026-12-31.

### Daily market delivery contracts — implemented

- Each player receives one deterministic daily delivery contract based on player UUID, in-game day and the current priced goods catalogue.
- Contract quantities range from 16 to 64 items. The base reward is 135% of the current quoted value.
- Every completed delivery grants persistent market reputation. Five ranks and consecutive-day streaks increase future contract rewards by up to 20%.
- Reputation points, lifetime completions, current streak and last completion day are saved in world NBT. Existing worlds default to Newcomer without losing balances or market state.
- Delivery consumes the required ordinary items from the player's main inventory and credits the reward atomically on the server thread.
- Each player can complete the daily contract once per in-game day. Completion markers persist in world NBT; old worlds migrate with no completed contracts.
- Contract delivery contributes to aggregate market demand. It does not bypass ownership checks because the contract is personal to the requesting player.
- The market screen displays the localized daily order, fulfillment status, reputation rank, points, streak and next reward bonus.
- Contract fulfillment is server-authoritative; duplicate or older completion days cannot award reputation twice.

## 1. Project overview

- Minecraft 1.21.1; Fabric; Java 21.
- Goal: an engaging economic mod with currency, player progression, shops, markets, enterprises, production, stock, supply/demand and periodically updated prices.
- Design priority: coherent, enjoyable gameplay. Do not add simulation complexity without meaningful player benefit.
- Performance priority: avoid per-tick economic simulation and unnecessary world entities or repeated full scans.

## Current implementation baseline — 2026-12-31

This section supersedes earlier historical Beta-1 scope snapshots below.

- The bundled release catalogue contains **17 virtual enterprises**, each with a matching datapack definition, production profile, owner-scoped management, persistent real-item warehouse, and level 2/3 modernization plans.
- The global market supports **42 real Minecraft goods**, with a price policy and demand allowance for every catalog entry. All 42 goods have Russian and English display translations.
- The deterministic market event rotation contains **13 events** covering agriculture, construction, metals, publishing, fuel, textiles and prepared food.
- Production content includes the original farm, sawmill and bakery plus brickworks, glassworks, charcoal kiln, paper mill, stoneworks, sugar refinery, confectionery, smokehouse, fish smokehouse, textile mill, pottery, bookbindery, mushroom kitchen and gold smelter.
- New chains turn ordinary resources into bricks, glass, charcoal, paper, stone bricks, sugar, cookies, cooked meat/fish, carpets, flower pots, books, mushroom stew and gold ingots. Their outputs are tradable through the shared market.
- Common inputs such as clay balls, sand, coal, sugar cane, cocoa beans, raw meats/fish, wool, brick, leather, mushrooms and raw gold are market goods, so the existing configured automatic procurement can supply the relevant factories.
- Older world saves are migrated non-destructively: missing quotes and demand buckets are added while existing prices, consumed demand and remaining cash budget are preserved.
- The 75-coin starter grant, no-debt enterprise rule, server-authoritative transactions, chunk-independent businesses and bounded scheduler remain unchanged.
- The release catalogue is CI-validated, but fresh-world play, real inventory behavior, datapack reload, world save/reload and multiplayer ownership still require in-game acceptance.

Earlier references to three enterprises, eight goods, or a smaller Beta-1 catalogue are historical implementation checkpoints, not the current release content.

### Enterprise operating specializations — implemented

- Every enterprise unlocks operating specializations after reaching level 2.
- Standard keeps base output and operating cost.
- Expansion produces 25% more output and increases per-cycle operating cost by 30%.
- Economy keeps base output and reduces per-cycle operating cost by 25%.
- Quality produces 10% more output and increases per-cycle operating cost by 5%.
- Effects are applied to real recipe output and the actual charged production cost; market prices are not artificially changed.
- First profile selection costs 12 coins; each later reconfiguration costs 18 coins. The selected profile is owner-scoped and saved with the world.
- Existing saves without specialization data default to Standard. Server validation enforces ownership, level unlock and available balance.

## 2. Roles and workflow

- User: project owner and tester.
- Main ChatGPT project conversation: lead programmer/technical coordinator for architecture, code, integration, reviews, tests and build verification.
- Separate conversations may handle game design and art.
- AI-generated documents and outside opinions are reference material, not automatically approved decisions.
- Never claim code, builds, tests, GitHub changes or in-game behavior are complete unless actually performed and verified.
- Do not change JDK, javac, Gradle, Loom or build tooling without the user's explicit agreement.

## 3. Current gameplay and economy decisions

### 3.1 NPC model — accepted

- NPCs do not have individual wallets or personal bank accounts. This is intentional simplification for performance and implementation scope.
- NPCs are abstract economic participants representing demand, supply, customers, workers or business activity.
- No full NPC life simulation, complex daily schedules, constant pathfinding or heavy AI.
- Economic behavior is calculated abstractly, periodically and/or in response to relevant events.
- Physical Minecraft NPCs, if used for presentation, are a separate visual layer. An economic participant must not require a permanently ticking world entity.
- Abstract NPCs must still have meaningful economic effects: demand, sales, production inputs/outputs and stock changes. They must not be purely decorative.

### 3.2 Player as the main growth driver — partially accepted

- The player should be the main participant and driver of economic growth.
- The surrounding economy should not progress so far beyond the player that progression becomes frustrating or unfair.
- The world may still have baseline autonomous economic activity; not every business or transaction must depend on the player.
- The balance between autonomous world growth and player-driven growth remains to be designed.

### 3.3a Market price calculation engine — implemented foundation

- Added a deterministic batch price updater consuming aggregate demand and supply signals per good.
- Demand pressure raises prices; supply pressure lowers them. A bounded event modifier can adjust the result.
- Each update is clamped by configured maximum movement and absolute minimum/maximum unit prices.
- Arithmetic uses integer basis points and overflow-safe integer intermediates; no floating-point money calculations.
- The engine preserves each quote's current available-demand value and does not mutate market stock, cash budget or sales counters.
- All tuning values are explicit inputs to a policy object. No unapproved default price, volatility, event strength or update interval is silently selected.
- The engine is pure and batch-oriented; wiring its inputs to persisted world-level demand signals and scheduling remains a separate integration task.

### 3.3 Dynamic prices — partially accepted

- No continuously simulated market or constant price recalculation is required.
- Prices should update infrequently, in scheduled batches, using relevant indicators such as stock, demand, supply, production and sales.
- Prices generally remain stable between scheduled updates.
- One update per in-game day is only an initial hypothesis for testing, not a finalized rule.
- Trades update the relevant transaction and stock/market indicators; they do not trigger a full price recalculation.

### 3.4 Other AI's economic document — reference material only

- The earlier document from another AI is a methodical/reference collection of ideas, formulas, calculations and experiments, not the foundation or authoritative specification.
- Reuse only ideas that withstand independent review and fit the agreed design.
- Do not automatically adopt its currency rules, emerald policy, grants, tax rates, monetary controller, NPC model, singleplayer/multiplayer assumptions or other unapproved parameters.
- Re-evaluate simulation conclusions if the economic model changes.

### 3.5a Enterprise resource progression boundary — accepted

- Enterprises produce ordinary economic resources and goods: food, agricultural products, wood, stone, common ores/metals, textiles and processed building materials.
- Enterprises must not manufacture progression-skipping rewards such as diamonds, netherite, emeralds, rare exploration loot, boss rewards, or high-tier combat equipment.
- Enterprises support the economy and market; they do not replace mining, exploration, combat, or normal Minecraft progression.
- Recipe outputs are subject to a server-side safety policy. Modded-item outputs require deliberate content review before inclusion in official data packs.

### 3.5 Enterprise and goods model — accepted direction, details still open

- For the first beta, enterprises are virtual economic entities managed through the mod UI; physical buildings, blocks and chunk-bound enterprise logic are out of scope.
- The long-term direction is hybrid, with emphasis on real Minecraft items rather than a fully abstract commodity-only economy.
- Real Minecraft items are intended to be the primary goods used as enterprise inputs and outputs.
- An economic adapter/mapping layer may translate Minecraft item identifiers and stacks into the economic goods representation used by market, pricing and production calculations.
- The economic core must remain independent of Minecraft world objects and physical blocks. Future buildings or block entities should be interaction/presentation adapters, not owners of enterprise economic state.
- A virtual enterprise warehouse is the current design direction for storing its goods independently of loaded chunks. Its exact persistence representation, transfer UX and capacity rules are not finalized.
- Anti-duplication and transaction atomicity are mandatory concerns for all transfers, production and market sales.
- The exact boundary between real item stacks and abstract market statistics, including whether any goods can exist only as abstract quantities, remains unresolved.

### 3.6 Enterprise input supply and output sales — accepted gameplay direction

- Manual input supply: the player obtains or buys real items independently, then transfers them from the player's inventory into the enterprise warehouse. The transfer removes items from the player inventory and adds those same items to the enterprise warehouse; it must never duplicate goods.
- Automatic input purchasing is also supported as a player-configured enterprise option. Purchases are paid from the player's personal account, and purchased real items are deposited directly into the enterprise warehouse.
- The player configures which inputs may be purchased and purchasing rules. Candidate settings include maximum unit price, warehouse restock threshold, maximum quantity per operation and spending limit. Exact UI and rules remain to be specified.
- Automatic purchasing must respect market availability, warehouse capacity, configured limits and the player's available balance. It must not create items from nothing.
- If the player's balance is insufficient, notify the player and let them choose how to proceed rather than silently changing the purchasing plan. Proposed choices: purchase the affordable quantity, postpone the purchase, disable automatic purchasing, or add funds if supported.
- Finished output remains in the enterprise warehouse until the player chooses what to do with it.
- Manual output route: the player withdraws real items into their inventory and independently sells them on the market.
- Direct enterprise sale route: the player can sell selected output directly from the enterprise warehouse to the market through the enterprise UI. Show the fee and net proceeds before confirmation. The sale must be atomic: items are removed only if the sale succeeds and payment is credited.
- Market demand/availability limits still apply to direct enterprise sales. Unsold goods remain in the warehouse.
- The enterprise's direct-sale tariff is selected by the player. Current proposed tiers: Economy 4% fee with a lower enterprise-level instant-sale limit; Standard 6% with a higher limit; Premium 8% with no additional enterprise-level limit. These are starting balance values, not final tuning. Market demand limits still apply to every tier.
- Direct-sale tariff replaces the ordinary manual market-sale fee; fees must not be stacked for the same sale.

### 3.7 Transaction commissions — accepted direction, rates are initial tuning proposals

- Commissions should apply selectively where the player uses market or enterprise service infrastructure, not to every action.
- Initial proposed base rates:
  - Manual sale on the market: 4%.
  - Automatic enterprise input purchasing: 2.5%.
  - Direct enterprise sale tariffs: Economy 4%, Standard 6%, Premium 8%.
- Ordinary purchase from an NPC shop has no separate additional commission in this proposal; the seller's margin is reflected in the purchase price.
- Moving items between player inventory and enterprise warehouse, and withdrawing finished goods, have no commission.
- The player-approved direction is a dynamic commission: the rate decreases as the monetary turnover of the corresponding operation category increases.
- Track turnover separately by operation category; e.g. buying inputs must not grant a discount on market selling fees.
- Use a rolling window of the last 30 in-game days, not lifetime turnover, so the discount reflects recent activity.
- Illustrative manual-sale turnover bands proposed for initial testing: below 50,000 -> 4%; 50,000–200,000 -> 3.75%; 200,000–500,000 -> 3.5%; 500,000–1,000,000 -> 3%; above 1,000,000 -> 2.5%. Currency units and exact boundary semantics must be aligned with the eventual currency system.
- Other operation categories need their own turnover bands; their exact dynamic schedules are not finalized.
- Keep a non-zero minimum commission. Exact minimums and whether tier fees are adjusted by the same turnover mechanism need final specification.
- Only successful completed transactions count toward turnover. Failed, rejected or cancelled operations do not.
- Prevent discount farming through splitting transactions. Aggregate turnover should be based on the actual successful economic value, with transaction validation and anti-abuse rules.
- Commission rates, thresholds, rolling period and tariff parameters should be configurable for balance testing.
- Commission values above are proposals for initial testing, not final economy balance.

### 3.8 Enterprise operating costs — accepted direction

- The operating-cost model progresses with enterprise tier.
- Initial/ beginner enterprises use a production-only cost model: no production means no operating cost; costs are charged per successfully produced cycle.
- More advanced enterprises use a combined model: a recurring fixed maintenance cost per in-game day plus variable costs per production cycle.
- This progression is intended to keep early gameplay approachable while adding management depth as the player advances.
- Exact enterprise tiers, unlock conditions, daily maintenance amounts, per-cycle costs and whether intermediate tiers exist remain to be designed and balanced.
- A production cycle must not be charged if it does not successfully complete. The exact timing of input reservation, cost charging and output placement must be atomic and specified in the production implementation design.

### 3.9 Enterprise insufficient-funds behavior — accepted

- Enterprises do not borrow money automatically and must not enter a negative balance to pay operating or production costs.
- If the enterprise/player funding source cannot cover a required cost, the enterprise stops production rather than proceeding on credit.
- Existing warehouse inputs and finished outputs are preserved when production stops for insufficient funds.
- Production may resume once sufficient funds are available; no debt, automatic loan or insolvency penalty is created by this rule.
- Beginner enterprises check affordability of per-cycle production costs; advanced enterprises must also meet recurring maintenance costs.
- When all required conditions become valid again (sufficient funds, required inputs and output capacity), production resumes automatically and the player is notified.
- Missed production cycles during downtime are not replayed or accumulated as backlog; the enterprise continues from the current schedule without retroactive production.

### 3.11 Market demand model — accepted direction, values remain open

- The first beta uses one shared global market for the entire world, rather than separate regional markets.
- Each good has a limited amount of market demand available over a defined market period. All players and enterprises draw from the same shared demand pool for that good.
- Once the available demand for a good is exhausted, further sales of that good to the market are unavailable until demand refreshes.
- Unused demand expires when the market period ends. It does not carry over or accumulate into the next period; the next period receives its newly configured demand allowance.
- The global demand allowance is dynamic rather than permanently fixed. It may adjust between market periods based on economic conditions such as underlying demand signals, previous market activity and active market events.
- The agreed conceptual sources of demand are: (1) baseline needs of the abstract world population, (2) broader economic activity and development, and (3) temporary market-event effects. These are aggregate signals; individual NPCs are not simulated to generate demand.
- Demand adjustments must be bounded and smoothed to avoid abrupt unexplained swings. Player sales activity must not create unbounded self-reinforcing demand growth; use underlying demand signals and explicit caps/hysteresis as appropriate.
- Example quantities mentioned during discussion are illustrative only. Daily demand amounts must be balanced by good and by the scale of the economy; no specific quantity or refresh interval has been approved yet.
- The market's demand limits must constrain enterprise direct sales and ordinary player market sales consistently.

### 3.10 Enterprise production progression — accepted direction

- Enterprise progression improves both output quantity per production cycle and production speed (shorter cycle duration).
- The player does not choose between these two improvement paths; both improve together according to the enterprise's progression.
- Enterprise level/upgrade progression is player-funded: the player pays for upgrades using money and resources. Production activity does not automatically grant levels or experience as the progression mechanism.
- Exact upgrade costs, required resources, level thresholds, progression curves, output multipliers, cycle-time reductions and caps remain to be designed and balanced.
- Upgrades require a construction/modernization period after payment. The enterprise temporarily pauses production while the upgrade is being applied; the duration and exact pause rules remain to be balanced.
- Enterprise upgrades are sequential: only one upgrade may be in progress per enterprise. The next level cannot begin until the current modernization is complete.
- Modernization progress follows server game time: it continues while the server is running even if the player logs out, and pauses while the server is shut down. No offline wall-clock catch-up is applied.
- Production growth must remain constrained by available inputs, warehouse capacity, market demand and operating costs to avoid runaway output or money creation.

### 3.12 Market cash budget — accepted direction, funding rules open

- In addition to finite per-good demand, the shared global market has a finite aggregate cash budget for each market period.
- A sale can complete only when both the remaining demand for that good and the remaining market cash budget are sufficient.
- The demand cap is measured in item quantities; the cash budget is measured in currency. They are independent constraints and both apply to player market sales and enterprise direct sales.
- The market cash budget is aggregate; it does not imply individual NPC wallets or personal accounts.
- For Beta-1, the period is 12,000 world ticks; budget is `(1,500 + 60 × total enterprise levels) coins`; it resets at each period boundary and unused cash expires. This does not imply NPC wallets. Post-beta event multipliers and broader money sources remain open.

### 3.13 Economic notifications — accepted beta requirement, detailed policy open

- The first beta must inform players about meaningful economic and enterprise events so they are not left unaware of important changes.
- Notifications must be selective: do not notify about every trade, tiny price movement or routine background calculation.
- Candidate important notices include major market events, significant shortages or price changes, enterprise stoppage/resumption, failed automatic purchasing due to insufficient funds, and completed modernization.
- Global market notices and owner-specific enterprise notices must be delivered to the appropriate players.
- The delivery channels, severity levels, deduplication/coalescing, offline delivery behavior, and journal retention limit remain to be specified. A bounded recent-events journal is a proposal, not a finalized retention count.

### 3.14 First-beta content scope — accepted as beta-only constraint

- The first beta deliberately limits content breadth so the core loop can be implemented and tested properly.
- Initial planning target: approximately 6–10 goods, 2–3 production chains, 3 enterprise types, and 5–8 market-event definitions.
- These are scope targets for the beta, not permanent content limits or final balance values. The actual content list can be adjusted during implementation and testing.

## 4. Performance principles

These are design constraints and recommendations. Exact algorithms, limits and intervals must be validated by profiling.

### 4.1 Market-demand calculation constraints

- Demand must be calculated from aggregate population/economic indicators, not by iterating over individual NPCs or spawning/ticking entities.
- Do not recalculate every good's demand every Minecraft tick. Update demand in scheduled market periods or when a relevant bounded batch is due.
- Track which goods or aggregate inputs became dirty; recalculate only affected goods where practical instead of rescanning the entire catalog.
- Keep event effects as lightweight modifiers/overlays applied during the relevant aggregate update or quote calculation; do not repeatedly traverse all active events for every NPC or every tick.
- Cache derived demand values between updates. A normal trade should update only the necessary counters/remaining-demand state in constant or near-constant time, not trigger a full market simulation.
- Bound the number of goods processed in one tick/window if an update could create a spike; preserve deterministic results and avoid starvation.
- Avoid unbounded history storage. Use compact rolling aggregates or bounded windows for historical signals; persist only the state needed to reproduce market behavior.
- Keep market-demand logic in the economic core and independent of Minecraft world scans, entity AI, chunk loading and client UI.
- Treat these as architectural constraints, not a mandate for premature low-level optimization. Choose data structures and more complex scheduling only when profiling justifies them.



These are design constraints and recommendations. Exact algorithms, limits and intervals must be validated by profiling.

1. No expensive economy-wide calculations every Minecraft tick.
2. Prefer a hybrid model:
   - immediate, atomic event handling for player trades, balance changes and stock mutations;
   - scheduled/periodic processing for production, aggregate demand/supply updates, price updates and statistics.
3. Production should be scheduled, not implemented as repeated per-tick polling of every enterprise.
4. Do not create a physical Minecraft entity for every abstract NPC or economic participant.
5. Avoid repeated full scans of all enterprises, shops, goods or regions when only a subset changed or became due.
6. Use dirty flags, change tracking, indexed collections or queues where they provide measurable benefit.
7. Critical transactions must remain correct and atomic. Never defer validation in a way that permits stale balances, overselling or duplicate trades.
8. Bound non-critical work per tick or processing window, while preventing unbounded queues and task starvation.
9. Keep client synchronization minimal: send only data needed by the relevant player/UI and only when changed or requested.
10. Avoid disk I/O in hot gameplay paths. Define safe persistence intervals and durability rules for important transactions.
11. Unloaded chunks must not require ticking world entities for abstract economic processes.
12. Offline/catch-up simulation must be bounded and deterministic enough to avoid huge catch-up spikes or unlimited offline profits.
13. Do not invent precise millisecond performance estimates without benchmarks.

## 5. Candidate logical subsystems

Conceptual separation, not a mandate for specific Java class names:

- Economy core: currency representation, balances, validation and atomic transactions.
- Trading: shops, offers, purchases, sales and stock mutation.
- Market: aggregate supply/demand indicators and periodic price calculation.
- Enterprises: recipes, inputs, outputs, production state and due times.
- NPC economic model: abstract demand/supply/worker/customer roles without personal wallets.
- Scheduler: due tasks, priorities, bounded processing and catch-up rules.
- Persistence: versioned saving/loading and corruption handling.
- Networking/UI: server-authoritative state and minimal client updates.

Keep implementation as simple as possible while preserving clear responsibilities.

## 6. Architecture to investigate

Leading candidate: a hybrid event-driven + periodic architecture.

- Events handle operations that must be correct immediately: player purchases, sales, transfers and stock mutations.
- Periodic jobs handle slower processes: production cycles, aggregate demand/supply updates, price recalculation and statistics.
- Scheduled tasks should run only when due; do not poll every object every tick.
- A bounded scheduler may spread non-critical work across ticks to avoid spikes.

This is a candidate to validate, not a finalized implementation specification. Compare fully periodic, fully event-driven and hybrid approaches.

## 7. Open questions — do not decide without the user

- Currency name, denomination and display format.
- Whether emeralds retain a monetary role or are demonetized.
- Additional money sources/sinks beyond the approved 75-coin first-beta starter grant.
- Tax types, rates, thresholds, rounding and collection frequency.
- Banks, deposits, interest, loans and investments.
- Exact price formula, price bounds, update cadence and market aggregation levels.
- NPC demand/supply model and how demand is funded without personal NPC wallets.
- How enterprises account for labor and dispose of outputs beyond the accepted manual/direct-sale paths.
- Enterprise progression tiers and exact operating-cost values, including the boundary between production-only costs and combined daily maintenance plus per-cycle costs.
- Exact enterprise production upgrade costs, resource requirements, progression curves, output growth, cycle-time reductions and caps.
- Exact notification channels, severity rules, deduplication/coalescing, offline delivery and bounded event-journal retention.
- Balance between autonomous world growth and player-driven growth.
- Singleplayer and multiplayer scope.
- Offline production, catch-up caps and unloaded-region behavior.
- Limits for businesses, markets, products, enterprises and scheduled tasks.
- Enterprise creation, ownership and management capacity.
- Exact market cash-budget amount, refresh period, calculation formula, source/replenishment model and treatment of unused cash.
- Exact per-good global demand amounts, refresh period, demand-adjustment formula, bounds and smoothing parameters.
- Exact aggregate indicators/weights for baseline population needs and economic activity; their update cadence and persistence representation.
- Exact item/commodity boundary: which goods are real item stacks, whether any abstract-only goods are allowed, and how modded items are registered.
- Enterprise warehouse capacity, persistence representation and detailed item transfer UX.
- Exact automatic input purchasing rules, retry cadence, notification delivery and player-choice handling when funds are insufficient.
- Whether production outputs are always real ItemStacks and how recipes handle by-products, NBT/components and modded items.
- Exact turnover bands for commission categories other than manual market sales; minimum fee; whether direct-sale tariff rates also receive turnover discounts; currency-unit thresholds and rounding.
- Exact market demand limits and how market liquidity interacts with enterprise direct-sale tariffs.

## 8. Required validation and load testing

- Simulate economy flows and verify accounting consistency.
- Test transactions, rounding, overflow, duplicate operations and invalid states.
- Test production with missing inputs, full output storage, paused enterprises and long elapsed periods.
- Test price stability, oscillation, extreme shortages/surpluses and no-trade periods.
- Test scheduler backlog, bounded work, fairness and mass tasks becoming due simultaneously.
- Where feasible, test representative loads of 100 / 500 / 1,000 / 10,000 abstract enterprises or trading points.
- Measure server-thread time, allocations/GC, memory, save time and network traffic.
- Clearly distinguish theoretical estimates from measured Minecraft runtime results.
- Test item transfer, production and sale paths for duplication, item loss, partial failure and crash/reload consistency.
- Test commission accounting, rolling-window expiry, category isolation, rounding, refunds/reversals and attempts to bypass turnover thresholds by splitting transactions.

## 9. Development workflow

1. Finalize the core gameplay loop and economy rules.
2. Write a clean, implementation-ready design specification.
3. Review it for contradictions, exploits and performance risks.
4. Build a small vertical slice.
5. Test and profile the slice.
6. Expand one subsystem at a time.
7. Update this document when the user explicitly approves or changes a decision.

## 10. Change log

- 2026-12-31 — Added bounded empire-level automatic-sale throughput and internal receiving-stock buffer benefits, surplus-aware supplier routing, and refreshed release-candidate documentation/checklists.

- 2026-12-30 — Initial project handoff document created.
- 2026-12-30 — Recorded simplified NPC model (no individual NPC wallets), player as the main but not necessarily exclusive growth driver, infrequent periodic price updates, and the other AI document as reference material only.
- 2026-12-30 — Recorded the accepted enterprise direction for beta: virtual enterprises without physical buildings, hybrid goods model emphasizing real Minecraft items, and an item/economy adapter boundary. Detailed warehouse, item conversion and market rules remain open.
- 2026-12-30 — Recorded enterprise input supply and output sales direction: manual player delivery, optional player-funded automatic purchasing, player withdrawal/manual market sale, and direct enterprise sale with player-selected tariff.
- 2026-12-30 — Recorded dynamic transaction commission direction: category-specific rolling 30 in-game-day turnover, initial proposed rates and example manual-sale turnover bands; exact tuning remains open.
- 2026-12-30 — Recorded tiered enterprise operating costs: beginner enterprises pay only per production cycle; advanced enterprises pay daily maintenance plus per-cycle costs. Exact tiers and values remain open.
- 2026-12-30 — Recorded insufficient-funds behavior: enterprises stop instead of borrowing or going into negative balance; inventory is preserved. Production automatically resumes with player notification when all prerequisites are met; missed cycles are not backfilled.
- 2026-12-30 — Recorded enterprise production progression direction: progression improves both output per cycle and cycle speed automatically, without a player choice between the two.
- 2026-12-30 — Recorded that enterprise upgrades are purchased by the player with money and resources; production activity does not automatically grant enterprise levels or experience.
- 2026-12-30 — Recorded that paid enterprise upgrades take time to complete and temporarily pause production during modernization; exact durations remain open.
- 2026-12-30 — Recorded sequential enterprise upgrades: one modernization at a time; the next level can only begin after the current one finishes.
- 2026-12-30 — Recorded modernization time behavior: progress continues on server game time while the server runs, including when the player is offline, and pauses during server shutdown.
- 2026-12-30 — Recorded the first-beta market direction: one shared global market with finite demand per good, shared by all players and enterprises; quantities and refresh rules remain open.
- 2026-12-30 — Confirmed that unused global market demand expires at the end of each market period and does not carry over.
- 2026-12-30 — Confirmed dynamic global demand: per-good demand allowances may respond to economic conditions, but changes must be bounded and smoothed and must not grow without limit from player sales alone.
- 2026-12-30 — Confirmed aggregate demand sources: abstract-world baseline needs, broader economic activity and market events. Added explicit performance constraints to avoid per-NPC/per-tick simulation, full-catalog recalculation and unbounded history.

- 2026-12-31 — Implemented the agreed per-enterprise direct-sale tariff selection (Economy 4%, Standard 6%, Premium 8%), owner validation, persistence and application to manual/automatic warehouse sales. Unspecified tier quantity caps and tariff turnover discounts remain open.
- 2026-12-30 — Confirmed that the shared global market has a finite aggregate cash budget in addition to finite per-good demand; a sale must satisfy both limits. Budget funding, replenishment and exact values remain open.
- 2026-12-30 — Confirmed selective economic notifications as a first-beta requirement: important market and enterprise events should reach relevant players, while routine trades and minor changes should not spam them. Delivery details and journal retention remain open.
- 2026-12-30 — Confirmed a deliberately limited first-beta content scope; initial planning targets are 6–10 goods, 2–3 production chains, 3 enterprise types and 5–8 event definitions, subject to testing and adjustment.

## Maintenance and security

When a decision is approved, update the relevant section and this change log. Keep accepted decisions separate from proposals and unresolved questions. Never store passwords, access tokens, private keys, personal data or Minecraft world saves in this repository.

## 12. Implementation status — 2026-12-30

This section records code that exists in the repository; it does not imply full in-game validation.

### Enterprise implementation now present

- EnterpriseState and EnterpriseRegistry provide world-scoped virtual enterprise lifecycle and ownership state.
- EnterpriseUpgradePlan stores target level, upgrade duration, next cycle duration, output multiplier, money cost and stable item-ID resource costs.
- EconomyState persists enterprise lifecycle data and real ItemStack warehouse slots in the overworld PersistentState.
- Warehouse item stacks are serialized with ItemStack.CODEC and registry-aware RegistryOps; the persistence data version is 6.
- Owner-checked APIs exist for installing warehouses, depositing from player inventory, withdrawing to player inventory, removing enterprises, viewing owner snapshots, production, upgrade purchase and validated resume.
- Production uses real input/output stacks and preflights missing inputs and output capacity. Inventory state is rolled back if payment fails; successful cycles charge the owner's personal account.
- Upgrade purchase preflights funds and item requirements, consumes actual inventory resources and starts the timed upgrade. Failed preflight leaves money and inventory unchanged.
- A low-frequency world ticker checks upgrade completion once per in-game second using persistent world time. It does not depend on loaded chunks or player presence.
- A server-authoritative enterprise snapshot is sent only to the requesting owner and displayed in the Enterprises screen. It includes status, level, next-cycle remaining time and a compact warehouse summary.

### Current limitations — do not treat as completed

- Purchasable enterprise definitions and production profiles load from datapacks. Beta-1 now bundles `farm`, `sawmill` and `bakery` definitions and recipes; the purchase service debits the personal account and creates the virtual enterprise plus warehouse with rollback on failure.
- Production cycles run through a bounded in-memory priority queue rebuilt from persistent world deadlines. The queue handles production, upgrades and recovery retries; it processes at most 16 due tasks per in-game second and does not scan every enterprise every tick. Completed tasks update their own queue entries incrementally, avoiding a global rebuild that could indefinitely postpone stopped-enterprise retries.
- Enterprise production profiles are loaded server-side from datapack resources under `data/<namespace>/enterprise_recipes/*.json`. The loader validates registry item IDs and rejects duplicate enterprise profiles. Beta-1 bundles three validated profiles (farm, sawmill, bakery); broader chains remain post-beta.
- Direct enterprise sales support owner-selected Economy (4%), Standard (6%) and Premium (8%) tariffs per enterprise. The selected tariff applies to manual and automatic warehouse sales, persists in data version 19, and defaults to Economy for older worlds. Sales use the separate ENTERPRISE_DIRECT_SALE turnover category, validate catalog good IDs, provide a non-mutating preview and require separate confirmation. Additional tier quantity caps and turnover discounts remain unresolved.
- Owner-scoped networking and UI expose enterprise purchase, selection, start/resume, real-item warehouse deposit/withdraw, Beta-1 upgrade requests, procurement settings and auto-sale settings.
- Automatic enterprise input procurement is implemented: it can use internal transfers from owned warehouses and player-funded market purchases, with preferred supplier/fallback controls, donor reserves, target cycles, spend caps, market availability checks and a bounded retry cooldown. Fallback suppliers are ranked by available surplus after donor reserves (largest first), while an explicitly preferred supplier retains priority; stable enterprise IDs break ties. Empire progression also increases the destination's internal-supply stock target by one recipe cycle per three levels above level 1, capped at four total cycles; this only changes the destination buffer and never bypasses donor reserves or ownership checks. Automatic purchases use the empire-scaled 1.5–2.5% commission and are constrained by both the configured spend limit and the player's actual available balance. Each ingredient batch is atomic; insufficient funds stop the procurement pass without buying later ingredients. Manual market purchases remain separate.
- Automatic warehouse sale of surplus production is configurable per enterprise, with per-good reserves and a shared per-cycle item limit. It uses the existing direct-sale transaction and market constraints; it is disabled by default. Empire level adds 16 items to the configured per-cycle allowance per level above level 1, capped at +192 items, while the effective cap remains 1,000,000 items per cycle.
- Enterprise financial statistics track completed cycles, produced items, production costs, procurement costs, sold items, gross sales and commissions. Internal warehouse transfers are not treated as costs; upgrade spending is tracked separately from operating results.
- Enterprises stopped for missing inputs, full output storage or insufficient funds receive bounded automatic resume retries every 200 in-game ticks. Manually disabled enterprises and enterprises awaiting an explicit post-upgrade resume are not auto-started.
- Owners currently online receive localized chat notices for production stoppage, automatic resumption and upgrade completion. Offline missed-event journal/delivery and richer notification controls are not yet implemented.
- Persisted output multipliers now affect actual recipe output quantities. Fractional item quantities round down; output is bounded to the maximum warehouse slot capacity.
- ItemStack warehouse serialization, inventory adapters, registry-backed warehouse/production tests and automatic-sale/internal-logistics integration tests are included in the CI test runtime. This does not replace real-client validation of inventory interactions, datapack reload, world save/reload or multiplayer ownership; those remain on the owner acceptance checklist.
- The first-beta starter grant is approved at 75 coins (7,500 smallest units at 100 units per coin), issued once per player per world. Existing worlds that already received the earlier development grant are not retroactively debited, because spent/granted funds cannot be reliably distinguished from later legitimate transactions. Money issuance beyond this starter grant, initial enterprise prices and concrete production recipes remain unresolved; do not invent them in code.

### Verification notes

- The build workflow passed for the enterprise warehouse transfer, enterprise cycle integration, enterprise snapshot UI, world ticker and rollback-safe production commits listed in the latest commit history.
- The atomic upgrade-purchase commit has a successful GitHub Actions run.
- The non-mutating production preview, validated resume API and bounded automatic retry scheduler have completed successful GitHub Actions builds.
- Direct enterprise sale, its separate turnover category, the due-time scheduler, the datapack profile loader, and the enterprise definition/purchase flow have successful compile/test workflow runs. The scheduler has dedicated unit tests for bounded batches, deterministic ordering, rescheduling and restored deadlines. The purchase and networking changes were subsequently extended with owner-checked warehouse/start requests; verify the newest CI run before treating those latest changes as green.
- Never treat a successful compile as proof of in-game behavior.

### Market implementation update — 2026-12-30

- Added `CoreGoodCatalog` with eight stable first-beta ordinary commodity IDs: wheat, bread, carrot, potato, oak log, stone, iron ingot and copper ingot. This defines identities only; it does not invent prices or demand.
- Added `MarketSignals`: bounded per-good aggregate demand/supply counters, immutable snapshots, resettable update windows and restore validation.
- `EconomyState` now persists aggregate market signals, quote books, market periods, the one-time starter-grant ledger and the active market-period index (data version 9).
- Added server-side APIs to record baseline demand and supply and to apply one deterministic price update to the persisted quote book.
- Successful enterprise production now contributes its produced quantities to the aggregate supply counters for goods in the core catalogue. Failed cycles do not affect market supply.
- Price update consumes a single aggregate snapshot, preserves quote demand allowances, increments the quote revision and clears the consumed signal window.
- Added unit tests for signal aggregation, saturation, immutable snapshots, restore validation and core commodity identity.
- Beta-1 now supplies a 12,000-world-tick market cadence, stable baseline signals, initial quote values, per-good price bounds, finite demand allowances and a finite shared cash budget. Random events and seasonal modifiers remain post-beta.


### First-beta vertical-slice update — 2026-12-30

- Enterprise definition and recipe catalogs now register server-data reload listeners. `/reload` parses replacements separately and swaps validated catalogs atomically; catalog unit tests cover successful replacement, empty replacement and invalid replacement behavior.
- Owner enterprise snapshots now include the stable UUID needed for server-authoritative management requests.
- The Enterprises screen now supports purchasing all three bundled Beta-1 enterprises, selecting among owned enterprises, starting/resuming production, depositing/withdrawing real inventory items, and requesting level-2/level-3 upgrades. All mutations remain server-authoritative.
- Beta-1 enterprise management now covers the basic manual production loop and timed upgrades. Direct-sale tariff UI and automatic input purchasing remain outside Beta-1.
- The latest intermediate test failure in EnterpriseRecipeCatalogTest was caused by the earlier Map.of test setup and was corrected in the subsequent commit. The corrected latest baseline build passed; the new enterprise UI commits are undergoing CI and must be verified before release claims.
- Beta-1 vertical slice now includes bundled farm/sawmill/bakery definitions and recipes, the approved 75-coin starter grant, a configured eight-good global market, manual inventory sales, and the initial market period scheduler. Remaining validation is a full CI pass and in-game testing by the owner.


### Starter balance decision — 2026-12-30

- Approved first-beta starting balance: **75 coins**.
- Internal denomination for this balance: 100 smallest units per coin; the account receives **7,500 units**.
- The grant is issued once per player per world and persisted to prevent reconnect/restart duplication.
- This supersedes the erroneous 50,000-unit development value.
- Existing worlds that already received 50,000 units are not automatically debited: current balances may include legitimate later earnings or spending, so subtracting the difference would risk removing earned money. The corrected grant applies to new grants/new worlds.


### Beta-1 playable economy implementation — 2026-12-30

- Added `BetaMarketService`: initializes the global market, refreshes it every 12,000 overworld world ticks, updates prices with per-good 55%–125% bounds and ±12% movement, refreshes finite per-good demand and the shared cash budget, and persists the market-period index.
- Added first-beta market tuning for wheat, bread, carrot, potato, oak logs, stone, iron ingots and copper ingots. Baseline demand and supply are balanced to avoid passive one-way price drift; committed player sales and enterprise production add supply pressure.
- Added a server-authoritative manual market sale request and UI. Inventory removal is rolled back if the market rejects the sale. Successful sales update the player account, rolling commission turnover and market supply signals.
- Added bundled `farm`, `sawmill` and `bakery` definitions and recipes. Beta-1 inputs are supplied manually by the player; outputs are real warehouse ItemStacks and can be withdrawn and sold.
- Added selection among multiple owned enterprises and a Beta-1 upgrade policy for levels 2 and 3, with money/resource preflight and timed modernization.
- Updated bank display and transfer input to use coins (100 internal units per coin) rather than raw cents.
- Full Beta-1 tuning and explicit post-beta exclusions are documented in `docs/BETA_1_BALANCE.md`.
- CI must be checked against the latest commit before treating the current branch as green. No in-game Fabric verification has been performed yet.


### Manual market purchase and transaction hardening — 2026-12-30

- The market UI now allows selecting a supported catalog good and buying a validated quantity through a server-authoritative request.
- Purchases consume persisted aggregate market supply signals generated by committed player sales and enterprise production; they do not conjure goods or bypass the market's recorded stock.
- The server checks catalog identity, quantity bounds, account balance, available market supply and player inventory capacity before committing.
- Delivery is split into legal Minecraft stack sizes. If insertion unexpectedly fails, the exact pre-purchase main-inventory slot snapshot is restored before the stock and money rollback, avoiding accidental removal of previously owned matching items.
- The UI displays compact good/price/demand/stock rows. This needs in-game layout and interaction testing at multiple GUI scales and screen sizes.
- CI compile/test success does not replace owner testing of real inventory delivery, world reload persistence, and UI selection.


### Enterprise warehouse transfer hardening — 2026-12-30

- Player-to-warehouse deposits now snapshot both sides before mutation and restore exact player inventory and warehouse slots if an unexpected transfer divergence occurs.
- Warehouse-to-player withdrawals use the same two-sided rollback strategy. Partial insertion is measured before warehouse extraction; any failed extraction restores both locations.
- Successful transfers explicitly mark the player inventory dirty.
- This is defensive transaction handling, not a change to recipes, costs, production cadence, or Beta-1 balance.
- ItemStack-dependent warehouse tests remain disabled until a safe Fabric-launched game-test bootstrap is available; verify deposit/withdraw behavior in a real client world.

### Enterprise scheduler and UI transport hardening — 2026-12-30

- Added scheduler regression coverage for queue rebuilds after world-time recovery, removal of transient tasks, automatic retry deadlines based on the current world time, and zero-budget polling without task loss.
- Enterprise snapshots now have an explicit character budget below the payload hard limit. If a player's enterprise list exceeds the presentation budget, the response is truncated at an enterprise boundary instead of throwing while constructing the network payload.
- Warehouse snapshots now send only the first 12 slot records because the current UI renders only those slots. The payload separately carries total warehouse slot count and total occupied slot count, so the compact grid can show an accurate occupancy label without transmitting unused slot records.
- Long custom item display names are bounded in the summary to prevent oversized presentation data.
- The client panel width now adapts to narrow game windows instead of enforcing a 300-pixel minimum that could extend beyond the viewport.
- These are presentation/network/performance safeguards only. They do not change production recipes, prices, cycle costs, market liquidity, or other unresolved economic balance values.
- The latest scheduler recovery tests passed CI. The snapshot transport and narrow-window UI changes require the current in-flight CI run plus owner in-game checks; they are not yet treated as verified in-game.


### Responsive panel and home navigation follow-up — 2026-12-30

- The main EconGrowth panel now uses wider viewport tiers (up to 680 GUI units) and clamps its width to the available viewport with side margins.
- Enterprise action controls and the return control are anchored to the panel's current height; the panel no longer assumes the previous fixed minimum height.
- Home navigation buttons are positioned below the dashboard cards rather than over their lower captions. Dashboard card descriptions are trimmed to their own card width on compact panels.
- These are client presentation changes only. They do not alter economy rules, prices, recipes, or server authority.
- CI passed for the responsive panel sizing, enterprise control anchoring, narrow-viewport width clamp, viewport checklist and home-navigation follow-up in the successful workflow run `52805641101` (commit `0162d555`). In-game verification remains outstanding.


### Release stabilization checkpoint — 2026-12-30

- Verified GitHub Actions run `52805641101` on commit `0162d5555657499fbcb93166e0901057335ae2f2`: the complete build workflow succeeded, including Java compilation, client compilation, test compilation, unit tests, mod packaging and artifact upload.
- JUnit report totals: 133 tests discovered, 122 executed, 0 failures, 0 errors, 11 skipped. All 11 skipped tests belong to the two Minecraft registry-dependent classes: 6 warehouse tests and 5 production-service tests. These are explicitly disabled, not passing; they still require a launched Fabric GameTest environment or manual in-game validation.
- Downloaded Beta-1 artifact from that exact run and verified the JAR contains the mod metadata, EconGrowth client screen, enterprise scheduler and bundled GUI textures. JAR SHA-256: `9ed32393af029643fd59f12b9770917f9e60e4e98f8675db37d3b2d3d7e63328`.
- This confirms a reproducible CI build artifact, not a release approval. Fresh-world gameplay, inventory/warehouse transactions, save/reload, multiplayer ownership and GUI viewport checks remain owner in-game checks.


### Expanded production and commodity content — 2026-12-31

- The bundled playable catalogue now contains seventeen virtual enterprises spanning agriculture, forestry, baking, construction materials, textiles, food processing, paper, pottery, books and metal refining.
- The complete release commodity catalogue contains 42 real-item market goods, including raw ores, common farm and crafting inputs, processed foods, textiles, building materials and metal products.
- New production chains consume ordinary Minecraft resources and fuel: clay balls + coal to bricks, sand + coal to glass, oak logs to charcoal, sugar cane to paper, and stone to stone bricks. Common factory inputs are also market goods, so the existing player-funded procurement system can restock these production lines automatically.
- New enterprises use the same persistent real-item warehouses, owner-scoped networking, bounded production scheduler, procurement, auto-sale and direct-sale tariff flows as existing enterprises.
- All seventeen enterprises have level 2 and level 3 modernization plans; level 4 remains unavailable. New upgrade costs are initial balance values and require in-game tuning.
- Market rotation expanded to thirteen deterministic periods, including construction, publishing and fuel-demand shocks. Price updates remain periodic and bounded.
- The original 75-coin starter grant, original eight good prices, server-authoritative transactions, no-debt behavior and chunk-independent simulation remain unchanged.

- Existing world saves with the earlier market catalogue are migrated in place: missing quotes and demand buckets are added at current base policy while existing quotes, consumed demand and remaining cash are preserved.


### Enterprise development milestones — implemented

- Each enterprise now shows three long-term tracks derived from its existing persisted lifetime counters: production cycles, sold items and positive net business result.
- Each track has four milestones, a current percentage, completed-stage count and remaining amount to its next target.
- Mastery is the combined count of completed milestones (0–12), making long-term progress visible without adding a separate currency or artificial claim loop.
- Progress is derived from existing statistics, so old saves migrate automatically and no additional per-tick work or NBT fields are required.
- Negative enterprise results never count toward profit milestones; progress cannot be farmed by costs or failed sales.


### Owner-wide enterprise portfolio analytics

- The enterprise overview now starts with an aggregate economic-empire summary across all enterprises owned by the requesting player.
- It totals enterprise count, completed production cycles, produced/sold items, gross sales, commissions, total recorded costs and net result.
- Aggregation is derived from existing owner-scoped enterprise statistics; no additional persistent fields, scheduled work or world migration are required.
- Long totals saturate safely instead of wrapping, and the portfolio can explicitly show negative net results.


### Owner-wide empire progression

- The owner-wide enterprise overview includes an empire level and title derived from three portfolio milestone tracks: enterprise expansion, completed production cycles, and positive net sales.
- Each track has four milestones and shows completed steps, percent, and remaining amount.
- Level is calculated from the twelve completed milestones; it is not a spendable currency. It unlocks bounded operating and procurement efficiencies described below.
- All values derive from existing enterprise portfolio counters, so no additional save migration or tick processing is needed.
- The portfolio summary uses actual newline separators in its text protocol.


### Empire management benefits

- Owner-wide empire progression unlocks a modest operational cost reduction: 0.5% per empire level above level 1, capped at 5%.
- The reduction applies only to enterprise production cycle operating costs, after the enterprise's own specialization multiplier.
- Empire scale also reduces automatic market-procurement commission from 2.5% by 0.1 percentage point per level above level 1, capped at a 1.5% rate. The minimum transaction fee remains unchanged.
- The procurement rate is calculated from the owner's existing portfolio and used consistently for affordability previews and the atomic warehouse purchase; it is not applied to manual player purchases or direct sales.
- Empire level also adds sixteen items to each configured automatic-sale per-cycle allowance per level above level 1, capped at +192 items. The configured owner limit is never reduced, and the final effective allowance remains capped at 1,000,000 items per cycle; market demand, market cash and warehouse reserves still constrain every sale.
- Internal logistics gains one additional receiving-stock target cycle per three empire levels above level 1, up to four total cycles. Fallback suppliers are ranked by available surplus after donor reserves (largest first), while an explicitly preferred supplier retains priority; stable enterprise IDs break ties. The owner's configured target remains a minimum, the donor's own next-cycle reserve is never reduced, and transfers still move only real items between warehouses owned by the same player.
- The empire overview displays all active benefits. Calculations remain server-authoritative and require no new persisted fields, currency, debt, per-tick work, or world migration.

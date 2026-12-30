# EconGrowth 2.0 — Working Architecture

This document describes implementation boundaries for the first beta. It records architectural constraints, not unresolved gameplay balance values.

## 1. Runtime layers

### Minecraft integration
Owns Fabric entrypoints, server lifecycle hooks, item stacks, player inventories, network packets, screens, and Minecraft persistence APIs.

- Common/server-safe code lives under `src/main/java`.
- Client-only screens, rendering, and client initialization live under `src/client/java`.
- Dedicated servers must never load client-only classes.

### Application services
Coordinate player-facing use cases: deposit items, withdraw items, quote a trade, confirm a sale, start an upgrade, or request an enterprise action. They validate requests and call domain services. They do not own a second copy of balances or item stock.

### Economic domain core
Plain Java logic with no dependency on `World`, `Entity`, `BlockPos`, `ItemStack`, screens, or packet classes.

Logical responsibilities include money and ledger invariants, trade validation, market demand and cash-budget accounting, enterprise production and upgrade state, event effects and scheduled work.

### Persistence and adapters
Translate domain state to Minecraft/world persistence and translate real Minecraft items to stable economic item identifiers. The first beta's enterprise warehouse must have one authoritative owner for each real item stack.

## 2. Data ownership and authority

- The logical server is authoritative for balances, market state, enterprise state, item transfers, production, and sales.
- Client screens display snapshots and submit requests; they never decide prices, fees, balances, stock availability, or transaction success.
- A real item stack must exist in exactly one authoritative inventory/storage location at a time.
- The economic core stores stable identifiers and domain values, not live Minecraft object references.
- Persistence must be versioned. Item movement, production, and sale paths need explicit recovery/idempotency design before they are enabled.

## 3. Processing model

Use immediate server-thread operations for player requests and invariants, scheduled work for production/market/event processing, and no economy-wide calculations every Minecraft tick. Scheduled work must be bounded and independent of loaded chunks.

## 4. Implemented primitives

### Money
Exact non-negative `long` units with checked arithmetic. Beta-1 uses 100 smallest units per coin, displays balances in coins, starts new players with 75 coins, and rounds commissions upward. Additional money sources/sinks beyond the approved Beta-1 loop remain open.

### Ledger
In-memory server-thread-confined accounts and atomic transfers. Immutable snapshots can now be exported and restored at the persistence boundary. Opening balances remain trusted initialization only.

### World persistence
`EconomyState` is stored in the overworld `PersistentStateManager`, currently data version 9. Player accounts use stable UUID-based IDs and receive one persisted 75-coin starter grant per player per world. The server thread owns all mutations; changes mark the state dirty for normal world saving.

The persisted format stores account IDs and exact integer balances. Unknown versions, duplicate IDs, invalid IDs, and negative balances fail loading rather than silently corrupting money.

## 5. Beta-1 implementation status

- Account ownership, server-authoritative transfers, and the persisted 75-coin starter grant are implemented.
- The eight-good shared market has initial prices, bounded dynamic pricing, finite per-good demand, a finite period cash budget, 12,000-tick periods, and persisted period state.
- Manual player inventory sales are exposed through the market UI and use rolling 30-day commissions.
- Manual market purchases are server-authoritative: the player selects a catalog good and quantity; the transaction checks persisted aggregate stock, balance and inventory capacity, then commits the money, stock and real item delivery together. A failed insertion restores the exact pre-purchase inventory slots.
- Beta-1 bundles three virtual enterprises (farm, sawmill, bakery), real-item warehouses, production recipes, scheduled production, and level-2/level-3 timed upgrades.
- The Enterprises UI supports purchasing, selecting, starting, depositing, withdrawing and upgrading owned enterprises.
- The Bank UI displays coin denominations and supports player-to-player transfers.
- Post-beta: automatic input purchasing, standing sales plans, direct-sale tariff UI, random events/seasons, T3/T4 maintenance taxes, larger catalogues, and broader progression gates.
- Full Minecraft in-game validation remains outstanding; CI compilation and unit tests are not a substitute for owner testing.

## 6. Testing policy

Pure domain rules require unit tests. Minecraft adapters require integration tests or explicit in-game test plans. Test exact arithmetic, overflow, transaction atomicity, persistence reloads, production constraints, demand/cash limits and item duplication/loss. Performance claims require profiling.

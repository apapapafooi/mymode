# EconGrowth 2.0 — Working Architecture

This document describes the implementation boundaries for the first beta.
It records architectural constraints, not unresolved gameplay balance values.

## 1. Runtime layers

### Minecraft integration
Owns Fabric entrypoints, server lifecycle hooks, item stacks, player inventories,
network packets, screens, and Minecraft persistence APIs.

- Common/server-safe code lives under `src/main/java`.
- Client-only screens, rendering, and client initialization live under
  `src/client/java`.
- Dedicated servers must never load client-only classes.

### Application services
Coordinate player-facing use cases: deposit items, withdraw items, quote a
trade, confirm a sale, start an upgrade, or request an enterprise action.
They validate the request and call domain services. They do not own a second
copy of balances or item stock.

### Economic domain core
Plain Java logic with no dependency on `World`, `Entity`, `BlockPos`,
`ItemStack`, screens, or packet classes.

Logical responsibilities:
- money and ledger invariants;
- trade validation and transaction rules;
- market demand and cash-budget accounting;
- enterprise production and upgrade state;
- event effects and scheduled economic work.

These are responsibility boundaries, not a requirement to create one class
per bullet or a large framework in advance.

### Persistence and adapters
Translate domain state to Minecraft/world persistence and translate real
Minecraft items to stable economic item identifiers. The first beta's
enterprise warehouse must have one authoritative owner for each real item
stack; do not mirror the same stock in a virtual quantity counter.

## 2. Data ownership and authority

- The logical server is authoritative for balances, market state, enterprise
  state, item transfers, production, and sales.
- Client screens display snapshots and submit requests; they never decide
  prices, fees, balances, stock availability, or transaction success.
- A real item stack must exist in exactly one authoritative inventory/storage
  location at a time. Market statistics may count activity, but must not become
  a second spendable stock.
- The economic core stores stable identifiers and domain values, not live
  Minecraft object references.
- Persistence must be versioned. Item movement, production, and sale paths need
  explicit recovery/idempotency design before they are implemented.

## 3. Processing model

Use a hybrid model:

1. Immediate server-thread operations for player requests and invariants:
   validate, reserve/transfer, commit, and report the result.
2. Scheduled work for production cycles, market-period refresh, price updates,
   event lifecycle, and compact statistics.
3. No economy-wide calculation on every Minecraft tick.
4. Scheduled work must be bounded and must not require loaded chunks or
   ticking entities for virtual enterprises.
5. Recalculate only affected goods/enterprises when practical; avoid repeated
   full scans and unbounded transaction history.
6. Keep disk I/O out of hot gameplay paths. Define durability boundaries for
   valuable item and money transfers before enabling them.

The exact scheduler, market-period length, pricing formula, and persistence
format remain implementation decisions to validate against the gameplay spec.

## 4. Initial package direction

The package tree should remain small and grow with implemented features:

- `ru.econgrowth` — Fabric entrypoint and mod-wide wiring.
- `ru.econgrowth.economy.money` — exact money value types.
- `ru.econgrowth.economy.ledger` — in-memory account balances and atomic
  server-thread transfers (initial primitive implemented; persistence,
  authorization, issuance policy and idempotency remain future work).
- `ru.econgrowth.market` — shared demand, cash budget, quotes, and prices
  (not implemented yet).
- `ru.econgrowth.enterprise` — production, warehouses, upgrades, and state
  (not implemented yet).
- `ru.econgrowth.item` — item identifiers and Minecraft item adapters
  (not implemented yet).
- `ru.econgrowth.persistence` — versioned serialization and recovery
  (not implemented yet).
- `ru.econgrowth.network` — server-authoritative request/response transport
  (not implemented yet).
- `ru.econgrowth.client` — client-only UI and rendering.

Do not create empty packages or speculative abstractions before a feature needs
them.

## 5. First implemented domain primitive: Money

`Money` stores a non-negative `long` amount in the smallest internal
accounting unit. It uses checked arithmetic and does not expose floating-point
operations.

Intentionally not decided here:
- currency name or symbol;
- relationship to emeralds;
- display formatting;
- conversion to decimal denominations;
- starting balances, money sources, sinks, taxes, or fees;
- rounding rules for percentages.

The type is a safe arithmetic foundation, not a complete currency system.

## 6. Ledger primitive boundaries

The initial `Ledger` is an in-memory, logical-server-thread-confined
component. It supports account creation with an explicitly supplied opening
balance, balance lookup, and atomic transfers.

- Account creation/opening balances are a trusted initialization boundary;
  never expose them directly to clients or player commands.
- A transfer validates both accounts and available funds, computes both
  resulting balances with checked arithmetic, and only then mutates either
  balance.
- The ledger does not yet decide who owns an account or who may spend from it.
- It does not define where money comes from, how money is destroyed, or any
  currency denomination.
- It does not yet persist balances or provide durable transaction IDs,
  replay protection, or a transaction journal. Those are required before
  player-facing financial operations are enabled.
- All calls currently assume the logical server thread; do not call it from
  arbitrary worker threads.

## 7. Testing policy

- Pure domain rules should have automated unit tests and should not require a
  running Minecraft world.
- Minecraft adapters need integration tests or explicit in-game test plans.
- Test exact arithmetic, overflow, invalid states, transaction atomicity,
  production constraints, demand and cash limits, persistence reloads, and
  item duplication/loss.
- Performance claims require profiling; do not infer server tick costs from
  code inspection alone.

# EconGrowth 2.0

A server-authoritative economic progression mod for **Minecraft 1.21.1**, **Fabric** and **Java 21**.

> **Status:** release candidate in active validation. Automated CI covers compilation and the enabled test suite; a real Minecraft client/server acceptance pass is still required before calling the release stable.

## Requirements

- Minecraft 1.21.1
- Fabric Loader 0.16.9 or newer
- Fabric API for Minecraft 1.21.1
- Java 21

## Installation

1. Install Fabric Loader for Minecraft 1.21.1.
2. Install the matching Fabric API.
3. Download the **econgrowth-beta-1** artifact from the newest successful [GitHub Actions build on main](https://github.com/apapapafooi/mymode/actions/workflows/build.yml?query=branch%3Amain), extract it and put `econgrowth-0.1.0-beta.jar` into the client's `mods` folder.
4. For multiplayer, install the same JAR and required Fabric API on the dedicated server as well as every client; EconGrowth runs on both sides.
5. Launch the game and create a new world for the first test.
6. Press **O** in-game to open the EconGrowth menu.

Back up existing worlds before testing. New players receive **75.00 coins exactly once per player UUID per world**. Existing development worlds retain their saved balances.

## Quick start

1. Join a fresh world and press **O** to open EconGrowth.
2. Start with **75.00 coins**. Open Market, hold an eligible item in your main hand and use the sell-from-hand action to earn the remaining money for your first enterprise (the cheapest currently costs 120 coins).
3. Buy an enterprise, open its management page, and deposit the real Minecraft ingredients shown by its recipe.
4. Start production and let the scheduled cycle finish. Withdraw the produced items and sell them on the market, or configure direct/automatic enterprise sales.
5. Expand your portfolio, unlock specializations and empire benefits, and use internal logistics to move surplus inputs between your own enterprises.

The shared market has finite per-good demand and a finite cash budget. Prices, available demand and market events update on the in-game market schedule; a depleted market may require waiting for the next period.

## Gameplay

### Player economy and market

- Persistent player accounts, exact integer currency and server-authoritative transfers.
- One shared world market with **42 ordinary Minecraft goods** and finite per-good demand and cash budgets.
- Scheduled market prices and **13 deterministic market events**.
- Manual player inventory sales and purchases with server-side validation and atomic item/money handling.
- Daily delivery contracts with persistent reputation ranks, streak progression and reward bonuses.

### Enterprises and production

- **17 virtual enterprises** spanning agriculture, forestry, baking, construction materials, textiles, food processing, paper, pottery, books and metal refining.
- Real Minecraft item stacks in persistent enterprise warehouses.
- Scheduled, chunk-independent production with timed level-2/level-3 modernization.
- Four operating specializations that change real recipe output and operating costs.
- Configurable automatic input procurement, spending caps, preferred internal suppliers, fallback routing and donor reserves.
- Internal warehouse logistics that transfer real surplus between enterprises owned by the same player.
- Configurable automatic surplus sales, per-good reserves, per-cycle limits and direct-sale tariffs.
- A dedicated searchable, paginated warehouse workspace with manual deposit/withdraw, direct sale and inter-enterprise transfer actions.
- Lifetime enterprise financial statistics and owner-wide empire progression.

### Empire progression benefits

As the player's portfolio grows, it unlocks bounded operating efficiencies:
- Lower production operating costs, capped at 5%.
- Lower automatic-procurement commission, from 2.5% down to 1.5%.
- Higher automatic-sale throughput, capped at +192 items per cycle.
- Larger internal receiving-stock buffers, capped at four target cycles.

Market demand, market cash, warehouse capacity, configured safety reserves and ownership checks remain authoritative. Empire benefits do not create items or money.

## Performance and economy rules

- Enterprises are virtual and independent of loaded chunks.
- Production and market work use bounded, scheduled processing rather than continuous NPC simulation.
- No individual NPC wallets, pathfinding or per-tick business simulation.
- Enterprises never take on debt: production stops when money, inputs or output capacity are insufficient.
- No offline wall-clock catch-up or unbounded production backlog.
- The server is authoritative for balances, stock, ownership, prices and transactions.

## Build from source

Requirements: Java 21 and the included Gradle Wrapper.

Linux/macOS:

```bash
./gradlew build
```

Windows:

```bat
gradlew.bat build
```

The remapped mod JAR is produced in `build/libs/`.

## Verification and release checklist

- GitHub Actions compiles common/client/test code, runs the enabled JUnit suite and packages the mod.
- CI tests cover core economic rules, ownership, transaction rollback, production, market limits, enterprise logistics and progression benefits.
- Fresh-world play, real inventory behavior, datapack reload, GUI scaling, multiplayer ownership and world save/reload still require in-game acceptance.
- See [`docs/BETA_1_TEST_CHECKLIST.md`](docs/BETA_1_TEST_CHECKLIST.md) for the owner validation procedure.
- See [`docs/PROJECT_CONTEXT.md`](docs/PROJECT_CONTEXT.md) for the current implementation baseline and accepted design constraints.

The current build is a playable release candidate. Download it from [the successful build artifact](https://github.com/apapapafooi/mymode/actions/runs/52923522034). It is not yet a fully validated stable release until the in-game checklist is completed.

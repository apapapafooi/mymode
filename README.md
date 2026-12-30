# EconGrowth

EconGrowth is a server-authoritative economy mod for **Minecraft 1.21.1** on **Fabric**.

> **Current build:** 0.1.0-beta. This is a beta candidate, not a final stable release. Real-world gameplay and save/reload validation are still required.

## Requirements

- Minecraft 1.21.1
- Fabric Loader 0.16.9 or newer
- Fabric API for Minecraft 1.21.1
- Java 21

## Installation

1. Install Fabric Loader for Minecraft 1.21.1.
2. Install the matching Fabric API.
3. Put `econgrowth-0.1.0-beta.jar` into the instance's `mods` folder.
4. Launch the game and create a new world for the first test.
5. Press **O** in-game to open the EconGrowth menu.

Back up existing worlds before testing a beta build. The initial 75-coin grant is issued once per player UUID per world; older development worlds may already contain a previous test balance.

## Current playable gameplay

- Player accounts and a one-time 75-coin starter grant.
- One shared world market with 42 ordinary goods (including the new factories' inputs), scheduled prices, finite per-good demand, thirteen deterministic market events and a finite cash budget.
- Manual player-inventory sales with server-side validation and commission.
- Manual market purchases from recorded market supply.
- One personal daily delivery contract per player, with a 135% base payout and persistent reputation bonuses.
- Five market reputation ranks, consecutive-day delivery streaks and up to 20% additional future contract reward.
- Seventeen virtual enterprises covering farming, forestry, baking, construction materials, textiles, food processing, paper, pottery, books and metal refining.
- Real Minecraft item stacks in persistent enterprise warehouses.
- Manual warehouse transfers, scheduled production and timed level-2/level-3 upgrades.
- Four level-2 enterprise operating specializations that change real recipe output and operating costs.
- Server-authoritative ownership and economic transactions.

The economy is designed around aggregate, scheduled calculations rather than per-NPC or per-tick simulation.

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

## Verification and known beta limitations

- The GitHub Actions build compiles common/client/test code, runs the enabled JUnit suite and packages the mod.
- The Minecraft registry-dependent warehouse and production test classes are currently disabled in plain JUnit because they require a launched Fabric test environment. They are **not** counted as passing tests.
- Inventory transfers, production with real ItemStacks, datapack reload, GUI scaling, multiplayer ownership and world save/reload still require in-game verification.
- Seasonal simulation, T3/T4 daily maintenance and progression beyond enterprise level 3 remain outside the current playable scope. Automatic input procurement, configurable automatic warehouse sales and direct enterprise-sale tariffs are implemented.

Before reporting a beta issue, include the Minecraft/Fabric versions, reproduction steps and `latest.log`. Use a copy of the world when testing persistence.

## Project layout

- `src/main/java` — common/server-safe mod and economy code.
- `src/client/java` — client-only initialization and UI/rendering.
- `src/main/resources` — Fabric metadata, translations and shared resources.
- `docs/BETA_1_TEST_CHECKLIST.md` — owner in-game acceptance checklist.
- `docs/PROJECT_CONTEXT.md` — accepted project decisions and implementation status.

The economic domain layer is intended to remain separate from Minecraft world, entity and UI code. No code or runtime dependency is taken from other mod repositories.

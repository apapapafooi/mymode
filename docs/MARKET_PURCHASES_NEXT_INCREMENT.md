# EconGrowth 2.0 — Market purchases (post-Beta-1 increment)

Status: implemented in the current working branch and included in the verified Beta-1 candidate JAR; latest successful CI run `52805641101` (commit `0162d555`); in-game validation remains outstanding.
Target: Minecraft 1.21.1 · Fabric · Java 21.

## Rules

- Beta-1 remains the approved baseline; manual market purchases were explicitly outside its original scope. This document describes the next increment, not a retroactive change to the Beta-1 balance.
- The player selects a good from the market list, enters a quantity and chooses **Купить выбранный товар**. The default selection is wheat.
- The client sends the selected item's registry ID and requested quantity. The server resolves it through the stable eight-good catalog and independently determines price, balance and stock; client-provided values are never trusted.
- The unit price is the current server-side market quote. No extra markup or purchase commission is introduced in this increment.
- Available stock is the current aggregate supply signal for that good. The baseline population supply is seeded from the existing per-good balance anchor; committed player sales and enterprise production add supply. Purchases consume supply and record aggregate demand.
- A purchase is allowed only if the player has sufficient account funds, the market has enough stock, and the player's main inventory has room for the entire quantity.
- Purchases are all-or-nothing. The server validates the entire request before mutation, debits the account, consumes stock, and inserts real Minecraft ItemStacks. Unexpected insertion failure triggers rollback of stock and funds.
- Successful purchases add demand pressure to the next scheduled price update. They do not recalculate prices immediately.
- Supply/demand counters are bounded and already persisted with the world economy state. No per-tick simulation or NPC entities are introduced.
- The market screen shows the current stock count beside price and remaining sale demand.

## Validation

- Unit tests cover stock-to-demand conversion, insufficient stock, demand-counter capacity and exact rollback. CI also verifies compilation of the inventory adapter; registry-dependent inventory integration still needs in-game validation.
- CI compilation and unit tests must pass before a release artifact is offered.
- In-game testing is still required for inventory insertion, world-save persistence, GUI layout and interaction at multiple GUI scales.

## Known scope limits

- Stock is an abstract aggregate market supply pool, not a physical chest or a per-vendor inventory.
- This increment does not add automatic enterprise purchasing, standing orders, per-enterprise Economy/Standard/Premium tariff selection or the expanded commodity catalog. Direct warehouse sale and preview/confirmation are present; until tariff selection is implemented, direct sales use the default Economy fee of 4% and do not inherit manual-market turnover discounts.

# EconGrowth 2.0 — Enterprise warehouse direct sales

Status: implemented gameplay increment; in-game validation remains outstanding.
Target: Minecraft 1.21.1 · Fabric · Java 21.

## Player flow

1. Open **Предприятия** and select the enterprise that owns the warehouse.
2. Left-click a supported item in the visible warehouse grid. The server sends a non-mutating sale preview for the quantity in the quantity field.
3. Review gross revenue, commission and net proceeds in chat.
4. Press **Продать со склада** to confirm the selected item and quantity.
5. The enterprise snapshot refreshes after the attempt.

The quantity field is shared with the existing warehouse transfer controls. Selecting a different enterprise clears the selected warehouse item.

## Transaction rules

- The client sends only enterprise ID, catalog item ID and requested quantity.
- The server derives the player identity from the network context and verifies ownership, supported catalog mapping, current quote, warehouse stock, market demand and shared market cash.
- The preview is informational and does not reserve stock, demand or cash. All checks are repeated on confirmation; a stale preview can be rejected safely.
- The warehouse is snapshotted before extraction. If the market transaction rejects, the exact warehouse contents are restored.
- On success, the player receives net proceeds, the transaction is recorded in the separate `ENTERPRISE_DIRECT_SALE` rolling-turnover category, and sold quantity contributes market supply for the next price update.
- No credit or negative balance is introduced.

## Commission

Direct enterprise sales reuse the approved Beta-1 manual-sale schedule for now: 4.00%, 3.75%, 3.50%, 3.00% and 2.50% across the existing 30-in-game-day turnover thresholds, with upward rounding and a one-smallest-unit minimum fee. Direct-sale turnover is tracked separately from personal inventory sales, so the two activities do not change each other's tier.

This is not a new enterprise tariff system. Custom enterprise tariffs and per-enterprise pricing remain out of scope until a separate balance pass.

## Boundaries and validation

- Only goods in the current eight-good core market catalog can be sold.
- The market still applies its per-good demand allowance and shared cash budget.
- The preview is not a reservation; other trades can consume market capacity before confirmation.
- Automated sales, standing orders and automatic procurement are not part of this increment.
- CI validates compilation and automated tests. Actual warehouse clicks, chat preview, confirmation, save/reload and GUI-scale behavior still require in-game testing.


## Profitability indicators

The enterprise management snapshot derives two additional indicators from the
existing lifetime ledger; no duplicate counters or save migration are needed:

- **Average result per cycle** is cumulative net recorded cash flow divided by
  completed production cycles. It includes production and procurement costs,
  sale proceeds and commissions already recorded for that enterprise.
- **Net margin** is net result divided by sales proceeds after direct-sale
  commissions. A negative margin makes loss-making operations visible; no
  sales produces a neutral zero value.

These are historical operating indicators, not forecasts or guarantees.


## Operating recommendations

The enterprise snapshot derives a short next-step hint from persisted operating
statistics and the current lifecycle stop reason. It points owners toward
missing inputs, warehouse congestion, insufficient funds, a completed upgrade,
loss-making operations, low margin or a possible expansion. These hints do not
change prices, production, procurement settings or enterprise state; the owner
remains in control of every action.

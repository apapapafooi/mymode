# EconGrowth 2.0 — release-candidate owner test checklist

Target: Minecraft 1.21.1 · Fabric · Java 21  
Build: `econgrowth-0.1.0-beta.jar`  
Primary target: a fresh singleplayer world. Use a copy of any existing world before testing persistence.

This checklist covers the current expanded 2.0 release candidate. Automated tests and CI do not replace these in-game checks.

## 1. Install and launch

- [ ] Back up the world you intend to use.
- [ ] Install the JAR in the Fabric 1.21.1 instance with Fabric API installed.
- [ ] Launch the game and create a **new** world for the first test.
- [ ] Confirm there is no startup crash and no EconGrowth error in the log.
- [ ] Press **O**. The EconGrowth menu should open.
- [ ] Close and reopen the menu; confirm it remains responsive.

Expected: the mod initializes on both client and integrated server. The menu key is O.

## 2. First account and starter grant

- [ ] Open the menu after joining the new world.
- [ ] Confirm the starting balance is **75.00 coins**.
- [ ] Leave and rejoin the same world.
- [ ] Confirm the balance did not receive another starter grant.
- [ ] Restart Minecraft and re-open the world.
- [ ] Confirm the balance is still unchanged.

Expected: the 75-coin grant is issued once per player UUID per world and persisted. Do not use a world that already received an older development grant to judge the fresh-world starting balance.

## 3. Market and inventory sale

The Beta-1 market supports wheat, bread, carrots, potatoes, oak logs, stone, iron ingots and copper ingots.

- [ ] Open the market section and browse all six pages of the 42-good catalogue; inspect names, icons, prices, remaining demand and supply signals.
- [ ] Put a supported good in the selected hotbar slot / hand as required by the UI.
- [ ] Enter a small sale quantity and sell.
- [ ] Confirm the inventory count decreases by exactly the accepted quantity.
- [ ] Confirm the balance increases by the displayed net proceeds.
- [ ] Try selling more than the available inventory; the request must not create items or money.
- [ ] Try selling a good with exhausted demand or after the market cash budget is depleted (if reachable); rejected quantity must remain in inventory.
- [ ] Wait for a market period boundary (12,000 world ticks; about 10 minutes at normal tick rate) and confirm demand/budget refresh.
- [ ] Confirm prices remain stable between scheduled updates and do not jump on every trade.

Expected: server validation is authoritative; commission is applied once; rejected sales do not consume items. Market demand and cash are finite per period.

### Current working-branch increment — manual market purchases

The current 2.0 release candidate supports purchases across the complete 42-good catalogue. Test the full purchase flow:

- [ ] Select a good directly in the market list; confirm the selected row is highlighted.
- [ ] Enter a quantity and choose **Купить выбранный товар**.
- [ ] Confirm the server charges the current quote price and grants the exact number of real items.
- [ ] Try a quantity above available stock; confirm no money or items change.
- [ ] Try a purchase with insufficient funds; confirm no items are granted.
- [ ] Fill the inventory so the requested quantity cannot fit; confirm the purchase is rejected without consuming money or stock.
- [ ] Buy a quantity larger than one legal item stack; confirm the inventory receives correctly split stacks.
- [ ] Save and reload the world; confirm market stock and the player's balance persist.

Expected: purchases are all-or-nothing and server-authoritative. The UI selection is a request only; the server resolves the good, quote, stock and balance.

## 4. Enterprise purchase and ownership

- [ ] Earn enough money for the first enterprise (the cheapest costs 120 coins; the initial grant is intentionally only 75).
- [ ] Open Enterprises and inspect the complete 17-enterprise catalogue.
- [ ] Purchase different enterprise types from the 17-entry catalogue; confirm the correct amount is charged exactly once.
- [ ] Confirm the enterprise appears in the owned-enterprise list.
- [ ] Attempt an unaffordable purchase; balance and ownership must remain unchanged.
- [ ] Reopen the menu and confirm the enterprise remains listed.

Expected: the player must earn the difference through ordinary gameplay and market sales. No enterprise may be purchased on credit.

## 5. Warehouse transfers and production

Use a farm for the first production check.

- [ ] Deposit the required input (farm: 4 wheat seeds) from player inventory.
- [ ] Confirm the player inventory decreases by the deposited amount.
- [ ] Confirm the warehouse displays the deposited items and count.
- [ ] Try depositing more than warehouse capacity; no items may disappear.
- [ ] Withdraw part of the stored input; confirm the warehouse decreases and inventory increases by the same amount.
- [ ] Deposit the full required input again and start production.
- [ ] Confirm the enterprise reports a running state and cycle progress.
- [ ] Wait for the cycle to complete (level 1: 12,000 world ticks).
- [ ] Confirm inputs and the 9-coin cycle cost are consumed once, and outputs are stored (farm: 8 wheat + 4 carrots).
- [ ] Withdraw the output and verify the exact item counts.
- [ ] Empty the required inputs or make funding insufficient; verify production stops without debt and stored goods remain intact.

Expected: production is scheduled by server world time, does not catch up missed cycles after shutdown, and never creates output without consuming the recipe inputs and cycle cost.

## 6. Upgrade flow

- [ ] With an owned enterprise, inspect the level and upgrade requirements.
- [ ] Attempt an upgrade without sufficient money/resources; nothing should be consumed.
- [ ] Start a valid level-2 upgrade; confirm required money/resources are deducted once.
- [ ] Confirm production pauses during modernization.
- [ ] Leave the world and rejoin while the server is running only if practical; verify the timer continues with world time.
- [ ] Complete modernization and confirm the new level/stats.
- [ ] Confirm production automatically resumes after modernization when funding, required inputs and output capacity are all available; if a prerequisite is missing, confirm it remains stopped and retries without catching up missed cycles.
- [ ] Repeat level 3 only if you have the required resources and funds.

Expected: upgrades are sequential, timed, and paid from real inventory resources plus the player's balance. No automatic level gain occurs.

## 7. Persistence and recovery

- [ ] Deposit items into a warehouse, keep some finished goods there, and note the exact counts.
- [ ] Note the player's balance, enterprise level/status and market state.
- [ ] Save and quit to title; fully close Minecraft.
- [ ] Relaunch and load the same world.
- [ ] Verify balances, enterprise ownership, warehouse contents, upgrade state and market state.
- [ ] Repeat one deposit/withdrawal and one market sale after reload.
- [ ] Confirm no duplicate starter grant or duplicated warehouse items.

Expected: economy state is stored in the overworld persistent state. No offline production catch-up is expected.

## 8. UI and stability

### Compact viewport checks added in the current UI pass

- [ ] At 320×240, Home keeps the balance, next goal and all three section buttons visible without overlapping the hero.
- [ ] At 320×240, Market shows two selectable goods per page; previous/next navigation reaches all 42 goods, and quantity, hand-sale and purchase controls remain visible.
- [ ] At 320×240, Bank transfer fields remain below the latest account status and the transfer button is reachable.
- [ ] At 320×240, Enterprises shows paginated purchase choices and keeps Start, Deposit, Withdraw and Upgrade actions reachable; warehouse/logistics extras are intentionally hidden at this size.
- [ ] At 640×360 and 854×480, all 17 enterprise choices remain reachable through catalog pagination.
- [ ] At a normal enterprise viewport, recipe inputs/outputs, production progress, sales, costs, average result, margin and operating advice are all visible without covering the warehouse grid.
- [ ] At a normal market viewport, upcoming event forecast rows are visible and do not break goods pagination.
- [ ] At a normal market viewport, search filters by Russian product name and item ID without changing server-side prices or stock.
- [ ] Market sorting cycles through Russian name, unit price (including fractional coin values), and demand limit; filtered pagination never opens an empty page.
- [ ] If the selected market item is hidden by a search filter, the first visible result becomes selected so the Buy action never targets an invisible row.


- [ ] Check the expanded centered panel at a wide GUI viewport; confirm it is visibly wider than the previous 440-pixel cap.
- [ ] Check the panel at a medium viewport and confirm it uses the intermediate width without covering the full screen.
- [ ] Check a narrow viewport; confirm the frame remains within the screen edges.
- [ ] Check the Enterprises screen at a normal viewport; confirm warehouse, catalogue, action controls, Next Enterprise, Back and Close remain reachable and do not overlap.
- [ ] Check the Enterprises screen at a short viewport; confirm the warehouse slot grid and catalogue reduce their visible rows before the action controls, and hidden catalogue entries cannot be clicked.
- [ ] Check the Market screen at normal and short viewports; confirm page size adapts to the available rows, every catalog good remains reachable, and no item overlaps purchase/sale controls.
- [ ] Check very short windows with compact enterprise controls; confirm warehouse slots are hidden when necessary rather than drawn underneath the controls.

- [ ] Check Home, Market, Bank and Enterprises sections.
- [ ] Check the interface at the normal game resolution.
- [ ] Resize the game window to a narrow and a short layout; check that labels, fields and buttons do not overlap.
- [ ] Check that buttons remain clickable and text is not clipped.
- [ ] Open/close sections repeatedly and verify no stale values or frozen screen.
- [ ] If possible, test with another player on a LAN server: confirm each player sees their own balance and only their own enterprises.

## 9. Expanded 2.0 gameplay acceptance

### Full market catalogue
- [ ] Browse all six pages of the 42-good market catalogue.
- [ ] Confirm every good has the correct Minecraft item icon, localized name, price, remaining demand and supply signal.
- [ ] Select goods from the first, middle and final pages; confirm the selected row is highlighted and the buy action requests the matching Minecraft item ID.
- [ ] Confirm previous/next navigation stays within the first and last pages and never selects hidden rows.

### Market contracts and reputation
- [ ] Open the market and inspect the daily contract, requested good, quantity and reward.
- [ ] Try to fulfill it without enough items; confirm no inventory or balance change.
- [ ] Fulfill a valid contract; confirm exact item removal, reward credit and reputation progress.
- [ ] Attempt a second completion on the same in-game day; confirm it is rejected.
- [ ] Advance to another in-game day and confirm a new deterministic contract is available.
- [ ] Confirm streak/rank bonuses affect future rewards without exceeding the documented cap.

### Enterprise specialization and financial reports
- [ ] Modernize an enterprise to level 2 and inspect the specialization choices.
- [ ] Select Economy, Expansion or Quality; confirm the displayed output/cost profile and charged selection fee.
- [ ] Complete a production cycle and verify actual item output and actual charged cost match the selected profile.
- [ ] Reconfigure a specialization and confirm the reconfiguration fee is charged exactly once.
- [ ] Inspect lifetime cycles, produced/sold items, costs, gross sales, commissions and net result.
- [ ] Confirm a different player cannot view or change the enterprise's settings or statistics.

### Automatic procurement and internal logistics
- [ ] Enable automatic input procurement with a low spend cap and a one-cycle target; confirm the cap is respected.
- [ ] Disable market procurement but enable internal supply; confirm owned warehouses can still supply the destination.
- [ ] Configure a preferred supplier and fallback; confirm the preferred warehouse is used first.
- [ ] Disable fallback; confirm no other warehouse is consumed if the preferred supplier lacks stock.
- [ ] Configure a donor reserve; confirm the donor retains enough inputs for its own next production cycle.
- [ ] Confirm the system prioritizes a supplier with the largest available surplus when no preferred supplier is selected.
- [ ] Confirm transfers never move items between different players' enterprises.
- [ ] Grow the empire and confirm the receiving target buffer increases only up to four cycles; donor reserves remain intact.

### Automatic sales and tariffs
- [ ] Enable automatic sales with a per-good reserve and a per-cycle item cap.
- [ ] Confirm only stock above each good's reserve is sold.
- [ ] Confirm the shared per-cycle limit applies across all goods.
- [ ] Confirm demand and market cash budgets constrain automatic sales just like manual direct sales.
- [ ] Test Economy, Standard and Premium enterprise direct-sale tariffs; verify the fee is applied exactly once.
- [ ] Grow the empire and confirm automatic-sale throughput increases while the market's demand/cash limits remain authoritative.
- [ ] Disable automatic sales and confirm no warehouse stock is sold automatically.

### Empire progression
- [ ] Inspect the owner-wide empire level, title and expansion/operations/turnover progress tracks.
- [ ] Complete enterprise, production and turnover milestones; confirm the level and title update.
- [ ] Verify production-cost discounts are bounded and never make production free.
- [ ] Verify automatic-procurement commission decreases within its documented 1.5%–2.5% range.
- [ ] Verify automatic-sale capacity and internal supply buffers respect their documented caps.
- [ ] Confirm benefits are owner-scoped and do not affect manual player purchases or unrelated market transactions.

### Market events and world migration
- [ ] Observe multiple market periods and confirm deterministic market events are displayed/applied as bounded price overlays.
- [ ] Confirm price movement remains bounded and the market does not reprice every tick.
- [ ] Load a copy of an older development world; confirm missing catalog goods are added without resetting existing balances, prices, consumed demand or remaining market cash.
- [ ] Save and reload after contracts, enterprise configuration, warehouse transfers and market activity; confirm all persisted state remains consistent.

## 10. Scope notes

The current 2.0 release candidate includes the expanded 17-enterprise catalogue, all 42 market goods with six-page browsing, 13 deterministic market events, daily contracts and reputation, specializations, automatic procurement, internal logistics, automatic sales, direct-sale tariffs and empire progression benefits. Seasonal simulation beyond the existing deterministic market-event rotation, T3/T4 enterprise modernization and progression beyond the bundled level-3 enterprise plans are not part of this release candidate.

## 11. Bug report template

For every issue, send:
- Minecraft version and Fabric Loader version.
- Whether the world is new or an older development world.
- Exact steps immediately before the issue.
- Expected result and actual result.
- Screenshot/video if visual.
- `latest.log` after reproducing the issue.
- Whether the issue survives a full game restart.

**Important:** a successful CI build confirms compilation and automated test execution only; it does not replace the in-game checks above. The Minecraft-registry-dependent `EnterpriseWarehouseTest` and `EnterpriseProductionServiceTest` now run in CI through the Fabric Loader JUnit test runtime and Loom's mapped main/client classpaths. The inventory, NBT registry codec, live datapack reload, GUI layout and real world-save/reload paths still need this in-game pass.


### CI checkpoint — 2026-12-30

- Verified successful GitHub Actions run `52805641101`, commit `0162d5555657499fbcb93166e0901057335ae2f2`.
- Report totals: 133 tests, 122 executed, 0 failures, 0 errors, 11 skipped. The skipped tests are all six `EnterpriseWarehouseTest` cases and all five `EnterpriseProductionServiceTest` cases; they are not counted as passed because they need a launched Minecraft/Fabric test environment.
- The Beta-1 JAR was downloaded from this exact successful run and its expected mod metadata, screen class, scheduler class and GUI textures were verified. This is a build/package check only; complete sections 1–8 in a real Minecraft 1.21.1 Fabric world before calling the beta release-ready.


### CI checkpoint — 2026-12-30 (enterprise recovery fixes)

- Verified successful GitHub Actions run `52809742593`, commit `65adfbfa5b2f0ce3d19d7e6911bc8ec6f633f754`.
- Report totals: 136 tests, 125 executed, 0 failures, 0 errors, 11 skipped. The skipped tests remain all six `EnterpriseWarehouseTest` cases and all five `EnterpriseProductionServiceTest` cases; they are not counted as passed.
- The scheduler suite now includes recovery of `WAITING_FOR_RESUME` enterprises after rebuilding its transient queue following a server restart.
- Verified Beta-1 artifact `18266215411` contains `econgrowth-0.1.0-beta.jar` (263,779 bytes; SHA-256 `e7934edf5affa0e117f093b7bdb3496e9826b4828dccf103c47630b8b9ac66dc`). The archive digest is `a5ffa2b98e6e190a835fe8085f912235ccd61eca83e23b99766109cf3193cc8f`.
- These checks confirm CI and package integrity only. Complete sections 1–8 in a real Minecraft 1.21.1 Fabric world before calling the beta release-ready.


### CI checkpoint — 2026-12-30 (Fabric-backed enterprise tests enabled)

- Verified successful GitHub Actions run `52812080424`, commit `881134c8d0dd17f536ffe8969824f0726d8f488c`.
- JUnit XML report: 137 tests, 137 executed, 0 skipped, 0 failures, 0 errors. This includes all six `EnterpriseWarehouseTest` cases and all six `EnterpriseProductionServiceTest` cases.
- Fabric Loader JUnit plus the Loom-mapped main/client test classpaths allow Minecraft item registries to initialize in the unit-test runtime. The production test assertions were corrected to compare ItemStack item/components/count rather than object identity; the output-capacity fixture now correctly fills all available slots.
- Downloaded Beta-1 artifact `18267440061`; verified `econgrowth-0.1.0-beta.jar` is 263,779 bytes, passes ZIP integrity, has mod id `econgrowth`, version `0.1.0-beta`, Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, and Java `>=21`. JAR SHA-256: `e7934edf5affa0e117f093b7bdb3496e9826b4828dccf103c47630b8b9ac66dc`; downloaded artifact ZIP SHA-256: `e7d2657dbf07aa4d7491507c136abe23e0f3424a1453f115d85d7a6ac0d26194`.
- Automated tests and package integrity are verified. Real Minecraft 1.21.1 gameplay, GUI and world-save/reload checks in sections 1–8 remain mandatory before calling Beta-1 release-ready.


### CI checkpoint — 2026-12-30 (warehouse inventory transfer coverage)

- Verified successful GitHub Actions run `52813277705`, commit `e37bb8927573287537b8846a39a898028feab389`.
- JUnit XML report: 140 tests, 140 executed, 0 skipped, 0 failures, 0 errors.
- Added server-side warehouse transfer tests for depositing only the amount that fits, withdrawing into a partially filled player inventory, and rejecting a withdrawal when the player inventory is full. Tests use a mocked survival player so vanilla `PlayerInventory.insertStack` follows its normal non-creative path.
- Verified Beta-1 artifact `18265269070`: `econgrowth-0.1.0-beta.jar`, 263,779 bytes, ZIP integrity clean, JAR SHA-256 `e7934edf5affa0e117f093b7bdb3496e9826b4828dccf103c47630b8b9ac66dc`.
- These are automated server-side unit tests; real GUI interaction, live world persistence, and full gameplay checks remain outstanding.


### CI checkpoint — 2026-12-30 (creative-mode inventory conservation)

- Verified successful GitHub Actions run `52814052980`, commit `aea2d74e452fd9b3d69551ba20b1d6524c65a148`.
- JUnit XML report: 141 tests, 141 executed, 0 skipped, 0 failures, 0 errors.
- Warehouse withdrawal now measures the actual item-count increase in the player's main inventory instead of assuming that an emptied offered stack means items were stored. This protects the warehouse/inventory transaction across inventory modes and partial insertion. Added a conservation assertion for the creative-mode path.
- Verified Beta-1 artifact `18268150174`: JAR size 263,925 bytes, ZIP integrity clean, JAR SHA-256 `c6892320ef5cb40baf0649f2d9f7f8419363f48c143e206212ea2089951411ae`.
- CI remains green; real Minecraft world, GUI and save/reload checks are still required.


### CI checkpoint — 2026-12-30 (141-test clean run)

- Verified successful GitHub Actions run `52814338690`, commit `144b76630f195a2f9315cfd8eb1a1a2dc064c8fb`.
- JUnit XML report downloaded from artifact `18267328139`: 141 tests, 141 executed, 0 skipped, 0 failures, 0 errors. The test report ZIP passes integrity validation.
- Beta-1 JAR downloaded from artifact `18266924040`: `econgrowth-0.1.0-beta.jar`, 263,925 bytes; JAR ZIP integrity passes. JAR SHA-256: `c6892320ef5cb40baf0649f2d9f7f8419363f48c143e206212ea2089951411ae`. Metadata confirms mod id `econgrowth`, version `0.1.0-beta`, Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, Java `>=21`.
- This confirms CI test execution and package integrity only. Real Minecraft gameplay, GUI interaction, live datapack reload, and world save/reload checks in sections 1–8 remain outstanding.


### CI checkpoint — 2026-12-30 (142-test market inventory conservation)

- Verified successful GitHub Actions run `52815363365`, commit `2143dda2e38833c12affd835a8e7b9d4035739fc`.
- JUnit XML report artifact `18266558242` downloaded and checked: 142 tests, 142 executed, 0 skipped, 0 failures, 0 errors. ZIP integrity passes.
- Added a market-purchase regression test for an inventory insertion path that consumes the offered stack without storing items. The test uses the canonical `econgrowth:wheat` market-good ID.
- Market purchase now validates the actual item-count increase before committing. On mismatch, it restores the exact inventory snapshot, market supply and account balance.
- Beta-1 JAR artifact `18266019076` downloaded and checked: `econgrowth-0.1.0-beta.jar`, 264,140 bytes, ZIP integrity passes; SHA-256 `a2313cc6828d0284ed993d5ca93062d65448da882156d2b17b00407749c5d8de`. Metadata confirms Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, Java `>=21`.
- Automated CI and package integrity are verified. Real in-game GUI, gameplay, datapack reload, and world save/reload checks remain outstanding.


### CI checkpoint — 2026-12-30 (legacy starter-grant migration)

- Verified successful GitHub Actions run `52816374232`, commit `1d7a2d4cb87493af0171e0d1991238ba4c7cb967`.
- JUnit XML report artifact `18267039147` downloaded, ZIP integrity checked, and all reports aggregated: 145 tests executed, 0 skipped, 0 failures, 0 errors.
- Legacy accounts with positive balances are marked as already granted to avoid duplicate onboarding payments. Legacy zero-balance accounts remain eligible for the approved 75-coin first-beta grant.
- Migration regression tests cover funded legacy accounts, zero-balance eligibility, preservation of existing grant records, and malformed player account IDs.
- Beta-1 JAR artifact `18266859661` downloaded and checked: `econgrowth-0.1.0-beta.jar`, 264,513 bytes, ZIP integrity passes; SHA-256 `a0c84a7f745168e6253ea20328135f060347c84f941cee5b07e8c61d8009bdb0`. Metadata confirms Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, Java `>=21`.
- Automated migration unit tests and packaging are verified. Full save/load integration with real worlds and in-game gameplay remains a manual verification item.


### CI checkpoint — 2026-12-30 (legacy save/load integration)

- Verified successful GitHub Actions run `52816991178`, commit `c4bbb67193d8f34acfc5031c65c378de724257a9`.
- JUnit XML report artifact `18268836449` downloaded and checked: 146 tests executed, 0 skipped, 0 failures, 0 errors. ZIP integrity passes.
- Added a legacy data-version-5 NBT load regression test. It loads a funded account and a zero-balance account through the actual `EconomyState.fromNbt` path, verifies the funded balance is preserved without a duplicate grant, verifies the zero-balance account receives exactly 75 coins, and verifies reconnecting does not pay it again.
- Beta-1 JAR artifact `18268916183` downloaded and checked: `econgrowth-0.1.0-beta.jar`, 264,512 bytes, ZIP/JAR integrity passes; SHA-256 `e0a0e119fa2f05d71a1a344bd9d14f4ed8785f0277063d17eea660e542fa477d`. Metadata confirms Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, Java `>=21`.
- This verifies legacy version-5 NBT migration at unit/integration-test level. Real world save/reload and datapack reload checks remain outstanding.


### CI checkpoint — 2026-12-30 (current save/load round trip)

- Verified successful GitHub Actions run `52817366866`, commit `bdc6fc14c6235116a73f309a665c9a3d15cd80e0`.
- JUnit report artifact `18267334344` verified: 147 tests executed, 0 skipped, 0 failures, 0 errors.
- Added current-version NBT round-trip coverage for player balance, persisted starter-grant ledger, rolling turnover day/category total, market period index, and market demand/supply signals.
- Beta-1 JAR artifact `18268358653` verified: 264,512 bytes; SHA-256 `e0a0e119fa2f05d71a1a344bd9d14f4ed8785f0277063d17eea660e542fa477d`; archive integrity passes and `fabric.mod.json` is present.
- Manual real-world save/reload, multiplayer and datapack reload checks remain outstanding.


### CI checkpoint — 2026-12-30 (real warehouse item-stack save/load)

- Verified successful GitHub Actions run `52819797202`, commit `dd0ecb1cb5157515692d77f9c321333dd33bf310`; the shared Minecraft registry bootstrap prerequisite also passed in run `52819789896`.
- JUnit XML report artifact `18269558051`: 152 tests executed, 0 skipped, 0 failures, 0 errors.
- Added a current-version NBT round-trip test using the initialized Minecraft item registry and real `Items.WHEAT` / `Items.BREAD` stacks. The test stores 23 wheat and 7 bread in an enterprise warehouse, serializes the world economy state, reloads it, and asserts both exact item counts.
- Beta-1 JAR artifact `18268374168` downloaded and checked: `econgrowth-0.1.0-beta.jar`, 264,525 bytes; ZIP integrity passes; SHA-256 `13d526f7f59af244a0f21af3238755dad723541b96bdd6d1133d9419eacd7d0e`. Metadata confirms mod id `econgrowth`, version `0.1.0-beta`, Minecraft `~1.21.1`, Fabric Loader `>=0.16.9`, and Java `>=21`.
- This confirms automated real-item NBT round-trip coverage and package integrity. Full real-world save/reload, datapack reload, GUI responsiveness and gameplay acceptance still require the in-game checklist above.

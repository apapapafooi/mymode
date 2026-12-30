# Enterprise production datapack format

EconGrowth loads optional enterprise production profiles from server data packs at:

`data/<namespace>/enterprise_recipes/<file>.json`

Profiles are loaded when a Minecraft server starts and reloaded by the server data-pack reload pipeline (`/reload`). Each reload is parsed into a temporary collection and then atomically replaces the active catalog. If the replacement contains duplicate enterprise IDs or otherwise fails catalog validation, the previous catalog snapshot remains active. If any bundled or external resource is malformed or unresolved, the complete replacement snapshot is rejected and the previously active catalog remains in use.


## Bundled production catalogue

The current bundled data pack includes these additional production profiles:

| Enterprise ID | Inputs per cycle | Outputs per cycle |
|---|---|---|
| econgrowth:brickworks | 8 clay balls + 2 coal | 8 bricks |
| econgrowth:glassworks | 8 sand + 2 coal | 8 glass |
| econgrowth:charcoal_kiln | 4 oak logs | 4 charcoal |
| econgrowth:paper_mill | 12 sugar cane | 12 paper |
| econgrowth:stoneworks | 8 stone | 8 stone bricks |
| econgrowth:sugar_refinery | 8 sugar cane | 8 sugar |
| econgrowth:confectionery | 4 wheat + 2 cocoa beans | 16 cookies |
| econgrowth:smokehouse | 8 beef + 2 coal | 8 cooked beef |
| econgrowth:fish_smokehouse | 8 cod + 2 coal | 8 cooked cod |
| econgrowth:textile_mill | 8 white wool | 12 white carpets |
| econgrowth:pottery | 9 bricks | 3 flower pots |
| econgrowth:bookbindery | 3 paper + 1 leather | 1 book |
| econgrowth:mushroom_kitchen | 1 red mushroom + 1 brown mushroom + 1 bowl | 1 mushroom stew + 1 bowl |
| econgrowth:gold_smelter | 4 raw gold + 2 coal | 4 gold ingots |

Each has a corresponding definition in `data/econgrowth/enterprises` and a production profile in `data/econgrowth/enterprise_recipes`. These are ordinary-resource processing chains; the existing server-side output safety policy still rejects progression-skipping items. The expanded processed outputs and common factory inputs are registered in the 42-good tradable market catalogue, with scheduled demand, bounded price policies and deterministic event modifiers. This lets the existing automatic procurement system purchase the new production inputs from the global market.

## Schema

```json
{
  "enterprise": "econgrowth:enterprise_definition_id",
  "id": "econgrowth:production_recipe_id",
  "cycle_cost": 125,
  "inputs": [
    { "item": "minecraft:input_item", "count": 4 }
  ],
  "outputs": [
    { "item": "minecraft:output_item", "count": 2 }
  ]
}
```

- `enterprise`: stable namespaced enterprise definition ID. It must match the ID stored in the enterprise state.
- `id`: stable recipe ID. Optional; when omitted, it is derived from the resource location.
- `cycle_cost`: non-negative integer in the mod's smallest money unit. This is charged from the owner's personal account only when the production cycle commits.
- `inputs`: one or more real Minecraft item requirements.
- `outputs`: one or more real Minecraft item stacks created by the cycle.

Counts must be positive 32-bit integers. All item IDs must exist in the server's registry. Duplicate profiles for the same enterprise ID are rejected deterministically.

## Runtime behavior

- The profile catalog is server-side; clients cannot submit or override recipes.
- A due production task resolves its profile by the enterprise's stable definition ID.
- If no profile is registered, the task is deferred and retried at a bounded maintenance interval. It does not consume inputs or charge money.
- The scheduler processes at most 16 due tasks per maintenance slice. Persistent world deadlines remain authoritative; the in-memory priority queue is rebuilt after load or catalog/state changes.
- Enterprise output progression scales recipe output quantities using the persisted output multiplier. Fractional item quantities are rounded down; large outputs are split into legal item stacks.
- Recipe inputs and outputs use real ItemStacks. Java-registered recipes may preserve item components; this simple JSON schema currently addresses items by registry ID and quantity only.

This file documents both the data format and the currently bundled production content. The listed purchase prices, cycle costs and recipes are the release balance baseline and should be tuned after in-game progression tests.


## Purchasable enterprise definitions

Definitions are loaded from:

`data/<namespace>/enterprises/<file>.json`

Example schema (illustrative structure only; not shipped game balance):

```json
{
  "id": "econgrowth:enterprise_definition_id",
  "purchase_cost": 25000,
  "initial_cycle_duration_ticks": 24000,
  "initial_output_multiplier_bps": 10000,
  "warehouse_slots": 18
}
```

- `id`: stable namespaced enterprise definition ID. It must match the `enterprise` field in a production profile.
- `purchase_cost`: non-negative integer in the mod's smallest money unit.
- `initial_cycle_duration_ticks`: positive number of server game ticks per production cycle.
- `initial_output_multiplier_bps`: positive basis-point multiplier, with 10000 representing 1.0x.
- `warehouse_slots`: integer from 1 to 256.

The example values illustrate field types only; they are not approved or bundled gameplay balance. The server validates definitions and registers them deterministically. A purchase succeeds only when both the definition and its production profile are available and the player's persistent account can cover the price. The server atomically debits the account, creates the virtual enterprise and installs its real-item warehouse. Failed creation rolls back the debit.

The Enterprises screen displays server-provided definitions and submits only the selected stable ID. The server remains authoritative for availability, price, ownership and purchase result.


## Enterprise resource progression policy

Enterprise outputs are intended for ordinary economic goods: food, farming products,
wood, stone, common ores/metals, textiles and processed building materials. They are
not an alternate route through Minecraft progression.

The runtime rejects recipe outputs that manufacture vanilla progression-skipping
rewards, including diamonds, emeralds, netherite materials, ancient debris, diamond
or netherite equipment, and selected rare exploration/combat rewards (for example
elytra, totems, shulker shells, ender pearls and nether stars). This is a safety
baseline, not a complete balancing catalogue; modded item outputs still require
content review before being shipped as official recipes.

Enterprises should create an economic supply of ordinary resources and useful goods,
not replace mining, exploration, boss progression or rare loot acquisition.


## Runtime reload and first-beta management UI

- Both enterprise definitions and production profiles have independent server-data reload listeners.
- A successful reload replaces the complete corresponding catalog and increments its revision once. An empty successful reload clears that catalog.
- The enterprise screen receives owner-scoped enterprise snapshots that include a stable enterprise UUID for management actions.
- The first-beta screen currently exposes management actions for the first enterprise in the owner's snapshot: resume production, deposit the selected main-hand item into its warehouse, and withdraw that item from the warehouse. Quantity is entered in the UI.
- The server validates ownership, enterprise identity, item registry identity, quantity, inventory/warehouse capacity and production prerequisites. Client values are requests only.
- The enterprise screen can move a selected item and quantity from the currently selected owned enterprise warehouse to the next owned enterprise warehouse. The server verifies ownership of both endpoints, checks source stock and destination capacity, then commits the move atomically. Internal transfers do not create a market sale, market supply, or money.
- The current UI chooses the next owned enterprise in the stable owner snapshot order as the destination; selecting the source enterprise and item is explicit. At least two owned enterprises are required.
- When automatic procurement is enabled for a destination enterprise, each scheduled production or resume attempt first tops up its recipe inputs from the owner's other enterprise warehouses. It moves only the remaining deficit up to the configured target stock of 1–4 production cycles, checks destination capacity, and scans owned enterprises in stable UUID order. When a donor has a registered production profile, its own next-cycle input requirements (or its configured multi-cycle reserve when auto-supply is enabled) are protected from transfers. Any remaining deficit can then be handled by the existing market-procurement budget and stock rules.
- Automatic internal supply has its own toggle, independent of market procurement. Turning it off prevents background transfers; manual warehouse transfers remain available.
- Internal supply is server-side and bounded by the recipe (at most 256 input entries) and the number of the owner's enterprises. It transfers real item stacks only; it does not mint items, alter market supply/demand, or move money.
- Automatic enterprise sales are a separate owner-controlled setting, disabled by default. After a successful production cycle, the enterprise may sell supported market goods from its warehouse through the existing direct-sale transaction and commission category.
- The owner configures a per-good stock reserve and a shared maximum number of items sold per production cycle. The server additionally enforces current market demand, the global market cash budget, account validity, and the normal direct-sale commission. Goods outside the active market catalog are never auto-sold.
- Auto-sale settings are persisted per enterprise and removed with that enterprise. Older worlds load with automatic sales disabled; no existing warehouse stock is sold merely by upgrading the mod.
- Each enterprise also keeps lifetime business statistics: completed production cycles, total output items, production operating costs, market procurement costs, sold items, gross sales, commissions and net recorded result. The result is gross sales minus commissions, production costs and market procurement costs; internal warehouse transfers are not costs and upgrades are not included in this operating result.
- Statistics are updated only after the corresponding production, purchase or sale transaction commits, saved with world data, and removed with the enterprise. Older worlds start with zeroed statistics. Values use integer minor currency units; lifetime counters saturate at the maximum representable value rather than interrupting a committed transaction.
- These controls do not imply that additional official enterprise content or a starting-money policy is bundled. Definitions, recipes, purchase prices and money issuance still require approved balance data.

### Независимые режимы снабжения (data version 15)

Настройки снабжения предприятия разделяют два независимых переключателя:

- **Закупка на рынке** (`enabled`) приобретает недостающие входы за деньги игрока и соблюдает лимит расходов за производственный цикл.
- **Внутренняя логистика** (`internal_supply_enabled`) переносит реальные предметы со складов других предприятий того же владельца. Она не тратит деньги и не меняет рыночные спрос, предложение или бюджет.
- Целевой запас по-прежнему задаётся в производственных циклах (1–4) и применяется к обоим режимам.
- Можно включить внутреннюю логистику и оставить рыночную закупку выключенной: предприятие будет получать только доступный излишек со своих складов.
- Старые сохранения (до data version 15) мигрируют прежний общий переключатель в оба новых режима, сохраняя прежнее поведение. Новые сохранения хранят их независимо.

### Приоритетный поставщик (data version 16)

- Для каждого предприятия можно выбрать одно из других предприятий того же владельца как приоритетный источник входных ресурсов.
- Внутренняя логистика сначала проверяет выбранный склад, затем использует остальные принадлежащие игроку склады как резервные источники.
- Приоритет не позволяет забирать защищённый резерв донора для его собственного следующего производственного цикла. Если приоритетный склад пуст или его излишка недостаточно, поиск продолжается по другим складам.
- Кнопка приоритета циклически переключает источники и возвращает режим автоматического порядка. Выбор сохраняется в мире.
- Сервер повторно проверяет принадлежность обоих предприятий одному владельцу; клиент не может назначить чужой склад поставщиком.
- В сохранениях до data version 16 приоритет отсутствует, поэтому используется прежний автоматический порядок.

### Строгий маршрут поставок (data version 17)

- Внутреннюю логистику можно настроить на работу только с выбранным приоритетным предприятием-поставщиком.
- В режиме **«Только приоритет»** система не забирает ресурсы с других складов, даже если на приоритетном складе их не хватает. Производство ждёт следующего снабжения/цикла вместо скрытого использования резервов других предприятий.
- В режиме **«Резервные склады: ВКЛ»** после приоритетного поставщика проверяются остальные собственные склады в стабильном порядке.
- Если строгий режим включён без выбранного поставщика, автоматические внутренние перемещения не выполняются.
- Старые сохранения до data version 17 получают прежнее поведение с резервными поставщиками включёнными.

### Тарифы прямой продажи со склада предприятия

- Владелец отдельно выбирает тариф для каждого своего предприятия: **Эконом** (4%), **Стандарт** (6%) или **Премиум** (8%).
- Выбранный тариф применяется к ручной продаже со склада и к автоматической продаже из складского остатка.
- Тариф хранится в сохранении мира; старые сохранения без выбранного тарифа используют «Эконом».
- Комиссия прямой продажи учитывается в отдельной категории оборота и не смешивается с оборотом обычных продаж игрока.
- Все тарифы продолжают подчиняться общим ограничениям спроса и денежного бюджета рынка. Дополнительные количественные лимиты самих тарифов не вводятся, пока их значения не утверждены.
- Сервер проверяет владельца предприятия и допустимый тариф; клиент отправляет только запрос на смену настройки.
- Динамические скидки тарифа от оборота и точные тарифные лимиты остаются отдельной настройкой баланса: спецификация пока не утвердила для них точные значения.

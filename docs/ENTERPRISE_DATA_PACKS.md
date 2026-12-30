# Enterprise production datapack format

EconGrowth loads optional enterprise production profiles from server data packs at:

`data/<namespace>/enterprise_recipes/<file>.json`

Profiles are loaded when a Minecraft server starts. They are resolved against the live item registry, so recipes can refer to vanilla items or items supplied by other mods. Invalid files are logged and skipped; they do not prevent the world from starting.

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

This file defines the data format, not the game's approved initial content. EconGrowth intentionally ships no invented enterprise recipes, operating prices, or production chains until those values are finalized.

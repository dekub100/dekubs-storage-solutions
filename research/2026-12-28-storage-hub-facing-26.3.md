# Storage Hub placement facing on 26.3

Date: 2026-12-28
Question: how should the Storage Hub block store and render a horizontal front face so the front faces the player when placed?

## Sources

- Minecraft 26.3 sources from Loom cache:
  - `net/minecraft/world/level/block/AbstractFurnaceBlock.java` (`FACING`, `registerDefaultState`, `getStateForPlacement`, `rotate`, `mirror`, `createBlockStateDefinition`)
  - `net/minecraft/world/level/block/HorizontalDirectionalBlock.java` (`FACING = BlockStateProperties.HORIZONTAL_FACING`)
  - `net/minecraft/world/item/context/UseOnContext.java` (`getHorizontalDirection()` returns the player's facing direction, or `Direction.NORTH` without a player)
- Minecraft 26.3 client jar assets:
  - `assets/minecraft/blockstates/furnace.json` (variant y rotations: north 0, east 90, south 180, west 270)
  - `assets/minecraft/models/block/cube.json` (six face texture keys: `down`, `up`, `north`, `south`, `east`, `west`)
  - `assets/minecraft/models/block/furnace.json` (front on the north face of the model)

## Findings

- Vanilla horizontal-facing blocks use the `facing` enum property with the four horizontal directions and default to `Direction.NORTH`.
- `getStateForPlacement` uses `context.getHorizontalDirection().getOpposite()` so the model's north face points toward the player.
- Blockstate rotations map north to y 0, east to y 90, south to y 180 and west to y 270.
- The cube model's `north` face is the front when no rotation is applied.

## Decisions

- Keep `StorageHubBlock` extending `BaseEntityBlock`, add the shared `FACING` property from `HorizontalDirectionalBlock`, default it to north, and set it from placement context.
- Implement `rotate`, `mirror` and `createBlockStateDefinition` like `AbstractFurnaceBlock`.
- Map `storage_hub_front` to the model's north face and `storage_hub_side` to the other faces. Add blockstate variants with the standard y rotations for east, south and west.

## Verification status

- Client verification passed on 2026-12-28: the redesigned block and item textures and the Storage Hub front placement facing look correct.

Last verified: 2026-12-28

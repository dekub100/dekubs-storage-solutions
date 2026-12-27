# Sophisticated Backpacks tier upgrades and disk upgrade mechanism on 26.3

Date: 2026-12-27
Question: how does Sophisticated Backpacks upgrade an item to the next tier while preserving stored contents, what does its 26.3 data model look like, and what safe 26.3 Fabric mechanism should dekub's storage solutions use to upgrade a filled disk while preserving its UUID and items?

## Sources

- Sophisticated Backpacks branch `26.3`, commit `cfa95e0f6bc9fe4a802703e1d94ebbb8295eb34f` (2026-12-26), checked 2026-12-27:
  - Repository: https://github.com/P3pp3rF1y/SophisticatedBackpacks/tree/cfa95e0f6bc9fe4a802703e1d94ebbb8295eb34f
  - `gradle.properties` (`minecraft_version=26.3`, `minecraft_version_range=[26.3,26.4)`, `mod_version=3.26.31`, `mod_license=All Rights Reserved`)
  - `build.gradle` and `settings.gradle` (NeoForge ModDev plugin, `loaders = ["neoforge"]`; this branch is NeoForge only)
  - `LICENSE.md` (All Rights Reserved; code reference only, no copying)
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/crafting/BackpackUpgradeRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/crafting/SmithingBackpackUpgradeRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/crafting/BasicBackpackRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/crafting/SmithingBackpackUpgradeRecipeBuilder.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/data/BackpackRecipeProvider.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/common/CommonEventHandler.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/backpack/BackpackItem.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/backpack/BackpackStorage.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/backpack/wrapper/BackpackWrapper.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/backpack/UUIDDeduplicator.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/init/ModDataComponents.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedbackpacks/init/ModItems.java`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/copper_backpack.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/iron_backpack.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/iron_backpack_from_copper.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/gold_backpack.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/diamond_backpack.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/netherite_backpack.json`
  - `src/generated/resources/data/sophisticatedbackpacks/recipe/advanced_pickup_upgrade.json`
  - `src/generated/resources/data/sophisticatedbackpacks/advancement/recipes/misc/iron_backpack.json`
- Sophisticated Core branch `26.3`, commit `4bd5846086948e00252358aa9d23fd8a28fc9ab9` (2026-12-26), checked 2026-12-27:
  - Repository: https://github.com/P3pp3rF1y/SophisticatedCore/tree/4bd5846086948e00252358aa9d23fd8a28fc9ab9
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/crafting/RecipeWrapperSerializer.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/crafting/IWrapperRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/crafting/UpgradeNextTierRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/crafting/ICustomSmithingRecipe.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/init/ModRecipes.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/init/ModCoreDataComponents.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/inventory/ContainerContents.java`
  - `src/main/java/net/p3pp3rf1y/sophisticatedcore/util/CodecHelper.java`
- Minecraft 26.3 official common sources from Loom at `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common-7a85c54fc6/26.3/minecraft-common-7a85c54fc6-26.3-sources.jar`, checked 2026-12-27:
  - `net/minecraft/world/item/crafting/Recipe.java`, `CraftingRecipe.java`, `NormalCraftingRecipe.java`, `ShapedRecipe.java`, `ShapedRecipePattern.java`, `Ingredient.java`, `RecipeSerializer.java`, `RecipeManager.java`, `PlacementInfo.java`, `TransmuteRecipe.java`, `TransmuteResult.java`, `SmithingTransformRecipe.java`, `RecipeType.java`
  - `net/minecraft/world/item/Item.java`, `ItemStack.java`, `ItemStackTemplate.java`
  - `net/minecraft/world/inventory/CraftingMenu.java`, `ResultSlot.java`, `RecipeCraftingHolder.java`
  - `net/minecraft/world/level/block/CrafterBlock.java`
  - `net/minecraft/stats/ServerRecipeBook.java`, `net/minecraft/recipebook/ServerPlaceRecipe.java`, `PlaceRecipeHelper.java`
  - Vanilla recipe JSON `data/minecraft/recipe/lime_shulker_box.json`, `map_cloning.json`
- Fabric 26.3 docs, checked 2026-12-27:
  - Custom recipe types: https://docs.fabricmc.net/26.3/develop/recipes/custom-recipe-types
  - Extending vanilla recipes: https://docs.fabricmc.net/26.3/develop/recipes/extending-vanilla-recipes
  - Fabric API 0.170.0+26.3 jar `fabric-recipe-api-v1-10.0.17+12f409e25d.jar`, checked with `javap`: `net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer<?>)`
- Existing repository code and Stage 3 note, checked 2026-12-27:
  - `DiskRecord`, `DiskStore`, `DiskTiers`, `ModItems`, `ModComponents`, `DekubsStorage`
  - [2026-12-27-stage-3-v1-polish-26.3.md](2026-12-27-stage-3-v1-polish-26.3.md)

## Findings

### Sophisticated Backpacks recipe and platform

- Sophisticated Backpacks `26.3` is a NeoForge-only branch using NeoForge ModDev and `gradle.properties` MC `26.3`, mod version `3.26.31`, All Rights Reserved license. It is design reference only; do not copy its code.
- Backpack tier upgrades use a custom `CraftingRecipe`, not a vanilla shaped recipe:
  - `BackpackUpgradeRecipe` implements `CraftingRecipe, IWrapperRecipe<ShapedRecipe>` and holds one `ShapedRecipe compose`.
  - Serializer is created with Sophisticated Core `RecipeWrapperSerializer.create(BackpackUpgradeRecipe::new, ShapedRecipe.SERIALIZER)`, which wraps `ShapedRecipe.SERIALIZER.codec()` with `xmap` and wraps its stream codec by encoding and decoding the composed `ShapedRecipe`.
  - Serializer ID is registered in `ModItems.RECIPE_SERIALIZERS` as `sophisticatedbackpacks:backpack_upgrade`.
  - Generated recipe JSON uses `"type": "sophisticatedbackpacks:backpack_upgrade"` with the same `pattern`, `key` and `result` fields as a shaped recipe. Examples: `copper_backpack.json` (`CCC/CBC/CCC`, result `copper_backpack`), `gold_backpack.json`, `diamond_backpack.json`, `iron_backpack.json` and `iron_backpack_from_copper.json`.
  - `BackpackUpgradeRecipe.matches(CraftingInput, Level)` returns `compose.matches(input, level)` plus `getBackpack(input).map(backpack -> canUpgrade(backpack, level)).orElse(false)`. `getBackpack` scans the input slots for the first stack whose item is a `BackpackItem`.
  - `BackpackUpgradeRecipe.assemble(CraftingInput)` calls `compose.assemble(inv)`, then `upgradedBackpack.applyComponents(sourceBackpack.getComponentsPatch())`, then `prepareInventoryLayout(sourceBackpack, upgradedBackpack, backpackItem)`.
- Netherite backpack uses a separate custom smithing recipe:
  - `SmithingBackpackUpgradeRecipe implements ICustomSmithingRecipe`, JSON type `sophisticatedbackpacks:smithing_backpack_upgrade` in `netherite_backpack.json`.
  - On server thread it also does `upgradedBackpack.applyComponents(sourceBackpack.getComponentsPatch())` and `prepareInventoryLayout`.
  - Minecraft 26.3 vanilla `SmithingTransformRecipe.assemble` already uses `TransmuteRecipe.createWithOriginalComponents(this.result, input.base())`, so vanilla smithing transform preserves item components too.
- The same custom wrapper pattern exists in Sophisticated Core as `UpgradeNextTierRecipe` (`sophisticatedcore:upgrade_next_tier`, for advanced upgrade items) and copies the source item component patch in `assemble`.

### Backpack data model in 26.3

- The Stage 3 brief guessed contents likely live in item components. In actual 26.3 source the main backpack inventory does **not** live in item components:
  - `BackpackStorage extends SavedData` with `SavedDataType` ID `sophisticatedbackpacks:backpack_storage`.
  - Its current codec stores `Map<UUID, ContainerContents>` in field `backpackContents`, plus `accessLogRecords` and `additionalBackpackContents`.
  - Each backpack item carries component `sophisticatedcore:storage_uuid` (`UUID`), plus per-item layout and presentation components such as `number_of_inventory_slots`, `number_of_upgrade_slots`, colors, render data, sort mode and tab state (`ModCoreDataComponents`, `ModDataComponents`).
  - `BackpackWrapper.BackpackStorageContentsSource` reads and writes `BackpackStorage` using the item's `STORAGE_UUID`; `getOrCreateContentsUuid()` assigns a UUID lazily, and `removeContentsUUIDTag()` removes only the item component.
- This is close to our model: Sophisticated Backpacks `storage_uuid` is analogous to our `dekubs_storage:disk_id`, and `BackpackStorage` is analogous to our `DiskStore`. The significant difference is where capacity/layout lives:
  - Sophisticated Backpacks stores inventory/upgrade slot counts as per-item components and derives layout from the target `BackpackItem` class.
  - Our `DiskRecord` stores `capacity` explicitly in `DiskStore` saved data. Raising the tier must therefore raise the existing `DiskRecord` capacity on the server, not just change an item component.
- `ContainerContents` stores inventory, partitioner, upgrades, settings and tank data. `InventoryData.LENIENT_STACKS_CODEC` decodes each saved stack individually; a failed stack decode logs an error and becomes `ItemStack.EMPTY` instead of failing the whole save. `CodecHelper.LENIENT_ITEM_CONTAINER_CONTENTS_CODEC` and legacy NBT alternatives are also used for tolerant loading. Our `DiskRecord` constructor already drops invalid or null items and trims entries to capacity, so no new lenient codec is needed for this feature.

### How Sophisticated Backpacks preserves contents across tiers

- The backpack upgrade recipe copies the source item's component patch to the result item. That patch includes `sophisticatedcore:storage_uuid`, so the result points at the same server-side `BackpackStorage` record. The stored items are never moved by the recipe.
- `prepareInventoryLayout` removes old transient tier-upgrade components, sets `number_of_inventory_slots` and `number_of_upgrade_slots` on the result from the target `BackpackItem`, and, when grid columns change, records transient source column/slot counts plus a random `tier_upgrade_operation_id`.
- Because changing the slot layout can require moving stored items after the result is actually delivered, Sophisticated Backpacks defers that work:
  - `CommonEventHandler.onBackpackCrafted` listens to `PlayerEvent.ItemCraftedEvent` and calls `BackpackUpgradeRecipe.completeTierUpgrade(serverLevel, player, resultStack, inventory)`.
  - `BackpackItem.onCraftedBy` handles the smithing path when `player.containerMenu instanceof SmithingMenu`.
  - `BackpackItem.inventoryTick` also calls `completeTierUpgrade` if the transient operation component is still present, as a fallback.
  - `completeTierUpgrade` finds the delivered stack by operation UUID in the carried stack or player inventory, fits the old layout into the new columns, updates `BackpackStorage`, and removes the transient components. If layout fitting fails, it skips applying the new layout.
- Their deferred-op-UUID mechanism exists because their upgrade changes inventory size/column layout and must see the delivered stack. Our disk upgrade only changes record capacity, so we do not need a layout fitter or an operation UUID.
- `UUIDDeduplicator` is also present in Sophisticated Backpacks: it scans player inventory and nearby item entities for duplicate `storage_uuid` values and removes the UUID from duplicates so they start with fresh contents. This is relevant as a precedent for our creative-copy UUID edge case, but our Stage 3 decision already keeps refusing installation of an installed duplicate UUID rather than adding mixins.

### Minecraft 26.3 custom recipe and preserve-component mechanics

- `Recipe<T>.assemble(T input)` takes only the input, with no `Level`, server, or registry lookup. `CraftingMenu.slotChangedCraftingGrid` runs on `ServerLevel` and calls `craftingRecipe.assemble(input)` every time the crafting grid or recipe hint changes to update the preview result. `CrafterBlock.dispenseFrom(ServerLevel, ...)` also calls `assemble`, then `results.onCraftedBySystem(level)`.
- Do not mutate `DiskStore` inside `assemble`. A result preview can be assembled repeatedly while the player changes the grid or closes the screen without taking the result. Mutating saved data there would change a disk record even when no disk was crafted.
- `Ingredient.test(ItemStack)` checks only the item holder set (`input.is(values)`), so a shaped `Ingredient` for `dekubs_storage:disk_tier_1` matches both blank and filled tier 1 disks and cannot validate components. A plain `minecraft:crafting_shaped` recipe therefore cannot preserve disk UUID/items through a JSON result template.
- Minecraft 26.3 provides vanilla `TransmuteRecipe` (`type: minecraft:crafting_transmute`, for example `lime_shulker_box.json`) and `TransmuteRecipe.createWithOriginalComponents(ItemStackTemplate target, ItemStack input)`, which calls `target.apply(target.count(), input.getComponentsPatch())`. `SmithingTransformRecipe.assemble` uses the same helper. This confirms copying the input component patch into a new item type is a supported 26.3 pattern.
- Vanilla `crafting_transmute` is not the chosen fit for disk tiers: it is shapeless, allows `material_count` only as a range and displays as a shapeless recipe, so it cannot present the owner's 3x3 ring layout with the previous disk in the center. A custom shaped wrapper gives the required pattern and shaped display.
- `ItemStack.getComponentsPatch()` returns the non-default component patch. `ItemStack.applyComponents(DataComponentPatch)` applies it to the target stack. `ItemStackTemplate.apply(count, patch)` constructs the target item with the patch and validates the result.
- `CraftingRecipe` is the correct interface for a crafting table recipe; its default `getType()` is `RecipeType.CRAFTING`, so no custom `RecipeType` registration is needed.
- Fabric 26.3 custom recipe docs verify registration with `Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, new RecipeSerializer<>(MapCodec, StreamCodec))`. `RecipeSerializer` has a `MapCodec` and a `StreamCodec`. Fabric API also provides `RecipeSynchronization.synchronizeRecipeSerializer(RecipeSerializer<?>)` in `fabric-recipe-api-v1` for syncing custom recipes to clients and recipe viewers.
- `Recipe.isSpecial()` behavior verified in 26.3:
  - `RecipeManager` filters learnable recipes with `!recipe.isSpecial()`.
  - `ServerRecipeBook.addRecipes` skips recipes with `recipe.isSpecial()`, so special recipes are not unlocked in the recipe book and do not trigger recipe book add packets.
  - `RecipeCraftingHolder` checks `isSpecial` for recipe awarding and limited crafting.
  - `PlaceRecipeHelper.placeRecipe` checks `recipe instanceof ShapedRecipe` to use the recipe's width and height; other crafting recipe implementations are placed as a full grid using `placementInfo().slotsToIngredientIndex()` and `ingredients()`.
  - Therefore our custom wrapper should leave `isSpecial()` false if Stage 3's recipe unlock advancements must actually unlock the recipe in the recipe book. All planned disk tier patterns are full 3x3 (`MMM/MDM/MMM`), so `PlaceRecipeHelper` treating the wrapper as a 3x3 grid places all 9 ingredients correctly even though the wrapper is not an instance of `ShapedRecipe`. Sophisticated Backpacks sets `isSpecial()` true on its upgrade recipe; its basic new-backpack recipe does not override it. We should not copy that choice blindly for our unlock goal.

### Craft completion callbacks in 26.3

- Crafting table result take reaches `ItemStack.onCraftedBy(player, craftCount)` from `ResultSlot.checkTakeAchievements` and from `CraftingMenu.quickMoveStack` (shift-click result). That calls `Item.onCraftedBy(stack, player)`, whose default calls `Item.onCraftedPostProcess(stack, player.level())`.
- Crafter block automation calls `results.onCraftedBySystem(level)`, which directly calls `Item.onCraftedPostProcess(stack, level)`.
- Therefore overriding `Item.onCraftedPostProcess(ItemStack, Level)` on the disk item catches crafting table take, shift-click craft, and crafter block output. The override must check `level instanceof ServerLevel` before touching `DiskStore`.
- `onCraftedPostProcess` runs only when the result is actually crafted, not on every preview `assemble`, which makes it the right place to raise the `DiskRecord` capacity.

## Decisions

- Keep `disk_tier_1`, `storage_hub` and `storage_chip` as plain `minecraft:crafting_shaped` recipes. Add a custom recipe type `dekubs_storage:disk_upgrade` for `disk_tier_2` through `disk_tier_5` upgrades.
- Implement `DiskUpgradeRecipe` as a `CraftingRecipe` wrapper around a `ShapedRecipe`, following the verified 26.3 wrapper shape:
  - Codec wraps `ShapedRecipe.MAP_CODEC.xmap(DiskUpgradeRecipe::new, DiskUpgradeRecipe::getCompose)` and stream codec wraps `ShapedRecipe.STREAM_CODEC.map(...)` (or equivalent wrapper like Sophisticated Core `RecipeWrapperSerializer`). `ShapedRecipe.STREAM_CODEC` is public; prefer it over the deprecated `RecipeSerializer.streamCodec()` accessor.
  - `matches` returns `compose.matches(input, level) && findDisk(input).isPresent()`, where `findDisk` scans for a `DiskTiers.isDiskItem` stack. The ring layout and shaped ingredient already restrict the source to the previous tier item.
  - `assemble` obtains the new-tier stack from `compose.assemble(input)`, copies the source stack's component patch with `applyComponents(source.getComponentsPatch())` (the same pattern as vanilla `TransmuteRecipe.createWithOriginalComponents`), then overwrites `ModComponents.DISK_SUMMARY` with `new DiskSummary(targetTier.capacity(), Math.min(sourceStored, targetTier.capacity()))`. `sourceStored` comes from the source stack's `DISK_SUMMARY` fallback 0. This preserves `DISK_ID`, and therefore the same `DiskRecord`, plus any vanilla components such as a custom name.
  - Delegate `showNotification`, `group`, `category`, `placementInfo` and `display` to the composed `ShapedRecipe`. Do not override `isSpecial` to true, so recipe unlock advancements and recipe book learning work for the full 3x3 ring patterns.
  - Do not touch `DiskStore` in `assemble`; result previews must be side-effect free.
- Register the serializer in common init (`Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, DekubsStorage.id("disk_upgrade"), SERIALIZER)`) via a new registry class called from `DekubsStorage.initializeContent()`. Also call `RecipeSynchronization.synchronizeRecipeSerializer(SERIALIZER)` so EMI/JEI/REI and client recipe tools can decode custom recipes later; verify this in the Stage 4 viewer tests.
- Make `ModItems` register a small `DiskItem extends Item` subclass that overrides `onCraftedPostProcess(ItemStack stack, Level level)`:
  - If `level` is a `ServerLevel`, get the target tier via `DiskTiers.forItem(stack)` and call a new `DiskStore.raiseCapacityForCraft` (name flexible) helper.
  - The helper reads `stack.get(ModComponents.DISK_ID)`. If present and a record exists, replace the record with a copy of the same items at `max(record.capacity(), tier.capacity())`, call `setDirty()`, and `refreshSummary(stack)`. If no `DISK_ID` or no record, do nothing; a fresh disk gets its record and capacity on first install as today.
  - Add a `DiskRecord` copy/withCapacity method that preserves items and rejects capacities below stored count. Existing items always fit because tier upgrades increase capacity.
  - Keep this idempotent: taking or processing the same stack twice must not change anything after the first raise.
- Preserve the architecture rule that `DiskRecord.capacity` is the stored truth. Do not auto-bump record capacity on install, and do not select capacity only from the tier table. The craft completion helper is the explicit upgrade path.
- In Stage 4, the in-hub crafting grid must also call the craft completion path (`stack.onCraftedBy(player, count)`, `onCraftedBySystem(level)`, or an explicit `DiskStore` raise) after a successful craft, because calling `assemble` alone will not update the record capacity.
- No new custom data component is needed for disk upgrades. The existing `disk_id` and derived `disk_summary` are sufficient. Sophisticated Backpacks needed transient components only because it rearranges variable slot layouts; disk capacity changes need no deferred layout pass.
- Implementation was completed on 2026-12-27 using these decisions. `PLAN.md`, public docs and the tier count were updated at the same time to five tiers.

## Implementation results (2026-12-27)

- Added `DiskUpgradeRecipe` with `ShapedRecipe.MAP_CODEC.xmap` and `ShapedRecipe.STREAM_CODEC.map`, registered as `dekubs_storage:disk_upgrade` in `ModRecipes`, and synchronized with `RecipeSynchronization.synchronizeRecipeSerializer`.
- `DiskItem.onCraftedPostProcess` raises the existing record capacity through `DiskStore.raiseCapacityForCraft` and refreshes the item summary. `DiskRecord.withCapacity` copies items and rejects capacities below stored count.
- `DiskUpgradeRecipeTest` verifies blank and filled disk upgrades (preserving `disk_id`, custom name and summary update), wrong disk/material rejection and stream codec round-trip. `StorageModelTest` verifies capacity raise idempotence, summary refresh, codec persistence and shrink rejection.
- Headless `runServer` loaded all four `disk_upgrade` recipes and all recipe unlock advancements without errors. The first run had a typo in the hub recipe pattern (unused key `C`) which was fixed; the second run was clean. Owner client checks remain listed below.

## Open items

- Owner client checklist: all four custom upgrade recipes display as shaped 3x3 rings in the recipe book and EMI, auto-place correctly from the recipe book, and recipe unlock advancements unlock on the expected items.
- Verify in a real client that a filled disk crafted into the next tier keeps the same `disk_id`, stored items and custom name and shows the new capacity, and that a blank disk without `disk_id` upgrades and installs at the new tier capacity.
- Verify shift-click crafting table take and crafter block output raise record capacity through `onCraftedPostProcess` in a real server/client session.
- Verify custom recipe synchronization with the recipe viewer Stage 4 integration (EMI via PF-EMI first, then JEI and REI).
- Re-check the Sophisticated Backpacks `26.3` branch and commit if implementation is revisited after a branch update.

Last verified: 2026-12-27

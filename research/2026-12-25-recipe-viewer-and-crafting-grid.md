# Recipe viewer support and crafting grid reference

Date: 2026-12-25
Question: which recipe viewers (JEI, REI, EMI) are available for Fabric 26.3, and how should the crafting grid wire the viewer "+" transfer button to network storage?

Storage reference commits are listed in [2026-12-25-storage-mod-references.md](2026-12-25-storage-mod-references.md).

## Sources

- Tom's Simple Storage, branch `26.3` at commit `7840d9b59486665b43a04ccb816bffc1dc53c66b`:
  - `Fabric/build.gradle` (dependencies, source sets)
  - `Fabric/src/main/resources/fabric.mod.json` (entrypoints)
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/jei/JEIHandler.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/jei/CraftingTerminalTransferHandler.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/rei/REIPlugin.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/rei/ReiTransferHandler.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/emi/EMIPlugin.java`, `EmiTransferHandler.java` (excluded from the Fabric 26.3 build)
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/menu/CraftingTerminalMenu.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/menu/TerminalCraftingFiller.java`
  - `NeoForge/src/platform-shared/java/com/tom/storagemod/util/IAutoFillTerminal.java`
- PF-EMI, branch `26.3` at commit `55daddc447026021ffb0abf281acb2491fc1150a` (2026-12-25, tag `3.0.0+26.3`), https://github.com/bostonstuddard/PF-EMI:
  - `xplat/src/main/resources/fabric.mod.json`
  - `xplat/src/main/java/dev/emi/emi/api/EmiPlugin.java`
  - `xplat/src/main/java/dev/emi/emi/api/recipe/handler/EmiRecipeHandler.java`
  - `xplat/src/main/java/dev/emi/emi/api/recipe/handler/StandardRecipeHandler.java`
  - `xplat/src/main/java/dev/emi/emi/api/recipe/EmiPlayerInventory.java`
  - `xplat/src/main/java/dev/emi/emi/registry/EmiRecipeFiller.java`
  - `xplat/src/main/java/dev/emi/emi/platform/EmiClient.java`
- Modrinth API and files (checked 2026-12-25):
  - PF-EMI project: `pf-emi`, title `EMI - Port Forward`, MIT, source `https://github.com/bostonstuddard/PF-EMI`. https://api.modrinth.com/v2/project/pf-emi
  - Latest 26.3 Fabric build: `3.0.0+26.3+fabric`, published 2026-12-25. https://modrinth.com/mod/pf-emi
  - Downloaded jar checked: `3.0.0+26.3+fabric.jar`, sha1 `299045ff41717c41f6a7c98654a3ad0bc7f258a4`
  - Modrinth Maven metadata lists group `maven.modrinth`, artifact `TfSvU3a3`, version `3.0.0+26.3+fabric`: https://api.modrinth.com/maven/maven/modrinth/TfSvU3a3/maven-metadata.xml
  - Official EMI Modrinth project lists game versions only up to 1.21.1, no 26.x: https://api.modrinth.com/v2/project/emi
- Availability checks (2026-12-25):
  - JEI Fabric 26.3 builds exist, for example 31.24.0.132: https://www.curseforge.com/minecraft/mc-mods/jei/files/9885460
  - REI 26.3 Fabric build `26.3.825+fabric`, published 2026-12-13: https://modrinth.com/mod/rei/version/26.3.825+fabric
- Tom's Simple Storage dependency pins on branch `26.3`, `Fabric/gradle.properties`: `jei_version=31.6.0.25`, `rei_version=26.3.824`.

## Findings

### Availability on Fabric 26.3

| Viewer | 26.3 Fabric status | Notes |
| --- | --- | --- |
| EMI | Available through the community PF-EMI port | Official EMI has no 26.x release. PF-EMI is an MIT fork, latest 26.3 Fabric build `3.0.0+26.3+fabric`. The jar keeps mod ID `emi`, the `emi` plugin entrypoint and the `dev.emi.emi.api` classes. This is the primary viewer target. |
| JEI | Available | Maven coordinates used by Tom's Simple Storage: `mezz.jei:jei-26.3-common-api`, `mezz.jei:jei-26.3-fabric-api` (compileOnly), `mezz.jei:jei-26.3-fabric` (runtimeOnly in dev). |
| REI | Available | Maven coordinates used by Tom's Simple Storage: `me.shedaniel:RoughlyEnoughItems-api` and `RoughlyEnoughItems-default-plugin` (compileOnly), `RoughlyEnoughItems-fabric` (runtimeOnly in dev). |

Decision from this check: support EMI via PF-EMI first, then JEI and REI. All three stay optional at runtime.

### PF-EMI plugin details

- `fabric.mod.json` in the PF-EMI `3.0.0+26.3+fabric` jar: id `emi`, entrypoint `emi` -> `dev.emi.emi.VanillaPlugin`, depends `fabricloader >=0.19.5`, `fabric-api *`, `minecraft 26.3`.
- A plugin is a class listed under the mod's `"emi"` entrypoint and implementing `dev.emi.emi.api.EmiPlugin`, with `register(EmiRegistry registry)`. Registration of a recipe handler uses `registry.addRecipeHandler(menuType, handler)`.
- EMI's `StandardRecipeHandler` implements `getInputSources` as real `Slot` lists and builds `EmiPlayerInventory` from slot stacks. That is not enough for a network terminal where items live in saved data, not in menu slots.
- For network storage, implement `EmiRecipeHandler<StorageHubMenu>` directly:
  - `getInventory(AbstractContainerScreen<T>)` returns an `EmiPlayerInventory` built from network contents plus the player inventory. `EmiPlayerInventory` has a public constructor taking a `List<EmiStack>`.
  - `supportsRecipe(EmiRecipe)` accepts crafting recipes for the crafting grid.
  - `canCraft(EmiRecipe, EmiCraftContext<T>)` checks recipe inputs against that combined inventory.
  - `craft(EmiRecipe, EmiCraftContext<T>)` sends the mod's own server fill request using the recipe ID so the server uses its authoritative storage state. It must not rely only on slot stacks sent by the client.
  - `render(...)` and `getTooltip(...)` show missing ingredients when preview fails.
- PF-EMI's own `EmiClient.sendFillRecipe` sends `FillRecipeC2SPacket` with stacks and slot indexes from the client. That fits real containers but not network storage, so the network-aware handler should use the server payload path instead.
- PF-EMI source uses official Mojang names (for example `GuiGraphicsExtractor`, `AbstractContainerMenu`), matching this project's setup.

### How Tom's Simple Storage wires the "+" transfer button

- Entry points in `fabric.mod.json` on 26.3: `jei_mod_plugin` -> `com.tom.storagemod.jei.JEIHandler`, `rei_client` -> `com.tom.storagemod.rei.REIPlugin`. `emi` is listed but the class is excluded from the Fabric build, since Tom's does not target PF-EMI.
- JEI plugin (`JEIHandler implements IModPlugin`):
  - `registerRecipeTransferHandlers(registration)` registers `CraftingTerminalTransferHandler` for `RecipeTypes.CRAFTING`.
  - `registerRecipeCatalysts` adds the crafting terminal as a crafting station.
  - `registerGuiHandlers` adds the crafting area as a clickable recipe area and ghost ingredient handlers for filter screens.
- JEI transfer handler (`IRecipeTransferHandler<C, RecipeHolder<CraftingRecipe>>`):
  - `transferRecipe(container, recipe, recipeSlots, player, maxTransfer, doTransfer)`.
  - On preview (`doTransfer == false`) it checks each input ingredient against the player inventory and the terminal's stored items; missing ingredients are highlighted. With smart search off it lets JEI handle the recipe normally.
  - On transfer it sends the recipe ID to the menu. The server side looks the recipe up and fills the grid.
- REI plugin (`REIPlugin implements REIClientPlugin`):
  - `registerTransferHandlers` registers `ReiTransferHandler`.
  - `registerCategories` adds the crafting station.
  - `registerScreens` adds focused-stack lookup, draggable ghost ingredients and exclusion zones.
- REI transfer (`TransferHandler.handle(Context)`):
  - Only handles the vanilla crafting category and only when the open screen is the terminal screen.
  - Preview builds the input lists, checks player inventory plus stored items, returns missing slot indexes to tint red.
  - On actual craft (`context.isActuallyCrafting()`) sends the recipe ID to the menu.
- EMI transfer in Tom's shared source (`StandardRecipeHandler<CraftingTerminalMenu>`) works the same way: preview missing items, craft sends recipe ID. Tom's does not compile this class on Fabric 26.3.
- Server side (`CraftingTerminalMenu`):
  - The menu has 9 real crafting slots (a 3x3 `CraftingContainer`) and a result slot. The storage terminal is a normal `AbstractContainerMenu` subclass.
  - `receive(ValueInput message)` reads the `fill` recipe ID, looks it up with `getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id))`, and runs `TerminalCraftingFiller.placeRecipe`.
  - `TerminalCraftingFiller` clears the grid, then uses `PlaceRecipeHelper.placeRecipe(3, 3, recipe, recipe.placementInfo().slotsToIngredientIndex(), ...)` to place ingredients. For each slot it pulls one item from network storage (`pullStack`) or from the player inventory, then puts it into the crafting slot with `setCraftSlot`.
  - The result slot's `onTake` calls the block entity's craft logic, which consumes the grid and returns leftovers to storage.
  - The menu also implements vanilla recipe book placement hooks (`handlePlacement`, `fillCraftSlotsStackedContents` with `StackedItemContents`), so the recipe book and viewer transfer share a path.
- 26.3 API names seen in this code that must be verified against the 26.3 game source before use:
  - `RecipeManager#byKey(ResourceKey<Recipe<?>>)`, `Registries.RECIPE`
  - `Recipe#placementInfo()`, `PlaceRecipeHelper.placeRecipe(...)`, `Ingredient#test`
  - `StackedItemContents#accountSimpleStack`, `AbstractContainerMenu#handlePlacement`
  - `net.minecraft.world.inventory.TransientCraftingContainer`, `ResultContainer`, `ResultSlot`
  - Menu custom data via `ValueInput` / `receive` (verify the 26.3 custom-menu-data API)
  - `Identifier` and `ResourceKey` naming (official mappings)

## Decisions for this mod

- Build the crafting grid as 9 real crafting slots plus a result slot in the hub menu, matching Tom's Simple Storage, so vanilla recipe book and viewer transfer work naturally.
- Design a viewer-independent server path: the client sends "fill from recipe ID", the server validates the recipe, pulls from network first then player inventory, and fills the grid with one item per slot. The server is the source of truth.
- Fill order is network first, then player inventory. Leftovers return to the network after crafting.
- Support EMI via PF-EMI first, then JEI and REI. Keep shared logic viewer independent.
- EMI uses a custom `EmiRecipeHandler` (not `StandardRecipeHandler`) so overlapping recipe previews see network storage and the "+" craft path sends the server request.
- Add EMI (PF-EMI), JEI and REI as compile-only optional dependencies. They stay optional at runtime: no hard dependency in `fabric.mod.json`, and viewer classes load only when the viewer is installed. Do not target official EMI until it supports 26.3.
- The "+" button must work with items stored in the network, not just the player inventory, including when the grid is not fully synced to the client. Preview must count network items and highlight missing ingredients when the network lacks one.
- Add recipe viewer catalyst and station registration so the hub shows up as a crafting station in EMI, JEI and REI.

## Open items at the time

Resolved during Stage 4 implementation; see [2026-12-27-stage-4-crafting-grid-viewers-26.3.md](2026-12-27-stage-4-crafting-grid-viewers-26.3.md).

- Verify exact PF-EMI, JEI and REI dependency coordinates and Gradle configurations when implementing the crafting grid. PF-EMI has no separate API classifier on Modrinth Maven; the full jar contains the API classes. Check whether `compileOnly` directly on the Modrinth Maven artifact works with Loom, and how to add it as a local runtime mod in the dev client only.
- Verify PF-EMI `3.0.0+26.3+fabric` API signatures against generated 26.3 game sources: `EmiPlugin`, `EmiRegistry`, `EmiRecipeHandler`, `EmiPlayerInventory`, `EmiStack.setAmount` (for counts above 64), `EmiCraftContext`.
- Verify 26.3 recipe and filler API names and the menu custom data API from generated game sources before coding crafting.
- Confirm exact JEI and REI Maven versions for Fabric 26.3 at implementation time. Tom's Simple Storage pins on `26.3` are a starting point.
- Viewer runtime testing needs a real game client with the viewer installed. Automated server builds cannot open the client or verify rendering and plugin loading.
- Check whether PF-EMI's plugin loading works when the mod lists an `"emi"` entrypoint and EMI is not installed, and confirm no class loading error occurs on clients without EMI.

Last verified: 2026-12-25

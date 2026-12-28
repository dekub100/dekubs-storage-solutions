# Design

This document describes how the mod works. It covers the V1 storage core and the implemented post-V1 features, plus design notes for possible later work. Implementation details are checked against Minecraft 26.3 sources first and recorded in [research/](../research/).

## Overview

- One block, the **Storage Hub**, is the whole network. Each placed hub has its own network UUID; its owner, optional name, access map and installed disks live in a `NetworkRecord` in saved data.
- Installed disks live in fixed slots inside the network record, stored as a sorted slot map. There is no fixed disk slot count.
- Disk contents and network records live in one server-wide saved-data entry: disk records keyed by disk UUID and network records keyed by network UUID. A disk item carries its UUID and a derived tooltip summary as data components.
- The network view is the aggregate of every installed disk. Each disk keeps its own item map and capacity.
- The client screen renders a searchable, paged grid and a paged disk bay from server-sent pages. They are not made of fixed container slots. Player inventory slots are normal menu slots.

## Invariants

1. **The server is the source of truth.** The client sends requests containing a network ID, a normalized item key with count 1, and an amount. The server checks menu state, ownership, bounds and capacity, then performs the action.
2. **One copy of the truth.** `SavedData` is the one copy of the truth: disk records and network records in one server-wide saved-data entry, including each network's installed disk stacks. Hub block entities only hold a network reference. Grid pages, totals, tooltips and caches are derived.
3. **A disk UUID can be installed in at most one hub at a time.** Installing a disk that is already installed elsewhere is refused.
4. **Deposits fill disks in slot order; withdrawals drain in slot order.** Each disk respects its own capacity.
5. **Removing a disk needs no overflow handling and never shifts other disks.** Its slot becomes empty and its items leave the network with it.
6. **Item identity is item plus data components.** Stored keys are normalized to count 1. Counts are stored separately and may exceed 64.
7. **Disk capacity is stored in the disk record.** It is not derived only from the current tier table, so old disks stay readable if tiers change.
8. **All saved data uses codecs and all payloads use `StreamCodec`.**
9. **Disks are not owner-locked.** Anyone holding a disk can install it and read its contents. Hub ownership is checked separately from disk contents.
10. **26.3 APIs only.** Use official Mojang names, `extractRenderState` and `GuiGraphicsExtractor` for screens, and the 26.3 `TextInputManager` rules for custom text widgets.

## Data model

```text
DiskRecord      capacity: int, items: list of (ItemStack count 1, count int)
NetworkRecord   id: UUID, optional owner, optional name, access map<player UUID, role>,
                disks: sorted map<slot index, ItemStack>
DiskStore       one SavedData entry with disk records keyed by disk UUID and network records
                keyed by network UUID, plus a derived reverse disk-to-network lookup
HubBlockEntity  networkId: UUID only
DiskSummary     derived component(capacity, stored) for tooltips
Terminal item   bound_network: optional UUID component, cached network name for tooltip (Stage 6)
Access point    block entity persists bound network, cached name and one insert stack (Stage 7)
GridPage        entries: (ItemStack count 1, total count), paging, query, totals
Aggregate view  computed on demand across installed disks (Stage 2; server cache deferred)
```

### Disks and tiers

- A disk item carries the `dekubs_storage:disk_id` data component with a UUID.
- A tier definition is an entry with an ID, capacity, item and display name. V1 registers five tiers: 1,000, 5,000, 25,000, 100,000 and 250,000 items. Adding more tiers is additive and does not touch storage logic.
- Capacity counts total individual items. There is no per-disk item type limit.
- A `DiskRecord` stores capacity and item entries. It has no owner field.
- Empty records can be created lazily on first use and are removed when their disk leaves a hub while empty.
- A non-empty `DiskRecord` for a disk item that is later destroyed stays in saved data until an admin removes it. This is a known trade-off of the single-store design and acceptable for a small server.

### Recipes and upgrades

- The Storage Hub, the Storage Chip part and the tier 1 disk use shaped recipes.
- Tier 2 through tier 5 disks use the `dekubs_storage:disk_upgrade` custom crafting recipe. Its shape is a 3x3 ring of the next material around the previous tier disk.
- The upgrade result copies the source disk item's component patch, so `disk_id`, custom name and other components carry over to the new tier. The recipe preview updates `disk_summary` only; it never touches saved data.
- When the crafted result is actually taken, `DiskItem.onCraftedPostProcess` raises the existing `DiskRecord` capacity to the new tier without moving or rewriting its items. Fresh disks without a `disk_id` get their record and tier capacity on first install as usual.
- Recipe unlock advancements exist for all seven recipes. The custom recipe serializer is registered in common init and synchronized with Fabric's recipe sync API so clients and recipe viewers can decode it.

### Why world-level saved data

Storing disk contents in world-level `SavedData` instead of inside the hub block entity has three benefits:

- Disks keep their contents when removed and moved to another hub.
- The wireless terminal and wireless access point can access the data even when the hub's chunk is unloaded.
- One place owns the item counts, which makes duplication bugs much less likely.

### Storage Hub block entity

- Stores only its network UUID. Owner, optional name, access map and the sorted map from fixed slot index to installed disk stack live in the `NetworkRecord` in saved data. Totals and aggregates are derived at runtime, not persisted.
- Installed disks are saved in the network record as sparse `(slot, disk)` entries, so removing one disk leaves a hole instead of shifting the others. Totals and aggregates still read disks in ascending slot order, and operations work from the network UUID without loading the hub chunk.
- The bay has 18 fixed slots per page and always keeps one empty trailing page after the last occupied page, so a disk can be placed on the next page even when earlier pages have holes. Removing the last disk on a higher page removes the old trailing page.
- On placement, the hub receives a new network UUID and a network record is created with the placing player as owner. Command-placed hubs without an owner lazily create an ownerless record when first used and stay inert.
- Both the Storage Hub and the Wireless Access Point require an iron pickaxe or better to drop and are in the `mineable/pickaxe` and `needs_iron_tool` block tags. Their block properties use `requiresCorrectToolForDrops()`.
- Breaking the hub drops the block item and every installed disk. The disks keep their contents. The network record is removed, and non-empty disk records remain as orphans until cleaned up.
- Only valid storage disks can be installed. A disk already installed in another hub is refused, checked by disk UUID. A missing disk UUID is assigned server-side on first install. Right-clicking a hub with a disk installs it into the first free slot; sneak-right-clicking with an empty hand removes the highest occupied slot.
- Creative-mode copies of a disk item share a disk UUID and therefore share one record. Regenerating the UUID on creative clone is a possible later safeguard.

## Screen and menu

The screen uses an `AbstractContainerMenu` and `AbstractContainerScreen` pair:

- Menu slots handle the player inventory, including normal click, drag and shift-click behavior.
- The storage grid, disk bay, search bar, sorting and paging are custom screen elements driven by server-sent pages.
- Disk bay actions and grid actions are custom payloads:
  - Pick up a disk from the player inventory onto the cursor, then click an empty bay cell to install it in that exact slot. Clicking an occupied cell with a disk on the cursor swaps the two disks.
  - Clicking an installed disk with an empty cursor picks it up onto the cursor. Shift-clicking an installed disk quick-moves it into the player inventory, refusing with an inventory-full error and leaving the disk installed when no slot is free. Closing the screen returns or drops any carried disk through vanilla `AbstractContainerMenu.removed`.
  - Shift-clicking a player inventory disk follows the menu's quick-move path and installs it into the first free slot.
  - Shift-clicking a player inventory stack deposits it into the network.
  - Holding shift and dragging the left mouse button across player inventory slots sends the same quick-move action for each slot crossed, so stacks deposit or disks install along the drag path without relying on Inventory Profiles Next.
  - Clicking a grid entry picks up items onto the carried cursor (left click a stack, right click one). Shift-clicking a grid entry quick-moves as much as fits into free inventory space and leaves the rest in storage. When no space is available it refuses with an inventory-full error and takes nothing. The server clamps against cursor or inventory capacity, item max stack size and stored count. Quick-move actions never drop overflow on the ground.
  - Clicking the storage grid while carrying a stack deposits the carried stack into the network (right click deposits one), leaving any remainder on the cursor if the network fills. When the cursor already holds the same item as a clicked grid entry, right-click adds one more to the cursor instead of depositing (up to max stack size); left-click still deposits the carried stack.
- The search bar is a vanilla `EditBox` so text focus and input work correctly on 26.3. Any custom text widget must notify `TextInputManager` when focus changes. Plain queries match item display name or item ID; a query starting with `@` matches the item namespace, so `@dekubs` finds items from `dekubs_storage`.
- The sort button cycles four modes: Name A-Z, Name Z-A, Count high-low and Count low-high. The last sort mode is remembered on the client when config `rememberSortMode` is enabled.
- A Deposit button on the search row deposits the player's 27 main inventory slots into the network. Hotbar and offhand are never touched. When Inventory Profiles Next is installed, slots locked in IPN are skipped; the client sends a bounded skip mask with the request. The open terminal item is also skipped. Leftovers stay in their inventory slots and the server remains authoritative.
- The bottom status line shows `Network: <name>` in white on a dark plate using the client network name cache when no error is active; errors temporarily replace it. The access point screen shows the same label under its title using menu open data for the bound network UUID and cached name. Long names are trimmed with an ellipsis to fit the screen width.
- Grid pages use 9 columns by 8 rows, 72 entries. Disk bay pages use 2 columns by 9 rows, a compact 18-slot vertical bay beside the grid, with one trailing empty page available for placement. Page sizes are constants.
- The screen uses a 248 x 348 logical area and texture canvas:
  - Full-width search bar at the top, then a header row with the sort button, the storage grid pager and the `Disks` label.
  - Storage grid and disk bay side by side, with the capacity readout right-aligned under the storage grid.
  - 3x3 crafting grid with arrow and result slot below the grid, recipe book button beside the crafting area.
  - Player inventory under the grid on the left and a status line at the bottom. There is no title or inventory label.
- Grid paging uses `<` and `>` buttons flanking a `Page x/y` plate in the header; disk paging uses `<` and `>` buttons with a `Page x/y` plate below the bay.
- Empty disk bay cells show only the slot background and hover highlight, with no "No disks" message. Grid counts are drawn smaller so they fit inside a cell; empty-state and page labels sit on a small dark plate with white text.
- Slot frames are 18 x 18 with a 16 x 16 interior so item icons and blocks stay inside their cells.
- If the current GUI viewport is smaller than the logical screen (for example GUI scale 4 on a 1080p display), the screen content is scaled down proportionally and centered so it stays on screen, with mouse input converted into logical coordinates. Scaling is applied only to this mod's own rendering passes, not to the whole container render pipeline, so optional overlays such as EMI that hook container rendering still draw at normal screen coordinates.

The wireless terminal uses a separate screen with no disk bay. It keeps the same storage grid, search, sorting, paging, capacity readout, player inventory, 3x3 crafting grid, recipe book and viewer support inside a narrower logical texture. Disk bay controls and actions are only present on the hub screen. Both screens share the storage and crafting menu and screen logic through common base classes, and both use the same fit-to-viewport scaling and physical-coordinate overlay rules.

## Networking and server authority

All custom messages are Fabric custom payloads registered in the common initializer, with client handlers in the client initializer.

Client to server requests include:

- State requests with network ID, request ID, query, grid page, disk page and sort mode. The disk bay is folded into the same state snapshot, so there is no separate disk bay request.
- Take requests with network ID, item key, requested amount and named mode (`CURSOR` or `QUICK_MOVE`). Left click requests a stack amount and right click requests one; the server clamps to cursor capacity or the item's real max stack size and the stored count. No raw mouse button is trusted or sent.
- Deposit carried requests with network ID and amount; the server reads the carried stack and clamps to its count and available network space.
- Deposit inventory requests with network ID and a bounded 27-bit main-inventory skip mask from IPN locks; the server loops only main inventory slots, skips masked slots and the open terminal guard, and leaves leftovers in place.
- Rename network requests with network ID and a bounded name string; the server accepts only from the owner. Empty name resets to the default.
- Share list requests with network ID; share add requests with network ID and a bounded player name; share remove requests with network ID and player UUID. All require an open matching storage menu and network ownership, and return a refreshed share list.
- Install disk requests with network ID and target slot index; the server reads the carried stack and installs or swaps at that slot.
- Remove disk requests with network ID, disk UUID and named mode (`CURSOR` or `QUICK_MOVE`). The server picks the disk up onto the cursor or, when there is a free inventory slot, quick-moves it to the player inventory. A full inventory refuses the quick-move without removing the disk.
- Fill recipe requests with network ID, recipe identifier and a max-craft flag. The server validates the menu and recipe, plans ingredient pulls from network storage first and player inventory second, and fills the grid atomically or returns a missing-ingredient error.
- Viewer item page requests with network ID, request ID and page number. The server returns bounded pages of all unfiltered aggregated items so viewers and the recipe book can preview recipes using network contents.
- Open terminal requests with no fields, sent by the client key bind (default V, registered in category `dekubs_storage:main` with `KeyMappingContext.IN_GAME`) when the selected slot, offhand or main inventory holds a bound terminal. The server finds the same slot, validates access and opens the terminal menu through the item's normal open path.

Shared storage, crafting and share requests serve both the hub and terminal menus. Disk bay requests are accepted only from the hub menu.

Server to client messages include:

- Bounded state snapshots with request ID echo, query, sort, accepted pages, disk bay page count, grid entries, disk bay entries with slot positions, total entries, stored capacity, total capacity and whether the viewer can manage shares. Grid entries are capped at 72 and disk bay entries at 18. Terminal menus send an empty disk bay list.
- Live refresh: storage mutations mark their network changed, and the server sends a fresh state snapshot to players with a matching open storage menu at a bounded tick interval. Changes are coalesced while waiting for the interval; idle menus receive no packets.
- Network names for the client tooltip cache, sent on join and after any rename.
- Share list responses with network ID, custom network name, bounded shared-player entries and an error or status code.
- Bounded viewer item pages with request ID echo, page numbers, total pages, totals and at most 72 grid entries.
- Action results with success flag and error code.

Server checks for every request:

- The player still has a hub or terminal storage menu open for the requested network. Terminal menus also require the player to still carry a terminal bound to that network.
- The player is the owner, or has the `FULL` role on the access map.
- The network exists and query, page and indexes are within bounds.
- Requested amounts are positive and bounded.

The server never trusts client counts, item data or derived totals. Item keys from the client are normalized stacks with count 1, and the server re-derives the stored data. Search requests use a short 50 ms client debounce so filtering feels near instant while avoiding a packet for every keystroke in the same tick. Paged responses keep payload size bounded regardless of network size.

Stage 2 recomputes aggregation and network summary from the installed disks on every state request and mutation sync, storing no server aggregate cache. The client keeps only the last bounded page snapshot. This is a deliberate Stage 2 shortcut to revisit if profiling shows scanning disk lists is noticeable; when a server aggregate cache is added, invalidate it on install, remove, deposit, take and load.

## Ownership and sharing

- Networks default to owner-only, and the owner can add shared `FULL` players from the sharing screen. Unshared players opening a hub, right-clicking one with a disk, or using a bound wireless terminal see a short denial message and no storage data. Sneak-right-click removal and direct disk installation use the same access check.
- Hubs placed by commands such as `/setblock` without an owner stay inert. Placing a hub with the block item is the supported way to create an owned hub.
- Installing a disk that is already installed in any hub is refused with a message. Creative-mode copies of a disk share its UUID and record; isolating copies is not planned for V1.
- Deposits on a hub with no installed disks report "No storage disks installed". A full network reports "Not enough free storage space". Quick-move actions refuse with an inventory-full message instead of dropping overflow.
- Uninstalled disk records can be inspected with `/dekubs_storage orphans list` and deleted with `/dekubs_storage orphans delete <uuid>`, both requiring gamemaster permission. Typing the full UUID is the confirmation. Deleting a record while a matching disk item still exists means that item starts empty on its next install. There is no automatic prune, because a disk in a chest or unloaded chunk is indistinguishable from a destroyed disk. `/dekubs_storage networks list` lists existing network records with UUID, owner, display name and installed disk slots. `/dekubs_storage networks delete <uuid>` removes a network record by UUID; its installed disk item stacks are discarded, non-empty disk records remain as orphans for `orphans list`, and an existing hub pointing at the deleted network becomes ownerless and inert when next used.
- The network record includes an access map from player UUID to role. Owners manage it with the Share button on the hub or terminal screen, which opens a small sharing screen for adding players by name and removing them, plus a network name field and Rename button. Renaming is owner-only, bounded in length, and an empty name resets to the translated default. Shared players get the `FULL` role, which shares all storage, crafting, disk bay and endpoint use; sharing management, rename and hub placement rules remain owner-only. The network record already carries the access map, so sharing needs no separate save data.
- The server sends a full map of existing network UUIDs and custom names to clients on join and after each rename. The client keeps this cache to resolve bound terminal and access point tooltips by network UUID, falling back to the cached component on the item if the network is not present. Renamed networks therefore show their new name in every bound item tooltip, including items in chests, without rebinding. A deleted network keeps its last known name in the cache until the client relogs.

## Post-V1 features

The features in this section are implemented in the current pre-release.

### Crafting grid and recipe viewers

- The hub screen and the wireless terminal screen each have a 3x3 grid of real crafting slots and a result slot below the storage grid. Their shared menu base extends `AbstractCraftingMenu` with slot order result 0, crafting grid 1 to 9 and player inventory 10 to 45. The hub panel layout is 248 x 348 with the crafting area below the storage grid and the player inventory in the lower left under the grid; the terminal screen keeps the same rows inside a narrower panel without the disk bay.
- Serving a recipe fill means: validate the open storage menu and network access, validate the recipe ID, plan ingredient pulls from network storage first and from the player inventory second, clear the previous grid safely, then place the planned items. Normal fill places one item per recipe slot; max fill (recipe book shift-click, EMI shift-click, JEI max transfer, REI stacked crafting) repeats the one-craft plan up to 64 times or each ingredient's stack limit while grid stacks can merge. Missing ingredients are rejected before any grid or storage mutation. After a craft result is taken, the grid is consumed and leftovers return to network storage first, then player inventory, then drop.
- Recipe viewers send the recipe ID to the server rather than sending item lists. The server uses its authoritative storage state. The client synced a bounded, paged copy of all aggregated network items for previews, refreshed on screen open and after storage changes.
- Both storage menus implement the recipe book placement hooks (`handlePlacement`, `fillCraftSlotsStackedContents`, `getRecipeBookType`) and use the same server fill path. Both screens show the vanilla recipe book as a physical-coordinate overlay with ghost recipe items aligned to the scaled crafting slots. The panel is anchored to the left of the screen when the viewport has room for the 147 pixel panel plus 30 pixels of tabs, with the old centered overlay as the fallback on narrow viewports; hover and click checks use the same origin.
- EMI uses the PF-EMI community port on 26.3, which keeps mod ID `emi`, the `emi` plugin entrypoint and `dev.emi.emi.api` classes. Its built-in `StandardRecipeHandler` only sees real menu slots, so the mod provides a custom `EmiRecipeHandler` that builds its inventory from network contents plus the player inventory and sends the server fill request on craft.
- JEI and REI use their own client transfer handlers, with network-aware preview showing missing ingredients and a server fill request on transfer.
- Viewer plugins register the hub and the wireless terminal as crafting stations or catalysts and mark the crafting area as a recipe area on both screens. EMI also registers screen bounds providers, exclusion areas and stack providers; JEI registers clickable recipe areas and extra GUI areas; REI registers focused stack providers, dynamic click areas and exclusion zones.
- EMI (PF-EMI), JEI and REI are compile-only dependencies (`clientCompileOnly`, not bundled). They are isolated by viewer, never required at runtime, and not listed as hard dependencies in `fabric.mod.json`.

### Network records

The long-term network direction is inspired by Flux Networks: a network is a persistent logical object, and blocks and items are endpoints that refer to it by UUID. The network record refactor is implemented in the current pre-release.

- One server-wide saved-data entry holds disk records keyed by disk UUID and `NetworkRecord` entries keyed by network UUID, so disk and network changes save and load together. The network record's disk list is the one copy of installed membership; a reverse disk-to-network lookup is rebuilt in memory on load.
- Each `NetworkRecord` has `id` (network UUID), optional `owner` (absent only for command-placed hubs, which stay inert), optional custom `name` (absent means the translated default; renaming stores custom text here), an `access` map from player UUID to role (empty by default, with full-use sharing stored as `FULL` entries and more roles possible without changing the save layout), and `disks` as fixed sparse `(slot, disk stack)` entries with holes preserved. The full disk stack lives in the record so endpoints can render the disk bay and drop disks while the hub chunk is unloaded. Fields such as hub position, endpoint lists, colors or timestamps are not stored. Endpoints hold the network UUID themselves.
- The hub block entity keeps only its network ID. Placement creates the network record, and breaking the hub removes it and drops its installed disks.
- Endpoints resolve a network by UUID, not by block position, so they work while the hub chunk is unloaded and across dimensions. Endpoints are the Storage Hub (anchor and disk bay), the wireless terminal and the wireless access point, which also exposes the insert-only automation interface.
- Access checks read the network record (owner or shared `FULL` role) at use time.
- For now one hub anchors one network. Multiple hubs or disk bays sharing a network, network colors, channels, passwords, public networks, chunk loading and network-to-network links are deliberately out of scope. If multi-hub networks are ever added, the network would survive while at least one hub anchor remains.
- Sharing and network naming are managed from the Share button on the hub and terminal screens. A broader management screen can follow later.
- `DiskStore` operations resolve a network's installed disks from the network record instead of receiving them from a hub block entity.
- No save migration is needed while the mod has no permanent worlds, so the saved-data shape can change freely.

### Wireless terminal

An item that stores a bound network UUID as a `dekubs_storage:bound_network` data component plus a cached network display name as a fallback for its tooltip. Owner and access stay on the network record, not on the item. Shift-right-clicking the terminal on a Storage Hub you own binds it, overwriting any previous binding; normal right-clicking on a hub still opens the hub screen, even while holding a terminal. Using a bound terminal opens a separate storage-only screen backed by that network UUID in saved data instead of a block position, so it works anywhere, in any dimension and while the hub's chunk is unloaded. A client key bind (default V) in the `dekubs_storage:main` category sends an `OpenTerminalPayload`; the server finds the selected, offhand or first bound terminal in the player inventory, validates access and opens the same menu, with the open-terminal deposit guard tied to the found slot.

An unconnected terminal's tooltip shows that it is not connected and hints to shift-right-click a Storage Hub to connect. A connected terminal's tooltip shows the current network name from the client name cache, falling back to the network name cached on the item at bind time.

The terminal screen is not the hub screen. It has the storage grid, search, sorting, paging, capacity readout, player inventory and the same 3x3 crafting grid with recipe book and recipe viewer transfer, but no disk bay, disk paging, disk tooltips or disk actions. Disks are ordinary storable items to the terminal, so shift-clicking a disk deposits it into storage instead of installing it. The hub and terminal share storage and crafting logic through common menu and screen base classes and reuse the existing storage and crafting payloads; disk bay payloads remain hub-only. An unbound terminal, a missing network record and a non-owner are refused with overlay messages. Server menu validity also requires the player to still carry a terminal bound to that network, so dropping the terminal or losing the network closes the screen.

### Wireless access point

A second placeable block that inserts items into a bound network from anywhere in any dimension:

- The access point item is a non-stackable block item carrying a `bound_network` UUID and a cached network display name. Shift-right-click a hub you own to bind it, overwriting any previous binding. Tooltips show the current network name from the client name cache, falling back to the cached component, or `Not connected` plus a hint.
- Placing the block copies the binding from the item through implicit block entity components. Breaking it drops the item with the binding intact through the `copy_components` loot function, and any leftover insert-slot stack drops separately. The block entity also persists the binding and insert stack across reloads.
- Networking is addressed by UUID, with the network name used only for display. Coordinates and names are not lookup keys, so unloaded chunks, hub moves and rebuilds do not cause accidental rebinding.
- The screen is insert-only for now: player inventory plus one insert slot in a 176 x 166 screen. Inserting a stack, clicking with a carried stack or shift-clicking from the player inventory deposits into the network, and any partial or full leftovers stay in the insert slot. Shift-clicking leftovers in the slot moves them back to the player inventory. The placed block also exposes the insert-only automation storage described below.
- Access is checked against the network owner or a shared `FULL` user when opening and while the menu is open. If the network record no longer exists, the block stays placed, reports disconnected and refuses use. Unbound access points also refuse use.
- The menu uses vanilla container slot sync with no custom payloads. The recipe is shaped `IRI / CEC / IRI` with iron ingots, redstone dust, Storage Chips and an Eye of Ender.

### Automation

The Wireless Access Point is the only automation insert interface. It exposes an insert-only Fabric Transfer API `ItemStorage` on all sides so hoppers and pipes can insert items into its bound network. The storage is transactional and deposits on final commit; leftovers stay in the hopper or pipe. The Storage Hub has no automation storage and remains the main block and disk bay. Extraction is harder with virtual slots and can be added later with a filter slot or an extraction mode.

## Compatibility

- Minecraft 26.3, Java 25, Fabric Loader and Fabric API. Fabric API is the only required mod dependency.
- Official Mojang mappings only.
- Every player runs Fabric Loader, Fabric API and the same mod jar, on clients and on the server.
- Optional recipe viewer integrations must never cause class loading failures when the viewer is absent.
- Optional Mod Menu integration is compile-only. When Mod Menu is present, it opens a vanilla-widget settings screen for the JSON config at `config/dekubs_storage.json`. Options are max shared players (default 64, max 256), live refresh toggle, live refresh interval in ticks (default 5, range 1 to 200), and remember sort mode. In multiplayer the client edits its own config file; server options come from the server's config file. Missing or corrupt config falls back to defaults, and invalid values are clamped.
- Optional Inventory Profiles Next integration: screens opt out via `@IPNIgnore`, and Deposit All reads IPN locked inventory slots through the optional compile-only IPN API, guarded by a mod-loaded check so IPN is never required at runtime.

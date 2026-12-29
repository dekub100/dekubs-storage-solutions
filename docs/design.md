# Design

This document describes how the mod works. It covers the V1 storage core and the implemented post-V1 features, plus design notes for possible later work. Implementation details are checked against Minecraft 26.3 sources first and recorded in [research/](../research/).

## Overview

- A **Storage Hub** is an endpoint block with its own hub ID, an optional bound network and a local disk bay. It combines the disk bay and the storage terminal.
- Installed disks live per hub in fixed slots inside a `HubRecord`, stored as a sorted slot map. There is no fixed disk slot count.
- A **network** is a persistent logical object in a `NetworkRecord` with an owner, optional name, color key and access map. Multiple hubs can bind to one network, and the network's storage is the aggregate of every bound hub's disks.
- Hub, access point and terminal endpoints can be unbound and choose a network from a shared picker in their own screen. Hub and access point block items are always plain and unbound. Terminal items keep their binding.
- Disk contents, network records and hub records live in one server-wide saved-data entry: disk records keyed by disk UUID, network records keyed by network UUID and hub records keyed by hub UUID. A disk item carries its UUID and a derived tooltip summary as data components.
- The network view is the aggregate of every bound hub's installed disks, walking hubs in sorted UUID order and each hub's disks in ascending slot order. Each disk keeps its own item map and capacity.
- The client screen renders a searchable, paged grid and a paged local disk bay from server-sent pages. They are not made of fixed container slots. Player inventory slots are normal menu slots.

## Invariants

1. **The server is the source of truth.** The client sends requests containing a network ID or hub ID, a normalized item key with count 1, and an amount. The server checks menu state, access, bounds and capacity, then performs the action. Disk bay requests target a hub ID; storage, take, deposit and crafting requests target a network ID.
2. **One copy of the truth.** `SavedData` is the one copy of the truth: disk records, network records and hub records in one server-wide saved-data entry, including each hub's installed disk stacks. Hub block entities only hold a hub ID. Grid pages, totals, tooltips and caches are derived.
3. **A disk UUID can be installed in at most one hub at a time.** Installing a disk that is already installed anywhere is refused.
4. **Deposits fill bound hubs in sorted hub UUID order, then disks in ascending slot order; withdrawals drain in the same order.** Each disk respects its own capacity. There is no priority setting.
5. **Removing a disk needs no overflow handling and never shifts other disks.** Its slot becomes empty and its items leave the network with it. Moving a hub to another network moves the whole hub record and all its disks.
6. **Item identity is item plus data components.** Stored keys are normalized to count 1. Counts are stored separately and may exceed 64.
7. **Disk capacity is stored in the disk record.** It is not derived only from the current tier table, so old disks stay readable if tiers change.
8. **All saved data uses codecs and all payloads use `StreamCodec`.**
9. **Disks are not owner-locked.** Anyone holding a disk can install it and read its contents. Hub network access is checked separately from disk contents.
10. **26.3 APIs only.** Use official Mojang names, `extractRenderState` and `GuiGraphicsExtractor` for screens, and the 26.3 `TextInputManager` rules for custom text widgets.

## Data model

```text
DiskRecord      capacity: int, items: list of (ItemStack count 1, count int)
NetworkRecord   id: UUID, optional owner, optional name, color key (default white), access map<player UUID, role>
HubRecord       id: UUID, optional bound_network: UUID, disks: sorted map<slot index, ItemStack>
DiskStore       one SavedData entry with disk records keyed by disk UUID, network records
                keyed by network UUID and hub records keyed by hub UUID, plus derived
                network-to-hubs and disk-to-hub lookups rebuilt on load
HubBlockEntity  hub_id: UUID only
Access point    block entity persists bound_network, binder UUID, one insert stack and optional normalized count-1 ghost filter
Terminal item   bound_network: optional UUID component, cached network name and color for tooltip
Manager menu    no block entity or saved state; tied to block position and closes when the block is removed
DiskSummary     derived component(capacity, stored) for tooltips
GridPage        entries: (ItemStack count 1, total count), paging, query, totals
Aggregate view  computed on demand across bound hubs' installed disks (server cache deferred)
```

### Disks and tiers

- A disk item carries the `dekubs_storage:disk_id` data component with a UUID.
- A tier definition is an entry with an ID, capacity, item and display name. V1 registers five tiers: 1,000, 5,000, 25,000, 100,000 and 250,000 items. Adding more tiers is additive and does not touch storage logic.
- Capacity counts total individual items. There is no per-disk item type limit.
- A `DiskRecord` stores capacity and item entries. It has no owner field.
- Empty records can be created lazily on first use and are removed when their disk leaves a hub while empty.
- A non-empty `DiskRecord` for a disk item that is later destroyed stays in saved data until an admin removes it. This is a known trade-off of the single-store design and acceptable for a small server.

### Recipes and upgrades

- The Storage Hub, Network Manager, the Storage Chip part and the tier 1 disk use shaped recipes. The Network Manager recipe is `IRI / IGI / IRI` with iron ingots, redstone dust and a gold ingot, and unlocks on gold ingot.
- Tier 2 through tier 5 disks use the `dekubs_storage:disk_upgrade` custom crafting recipe. Its shape is a 3x3 ring of the next material around the previous tier disk.
- The upgrade result copies the source disk item's component patch, so `disk_id`, custom name and other components carry over to the new tier. The recipe preview updates `disk_summary` only; it never touches saved data.
- When the crafted result is actually taken, `DiskItem.onCraftedPostProcess` raises the existing `DiskRecord` capacity to the new tier without moving or rewriting its items. Fresh disks without a `disk_id` get their record and tier capacity on first install as usual.
- Recipe unlock advancements exist for all seven recipes. The custom recipe serializer is registered in common init and synchronized with Fabric's recipe sync API so clients and recipe viewers can decode it.

### Why world-level saved data

Storing disk contents, networks and hubs in world-level `SavedData` instead of inside block entities has three benefits:

- Disks keep their contents when removed and moved to another hub.
- Hubs keep their disks when moved to another network, and networks outlive their hubs.
- The wireless terminal and wireless access point can access the data even when every hub chunk is unloaded.
- One place owns the item counts, which makes duplication bugs much less likely.

### Storage Hub block entity

- Stores only its hub ID. The hub's optional bound network and sorted map from fixed slot index to installed disk stack live in the `HubRecord` in saved data. Totals and aggregates are derived at runtime, not persisted.
- The hub item is always plain and unbound. Placing any hub item creates an unbound hub and its `HubRecord`. Command-placed hubs such as `/setblock` are also just unbound hubs; their hub ID and `HubRecord` are created lazily on first server access, including interaction, menu open or load. There is no ownerless inert state.
- Installed disks are saved in the hub record as sparse `(slot, disk)` entries, so removing one disk leaves a hole instead of shifting the others. A hub keeps only its own disks; each disk can be installed in at most one hub.
- The bay has 18 fixed slots per page and always keeps one empty trailing page after the last occupied page, so a disk can be placed on the next page even when earlier pages have holes. Removing the last disk on a higher page removes the old trailing page.
- A network's storage resolves through its bound hubs in sorted hub UUID order, then each hub's disks in ascending slot order. Network-ID-only entry points for deposit, take, aggregate, summary and endpoint use work without any hub chunk loaded.
- A hub's disk bay is usable while unbound. Installing a disk into a bound hub adds its capacity and items to that network immediately. Moving a hub to another network moves the whole `HubRecord` and all its disks; other hubs and their disks are untouched. Both old and new networks refresh live.
- The Storage Hub, Wireless Access Point and Network Manager require an iron pickaxe or better to drop and are in the `mineable/pickaxe` and `needs_iron_tool` block tags. Their block properties use `requiresCorrectToolForDrops()`.
- Breaking a hub removes its `HubRecord` and drops the plain unbound block item plus every installed disk as items. The disks keep their contents. Other hubs on the network stay intact. Non-empty disk records remain as orphans until cleaned up. Normal break and network delete never create orphan hub records; abnormal removal without the normal callback can leave an orphan hub record, accepted for now like orphan disk records.
- A bound hub can only be broken by the current network's owner in survival or adventure. Non-owner break attempts are refused and leave the hub, network and disks unchanged. Creative-mode players and admin commands bypass the guard. Unbound hubs can be broken by any player. Explosions and other non-player removal follow vanilla behavior and still run normal drop cleanup.
- Only valid storage disks can be installed. A disk already installed in another hub is refused, checked by disk UUID. A missing disk UUID is assigned server-side on first install. Right-clicking a hub with a disk installs it into the first free slot; sneak-right-clicking with an empty hand removes the highest occupied slot. These direct disk actions are owner-only on a bound hub and open to any player on an unbound hub.
- Creative-mode copies of a disk item share a disk UUID and therefore share one record. Regenerating the UUID on creative clone is a possible later safeguard.

## Screen and menu

The screen uses an `AbstractContainerMenu` and `AbstractContainerScreen` pair:

- Menu slots handle the player inventory, including normal click, drag and shift-click behavior.
- The storage grid, disk bay, search bar, sorting and paging are custom screen elements driven by server-sent pages. The disk bay shows only the local hub's disks when opened from a hub.
- All hubs open a screen, bound or not:
  - An unbound hub opens a default screen. The network bar shows "Not connected" with a connect action. The local disk bay is fully usable. The storage grid shows a connect prompt and storage actions are disabled while the crafting grid stays usable with the player inventory. Any player can open and use an unbound hub, break it and bind it to a network they have access to.
  - A bound hub opens only for players with network access. Shared `FULL` players can use the network storage and crafting grid, but cannot install, swap or remove disks, change or disconnect the hub's network, or break the hub. Only the current network's owner sees live disk bay controls and the change-network action.
- Every endpoint uses the same network picker: hub, terminal and access point screens open it as a shared client screen. It lists networks the player owns or is shared on, sorted by display name case-insensitive then UUID, paged at 8 entries per page, each row carrying name, role and color swatch, plus "Create new network" and a disconnect action when the endpoint is bound. Any endpoint picker can create a network; the creator becomes owner and the endpoint binds immediately. Binding an unbound hub closes the picker and opens the bound hub main screen. Changing or disconnecting a hub reopens the hub screen in the new bound or unbound state.
- The Network Manager block opens a separate shared-style manager screen through a zero-slot menu tied to its block position. It lists networks the player owns or is shared on with name, color swatch, role, bound hub count, installed disk count and stored and total capacity, sorted and paged at 8 entries per page. Every open always starts on the default list; no selection persists on the block and each player has an independent view. Row actions rename, set color and delete are transient state for the clicked row. Create has no confirmation; delete has a confirmation that endpoints will disconnect. The manager screen closes when the block is removed. Manager rows refresh live on structural and storage changes, and a viewer losing access simply loses that row while the screen stays open.
- Disk bay actions and grid actions are custom payloads:
  - Disk bay actions target the hub ID. Storage, take, deposit and crafting actions target the network ID and are rejected while unbound.
  - Pick up a disk from the player inventory onto the cursor, then click an empty bay cell to install it in that exact slot. Clicking an occupied cell with a disk on the cursor swaps the two disks.
  - Clicking an installed disk with an empty cursor picks it up onto the cursor. Shift-clicking an installed disk quick-moves it into the player inventory, refusing with an inventory-full error and leaving the disk installed when no slot is free. Closing the screen returns or drops any carried disk through vanilla `AbstractContainerMenu.removed`.
  - Shift-clicking a player inventory disk follows the menu's quick-move path and installs it into the first free slot.
  - Shift-clicking a player inventory stack deposits it into the network.
  - Holding shift and dragging the left mouse button across player inventory slots sends the same quick-move action for each slot crossed, so stacks deposit or disks install along the drag path without relying on Inventory Profiles Next.
  - Clicking a grid entry picks up items onto the carried cursor (left click a stack, right click one). Shift-clicking a grid entry quick-moves as much as fits into free inventory space and leaves the rest in storage. When no space is available it refuses with an inventory-full error and takes nothing. The server clamps against cursor or inventory capacity, item max stack size and stored count. Quick-move actions never drop overflow on the ground.
  - Clicking the storage grid while carrying a stack deposits the carried stack into the network (right click deposits one), leaving any remainder on the cursor if the network fills. When the cursor already holds the same item as a clicked grid entry, right-click adds one more to the cursor instead of depositing (up to max stack size); left-click still deposits the carried stack.
- The search bar is a vanilla `EditBox` so text focus and input work correctly on 26.3. Any custom text widget must notify `TextInputManager` when focus changes. Plain queries match item display name or item ID; a query starting with `@` matches the item namespace, so `@dekubs` finds items from `dekubs_storage`.
- The sort button cycles four modes: Name A-Z, Name Z-A, Count high-low and Count low-high. The last sort mode is remembered in `config/dekubs_storage-client.json` when `rememberSortMode` is enabled.
- A Deposit button on the search row deposits the player's 27 main inventory slots into the network. Hotbar and offhand are never touched. When Inventory Profiles Next is installed, slots locked in IPN are skipped; the client sends a bounded skip mask with the request. The open terminal item is also skipped. Leftovers stay in their inventory slots and the server remains authoritative.
- The bottom status line shows a color swatch and `Network: <name>` in white on a dark plate using the client network name cache when no error is active; errors temporarily replace it. An unbound hub shows `Not connected`. The access point screen shows the same swatch and label under its title. Long names are trimmed with an ellipsis to fit the screen width.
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

The wireless terminal uses a separate screen with no disk bay. It keeps the same storage grid, search, sorting, paging, capacity readout, player inventory, 3x3 crafting grid, recipe book, viewer support and a change-network action inside a narrower logical texture. Disk bay controls and actions are only present on the hub screen. Both screens share the storage and crafting menu and screen logic through common base classes, and both use the same fit-to-viewport scaling and physical-coordinate overlay rules.

## Networking and server authority

All custom messages are Fabric custom payloads registered in the common initializer, with client handlers in the client initializer.

Client to server requests include:

- State requests with optional network ID and hub ID, request ID, query, grid page, disk page and sort mode. Hub state requests target the hub ID; terminal state requests target the network ID. Unbound hub state includes the local disk bay.
- Take requests with network ID, item key, requested amount and named mode (`CURSOR` or `QUICK_MOVE`). Left click requests a stack amount and right click requests one; the server clamps to cursor capacity or the item's real max stack size and the stored count. No raw mouse button is trusted or sent.
- Deposit carried requests with network ID and amount; the server reads the carried stack and clamps to its count and available network space.
- Deposit inventory requests with network ID and a bounded 27-bit main-inventory skip mask from IPN locks; the server loops only main inventory slots, skips masked slots and the open terminal guard, and leaves leftovers in place.
- Manager list requests with page number; manager create, rename (network ID and bounded name), color (network ID and bounded palette key) and delete (network ID) requests. All require an open valid manager menu, and rename, color and delete require network ownership. Create returns the new network in the pushed list; delete refuses with a clear error while any disk is installed in the network's hubs. Create has no confirmation; delete has a confirmation on the screen.
- Share list requests with network ID; share add requests with network ID and a bounded player name; share remove requests with network ID and player UUID. All require an open matching storage menu and network ownership, and return a refreshed share list. Network rename is no longer on the share screen.
- Install disk requests with hub ID and target slot index; the server reads the carried stack and installs or swaps at that slot. Remove disk requests with hub ID, disk UUID and named mode (`CURSOR` or `QUICK_MOVE`). Both require the local hub record and, on a bound hub, the network owner.
- Fill recipe requests with optional network ID (absent for an unbound hub), recipe identifier and a max-craft flag. The server validates the menu and recipe, plans ingredient pulls from network storage first and player inventory second, and fills the grid atomically or returns a missing-ingredient error. On an unbound hub the fill uses the player inventory only.
- Viewer item page requests with network ID, request ID and page number. The server returns bounded pages of all unfiltered aggregated items so viewers and the recipe book can preview recipes using network contents.
- Open terminal requests with no fields, sent by the client key bind (default V, registered in category `dekubs_storage:main` with `KeyMappingContext.IN_GAME`) when the selected slot, offhand or main inventory holds a bound terminal. The server finds the same slot, validates access and opens the terminal menu through the item's normal open path.
- Network picker requests: paged accessible network list requests, create network, disconnect endpoint, and select network for a hub block position, held terminal slot or access point block position. Every action is server-validated for bounds, endpoint identity, access to the target network, and owner or recorded-binder rules when changing a bound endpoint.
- Access point filter requests with block position and optional item stack (empty clears). The stack uses the untrusted optional item codec, is normalized to count 1, and is checked against the level's enabled features. The server requires an open valid access point menu at that position, stores or clears the filter on the block entity, and syncs the current filter to every valid open access point viewer at that position.
- Server config requests with no fields, and server config update requests with max shared players, the live refresh toggle and the live refresh interval. Requests return the current server settings. Updates require the integrated server host or `Permissions.COMMANDS_GAMEMASTER` (permission level 2); the server clamps every value, saves its server file, applies the change live and broadcasts the updated settings to all connected clients.

Shared storage, crafting and share requests serve both the hub and terminal menus. Disk bay requests are accepted only from the hub menu and target the hub ID.

Server to client messages include:

- Bounded state snapshots with optional hub ID and network ID, optional network name, unbound flag, request ID echo, query, sort, accepted pages, disk bay page count, grid entries, disk bay entries with slot positions, total entries, stored capacity, total capacity, share and hub management permissions. Grid entries are capped at 72 and disk bay entries at 18. Terminal menus send an empty disk bay list.
- Live refresh: storage mutations mark the affected network or networks changed, including both old and new networks when a hub moves or an endpoint rebinds. The server sends a fresh state snapshot to players with a matching open storage menu at a bounded tick interval. Changes are coalesced while waiting for the interval; idle menus receive no packets.
- Network names and colors for the client tooltip cache, sent on join and after any create, rename, recolor or delete.
- Manager list pages with bounded rows (network ID, bounded name, color key, bounded role, hub count, disk count, stored and capacity) and manager action results. Structural manager changes push updated rows to every open valid manager screen; storage changes refresh rows through the live refresh tick path.
- Share list responses with network ID, custom network name, bounded shared-player entries and an error or status code.
- Network picker list pages with bounded name, role and color rows, picker action results, and an open-picker message for unbound terminals.
- Bounded viewer item pages with request ID echo, page numbers, total pages, totals and at most 72 grid entries.
- Action results with success flag, error code and optional network or hub target.
- Access point filter state with block position and optional item stack for open access point screens and menus, including the initial state in access point opening data.
- Server settings with max shared players, live refresh toggle, live refresh interval and a per-player `canEditServerConfig` flag. They are sent on join, on config screen request and after every accepted change, with the edit flag recomputed for each player from integrated server host status or permission level 2.

Server checks for every request:

- The player still has a valid hub, terminal or access point menu for the requested target. A bound hub menu requires current network access; an unbound hub menu works for any player. Terminal menus require the same opening slot to still hold a terminal bound to the menu's network. Access point menus require the block binding to match and current network access when bound.
- Hub disk bay actions require the local hub record and, on a bound hub, network ownership. Unbound hub disk bay actions work for any player.
- Storage, take, deposit, crafting and share actions require a bound network, the network to exist and the player to own or have the `FULL` role on the access map.
- Picker selections validate the endpoint block or item slot, target network access, and current owner or recorded-binder rules for changing a bound endpoint.
- Manager actions require an open valid manager menu, network existence, ownership for rename, color and delete, bounded names and palette keys, and no installed disks for delete.
- Server config updates require the integrated server host or permission level 2, and values are clamped before saving and applying.
- The network exists and query, page and indexes are within bounds.
- Requested amounts are positive and bounded.

The server never trusts client counts, item data or derived totals. Item keys from the client are normalized stacks with count 1, and the server re-derives the stored data. Search requests use a short 50 ms client debounce so filtering feels near instant while avoiding a packet for every keystroke in the same tick. Paged responses keep payload size bounded regardless of network size.

The server recomputes aggregation and network summary from the bound hubs' installed disks on every state request and mutation sync, storing no server aggregate cache. The client keeps only the last bounded page snapshot. This is a deliberate shortcut to revisit if profiling shows scanning disk lists is noticeable; when a server aggregate cache is added, invalidate it on bind, unbind, install, remove, deposit, take and load.

## Ownership and sharing

- Networks default to owner-only, and the owner can add shared `FULL` players from the sharing screen. Shared players can use bound hub storage and crafting, bound terminals and bound access points, and can break bound access points. Only the owner can manage shares, rename or recolor a network, delete a network, use a bound hub's local disk bay, change a bound hub's network or break a bound hub. Network creation, rename, color and delete live on the Network Manager block, which anyone can open.
- Unbound hubs and access points are open infrastructure. Any player can open them, use an unbound hub's local disk bay, break them and bind them to a network they have access to. Bound hubs reject players without access.
- The network picker lets any player bind, rebind or disconnect their own terminal item to any network they have access to. A bound access point can only be changed or disconnected by the current network owner or the player recorded as its binder. Any player with access to a network can bind an unbound access point.
- Installing a disk that is already installed in any hub is refused with a message. Creative-mode copies of a disk share its UUID and record; isolating copies is not planned for V1.
- Deposits on a network with no installed disks report "No storage disks installed". A full network reports "Not enough free storage space". Quick-move actions refuse with an inventory-full message instead of dropping overflow.
- Uninstalled disk records can be inspected with `/dekubs_storage orphans list` and deleted with `/dekubs_storage orphans delete <uuid>`, both requiring gamemaster permission. Typing the full UUID is the confirmation. Deleting a record while a matching disk item still exists means that item starts empty on its next install. There is no automatic prune, because a disk in a chest or unloaded chunk is indistinguishable from a destroyed disk. Disks installed in unbound hubs are still installed and are not listed as orphans.
- `/dekubs_storage networks list` lists existing network records with UUID, owner, display name, bound hub count and each bound hub's disk slots. `/dekubs_storage networks delete <uuid>` removes a network record by UUID, clears its hub bindings while keeping installed disks in those hubs, and leaves non-empty disk records in place. Terminal and access point bindings to the deleted network self-clear on next use or open; stale tooltips until then are accepted.
- The network record includes an access map from player UUID to role, an optional custom name and a color key from the fixed 16-color palette (`white`, `orange`, `magenta`, `light_blue`, `yellow`, `lime`, `pink`, `gray`, `light_gray`, `cyan`, `purple`, `blue`, `brown`, `green`, `red`, `black`; default and fallback `white`). Colors are UI metadata stored as stable keys with fixed RGB values. They render as colored text, swatches and accents and never create per-color item or block IDs or texture variants. Colors appear in terminal item tooltips, network pickers, manager rows, hub, terminal and access point network labels, and the optional Jade and WTHIT overlays. Hub and access point block items do not show network state. Optional terminal icon tint is deferred; it can be added with a client item color provider reading the cached color component without changing item IDs.
- Owners manage shares with the Share button on the hub or terminal screen, which opens a small sharing screen for adding players by name and removing them. Rename, recolor and delete live on the Network Manager block. Rename is owner-only, bounded in length, and an empty name resets to the translated default. Shared players get the `FULL` role, which shares storage, crafting and endpoint use; sharing management, rename, recolor, delete, hub disk bay management, hub network changes and bound hub breaking remain owner-only.
- Manager delete is refused while any disk is installed in the network's hubs and succeeds for an empty network, clearing its hub bindings; terminal and access point bindings self-clear on next use or open and stale tooltips until then are accepted. The admin command `/dekubs_storage networks delete <uuid>` keeps its bypass behavior and leaves installed disks in those hubs locally. Manager delete shows a confirmation that endpoints will disconnect; create has no confirmation. Admin command output changes such as showing color or per-hub disks in `networks list` are deferred to pre-release command polish.
- The server sends a full map of existing network UUIDs, custom names and color keys to clients on join and after each create, rename, recolor or delete. The client keeps this bounded cache (512 entries) to resolve bound terminal tooltips and endpoint labels by network UUID, falling back to the cached item components if the network is not present, then to the default name and white. Terminal items cache `bound_network_color` alongside `bound_network_name` on bind or change; tooltip fallback order is live client cache, then cached components, then default name and white. Renamed and recolored networks therefore update tooltips and labels without rebinding, and manager and picker lists use their own paged payloads rather than the global cache. Hub and access point block items do not show network state. A deleted network keeps its last known name and color in the cache until the client relogs.

## Post-V1 features

The features in this section are implemented in the current pre-release.

### Crafting grid and recipe viewers

- The hub screen and the wireless terminal screen each have a 3x3 grid of real crafting slots and a result slot below the storage grid. Their shared menu base extends `AbstractCraftingMenu` with slot order result 0, crafting grid 1 to 9 and player inventory 10 to 45. The hub panel layout is 248 x 348 with the crafting area below the storage grid and the player inventory in the lower left under the grid; the terminal screen keeps the same rows inside a narrower panel without the disk bay.
- Serving a recipe fill means: validate the open storage menu and network access, validate the recipe ID, plan ingredient pulls from network storage first and from the player inventory second, clear the previous grid safely, then place the planned items. Normal fill places one item per recipe slot; max fill (recipe book shift-click, EMI shift-click, JEI max transfer, REI stacked crafting) repeats the one-craft plan up to 64 times or each ingredient's stack limit while grid stacks can merge. Missing ingredients are rejected before any grid or storage mutation. After a craft result is taken, the grid is consumed and leftovers return to network storage first, then player inventory, then drop.
- On an unbound hub, recipe book placement, viewer fill and manual crafting stay usable with the player inventory while network storage actions are disabled.
- Recipe viewers send the recipe ID to the server rather than sending item lists. The server uses its authoritative storage state. The client synced a bounded, paged copy of all aggregated network items for previews, refreshed on screen open and after storage changes.
- Both storage menus implement the recipe book placement hooks (`handlePlacement`, `fillCraftSlotsStackedContents`, `getRecipeBookType`) and use the same server fill path. Both screens show the vanilla recipe book as a physical-coordinate overlay with ghost recipe items aligned to the scaled crafting slots. The panel is anchored to the left of the screen when the viewport has room for the 147 pixel panel plus 30 pixels of tabs, with the old centered overlay as the fallback on narrow viewports; hover and click checks use the same origin.
- EMI uses the PF-EMI community port on 26.3, which keeps mod ID `emi`, the `emi` plugin entrypoint and `dev.emi.emi.api` classes. Its built-in `StandardRecipeHandler` only sees real menu slots, so the mod provides a custom `EmiRecipeHandler` that builds its inventory from network contents plus the player inventory and sends the server fill request on craft.
- JEI and REI use their own client transfer handlers, with network-aware preview showing missing ingredients and a server fill request on transfer.
- Viewer plugins register the hub and the wireless terminal as crafting stations or catalysts and mark the crafting area as a recipe area on both screens. EMI also registers screen bounds providers, exclusion areas and stack providers; JEI registers clickable recipe areas and extra GUI areas; REI registers focused stack providers, dynamic click areas and exclusion zones.
- EMI (PF-EMI), JEI and REI are compile-only dependencies (`clientCompileOnly`, not bundled). They are isolated by viewer, never required at runtime, and not listed as hard dependencies in `fabric.mod.json`.

### Network records and per-hub disks

The long-term network direction is inspired by Flux Networks: a network is a persistent logical object, and blocks and items are endpoints that refer to it by UUID. The network record and per-hub disk model is implemented in the current pre-release.

- One server-wide saved-data entry holds disk records keyed by disk UUID, `NetworkRecord` entries keyed by network UUID and `HubRecord` entries keyed by hub UUID, so disk, network and hub changes save and load together. Reverse indices from network to bound hubs and from disk to hub are rebuilt in memory on load.
- Each `NetworkRecord` has `id` (network UUID), optional `owner`, optional custom `name` (absent means the translated default; renaming stores custom text here) and an `access` map from player UUID to role (empty by default, with full-use sharing stored as `FULL` entries and more roles possible without changing the save layout). Installed disks are no longer stored on the network.
- Each `HubRecord` has `id` (hub UUID), optional `bound_network` and fixed sparse `(slot, disk stack)` entries with holes preserved. The full disk stack lives in the hub record so endpoints can render a hub's disk bay and drop its disks while the hub chunk is unloaded. Fields such as hub position, endpoint lists, colors or timestamps are not stored.
- The hub block entity keeps only its hub ID. Normal placement creates an unbound hub record; command-placed hubs create theirs lazily on first server access. Breaking a hub removes its hub record and drops its own disks while other hubs and the network stay intact.
- Endpoints resolve a network by UUID, not by block position, so bound terminals and access points work while hub chunks are unloaded and across dimensions. Endpoints are the Storage Hub (local disk bay and network anchor), the wireless terminal and the wireless access point, which also exposes the filtered automation interface.
- `DiskStore` operations resolve a network's installed disks through its bound hubs in sorted hub UUID order, then disk slot order. Hub disk bay methods act on a hub ID and work while the hub is unbound.
- Access checks read the network record (owner or shared `FULL` role) at use time. Unbound hubs and access points are open infrastructure. Multiple hubs can share one network; channels, passwords, public networks, chunk loading and network-to-network links remain out of scope.
- Sharing add and remove are managed from the Share button on the hub and terminal screens. Network creation, rename, color and delete are managed at the Network Manager block, which lists accessible networks with live hub and disk counts and stored and total capacity.
- No save migration is needed while the mod has no permanent worlds, so the saved-data shape can change freely.

### Wireless terminal

An item that stores a bound network UUID as a `dekubs_storage:bound_network` data component plus a cached network display name as a fallback for its tooltip. Terminal items carry their own binding and start unbound. Owner and access stay on the network record, not on the item. There is no shift-right-click hub binding; any player can bind, rebind or disconnect their own terminal from its network picker to any network they have access to.

Using an unbound terminal opens the shared network picker instead of refusing. Using a bound terminal opens a separate storage-only screen backed by that network UUID in saved data instead of a block position, so it works anywhere, in any dimension and while every hub chunk is unloaded. A terminal whose network no longer exists clears its binding and opens the picker on next use; stale tooltips until then are accepted. A client key bind (default V) in the `dekubs_storage:main` category sends an `OpenTerminalPayload`; the server finds the selected, offhand or first bound terminal in the player inventory, validates access and opens the same menu, with the open-terminal deposit guard tied to the found slot.

An unconnected terminal's tooltip shows that it is not connected and hints to use it to choose a network. A connected terminal's tooltip shows the current network name from the client name cache, falling back to the network name cached on the item at bind time.

The terminal screen is not the hub screen. It has the storage grid, search, sorting, paging, capacity readout, player inventory, a change-network action and the same 3x3 crafting grid with recipe book and recipe viewer transfer, but no disk bay, disk paging, disk tooltips or disk actions. Disks are ordinary storable items to the terminal, so shift-clicking a disk deposits it into storage instead of installing it. The hub and terminal share storage and crafting logic through common menu and screen base classes and reuse the existing storage and crafting payloads; disk bay payloads remain hub-only and target the hub ID. Binding or changing a terminal updates its components, cached name and client cache. Rebinding an open terminal closes the old menu and reopens the terminal screen on the new network. Disconnecting an open terminal closes the menu and opens the picker. Server menu validity requires the same validated opening slot to still hold a terminal bound to the menu network and current network access, so moving the terminal out of the slot, removing it, losing access or deleting the network closes the screen.

### Wireless access point

A second placeable block that inserts items into and extracts filtered items from a bound network from anywhere in any dimension:

- The access point block item is a plain, stackable, unbound block item with no network tooltip state. Binding lives on the placed block. Shift-right-click hub binding is removed.
- Any player can open an unbound access point. Its screen shows "Not connected", a connect action and a hint instead of the insert label; the insert slot is inactive until bound. Any player with access to a target network can bind it, and the acting player is recorded as the binder. A bound access point screen shows the network name, the insert area and a change-network action only for the network owner or recorded binder.
- The block entity persists its bound network, binder UUID, insert-slot stack and optional normalized count-1 ghost filter locally. The filter keeps item components, is not part of the insert container, is never consumed and survives rebinding or disconnecting. It does not expose binding as implicit item components. Breaking it drops the plain unbound item through the loot table, and any leftover insert-slot stack drops separately; the ghost filter item is never dropped. A WAP whose network no longer exists clears its binding on next open or interaction; automation returns 0 until then.
- Networking is addressed by UUID, with the network name used only for display. Coordinates and names are not lookup keys, so unloaded chunks, hub moves and rebuilds do not cause accidental rebinding.
- The screen is 176 x 166 with the player inventory, one insert slot and one ghost filter slot. Inserting a stack, clicking with a carried stack or shift-clicking into the insert slot deposits into the network, and any partial or full leftovers stay in the insert slot. Shift-clicking leftovers in the insert slot moves them back to the player inventory. Left click or right click the ghost filter slot with a carried stack to set the filter to that item, or with an empty cursor to clear it; shift-clicking a player inventory stack quick-sets the filter without moving the stack. Dragging a recipe ingredient from EMI, JEI or REI onto the filter slot sets it too. The slot draws the filtered item and a tooltip with its name and the clear hint. The placed block also exposes the filtered automation storage described below.
- Access is checked against the network owner or a shared `FULL` user when opening and while the menu is open. Setting or clearing the filter is allowed whenever the access point menu is open and valid, including on an unbound access point. A bound access point can only be broken by the owner or a shared `FULL` player in survival or adventure; unbound access points can be broken by any player. Creative-mode players and admin commands bypass the guard. Automation validates that the recorded binder still has access to the bound network, so revoking a share stops that player's automation.
- The recipe is shaped `IRI / CEC / IRI` with iron ingots, redstone dust, Storage Chips and an Eye of Ender.

### Network Manager and colors

- The Network Manager is a fourth craftable block with a facing front texture and no block entity or persisted state. It has its own menu tied to the block position and closes when the block is removed. Anyone can open it, break it and create a network; it drops a plain manager item with no break guard.
- The recipe is shaped `IRI / IGI / IRI` with iron ingots, redstone dust and a gold ingot, unlocks on gold ingot, and needs no nether items.
- The manager screen lists accessible networks with color swatch, name, role, bound hub count, installed disk count, stored count and total capacity, sorted by display name case-insensitive then UUID and paged at 8 entries per page. The list always opens on the default screen; no selection persists on the block. Create has no confirmation; delete has a confirmation that endpoints will disconnect.
- Owner-only rename (bounded, empty resets to default), color selection from the 16-color palette and delete are server-validated. Delete refuses while any installed disk exists anywhere in the network's hubs; deleting an empty network clears hub bindings and leaves endpoint bindings to self-clear on next use or open. Admin commands keep their own delete bypass.
- Rename, recolor, create and delete broadcast updated manager rows and network name/color sync. Open manager rows also refresh on share add/remove, hub bind/unbind, disk install/remove and storage changes; a viewer who loses access loses that row, while the screen stays open with remaining rows or the empty list.

### Automation

The Wireless Access Point is the only automation interface. It exposes a Fabric Transfer API `Storage<ItemVariant>` on all sides, implementing both insertion and filtered extraction. The Storage Hub has no automation storage and remains the main block and disk bay.

- Insertion is unfiltered and keeps the existing capacity accounting against the network summary and pending deposits. It stays transactional and deposits on final commit; leftovers stay in the hopper or pipe. It validates that the access point is bound, the network exists and the recorded binder still has access to it, returning 0 otherwise.
- Extraction is allowed only when a ghost filter exists and the requested variant matches it exactly by item plus data components. An empty filter means extraction returns 0 and the storage exposes no view, so an untouched access point never drains a network.
- Extraction is virtual and non-stocking, with no buffer or stock target. During a transaction it reserves against committed matching items minus pending extraction reservations; pending deposits in the same transaction are not extractable until commit. Final commit applies reservations through `DiskStore.take`, which marks the network changed so open storage screens refresh live, then applies pending deposits. Aborted transactions restore both reservations and deposits and leave storage unchanged.
- Storage view iteration exposes one virtual `StorageView` with the filter variant as resource and available committed count minus pending reservations as amount only while the filter exists, the network and binder access are valid and a matching item is stored.
- `DiskStore` keeps a transient version counter bumped on every saved-data mutation, and the access point block entity keeps a transient local revision bumped on filter and binding changes. The storage view version combines both so automation can observe filter, binding, access and stored-count changes. The version is never queried inside a transaction.

## Optional Jade and WTHIT overlays

- Overlay data is built by a shared read-only `NetworkOverlayData` class in `compat.overlay`. It reads `DiskStore.getHub`, `DiskStore.getNetwork` and `DiskStore.summary` without calling `ensureHubRecord`, `ensureHubId`, `ensureValidBinding` or any mutator. A missing hub, missing network or stale binding displays as unconnected without changing saved data.
- The shared tag uses namespaced keys `dekubs_storage:connected`, `dekubs_storage:name` (only for a custom name), `dekubs_storage:color` (the `NetworkColor` id, invalid values fall back to white), `dekubs_storage:stored` and `dekubs_storage:capacity`. An absent `connected` key produces no overlay lines; a present `connected = false` produces the unconnected line.
- Jade uses a common server data provider registered for the hub and access point block classes and a client block component registered for the hub and access point blocks. Both use the UID `dekubs_storage:overlay`. The plugin entrypoint lives in the common source set because Jade resolves `jade` entrypoints on dedicated servers; client registration is delegated to the client source provider only on the physical client. The plugin is registered under `entrypoints.jade`.
- WTHIT uses `waila_plugins.json` with plugin id `dekubs_storage:overlay`, side `*`, and separate common and client entrypoints. The common plugin registers block entity data providers for the hub and access point, and the client plugin registers body components for the hub and access point blocks. WTHIT requires BadPackets at runtime; neither WTHIT nor BadPackets is a build dependency of this mod.
- Hub and access point overlays show the network swatch and display name; the hub also shows `gui.dekubs_storage.capacity` with formatted stored and total counts. Unbound hubs and access points show only `gui.dekubs_storage.not_connected`. The access point overlay never shows the ghost filter, binder or capacity. The Network Manager has no custom overlay lines. No local disk counts, hub counts or click actions are shown.
- Both mods are `compileOnly` and `clientCompileOnly` (Jade uses the full jar; WTHIT uses its API jar from `maven4.bai.lol`). Their API packages are rejected by `scripts/verify-jar.sh` and are never shaded. No runtime dependency is declared in `fabric.mod.json` for either mod.

## Sounds and advancements

- Sound cues use vanilla `SoundEvents` only, with no new sound assets. Cues are limited to disk install and disk remove; deposit and withdraw cues were removed after owner feedback because they become repetitive, and block placement uses the vanilla block sound. There are no custom cues for deposit, withdraw, binding, manager actions, rename, color, deny or error.
- The server sends a clientbound `PlaySoundCuePayload` with a `SoundCue` enum id to the acting player only, after the action succeeds and only when amount actually moved. The client receiver checks `soundsEnabled` in `config/dekubs_storage-client.json` (default true), applies a per-cue throttle and plays the vanilla sound through `SimpleSoundInstance.forUI` and `SoundManager.play`. Vanilla sound packets are not used because the client config cannot suppress them.
- The visible advancement tree lives under `data/dekubs_storage/advancement/` with shared titles in `en_us.json` and the vanilla `stone` background on the root. Recipe unlock advancements remain separate under `advancement/recipes/`.
- Vanilla triggers cover obtaining the Storage Hub (`inventory_changed`) and placing it (`placed_block`). Custom `SimpleCriterionTrigger` triggers under the `dekubs_storage` namespace cover network connect or create, network share, crafting using network storage, terminal bind, terminal use, access point bind and disk install. They register in `BuiltInRegistries.TRIGGER_TYPES` during common initialization and fire from the existing server success paths; no mixins are used.
- Crafting from network storage is detected with a transient menu flag set only when `fillCraftingGrid` pulls at least one ingredient from `DiskStore` and cleared when the grid changes or the menu closes. Taking a result fires the custom craft trigger when that flag is set; the vanilla `recipe_crafted` trigger cannot tell where ingredients came from.

## Configuration

- Client settings live in `config/dekubs_storage-client.json`: `soundsEnabled` (default true), `rememberSortMode` (default true) and `lastSortMode` (default `NAME_ASC`). They load on the client, and Mod Menu edits apply immediately because runtime code reads the current `ClientConfig` values.
- Server settings live in `config/dekubs_storage-server.json`: `maxSharedPlayers` (default 64, range 1 to 256), `liveRefreshEnabled` (default true) and `liveRefreshIntervalTicks` (default 5, range 1 to 200). They load on the server. The integrated server reads the same server file path as a dedicated server, separately from the client file.
- There is no common config file and no shared setting. The old single `config/dekubs_storage.json` is ignored with no migration because no permanent worlds rely on it. Missing or corrupt files fall back to defaults, and out-of-range values are clamped.
- The server sends `ServerConfigPayload` on player join, on config screen request and after every accepted change. The payload carries the three server values and a per-player `canEditServerConfig` flag, computed from `server.isSingleplayerOwner(player.nameAndId())` or `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`. A server config update is rechecked on the server, clamped, saved, applied live and broadcast to all connected players as per-player payloads.
- The optional Mod Menu screen shows client settings always and server settings by context. At the title screen or in a local world it edits `config/dekubs_storage-server.json` locally and reloads the integrated server config when one is running, broadcasting the change. On a remote or dedicated server it shows the synced server values; the integrated server host or a permission level 2 player can edit them through the validated update payload, while regular players see read-only values with a note. Settings screen visual restyle remains deferred.
- Manual file edits apply on the next client or server start. Mod Menu client edits apply immediately, and accepted server edits apply live on the server. There is no hot reload command for manual dedicated server file edits.

## Compatibility

- Minecraft 26.3, Java 25, Fabric Loader and Fabric API. Fabric API is the only required mod dependency.
- Official Mojang mappings only.
- Every player runs Fabric Loader, Fabric API and the same mod jar, on clients and on the server.
- Optional recipe viewer integrations must never cause class loading failures when the viewer is absent.
- Optional Jade `26.3.5+fabric` and WTHIT `fabric-21.1.0` (with BadPackets `fabric-0.12.3` at runtime) overlays are compile-only and isolated in their own packages. They must cause no class loading errors when either mod is absent.
- Optional Mod Menu integration is compile-only. When Mod Menu is present, it opens a vanilla-widget settings screen with client and server sections as described under Configuration. Missing or corrupt config files fall back to defaults, and invalid values are clamped.
- Optional Inventory Profiles Next integration: screens opt out via `@IPNIgnore`, and Deposit All reads IPN locked inventory slots through the optional compile-only IPN API, guarded by a mod-loaded check so IPN is never required at runtime.

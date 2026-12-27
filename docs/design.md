# Design

This document describes how the mod is intended to work. It covers V1 and the main design choices for features planned after V1. Implementation details are checked against Minecraft 26.3 sources first and recorded in [research/](../research/).

## Overview

- One block, the **Storage Hub**, is the whole network. Each placed hub has its own network UUID and an owner UUID.
- Installed disks live in an ordered, open-ended `List<ItemStack>` on the hub block entity. There is no fixed disk slot count.
- Disk contents live in server-wide `SavedData` keyed by disk UUID. A disk item carries its UUID and a derived tooltip summary as data components.
- The network view is the aggregate of every installed disk. Each disk keeps its own item map and capacity.
- The client screen renders a searchable, paged grid and a paged disk bay from server-sent pages. They are not made of fixed container slots. Player inventory slots are normal menu slots.

## Invariants

1. **The server is the source of truth.** The client sends requests containing a network ID, a normalized item key with count 1, and an amount. The server checks menu state, ownership, bounds and capacity, then performs the action.
2. **One copy of the truth.** Storage consists of the `SavedData` records plus the disk items installed in hub block entities. Grid pages, totals, tooltips and caches are derived. The planned network record stage moves the installed disk list into saved data too, leaving hub block entities with only a network reference.
3. **A disk UUID can be installed in at most one hub at a time.** Installing a disk that is already installed elsewhere is refused.
4. **Deposits fill disks in installed order; withdrawals drain in installed order.** Each disk respects its own capacity.
5. **Removing a disk needs no overflow handling.** Its items leave the network with it.
6. **Item identity is item plus data components.** Stored keys are normalized to count 1. Counts are stored separately and may exceed 64.
7. **Disk capacity is stored in the disk record.** It is not derived only from the current tier table, so old disks stay readable if tiers change.
8. **All saved data uses codecs and all payloads use `StreamCodec`.**
9. **Disks are not owner-locked.** Anyone holding a disk can install it and read its contents. Hub ownership is checked separately from disk contents.
10. **26.3 APIs only.** Use official Mojang names, `extractRenderState` and `GuiGraphicsExtractor` for screens, and the 26.3 `TextInputManager` rules for custom text widgets.

## Data model

```text
DiskRecord      capacity: int, items: list of (ItemStack count 1, count int)
SavedData       Map<UUID, DiskRecord> records plus a network-to-installed-disks map
HubBlockEntity  networkId: UUID, owner: UUID, disks: List<ItemStack>
DiskSummary     derived component(capacity, stored, types) for tooltips
GridPage        entries: (ItemStack count 1, total count), paging, query, totals
Aggregate view  computed on demand across installed disks (Stage 2; server cache deferred)
```

### Disks and tiers

- A disk item carries the `dekubs_storage:disk_id` data component with a UUID.
- A tier definition is an entry with an ID, capacity, item and display name. V1 registers four tiers: 1,000, 5,000, 25,000 and 100,000 items. Adding more tiers is additive and does not touch storage logic.
- Capacity counts total individual items. There is no per-disk item type limit.
- A `DiskRecord` stores capacity and item entries. It has no owner field.
- Empty records can be created lazily on first use and removed when a disk is destroyed while empty.
- A `DiskRecord` for a destroyed disk item stays in saved data until a cleanup command or sweep removes it. This is a known trade-off of the single-store design and acceptable for a small server.

### Why world-level saved data

Storing disk contents in world-level `SavedData` instead of inside the hub block entity has three benefits:

- Disks keep their contents when removed and moved to another hub.
- A later wireless terminal can access the data even when the hub's chunk is unloaded.
- One place owns the item counts, which makes duplication bugs much less likely.

### Storage Hub block entity

- Stores its network UUID, owner UUID and an ordered `List<ItemStack>` of installed disks. Totals and aggregates are derived at runtime, not persisted. This changes in the planned network record stage: owner and installed disks move into a `NetworkRecord` in saved data, and the block entity keeps only the network UUID.
- The installed disk list is saved as a list, not a fixed-size container.
- On placement, the hub receives a new network UUID and the placing player as owner.
- Breaking the hub drops the block item and every installed disk. The disks keep their contents. The network record is removed.
- Only valid storage disks can be installed. A disk already installed in another hub is refused, checked by disk UUID. A missing disk UUID is assigned server-side on first install.
- Creative-mode copies of a disk item share a disk UUID and therefore share one record. Regenerating the UUID on creative clone is a possible later safeguard.

## Screen and menu

The screen uses an `AbstractContainerMenu` and `AbstractContainerScreen` pair:

- Menu slots handle the player inventory, including normal click, drag and shift-click behavior.
- The storage grid, disk bay, search bar, sorting and paging are custom screen elements driven by server-sent pages.
- Disk bay actions and grid actions are custom payloads:
  - From a player inventory slot or the carried cursor stack, the server moves a disk into the hub's installed list.
  - Clicking an installed disk requests removal by disk UUID, never by list index. The server moves it to the player inventory or drops it at the player.
  - Shift-clicking a player inventory disk follows the menu's quick-move path and installs it.
  - Shift-clicking a player inventory stack deposits it into the network.
  - Clicking a grid entry picks up items onto the carried cursor (left click a stack, right click one). Shift-clicking a grid entry quick-moves the requested amount into the player inventory, dropping overflow at the player. The server clamps against cursor capacity, item max stack size and stored count.
  - Clicking the storage grid while carrying a stack deposits the carried stack into the network (right click deposits one), leaving any remainder on the cursor if the network fills. When the cursor already holds the same item as a clicked grid entry, right-click adds one more to the cursor instead of depositing (up to max stack size); left-click still deposits the carried stack.
- The search bar is a vanilla `EditBox` so text focus and input work correctly on 26.3. Any custom text widget must notify `TextInputManager` when focus changes. Plain queries match item display name or item ID; a query starting with `@` matches the item namespace, so `@dekubs` finds items from `dekubs_storage`.
- Grid pages use 9 columns by 8 rows, 72 entries. Disk bay pages use 2 columns by 9 rows, a compact 18-entry vertical bay beside the grid. Page sizes are constants. The screen uses a 256 x 360 logical area and texture canvas: title row, stats row, full-width search, sort and install-held button row, section labels, grid and disk bay, separate paging rows, then the player inventory and status line. Grid counts are drawn smaller so they fit inside a cell; empty-state and page labels sit on a small dark plate with white text. If the current GUI viewport is smaller than the logical screen (for example GUI scale 3 or 4 on a 1080p display), our screen content is scaled down proportionally and centered so it stays on screen, with mouse input converted into logical coordinates. The scaling is applied only to this mod's own rendering passes, not to the whole container render pipeline, so optional overlays such as EMI that hook container rendering still draw at normal screen coordinates. Slot frames are 18 x 18 with a 16 x 16 interior so item icons and blocks stay inside their cells.

## Networking and server authority

All custom messages are Fabric custom payloads registered in the common initializer, with client handlers in the client initializer.

Client to server requests include:

- State requests with network ID, request ID, query, grid page, disk page and sort mode. The disk bay is folded into the same state snapshot, so there is no separate disk bay request.
- Take requests with network ID, item key, requested amount and named mode (`CURSOR` or `QUICK_MOVE`). Left click requests a stack amount and right click requests one; the server clamps to cursor capacity or the item's real max stack size and the stored count. No raw mouse button is trusted or sent.
- Deposit carried requests with network ID and amount; the server reads the carried stack and clamps to its count and available network space.
- Install held disk requests with network ID; the server reads the carried stack.
- Remove disk requests with network ID and disk UUID.

Server to client messages include:

- Bounded state snapshots with request ID echo, query, sort, accepted pages, grid entries, disk bay entries, total counts, stored capacity and total capacity. Grid entries are capped at 72 and disk bay entries at 18.
- Action results with success flag and error code.

Server checks for every request:

- The player still has the hub menu open, or later holds a valid wireless terminal for the requested network.
- The player is the owner, or is on the access list once sharing exists.
- The network exists and query, page and indexes are within bounds.
- Requested amounts are positive and bounded.

The server never trusts client counts, item data or derived totals. Item keys from the client are normalized stacks with count 1, and the server re-derives the stored data. Search requests use a short 50 ms client debounce so filtering feels near instant while avoiding a packet for every keystroke in the same tick. Paged responses keep payload size bounded regardless of network size.

Stage 2 recomputes aggregation and network summary from the installed disks on every state request and mutation sync, storing no server aggregate cache. The client keeps only the last bounded page snapshot. This is a deliberate Stage 2 shortcut to revisit if profiling shows scanning disk lists is noticeable; when a server aggregate cache is added, invalidate it on install, remove, deposit, take and load.

## Ownership and sharing

- V1 networks are owner-only. Other players opening a hub see a short denial message and no storage data.
- The network record includes an optional access list field from the start. Sharing can then add players to that list without migrating existing saved data.

## Post-V1 design

### Crafting grid and recipe viewers

- The hub screen gains a 3x3 grid of real crafting slots and a result slot.
- Serving a recipe fill means: validate the open menu, validate the recipe ID, clear the grid, then pull one item per slot from network storage first and from the player inventory second. After a craft result is taken, the grid is consumed and leftovers return to the network.
- Recipe viewers send the recipe ID to the server rather than sending item lists. The server uses its authoritative storage state.
- Server-side recipe lookup uses the 26.3 recipe API. The exact recipe lookup, placement and menu custom data classes are verified against 26.3 sources before implementation.
- Vanilla recipe book placement hooks share the same path where practical.
- EMI uses the PF-EMI community port on 26.3, which keeps mod ID `emi`, the `emi` plugin entrypoint and `dev.emi.emi.api` classes. Its built-in `StandardRecipeHandler` only sees real menu slots, so the mod provides a custom `EmiRecipeHandler` that builds its inventory from network contents plus the player inventory and sends the server fill request on craft.
- JEI and REI use their own client transfer handlers, with network-aware preview showing missing ingredients and a server fill request on transfer.
- Viewer plugins register the hub as a crafting station or catalyst and mark the crafting area as a recipe area.
- EMI (PF-EMI), JEI and REI are compile-only dependencies. They are isolated by viewer, never required at runtime, and not listed as hard dependencies in `fabric.mod.json`.

### Network records

The planned network record stage moves network identity out of hub block entities and into server-wide saved data:

- A `NetworkStore` saved data holds `NetworkRecord` entries with network ID, owner, display name, ordered installed disk list and an optional access list.
- The hub block entity keeps only its network ID. Placement creates the network record, and breaking the hub removes it and drops its installed disks.
- `DiskStore` operations resolve a network's installed disks from the network record instead of receiving them from a hub block entity.
- No save migration is needed while the mod has no permanent worlds, so the saved-data shape can change freely.

### Wireless terminal

An item that stores a bound network UUID and owner UUID as data components. Using it on a hub you own binds it. Using the bound terminal opens the same menu backed by the network UUID in saved data instead of a block position, so it works while the hub's chunk is unloaded. Access requires owner or share-list permission. Default range is unlimited within the same dimension.

### Wireless access point

A second placeable block that inserts items into a bound network from anywhere in any dimension:

- The access point item carries a `bound_network` UUID and a cached network display name for its tooltip. Shift-right-click a hub you own to bind it, overwriting any previous binding.
- Placing the block copies the binding from the item. Breaking it drops the item with the binding intact.
- Networking is addressed by UUID, with the network name used only for display. Coordinates and names are not lookup keys, so unloaded chunks, hub moves and rebuilds do not cause accidental rebinding.
- The screen is insert-only for now: player inventory plus one insert slot that deposits into the network and keeps any leftovers. The same slot is the future target for hopper and pipe insertion.
- Access is checked against the network owner. If the network record no longer exists, the block stays placed, reports disconnected and refuses use.

### Automation

The network can be exposed as a Fabric Transfer API `ItemStorage` so hoppers and pipes can insert items. Insertion comes first. Extraction is harder with virtual slots and can be added later with a filter slot or an extraction mode.

## Compatibility

- Minecraft 26.3, Java 25, Fabric Loader and Fabric API. Fabric API is the only required mod dependency.
- Official Mojang mappings only.
- Every player runs Fabric Loader, Fabric API and the same mod jar, on clients and on the server.
- Optional recipe viewer integrations must never cause class loading failures when the viewer is absent.

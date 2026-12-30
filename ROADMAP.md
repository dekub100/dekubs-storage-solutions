# Roadmap

This is a feature plan for the mod, not a release schedule. The V1 storage core focused on simple, reliable storage, and the post-V1 features below are now implemented in the `0.1.2` pre-release unless marked otherwise.

## V1: core storage (implemented)

- **Storage Hub block:** craftable, drops itself as a plain unbound item and any installed disks when broken. The block combines the disk bay and the terminal. Each hub owns its local disks and can be bound to or moved between networks from its screen.
- **Storage disks:** five starting tiers with capacities of 1,000, 5,000, 25,000, 100,000 and 250,000 items. Capacity counts total items, with no limit on item types per disk. The tier list is open ended so more tiers are a registration and data change.
- **Crafting and upgrades:** the hub, a Storage Chip part and all disk tiers have recipes and recipe book unlocks. Upgrading a disk in the crafting table keeps its disk ID, stored items and custom name while raising its capacity.
- **Unlimited disk bay:** the hub holds installed disks in fixed sparse slots, shown in an attached paged sidebar with 18 slots per page and one trailing empty page for placement. A toggle button in the top row shows or hides the sidebar.
- **Searchable grid:** search by item display name, item ID or `@namespace` such as `@dekubs`, case-insensitive, and browse a 9 x 8 grid of stored items with counts, free row-quantized scrolling and a fixed 15 px thumb, fetched in bounded 72-entry chunks around the visible rows.
- **Storage actions:** left-click a stored item to take a stack, right-click to take one item, and shift-click a player inventory stack to deposit it into the network. Carried stacks can also be deposited by clicking the grid.
- **Disk handling:** pick up a disk from the player inventory onto the cursor, click an empty bay cell to install it or an occupied cell to swap, and click an installed disk to pick it up. Shift-click moves disks or deposited stacks between the inventory and the bay or network; quick-move actions never drop overflow. Items stay on the disk through install, removal and moving it to another hub. Closing the screen returns or drops carried items safely.
- **Capacity display:** show used and total capacity, with no item type count.
- **Player inventory:** available in the same screen as the storage grid, with normal click, drag and shift-click behavior.
- **Network access:** bound hubs, terminals and access points require network access. Unbound hubs and access points are open infrastructure: any player can open them, use an unbound hub's local disk bay, break them and bind them to a network they have access to. Disks are not owner-locked, so anyone holding a disk can install it and read its contents. Command-placed hubs are simply unbound hubs and create their hub record lazily.
- **Persistence:** stored items, per-hub disks, network records and hub bindings survive restarts and chunk unloads. The server is authoritative for every storage action.
- **Orphan cleanup:** `/dekubs_storage orphans list` and `/dekubs_storage orphans delete <uuid>` let an admin inspect and remove uninstalled disk records. Disks installed in unbound hubs are still installed, not orphans.

## Post-V1 features

The features in this section are implemented in the `0.1.2` pre-release unless marked otherwise.

### Crafting grid and recipe viewer support

The Storage Hub screen and the wireless terminal screen include a manual 3x3 crafting grid and result slot. Ingredients are pulled from network storage first, then from the player inventory, and crafting leftovers return to the network. The recipe book uses the same server fill path.

Recipe viewers can fill the grid from a recipe with their "+" transfer button, including ingredients that exist only in network storage. Network items are synced to the client in bounded pages for previews. Supported viewers:

1. EMI through the community PF-EMI port, the primary viewer on Fabric 26.3.
2. JEI.
3. REI.

All viewers stay optional at runtime. No viewer is required to install or play the mod. The hub and terminal also register as crafting stations in each supported viewer. Implemented.

### Network records and per-hub disks

Network identity, owner, name and access live in a `NetworkRecord`. Each hub has its own `HubRecord` with an optional bound network and fixed-slot installed disks. Disk contents, network records and hub records all live in one server-wide saved-data entry, leaving the hub block entity with just a hub ID. A network's storage is the aggregate of its bound hubs' disks in deterministic hub UUID and disk slot order. Moving a hub moves its disks with it, and networks outlive hubs and endpoints. This lets anything bound to a network UUID reach the network while its hub chunk is unloaded. Implemented.

The long-term network direction is inspired by Flux Networks: a network is a persistent named object with an owner, access map and UI color, and blocks and items are endpoints bound to it by UUID. Multiple hubs can share a network. Hub and access point items are plain and unbound, terminal items keep their binding, and each endpoint has a network picker in its own screen. Unbound hub screens have a usable local disk bay and a disabled network grid. Bound hub disk bays, hub network changes and hub breaking are owner-only; shared players can use storage and crafting. Network colors are stored as stable keys from a fixed 16-color dye palette and shown as colored text, swatches and accents. The dedicated Network Manager block is craftable and lists accessible networks with hub and disk counts and capacity; owners rename, recolor and delete from it, and anyone can open it and create a network. Channels, passwords, public networks, chunk loading and network-to-network links are not planned. No save migration is planned; the mod has no permanent worlds yet.

### Wireless terminal

An item that starts unbound and opens a separate storage-only terminal screen from anywhere in any dimension once bound. Using an unbound terminal, or one whose network no longer exists, opens the shared network picker; a bound terminal has a Change network action. Terminals are bound, rebound and disconnected from that picker by any player with access to the target network. The terminal has the free-scrolling storage grid, search, sorting, capacity readout, player inventory and the same crafting grid with recipe book and optional recipe viewer transfer, but no disk bay, disk bay toggle, sidebar, paging or disk actions. Access checks stay the same as at the hub, and stored data remains reachable even while the hub's chunk is unloaded. Rebinding an open terminal reopens it on the new network, disconnecting returns to the picker, and moving the terminal out of its validated slot or losing access closes the screen. Implemented.

### Wireless access point

A placeable second block that lets you insert items into and extract filtered items from a bound network from anywhere in any dimension. The access point block item is plain and stackable, and binding lives on the placed block. Any player can open an unbound access point and bind it from its own picker to a network they have access to; the screen shows a connect prompt with insert disabled while unbound. A bound access point records the player who bound it. Only the network owner or that binder can change or disconnect it, and automation checks that the binder still has access. It opens a small reskinned 176 x 166 screen with one insert slot that deposits into the network and keeps leftovers, plus one ghost filter slot that marks the only item extraction may pull by exact item and components. Left click or right click the ghost slot with a carried stack, shift-click a player inventory stack, or drag a recipe ingredient from EMI, JEI or REI to set it; left or right click with an empty cursor clears it. The ghost marker is stored on the block entity, survives rebinding, is never consumed and does not drop on break. Empty filter means no extraction. Breaking a bound access point requires network access, drops the plain unbound item and drops insert-slot leftovers separately without dropping the filter item. Networks are addressed by UUID, with the name used for display only. Implemented.

### Network Manager and colors

A dedicated craftable Network Manager block opens a paged list of networks the player owns or is shared on, with name, color swatch, role, bound hub count, installed disk count and stored and total capacity, with Share, Rename, Color and Delete actions on owner rows. Every row also has a Blocks action opening a paged Connected blocks sub-screen listing the network's Storage Hubs and Wireless Access Points with type, dimension and X, Y, Z coordinates; shared `FULL` players can view it, and the wireless terminal item and manager block are excluded. Hub and access point locations are persisted in the server-wide store so the list works across dimensions and when chunks are unloaded. The list always opens on the default list screen and holds no per-block state; each player gets an independent view and the screen closes when the block is removed. Anyone can open it and create a network owned by themselves. Owners can rename, recolor from the fixed 16-color palette and delete networks. Delete is refused while any disk is installed in the network's hubs, and deleting an empty network disconnects its hubs and lets terminal and access point bindings self-clear on next use. Delete asks for confirmation; create does not. Manager rows, open block lists and pickers update live on create, rename, recolor, delete, shares, endpoint bindings and breaks, disks and storage changes. Hub, terminal and access point labels, picker rows and terminal tooltips show the network color. Implemented.

### Sharing

Allow specific players to access a network. The owner opens a sharing screen from the Share action on a Network Manager row, adds players by name and removes them from the list. Shared players get full storage and crafting use through bound hubs, terminals and access points and can break bound access points, while sharing management, bound hub disk bays, bound hub network changes and hub breaking stay owner-only. The network record's player-to-role access map holds shared players. Rename moved from the sharing screen to the Network Manager block. Implemented.

### Hopper and pipe automation

The Wireless Access Point exposes a Fabric Transfer API `Storage` so hoppers and modded pipes can feed its bound network and pull filtered items out. Insertion is unfiltered. Extraction is virtual, non-stocking and transactional: it only matches the ghost filter by exact item plus data components, reserves against committed matching count during a transaction, commits with `DiskStore.take` so open storage screens refresh live, and leaves storage untouched on abort. A WAP records its binder, and both insertion and extraction require that binder to still have access to the bound network. No filter, missing network or no matching stored count exposes nothing to extract. The Storage Hub remains the main block and disk bay with no automation interface. Implemented.

### Optional Jade and WTHIT overlays

Read-only block overlays for Jade `26.3.5+fabric` and WTHIT `fabric-21.1.0` (WTHIT requires BadPackets `fabric-0.12.3` at runtime). Both integrations are compile-only and optional; the mod runs normally with neither installed. Each mod uses its own server data provider path, so the overlay reads live network state from `DiskStore` without syncing block entity fields to clients or letting the client read server storage. A bound Storage Hub shows the network swatch and name plus stored and total capacity, an unbound hub shows only `Not connected`; a bound Wireless Access Point shows the network swatch and name, an unbound one shows only `Not connected`, and the ghost filter is never shown. The Network Manager has no custom overlay lines beyond the normal block name. The plugins use isolated packages per mod, no third-party classes are bundled, and the overlays have no click actions. Implemented.

### Sounds and advancements

Subtle vanilla sound cues cover only disk install and disk remove. The server sends a small cue payload to the acting player only, and the client checks the `soundsEnabled` client config toggle, throttles per cue and plays the vanilla sound locally. Block placement uses the normal vanilla block sound. No sounds on deposit or withdraw (withdrawn after owner feedback), network bind or change, manager create or delete, rename, color, deny or error. A visible advancement tree, with no hidden advancements, covers obtaining and placing a Storage Hub, installing a disk, connecting a network, crafting using network storage, binding and using a Wireless Terminal, binding a Wireless Access Point and sharing a network. Vanilla triggers handle obtaining and placing the hub; custom triggers cover the mod actions, and recipe unlock advancements stay separate. Implemented.

### Config

Client settings live in `config/dekubs_storage-client.json`: `rememberSortMode`, the remembered sort mode (`lastSortMode`) and `soundsEnabled`. Server settings live in `config/dekubs_storage-server.json`: `maxSharedPlayers`, `liveRefreshEnabled` and `liveRefreshIntervalTicks`. There is no shared config file; the old `config/dekubs_storage.json` is ignored. The server syncs its settings to clients on join, on config screen request and after every change, with a per-player edit flag for the integrated server host or players with permission level 2. The optional Mod Menu screen uses a full-screen layout with a header, footer search, scrollable client and server rows, On/Off buttons and Save or Exit without saving. It edits client settings immediately, edits the local server file at the title screen or in a local world, and edits synced server settings on a remote or dedicated server through a server-validated update that clamps, saves, applies live and broadcasts to all connected clients. Regular remote players see read-only server values with a note. Search filters rows by name and description while keeping unsaved edits, and Escape or Exit discards edits. Manual file edits apply on the next client or server start. Implemented.

### Quality of life

Implemented: sorting options, deposit-all buttons, live refresh, the Network Manager block, network rename and colors, network connected block lists with dimensions and coordinates, network names and color swatches shown in storage and access point screens, optional Jade and WTHIT overlays, an open-terminal key bind (default V), admin network deletion, block tool requirements, a mod icon, sounds, the advancement tree, split client and server config files with live server sync, an optional Mod Menu screen, and the GUI rework with shared sprite widgets, new hub and terminal layouts, reskinned access point, card-row picker/manager/share/endpoints screens, dialogs, free row-quantized grid scrolling with bounded chunks, and the full-screen config screen. Item pinning, particles and more cosmetic advancements remain possible later additions.

### Multiple blocks

Not implemented. Cables, separate drives or separate terminals only if the single-block hub feels limiting in practice.

## Not planned

- Backports to older Minecraft versions, unless someone else contributes and maintains them
- Power or energy
- Autocrafting, where the network crafts without a player using a crafting grid
- Fluids
- Per-disk item type limits

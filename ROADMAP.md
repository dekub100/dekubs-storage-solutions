# Roadmap

This is a feature plan for the mod, not a release schedule. The V1 storage core focused on simple, reliable storage, and the post-V1 features below are now implemented unless marked otherwise.

## V1: core storage (implemented)

- **Storage Hub block:** craftable, drops itself and any installed disks when broken. The block combines the disk bay and the terminal.
- **Storage disks:** five starting tiers with capacities of 1,000, 5,000, 25,000, 100,000 and 250,000 items. Capacity counts total items, with no limit on item types per disk. The tier list is open ended so more tiers are a registration and data change.
- **Crafting and upgrades:** the hub, a Storage Chip part and all disk tiers have recipes and recipe book unlocks. Upgrading a disk in the crafting table keeps its disk ID, stored items and custom name while raising its capacity.
- **Unlimited disk bay:** the hub holds installed disks in fixed sparse slots, shown in a paged bay with 18 slots per page and one trailing empty page for placement.
- **Searchable grid:** search by item display name, item ID or `@namespace` such as `@dekubs`, case-insensitive, and browse a paged grid of stored items with counts.
- **Storage actions:** left-click a stored item to take a stack, right-click to take one item, and shift-click a player inventory stack to deposit it into the network. Carried stacks can also be deposited by clicking the grid.
- **Disk handling:** pick up a disk from the player inventory onto the cursor, click an empty bay cell to install it or an occupied cell to swap, and click an installed disk to pick it up. Shift-click moves disks or deposited stacks between the inventory and the bay or network; quick-move actions never drop overflow. Items stay on the disk through install, removal and moving it to another hub. Closing the screen returns or drops carried items safely.
- **Capacity display:** show used and total capacity, with no item type count.
- **Player inventory:** available in the same screen as the storage grid, with normal click, drag and shift-click behavior.
- **Owner-only networks:** only the owner of a placed hub can use it. Non-owners see a denial message. Disks are not owner-locked, so anyone holding a disk can install it in their own hub and read its contents. Hubs placed by commands without an owner stay inert.
- **Persistence:** stored items survive restarts, chunk unloads and moving disks between hubs. The server is authoritative for every storage action.
- **Orphan cleanup:** `/dekubs_storage orphans list` and `/dekubs_storage orphans delete <uuid>` let an admin inspect and remove uninstalled disk records.

## Post-V1 features

The features in this section are implemented in the current pre-release unless marked otherwise.

### Crafting grid and recipe viewer support

The Storage Hub screen and the wireless terminal screen include a manual 3x3 crafting grid and result slot. Ingredients are pulled from network storage first, then from the player inventory, and crafting leftovers return to the network. The recipe book uses the same server fill path.

Recipe viewers can fill the grid from a recipe with their "+" transfer button, including ingredients that exist only in network storage. Network items are synced to the client in bounded pages for previews. Supported viewers:

1. EMI through the community PF-EMI port, the primary viewer on Fabric 26.3.
2. JEI.
3. REI.

All viewers stay optional at runtime. No viewer is required to install or play the mod. The hub and terminal also register as crafting stations in each supported viewer. Implemented.

### Network records

Network identity, owner, name, access and the fixed-slot installed disk list live in one server-wide saved-data entry shared with disk records, leaving the hub block entity as a reference to its network. Each network record has an optional owner, an optional custom name (absent means a translated default), a player-to-role access map and fixed-slot disk stacks. This lets anything bound to a network UUID reach the network while its hub chunk is unloaded. Implemented.

The long-term network direction is inspired by Flux Networks: a network is a persistent named object with an owner, access map and storage, and blocks and items are endpoints bound to it by UUID. For now one hub anchors one network. Multiple hubs sharing a network, network colors, channels, passwords, public networks, chunk loading and network-to-network links are not planned. A network management screen can come later. No save migration is planned; the mod has no permanent worlds yet.

### Wireless terminal

An item that binds to a Hub you own by shift-right-clicking it and opens a separate storage-only terminal screen from anywhere in any dimension. Normal right-click on a hub still opens the hub screen. The terminal has the storage grid, search, sorting, paging, capacity readout, player inventory and the same crafting grid with recipe book and optional recipe viewer transfer, but no disk bay or disk actions. Access checks stay the same as at the hub, and stored data remains reachable even while the hub's chunk is unloaded. An unconnected terminal's tooltip notes how to connect, and an unbound terminal or a deleted network refuses to open and reports the problem. Implemented.

### Wireless access point

A placeable second block that lets you insert items into a bound network from anywhere in any dimension. The non-stackable access point item is bound to a Hub you own by shift-right-clicking it, keeps its binding when placed and broken, and shows the network name or a connect hint on its tooltip. It opens a small insert-only screen for now, with one insert slot that deposits into the network and keeps leftovers in the slot. Networks are addressed by UUID, with the name used for display only. Access is checked against the network owner and shared users, and unbound or disconnected access points refuse use. Implemented.

### Sharing

Allow specific players to access a network. The owner opens a sharing screen from the hub or terminal screen, adds players by name and removes them from the list. Shared players get full use of the network through the hub, terminal and access point, while sharing management stays owner-only. The network record's player-to-role access map holds shared players. Implemented.

### Hopper and pipe automation

The Wireless Access Point exposes an insert-only Fabric Transfer API `ItemStorage` so hoppers and modded pipes can feed its bound network. The Storage Hub remains the main block and disk bay with no automation interface. Extraction can follow later with a simple filter or mode, since the grid has no fixed slots. Implemented.

### Quality of life

Implemented: sorting options, deposit-all buttons, live refresh, network rename, network names shown in the storage and access point screens, an open-terminal key bind (default V), admin network deletion, block tool requirements, a mod icon, and a config file with an optional Mod Menu screen. Item pinning, sounds, particles and extra advancements remain possible later additions.

### Multiple blocks

Not implemented. Cables, separate drives or separate terminals only if the single-block hub feels limiting in practice.

## Not planned

- Backports to older Minecraft versions, unless someone else contributes and maintains them
- Power or energy
- Autocrafting, where the network crafts without a player using a crafting grid
- Fluids
- Per-disk item type limits

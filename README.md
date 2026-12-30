# dekub's storage solutions

A simpler alternative to RS2 and AE2. One Storage Hub block holds removable storage disks and opens a searchable item grid, and you can share a network with friends, all without requiring power.

**Status:** `0.1.2` pre-release, tested in a development server and client. Crafting grid, recipe viewer support, persistent networks with per-hub disks, unbound hubs and endpoints, the wireless terminal, the wireless access point, the Network Manager block, network colors, sharing, filtered access point hopper automation, optional overlays, sounds, advancements, quality of life features and the GUI rework with free-scrolling storage grid, fit scaling on smaller viewports and full-screen config screen are implemented. This is a pre-release for testing; a full release waits until the owner client checklist passes for the new GUI.

*the mod wont be released on platforms like modrinth or curseforge because fully ai generated code (which this mod is) is banned on modrinth and i cba to deal with curseforge*

## Features

- **Hub and disks:** the Storage Hub combines a local disk bay and the storage terminal. Each hub owns its own fixed-slot disks, and moving a hub to another network moves its disks with it. Disk items keep their stored items when removed from a hub.
- **Open-ended disk tiers:** V1 starts with 1,000, 5,000, 25,000, 100,000 and 250,000 item capacities. Disks upgrade through crafting without losing their stored items, and more tiers can be added later without rewriting the storage logic.
- **Recipes:** the Storage Hub, Network Manager, a Storage Chip part and all five disk tiers are craftable, with recipe book unlocks.
- **Persistent networks:** a network is a saved object with an owner, optional name and access list that outlives its hubs. Multiple hubs can bind to one network, and the network's storage is the combined capacity and contents of every bound hub's disks. Disks themselves are not owner-locked.
- **Unbound endpoints and network picker:** placed hubs, placed access points and terminals choose their network from their own screen. Hub and access point block items are plain and unbound. An unbound hub opens a default screen with a working local disk bay and a prompt to connect storage; an unbound terminal opens the network picker. Players can create a network from any picker and become its owner.
- **Searchable item grid:** search by item name, item ID or `@namespace` such as `@dekubs`, browse a 9 x 8 storage grid with counts, free row-quantized scrolling with a fixed thumb, and withdraw stacks or single items. The grid is fetched in bounded 72-entry chunks around the visible rows.
- **Crafting grid:** manual 3x3 crafting grid and result slot in the hub and terminal screens. Ingredients fill from network storage first, then the player inventory, and crafting leftovers return to storage. Optional recipe viewer transfer fills the grid from EMI (through PF-EMI), JEI or REI. Recipe book placement and viewer coordinates stay aligned with the new screens.
- **Wireless terminal:** a bindable item that opens a separate storage-only screen with search, sorting, free-scrolling storage grid, inventory and crafting from anywhere in any dimension, even while the hub chunk is unloaded. Terminals are bound and rebound from their own screen picker, start unbound, and have a Connect or Change network action. A rebindable key bind (default V) opens a bound terminal from your inventory.
- **Wireless access point:** a plain placeable block that binds to a network from its own screen, opens a small reskinned 176 x 166 screen with one insert slot and one ghost filter slot, and moves items into or out of the network from anywhere in any dimension. Set the ghost filter with left click, right click, shift-click from your inventory or by dragging a recipe ingredient from EMI, JEI or REI; with no filter, extraction is off. Insertion stays unfiltered and extraction only pulls the exact filtered item (item plus components), transactionally, with no buffer. A bound access point records its binder, so revoking that player's share stops their automation. Breaking it drops the plain unbound item and any insert-slot leftovers, never the filter item.
- **Network Manager and colors:** a dedicated craftable block lists every network you own or are shared on, with pages, bound hub and disk counts and stored capacity. Each row has a Blocks action opening a paged Connected blocks list of the network's Storage Hubs and Wireless Access Points with their dimension and X, Y, Z coordinates, available to owners and shared players. Anyone can open it and create a network. Owners can share, rename, recolor from a fixed 16-color palette and delete empty networks, with live updates across manager screens, pickers, labels and tooltips. Colors appear as colored text, swatches and accents without adding per-color items or textures. Deleting a network with installed disks is refused, and deleting an empty one disconnects its endpoints.
- **Sharing:** the owner can open a sharing screen from the Share action on a Network Manager row to add friends by player name and remove them. Shared players get full storage, crafting and access point use, while hub disk bays, hub network changes, hub breaking, sharing management and network management are owner-only. Network rename and colors live on the Network Manager block, and changes update bound terminal tooltips so terminals for different networks stay distinguishable.
- **Optional block overlays:** with Jade or WTHIT installed, looking at a Storage Hub shows the network color, name and stored and total capacity, and a Wireless Access Point shows the network color and name. Unbound hubs and access points show "Not connected". The Network Manager has no custom overlay lines. Both overlays are read-only and both mods are optional and compile-only. Jade is tested with `26.3.5+fabric`; WTHIT is tested with `fabric-21.1.0` and needs BadPackets `fabric-0.12.3` at runtime.
- **Sorting and quality of life:** sort with one icon button that cycles name and count in either direction, with its tooltip and narration naming the active mode, optionally remember the sort mode, use the Deposit all button to store main inventory stacks (hotbar and offhand stay untouched, and Inventory Profiles Next locked slots are skipped), watch open storage screens refresh live when a network changes, and see the current network name on the hub, terminal and access point screens.
- **Server admin commands:** `/dekubs_storage orphans list` lists uninstalled disk records, `/dekubs_storage orphans delete <uuid>` removes one after confirmation by typing its UUID, `/dekubs_storage networks list` lists existing networks with owner, name, bound hub count and per-hub disk slots, and `/dekubs_storage networks delete <uuid>` removes a network and clears its hub bindings while keeping installed disks in their hubs.
- **Sounds:** subtle vanilla cues for disk install and disk remove only. The server sends a small cue payload to the acting player, and the client plays it locally with per-cue throttling when sounds are enabled. Block placement uses the normal vanilla block sound.
- **Advancements:** one visible advancement tree with vanilla and mod triggers follows a new player from obtaining and placing a Storage Hub through installing a disk, connecting a network, crafting from network storage, binding and using a terminal, binding an access point and sharing a network. Recipe unlock advancements stay separate.
- **Tool requirements:** the Storage Hub, Wireless Access Point and Network Manager require an iron pickaxe or better to drop. The mod icon uses the Storage Hub front face.
- **GUI and config:** the screens use a shared sprite and widget kit with a dark slate palette, blue accent buttons, 20 px text buttons, 22 x 22 icon buttons, vanilla 18 px slot pitch, a reskinned wireless access point and a restyled full-screen config screen with header, footer, scrollable settings, search filter, On/Off buttons, Save and Exit without saving. `config/dekubs_storage-client.json` stores `rememberSortMode`, the remembered sort mode (`lastSortMode`) and `soundsEnabled` (default on). `config/dekubs_storage-server.json` stores `maxSharedPlayers` (default 64, max 256), `liveRefreshEnabled` and `liveRefreshIntervalTicks` (default 5, range 1 to 200). The old single `config/dekubs_storage.json` is ignored. The optional Mod Menu screen edits the client file and shows server settings: at the title screen or in a local world it edits the local server file, and on a remote or dedicated server it shows live server-synced values, editable by the integrated server host or players with permission level 2 and read-only for other players. Manual file edits apply on the next client or server start; Mod Menu client edits apply immediately and accepted server edits apply live and sync to all connected players.

See [ROADMAP.md](ROADMAP.md) for feature status, remaining ideas and out-of-scope items.

## 🤖 AI-Generated

This project was written entirely by AI ([OpenCode](https://github.com/anomalyco/opencode) with DeepSeek V4.1 Flash). I test it to make sure it works, but the approach isn't always idiomatic. Issues and PRs are very welcome.

It's a personal project: built for my own setup and shared publicly as-is, in case someone else finds it useful. No support commitment: if it works for you too, great.

This mod is currently purpose-built for one server. Do not expect updates or regular maintenance unless I decide otherwise.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API for 26.3 (tested with 0.170.0+26.3)
- Java 25
- Optional: Inventory Profiles Next. The Storage Hub, terminal and Network Manager screens opt out of its buttons, overlays and hotkeys, and the Deposit button skips slots locked in IPN. It is not required.
- Optional recipe viewers: EMI (through the PF-EMI community port), JEI or REI for recipe grid transfer. None is required at runtime.
- Optional: Mod Menu for the config screen. It is not required; the JSON config file works without it.
- Optional: Jade or WTHIT for read-only block overlays. WTHIT requires BadPackets at runtime. None of these are required; the mod runs normally without them.

All players, including the server, run Fabric Loader, Fabric API and the same mod jar. Vanilla clients are not supported.

The mod targets Minecraft 26.3 only. Backports to older Minecraft versions are not planned unless someone else contributes and maintains them.

## Documentation

| File | Contents |
| --- | --- |
| [ROADMAP.md](ROADMAP.md) | Feature status, remaining ideas and what is out of scope |
| [docs/design.md](docs/design.md) | Architecture, data model, networking and implemented post-V1 features |
| [docs/development.md](docs/development.md) | Build and test commands, project layout and research workflow |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to report issues, prepare changes and test them |
| [AGENTS.md](AGENTS.md) | Guidance for coding agents working on the repository |
| [research/](research/) | Dated notes with sources for API and version checks made before coding |

## Building

```bash
./gradlew build          # compile, run unit and game tests, and build the mod jar
./gradlew test           # unit tests for the storage model
./gradlew runGameTest    # server game tests in a headless test server
./gradlew runServer      # dedicated development server with the mod loaded
./gradlew runClient      # development client, needs a display
```

The mod jar is written to `build/libs/dekubs-storage-<version>.jar`. GitHub Actions runs the same headless checks on pull requests and publishes tagged releases. See [docs/development.md](docs/development.md) for the first-run EULA step, project layout, CI checks and development workflow.

## Inspirations and credits

This mod is not a port or fork of any other mod. These projects are credited for the ideas, behavior references, API compatibility work and design inspiration that went into it. Reference mods were checked as documented in [research/](research/); the implementation was written for this project.

### Design inspiration

- [Refined Storage 2](https://github.com/refinedmods/refinedstorage2): storage disks, drives, grid search and network storage concepts, and the main comparison point for a simpler powered-storage alternative.
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2): storage cells and drives as high-level concepts, and the types-per-cell limit this mod deliberately avoids.
- [Tom's Simple Storage](https://github.com/tom5454/Toms-Storage): the no-power terminal grid, crafting grid and Fabric 26.3 screen and sync patterns used as a primary reference.
- [Sophisticated Backpacks](https://github.com/P3pp3rF1y/SophisticatedBackpacks) and [Sophisticated Core](https://github.com/P3pp3rF1y/SophisticatedCore): tier upgrades that preserve stored contents and the recipe and component patterns used as reference for `disk_upgrade`.
- [Flux Networks](https://modrinth.com/mod/flux-networks): the persistent named network model with endpoints bound by UUID and player access instead of power mechanics.
- [Create](https://github.com/Creators-of-Create/Create): in-game editing of server config from the client config menu for operators with permission level 2 or higher, used as inspiration for server settings editing in the Mod Menu screen.

### Optional integrations and compatibility references

- [EMI](https://modrinth.com/mod/emi) and [EMI - Port Forward (PF-EMI)](https://modrinth.com/mod/pf-emi): recipe viewer transfer and crafting station integration.
- [JEI](https://modrinth.com/mod/jei) and [REI](https://modrinth.com/mod/rei): optional recipe viewer transfer and crafting station integration.
- [Mod Menu](https://modrinth.com/mod/modmenu): optional config screen entry point.
- [Inventory Profiles Next](https://modrinth.com/mod/inventory-profiles-next): screen exclusion and locked-slot handling for Deposit.
- [Jade](https://modrinth.com/mod/jade) and [WTHIT](https://modrinth.com/mod/wthit): optional read-only block overlays using each mod's server data provider API.
- [Fabric API](https://github.com/FabricMC/fabric): required platform API for networking, menus, transfer API and client integration.
- [Fabric Example Mod](https://github.com/FabricMC/fabric-example-mod): build, registration and toolchain template reference for Fabric 26.3.

## License

MIT. See [LICENSE](LICENSE).

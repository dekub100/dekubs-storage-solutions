# dekub's storage solutions

A no-power storage network for a small Fabric server. One Storage Hub block holds removable disks and opens a searchable item grid; terminals, access points and a Network Manager extend it.

**Status:** `0.1.2` pre-release for testing. See [docs/features.md](docs/features.md) for the full implemented feature catalog.

*the mod wont be released on platforms like modrinth or curseforge because fully ai generated code (which this mod is) is banned on modrinth and i cba to deal with curseforge*

## Features

- **Storage Hub and disks:** fixed-slot removable disks in a hub, five tiers from 1,000 to 250,000 items, and upgrades that keep stored contents.
- **Networks:** persistent named networks with an owner, shared players, 16-color palette and unbound endpoints. Multiple hubs can share one network, and networks outlive their hubs.
- **Crafting:** a 3x3 crafting grid in the hub and terminal screens, recipe book support, and optional transfer from EMI (PF-EMI), JEI or REI.
- **Wireless Terminal:** a bindable item that opens storage and crafting anywhere, even with hub chunks unloaded. Key bind defaults to V.
- **Wireless Access Point:** insert items, extract one filtered item type, and feed hoppers or pipes. Ghost filter supports click, shift-click and viewer drag.
- **Network Manager:** craftable block to create, rename, recolor, share, delete and inspect networks and their connected hubs and access points.
- **Quality of life:** sorting, Deposit All, live refresh, network labels and colors, admin commands, disk sounds and an advancement tree.
- **Optional integrations:** Jade and WTHIT overlays, Mod Menu config screen, split client/server JSON config with live server sync, and Inventory Profiles Next compatibility.

See [docs/features.md](docs/features.md) for details and [ROADMAP.md](ROADMAP.md) for possible later additions and out-of-scope items.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API for 26.3 (tested with 0.170.0+26.3)
- Java 25

All players, including the server, need Fabric Loader, Fabric API and the same mod jar. Vanilla clients are not supported. Minecraft 26.3 only.

Optional: Inventory Profiles Next, EMI (through PF-EMI), JEI, REI, Mod Menu, Jade or WTHIT (with BadPackets). None are required.

## Documentation

| File | Contents |
| --- | --- |
| [docs/features.md](docs/features.md) | Full catalog of implemented features |
| [ROADMAP.md](ROADMAP.md) | Possible later additions and what is out of scope |
| [docs/design.md](docs/design.md) | Architecture, data model, networking and implementation details |
| [docs/development.md](docs/development.md) | Build and test commands, project layout and research workflow |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to report issues, prepare changes and test them |
| [AGENTS.md](AGENTS.md) | Guidance for coding agents working on the repository |
| [research/](research/) | Dated notes with sources for API and version checks |

## Building

```bash
./gradlew build          # compile, run unit and game tests, and build the mod jar
./gradlew test           # unit tests for the storage model
./gradlew runGameTest    # server game tests in a headless test server
./gradlew runServer      # dedicated development server with the mod loaded
./gradlew runClient      # development client, needs a display
```

The mod jar is written to `build/libs/dekubs-storage-<version>.jar`. GitHub Actions runs the headless checks on pull requests and publishes tagged releases. See [docs/development.md](docs/development.md) for setup and workflow details.

## AI-generated and personal project

This project was written entirely by AI ([OpenCode](https://github.com/anomalyco/opencode) with DeepSeek V4.1 Flash) and tested by the maintainer. The approach is not always idiomatic; issues and PRs are welcome.

It is built for one private server and shared as-is. There is no support commitment or regular update schedule.

## Inspirations and credits

Not a port or fork of any other mod. These projects are credited for ideas, behavior references and API compatibility work:

- [Refined Storage 2](https://github.com/refinedmods/refinedstorage2): disks, drives, grid search and network storage concepts.
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2): storage cells and drives, and the per-cell type limit this mod avoids.
- [Tom's Simple Storage](https://github.com/tom5454/Toms-Storage): no-power terminal grid, crafting grid and Fabric 26.3 screen and sync patterns.
- [Sophisticated Backpacks](https://github.com/P3pp3rF1y/SophisticatedBackpacks) and [Sophisticated Core](https://github.com/P3pp3rF1y/SophisticatedCore): content-preserving tier upgrades and recipe/component patterns for `disk_upgrade`.
- [Flux Networks](https://modrinth.com/mod/flux-networks): persistent named networks with UUID-bound endpoints and player access.
- [Create](https://github.com/Creators-of-Create/Create): in-game server config editing from the client menu for permission level 2 players.
- Optional integrations: [EMI](https://modrinth.com/mod/emi) with [PF-EMI](https://modrinth.com/mod/pf-emi), [JEI](https://modrinth.com/mod/jei), [REI](https://modrinth.com/mod/rei), [Mod Menu](https://modrinth.com/mod/modmenu), [Inventory Profiles Next](https://modrinth.com/mod/inventory-profiles-next), [Jade](https://modrinth.com/mod/jade) and [WTHIT](https://modrinth.com/mod/wthit).
- Platform and template: [Fabric API](https://github.com/FabricMC/fabric) and [Fabric Example Mod](https://github.com/FabricMC/fabric-example-mod).

## License

MIT. See [LICENSE](LICENSE).

# dekub's storage solutions

This project aims to be a simpler alternative to complicated storage systems like AE2 or RS2, requiring no power or machinery to craft, one hub and disk is enough to start. _Might be a little overpowered._

_i will try to release the mod on modrinth, but if it gets rejected then pretty much no chance of it ever going outside of this repo._

## Features

- **The hub and disks:** central block and items of this mod, one hub and disk is enough to use this mod to the fullest.
- **Networks:** [Flux Networks](https://modrinth.com/mod/flux-networks) style networks which don't unload or have range limits. You can connect multiple blocks to one network and share the network with friends.
- **Crafting:** a normal crafting grid in the hub and terminal, with optional support for recipe viewers such as: EMI, REI or JEI.
- **Wireless Terminal:** a wireless hub with no range and dimension limits, you can do everything the hub does with the exception of managing disks. Default bind: V.
- **Wireless Access Point:** a insert/extract block which connects and takes/gives from/to the network automatically.
- **Network Manager:** a block which manages networks, WHAT?! i know, crazy concept, here's the things it can do: create/delete, rename, share, change color, show what blocks are connected to a specific network.
- **Optional integrations:** listed [below.](#inspirations-and-credits)

## Requirements (client + and server)

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API for 26.3 (tested with 0.170.0+26.3)
- Java 25

Optional integrations listed [below.](#inspirations-and-credits)

## Documentation

| File                                       | Contents                                                        |
| ------------------------------------------ | --------------------------------------------------------------- |
| [docs/features.md](docs/features.md)       | Full catalog of implemented features                            |
| [ROADMAP.md](ROADMAP.md)                   | Possible later additions and what is out of scope               |
| [docs/design.md](docs/design.md)           | Architecture, data model, networking and implementation details |
| [docs/development.md](docs/development.md) | Build and test commands, project layout and research workflow   |
| [CONTRIBUTING.md](CONTRIBUTING.md)         | How to report issues, prepare changes and test them             |
| [AGENTS.md](AGENTS.md)                     | Guidance for coding agents working on the repository            |
| [research/](research/)                     | Dated notes with sources for API and version checks             |

## Building

```bash
./gradlew build
./gradlew test
./gradlew runGameTest    # server game tests in a headless test server
./gradlew runServer
./gradlew runClient
```

The mod jar is written to `build/libs/dekubs-storage-<version>.jar`. GitHub Actions runs the headless checks on pull requests and publishes tagged releases. See [docs/development.md](docs/development.md) for setup and workflow details.

## AI-generated and personal project

This project was written entirely by AI ([OpenCode](https://github.com/anomalyco/opencode) with DeepSeek V4.1 Flash) and tested by the maintainer. The approach is not the best; issues and PRs are welcome to fix my (unarguably lazy) approach.

_i did make all of the assets tho_

## Inspirations and credits

Not a port or fork of any other mod. These projects are credited for ideas, behavior references and API compatibility work:

- [Refined Storage 2](https://github.com/refinedmods/refinedstorage2): disks, drives, grid search and network storage concepts.
- [Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2): the same as RS2.
- [Tom's Simple Storage](https://github.com/tom5454/Toms-Storage): the same as RS2 but without power!
- [Sophisticated Backpacks](https://github.com/P3pp3rF1y/SophisticatedBackpacks) and [Sophisticated Core](https://github.com/P3pp3rF1y/SophisticatedCore): content-preserving tier upgrades and recipe/component patterns for `disk_upgrade`.
- [Flux Networks](https://modrinth.com/mod/flux-networks): persistent named networks with UUID-bound endpoints and player access.
- [Create](https://github.com/Creators-of-Create/Create): in-game server config editing from the client menu.
- Optional integrations: [EMI](https://modrinth.com/mod/emi) with [PF-EMI](https://modrinth.com/mod/pf-emi), [JEI](https://modrinth.com/mod/jei), [REI](https://modrinth.com/mod/rei), [Mod Menu](https://modrinth.com/mod/modmenu), [Inventory Profiles Next](https://modrinth.com/mod/inventory-profiles-next), [Jade](https://modrinth.com/mod/jade) and [WTHIT](https://modrinth.com/mod/wthit).
- Platform and template: [Fabric API](https://github.com/FabricMC/fabric) and [Fabric Example Mod](https://github.com/FabricMC/fabric-example-mod).

## License

MIT. See [LICENSE](LICENSE).

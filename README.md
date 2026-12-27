# dekub's storage solutions

A small Fabric storage mod for Minecraft 26.3. One block, the Storage Hub, holds removable storage disks and opens a searchable item grid. No power, no cables, no autocrafting, no fluids.

**Status:** V1 feature complete in development. The Fabric 26.3 project builds and loads in a development server, but client visuals and the full V1 checklist still need a real client run before a release.

## 🤖 AI-Generated

This project was written entirely by AI ([OpenCode](https://github.com/anomalyco/opencode) with DeepSeek V4.1 Flash). I test it to make sure it works, but the approach isn't always idiomatic. Issues and PRs are very welcome.

It's a personal project: built for my own setup and shared publicly as-is, in case someone else finds it useful. No support commitment: if it works for you too, great.

This mod is currently purpose-built for one server. Do not expect updates or regular maintenance unless I decide otherwise.

## Planned features

- **One block:** the Storage Hub combines the disk bay and the storage terminal.
- **Removable disks:** each disk is an item that keeps its stored items when removed from a hub.
- **Open-ended disk tiers:** V1 starts with 1,000, 5,000, 25,000, 100,000 and 250,000 item capacities. Disks upgrade through crafting without losing their stored items, and more tiers can be added later without rewriting the storage logic.
- **Recipes:** the Storage Hub, a Storage Chip part and all five disk tiers are craftable, with recipe book unlocks.
- **No fixed disk bay limit:** the hub holds an open-ended paged bay of fixed disk slots, so disks stay where they are placed.
- **Searchable item grid:** search by item name, item ID or `@namespace` such as `@dekubs`, browse a paged grid with counts, and withdraw stacks or single items.
- **Independent networks:** every placed hub is its own network, owned by the player who placed it. Disks themselves are not owner-locked.
- **Server admin cleanup:** `/dekubs_storage orphans list` lists uninstalled disk records, and `/dekubs_storage orphans delete <uuid>` removes one after confirmation by typing its UUID.
- **Optional recipe viewer support after V1:** a crafting grid that pulls from storage with "+" transfer for EMI (through the PF-EMI community port on 26.3), JEI and REI. None of them will be required at runtime.

## Requirements

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API 0.170.0+26.3
- Java 25
- Optional: Inventory Profiles Next. The Storage Hub screen opts out of its buttons, overlays and hotkeys. It is not required.

All players, including the server, run Fabric Loader, Fabric API and the same mod jar. Vanilla clients are not supported.

## Documentation

| File | Contents |
| --- | --- |
| [ROADMAP.md](ROADMAP.md) | Planned features for V1 and later, plus what is out of scope |
| [docs/design.md](docs/design.md) | Architecture, data model, networking and post-V1 design |
| [docs/development.md](docs/development.md) | Build and test commands, project layout and research workflow |
| [research/](research/) | Dated notes with sources for API and version checks made before coding |

## Building

```bash
./gradlew build          # compile and build the mod jar
./gradlew test           # unit tests for the storage model
./gradlew runServer      # dedicated development server with the mod loaded
./gradlew runClient      # development client, needs a display
```

The mod jar is written to `build/libs/dekubs-storage-<version>.jar`.

On the first `runServer`, the server stops and creates `run/eula.txt`. Review the Minecraft EULA and set `eula=true` in that file to run the development server. The `run/` directory is ignored by git.

## License

MIT. See [LICENSE](LICENSE).

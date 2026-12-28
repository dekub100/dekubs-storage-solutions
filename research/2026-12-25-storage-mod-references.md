# Open-source storage mods to use as references

Date: 2026-12-25
Question: which existing mods solve similar problems on modern versions, what can we learn from them, and what should be read before implementing related features?

Metadata checked through the GitHub API and raw files on 2026-12-25. Use for architecture and API patterns only. Do not copy code.

Reference repositories were checked at these commits:

| Project | Branch | Commit checked |
| --- | --- | --- |
| Tom's Simple Storage | `26.3` | `7840d9b59486665b43a04ccb816bffc1dc53c66b` (2026-12-11) |
| Refined Storage 2 | `develop` | `f84d783d0b2cfb4c38b0a27c10d62a9928a44910` (2026-12-25) |
| fabric-example-mod | `26.3` | `db30b1ea3b25a7c9c8235984e70f42aad88425c9` (2026-12-19) |

Re-check a newer commit when a reference is needed again, and update this table.

## Sources and projects

| Project | URL | License | Platform checked | Why it matters |
| --- | --- | --- | --- | --- |
| Tom's Simple Storage | https://github.com/tom5454/Toms-Storage | MIT | Fabric (also Forge/NeoForge); active branch `26.3` | Closest match in spirit: no power, terminal grid over storage, crafting grid. Has a real 26.3 Fabric branch and is the best first reference for the terminal screen and crafting grid. |
| Refined Storage 2 | https://github.com/refinedmods/refinedstorage2 | MIT | Fabric and NeoForge modules on `develop`; `refinedstorage-fabric` exists | Disk items, disk drives, grid, search query parser, storage and network APIs. Best reference for disk and network data models and grid syncing. |
| Applied Energistics 2 | https://github.com/AppliedEnergistics/Applied-Energistics-2 | Custom license (NOASSERTION in GitHub API, check repo) | NeoForge mainly, active `main` | Concepts for storage cells and drives. Its types-per-cell limit is exactly what this mod avoids. Reference only, not for code. |

## Notes per project

### Tom's Simple Storage (`26.3` branch)

- `Fabric/gradle.properties` on `26.3`: MC 26.3, Loader 0.19.5, Loom 1.16-SNAPSHOT, Fabric API 0.160.5+26.3, plus optional integrations (JEI, REI, EMI, Jade, Cloth Config).
- `fabric.mod.json` on `26.3` depends `minecraft >=26.3 <26.4`, `fabric-api`, and uses its own access widener; no mixins listed.
- The `master` branch is older (1.21.1); read the `26.3` branch for current Fabric API usage and screen code.
- Relevant areas to read when implementing related features:
  - terminal block/menu/screen and how the item list is built and synced to the client;
  - crafting terminal and the crafting grid logic;
  - storage network and how linked inventories are aggregated;
  - how terminal search and sorting are sent.
- An unofficial 26.3 Fabric/NeoForge autocrafting addon exists for it, which confirms the mod is current on 26.3. Not needed for this mod.

### Refined Storage 2

- Repository layout is split into API and implementation modules, including `refinedstorage-storage-api`, `refinedstorage-network`, `refinedstorage-query-parser`, `refinedstorage-fabric`, and NeoForge modules. Built with Gradle and `refinedarchitect`.
- Changelog findings relevant to this mod's design:
  - The disk drive was fixed from 9 slots to 8 in an older version. This mod intentionally has no fixed disk slot count, so this class of limit does not exist.
  - Duplicating storage disks with middle click in creative mode now gives a new storage disk instead of referencing the copied one. That is the same disk UUID duplication risk noted in the design. Lesson: reset or regenerate the disk ID on creative clone items.
  - "Network storages not fully initialized yet on chunk load" was a real bug class. The saved data approach avoids depending on chunk-loaded block entities for access, but the hub still needs to re-register itself on load.
  - Extremely large stored counts of a single resource once crashed servers. Keep counts bounded or use safe numeric types and test large counts.
- Relevant areas to read when implementing related features:
  - disk item and storage disk data (how disk contents are serialized, how disk state is shown in the item tooltip);
  - disk drive block entity;
  - grid screen and server-to-client list sync, search query parser.
- Maven publishes `refinedstorage-storage-api` documentation; there is no need to depend on it. This mod aims to stay a much smaller single-block mod.

### Applied Energistics 2

- `BasicCellInventory` uses `MAX_ITEM_TYPES = 63` and the wiki and guides talk in bytes and types. That is the complexity this mod explicitly avoids.
- Useful only for high-level ideas about cells and drives. Skip unless needed.

## Decisions

- Read the Tom's Simple Storage `26.3` terminal screen and Refined Storage 2 grid sync before writing the screen.
- Read Tom's Simple Storage crafting grid and 26.3 recipe APIs before implementing the crafting grid.
- When reading, record exact file paths, branch and commit SHA in a research note.

## Open items at the time

The reference inspections below were completed during later stage research; see [2026-12-27-stage-2-screen-and-payloads-26.3.md](2026-12-27-stage-2-screen-and-payloads-26.3.md).

- Inspect the Tom's Simple Storage `26.3` source tree and record file paths for the terminal screen, menu, item list sync and crafting grid.
- Inspect Refined Storage 2 `develop` paths for disk item data, disk drive, grid sync and query parser; record the commit checked.
- Check whether any other small Fabric 26.3 storage mod is a better minimal reference, for example a single-block storage mod. Search GitHub and Modrinth when screen work starts.

Last verified: 2026-12-25

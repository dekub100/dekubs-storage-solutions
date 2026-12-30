# AGENTS.md

Guidance for coding agents and contributors working on dekub's storage solutions.

## Overview

- Fabric storage mod for Minecraft 26.3.
- Mod ID: `dekubs_storage`
- Display name: `dekub's storage solutions` (lowercase)
- Package: `com.dekubs.dekubsstorage`
- Java 25, Gradle, Fabric Loom and Fabric API.
- Common code lives in `src/main/java`, client-only code in `src/client/java`, server game tests in `src/gametest`, and mod metadata and assets in `src/main/resources` and `src/client/resources`.
- Client settings live in `config/dekubs_storage-client.json` and server settings in `config/dekubs_storage-server.json`; there is no shared config file.

## Before changing code

- Read [CONTRIBUTING.md](CONTRIBUTING.md), [docs/development.md](docs/development.md) and [docs/design.md](docs/design.md).
- Verify 26.3 API names, versions and behavior against 26.3 docs and sources before relying on them. Do not guess from older tutorials; Minecraft 26.3 uses official Mojang names.
- Record a finding in a dated note under [research/](research/) when it is new to the project, took real digging, or changes an earlier note. See [research/README.md](research/README.md). Changes that only use already-verified APIs need no new note.
- Update the README, ROADMAP, docs/features.md, docs and research notes when behavior or rules change.

## Hard rules

- Do not use em dashes in code, comments, docs or commit messages. Use commas, colons, parentheses or full stops.
- Keep the display name lowercase: `dekub's storage solutions`.
- Use only Minecraft 26.3 APIs and sources.
- The server is the source of truth for all storage actions. The client only requests actions, and never supplies trusted counts, item data or slot indexes.
- Keep the mod self-contained. Fabric API is the only required dependency. Recipe viewers (EMI through PF-EMI, JEI and REI), Mod Menu, Inventory Profiles Next and the Jade and WTHIT overlays are optional compile-only integrations, isolated per mod and never required at runtime.
- All stored item keys are normalized to count 1 and compared by item plus data components.
- Saved data uses codecs and payloads use `StreamCodec`.
- Add no mixin without first verifying why a Fabric API or vanilla hook cannot do the job, and record the reason in the research note.
- Keep optional integrations in their own isolated packages and do not shade third-party mod classes.
- Never commit `run/`, `build/`, `.gradle/`, worlds, logs, jars, downloaded JDKs, cloned reference repositories or local working notes.
- `.gitattributes` enforces LF line endings.

## Build and test

```bash
./gradlew build          # compile, unit tests, server game tests and mod jar
./gradlew test           # unit tests for the storage model
./gradlew runGameTest    # server game tests in a headless test server
./gradlew runServer      # dedicated development server with the mod loaded
./gradlew runClient      # development client, needs a display
./scripts/check-hygiene.sh  # tracked path, em dash and CRLF checks
./scripts/verify-jar.sh     # check built jars and optional API isolation
./scripts/smoke-server.sh   # boot the dev server headlessly, then stop it
```

GitHub Actions runs hygiene, build, jar verification and the headless server smoke test on pull requests and pushes to `main`.

Automated checks cannot cover screens, rendering, recipe viewer hooks, key bindings or in-game interaction. Record what was checked in the real client, with dates, separately from headless verification.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution expectations, commit style and pull request guidance.

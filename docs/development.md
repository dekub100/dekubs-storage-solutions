# Development

## Requirements

- JDK 25
- Git
- An IDE is optional; the Gradle wrapper works from the command line.
- A Minecraft client is needed to test screens, rendering and recipe viewer integrations.

## Commands

```bash
./gradlew build          # compile, run unit and game tests, and build the mod jar
./gradlew test           # unit tests for the storage model
./gradlew runGameTest    # server game tests in a headless test server
./gradlew runServer      # dedicated development server with the mod loaded
./gradlew runClient      # development client, needs a display
./scripts/check-hygiene.sh  # tracked path, em dash and CRLF checks
./scripts/verify-jar.sh     # check built jars and optional API isolation
./scripts/smoke-server.sh   # boot the dev server headlessly, then stop it
```

Build output goes to `build/libs/`, including `dekubs-storage-<version>.jar`. Server game tests use the separate `src/gametest` source set and run as part of `build` through Loom. The GameTest report is written to `build/test-results/gametest/TEST-gametest.xml`.

On the first `runServer`, the server stops and creates `run/eula.txt`. Review the Minecraft EULA and set `eula=true` in that file to start the development server. The `run/` directory holds the dev world, logs and EULA, and is ignored by git.

## Continuous integration and releases

GitHub Actions runs the `CI` workflow on pull requests, pushes to `main` and manual dispatch. The `check` job runs the hygiene script, `./gradlew build` (unit tests and game tests), jar verification and the headless server smoke test. Test reports and logs are uploaded on failure, and the built jars are uploaded as workflow artifacts.

Pushing a `v*` tag that matches `version` in `gradle.properties` runs the `Release` workflow. It reruns all checks, generates release notes from Conventional Commits in `cliff.toml` with git-cliff, writes `SHA256SUMS` and creates a GitHub Release with the main jar, sources jar and checksum file. The `release` environment can be given protection rules in the repository settings.

CI cannot run the Minecraft client. Screens, rendering, recipe viewers, key bindings and interaction behavior still need the owner client checklist recorded in the pull request. Configure the repository to require the `check` status on `main`.

## Project layout

```text
cliff.toml             git-cliff release notes configuration
src/main/java/         common mod code and registries
src/main/resources/    fabric.mod.json, assets and data
src/client/java/       client-only screens, widgets and viewer plugins
src/gametest/          server game tests and their testmod metadata
scripts/               local and CI check scripts
docs/                  public design and development docs
research/              dated notes on checked APIs, versions and references
gradle/                Gradle wrapper files
```

Reference repositories cloned for reading are kept out of git, for example in `research/repos/`. Do not commit them.

## Research before coding

Verify 26.3 API names, versions and behavior against 26.3 docs and sources before relying on them. Do not guess from older tutorials: Minecraft 26.3 uses official Mojang names and changed APIs such as screen rendering, text input focus and data components.

Write or update a dated note under `research/` when the API, version, build setting or behavior is new to the project or not already recorded, when the finding took real digging or would be annoying to rediscover, or when adding a mixin. Changes that only use already-verified APIs, such as docs, text, refactors, tests or tuning an existing constant, need no new note. Write the note before or alongside the change.

A practical order:

1. Check the versioned Fabric docs at `https://docs.fabricmc.net/26.3/...` and the 26.3 Fabric API source.
2. Read the relevant Minecraft 26.3 source available through Loom to confirm exact class and method names.
3. Inspect open-source mods for 26.3 patterns when needed. Use them for architecture and API usage only, respect their licenses and do not copy code.
4. Record the finding in a dated note under `research/`. Include the question, source URLs with branch, commit or date checked, verified findings with exact class and method names, decisions and open items.
5. Do not implement from an open item. Verify it first or record it later.
6. Re-verify and update the note, including its `Last verified` date, when the toolchain or Minecraft version changes.

If something fails for a non-obvious reason, check docs and source before guessing, then record the lesson and its source.

## Recording test status

Always note whether automated checks and client testing have been done, with dates. Keep headless build, test and server verification separate from client verification. Record pending, passed or failed client status in the pull request or research note, and record follow-up fixes and whether they were re-checked.

## Current versions

| Component | Version |
| --- | --- |
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1 |
| Fabric Loom | 1.20.2 |
| Fabric API | 0.170.0+26.3 |
| Gradle wrapper | 9.9.4 |
| Java | 25 |
| Mod version | 0.1.2 |

Details and verification results are in [research/2026-12-25-toolchain-26.3.md](../research/2026-12-25-toolchain-26.3.md). Re-check Maven metadata when changing Minecraft or Fabric versions.

## Code and style

- Use Java 25, tabs for indentation and the existing package layout under `com.dekubs.dekubsstorage`.
- Keep common logic in `src/main/java` and client-only screens, widgets and viewer plugins in `src/client/java`. Guard client-only classes and `level.isClientSide()` checks.
- Use records with codecs for saved data and payload records with `StreamCodec`.
- Perform all storage mutations on the server thread in one logical action, then sync. Normalize stored item keys to count 1 and compare item plus data components.
- Put capacities, tiers, page sizes and payload bounds in constants or tier definitions instead of magic numbers.
- Never make a recipe viewer a required dependency. Keep each viewer integration isolated in its own package.
- Do not use em dashes in code comments, docs or commit messages. Use commas, colons, parentheses or full stops.
- `.gitattributes` enforces LF line endings. Do not commit `run/`, `build/`, `.gradle/`, worlds, logs, jars, downloaded JDKs or cloned reference repositories.

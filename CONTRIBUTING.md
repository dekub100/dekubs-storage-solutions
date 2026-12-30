# Contributing

Thanks for taking a look. This is a personal project shared as-is, so issues and pull requests are welcome but not guaranteed a fast reply or support.

## Project notes

- The mod is written with AI ([OpenCode](https://github.com/anomalyco/opencode) with DeepSeek V4.1 Flash) and tested by the maintainer. See [README.md](README.md).
- It targets Minecraft 26.3 on Fabric and uses official Mojang names. Backports to older Minecraft versions are not planned unless someone else contributes and maintains them.
- The project is MIT licensed. Contributions are accepted under the same license.

## Before you code

- Read [docs/development.md](docs/development.md) and [docs/design.md](docs/design.md) first.
- Verify 26.3 API names, versions and behavior against 26.3 docs and sources before relying on them. Do not guess from older tutorials.
- Record findings in a dated note under [research/](research/) when they are new, took real digging or change an earlier note. See [research/README.md](research/README.md). Changes that only use already-verified APIs need no new note.
- Follow the style of the surrounding code: Java 25, tabs, short focused commits and short imperative commit subjects.
- Keep the mod self-contained. Fabric API is the only required dependency, and recipe viewer integrations (EMI, JEI, REI) stay optional and isolated.
- The server is the source of truth for storage actions. Never trust client counts, item data or slot indexes.
- Do not use em dashes in code, docs, comments or commit messages. Use commas, colons, parentheses or full stops.
- Keep the display name lowercase: `dekub's storage solutions`.

## Build and test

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

- `./gradlew build` runs the JUnit suite and the server game tests headlessly.
- `./gradlew runServer` and `./gradlew runClient` need the setup described in [docs/development.md](docs/development.md).
- GitHub Actions runs those checks on pull requests. See [docs/development.md](docs/development.md) for the CI and release workflow.
- Screens, rendering and recipe viewer hooks need a real client check before merging. Say what you tested in the pull request.

## Pull requests

- Keep each pull request focused on one change.
- Explain what changed and why, and how you tested it.
- Update the README, ROADMAP, docs/features.md, docs and research notes when behavior or rules change. Keep public docs accurate.
- Do not commit `run/`, `build/`, `.gradle/`, worlds, logs, jars or cloned reference repositories.
- Use Conventional Commits subjects such as `feat(storage): ...` or `docs: ...`, because release notes are generated from them with git-cliff. Explain the reason in the body when useful.

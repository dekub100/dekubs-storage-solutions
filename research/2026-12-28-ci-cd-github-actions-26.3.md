# CI/CD with GitHub Actions, Loom game tests and GitHub Releases

Date: 2026-12-28
Last verified: 2026-12-28

## Question

What GitHub Actions setup, headless server checks, game tests and GitHub Releases fit this repository on Minecraft 26.3, and which versions and APIs can be used without guessing?

## Sources checked

- GitHub release and tag APIs for action versions, checked 2026-12-28:
  - `https://api.github.com/repos/actions/checkout/releases/latest`: v7.0.1, commit `3d3c42e5aac5ba805825da76410c181273ba90b1`.
  - `https://api.github.com/repos/actions/setup-java/releases/latest`: v6.3.0, commit `d1374f8ac74474200d16ef8ecee22c7ae7a51880`.
  - `https://api.github.com/repos/actions/upload-artifact/releases/latest`: v7.0.2, commit `cf430e030ddbb5b0abf93d22962f4752f3646cd9`.
  - `https://api.github.com/repos/gradle/actions/releases/latest`: v6.5.0, tag object `d9d69bd53b82c40a04b07db222e699e178d0a04e`, commit `e8fca55a592a1b6a1217db26eec54c8faaf5aceb`.
- `https://api.adoptium.net/v3/assets/latest/25/hotspot?architecture=x64&image_type=jdk&os=linux&vendor=eclipse`, checked 2026-12-28: Temurin 25.0.5 LTS x64 Linux package exists for `actions/setup-java` with `distribution: temurin` and `java-version: '25'`.
- Fabric docs at branch `main`, checked 2026-12-28:
  - `https://raw.githubusercontent.com/FabricMC/fabric-docs/main/versions/26.3/develop/automatic-testing.md`: Game Tests with GameTest API and Loom `fabricApi.configureTests`; server game tests run through the `check` and `build` tasks.
  - `https://raw.githubusercontent.com/FabricMC/fabric-docs/main/versions/26.3/develop/loom/fabric-api.md`: `configureTests` options `createSourceSet`, `modId`, `enableGameTests`, `enableClientGameTests`, `eula`.
- Fabric Loom source, branch `dev/1.20`, checked 2026-12-28:
  - `https://raw.githubusercontent.com/FabricMC/fabric-loom/dev/1.20/src/main/java/net/fabricmc/loom/configuration/fabricapi/FabricApiTesting.java`: `configureTests` creates a `gameTest` run configuration using run directory `build/run/gameTest`, adds `-Dfabric-api.gametest`, and makes `check` depend on its run task. The client game test source set and EULA handling only apply when client game tests are enabled.
  - `https://raw.githubusercontent.com/FabricMC/fabric-loom/dev/1.20/src/main/java/net/fabricmc/loom/configuration/fabricapi/FabricApiAbstractSourceSet.java` and `FabricApiTesting.java`: a separate source set is created with its own `fabric.mod.json`, and Loom registers it as a mod. The `gametest` source set is not part of the production mod jar.
  - `https://raw.githubusercontent.com/FabricMC/fabric-loom/dev/1.20/src/main/java/net/fabricmc/loom/task/RunGameTask.java`: `setStandardInput(System.in)`, so stdin reaches the server console and a script can send `stop`.
- Fabric API gametest module at branch `26.3`, checked 2026-12-28:
  - `https://raw.githubusercontent.com/FabricMC/fabric/26.3/fabric-gametest-api-v1/src/main/java/net/fabricmc/fabric/api/gametest/v1/GameTest.java`: annotation requires a non-static public method returning `void` with one `GameTestHelper` argument.
  - `https://raw.githubusercontent.com/FabricMC/fabric/26.3/fabric-gametest-api-v1/src/main/java/net/fabricmc/fabric/impl/gametest/GameTestSystemProperties.java`: `fabric-api.gametest.report-file` selects the JUnit XML report path.
  - `https://raw.githubusercontent.com/FabricMC/fabric/26.3/fabric-gametest-api-v1/src/main/java/net/fabricmc/fabric/impl/gametest/FabricGameTestRunner.java`: runner reads the report file property and starts the headless GameTest server, which exits after the test run.
- GitHub CLI help checked locally on 2026-12-28: `gh release create` supports `--verify-tag` and `--generate-notes` for tag releases.

## Findings

- `fabric-gametest-api-v1` is already part of the full Fabric API dependency (`fabric-api 0.170.0+26.3`), so server game tests need no extra mod dependency.
- Loom 1.20.2 provides `fabricApi.configureTests`. With `createSourceSet = true`, `modId = "dekubs_storage_gametest"`, `enableGameTests = true` and `enableClientGameTests = false`, `./gradlew build` runs unit tests and the headless server game tests. The task name is `runGameTest`, and `check` depends on it.
- The game test source set lives under `src/gametest` and has its own `fabric.mod.json` with a `fabric-gametest` entrypoint. It is not included in the production main or sources jars.
- The game test report for `runGameTest` is written to `build/test-results/gametest/TEST-gametest.xml` when `-Dfabric-api.gametest.report-file` is set on the `gameTest` run configuration.
- Server game tests do not need the client EULA helper because `fabric-api.gametest` bypasses the EULA check. The smoke script writes `run/eula.txt` only for the normal dev dedicated server, inside the gitignored `run/` directory.
- `gh release create` supports `--verify-tag` and `--generate-notes`, so the release job can use the runner's GitHub CLI with only `contents: write` instead of a third-party release action.

## Decisions

- CI runs on pull requests, pushes to `main` and manual dispatch. One `check` job runs hygiene checks, `./gradlew build`, jar verification and the headless server smoke test.
- Actions are pinned to commit SHAs with version comments. Dependabot updates only GitHub Actions, monthly, in one grouped pull request.
- Release workflow runs on `v*` tag pushes, verifies the tag matches `version` in `gradle.properties`, reruns all checks, writes `SHA256SUMS`, and creates a GitHub release with the main jar, sources jar and checksum file through `gh release create`. Automatic publishing to Modrinth or other platforms is not configured.
- Scripts under `scripts/` keep the checks runnable locally: `check-hygiene.sh`, `verify-jar.sh` and `smoke-server.sh`.
- `smoke-server.sh` creates `run/eula.txt` only when needed, starts `./gradlew runServer` with stdin connected through a FIFO, waits for both `dekub's storage solutions loaded` and `Done (`, sends `stop`, and checks the exit status, graceful stop marker and absence of fatal startup errors.
- Client testing remains manual. The pull request template includes the automated checks and the owner client checklist.

## Verification

- 2026-12-28: `./gradlew build` passed, running 81 JUnit tests and 3 server game tests (the built-in `minecraft:always_pass` test plus two mod game tests) in `build/test-results/gametest/TEST-gametest.xml`.
- 2026-12-28: `./scripts/check-hygiene.sh`, `./scripts/verify-jar.sh` and `./scripts/smoke-server.sh` passed locally.
- Open items: the release workflow has not been run on GitHub yet because no tag release exists. Configure branch protection and the `release` environment protection rules in the repository settings, which is outside tracked files.

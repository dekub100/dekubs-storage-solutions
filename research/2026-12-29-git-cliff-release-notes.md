# git-cliff release notes on GitHub Actions

Date: 2026-12-29
Last verified: 2026-12-29
Question: which verified git-cliff version, GitHub Action and configuration can generate release notes for the GitHub Release workflow and regenerate the existing v0.1.1 notes?

## Sources

- GitHub API for `orhun/git-cliff`, checked 2026-12-29:
  - Latest release `v2.14.2`, published 2026-09-18: https://api.github.com/repos/orhun/git-cliff/releases/latest
  - Linux x86_64 musl asset and `.sha512` checksum: https://github.com/orhun/git-cliff/releases/download/v2.14.2/git-cliff-2.14.2-x86_64-unknown-linux-musl.tar.gz
  - Local verification: downloaded musl archive, verified its SHA-512 checksum, and ran `git-cliff --version` (2.14.2) and `git-cliff --init` to inspect the current configuration format.
- GitHub API and repository files for `orhun/git-cliff-action`, checked 2026-12-29:
  - Latest release `v4.9.1`, published 2026-09-18: https://api.github.com/repos/orhun/git-cliff-action/releases/latest
  - Tag `v4.9.1` resolves to commit `a9a95522b26fe6403f7bb24031f21fb573d0f5ff`: https://api.github.com/repos/orhun/git-cliff-action/git/ref/tags/v4.9.1
  - `action.yml`, `install.sh` and `run.sh` at tag `v4.9.1`: https://raw.githubusercontent.com/orhun/git-cliff-action/v4.9.1/action.yml, `install.sh`, `run.sh`
- Existing repository workflow and release notes checked 2026-12-29:
  - `.github/workflows/release.yml`
  - `gh release view v0.1.1`: current notes contain only the GitHub Full Changelog link.
  - `git log`: 74 commits, 73 matching Conventional Commits and 1 initial commit that git-cliff skips with `filter_unconventional = true`.

## Findings

- `git-cliff-action` `v4.9.1` pins default git-cliff version `v2.14.2`; the `version` input can pin it explicitly.
- The action downloads git-cliff, runs it with the configured `cliff.toml`, and writes the generated notes to the path passed by `--output` (default `git-cliff/CHANGELOG.md`). It also exposes `content`, `changelog` and `version` outputs.
- The action needs full Git history to see tags and previous commits. The existing `actions/checkout` step used the default shallow checkout, so `fetch-depth: 0` is required.
- The action `run.sh` intercepts `-o`/`--output`, sets `GIT_CLIFF_OUTPUT` for the notes file, then reuses the remaining args for its context pass. Using `args: --current --output build/release-notes.md` writes the current tag's section into the ignored `build/` directory.
- `--current` processes commits that belong to the current tag. For the first tag `v0.1.1`, with no earlier tag, this includes all commits reachable from the tag except the non-conventional initial commit (73 entries).
- The default config from `git-cliff --init` already uses `commit_groups(groups=commit_parsers_groups)` to keep group order stable and `filter_unconventional = true` to skip non-conventional messages.
- `gh release create` and `gh release edit` accept `--notes-file`, so the workflow can use the generated Markdown directly instead of `--generate-notes`.
- Local `git-cliff --config cliff.toml --current --output build/release-notes.md` produced 73 entries grouped into Features, Bug Fixes, Documentation, Tests and Maintenance. The one skipped commit is `Initial commit`.

## Decisions

- Add `cliff.toml` with Conventional Commit groups (Features, Bug Fixes, Documentation, Tests, Maintenance, Refactoring, Performance, Styling, Reverts, Other), the version and date heading, and `filter_unconventional = true`.
- Pin `orhun/git-cliff-action` to commit `a9a95522b26fe6403f7bb24031f21fb573d0f5ff` (`v4.9.1`), pin git-cliff to `v2.14.2`, and set `fetch-depth: 0` on the release checkout.
- Generate release notes to `build/release-notes.md` with `--current` and pass `--notes-file build/release-notes.md` to `gh release create`.
- Regenerate the existing `v0.1.1` release notes locally with the same config and tool, then update the release with `gh release edit`.
- Document Conventional Commit subjects in contributing guidance and the git-cliff release flow in `docs/development.md`.

## Open items

- The updated release workflow is verified locally by running git-cliff with the same config and args, but it will only run end to end in GitHub Actions on the next version tag.

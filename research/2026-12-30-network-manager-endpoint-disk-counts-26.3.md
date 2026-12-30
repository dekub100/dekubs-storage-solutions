# Network Manager connected block disk counts on 26.3

Date: 2026-12-30
Last verified: 2026-12-30
Question: how can the Connected blocks sub-screen of the Network Manager show how many disks are installed in each Storage Hub disk bay without trusting client counts or changing saved data?

## Sources

- Existing 26.3 research in this repo: `research/2026-12-29-network-manager-colors-26.3.md`, `research/2026-12-30-network-manager-connected-blocks-26.3.md`
- Repo files audited, checked 2026-12-30:
  - `HubRecord.java`, `DiskStore.java`, `NetworkManagerService.java`, `ManagerEndpointsPayload.java`
  - `NetworkEndpointsScreen.java`, `StorageHubLimits.java`
  - `src/main/resources/assets/dekubs_storage/lang/en_us.json`
  - `NetworkManagerTest.java`, `PayloadCodecTest.java`
  - `docs/design.md`

## Findings

- `HubRecord` already holds the authoritative sparse disk map keyed by slot. `installedDiskSlots()` and `installedDisks()` copy stacks for UI and storage use; a plain `diskCount()` returning `disks.size()` reports the installed count without copying.
- `NetworkManagerService.buildEndpointsPage` resolves each Storage Hub from `DiskStore.boundHubIds(networkId)` and creates `ManagerEndpointEntry` rows server-side, so it can attach `hub.diskCount()` to each hub row. Wireless Access Points have no disk bay and carry count `0`.
- `ManagerEndpointsPayload.ManagerEndpointEntry` is a `StreamCodec.of` manual codec over `EndpointType`, dimension `Identifier` and `BlockPos`. `ByteBufCodecs.VAR_INT` is already used for counts in manager and storage payloads, so adding a count field needs no new API or bound.
- `NetworkEndpointsScreen` draws the endpoint type on the first row line and dimension plus coordinates on the second. There is room to right-align a `Disks: %s` label on the first line for Storage Hub rows only, using the existing `Font.width` and `UiTheme.TEXT_MUTED`.

## Decisions

- Add `HubRecord.diskCount()` and an `int diskCount` field to `ManagerEndpointEntry`, streamed as `VAR_INT`, populated from the hub record for Storage Hubs and `0` for Wireless Access Points.
- Show `gui.dekubs_storage.endpoints.disks` right-aligned on the type line of Storage Hub rows in the Connected blocks sub-screen. The count stays server-supplied and updates through the existing live endpoint refresh path.
- Extend endpoint payload round-trip coverage and the manager endpoint paging test to verify hub disk counts and zero counts for access points and empty hubs.

## Open items

- Exact label placement at all GUI scales is left to the owner client checklist, matching the rest of the Connected blocks screen.

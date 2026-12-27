# Inventory Profiles Next screen exclusion

Date: 2026-12-27
Question: how does Inventory Profiles Next let another mod exclude its screen?

## Sources

- Inventory Profiles Next repository, checked 2026-12-27:
  - https://codeberg.org/Inventory-Profiles-Next-Mod/IPN
  - Commit `0e6c34a68d1e2dffb32b44e34e9813d86081dc56` (2026-12-25)
  - `README.md` (integration dependency instructions)
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipn/api/IPNIgnore.java`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/integration/HintsManagerNG.kt`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/gui/inject/ContainerScreenEventHandler.kt`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/input/InventoryInputHandler.kt`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/event/LockSlotsHandler.kt`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/event/MiscHandler.kt`
  - `platforms/shared-1.20.5+/src/main/java/org/anti_ad/mc/ipnext/inventory/ContainerTypes.kt`
  - `platforms/fabric-26.3/last-release.yaml` (release 2.3.9)
- IPN Maven repository, checked 2026-12-27:
  - Metadata: https://maven.ipn-mod.org/releases/org/anti_ad/mc/InventoryProfilesNext-fabric-26.3/maven-metadata.xml
  - Artifact: `org.anti_ad.mc:InventoryProfilesNext-fabric-26.3:2.3.9`
  - The repository directory uses `org/anti_ad/mc` (underscore) even though the POM group is `org.anti_ad.mc`.

## Findings

- IPN ships the runtime-retained annotation `org.anti_ad.mc.ipn.api.IPNIgnore` with `@Target(ElementType.TYPE)`.
- `HintsManagerNG.getHints(Class)` checks `IPNIgnore` on the class and on superclasses through `getIgnoredClass`. An annotated class gets `HintClassData.ignore = true`.
- `ContainerScreenEventHandler.onScreenInit` reads hints from the screen class. When `ignore` is true it skips the sorting/move buttons, the profiles UI and villager overlay. `InventoryInputHandler` checks both screen and container hints before running IPN hotkeys. `LockSlotsHandler` also checks the screen hints before drawing lock overlays.
- Swipe move (`MiscHandler.slotAction`) classifies the open menu through `ContainerTypes.getTypes(container, HintsManagerNG.getHints(container.javaClass))`. An ignored container class gets `ContainerType.NO_SORTING_STORAGE` handling as `nonStorage` instead of the unknown-container default `SORTABLE_STORAGE`, so annotating the menu class as well removes IPN's container-level assumptions about our slots.
- IPN's Maven artifact is compile-only friendly; the annotation is in the main jar under `org/anti_ad/mc/ipn/api/IPNIgnore.class`. The mod does not need IPN at runtime, and the annotation is not bundled by declaring the dependency `compileOnly`.

## Decisions

- Annotate both `StorageHubScreen` and `StorageHubMenu` with `@IPNIgnore`.
- Add `https://maven.ipn-mod.org/releases` as a content-filtered repository and depend on `org.anti_ad.mc:InventoryProfilesNext-fabric-26.3:2.3.9` with `compileOnly` and `clientCompileOnly` and transitive dependencies disabled. No IPN classes are packaged in our jar and `fabric.mod.json` does not require IPN.

## Open items

- Owner client check: with Inventory Profiles Next installed, open the Storage Hub and confirm IPN's inventory buttons, profiles UI, lock overlays and hotkeys do not act on this screen.

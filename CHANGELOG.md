# Changelog

## Unreleased

- Refresh local maps after changing areas or respawning in the same room. Clear stale selections and zoom, wait for loading to finish, and retry a missing snapshot twice.

- Show the live character name on STAT. Draw a player icon with heading on the world and local maps and add Find Me to recenter without sending a game command.
- Use interior coordinates and the local image axes for indoor maps. Display a coordinate grid before the snapshot arrives, with visible doors, quest targets and custom pins. Keep hidden locations hidden and restrict travel to discovered places.
- Read weight, value and description from item cards. Exclude crafting component totals from inventory and include worn apparel in the equipment summary.
- Package the unsigned IPA with uncompressed ZIP entries and verify the app files and executable permissions for LiveContainer imports.

## 1.10 — 2026-12-24 (prerelease)

- Group all clients under Apps and keep one copy of every required asset. Build platform-specific icons and resources from the shared files, with CI checks for missing or duplicate resources.
- Move historical asset packs out of the active tree and link to their original Git revision. Require an explicit manual run for the history reset workflow.
- Rename the product and platform packages to Fallout Companion. Add the new radio tower icon, TV banner and boot credit for Bethesda and Team FOLON.
- Rebuild the Android and desktop apps around shared screens, game state and transport. Update the SwiftUI app to use the same six visible tabs and offline samples.
- Start discovery automatically in live mode, retry after a lost connection, remember a working PC per world and expose local network permission errors.
- Add a scoped Wi-Fi discovery fallback for sideloaded Apple devices, plus directed broadcasts on Android and desktop.
- Add read-only snapshots and sample worlds, responsive maps, filters and search, live command checks, status meters and on-demand data export.
- Test against a simulated companion service, package both Android flavors and exercise packaged desktop clients in offline mode.
- Fix Flatpak launcher quoting, desktop runtime modules and Android TV compatibility with older stream APIs.

## 1.09 — 2026-12-12

- Establish a release-blocking cross-platform UI parity contract covering iOS/iPadOS, Android mobile, Android TV/Fire TV, Windows, and Linux.
- Require all six iOS reference destinations, equivalent settings and connection workflows, maps, interaction safety, responsive layouts, and platform QA before future releases can publish.
- Add a release workflow gate that refuses publication until the parity audit is explicitly signed off.
- Run coordinated release orchestration once per push to `dev`, after all four platform workflows pass for the same source commit.
- Automatically advance the shared `VERSION` after each published release and archive the released `Unreleased` notes, preserving the `1.09`, `1.10`, `1.11` sequence without manual version edits.
- Apply the shared release version to iOS build metadata and derive Android's version code from the same version source.

## 1.08 — 2026-12-12

- Fix Linux AppImage and Windows desktop launchers by adding the missing Kotlin/JVM `main()` entry point and targeting it from the Compose Desktop packaging configuration.
- Add a Linux CI packaging check that inspects the generated application class and fails if the expected JVM `main` method is absent.
- Keep the existing desktop interface and platform package formats unchanged.

## 1.07 — 2026-12-12

- Fix iOS offline map textures not appearing: move the Maps folder reference into XcodeGen's target sources with the Resources build phase, avoiding a silent XcodeGen resource omission when multiple/nested source paths are configured.
- Add an iOS packaging gate that checks all seven expected London and Commonwealth map image files exist in the built .app bundle before creating the IPA.
- Keep the existing London/Commonwealth map profiles, filenames, and runtime bundle paths unchanged.

## 1.06 — 2026-12-12

- Add offline Fallout 4 Commonwealth world-map textures alongside the existing Fallout: London map, with a persistent London / Commonwealth world selector.
- Add six selectable Commonwealth map styles: original greyscale, color, 4K greyscale, 4K threat-level, satellite, and color satellite.
- Calibrate each map profile against shared Fallout world-coordinate anchors while retaining profile-specific image anchors and actual source-image dimensions; preserve intentional satellite offsets rather than clamping coordinates.
- Persist the selected map style independently for each game world and render live player/location markers over the selected map.
- Bundle map resources in the iOS application and document the map directory layout, profile identifiers, calibration anchors, source attribution, and asset-handling constraints.
- Add coordinate-transform regression coverage for standard, 4K, satellite, and world-specific map profiles.
- Update the London and Commonwealth map-folder READMEs to reflect the files and runtime paths actually used by the application.

## 1.05 — 2026-11-30

- Add the Android TV product-flavor foundation, including a distinct TV application ID, Leanback launcher declaration, TV-specific minimum Android version, and separate mobile/TV CI APK builds.
- Import the complete Android TV artwork and resource pack into the repository under `TV/` for the next stage of TV interface development.
- Make Android Pip-Boy database object-key lookup case-insensitive so live Fallout London exports with mixed-case field names resolve correctly.
- Correct live inventory filter-flag classification using the 2026-11-30 diagnostic export: 512 and 640 map to MISC; 1024 maps to JUNK.
- Resolve medical item stack IDs through the database's case-insensitive object lookup.
- Add protocol contract coverage for mixed-case PlayerInfo fields and the observed Fallout London inventory filter flags.
- Preserve coordinated four-platform release gating: iOS, Android, Windows and Linux must all pass from the same source commit before publishing.
- TV interface parity and live Fire TV/Android TV remote validation remain in development; this release includes the TV build foundation and asset pack, not a claim of completed TV feature parity.

## 1.04 — 2026-11-30

- Improve iOS live database update performance by skipping diagnostic path/event generation during normal updates when diagnostic logging is disabled.
- Preserve diagnostic event logging behavior for direct database updates and tests; live application updates explicitly follow the logger setting.
- Render large iOS DATA browser result sets lazily to reduce the initial SwiftUI view workload.
- Clarify that the original ATTA-Boy app icon is default project branding, not mandatory artwork; open-source forks may modify, replace, or remove it and update their own asset/CI references.
- Keep release automation on dev, require all four platform builds from the same source commit, validate strict sequential version numbering, and refuse to overwrite an existing release tag.
- Include nine installable packages, a Windows portable ZIP, SHA-256 checksums, detailed versioned release notes, and a JSON build-provenance manifest.

## 1.03 — 2026-11-15

- Establish sequential release numbering: each coordinated release advances the shared version by exactly one hundredth (1.03, 1.04, 1.05, and onward); existing release tags are never overwritten.
- Require the release workflow to verify that the candidate version is the immediate successor to the latest published release before packaging or publishing.
- Correct coordinated release workflow filtering so release orchestration follows successful platform builds on the active dev branch.
- Make an existing release-tag collision a hard failure instead of reporting a successful workflow without publishing a new release.
- Keep the four platform packages, nine installable formats, checksums, detailed changelog and provenance manifest tied to one source commit.

## 1.02 — 2026-11-15

- Integrate the complete generated ATTA-Boy asset pack as preserved source material, with platform-native resource copies for iOS, Android, Windows and Linux; retain the existing approved app icon and branding.
- Connect generated medical, body-condition, inventory-category and world-identity artwork to the relevant application screens; add interface navigation/button sound effects where supported.
- Add manual game-PC IP connection controls to Android and Windows/Linux desktop as a reliable fallback when UDP discovery is unavailable; retain the existing TCP companion endpoint and demo-mode safety boundary.
- Guard Android and desktop database graph traversal against cyclic object references and cover the behavior with protocol contract tests.
- Default Auto-Stimpak to disabled on Android and Windows/Linux, matching iOS; require users to explicitly opt in before automatic healing can consume inventory.
- Guard decoded database flattening against cyclic/shared node references on iOS, Android and desktop, with regression tests for each implementation.
- Make iOS simulator tests a required CI gate rather than allowing a failed test run to pass the build.
- Generate version-specific release notes directly from this changelog after all four platform workflows succeed for the same dev-branch commit; attach all nine installable packages (including a Windows portable ZIP), the detailed Markdown changelog, SHA-256 checksums and a JSON build-provenance manifest to every coordinated release.
- Add a persistent Fallout: London / Fallout 4 Commonwealth selector to iOS, Android, Windows and Linux without changing ATTA-Boy branding.
- Clear stale live database state on profile changes; Android and desktop reconnect automatically when live mode is active.
- Give Android and desktop the same live world-coordinate map plot and location register as iOS.
- Keep London demo inventory samples out of Commonwealth mode and add Fallout 4-specific sample inventory.
- Add independent per-world demo-mode preferences and per-world cached database snapshots on Android and desktop; add a per-world demo toggle on iOS.
- Document Commonwealth Cartography as a research reference. Its game-derived raster and marker artwork are not redistributed because the upstream GPL license does not establish rights to Bethesda-owned assets.
- Live-game validation and a redistributable offline Commonwealth basemap remain outstanding; see `Documentation/MULTI_GAME_SUPPORT.md`.

## 1.01 — 2026-11-01

- Align iOS marketing/build metadata, Android version code, and desktop native package metadata with the shared 1.01 release version.
- Keep platform icon builds sourced from the canonical `Assets/AppIcon-Original.png` asset in this repository.
- Remove Android CI's obsolete download from the retired companion repository; Android's existing Gradle icon-copy task now supplies the launcher artwork from the checked-in canonical asset.
- Fix (Windows and Linux builds): Desktop/build.gradle.kts assigned Gradle's untyped project version directly to the native packageVersion (a String), so the desktop packaging step failed on both platforms. The build now reads VERSION as a string and derives numeric MAJOR.MINOR.PATCH installer metadata from it (1.03 becomes 1.3.0, 1.10 becomes 1.10.0) and fails with a clear message if VERSION is malformed.
- No gameplay, networking, or companion-protocol behavior changes.

Note: Android adaptive foreground/background PNGs supplied separately are not included in this release; the Android launcher still uses the existing square drawable until those binary resources are integrated.

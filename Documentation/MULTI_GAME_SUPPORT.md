# Multi-game support

ATTA-Boy keeps its existing visual identity and supports two selectable game profiles:

- **Fallout: London** (FALLOUT_LONDON)
- **Fallout 4 — Commonwealth** (COMMONWEALTH)

The selection is stored locally and controls the map title, map-world profile and whether London-only demo inventory samples are shown. Changing profiles disconnects the current session, clears the in-memory database and local cache, and starts a fresh connection on Android and desktop. On iOS the user can reconnect from Settings.

## Live data contract

Both profiles use the Fallout 4 Pip-Boy companion transport (UDP discovery on 28000, TCP on 27000). The map plot uses map.world.player.x/y and the map.world.locations[] array from the connected game's database. It does not fabricate player coordinates or location markers.

Fallout 4's base-game companion protocol is the documented reference. Fallout: London's data paths and game-specific RPC behavior still require validation against a live London session. The selected profile is a user-selected context; it is not automatic game detection.

## Map presentation and source assets

The iOS map screen renders a bundled offline global-map texture for the selected game world and overlays the player position plus visible/discovered locations from the live game database. Selecting a location continues to use the existing fast-travel confirmation flow. The local-map pixel packet remains a separate snapshot panel.

- **Fallout: London:** Carda's 4K greyscale texture is stored under `Assets/Maps/London/`.
- **Fallout 4 — Commonwealth:** six source map variants are stored under `Assets/Maps/Commonwealth/` and selectable from the map screen.
- **Calibration:** every texture profile has its own image-space anchor triplet. The Commonwealth satellite profiles deliberately use different anchors, including a negative left-edge X coordinate and a lower south-west anchor. The renderer reads actual bundled image dimensions at runtime rather than assuming every variant has the same resolution.
- **Persistence:** the chosen map style is stored separately for London and Commonwealth.
- **Other platforms:** Android, Windows and Linux map screens remain on their existing presentation pending equivalent texture rendering and validation.

The texture files and their source/attribution notes are documented alongside the assets. The implementation does not infer an open licence solely from an image being widely available online; retain the source attribution and any applicable author/platform terms when redistributing.

## Switching behavior

- The default remains Fallout: London for existing installations.
- The game selection and demo-mode preference persist independently across app restarts.
- Demo mode can be enabled separately for London and Commonwealth; Android and desktop also keep separate cached database snapshots for each world.
- iOS includes a distinct Commonwealth sample inventory for offline preview. Android and desktop demo mode displays the selected world's saved cache; a complete built-in sample database for those platforms is not yet included.
- Switching profiles clears stale game data so London inventory/locations cannot leak into Commonwealth mode.
- Android and desktop reconnect automatically after a profile change when live mode is enabled.
- iOS exposes Auto Discover and Disconnect in Settings after changing the profile.
- The selected profile does not alter the network protocol or guarantee that a particular Fallout 4 runtime/mod has enabled the companion service.

## Verification checklist

- [ ] Android debug build and unit tests
- [ ] Windows desktop build and unit tests
- [ ] Linux desktop build and unit tests
- [ ] iOS unsigned IPA build and simulator tests
- [ ] Live Fallout 4 session: status, inventory, quests, map coordinates, local-map packet and radio
- [ ] Live Fallout: London session regression
- [ ] Verify no stale cache after switching profiles on each platform

# Fallout Companion across screen sizes

<!-- RELEASE_PARITY_STATUS: BLOCKED -->

The rebuild is available for testing through Actions. The marker above keeps public releases separate from development downloads until device and game checks are recorded.

Android, Android TV, Fire TV, Windows and Linux compile the same Compose screens and session state in [Shared/kotlin](../Shared/kotlin). The [SwiftUI client](../Apps/Apple/Sources) follows the same layout and uses the same two [sample saves](../Assets/Demo). Phone layouts stack the panels. Larger displays place them side by side. TV adds margins, larger type and focus outlines.

## Common controls

| Area | Check in both London and Commonwealth |
|---|---|
| Launch | Radio tower icon, Fallout Companion title, thanks to Bethesda and Team FOLON, and skippable startup |
| Connection | Start discovery, handle an occupied game, retry, connect by address, forget a PC, disconnect and switch worlds |
| STAT | Compare meters, caps, level, S.P.E.C.I.A.L., effects, perks and limb condition. Check medical use and Auto-Stimpak recovery. |
| MAP | Open all seven textures, zoom, pan, inspect markers, save notes and request local data. Check the travel prompt with a live game. |
| ITEMS | Search and filter the inventory. Check equipment, favorites, Doctor’s Bag and live action confirmations. |
| RADIO | Compare active station and reception. Change stations while connected and confirm the game responds. |
| QUESTS | Check progress, filter objectives, toggle tracking, open the map. |
| DATA | Browse, filter, record updates, copy and save complete text exports from a large save. |
| Settings | Change world and map style, toggle offline mode, check scanlines and supported feedback, clear one snapshot. |

## Repeatable checks

- The Swift tests read both bundled data samples and exercise the packet decoder, discovery replies and map transforms. The simulator opens the demo and records its screen.
- Android tests run for both product flavors. The emulator installs each APK and checks the status screen. Direction and Select keys must open MAP in the TV app.
- Windows tests unpack and start the EXE and ZIP clients independently.
- Linux tests launch the AppImage, open every tab and Settings at two widths and upload screenshots. A second launch uses default discovery against a simulated game and checks the station ID sent from the radio screen after a dropped connection.
- The common socket test uses a loopback game simulator. It sends irrelevant, busy and valid discovery replies, then tests frame fragmentation, keepalive and reconnection.

## Device checks still requiring a real game or hardware

Record the platform, OS, game build, save and outcome when testing. A simulated game cannot verify in-game actions or home network routing.

- [ ] Test discovery, refusal, manual fallback and reconnect on a real PC with both games. Check that changing worlds cannot leak saved data or send stale commands.
- [ ] Check Apple Local Network permission after sideloading, including denial, recovery and background resume. Check both iPhone and iPad.
- [ ] Check Android local network permission, rotation and a physical 32-bit Fire TV remote including Back.
- [ ] Confirm real inventory, medical actions, radio, quest tracking, markers and exported text against a live save.
- [ ] Check installation and startup on Windows and the target Linux distributions, including desktop shortcuts and Flatpak permissions.

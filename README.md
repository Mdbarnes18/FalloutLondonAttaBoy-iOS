# Fallout Companion

<p align="center">
  <img src="Assets/Branding/FalloutCompanion.png" alt="Amber radio tower inside a gear" width="150">
</p>

Fallout Companion is a second screen for **Fallout: London** and **Fallout 4** on PC. It runs on iPhone, iPad, Android phones and tablets, Android TV, Fire TV, Windows and Linux.

With thanks to **Bethesda** and **Team FOLON**. This is an independent fan project.

## Get started

1. Enable the companion service in the game settings. Restart the game if needed and open a save.
2. Put the PC and the companion on the same trusted home network. Allow local network access when prompted.
3. Open **Fallout Companion**. In **Settings**, choose **London** or **Commonwealth**. Discovery starts automatically when demo mode is off.
4. Look for **Live Data** before sending commands. To connect directly, enter the PC's LAN IP in **Game Link**. The desktop app also tries **127.0.0.1** on the game PC when discovery is silent and no address is saved.

**Demo / Saved Data** uses that world's last saved snapshot or an included sample. This mode is read-only. Each world remembers its own PC, snapshot and map style. Use **Forget PC** for an outdated address and **Clear Snapshot** to remove saved game data. Desktop users can launch with `--demo` to try the app offline.

## Troubleshooting the connection

| What you see | What to check |
|---|---|
| Searching for game | Enable the in-game companion service. Check the selected Wi-Fi, client isolation, VPN routing and PC firewall. |
| Game busy | Disconnect another companion and allow retries to run. |
| No reply on UDP 28000 | Enter the PC IP under Game Link. Direct connection uses TCP 27000. |
| Waiting for data | Enter a loaded save. A socket or handshake alone does not supply player data. |
| Local network permission | Check Local Network on iPhone or iPad and Nearby Devices on Android 17 or newer. |
| Demo or Cached | Disable Demo / Saved Data for the selected world. |

Keep the service on a trusted private network. It has no login or encryption. Do not forward the ports to the internet. Diagnostics can include save details, character names, items and quests. Review them before sharing.

## Screens

| Tab | What you can do |
|---|---|
| STAT | Check health, action points, radiation, XP, carrying weight, S.P.E.C.I.A.L., limbs, perks and effects. Enable Auto-Stimpak only if you want automatic item use. |
| MAP | Browse Carda's London map or six Commonwealth styles. Zoom, pan, inspect available locations and save local notes. Connected games can supply local maps, player position and travel targets. |
| ITEMS | Search inventory by category or filter. Inspect equipment, favorites and legendary items. Open Doctor's Bag for aid and treatment. |
| RADIO | View station availability and request station changes. Sound and volume remain in the game. |
| QUESTS | Inspect objectives, filter progress and request changes to tracking when the required IDs are available. |
| DATA | Filter the game database by section, path or value. Record updates, copy complete results or save a text diagnostic. |

**Find Me** recenters the selected map on the character icon. The arrow shows the reported heading. Filled circles mark discovered locations, hollow circles mark visible locations and a check marks a cleared location. Diamonds show quest targets, dashed rings show the custom pin and rectangles mark visible doors. Select a marker in the list to distinguish overlapping targets. **Set Pin Here** sends a separate request to the game.

The local view uses interior coordinates. It shows a grid if the game supplies bounds without a map image. While **Local** is open, the app requests a fresh image when you change areas or respawn, including in the same room. Requests pause during death and loading. If the game misses the first request, it retries twice. **Request Local** also works manually. The app can show a person targeted by a quest when the game supplies that objective. It has no general list of NPC positions.

A request can be rejected or ignored by a particular game runtime. Check the game for the outcome. Gameplay commands are disabled in offline mode.

## Builds

Use [Releases](../../releases) for published versions or [Actions](../../actions) for development packages. Check the branch and commit before testing. The current rebuild uses the name **Fallout Companion**. Earlier releases use the previous branding.

| Platform | Files | Notes |
|---|---|---|
| iOS / iPadOS | Unsigned IPA | Sign before installing through a compatible sideloading tool. |
| Android | Mobile debug APK | Minimum API 26. |
| Android TV / Fire TV | Separate TV debug APK | Minimum API 23. Use the remote's direction keys, Select and Back. |
| Windows | MSI, portable EXE and ZIP | Extract the portable package and keep the bundled runtime beside the launcher. |
| Linux x86-64 | AppImage, DEB, RPM and Flatpak | Make the AppImage executable after downloading. A working graphical session is required. |

If an AppImage host lacks FUSE, run the executable with `--appimage-extract-and-run`. The desktop client ships its own Java runtime. Android debug certificates can differ between CI runners. Back up important diagnostics before replacing an installation.

The Android and desktop clients compile the same [Kotlin screens and transport](Shared/kotlin). The Apple client uses [SwiftUI](Apps/Apple/Sources). Both read the same two offline samples, with a common palette, six-tab order and collapsible panels. See [platform checks](Documentation/PLATFORM_UI_PARITY.md) and the [release process](Documentation/RELEASING.md).

## Protocol

| Service | Port | Purpose |
|---|---:|---|
| UDP | 28000 | PC companion auto-discovery |
| TCP | 27000 | Data and command stream |

Frames use a 5-byte header (little-endian `UInt32` length followed by `UInt8` type) and then the payload.

- [Protocol contract and verification limits](Documentation/PROTOCOL.md)
- [Reference-source register](Documentation/REFERENCE_SOURCES.md)
- [Multi-game support and Commonwealth map provenance](Documentation/MULTI_GAME_SUPPORT.md)
- [London map asset, attribution and coordinate calibration](Documentation/LONDON_MAP.md)
- [Shared cross-platform contract](Shared/README.md)
- [Platform checks](Documentation/PLATFORM_UI_PARITY.md)
- [Asset provenance](Documentation/ASSETS.md)
- [Release process](Documentation/RELEASING.md)

### Reference sources

Community reverse-engineering references used for research and cross-checking (not copied wholesale):

1. [PyPipboy](https://github.com/matzman666/PyPipboy)
2. [PyPipboyApp](https://github.com/matzman666/PyPipboyApp) — map profile and coordinate-layout reference.
3. [Pipboy specification](https://github.com/mattbaker/pipboyspec)
4. [pipboylib](https://github.com/RobCoIndustries/pipboylib)
5. [NimVek/pipboy](https://github.com/NimVek/pipboy)
6. [MrPippy](https://github.com/ekimekim/mrpippy)
7. [PipBoyClient](https://github.com/cpopp/PipBoyClient)
8. [Pipboy Explorations](https://github.com/mattbaker/pipboy-explorations)
9. [Pip-Boy Companion App Enabler (AE)](https://www.nexusmods.com/fallout4/mods/108133) — context on companion-service availability in modern Fallout 4 runtimes; not a protocol specification.

These references describe the Fallout 4 protocol. Upstream projects retain their own licenses. GPL-licensed code must not be copied here without a deliberate license-compatibility review.

## Project layout

| Folder | Contents |
|---|---|
| [Apps/Apple](Apps/Apple) | SwiftUI client, tests and XcodeGen project for iPhone and iPad |
| [Apps/Android](Apps/Android) | Mobile and TV variants, manifests, permission handling and Android services |
| [Apps/Desktop](Apps/Desktop) | Windows and Linux launcher, platform services and Linux packaging |
| [Shared](Shared) | Common Kotlin UI, transport, tests and synthetic protocol fixtures |
| [Assets](Assets) | One source for branding, feedback audio, maps and offline saves |
| [scripts](scripts) | Resource staging, generators, validation and launch checks |
| [Documentation](Documentation) | Map calibration and credits, protocol, device verification and release notes |

## Building from source

From the repository root, run `python3 scripts/validate_assets.py` and `python3 scripts/generate_and_verify_fixtures.py`. The platform builds share the version in `VERSION`.

- **Apple** — On macOS with Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen), run `python3 scripts/prepare_apple.py`, then `cd Apps/Apple && xcodegen generate`. Open `FalloutCompanion.xcodeproj` and select the FalloutCompanion scheme. Regenerate after editing the assets.
- **Android** — Open `Apps/Android` in Android Studio or run `gradle :app:testMobileDebugUnitTest :app:testTvDebugUnitTest :app:assembleMobileDebug :app:assembleTvDebug` in that directory with JDK 17 and Gradle 9.6.0.
- **Windows and Linux** — Run `gradle test run` in `Apps/Desktop` with JDK 21 and Gradle 9.6.0. The [Windows workflow](.github/workflows/build-windows.yml) generates the ICO before packaging. See the [Linux workflow](.github/workflows/build-linux.yml) for AppImage, DEB, RPM and Flatpak builds.

## Contributing

Bug reports are welcome. Please use the issue template and include your platform, app version, Fallout version and relevant mods. Do **not** post private Team FOLON material, Bethesda assets or anything covered by private permissions.

Develop on `dev` and submit changes through the repository's established review/release workflow. CI must pass for the affected platforms. Keep source attribution and asset permissions with any third-party material.

## Legal and attribution

### Community map texture

The Fallout: London global-map texture is © its creator, **Carda**, and is distributed through [Nexus Mods #744](https://www.nexusmods.com/fallout4london/mods/744) as *Fallout London map for PyPipboyApp*. The texture is included with attribution under the author's stated asset-use and conversion permissions. Retain this credit when redistributing the texture; see [Documentation/LONDON_MAP.md](Documentation/LONDON_MAP.md).

### Project icon and game trademarks

The current radio-tower icon and TV banner were created for Fallout Companion. See [asset provenance](Documentation/ASSETS.md). Forks may change the branding. The original packs are linked from the asset guide at their last complete revision.

Fallout and related marks belong to their respective owners. Do not publish private correspondence or proprietary game data with bug reports.

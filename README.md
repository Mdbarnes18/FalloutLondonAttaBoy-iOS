# Fallout London Companion (ATTA-Boy)

<p align="center">
  <img src="Assets/AppIcon-Original.png" alt="Default ATTA-Boy app icon" width="256">
</p>

An independent, open-source, multi-platform **ATTA-Boy-style companion app** for **Fallout: London** and **Fallout 4 (Commonwealth)**. Choose the game world in Settings while keeping the same ATTA-Boy interface. Connect to a PC running the game over your trusted home network and view Pip-Boy data on a second screen.

> **Not affiliated with, endorsed by, or sponsored by Bethesda or Team FOLON.** See [Legal and attribution](#legal-and-attribution).

| | |
|---|---|
| **Current project version** | `1.08` (latest published release; see [Releases](../../releases)) |
| **Platforms** | iPhone / iPad, Android mobile, Android TV / Fire TV build, Windows, Linux |
| **Game host** | Fallout 4 or Fallout: London running on PC; companion device and PC should be on the same private network |
| **Project state** | Active development. Platform builds are automated, but Android and desktop interfaces are not yet at iOS parity. Future releases are blocked until the cross-platform UI parity contract passes. |

## Features

- **STAT** — HP and AP, radiation, carry weight, level and XP, SPECIAL, limb condition and active effects.
- **INV** — categorized inventory, search and item details.
- **DATA** — quests and objectives, plus a searchable browser over the live game database. iOS supports copying or saving the data view as text.
- **MAP** — London / Commonwealth world selection, bundled offline world textures on iOS, player coordinates, local-map snapshots, and live game-provided location/player markers. Commonwealth includes six selectable map styles; see [map integration status](#global-map-integration).
- **RADIO** — station list and station state.
- **Medical** — manual Stimpak / RadAway actions and optional Auto-Stimpak.
- **Demo mode** — sample data for exploring the interface without a live game connection.

The game remains authoritative. The app should only report an action as completed when the game confirms it or a subsequent game update reflects it.

## Global map integration

The iOS map screen now renders bundled offline world textures for the selected game profile:

- **Fallout: London:** Carda's 4K greyscale map texture at `Assets/Maps/London/mapgreyscale-4k.png`.
- **Fallout 4 — Commonwealth:** six map variants in `Assets/Maps/Commonwealth/`: original greyscale, original color, 4K greyscale, 4K thread-level, satellite, and satellite color.
- **Map styles:** Commonwealth style selection is saved independently from the selected game world.
- **Live overlays:** player position and discovered/visible game locations are plotted over the selected texture. Selecting a location retains the existing fast-travel confirmation flow.
- **Calibration:** each texture uses its own source-defined image anchor points. Satellite maps retain their distinct negative-X and extended-Y anchors; image dimensions are read from the bundled texture at runtime.
- **Local map:** the live local-map snapshot remains a separate panel and is not replaced by the offline global map.

The existing game-world selector remains the single switch between London and Commonwealth. Changing worlds continues to clear the live session and cached map data before reconnecting. **Bundled map rendering and profile selection are not yet at parity on Android, Windows, or Linux.** See the [cross-platform UI parity contract](Documentation/PLATFORM_UI_PARITY.md); this gap blocks future releases.

See [multi-game support](Documentation/MULTI_GAME_SUPPORT.md), [London map attribution/calibration](Documentation/LONDON_MAP.md), and the [Commonwealth map asset notes](Assets/Maps/Commonwealth/README.md).

## Install

Download the latest published packages from [GitHub Releases](../../releases). Check downloaded files against the matching `SHA256SUMS-X.YY.txt` attachment when provided.

| Platform | Package | Notes |
|---|---|---|
| **iPhone / iPad** | `…-iOS-unsigned.ipa` | Unsigned IPA. Sign it with a compatible sideloading tool and your Apple ID before installation. |
| **Android mobile** | `…-Android-Mobile.apk` | Debug APK for sideloading/testing; not a Play Store release. |
| **Android TV / Fire TV** | `…-Android-TV-Fire-TV.apk` | Separate TV-flavor debug APK. Remote-navigation and full TV interface parity are still in development. |
| **Windows** | `.msi`, portable `.exe`, or portable `.zip` | Installer or portable package. |
| **Linux** | `.AppImage`, `.deb`, `.rpm`, or `.flatpak` | Choose the package format appropriate for your distribution. |

The iOS IPA is unsigned. Android packages are debug builds intended for direct installation and testing.

## Connect to your game

1. Start Fallout 4 / Fallout: London on your PC and load into the game.
2. Put the companion device and gaming PC on the **same private network** (home Wi-Fi, not a guest network).
3. Open ATTA-Boy and select **Auto Discover**. If discovery fails, enter the gaming PC's local IP address and use **Connect**.

Find the PC's IPv4 address on Windows by running `ipconfig` in a terminal and checking the active network adapter.

### Connection and troubleshooting

- Auto-discovery uses UDP port **28000**; the game companion service responds from its own address.
- The data and command stream uses TCP port **27000**.
- If discovery fails, check that the game is running, both devices are on the same subnet, and the router is not isolating wireless clients. Try entering the PC's IP manually.
- Allow the game through Windows Firewall on **private** networks.
- On iOS, allow **Local Network** access when prompted. If previously denied, enable it in iOS Settings.
- The companion service may accept only one companion at a time. Close other companion apps and retry if the game reports that it is busy.

## Safety notes

- **Use only on a trusted private network.** The Pip-Boy protocol has **no authentication and no encryption**. A device that can reach the game service may be able to read game data and send commands. Never expose TCP 27000 or UDP 28000 to the public internet or configure port forwarding for them.
- **Auto-Stimpak** is opt-in and off by default. It is rate-limited, waits for a confirmed HP increase before another use, and disables itself if the game reports an error.
- Fast Travel and Radio control remain behind an **Experimental commands** setting because their command arguments have not been verified against a live Fallout: London session.

## Project status: verified and outstanding

CI provides automated tests and build/package workflows for iOS, Android (mobile and TV flavors), Windows and Linux. These checks verify the configured code, tests and packaging steps; **they do not replace testing against a real Fallout: London or Fallout 4 session**.

| Area | Current state |
|---|---|
| Protocol framing, handshake, heartbeat and binary database updates | Implemented; covered by synthetic protocol fixtures and tests |
| UDP discovery and TCP connection | Implemented; device/router/game-version validation remains necessary |
| STAT / INV / DATA / MAP / RADIO / QUESTS | iOS is the reference; Android and desktop UI parity is incomplete and blocks future releases |
| Fallout 4 / Fallout: London world selector | Implemented |
| London global-map texture | Bundled and rendered on iOS with live player/location overlays |
| Local-map snapshot rendering | Implemented on iOS; real-packet validation remains outstanding |
| Stimpak / RadAway actions | Implemented; command behavior needs live-game validation |
| Fast travel, radio toggle and other experimental commands | **Unverified against a live Fallout: London session** |
| Android TV / Fire TV | Build flavor and asset foundation present; full TV UI, D-pad focus behavior and remote validation remain in development |
| Xbox | Not supported |

The app does not assume that a Fallout 4 command or numeric identifier is automatically valid in Fallout: London.

**Most useful contribution:** a sanitized capture from a real Fallout: London session, including the initial handshake, several minutes of updates and a local-map packet. Remove personal/network information before sharing.

## Platform technology

| Platform | UI / language | Build output |
|---|---|---|
| iPhone / iPad | SwiftUI | Unsigned IPA |
| Android mobile / TV | Kotlin + Jetpack Compose | Mobile and TV-flavor debug APKs |
| Windows | Kotlin/JVM + Compose Multiplatform | MSI, portable EXE and ZIP |
| Linux | Kotlin/JVM + Compose Multiplatform | AppImage, DEB, RPM and Flatpak |

iOS is the visual and interaction reference implementation. Android and desktop currently use separate UI implementations; they must reproduce the same screens and workflows. See [PLATFORM_UI_PARITY.md](Documentation/PLATFORM_UI_PARITY.md). Protocol changes must also remain consistent across implementations.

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
- [UI scaffolding checklist](Documentation/SCAFFOLDING_CHECKLIST.md)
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

These references describe the Fallout 4 protocol. Upstream projects retain their own licenses; GPL-licensed code must not be copied here without a deliberate license-compatibility review.

## Building from source

The active development branch is `dev`; pushes to `dev` and `main` run the platform build workflows. The coordinated release process is documented in [Documentation/RELEASING.md](Documentation/RELEASING.md).

- **iOS:** macOS with Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen). Run `xcodegen generate`, open `AttaBoy.xcodeproj`, and build/test the `AttaBoy` scheme.
- **Android:** open `Android/` in Android Studio, or run the Gradle mobile/TV unit tests and assemble tasks from that directory.
- **Desktop (Windows/Linux):** open `Desktop/` in IntelliJ IDEA, or run `gradle test` inside it.
- **Protocol fixtures:** `python3 Shared/tools/generate_and_verify_fixtures.py` verifies shared test packets against the independent reference decoder.

## Contributing

Bug reports are welcome. Please use the issue template and include your platform, app version, Fallout version and relevant mods. Do **not** post private Team FOLON material, Bethesda assets or anything covered by private permissions.

Develop on `dev` and submit changes through the repository's established review/release workflow. CI must pass for the affected platforms. Keep source attribution and asset permissions with any third-party material.

## Legal and attribution

### Community map texture

The Fallout: London global-map texture is © its creator, **Carda**, and is distributed through [Nexus Mods #744](https://www.nexusmods.com/fallout4london/mods/744) as *Fallout London map for PyPipboyApp*. The texture is included with attribution under the author's stated asset-use and conversion permissions. Retain this credit when redistributing the texture; see [Documentation/LONDON_MAP.md](Documentation/LONDON_MAP.md).

### Project icon and game trademarks

The repository includes a default ATTA-Boy project icon for convenience. Android and desktop CI retrieve the corresponding PNG from the original companion repository at pinned commit `b2e544f4279ddfbe3184b573de04b4104906f7f3`; see [ASSETS.md](Documentation/ASSETS.md) for provenance and build details. **This is not a locked or mandatory icon:** this is an open-source project, and anyone creating a fork may replace, modify or remove the icon and use their own branding. Fork maintainers should update relevant asset references and CI configuration as needed.

Do not commit Bethesda game assets, decompiled proprietary code, private Team FOLON material or permission correspondence. Fallout, Pip-Boy and related marks and assets belong to their respective owners. This independent companion does not imply endorsement or affiliation.

**WITH THANKS TO TEAM FOLON**

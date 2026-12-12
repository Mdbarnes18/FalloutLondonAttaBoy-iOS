# Cross-Platform UI Parity Contract

**Release status: BLOCKED**

<!-- RELEASE_PARITY_STATUS: BLOCKED -->

iOS is the visual and interaction reference implementation. Every supported platform must expose the same user-facing feature set and equivalent workflows. Native controls may differ where required by the operating system, but a platform must not omit a screen, control, data view, map capability, setting, or feedback state merely because its UI is implemented separately.

This contract covers iPhone/iPad, Android mobile, Android TV/Fire TV, Windows, and Linux. Windows and Linux share the Compose Desktop implementation, but both packaged applications must be tested.

## Required application shell

| Element | iOS reference | Android mobile | Android TV / Fire TV | Windows | Linux |
|---|---|---|---|---|---|
| ATTA-Boy boot sequence and credit | Reference | Must match | Must match; remote operable | Must match | Must match |
| ATTA-Boy theme, typography, panel treatment, scanline/CRT presentation | Reference | Must match | Must match | Must match | Must match |
| World identity and London/Commonwealth selector | Reference | Must match | Must match | Must match | Must match |
| Connection state, live/demo/standby indicators | Reference | Must match | Must match | Must match | Must match |
| Settings entry point and complete settings groups | Reference | Must match | Must match; remote operable | Must match | Must match |
| Six primary destinations and selected-state navigation | STAT, MAP, ITEMS, RADIO, QUESTS, DATA | Must match | Must match; D-pad focus | Must match | Must match |
| Loading, empty, disconnected, stale-cache, error, and action-result states | Reference | Must match | Must match | Must match | Must match |
| Audio, haptic, and physical-control affordances where supported | Reference | Native equivalent | Remote/audio equivalent | Keyboard/audio equivalent | Keyboard/audio equivalent |

## Latest parity implementation — navigation shell

The current development slice aligns the Android and Compose Desktop navigation bars with the six iOS destinations:

- Android mobile and Android TV use the bundled STAT, MAP, ITEMS, RADIO, QUESTS, and DATA artwork, with the quest marker artwork used for QUESTS.
- Android navigation icon tint now follows the iOS amber theme rather than forcing the asset pack's default green tint.
- Android navigation is grouped for focus traversal and displays a visible focus state for remote/keyboard navigation.
- Windows and Linux now render the same six navigation icons from the original asset pack, with selected and keyboard-focus states.
- The parity gate remains BLOCKED: this is a navigation-shell improvement, not proof of complete screen parity or device/TV/desktop runtime QA.

## Required screen parity

| Screen | Required interface and behavior on every platform |
|---|---|
| STAT | HP/AP/radiation meters; level, XP, carry weight, SPECIAL; active effects; perks and perk details; limb/body condition; player status; medical controls and Auto-Stimpak status |
| MAP | London/Commonwealth world switching; all available bundled global-map textures and profile selection; correct coordinate transforms; player/location/quest/custom markers; location browser and notes; local-map snapshot viewer with pan/zoom; travel confirmation and clear unavailable-data states |
| ITEMS | Search; all inventory categories and filters; carry-weight summary; item selection/details; equipped/favorite/legendary state; ammo and equipped weapon/grenade summaries; aid/Doctor's Bag views; supported item actions with confirmation and result feedback |
| RADIO | Station list and current station/program; enabled/disabled/out-of-range states; volume/output controls where supported; command controls gated by verified capability and live connection |
| QUESTS | Active, available, completed, and failed quests; quest detail; objectives and status; map marker linkage; supported set/track actions with feedback |
| DATA | Hierarchical searchable database browser; player/quest/workshop/stat summaries; update log; filtering/pause where available; copy-all and complete TXT export; export metadata and privacy warning |
| SETTINGS | Game world; per-world demo/cache controls; discovery/manual IP/reconnect/disconnect; medical automation and threshold; audio/haptics/display preferences; data/cache management; experimental command/capability disclosures |

## Current audit (repository inspection)

This is a code-inspection baseline, not a claim of runtime verification. A shared protocol implementation does not count as UI parity.

| Platform | Shell / navigation | Screen parity | Packaging / runtime QA |
|---|---|---|---|
| iOS / iPadOS | Reference implementation | Reference implementation; individual feature verification remains tracked in [PIPBOY_FEATURE_PARITY.md](PIPBOY_FEATURE_PARITY.md) | Physical-device QA required |
| Android mobile | Six-destination navigation now uses bundled navigation artwork, amber iOS tint, and selected/focus states; broader shell presentation remains incomplete | Incomplete | Device QA required |
| Android TV / Fire TV | Six-destination navigation has visible focus treatment and Compose focus grouping for D-pad traversal; remote QA remains outstanding | Incomplete | TV hardware / emulator QA required |
| Windows | Six-destination Compose Desktop navigation now uses bundled navigation artwork and visible keyboard-focus states; broader shell presentation remains incomplete | Incomplete | Installer and portable launch QA required |
| Linux | Same six-destination Compose Desktop navigation and visible keyboard-focus states as Windows; broader shell presentation remains incomplete | Incomplete | AppImage, DEB, RPM and Flatpak launch QA required |

## Release-blocking acceptance checklist

A release is not eligible while this document says BLOCKED.

- [ ] All six destinations exist and are reachable on every platform.
- [ ] Every screen implements the required controls, data groups, details, and empty/loading/error states above.
- [ ] Settings and connection workflows are equivalent, including manual IP connection and per-world demo/cache behavior.
- [ ] World selection and map profile selection persist correctly and load the correct bundled texture on every platform.
- [ ] Every action has equivalent safety gating, confirmation, and result feedback; no platform reports unconfirmed success.
- [ ] Navigation works with touch, mouse/keyboard, and TV remote/D-pad on the applicable platforms.
- [ ] Layouts are usable at phone, tablet, TV, and desktop aspect ratios and scaling levels.
- [ ] Shared demo fixtures produce equivalent visible values across platforms; live data is never mislabeled as demo or vice versa.
- [ ] Automated UI/state tests cover each platform's required destinations and critical workflows.
- [ ] Manual smoke tests are recorded for each package format, including launching the Linux AppImage on a clean supported Linux environment.
- [ ] The parity audit is reviewed and this document is deliberately changed to READY only after all items pass.

## Development rule

Implement each feature as a complete vertical slice: shared data/state contract, platform UI, interactions, persistence, tests, and QA notes. Do not mark a feature complete because its protocol model exists or because the app compiles. Keep the release gate blocked until the entire platform matrix passes.
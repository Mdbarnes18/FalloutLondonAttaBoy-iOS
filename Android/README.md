# ATTA-Boy Android

The Android application uses Kotlin, Jetpack Compose, and the shared verified Fallout companion protocol. The same feature set is built as two installable variants:

- **Mobile** — phone and tablet launcher experience.
- **TV** — Android TV, Google TV, and Amazon Fire TV launcher experience, with a separate application ID so it can coexist with mobile.

Both variants reuse the same protocol, player model, inventory, DATA, MAP, RADIO, medical/RPC, settings, and cache implementation. TV-specific presentation and remote navigation are layered on top of those shared capabilities; the TV flavor must not fork or reimplement game data behavior.

## Build variants

From this directory:

```bash
gradle :app:testMobileDebugUnitTest :app:testTvDebugUnitTest
gradle :app:assembleMobileDebug :app:assembleTvDebug
```

The TV flavor has a minimum SDK of 23 to cover older 32-bit Fire TV hardware. No ABI restriction is applied, so the APK can run on supported 32-bit ARM and 64-bit ARM devices. The app currently ships no native ABI-specific libraries.

## TV integration

The `tv` flavor adds the Leanback launcher category and declares touchscreen hardware optional. The approved artwork pack is maintained separately under `TV/`; do not redraw, recolour, or replace the approved launcher icon. The TV banner resource and TV-specific backgrounds/panels/focus assets are wired in as the artwork import lands.

## Input and accessibility acceptance

- All primary actions must be reachable with D-pad up/down/left/right and Select/OK.
- Back must return from dialogs/details before leaving the current top-level section.
- Focus must be visible by shape as well as colour and restored after dialogs close.
- No touch-only gesture may be required to complete a core workflow.
- Text must remain legible at 10-foot viewing distance and respect TV safe areas.
- Confirm operation with both Android TV remotes and Fire TV remotes, including Back and Menu where available.

## Parity contract

STAT, inventory, DATA browser/export/logger, MAP, RADIO, connection/discovery/manual host, world selection, demo cache, settings, and medical controls must behave consistently with the mobile build. Differences are presentation/input only unless a platform capability genuinely differs.

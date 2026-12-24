# Shared client code

Android mobile, TV, Windows and Linux compile the sources in `kotlin`. Native adapters handle permission requests, launcher integration, settings, images, file export and feedback. The iOS and iPadOS client uses SwiftUI and the same protocol and offline worlds.

- `kotlin/GameLink.kt` owns game discovery, connection lifecycle, framing and serialized commands.
- `kotlin/Session.kt` handles live data, per-world caches, read-only mode and preferences.
- `test/CompanionTests.kt` runs against Android JVM unit tests and Compose Desktop tests. Its simulated game listens only on loopback and uses ephemeral ports.
- `demo/*.txt` contains base64 type-3 database payloads. Recreate the two files with `python3 Shared/tools/make_demo.py`.
- `fixtures/packets.json` contains 17 synthetic wire cases. Verify them with `python3 Shared/tools/generate_and_verify_fixtures.py`.

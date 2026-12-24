# Release process

All development and coordinated releases run from **`dev`**. Keep `main` stable and promote tested work deliberately.

## Automatic coordinated release

A single push to `dev` starts the release orchestrator. It waits for the iOS IPA, Android mobile + TV, Windows, and Linux workflows to finish successfully for the exact same source commit. The release is published only when:

1. All four platform workflows pass for the same commit.
2. The shared `VERSION` is the immediate successor to the latest published release.
3. `Documentation/PLATFORM_UI_PARITY.md` is explicitly marked `READY`.
4. All ten installable packages are present and non-empty.
5. The checksum file, detailed changelog, and build-provenance manifest are generated successfully.

The orchestrator runs only on `push` to `dev`, not on each individual `workflow_run` completion. This prevents four platform completions from racing to create multiple releases for one commit. Release jobs are serialized, and an existing tag is never overwritten.

When device verification is pending, the same job saves a combined test build with all ten packages, checksums and a manifest for 30 days. It leaves public tags and the next version untouched.

## Automatic version sequence

The root `VERSION` file always contains the **next version to build**, not the most recently published version.

- The rebuild starts at `1.10`, following the published `1.09` tag.
- After a successful release, automation advances `VERSION` to the next number (for example, `1.09` becomes `1.10`).
- The same post-release update archives the `Unreleased` changelog notes under the published version.
- The bot metadata commit does not start another build; the next developer push to `dev` uses the newly prepared version.
- Developers do not manually bump `VERSION`.

Versions use `MAJOR.MINOR` with a two-digit minimum minor component: `1.09`, `1.10`, `1.11`, and so on. The release workflow rejects skipped, repeated, malformed, or already-published versions.

## Release attachments

Every coordinated release contains:

- iOS unsigned IPA
- Android mobile APK
- Android TV / Fire TV APK
- Windows MSI installer
- Windows portable EXE
- Windows portable ZIP
- Linux AppImage
- Linux DEB
- Linux RPM
- Linux Flatpak
- SHA-256 checksum file
- Versioned Markdown changelog with direct download links
- JSON build manifest with source commit, workflow run IDs, package sizes, and SHA-256 digests

The IPA is unsigned and needs a compatible signing/sideloading workflow. Android APKs are debug builds for sideloading/testing.

## Release safety

- CI success proves only that configured tests, builds, and packaging checks passed; it does not prove live-game compatibility or visual parity.
- Do not change the parity marker to `READY` until every item in the platform audit has been implemented and verified, including Android TV/Fire TV and Linux runtime smoke tests.
- Keep the known-limitations text aligned with [README → Status](../README.md#status-what-works-and-what-is-unverified).
- Never overwrite an existing tag or publish from a commit whose required platform builds or parity audit are incomplete.

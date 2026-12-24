# Fallout Companion Development and Release Policy

**Effective:** 2026-11-15

## Project objective

Deliver the most intuitive, reliable Fallout: London / Fallout 4 companion experience across iOS, Android, Windows, and Linux. iOS is the behavioral reference where platform-native conventions differ, but feature scope and status must be documented consistently on every platform.

## Definition of a complete build

A build is complete only when all of the following are true:

1. The same source commit and shared application version are used by all four platform builds.
2. iOS simulator tests and the required protocol/fixture checks pass.
3. Android unit tests and packaging pass.
4. Windows tests and installer/portable packaging pass.
5. Linux tests and DEB/RPM/AppImage/Flatpak packaging pass.
6. Required assets are present in the built platform packages and resource lookups are validated.
7. The release is published with all ten installable packages, SHA-256 checksums, a detailed versioned changelog, and a build-provenance JSON manifest.
8. Release notes clearly identify unsigned/debug packages and disclose live-game verification limitations.

A partial platform build is a CI artifact, not a complete coordinated release.

## Release attachments

Every complete release must include:

- iOS unsigned IPA
- Android mobile APK
- Android TV / Fire TV APK
- Windows MSI installer
- Windows portable EXE
- Windows portable ZIP archive
- Linux AppImage
- Linux DEB
- Linux RPM
- Linux Flatpak
- SHA256SUMS text file
- Versioned Markdown changelog with direct download links and detailed changes
- JSON build manifest containing source commit, platform workflow run IDs, package sizes, and SHA-256 digests

Use sequential release versions in `MAJOR.MINOR` format with a two-digit minimum minor component: `1.09`, `1.10`, `1.11`, and so on. The root `VERSION` file contains the next version to build. After all four platform workflows pass for the same `dev` commit, the release workflow validates the immediate successor, requires the cross-platform parity audit to be `READY`, and publishes the coordinated package set. It then archives the released `Unreleased` changelog section and automatically advances `VERSION` to the next number using a bot commit that does not trigger another build. Developers do not manually bump the version. The release workflow is triggered once per push to `dev` (not once per platform workflow completion) and serializes release jobs to prevent duplicate tags. Never overwrite an existing tag; a version collision or skipped/repeated version must fail the workflow.

## Visual integration standard

Assets must be used by visible application UI, not merely copied into repositories or build bundles. Each screen should communicate its function and each interactive control should communicate its state. Verify normal, selected, pressed/active, disabled, warning, and error states where applicable.

Use Fallout Companion and the shared radio tower mark on every launcher, export and package. Keep map credits with the project.

## Safety and honesty

- Demo/cached data must be clearly marked and must not issue live-game commands.
- A command is not successful until the game confirms it or a subsequent database update demonstrates the expected change.
- Keep unverified commands experimental and disabled by default.
- Visual-reference artwork must be labelled as such while its underlying feature is not implemented.
- Do not describe passing CI as proof of live-game compatibility or full feature parity.

## Branch and review discipline

- `dev` is the active development and coordinated-release branch. All four platform workflows validate both `dev` and `main`; coordinated releases are assembled after all four builds pass for the same commit.
- Keep `main` stable; promote tested, release-ready `dev` work to `main` only through an intentional integration/release step.
- Integrate substantial work through a focused pull request targeting `dev`.
- Keep asset provenance and links to archived sources in [the asset guide](ASSETS.md).
- Keep broad cross-platform changes reviewable and avoid direct-to-main changes.
- Do not merge a draft PR or declare a complete build until the acceptance gates above are satisfied.

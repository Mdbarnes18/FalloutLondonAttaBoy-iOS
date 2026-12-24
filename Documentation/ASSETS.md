# Fallout Companion artwork

The master [radio tower and gear](../Assets/FalloutCompanion.png) was generated for this app in amber and olive. The 1024 × 1024 opaque PNG is also used in the Apple icon catalog and the in-app CompanionMark image set. Android copies the master into its generated drawable directory. The TV flavor also uses a 320 × 180 banner with the name Fallout Companion. Windows generates a multi-size ICO and Linux packages the PNG.

The launch screen reads “With thanks to Bethesda and Team FOLON”. The original icon and platform art packs are retained as references. Forks can replace branding. Update the icon catalog, TV banner, master source and screenshots together when changing the mark.

The six tab icons share one set of 24-unit line drawings. Edit [navigation.py](../Shared/tools/navigation.py), then run `python3 Shared/tools/navigation.py` to regenerate the native Swift and Kotlin geometry. CI checks for mismatched versions.

The [London texture](LONDON_MAP.md) is credited to Carda. See [multi-game support](MULTI_GAME_SUPPORT.md) for the Commonwealth map source and calibration. These map textures and third-party reference materials have their own attribution requirements.

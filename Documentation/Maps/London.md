# Fallout: London — map assets

This folder contains the offline world-map texture used by the Fallout: London map view.

## Bundled texture

| File | Format | Map profile |
|---|---|---|
| `mapgreyscale-4k.png` | PNG | `greyscale-4k` |

The texture is loaded from the app bundle at `Maps/London/mapgreyscale-4k.png`. Keep the filename and folder name unchanged unless the corresponding entry in `Apps/Apple/Sources/MapTextureProfile.swift` is updated as well.

## Source and attribution

Map texture by **Carda**, from [Fallout London map for PyPipboyApp — Nexus Mods #744](https://www.nexusmods.com/fallout4london/mods/744).

Retain this attribution and follow the creator's applicable asset-use terms when copying or redistributing the image. Public availability by itself does not establish a Creative Commons licence.

## Map alignment

The London profile uses the 4K image anchor points defined in `MapTextureProfile.swift`:

- North-west: (138, 138)
- North-east: (3958, 138)
- South-west: (138, 3958)

These image points correspond to the shared Fallout world-coordinate anchors in `MapCoordinateTransform.swift`. Do not crop, resize, or recompress the texture without recalibrating the anchors and updating the coordinate-transform tests.

The app overlays live player and location markers on this texture when the Fallout: London world profile is selected. The local-map snapshot is a separate view.

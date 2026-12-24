# Fallout: London global map integration

## Community map credit

The global-map texture is by **Carda**, distributed as *Fallout London map for PyPipboyApp* (Nexus Mods mod 744, version 1.1).

Source: https://www.nexusmods.com/fallout4london/mods/744

The texture is included in this repository with attribution under the author's stated asset-use and conversion permissions. Retain this credit when redistributing the image.

## Texture and calibration

The map replaces PyPipboyApp's `mapgreyscale-4k.png`, so its image-space calibration follows the PyPipboyApp `greyscale-4k` profile:

- File: `Assets/Maps/London/mapgreyscale-4k.png`
- Image size: 4096 × 4093 pixels
- Format: PNG, RGBA
- NW image anchor: (138, 138)
- NE image anchor: (3958, 138)
- SW image anchor: (138, 3958)

The supplied V1.1 archive was inspected before the PNG was committed. The image is stored without resizing or cropping.

## Coordinate conversion

Fallout Companion ports PyPipboyApp's affine axis-aligned world-to-map conversion. The world anchors used by the PyPipboyApp global-map profile are:

- NW world: (-135168, 102400)
- NE world: (114688, 102400)
- SW world: (-135168, -147456)

`Apps/Apple/Sources/MapCoordinateTransform.swift` converts those world coordinates to normalized image coordinates. Regression tests cover the three anchor points, the center and the supplied texture dimensions.

## Current integration status

The source PNG, coordinate transform and anchor tests are committed. The current `LondonMapView` still renders the live coordinate plot on its grid; the image has **not yet been wired into the app's map-screen background or added to the iOS app's bundled resources**. Android and desktop image-backed map rendering are also outstanding.

Do not describe the image as an active in-app basemap until resource bundling, rendering and marker alignment have been implemented and tested.

## Attribution to display in-app

> London map texture by Carda — *Fallout London map for PyPipboyApp* (Nexus Mods #744). Used with attribution under the author's stated asset-use and conversion permissions.

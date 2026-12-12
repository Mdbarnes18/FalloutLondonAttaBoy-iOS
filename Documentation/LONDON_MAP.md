# Fallout London global map integration

## Community map credit

The London global-map texture is by **Carda**, distributed as *Fallout London map for PyPipboyApp* (Nexus Mods mod 744, version 1.1). The author permits asset use and conversion provided Carda is credited.

Source: https://www.nexusmods.com/fallout4london/mods/744

The map is intended to replace PyPipboyApp's `mapgreyscale-4k.png`. Its image-space calibration therefore follows the PyPipboyApp `greyscale-4k` map profile:

- Image size: 4096 × 4093 (verified from the supplied V1.1 archive)
- NW image anchor: (138, 138)
- NE image anchor: (3958, 138)
- SW image anchor: (138, 3958)

## Coordinate conversion

ATTA-Boy ports PyPipboyApp's affine axis-aligned world-to-map conversion. The global Pip-Boy world anchors used by PyPipboyApp are:

- NW world: (-135168, 102400)
- NE world: (114688, 102400)
- SW world: (-135168, -147456)

`Sources/MapCoordinateTransform.swift` converts those world coordinates to normalized image coordinates. The same transform can be shared by all clients so player, location, quest, and custom markers stay aligned.

## Asset status

The coordinate transform and anchor regression tests are implemented. The original 4K PNG was supplied by the project owner in the V1.1 archive and verified as `mapgreyscale-4k.png` (4096 × 4093, RGBA, 3,283,870 bytes). The archive contains only this PNG. The image still needs to be committed as a binary resource before the image-backed London map can be enabled. Do not substitute the small world-selection icon (`world_london`) for the full global map.

## Attribution to display in-app

"London map texture by Carda — Fallout London map for PyPipboyApp (Nexus Mods #744). Used under the author's asset-use and conversion permissions."

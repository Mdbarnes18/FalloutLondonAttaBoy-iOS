# Fallout 4 — Commonwealth map assets

This folder contains the six offline world-map textures available to the Commonwealth map-style selector.

## Included textures

| Profile ID | Map style | File |
|---|---|---|
| `default` | Original Map | `mapgreyscale.png` |
| `defaultcolor` | Original Map (Color) | `mapcolor.png` |
| `greyscale-4k` | Greyscale Map (4K) | `mapgreyscale-4k.png` |
| `threadlevel-4k` | Thread-Level Map (4K) | `mapthreatlevel-4k.png` |
| `satview` | Satellite View | `satview.jpg` |
| `satview-color` | Satellite View (Color) | `satview-color.jpg` |

These names must match the entries in `Apps/Apple/Sources/MapTextureProfile.swift`. If a file is renamed or replaced, update that profile as well.

## Calibration

Each profile stores its own image-space anchor points. The corresponding Fallout world-coordinate anchors are shared:

- North-west: (-135168, 102400)
- North-east: (114688, 102400)
- South-west: (-135168, -147456)

| Image family | North-west | North-east | South-west |
|---|---:|---:|---:|
| Standard maps | (69, 69) | (1979, 69) | (69, 1979) |
| 4K maps | (138, 138) | (3958, 138) | (138, 3958) |
| Satellite maps | (-58, 454) | (3852, 454) | (-58, 4350) |

The satellite coordinates intentionally extend beyond the usual image bounds. Do not clamp or normalize these anchor values to the standard-map range. The renderer reads each bundled image's actual dimensions at runtime.

## Bundling and runtime use

The iOS target bundles the complete `Assets/Maps` directory. The map view loads the selected texture from `Maps/Commonwealth/`, then draws the live player position and available location markers over it. The selected Commonwealth map style is persisted independently from the London map style.

The local-map snapshot remains a separate view; these files are global-map backgrounds.

## Source and redistribution

These are community-sourced map images. The exact source/creator and applicable licence or reuse terms should be recorded here when confirmed. Keep any available source attribution and comply with the creator's and hosting platform's terms. Do not describe the images as Creative Commons-licensed solely because they are publicly accessible.

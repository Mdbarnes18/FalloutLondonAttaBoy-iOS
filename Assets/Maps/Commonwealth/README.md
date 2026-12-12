# Fallout 4 — Commonwealth map assets

This directory contains the six global-map variants used by the Commonwealth map-style selector on iOS:

| Profile ID | Display label | Image file | Colorable | Image anchors (NW, NE, SW) |
|---|---|---|---|---|
| `default` | Original Map | `mapgreyscale.png` | Yes | (69,69), (1979,69), (69,1979) |
| `defaultcolor` | Original Map (Color) | `mapcolor.png` | No | (69,69), (1979,69), (69,1979) |
| `greyscale-4k` | Greyscale Map (4K) | `mapgreyscale-4k.png` | Yes | (138,138), (3958,138), (138,3958) |
| `threadlevel-4k` | Thread-Level Map (4K) | `mapthreatlevel-4k.png` | No | (138,138), (3958,138), (138,3958) |
| `satview` | Satellite View | `satview.jpg` | Yes | (-58,454), (3852,454), (-58,4350) |
| `satview-color` | Satellite View (Color) | `satview-color.jpg` | No | (-58,454), (3852,454), (-58,4350) |

The anchor values above are image-pixel coordinates. The three corresponding Fallout world anchors are shared by the Commonwealth profiles:

- North-west: (-135168, 102400)
- North-east: (114688, 102400)
- South-west: (-135168, -147456)

Do not normalize the satellite anchors to match the standard maps. Their negative and extended pixel coordinates are intentional and are required for accurate marker alignment. The renderer reads each image's actual pixel dimensions from the bundled resource.

## Bundling and use

The iOS XcodeGen target copies the complete `Assets/Maps` folder into the app bundle. The map screen loads the selected profile from `Maps/Commonwealth/`, overlays live player and discovered/visible location markers, and remembers the selected Commonwealth style separately from the London style.

These files are community-sourced map imagery. Keep the source credit and comply with the applicable creator/platform terms; availability on public websites alone does not establish a Creative Commons licence.

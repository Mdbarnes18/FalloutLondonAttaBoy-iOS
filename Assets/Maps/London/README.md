# Fallout: London map assets

Place the community global-map texture in this directory:

```
Assets/
└── Maps/
    └── London/
        ├── README.md
        └── mapgreyscale-4k.png
```

## Required texture

- Filename: `mapgreyscale-4k.png`
- Expected dimensions: 4096 × 4093 pixels
- Format: PNG (RGBA)
- Source: Carda, [Fallout London map for PyPipboyApp — Nexus Mods #744](https://www.nexusmods.com/fallout4london/mods/744)

The image is calibrated to the PyPipboyApp `greyscale-4k` profile. Keep the filename unchanged so the app can load it by a stable resource name.

## Attribution

London map texture by Carda — *Fallout London map for PyPipboyApp* (Nexus Mods #744). Used with attribution under the author's stated asset-use and conversion permissions.

## Integration note

The map image is a bundled app resource, not an app icon or a world-selection thumbnail. The app should display it only for the Fallout: London world and overlay live player/location markers using `MapCoordinateTransform.falloutGlobal`.

Do not commit a resized, recompressed, or cropped replacement without recalibrating the image anchors and updating the coordinate-transform tests.

# QA REPORT

Run on the build directory before packaging; the delivered archive is re-extracted and re-verified separately.

```
files: 98
PASS  no empty files
PASS  all 54 required PNGs present
PASS  every PNG has exactly the specified pixel dimensions
PASS  overview preview sheet reaches every section (content present at the bottom of the sheet)
PASS  all 28 SVG filenames from the brief exist
PASS  28 SVGs well-formed, self-contained, no raster/script/metadata
PASS  every SVG colour belongs to the ATTA-Boy palette
PASS  panels and focus overlays are transparent at the corners
PASS  focus rings leave the control centre visible (centre alpha is only the faint tint)
PASS  AppIcon-Original.png unchanged (sha256 de5b1fb6dda454f3...)
PASS  launcher icon is the approved icon scaled only (pixel-identical to a plain resize; corners transparent)
PASS  4K splash present
PASS  8 screens: 0 elements outside the 96/54 px safe area
PASS  smallest text in the screens is 20 px (>= 20)
PASS  lowest text contrast in the checked pairs is 7.1:1 (>= 7:1)
total size on disk: 68.6 MB
```

Issues: none

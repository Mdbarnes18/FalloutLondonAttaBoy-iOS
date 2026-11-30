# ATTA-Boy TV Asset Pack (Android TV / Google TV / Amazon Fire TV)

A television-specific extension of the existing ATTA-Boy asset pack. It adds launcher/store artwork, 16:9 backgrounds, large-format panels, remote-control focus states, remote glyphs, connection illustrations and eight reference screens. **Nothing in the existing mobile pack was modified or duplicated.** Existing icons, buttons and panels are *referenced* (see `Manifest/tv_asset_manifest.csv`, status "Reused"), not copied.

Assets are plain PNG/SVG, so they are independent of the CPU architecture: the same files serve 32-bit ARM (`armeabi-v7a`) and 64-bit ARM (`arm64-v8a`) builds.

## Brand integrity

* `AppIcon-Original.png` is untouched (SHA-256 recorded and re-checked in `QA_REPORT.md`).
* The launcher icon, Fire TV large icon, banner, promo and splash use **the approved icon scaled only** (no recolour, border, shadow or rounded corners).
* The application name in the banner, promo and splash is the **authentic logotype extracted from the approved icon** (bright lettering turned into transparency, colours and scanline texture unchanged), not retyped in another font. See `Source/brand.py`.

## Palette

Phosphor `#4CFF7F`, dim phosphor `#2F9E58`, olive `#7A8A3C`, military green `#4B5A32`, charcoal `#23261F`, black `#0B0D0A`, industrial grey `#7B7F73`, aged brass `#B08D3E`, muted amber `#E3A12F`. One additional token, the phosphor highlight `#D9FFE3`, already exists in the mobile pack and is used only for focus-bracket and pressed-state highlights. QA checks that every colour in every SVG belongs to this set.

## Folders

```
TV/
  Launcher/       banner, launcher icon, Fire TV store art, splash (+ android-res/ with the xhdpi resources)
  Backgrounds/    tv_bg_terminal / commonwealth / london / connection / settings (1920x1080), 4K/ masters (3840x2160)
  Panels/         9 panels, status bar, navigation rail, dividers (SVG + PNG)
  Focus/          8 focus / pressed / disabled / selected-marker assets (SVG + PNG)
  Remote/         6 remote-button glyphs (SVG + PNG)
  Connection/     5 connection illustrations (SVG + PNG)
  Screens/        8 reference compositions (1920x1080 PNG)
  Previews/       tv_assets_overview.png, tv_screens_overview.png
  Manifest/       tv_asset_manifest.csv, nine_slice.json
  Source/         generator scripts
```

## Launcher & store

| File | Size | Use |
|---|---|---|
| `Launcher/tv_banner_1280x720.png` | 1280x720 | Master. Opaque. Icon + logotype on the terminal background. |
| `Launcher/android-res/drawable-xhdpi/tv_banner.png` | 320x180 | `android:banner="@drawable/tv_banner"` on the application/activity. |
| `Launcher/tv_launcher_icon_512.png` | 512x512 | Master, transparent corners kept. |
| `Launcher/android-res/mipmap-xhdpi/tv_launcher_icon.png` | 160x160 | TV launcher icon resource. |
| `Launcher/firetv_large_icon_512.png` | 512x512 | Fire TV Appstore large icon (transparent). |
| `Launcher/firetv_large_icon_512_opaque.png` | 512x512 | Same artwork flattened on black, if the Amazon portal rejects transparency (I could not verify the portal's rule). |
| `Launcher/firetv_promo_1920x1080.png` | 1920x1080 | Promotional artwork master; resize/crop to the portal's required sizes. |
| `Launcher/tv_splash_1920x1080.png`, `tv_splash_3840x2160.png` | 1920x1080 / 3840x2160 | Splash: icon and logotype only, no loading text. |

Backgrounds: five 1920x1080 files (names fixed by the brief) plus 3840x2160 masters in `Backgrounds/4K/`. They are deliberately dark and low-detail; scanlines are restrained and glow is minimal so text and focus rings stay legible.

## Components

### Panels
| File | Design size | Purpose | Screens |
|---|---|---|---|
| `tv_panel_main.svg` / `.png` | 1200x700 | Main content panel (lists, detail areas). | All |
| `tv_panel_secondary.svg` / `.png` | 600x400 | Secondary content panel (side detail, sub-lists). | All |
| `tv_panel_wide.svg` / `.png` | 1600x300 | Wide information panel (summaries, banners, help rows). | Dashboard, Settings |
| `tv_navigation_rail.svg` / `.png` | 240x900 | Vertical navigation rail; 100 px item slots (matches tv_focus_navigation). | Connection, Settings, Help |
| `tv_status_bar.svg` / `.png` | 1600x100 | Top status bar: title left, world/mode centre, connection right. | All |
| `tv_connection_panel.svg` / `.png` | 800x400 | Connection status panel: header strip plus a recessed status well. | Connection |
| `tv_notification_panel.svg` / `.png` | 900x240 | Notification toast with accent bar. | All |
| `tv_dialog_panel.svg` / `.png` | 1000x600 | Dialog panel: header band, body, action footer (y 504). | All |
| `tv_divider.svg` / `.png` | 1600x8 | Section divider. | All |

All panels are nine-sliceable: see `Manifest/nine_slice.json` (insets in design pixels; scale them by target/design size, never stretch the corner regions).

### Focus states
| File | Design size | Purpose | Screens |
|---|---|---|---|
| `tv_focus_button.svg` / `.png` | 512x128 | Focus ring for buttons: triple-band outline + bright corner brackets (shape, not colour alone). | All |
| `tv_focus_card.svg` / `.png` | 512x320 | Focus ring for cards / tiles. | Dashboard, Inventory, Connection |
| `tv_focus_navigation.svg` / `.png` | 400x100 | Focus for navigation-rail items: left bar + chevron. | Connection, Settings, Help |
| `tv_focus_tab.svg` / `.png` | 400x100 | Focus for top tabs: outline plus thick underline bar. | Dashboard, Inventory, Data, Map, Radio |
| `tv_focus_row.svg` / `.png` | 1200x96 | Focus for list rows: left arrow + brackets. | Inventory, Data, Radio, Connection |
| `tv_focus_marker.svg` / `.png` | 64x64 | Selected-item marker (diamond with check). Combine with a focus ring to show "focused and selected". | All |
| `tv_control_disabled.svg` / `.png` | 512x128 | Disabled control: dashed grey outline with diagonal hatching; no glow, no brackets. | All |
| `tv_control_pressed.svg` / `.png` | 512x128 | Pressed state: filled body with inset edge lines inside the focus ring. | All |

Focus design rules followed: (1) each ring is a **dark keyline / bright phosphor / dark keyline** sandwich, so it reads on dark and on green; (2) focus is signalled by **shape as well as colour** (bright corner brackets, left bar/arrow, thick underline); (3) *selected* is a separate diamond marker, so "focused", "selected", "pressed" and "disabled" are all distinguishable; (4) nothing flashes or animates. The mobile `button_selected`, `button_pressed`, `selection_highlight`, `sel_arrow` and `sel_bracket` were used as the visual reference.

### Remote glyphs
| File | Design size | Purpose | Screens |
|---|---|---|---|
| `tv_remote_dpad.svg` / `.png` | 128x128 | D-pad glyph for help / control hints. | Help, hint bars |
| `tv_remote_select.svg` / `.png` | 128x128 | Select / OK glyph. | Help, hint bars |
| `tv_remote_back.svg` / `.png` | 128x128 | Back glyph. | Help, hint bars |
| `tv_remote_menu.svg` / `.png` | 128x128 | Menu / Options glyph. | Help, hint bars |
| `tv_remote_media.svg` / `.png` | 128x128 | Play / Pause glyph. | Radio, Help |
| `tv_remote_voice.svg` / `.png` | 128x128 | Voice input glyph. | Help |

For on-screen hints and help only; real input handling stays in the app.

### Connection illustrations
| File | Design size | Purpose | Screens |
|---|---|---|---|
| `tv_connection_pc.svg` / `.png` | 800x500 | The PC running the game; this device connects to it. | Connection |
| `tv_connection_discovery.svg` / `.png` | 800x500 | Searching the network; one PC found (bracketed), others dimmed. | Connection |
| `tv_connection_success.svg` / `.png` | 512x512 | Connected. | Connection |
| `tv_connection_error.svg` / `.png` | 512x512 | Connection failed (octagon + X in amber; shape differs from success). | Connection |
| `tv_connection_manual.svg` / `.png` | 512x512 | Numeric-friendly manual IP entry: four octet blocks and an on-screen keypad (no digits drawn; the app renders them). | Connection |

No text is embedded; the app renders IP octets, labels and translations. The manual-entry illustration shows the numeric-friendly layout (four octet blocks + keypad) the brief asks for.

## Reference screens

`Screens/tv_screen_*.png` (dashboard, inventory, data, map, radio, connection, settings, help). They are **reference compositions**, not backgrounds to ship: every control must be built from the component assets. Values and names ("ITEM NAME 03", "PC NAME 01", numbers) are **placeholders, not game data**; the map viewport carries no map artwork (a reticle overlay and generic markers only). Mock-up text uses DejaVu Sans Mono as a stand-in for the app's monospaced system font.

## Readability

* 1080p safe area: x 96-1824, y 54-1026. QA checks every placed element of all eight screens against it (0 violations).
* Text sizes used in the mock-ups: 20, 22, 24, 26, 28, 30, 32, 34, 36, 40, 52 px (minimum 20 px, as the brief requires 18-20 px or more); headings 32-52 px, body 24-30 px.
* Contrast (WCAG ratio, computed from the actual files):

| Pair | Ratio |
|---|---|
| Primary text (phosphor) on rendered panel (32, 35, 29) | 12.1:1 |
| Secondary text (phosphor 80%) on rendered panel | 7.9:1 |
| Warning text (amber) on rendered panel | 7.1:1 |
| Dark text on selected (phosphor) button | 14.8:1 |
| Primary text on brightest 0.5% of tv_bg_terminal | 13.2:1 |
| Primary text on brightest 0.5% of tv_bg_commonwealth | 9.7:1 |
| Primary text on brightest 0.5% of tv_bg_london | 9.6:1 |
| Primary text on brightest 0.5% of tv_bg_connection | 12.7:1 |
| Primary text on brightest 0.5% of tv_bg_settings | 13.5:1 |

## Integration notes

* Keep the TV UI in its own product flavor/source set; these files live in `TV/` and do not touch the phone build.
* Declare `android:banner` and the TV icon on the TV launcher activity (`LEANBACK_LAUNCHER`) and mark touchscreen as not required; those are code/manifest tasks outside this asset pack.
* Prefer the SVG masters (convert to VectorDrawable or draw with Compose `Painter`) for panels and focus rings so they stay crisp at 4K; the PNG exports are provided at the specified design sizes. If you need 9-patch PNGs for TV, say so and they can be generated as in the mobile pack.
* The mock-up shows one focused element per screen with the active tab/category shown by the selected marker. Restore focus to the previously focused element when a dialog closes.

## Not done / limits

* Not tested on real Android TV or Fire TV hardware, and the Amazon submission portal's exact image requirements were not checked.
* The 4K backgrounds and splash are masters; the SVG assets scale without them.
* No animation assets (focus is static by design).
* The logotype is extracted from a 1024 px icon, so it is sharp up to roughly its source size; for larger store art, request the vector logo from the brand owner.

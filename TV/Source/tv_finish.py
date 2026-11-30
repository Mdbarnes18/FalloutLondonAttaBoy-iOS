import os, sys, json, csv, shutil, glob, hashlib, zipfile, re, math
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import xml.etree.ElementTree as ET
from svgr import render_svg
from palette import PAL
import tv_def, tv_raster as R, brand
from tv_build import ROOT, ZIP, ICON_SHA, REG, P, reg, save_png, save_text
EXIST = R.EXIST
FB = '/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf'
def font(sz): return ImageFont.truetype(FB, sz)
def load(rel): return Image.open(os.path.join(ROOT, rel)).convert('RGBA')
BRIEF_REUSE = ['nav_stat', 'nav_inventory', 'nav_data', 'nav_map', 'nav_radio', 'nav_menu', 'conn_connected', 'conn_connecting', 'conn_disconnected', 'status_ok', 'status_warning', 'status_error', 'status_info',
    'ctl_back', 'ctl_chevron_up', 'ctl_chevron_down', 'ctl_chevron_left', 'ctl_chevron_right', 'sel_arrow', 'sel_bracket', 'selection_highlight', 'button_normal', 'button_selected', 'button_pressed', 'button_disabled',
    'panel_clean', 'panel_inset', 'panel_notification', 'panel_warning', 'frame_screen_clean', 'frame_screen_worn', 'corner_commonwealth', 'corner_london', 'divider_commonwealth', 'divider_london', 'map_compass', 'map_player',
    'map_quest', 'map_location_browser', 'cat_weapons', 'cat_apparel', 'cat_aid', 'cat_ammo', 'cat_food', 'cat_misc', 'med_stimpak', 'med_radaway', 'med_autodoc', 'med_doctors_bag']
def merge_reg():
    for p in sorted(glob.glob('/tmp/treg_*.json')): REG.update(json.load(open(p)))
# ------------------------------------------------------------------ previews
def previews():
    W = 2400; CANVAS_H = 5200; im = Image.new('RGB', (W, CANVAS_H), (11, 13, 10)); d = ImageDraw.Draw(im); y = 16
    def title(t): nonlocal y; d.text((20, y), t, fill=(76, 255, 127), font=font(24)); y += 40
    def paste(img, x, yy, cap):
        im.paste(img, (x, yy), img if img.mode == 'RGBA' else None); d.text((x, yy + img.height + 4), cap, fill=(140, 165, 130), font=font(14))
    title('LAUNCHER & STORE ARTWORK'); x = 20; row = 0
    for rel, w, cap in (('Launcher/tv_banner_1280x720.png', 560, 'tv_banner (master 1280x720)'), ('Launcher/android-res/drawable-xhdpi/tv_banner.png', 320, 'tv_banner xhdpi 320x180'), ('Launcher/tv_launcher_icon_512.png', 256, 'tv_launcher_icon_512'),
                        ('Launcher/android-res/mipmap-xhdpi/tv_launcher_icon.png', 160, 'xhdpi 160x160'), ('Launcher/firetv_large_icon_512_opaque.png', 256, 'firetv_large_icon (opaque alt)'), ('Launcher/firetv_promo_1920x1080.png', 560, 'firetv_promo'), ('Launcher/tv_splash_1920x1080.png', 560, 'tv_splash')):
        a = load(rel); a = a.resize((w, int(a.height*w/a.width)), Image.LANCZOS)
        if x + w > W - 20: x = 20; y += 330
        paste(a, x, y, cap); row = max(row, a.height); x += w + 28
    y += 340; title('BACKGROUNDS (1920x1080)'); x = 20
    for k in R.BG_NAMES:
        a = load(f'Backgrounds/tv_bg_{k}.png').resize((448, 252), Image.LANCZOS); paste(a, x, y, f'tv_bg_{k}'); x += 468
    y += 290; title('PANELS (design size, scaled to fit)'); x = 20; rowh = 0
    for a in [a for a in tv_def.ASSETS if a['folder'] == 'Panels']:
        s = min(1.0, 700/a['w'], 420/max(a['h'], 1)); g = load(f'Panels/{a["id"]}.png'); g = g.resize((max(1, int(a['w']*s)), max(1, int(a['h']*s))), Image.LANCZOS)
        if x + g.width > W - 20: x = 20; y += rowh + 36; rowh = 0
        paste(g, x, y, a['id']); x += g.width + 30; rowh = max(rowh, g.height)
    y += rowh + 50; title('FOCUS STATES - on dark and on dim green'); x = 20; rowh = 0
    for a in [a for a in tv_def.ASSETS if a['folder'] == 'Focus']:
        g = load(f'Focus/{a["id"]}.png'); s = min(1.0, 560/a['w']); g = g.resize((int(a['w']*s), int(a['h']*s)), Image.LANCZOS)
        if x + g.width*2 + 40 > W - 20: x = 20; y += rowh + 36; rowh = 0
        for k, bg in enumerate(((11, 13, 10), (47, 158, 88))):
            tile = Image.new('RGBA', (g.width + 16, g.height + 16), bg + (255,)); tile.alpha_composite(g, (8, 8)); im.paste(tile.convert('RGB'), (x + k*(g.width + 24), y))
        d.text((x, y + g.height + 20), a['id'], fill=(140, 165, 130), font=font(14)); x += g.width*2 + 70; rowh = max(rowh, g.height)
    y += rowh + 56; title('REMOTE GLYPHS & CONNECTION ILLUSTRATIONS'); x = 20; rowh = 0
    for a in [a for a in tv_def.ASSETS if a['folder'] in ('Remote', 'Connection')]:
        g = load(f'{a["folder"]}/{a["id"]}.png'); s = 1.0 if a['folder'] == 'Remote' else 0.5; g = g.resize((int(a['w']*s), int(a['h']*s)), Image.LANCZOS)
        if x + g.width > W - 20: x = 20; y += rowh + 36; rowh = 0
        paste(g, x, y, a['id']); x += g.width + 30; rowh = max(rowh, g.height)
    y += rowh + 50
    assert y <= CANVAS_H, f'overview sheet needs {y}px but canvas is {CANVAS_H}px'
    save_png(im.crop((0, 0, W, y)), 'Previews/tv_assets_overview.png', purpose='Preview sheet of all new TV assets (built from the exported files).', screen='n/a', status='New')
    names = ['dashboard', 'inventory', 'data', 'map', 'radio', 'connection', 'settings', 'help']
    sh = Image.new('RGB', (1920, 2160))
    for i, n in enumerate(names): sh.paste(load(f'Screens/tv_screen_{n}.png').convert('RGB').resize((960, 540), Image.LANCZOS), ((i % 2)*960, (i//2)*540))
    save_png(sh, 'Previews/tv_screens_overview.png', purpose='Contact sheet of the eight reference screens.', screen='n/a', status='New')
# ------------------------------------------------------------------ contrast
def lin(c): c = c/255.0; return c/12.92 if c <= 0.04045 else ((c + 0.055)/1.055)**2.4
def lum(rgb): return 0.2126*lin(rgb[0]) + 0.7152*lin(rgb[1]) + 0.0722*lin(rgb[2])
def ratio(a, b): la, lb = lum(a), lum(b); hi, lo = max(la, lb), min(la, lb); return (hi + 0.05)/(lo + 0.05)
def contrast_table():
    """Ratios measured against the panel colour as actually rendered (sampled from a real screen), not an assumed flat colour."""
    C = (76, 255, 127); T2 = (67, 207, 106); AMB = (227, 161, 47); K = (11, 13, 10)
    scr = np.asarray(Image.open(os.path.join(ROOT, 'Screens/tv_screen_dashboard.png')).convert('RGB'))
    H = tuple(int(v) for v in np.median(scr[500:700, 672:696].reshape(-1, 3), axis=0))
    rows = [(f'Primary text (phosphor) on rendered panel {H}', ratio(C, H)), ('Secondary text (phosphor 80%) on rendered panel', ratio(T2, H)), ('Warning text (amber) on rendered panel', ratio(AMB, H)), ('Dark text on selected (phosphor) button', ratio(K, C))]
    for k in R.BG_NAMES:
        a = np.asarray(Image.open(os.path.join(ROOT, f'Backgrounds/tv_bg_{k}.png')).convert('RGB').resize((480, 270)), dtype=np.float64)
        L = 0.2126*np.vectorize(lin)(a[..., 0].ravel()) + 0.7152*np.vectorize(lin)(a[..., 1].ravel()) + 0.0722*np.vectorize(lin)(a[..., 2].ravel()); p = float(np.percentile(L, 99.5))
        rows.append((f'Primary text on brightest 0.5% of tv_bg_{k}', (lum(C) + 0.05)/(p + 0.05)))
    return rows
# ------------------------------------------------------------------ docs
def write_docs(used):
    ct = contrast_table(); sizes = sorted({s for v in used['sizes'].values() for s in v})
    folders = {}
    for r, m in REG.items(): folders.setdefault(r.split('/')[0], []).append(r)
    def table(folder):
        rows = [a for a in tv_def.ASSETS if a['folder'] == folder]
        return '\n'.join(['| File | Design size | Purpose | Screens |', '|---|---|---|---|'] + [f'| `{a["id"]}.svg` / `.png` | {a["w"]}x{a["h"]} | {a["purpose"]} | {a["screen"]} |' for a in rows])
    txt = f"""# ATTA-Boy TV Asset Pack (Android TV / Google TV / Amazon Fire TV)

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
{table('Panels')}

All panels are nine-sliceable: see `Manifest/nine_slice.json` (insets in design pixels; scale them by target/design size, never stretch the corner regions).

### Focus states
{table('Focus')}

Focus design rules followed: (1) each ring is a **dark keyline / bright phosphor / dark keyline** sandwich, so it reads on dark and on green; (2) focus is signalled by **shape as well as colour** (bright corner brackets, left bar/arrow, thick underline); (3) *selected* is a separate diamond marker, so "focused", "selected", "pressed" and "disabled" are all distinguishable; (4) nothing flashes or animates. The mobile `button_selected`, `button_pressed`, `selection_highlight`, `sel_arrow` and `sel_bracket` were used as the visual reference.

### Remote glyphs
{table('Remote')}

For on-screen hints and help only; real input handling stays in the app.

### Connection illustrations
{table('Connection')}

No text is embedded; the app renders IP octets, labels and translations. The manual-entry illustration shows the numeric-friendly layout (four octet blocks + keypad) the brief asks for.

## Reference screens

`Screens/tv_screen_*.png` (dashboard, inventory, data, map, radio, connection, settings, help). They are **reference compositions**, not backgrounds to ship: every control must be built from the component assets. Values and names ("ITEM NAME 03", "PC NAME 01", numbers) are **placeholders, not game data**; the map viewport carries no map artwork (a reticle overlay and generic markers only). Mock-up text uses DejaVu Sans Mono as a stand-in for the app's monospaced system font.

## Readability

* 1080p safe area: x 96-1824, y 54-1026. QA checks every placed element of all eight screens against it ({sum(used['violations'].values())} violations).
* Text sizes used in the mock-ups: {', '.join(str(s) for s in sizes)} px (minimum {min(sizes)} px, as the brief requires 18-20 px or more); headings 32-52 px, body 24-30 px.
* Contrast (WCAG ratio, computed from the actual files):

| Pair | Ratio |
|---|---|
""" + '\n'.join(f'| {n} | {r:.1f}:1 |' for n, r in ct) + f"""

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
"""
    save_text('README.md', txt, purpose='Pack overview and asset guide.', screen='n/a', status='New')
    src = '/home/claude/tv/src'
    for f in ('brand.py', 'geo.py', 'palette.py', 'svgr.py', 'textures.py', 'tv_def.py', 'tv_raster.py', 'tv_screens.py', 'tv_build.py', 'tv_finish.py'):
        shutil.copyfile(os.path.join(src, f), P('Source/' + f)); reg('Source/' + f, purpose='Generator source.', screen='n/a', status='New')
    save_text('Source/README.md', 'Needs Python 3, numpy, Pillow, the approved icon at the path in `brand.py`, and the existing ATTA-Boy pack (for reused assets) at `EXIST` in `tv_raster.py`. Run `tv_build.py` stages (`static`, `bg1080`, `screens`, `4k N`) then `tv_finish.py`.\n', purpose='How to regenerate.', screen='n/a', status='New')
# ------------------------------------------------------------------ manifest
def vb(svg_text):
    r = ET.fromstring(svg_text); v = [float(x) for x in re.split(r'[\s,]+', r.get('viewBox').strip())]; return int(v[2]) if v[2] == int(v[2]) else v[2], int(v[3]) if v[3] == int(v[3]) else v[3]
def manifest(used):
    cols = ['Filename', 'Asset purpose', 'Width', 'Height', 'Format', 'Transparency', 'Intended screen', 'New or reused']; rows = []
    files = sorted(os.path.relpath(os.path.join(d, f), ROOT).replace(os.sep, '/') for d, _, fs in os.walk(ROOT) for f in fs)
    for rel in files:
        if rel == 'Manifest/tv_asset_manifest.csv': continue
        m = REG[rel]; ext = rel.rsplit('.', 1)[-1]; full = os.path.join(ROOT, rel); w = h = ''; tr = 'n/a'
        if ext == 'png':
            im = Image.open(full); w, h = im.size; a = im.convert('RGBA').getchannel('A').getextrema()[0]; tr = 'Yes (alpha used)' if (im.mode == 'RGBA' and a < 255) else ('RGBA (fully opaque)' if im.mode == 'RGBA' else 'No (opaque)')
        elif ext == 'svg': w, h = vb(open(full, encoding='utf-8').read()); tr = 'Yes (no background)'
        rows.append([f'TV/{rel}', m['purpose'], w, h, {'png': 'PNG', 'svg': 'SVG', 'json': 'JSON', 'md': 'Markdown', 'py': 'Python source'}.get(ext, ext), tr, m['screen'], m['status']])
    allused = {}
    for scr, ids in used['used'].items():
        for i in ids: allused.setdefault(i, []).append(scr.replace('tv_screen_', ''))
    old_manifest = {r['Filename']: r for r in csv.DictReader(open(EXIST + '/ASSET_MANIFEST.csv', encoding='utf-8'))}
    idx = {}
    for f in old_manifest:
        if f.startswith('SHARED/SVG/') and f.endswith('.svg'): idx[os.path.basename(f)[:-4]] = f
    for i in sorted(set(BRIEF_REUSE) | set(allused)):
        if i.startswith('overlay_'): f = f'SHARED/TEXTURES/Overlays/{i}.png'; w = h = 1024; fmt = 'PNG'; tr = 'Yes (alpha used)'
        else:
            f = idx[i]; w, h = vb(open(os.path.join(EXIST, f), encoding='utf-8').read()); fmt = 'SVG'; tr = 'Yes (no background)'
        note = old_manifest.get(f, {}).get('Notes', '') or old_manifest.get(f, {}).get('Category', '')
        scr = ', '.join(sorted(allused.get(i, []))) if i in allused else 'Any (available for reuse)'
        rows.append([f'ATTA-Boy-Complete-Asset-Pack/{f}', f'Existing ATTA-Boy asset reused by the TV UI (referenced, not copied). {old_manifest.get(f, {}).get("Category", "")}', w, h, fmt, tr, scr, 'Reused'])
    with open(P('Manifest/tv_asset_manifest.csv'), 'w', encoding='utf-8', newline='') as f: w_ = csv.writer(f); w_.writerow(cols); w_.writerows(rows)
    return len(rows), sum(1 for r in rows if r[-1] == 'Reused')
# ------------------------------------------------------------------ QA
SPEC_FILES = {'Backgrounds/tv_bg_terminal.png': (1920, 1080), 'Backgrounds/tv_bg_commonwealth.png': (1920, 1080), 'Backgrounds/tv_bg_london.png': (1920, 1080), 'Backgrounds/tv_bg_connection.png': (1920, 1080), 'Backgrounds/tv_bg_settings.png': (1920, 1080),
    'Launcher/tv_banner_1280x720.png': (1280, 720), 'Launcher/android-res/drawable-xhdpi/tv_banner.png': (320, 180), 'Launcher/tv_launcher_icon_512.png': (512, 512), 'Launcher/android-res/mipmap-xhdpi/tv_launcher_icon.png': (160, 160),
    'Launcher/firetv_large_icon_512.png': (512, 512), 'Launcher/firetv_promo_1920x1080.png': (1920, 1080), 'Launcher/tv_splash_1920x1080.png': (1920, 1080), 'Launcher/tv_splash_3840x2160.png': (3840, 2160)}
def qa(root, used, check_manifest=False):
    R_ = []; bad = []; ok = lambda s: R_.append('PASS  ' + s); no = lambda s: (bad.append(s), R_.append('FAIL  ' + s))
    files = sorted(os.path.relpath(os.path.join(d, f), root).replace(os.sep, '/') for d, _, fs in os.walk(root) for f in fs); R_.append(f'files: {len(files)}')
    sz = [os.path.getsize(os.path.join(root, f)) for f in files]; (ok if min(sz) > 0 else no)('no empty files')
    exp = dict(SPEC_FILES)
    for a in tv_def.ASSETS: exp[f'{a["folder"]}/{a["id"]}.png'] = (a['w'], a['h'])
    for n in R.BG_NAMES: exp[f'Backgrounds/4K/tv_bg_{n}_3840x2160.png'] = (3840, 2160)
    for n in ('dashboard', 'inventory', 'data', 'map', 'radio', 'connection', 'settings', 'help'): exp[f'Screens/tv_screen_{n}.png'] = (1920, 1080)
    miss = [f for f in exp if f not in files]; wrong = [f for f, s in exp.items() if f in files and Image.open(os.path.join(root, f)).size != s]
    (ok if not miss else no)(f'all {len(exp)} required PNGs present' + (f' - missing {miss[:3]}' if miss else '')); (ok if not wrong else no)('every PNG has exactly the specified pixel dimensions' + (f' - wrong {wrong[:3]}' if wrong else ''))
    brief_names = ['tv_panel_main', 'tv_panel_secondary', 'tv_panel_wide', 'tv_navigation_rail', 'tv_status_bar', 'tv_connection_panel', 'tv_notification_panel', 'tv_dialog_panel', 'tv_divider', 'tv_focus_button', 'tv_focus_card', 'tv_focus_navigation', 'tv_focus_tab', 'tv_focus_row', 'tv_focus_marker',
        'tv_control_disabled', 'tv_control_pressed', 'tv_remote_dpad', 'tv_remote_select', 'tv_remote_back', 'tv_remote_menu', 'tv_remote_media', 'tv_remote_voice', 'tv_connection_pc', 'tv_connection_discovery', 'tv_connection_success', 'tv_connection_error', 'tv_connection_manual']
    ov = Image.open(os.path.join(root, 'Previews/tv_assets_overview.png')) if 'Previews/tv_assets_overview.png' in files else None
    (ok if ov is not None and ov.height >= 3300 and np.asarray(ov.convert('L'))[-120:].max() > 40 else no)('overview preview sheet reaches every section (content present at the bottom of the sheet)')
    have = {os.path.basename(f)[:-4] for f in files if f.endswith('.svg')}; (ok if not [n for n in brief_names if n not in have] else no)(f'all {len(brief_names)} SVG filenames from the brief exist')
    bsvg = []; pal = {v.upper() for v in PAL.values()}; offp = set()
    for f in files:
        if not f.endswith('.svg'): continue
        s = open(os.path.join(root, f), encoding='utf-8').read()
        try: ET.fromstring(s)
        except Exception: bsvg.append(f); continue
        if re.search(r'<image|<script|href=|xlink|<metadata|<style|url\(', s): bsvg.append(f)
        offp |= {c.upper() for c in re.findall(r'#[0-9A-Fa-f]{6}', s)} - pal
    (ok if not bsvg else no)(f'{sum(1 for f in files if f.endswith(".svg"))} SVGs well-formed, self-contained, no raster/script/metadata'); (ok if not offp else no)('every SVG colour belongs to the ATTA-Boy palette' + (f' - off-palette {sorted(offp)}' if offp else ''))
    op = []
    for a in tv_def.ASSETS:
        if a['folder'] == 'Focus' or a['folder'] == 'Panels':
            im = Image.open(os.path.join(root, f'{a["folder"]}/{a["id"]}.png')).convert('RGBA')
            if im.getpixel((0, 0))[3] > 8 or im.getchannel('A').getextrema()[0] != 0: op.append(a['id'])
    (ok if not op else no)('panels and focus overlays are transparent at the corners' + (f' - {op}' if op else ''))
    cen = [a['id'] for a in tv_def.ASSETS if a['id'].startswith('tv_focus_') and a['id'] not in ('tv_focus_marker',) and Image.open(os.path.join(root, f'Focus/{a["id"]}.png')).convert('RGBA').getpixel((a['w']//2, a['h']//2))[3] > 60]
    (ok if not cen else no)('focus rings leave the control centre visible (centre alpha is only the faint tint)' + (f' - {cen}' if cen else ''))
    # brand integrity
    sha = hashlib.sha256(open(brand.ICON, 'rb').read()).hexdigest(); (ok if sha == open(ICON_SHA).read().split()[0] else no)(f'AppIcon-Original.png unchanged (sha256 {sha[:16]}...)')
    ic = brand.icon().resize((512, 512), Image.LANCZOS); got = Image.open(os.path.join(root, 'Launcher/tv_launcher_icon_512.png')).convert('RGBA')
    (ok if np.array_equal(np.asarray(ic), np.asarray(got)) and got.getpixel((0, 0))[3] == 0 else no)('launcher icon is the approved icon scaled only (pixel-identical to a plain resize; corners transparent)')
    big = Image.open(os.path.join(root, 'Launcher/tv_splash_3840x2160.png')); (ok if big.size == (3840, 2160) else no)('4K splash present')
    # screens
    viol = sum(used['violations'].values()); (ok if viol == 0 else no)(f'8 screens: {viol} elements outside the 96/54 px safe area'); sizes = sorted({s for v in used['sizes'].values() for s in v}); (ok if min(sizes) >= 20 else no)(f'smallest text in the screens is {min(sizes)} px (>= 20)')
    ct = contrast_table(); lowest = min(r for n, r in ct); (ok if lowest >= 7 else no)(f'lowest text contrast in the checked pairs is {lowest:.1f}:1 (>= 7:1)')
    if check_manifest:
        rows = list(csv.DictReader(open(os.path.join(root, 'Manifest/tv_asset_manifest.csv'), encoding='utf-8'))); new = {r['Filename'] for r in rows if r['New or reused'] == 'New'}; actual = {f'TV/{f}' for f in files if f != 'Manifest/tv_asset_manifest.csv'}
        (ok if new == actual else no)(f'manifest lists exactly the {len(actual)} files on disk plus {len(rows) - len(new)} reused references' + (f' - {sorted(actual - new)[:3]} / {sorted(new - actual)[:3]}' if new != actual else ''))
        miss_re = [r['Filename'] for r in rows if r['New or reused'] == 'Reused' and not os.path.exists(os.path.join(os.path.dirname(R.EXIST), r['Filename']))]; (ok if not miss_re else no)('every reused asset referenced in the manifest exists in the existing pack' + (f' - {miss_re[:3]}' if miss_re else ''))
    R_.append(f'total size on disk: {sum(sz)/1e6:.1f} MB'); return R_, bad
def run():
    merge_reg(); used = json.load(open('/tmp/tv_used.json'))
    previews(); write_docs(used); R_, bad = qa(ROOT, used)
    save_text('QA_REPORT.md', '# QA REPORT\n\nRun on the build directory before packaging; the delivered archive is re-extracted and re-verified separately.\n\n```\n' + '\n'.join(R_) + '\n```\n\nIssues: ' + ('none' if not bad else str(bad)) + '\n', purpose='Verification log.', screen='n/a', status='New')
    n, nr = manifest(used); R2, bad2 = qa(ROOT, used, True); print('\n'.join(R2)); print('manifest rows', n, 'reused', nr)
    if bad2: print('ISSUES', bad2); return
    if os.path.exists(ZIP): os.remove(ZIP)
    with zipfile.ZipFile(ZIP, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for d, _, fs in sorted(os.walk(ROOT)):
            for f in sorted(fs): z.write(os.path.join(d, f), os.path.join('TV', os.path.relpath(os.path.join(d, f), ROOT)))
    print('zip MB', round(os.path.getsize(ZIP)/1e6, 1))
if __name__ == '__main__': run()

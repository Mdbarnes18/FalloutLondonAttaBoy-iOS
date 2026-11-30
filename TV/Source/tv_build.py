import os, sys, json, csv, shutil, glob, hashlib, zipfile, re, gc
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import xml.etree.ElementTree as ET
from svgr import render_svg
from palette import PAL
import tv_def, tv_raster as R, brand
ROOT = '/home/claude/tv/out/TV'; ZIP = '/mnt/user-data/outputs/ATTA-Boy-TV-Asset-Pack.zip'
ICON_SHA = '/home/claude/tv/icon.sha256'
REG = {}
def P(rel): p = os.path.join(ROOT, rel); os.makedirs(os.path.dirname(p), exist_ok=True); return p
def reg(rel, **m): REG[rel] = m
def save_png(img, rel, **m): img.save(P(rel), 'PNG', optimize=True); reg(rel, **m)
def save_text(rel, t, **m):
    with open(P(rel), 'w', encoding='utf-8', newline='\n') as f: f.write(t)
    reg(rel, **m)
SPEC = {a['id']: a for a in tv_def.ASSETS}
def stage_static():
    for a in tv_def.ASSETS:
        f, i, w, h = a['folder'], a['id'], a['w'], a['h']
        save_text(f'{f}/{i}.svg', a['svg'] + '\n', purpose=a['purpose'], screen=a['screen'], status='New')
        im = render_svg(a['svg'], w, ss=3 if w <= 600 else 2)
        if im.size != (w, h): im = im.resize((w, h), Image.BOX)
        save_png(im, f'{f}/{i}.png', purpose=a['purpose'] + ' (PNG export at design size)', screen=a['screen'], status='New')
    ns = {a['id']: {'designSize': [a['w'], a['h']], 'insets': dict(zip(('left', 'top', 'right', 'bottom'), a['slice']))} for a in tv_def.ASSETS if a['slice']}
    save_text('Manifest/nine_slice.json', json.dumps({'note': 'Insets in design pixels at the SVG/PNG master size. Scale them by (target size / design size) when drawing; the corner regions must not be stretched.', 'assets': ns}, indent=2) + '\n',
              purpose='Nine-slice insets for the TV panels and focus rings.', screen='All', status='New')
    # ---------------- launcher & store art (from the approved icon; no redrawing) ----------------
    icon = brand.icon(); wm = brand.wordmark()
    ban = R.banner(); save_png(ban, 'Launcher/tv_banner_1280x720.png', purpose='Android TV banner master (icon + authentic logotype).', screen='Launcher', status='New')
    save_png(ban.resize((320, 180), Image.BOX), 'Launcher/android-res/drawable-xhdpi/tv_banner.png', purpose='Android TV banner, xhdpi resource (android:banner). Opaque, includes the application name.', screen='Launcher', status='New')
    ic512 = icon.resize((512, 512), Image.LANCZOS)
    save_png(ic512, 'Launcher/tv_launcher_icon_512.png', purpose='Android TV launcher icon master: the approved icon, scaled only. Transparent corners kept.', screen='Launcher', status='New')
    save_png(ic512.resize((160, 160), Image.LANCZOS), 'Launcher/android-res/mipmap-xhdpi/tv_launcher_icon.png', purpose='Android TV launcher icon, xhdpi resource (160x160).', screen='Launcher', status='New')
    save_png(ic512, 'Launcher/firetv_large_icon_512.png', purpose='Fire TV Appstore large icon (transparent). Scaled approved icon only.', screen='Store', status='New')
    flat = Image.new('RGB', (512, 512), (11, 13, 10)); flat.paste(ic512, mask=ic512.getchannel('A'))
    save_png(flat, 'Launcher/firetv_large_icon_512_opaque.png', purpose='Same icon flattened on black, in case the Amazon portal rejects transparency (check the portal).', screen='Store', status='New')
    save_png(R.promo(), 'Launcher/firetv_promo_1920x1080.png', purpose='Fire TV promotional artwork master (icon + logotype). Resize/crop to the portal sizes.', screen='Store', status='New')
    save_png(R.splash(), 'Launcher/tv_splash_1920x1080.png', purpose='TV splash artwork: icon and logotype only, no loading text.', screen='Splash', status='New')
def stage_bg1080():
    for k in R.BG_NAMES:
        save_png(R.make_bg(k, 1920, 1080), f'Backgrounds/tv_bg_{k}.png', purpose=f'{k.capitalize()} background (restrained scanlines, low luminance for text contrast).', screen={'terminal': 'Dashboard, Inventory, Data, Map, Radio, Help', 'commonwealth': 'Fallout 4 Commonwealth theme', 'london': 'Fallout: London theme', 'connection': 'Connection', 'settings': 'Settings'}[k], status='New'); gc.collect()
def stage_4k(k):
    if k < len(R.BG_NAMES): n = R.BG_NAMES[k]; save_png(R.make_bg(n, 3840, 2160), f'Backgrounds/4K/tv_bg_{n}_3840x2160.png', purpose=f'{n.capitalize()} background, 3840x2160 master for 4K panels.', screen='Same as the 1080p file', status='New')
    else: save_png(R.splash(3840, 2160), 'Launcher/tv_splash_3840x2160.png', purpose='TV splash artwork, 4K master.', screen='Splash', status='New')
def stage_screens():
    import tv_screens as TS
    used = {}; sizes = {}; viol = {}
    for name, fn in TS.SCREENS:
        s = fn(); viol[name] = len(s.check()); s.save(P(f'Screens/{name}.png')); used[name] = sorted(s.used); sizes[name] = sorted(set(s.sizes))
        reg(f'Screens/{name}.png', purpose='Reference composition (illustrative placeholder values, not game data). Not a flattened UI background: build the screen from the component assets.', screen=name.replace('tv_screen_', '').capitalize(), status='New')
    json.dump({'used': used, 'sizes': sizes, 'violations': viol}, open('/tmp/tv_used.json', 'w'))
if __name__ == '__main__':
    st = sys.argv[1]; arg = int(sys.argv[2]) if len(sys.argv) > 2 else 0
    {'static': stage_static, 'bg1080': stage_bg1080, '4k': lambda: stage_4k(arg), 'screens': stage_screens}[st]()
    json.dump(REG, open(f'/tmp/treg_{st}{arg}.json', 'w')); print('stage', st, arg, 'ok')

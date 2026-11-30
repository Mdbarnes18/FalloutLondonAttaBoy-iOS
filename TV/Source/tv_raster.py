import os, sys, gc, math, pickle
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from svgr import render_svg
from palette import PAL
from textures import fnoise, n01, smooth
from tv_def import S, P_, corners, rr
import brand
def hexc(k): h = PAL[k].lstrip('#'); return np.array([int(h[i:i+2], 16) for i in (0, 2, 4)], np.float32)/255.0
def lowfield(h, w, beta, seed, base=540):
    wb = int(base*16/9) if w >= h else base; hb = base if w >= h else int(base*h/w)
    f = fnoise(hb, wb, beta, seed); im = Image.fromarray(f.astype(np.float32), 'F').resize((w, h), Image.BICUBIC); return np.asarray(im, dtype=np.float32)
def scan(h, w, s, depth):
    y = np.arange(h, dtype=np.float32)[:, None]; return (1 - depth*(0.5 + 0.5*np.cos(2*np.pi*y/(4*s))))*np.ones((1, w), np.float32)
def vig(h, w, k):
    y, x = np.mgrid[0:h, 0:w].astype(np.float32); u, v = (x/w - 0.5)*2, (y/h - 0.5)*2; r = np.sqrt((u*0.85)**2 + (v*0.85)**2); return 1 - k*smooth(r, 0.35, 1.25)
EXIST = '/home/claude/existing/ATTA-Boy-Complete-Asset-Pack'
_CACHE = {}
def assets_pickle():
    """id -> {'svg': text} for every existing master (read from the shipped pack, never modified)."""
    if not _CACHE:
        for d, _, fs in os.walk(EXIST + '/SHARED/SVG'):
            for f in fs:
                if f.endswith('.svg'): _CACHE[f[:-4]] = {'svg': open(os.path.join(d, f), encoding='utf-8').read(), 'group': os.path.basename(d)}
    return _CACHE
def overlay_img(img, svg, size, pos, op=1.0, flip=None):
    r = render_svg(svg, size, ss=2)
    if flip == 'h': r = r.transpose(Image.FLIP_LEFT_RIGHT)
    if flip == 'v': r = r.transpose(Image.FLIP_TOP_BOTTOM)
    if flip == 'hv': r = r.transpose(Image.ROTATE_180)
    if op < 1: r.putalpha(r.getchannel('A').point(lambda v: int(v*op)))
    img.alpha_composite(r, pos)
BG_NAMES = ['terminal', 'commonwealth', 'london', 'connection', 'settings']
def make_bg(kind, w, h):
    s = h/1080.0; rng = np.random.default_rng({'terminal': 1, 'commonwealth': 2, 'london': 3, 'connection': 4, 'settings': 5}[kind])
    y, x = np.mgrid[0:h, 0:w].astype(np.float32); u, v = (x/w - 0.5)*2, (y/h - 0.5)*2; del x, y
    mott = lowfield(h, w, 2.2, 11 + len(kind)); fine = lowfield(h, w, 0.9, 31 + len(kind), base=270)
    if kind in ('terminal', 'connection'):
        glow = np.exp(-((u/0.95)**2 + ((v + 0.08)/0.85)**2)*1.3)
        out = np.array([0.012, 0.05, 0.022], np.float32)[None, None, :] + np.array([0.05, 0.27, 0.11], np.float32)[None, None, :]*(0.27*glow)[..., None]
        out *= (1 + 0.07*mott)[..., None]
    elif kind == 'commonwealth':
        out = (hexc('M')*0.38)[None, None, :]*(1 + 0.09*mott + 0.03*fine)[..., None]
        chip = smooth(n01(0.55*lowfield(h, w, 1.1, 77) + 0.9*lowfield(h, w, 0.5, 78, base=360)), 0.78, 0.82)[..., None]
        out = out*(1 - 0.35*chip) + np.array([0.12, 0.10, 0.08], np.float32)*chip*0.35
    elif kind == 'london':
        out = np.array([0.062, 0.066, 0.056], np.float32)[None, None, :]*(1 + 0.12*mott + 0.04*fine)[..., None] + (hexc('B')*0.03)[None, None, :]*np.exp(-((u/1.1)**2 + (v/1.0)**2))[..., None]
    else:  # settings: brushed charcoal
        streak = lowfield(h, w, 0.4, 91, base=540)
        out = (hexc('H')*0.62)[None, None, :]*(1 + 0.05*mott + 0.025*streak)[..., None]
    out = out*(scan(h, w, s, 0.12)*vig(h, w, 0.32))[..., None]
    out += (rng.standard_normal((h, w)).astype(np.float32)*0.0035)[..., None]
    img = Image.fromarray((np.clip(out, 0, 1)*255 + 0.5).astype(np.uint8), 'RGB').convert('RGBA'); del out, mott, fine; gc.collect()
    A = assets_pickle(); lay = Image.new('RGBA', img.size, (0, 0, 0, 0)); d = ImageDraw.Draw(lay)
    if kind == 'commonwealth':
        for gx in (0.25, 0.75):
            xx = int(w*gx); d.line([(xx, 0), (xx, h)], fill=(6, 8, 5, 150), width=max(2, int(3*s))); d.line([(xx + max(2, int(3*s)), 0), (xx + max(2, int(3*s)), h)], fill=(190, 200, 160, 26), width=1)
        yy = int(h*0.5); d.line([(0, yy), (w, yy)], fill=(6, 8, 5, 150), width=max(2, int(3*s)))
        for sx, sy, fl in ((int(40*s), int(40*s), None), (w - int(40*s) - int(200*s), int(40*s), 'h'), (int(40*s), h - int(40*s) - int(200*s), 'v'), (w - int(40*s) - int(200*s), h - int(40*s) - int(200*s), 'hv')):
            overlay_img(lay, A['corner_commonwealth']['svg'], int(200*s), (sx, sy), 0.18, fl)
    if kind == 'london':
        col = tuple(int(PAL['B'].lstrip('#')[i:i+2], 16) for i in (0, 2, 4)) + (46,); aw = 160*s; n = int(w/aw) + 1
        for k in range(n):
            x0 = k*aw; pts = [(x0, 112*s), (x0, 76*s)]
            for t in np.linspace(0, 0.5, 24)[1:]:        # left flank: arc centred on the right foot
                xx = aw*t; pts.append((x0 + xx, 76*s - 0.42*np.sqrt(max(aw*aw - (xx - aw)**2, 0))))
            for t in np.linspace(0.5, 1.0, 24)[1:]:      # right flank: arc centred on the left foot
                xx = aw*t; pts.append((x0 + xx, 76*s - 0.42*np.sqrt(max(aw*aw - xx*xx, 0))))
            pts += [(x0 + aw, 76*s), (x0 + aw, 112*s)]
            d.line(pts, fill=col, width=max(2, int(3*s)), joint='curve')
        for sx, sy, fl in ((int(40*s), int(130*s), None), (w - int(40*s) - int(200*s), int(130*s), 'h'), (int(40*s), h - int(40*s) - int(200*s), 'v'), (w - int(40*s) - int(200*s), h - int(40*s) - int(200*s), 'hv')):
            overlay_img(lay, A['corner_london']['svg'], int(200*s), (sx, sy), 0.28, fl)
    if kind == 'connection':
        c = (76, 255, 127)
        for r in range(1, 7): rad = r*160*s; d.ellipse([w/2 - rad, h/2 - rad, w/2 + rad, h/2 + rad], outline=c + (int(26 - 3*r),), width=max(2, int(3*s)))
        d.line([(w/2, 0), (w/2, h)], fill=c + (14,), width=max(1, int(2*s))); d.line([(0, h/2), (w, h/2)], fill=c + (14,), width=max(1, int(2*s)))
    if kind == 'settings':
        for gx in (0.333, 0.667): xx = int(w*gx); d.line([(xx, 0), (xx, h)], fill=(6, 8, 5, 120), width=max(2, int(3*s)))
        for side in (int(48*s), w - int(48*s)):
            for yy in range(int(80*s), h - int(60*s), int(28*s)): d.ellipse([side - 4*s, yy - 4*s, side + 4*s, yy + 4*s], fill=(4, 5, 4, 150))
    img.alpha_composite(lay); return img.convert('RGB')
# ----------------------------- launcher / store -----------------------------
def brackets_layer(w, h, inset, arm, sw, op=0.85):
    return render_svg(S(w, h, P_(corners(0, 0, w, h, arm, inset), stroke='@C', stroke_width=sw, stroke_opacity=op)), w, ss=1)
def lockup(bg, icon_px, icon_xy, wm_w, wm_xy):
    img = bg.convert('RGBA'); ic = brand.icon().resize((icon_px, icon_px), Image.LANCZOS); img.alpha_composite(ic, icon_xy)
    wm = brand.wordmark(); wm = wm.resize((wm_w, int(round(wm.height*wm_w/wm.width))), Image.LANCZOS); img.alpha_composite(wm, wm_xy); return img, wm
def banner():
    bg = make_bg('terminal', 1280, 720).convert('RGBA'); img, wm = lockup(bg, 500, (70, 110), 620, (650, 0))
    img = bg.convert('RGBA'); ic = brand.icon().resize((500, 500), Image.LANCZOS); img.alpha_composite(ic, (70, 110))
    wm = brand.wordmark(); wm = wm.resize((620, int(round(wm.height*620/wm.width))), Image.LANCZOS); img.alpha_composite(wm, (590, (720 - wm.height)//2))
    img.alpha_composite(brackets_layer(1280, 720, 22, 70, 6)); return img.convert('RGB')
def promo():
    bg = make_bg('terminal', 1920, 1080).convert('RGBA'); ic = brand.icon().resize((720, 720), Image.LANCZOS); bg.alpha_composite(ic, (150, 180))
    wm = brand.wordmark(); wm = wm.resize((860, int(round(wm.height*860/wm.width))), Image.LANCZOS); bg.alpha_composite(wm, (930, (1080 - wm.height)//2))
    bg.alpha_composite(brackets_layer(1920, 1080, 54, 110, 8)); return bg.convert('RGB')
def splash(w=1920, h=1080):
    s = h/1080; bg = make_bg('terminal', w, h).convert('RGBA'); ic = brand.icon().resize((int(460*s), int(460*s)), Image.LANCZOS); bg.alpha_composite(ic, ((w - ic.width)//2, int(150*s)))
    wm = brand.wordmark(); ww = int(760*s); wm = wm.resize((ww, int(round(wm.height*ww/wm.width))), Image.LANCZOS); bg.alpha_composite(wm, ((w - ww)//2, int(650*s)))
    bg.alpha_composite(brackets_layer(w, h, int(54*s), int(110*s), int(8*s))); return bg.convert('RGB')

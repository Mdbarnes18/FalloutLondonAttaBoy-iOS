import math
from geo import *
from svgr import parse_path, fmt
from palette import tokens
def S(w, h, body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">'
            f'<g fill="none" stroke-linecap="round" stroke-linejoin="round">{tokens(body)}</g></svg>')
def P_(d, **a):
    return '<path d="%s" %s/>' % (d, ' '.join(f'{k.replace("_", "-")}="{v}"' for k, v in a.items()))
def rr_pts(x, y, w, h, r): return [p for pts, _ in parse_path(rr(x, y, w, h, r), 4.0) for p in pts]
def chamfer(w, h, c, i=3):
    return f'M{i+c} {i}H{w-i-c}L{w-i} {i+c}V{h-i-c}L{w-i-c} {h-i}H{i+c}L{i} {h-i-c}V{i+c}Z'
def chamfer_arms(w, h, c, s, i=3):
    a = c + s
    return (f'M{i} {i+a}V{i+c}L{i+c} {i}H{i+a}M{w-i-a} {i}H{w-i-c}L{w-i} {i+c}V{i+a}'
            f'M{w-i} {h-i-a}V{h-i-c}L{w-i-c} {h-i}H{w-i-a}M{i+a} {h-i}H{i+c}L{i} {h-i-c}V{h-i-a}')
def tick_row(x0, x1, y, n, ln, op=0.35, w=3):
    d = ''.join(f'M{fmt(x0+(x1-x0)*k/n)} {y}v{ln}' for k in range(n+1)); return P_(d, stroke='@C', stroke_opacity=op, stroke_width=w)
ASSETS = []
def add(i, folder, w, h, body, purpose, screen, sl=None):
    ASSETS.append(dict(id=i, folder=folder, w=w, h=h, svg=S(w, h, body), purpose=purpose, screen=screen, slice=sl))
# ================= PANELS =================
add('tv_panel_main', 'Panels', 1200, 700,
    P_(rr(3, 3, 1194, 694, 18), fill='@H', fill_opacity='0.9', stroke='@D', stroke_width=4) + P_(rr(16, 16, 1168, 668, 12), stroke='@C', stroke_opacity='0.28', stroke_width=3)
    + tick_row(140, 1060, 16, 40, 8) + P_(corners(0, 0, 1200, 700, 56, 28), stroke='@C', stroke_width=7),
    'Main content panel (lists, detail areas).', 'All', (64, 64, 64, 64))
add('tv_panel_secondary', 'Panels', 600, 400,
    P_(rr(3, 3, 594, 394, 14), fill='@H', fill_opacity='0.9', stroke='@D', stroke_width=4) + P_(rr(13, 13, 574, 374, 10), stroke='@C', stroke_opacity='0.28', stroke_width=3)
    + P_(corners(0, 0, 600, 400, 40, 20), stroke='@C', stroke_width=6), 'Secondary content panel (side detail, sub-lists).', 'All', (48, 48, 48, 48))
add('tv_panel_wide', 'Panels', 1600, 300,
    P_(chamfer(1600, 300, 28), fill='@H', fill_opacity='0.9', stroke='@D', stroke_width=4) + P_(chamfer(1600, 300, 24, 15), stroke='@C', stroke_opacity='0.28', stroke_width=3)
    + P_(chamfer_arms(1600, 300, 28, 70), stroke='@C', stroke_width=7), 'Wide information panel (summaries, banners, help rows).', 'Dashboard, Settings', (64, 56, 64, 56))
add('tv_navigation_rail', 'Panels', 240, 900,
    P_(rr(3, 3, 234, 894, 14), fill='@H', fill_opacity='0.92', stroke='@D', stroke_width=4) + P_(rr(13, 13, 214, 874, 9), stroke='@C', stroke_opacity='0.22', stroke_width=3)
    + P_(''.join(f'M22 {100*k+4}H218' for k in range(1, 9)), stroke='@C', stroke_opacity='0.16', stroke_width=2) + P_('M230 56V844', stroke='@C', stroke_opacity='0.6', stroke_width=4)
    + P_(corners(0, 0, 240, 900, 36, 18), stroke='@C', stroke_width=6), 'Vertical navigation rail; 100 px item slots (matches tv_focus_navigation).', 'Connection, Settings, Help', (40, 100, 40, 40))
add('tv_status_bar', 'Panels', 1600, 100,
    P_(rr(3, 3, 1594, 94, 10), fill='@H', fill_opacity='0.9', stroke='@D', stroke_width=4) + P_('M34 88H1566', stroke='@C', stroke_opacity='0.55', stroke_width=3)
    + P_('M420 22V70M1180 22V70', stroke='@C', stroke_opacity='0.28', stroke_width=3) + P_('M3 30V18a15 15 0 0 1 15-15H44M1556 3H1582a15 15 0 0 1 15 15V30M1597 70V82a15 15 0 0 1-15 15H1556M44 97H18A15 15 0 0 1 3 82V70', stroke='@C', stroke_width=6),
    'Top status bar: title left, world/mode centre, connection right.', 'All', (40, 0, 40, 0))
add('tv_connection_panel', 'Panels', 800, 400,
    P_(rr(3, 3, 794, 394, 14), fill='@H', fill_opacity='0.92', stroke='@D', stroke_width=4) + P_('M3 78H797', stroke='@D', stroke_opacity='0.7', stroke_width=3)
    + P_(rr(36, 100, 728, 264, 10), fill='@K', fill_opacity='0.55', stroke='@D', stroke_opacity='0.6', stroke_width=3) + P_(corners(36, 100, 728, 264, 34, 0), stroke='@C', stroke_width=5)
    + P_(corners(0, 0, 800, 400, 40, 18), stroke='@C', stroke_width=6), 'Connection status panel: header strip plus a recessed status well.', 'Connection', (48, 80, 48, 48))
add('tv_notification_panel', 'Panels', 900, 240,
    P_('M62 3H889a8 8 0 0 1 8 8V229a8 8 0 0 1-8 8H11a8 8 0 0 1-8-8V62Z', fill='@H', fill_opacity='0.95', stroke='@C', stroke_opacity='0.85', stroke_width=4)
    + P_('M3 62L62 3', stroke='@C', stroke_width=7) + '<rect x="22" y="46" width="14" height="148" rx="5" fill="@C" stroke="none"/>', 'Notification toast with accent bar.', 'All', (64, 40, 24, 24))
add('tv_dialog_panel', 'Panels', 1000, 600,
    P_(rr(4, 4, 992, 592, 18), fill='@H', fill_opacity='0.98', stroke='@C', stroke_width=5) + P_(rr(16, 16, 968, 568, 12), stroke='@D', stroke_width=3)
    + P_('M16 28a12 12 0 0 1 12-12H972a12 12 0 0 1 12 12V100H16Z', fill='@K', fill_opacity='0.55', stroke='none') + P_('M16 100H984', stroke='@C', stroke_opacity='0.6', stroke_width=3)
    + P_('M44 504H956', stroke='@C', stroke_opacity='0.3', stroke_width=3) + P_(corners(0, 0, 1000, 600, 64, 26), stroke='@C', stroke_width=8),
    'Dialog panel: header band, body, action footer (y 504).', 'All', (64, 110, 64, 100))
add('tv_divider', 'Panels', 1600, 8,
    P_('M44 4H1556', stroke='@C', stroke_opacity='0.6', stroke_width=3) + '<path d="M4 4l14-4 14 4-14 4zM1568 4l14-4 14 4-14 4zM780 4l20-4 20 4-20 4z" fill="@C" stroke="none"/>', 'Section divider.', 'All', (48, 0, 48, 0))
# ================= FOCUS STATES =================
def ring(w, h, inset, r, **a): return P_(rr(inset, inset, w-2*inset, h-2*inset, r), **a)
def sandwich(w, h, r, base=4):
    return (ring(w, h, base, r+4, stroke='@K', stroke_width=7) + ring(w, h, base+7, r, stroke='@C', stroke_width=9)
            + ring(w, h, base+14, max(r-5, 4), stroke='@K', stroke_width=7))
def tint(w, h, r, inset=22): return P_(rr(inset, inset, w-2*inset, h-2*inset, r), fill='@C', fill_opacity='0.14', stroke='none')
def brackets(w, h, s, i=11, **a): return P_(corners(0, 0, w, h, s, i), stroke='@W', stroke_width=9, **a)
add('tv_focus_button', 'Focus', 512, 128, tint(512, 128, 6) + sandwich(512, 128, 14) + brackets(512, 128, 38),
    'Focus ring for buttons: triple-band outline + bright corner brackets (shape, not colour alone).', 'All')
add('tv_focus_card', 'Focus', 512, 320, tint(512, 320, 8) + sandwich(512, 320, 20) + brackets(512, 320, 52),
    'Focus ring for cards / tiles.', 'Dashboard, Inventory, Connection')
add('tv_focus_navigation', 'Focus', 400, 100, tint(400, 100, 6) + sandwich(400, 100, 12) + '<rect x="22" y="22" width="16" height="56" rx="5" fill="@C" stroke="@K" stroke-width="3"/>'
    + P_('M352 34L376 50L352 66', stroke='@K', stroke_width=14) + P_('M352 34L376 50L352 66', stroke='@C', stroke_width=7), 'Focus for navigation-rail items: left bar + chevron.', 'Connection, Settings, Help')
add('tv_focus_tab', 'Focus', 400, 100, P_('M22 96V30a14 14 0 0 1 14-14H364a14 14 0 0 1 14 14V96Z', fill='@C', fill_opacity='0.14', stroke='none')
    + P_('M7 99V30a24 24 0 0 1 24-24H369a24 24 0 0 1 24 24V99', stroke='@K', stroke_width=7) + P_('M14 99V30a17 17 0 0 1 17-17H369a17 17 0 0 1 17 17V99', stroke='@C', stroke_width=9)
    + P_('M21 99V32a10 10 0 0 1 10-10H369a10 10 0 0 1 10 10V99', stroke='@K', stroke_width=5) + '<rect x="14" y="78" width="372" height="16" fill="@C" stroke="@K" stroke-width="3"/>',
    'Focus for top tabs: outline plus thick underline bar.', 'Dashboard, Inventory, Data, Map, Radio')
add('tv_focus_row', 'Focus', 1200, 96, tint(1200, 96, 6, 20) + sandwich(1200, 96, 10, 3) + '<path d="M30 30L56 48L30 66Z" fill="@C" stroke="@K" stroke-width="4"/>' + brackets(1200, 96, 34, 9),
    'Focus for list rows: left arrow + brackets.', 'Inventory, Data, Radio, Connection')
add('tv_focus_marker', 'Focus', 64, 64, '<path d="M32 5L59 32L32 59L5 32Z" fill="@C" stroke="@K" stroke-width="6"/>' + P_('M20 33L29 42L45 23', stroke='@K', stroke_width=7),
    'Selected-item marker (diamond with check). Combine with a focus ring to show "focused and selected".', 'All')
def hatch(x0, y0, x1, y1, step, **a):
    d = ''
    for off in range(int(x0 - (y1 - y0)), int(x1), step):
        sx, ex = max(off, x0), min(off + (y1 - y0), x1)
        if ex <= sx: continue
        d += f'M{sx} {y1-(sx-off)}L{ex} {y1-(ex-off)}'
    return P_(d, **a)
dash_d = poly_dashed(rr_pts(8, 8, 496, 112, 14), 20, 12)
add('tv_control_disabled', 'Focus', 512, 128, P_(rr(8, 8, 496, 112, 14), fill='@K', fill_opacity='0.5', stroke='none') + hatch(16, 16, 496, 112, 26, stroke='@G', stroke_opacity='0.22', stroke_width=3)
    + P_(dash_d, stroke='@G', stroke_opacity='0.75', stroke_width=5), 'Disabled control: dashed grey outline with diagonal hatching; no glow, no brackets.', 'All')
add('tv_control_pressed', 'Focus', 512, 128, P_(rr(21, 21, 470, 86, 8), fill='@C', fill_opacity='0.85', stroke='none') + sandwich(512, 128, 14) + P_('M26 104V26H486', stroke='@K', stroke_opacity='0.55', stroke_width=6)
    + P_('M30 108H486V30', stroke='@W', stroke_opacity='0.5', stroke_width=3) + brackets(512, 128, 38),
    'Pressed state: filled body with inset edge lines inside the focus ring.', 'All')
# ================= REMOTE GLYPHS =================
R = lambda body: P_('M8 64a56 56 0 1 0 112 0a56 56 0 1 0-112 0', stroke='@C', stroke_width=5) + body
def tri(*pts): return '<path d="M%sZ" fill="@C" stroke="@C" stroke-width="2"/>' % 'L'.join(f'{x} {y}' for x, y in pts)
add('tv_remote_dpad', 'Remote', 128, 128, R(tri((64, 24), (77, 43), (51, 43)) + tri((104, 64), (85, 77), (85, 51)) + tri((64, 104), (51, 85), (77, 85)) + tri((24, 64), (43, 51), (43, 77))
    + P_('M53 64a11 11 0 1 0 22 0a11 11 0 1 0-22 0', stroke='@C', stroke_width=4)), 'D-pad glyph for help / control hints.', 'Help, hint bars')
add('tv_remote_select', 'Remote', 128, 128, R(P_('M40 64a24 24 0 1 0 48 0a24 24 0 1 0-48 0', fill='@C', stroke='@C', stroke_width=2) + P_('M28 64a36 36 0 1 0 72 0a36 36 0 1 0-72 0', stroke='@C', stroke_opacity='0.5', stroke_width=3)),
    'Select / OK glyph.', 'Help, hint bars')
add('tv_remote_back', 'Remote', 128, 128, R(P_('M40 52H78a16 16 0 0 1 0 32H56', stroke='@C', stroke_width=6) + P_('M52 40L40 52L52 64', stroke='@C', stroke_width=6)), 'Back glyph.', 'Help, hint bars')
add('tv_remote_menu', 'Remote', 128, 128, R(P_('M38 48H90M38 64H90M38 80H90', stroke='@C', stroke_width=6)), 'Menu / Options glyph.', 'Help, hint bars')
add('tv_remote_media', 'Remote', 128, 128, R(tri((34, 44), (34, 84), (62, 64)) + '<rect x="72" y="44" width="9" height="40" fill="@C" stroke="none"/><rect x="88" y="44" width="9" height="40" fill="@C" stroke="none"/>'),
    'Play / Pause glyph.', 'Radio, Help')
add('tv_remote_voice', 'Remote', 128, 128, R(P_(rr(54, 32, 20, 40, 10), stroke='@C', stroke_width=5) + P_('M44 62a20 20 0 0 0 40 0M64 82V92M52 94H76', stroke='@C', stroke_width=5)), 'Voice input glyph.', 'Help')
# ================= CONNECTION ILLUSTRATIONS =================
def monitor(x, y, w, h, sw=6, fillop='0.12', stand=True):
    s = P_(rr(x, y, w, h, 12), stroke='@C', stroke_width=sw) + P_(rr(x+16, y+16, w-32, h-32, 6), fill='@C', fill_opacity=fillop, stroke='none')
    if stand: s += P_(f'M{x+w/2} {y+h}V{y+h+26}M{x+w/2-40} {y+h+32}H{x+w/2+40}', stroke='@C', stroke_width=sw)
    return s
def wifi(cx, cy, rs=(30, 52, 74), sw=6):
    return ''.join(P_(arc_d(cx, cy, r, -135, -45), stroke='@C', stroke_width=sw) for r in rs) + f'<circle cx="{cx}" cy="{cy}" r="7" fill="@C" stroke="none"/>'
add('tv_connection_pc', 'Connection', 800, 500, monitor(50, 150, 230, 150) + monitor(430, 100, 230, 160) + P_(rr(690, 140, 70, 200, 10), stroke='@C', stroke_width=6)
    + P_('M706 172H744M706 194H744', stroke='@C', stroke_width=5) + '<circle cx="725" cy="312" r="7" fill="@C" stroke="none"/>' + wifi(355, 215)
    + ''.join(f'<circle cx="{x}" cy="262" r="6" fill="@C" stroke="none"/>' for x in (315, 345, 375, 405)), 'The PC running the game; this device connects to it.', 'Connection')
add('tv_connection_discovery', 'Connection', 800, 500, monitor(50, 205, 150, 100, stand=True)
    + ''.join(P_(arc_d(215, 255, r, -52, 52), stroke='@C', stroke_width=6, stroke_opacity=str(op)) for r, op in ((90, 0.95), (150, 0.7), (210, 0.5), (270, 0.3)))
    + monitor(520, 30, 170, 110, stand=False).replace('stroke="@C"', 'stroke="@C" stroke-opacity="0.45"') + monitor(530, 340, 170, 110, stand=False).replace('stroke="@C"', 'stroke="@C" stroke-opacity="0.45"')
    + monitor(560, 175, 190, 130, stand=False) + P_(corners(540, 155, 230, 170, 36, 0), stroke='@W', stroke_width=7) + '<circle cx="655" cy="322" r="6" fill="@C" stroke="none"/>',
    'Searching the network; one PC found (bracketed), others dimmed.', 'Connection')
add('tv_connection_success', 'Connection', 512, 512, P_('M66 256a190 190 0 1 0 380 0a190 190 0 1 0-380 0', stroke='@C', stroke_width=10) + P_('M91 256a165 165 0 1 0 330 0a165 165 0 1 0-330 0', stroke='@C', stroke_opacity='0.35', stroke_width=4)
    + P_('M150 262L222 334L368 176', stroke='@C', stroke_width=24), 'Connected.', 'Connection')
oct_ = 'M' + 'L'.join(f'{fmt(pt(256,256,200,22.5+45*k)[0])} {fmt(pt(256,256,200,22.5+45*k)[1])}' for k in range(8)) + 'Z'
add('tv_connection_error', 'Connection', 512, 512, P_(oct_, stroke='@A', stroke_width=10) + P_('M184 184L328 328M328 184L184 328', stroke='@A', stroke_width=24)
    + P_('M256 30V62M256 450V482M30 256H62M450 256H482', stroke='@A', stroke_width=8), 'Connection failed (octagon + X in amber; shape differs from success).', 'Connection')
keys = ''.join(P_(rr(88+c*112, 160+r*68, 104, 60, 10), stroke='@C', stroke_width=5) for r in range(4) for c in range(3))
add('tv_connection_manual', 'Connection', 512, 512, P_(rr(52, 44, 408, 80, 12), stroke='@C', stroke_width=6)
    + ''.join(f'<rect x="{66+k*100}" y="62" width="74" height="44" rx="8" fill="@C" fill-opacity="{0.9 if k < 3 else 0.25}" stroke="none"/>' for k in range(4))
    + ''.join(f'<circle cx="{143+k*100}" cy="104" r="4" fill="@C" stroke="none"/>' for k in range(3)) + keys
    + ''.join(f'<circle cx="{140+c*112}" cy="{190+r*68}" r="5" fill="@C" stroke="none"/>' for r in range(3) for c in range(3) if (r, c) != (1, 1))
    + P_(rr(200, 228, 104, 60, 10), fill='@C', fill_opacity='0.2', stroke='@C', stroke_width=5) + P_(corners(192, 220, 120, 76, 20, 0), stroke='@W', stroke_width=6) + '<circle cx="252" cy="258" r="6" fill="@C" stroke="none"/>'
    + P_('M126 394h28M126 394l10-9M126 394l10 9', stroke='@C', stroke_width=5) + '<circle cx="252" cy="396" r="6" fill="@C" stroke="none"/>' + P_('M350 394l9 9 17-19', stroke='@C', stroke_width=5),
    'Numeric-friendly manual IP entry: four octet blocks and an on-screen keypad (no digits drawn; the app renders them).', 'Connection')
# nine-slice insets (left, top, right, bottom) in design units, so focus rings scale to any control size
FOCUS_SLICE = {'tv_focus_button': (44, 44, 44, 44), 'tv_focus_card': (60, 60, 60, 60), 'tv_focus_navigation': (64, 36, 56, 36), 'tv_focus_tab': (48, 48, 48, 0),
               'tv_focus_row': (72, 36, 56, 36), 'tv_control_disabled': (44, 44, 44, 44), 'tv_control_pressed': (44, 44, 44, 44)}
for _a in ASSETS:
    if _a['id'] in FOCUS_SLICE: _a['slice'] = FOCUS_SLICE[_a['id']]

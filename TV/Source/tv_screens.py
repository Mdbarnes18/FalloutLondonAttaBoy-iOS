import os, sys, json, functools
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFont
from svgr import render_svg
import tv_def, tv_raster as R
W, H = 1920, 1080
SAFE = (96, 54, 1824, 1026)
C = (76, 255, 127); T2 = (67, 207, 106); AMB = (227, 161, 47); BRASS = (176, 141, 62); KB = (11, 13, 10); GREY = (123, 127, 115)
FB = '/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf'; FR = '/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf'
OLD = R.assets_pickle(); TV = {a['id']: a for a in tv_def.ASSETS}
OLDS = json.load(open(R.EXIST + '/SHARED/SOURCE/nine_slice.json'))['assets']
USED = set()   # existing (reused) asset ids referenced by the compositions
@functools.lru_cache(None)
def font(sz, bold=True): return ImageFont.truetype(FB if bold else FR, sz)
@functools.lru_cache(maxsize=2048)
def render(svg, w): return render_svg(svg, w, ss=3 if w < 400 else 2)
def nine(img, ins, size):
    l, t, r, b = ins; w, h = img.size; Wd, Hd = size; out = Image.new('RGBA', size, (0, 0, 0, 0))
    xs = [(0, l, 0, l), (l, w-r, l, Wd-r), (w-r, w, Wd-r, Wd)]; ys = [(0, t, 0, t), (t, h-b, t, Hd-b), (h-b, h, Hd-b, Hd)]
    for sx0, sx1, dx0, dx1 in xs:
        for sy0, sy1, dy0, dy1 in ys:
            if sx1 <= sx0 or sy1 <= sy0 or dx1 <= dx0 or dy1 <= dy0: continue
            out.alpha_composite(img.crop((sx0, sy0, sx1, sy1)).resize((dx1-dx0, dy1-dy0), Image.LANCZOS), (dx0, dy0))
    return out
class Screen:
    def __init__(self, name, kind):
        self.name = name; self.img = R.make_bg(kind, W, H).convert('RGBA'); self.boxes = []; self.d = ImageDraw.Draw(self.img); self.used = set(); self.sizes = []
    def note(self, x, y, w, h, what): self.boxes.append((int(x), int(y), int(x+w), int(y+h), what))
    def put(self, im, x, y, what): self.img.alpha_composite(im, (int(x), int(y))); self.note(x, y, im.width, im.height, what)
    def tvnine(self, pid, x, y, w, h):
        a = TV[pid]; m = render(a['svg'], a['w']); self.put(nine(m, a['slice'], (int(w), int(h))), x, y, pid)
    def old(self, oid, x, y, w, h, recolor=None):
        USED.add(oid); self.used.add(oid); a = OLD[oid]; svg = a['svg'].replace(*recolor) if recolor else a['svg']; ls = OLDS[oid]['logicalSize']; ins = OLDS[oid]['insets']; k = 4
        m = render(svg, ls[0]*k); self.put(nine(m, tuple(ins[q]*k for q in ('left', 'top', 'right', 'bottom')), (int(w), int(h))), x, y, oid)
    def icon(self, oid, x, y, size, op=1.0, recolor=None):
        USED.add(oid); self.used.add(oid); svg = OLD[oid]['svg'].replace(*recolor) if recolor else OLD[oid]['svg']; im = render(svg, int(size))
        if op < 1: im = im.copy(); im.putalpha(im.getchannel('A').point(lambda v: int(v*op)))
        self.put(im, x, y, oid)
    def tvicon(self, pid, x, y, size, recolor=None):
        a = TV[pid]; svg = a['svg'].replace(*recolor) if recolor else a['svg']; self.put(render(svg, int(size)), x, y, pid)
    def heading(self, px, py, label, size=36, icon=None):
        x = px + 52
        if icon: self.icon(icon, x, py + 36, 48); x += 62
        self.text(x, py + 40, label, size)
    def text(self, x, y, s, size=28, color=C, bold=True, anchor='la'):
        self.sizes.append(size); f = font(size, bold); bb = self.d.textbbox((x, y), s, font=f, anchor=anchor); self.d.text((x, y), s, font=f, fill=color, anchor=anchor)
        self.boxes.append((bb[0], bb[1], bb[2], bb[3], 'text:' + s))
    def focus(self, fid, x, y, w, h):
        a = TV[fid]; m = render(a['svg'], a['w']); self.put(nine(m, a['slice'], (int(w), int(h))), x, y, fid)
    def bar(self, x, y, w, h, frac, amber=False):
        self.old('progress_bar_track', x, y, w, h); self.old('progress_bar_fill', x, y, max(int(w*frac), 24), h, ('#4CFF7F', '#E3A12F') if amber else None)
    def status_bar(self, title, world='FALLOUT: LONDON', world_icon='world_london', mode='LIVE'):
        self.tvnine('tv_status_bar', 96, 54, 1728, 92)
        self.text(140, 100, title, 52, C, anchor='lm')
        self.icon(world_icon, 580, 66, 68); self.text(662, 100, world, 28, C, anchor='lm')
        self.icon('led_green' if mode == 'LIVE' else 'led_amber', 1110, 80, 40); self.text(1156, 100, mode, 26, C if mode == 'LIVE' else AMB, anchor='lm')
        self.icon('conn_connected', 1396, 76, 48); self.text(1456, 100, 'CONNECTED', 26, C, anchor='lm'); self.icon('led_green', 1722, 80, 40)
    def tabs(self, active, focused=None):
        labels = [('nav_stat', 'STAT'), ('nav_inventory', 'INV'), ('nav_data', 'DATA'), ('nav_map', 'MAP'), ('nav_radio', 'RADIO')]
        for i, (ic, lb) in enumerate(labels):
            x = 96 + i*348; self.old('tab_active' if i == active else 'tab_inactive', x, 166, 336, 80)
            self.icon(ic, x+54, 186, 44); self.text(x+114, 206, lb, 32, C if i == active else T2, anchor='lm')
            if i == focused: self.focus('tv_focus_tab', x-4, 162, 344, 88)
            if i == active and focused != i: self.tvicon('tv_focus_marker', x+336-66, 190, 40)
    def hints(self, items):
        x = 96
        for rid, label in items:
            self.tvicon(rid, x, 976, 46); self.text(x+58, 999, label, 24, T2, anchor='lm'); x += 58 + int(font(24).getlength(label)) + 48
    def panel(self, x, y, w, h, kind='tv_panel_main'): self.tvnine(kind, x, y, w, h)
    def button(self, x, y, w, h, icon, label, right=None, state='normal', size=34):
        if state == 'disabled': self.tvnine('tv_control_disabled', x, y, w, h)
        elif state == 'pressed': self.tvnine('tv_control_pressed', x, y, w, h)
        else: self.old('button_selected' if state == 'selected' else 'button_normal', x, y, w, h)
        col = KB if state in ('selected', 'pressed') else (GREY if state == 'disabled' else C)
        ix = x + 26
        if icon: self.icon(icon, ix, y + (h-64)//2, 64, recolor=('#4CFF7F', '#0B0D0A') if col == KB else None); ix += 88
        if icon: self.text(ix, y + h//2, label, size, col, anchor='lm')
        else: self.text(x + w//2, y + h//2, label, size, col, anchor='mm')
        if right: self.text(x + w - 30, y + h//2, right, size, col, anchor='rm')
    def check(self):
        bad = [(b[4], b[:4]) for b in self.boxes if b[0] < SAFE[0] or b[1] < SAFE[1] or b[2] > SAFE[2] or b[3] > SAFE[3]]
        return bad
    def save(self, path): self.img.convert('RGB').save(path, optimize=True)
HINTS = [('tv_remote_dpad', 'MOVE'), ('tv_remote_select', 'SELECT'), ('tv_remote_back', 'BACK'), ('tv_remote_menu', 'OPTIONS')]
# ============================== screens ==============================
H_MOVE = [('tv_remote_dpad', 'MOVE'), ('tv_remote_select', 'SELECT'), ('tv_remote_back', 'BACK')]
def dashboard():
    s = Screen('dashboard', 'terminal'); s.status_bar('STAT'); s.tabs(0)
    s.panel(96, 268, 540, 682); s.heading(96, 268, 'CONDITION')
    s.icon('body_full_wounded', 221, 340, 290)
    for i, st in enumerate(['limb_ok', 'limb_wounded', 'limb_damaged', 'limb_critical', 'limb_crippled']): s.icon(st, 166 + i*84, 640, 64)
    for j, (ic, lb, val, fr, amb) in enumerate([('stat_health', 'HEALTH', '187 / 250', 0.75, False), ('stat_radiation', 'RADIATION', '112', 0.28, True)]):
        y = 716 + j*110; s.icon(ic, 136, y + 10, 56); s.text(206, y + 22, lb, 24, T2); s.text(600, y + 20, val, 28, AMB if amb else C, anchor='ra'); s.bar(206, y + 54, 394, 34, fr, amber=amb)
    s.panel(660, 268, 576, 682); s.heading(660, 268, 'STATUS')
    rows = [('stat_level', 'LEVEL', '24', None, 'CHARACTER LEVEL'), ('stat_experience', 'EXPERIENCE', '62%', 0.62, None), ('stat_carry_weight', 'CARRY WEIGHT', '212 / 300', 0.7, None), ('stat_action_points', 'ACTION POINTS', '90', 0.9, None)]
    for i, (ic, lb, val, fr, sub) in enumerate(rows):
        y = 366 + i*138; s.icon(ic, 704, y, 64); s.text(794, y + 6, lb, 26); s.text(1196, y + 2, val, 36, anchor='ra')
        if fr is not None: s.bar(794, y + 54, 402, 30, fr)
        else: s.text(794, y + 54, sub, 22, T2)
    s.panel(1260, 268, 564, 682); s.heading(1260, 268, 'MEDICAL')
    s.button(1290, 364, 504, 128, 'med_stimpak', 'STIMPAK', 'x4'); s.focus('tv_focus_button', 1284, 358, 516, 140)
    s.button(1290, 520, 504, 128, 'med_radaway', 'RADAWAY', 'x2')
    s.icon('stat_active_effects', 1312, 684, 48); s.text(1374, 708, 'EFFECTS', 32, anchor='lm')
    for i in range(2): s.icon('sel_dot', 1316, 752 + i*66, 40); s.text(1374, 772 + i*66, f'EFFECT NAME 0{i+1}', 26, anchor='lm'); s.text(1780, 772 + i*66, '--:--', 24, T2, anchor='rm')
    s.hints(H_MOVE + [('tv_remote_menu', 'OPTIONS'), ('tv_remote_media', 'STIMPAK QUICK USE')]); return s
def inventory():
    s = Screen('inventory', 'terminal'); s.status_bar('INVENTORY'); s.tabs(1)
    s.panel(96, 268, 360, 682, 'tv_panel_secondary'); cats = [('cat_weapons', 'WEAPONS'), ('cat_apparel', 'APPAREL'), ('cat_aid', 'AID'), ('cat_ammo', 'AMMO'), ('cat_food', 'FOOD'), ('cat_misc', 'MISC')]
    for i, (ic, lb) in enumerate(cats):
        y = 304 + i*98
        if i == 2: s.old('selection_highlight', 118, y - 4, 316, 96); s.tvicon('tv_focus_marker', 386, y + 20, 36)
        s.icon(ic, 136, y + 8, 68); s.text(224, y + 44, lb, 28, anchor='lm')
    s.panel(480, 268, 820, 682); s.heading(480, 268, 'AID'); s.text(1262, 322, 'WT    VAL', 22, T2, anchor='ra')
    icons = ['med_stimpak', 'med_radaway', 'med_stimpak', 'cat_food', 'cat_drink', 'med_doctors_bag']
    for i in range(6):
        y = 362 + i*94; cy = y + 46
        s.icon(icons[i], 592, y + 14, 64); s.text(676, cy, f'ITEM NAME 0{i+1}', 28, anchor='lm'); s.text(1030, cy, f'x{[4, 2, 1, 6, 3, 1][i]}', 26, T2, anchor='rm')
        s.text(1150, cy, '0.5', 26, T2, anchor='rm'); s.text(1250, cy, '12', 26, T2, anchor='rm')
    s.focus('tv_focus_row', 500, 362 + 94*2 - 1, 780, 94); s.icon('inv_equipped', 534, 362 + 14, 44)
    s.panel(1324, 268, 500, 682, 'tv_panel_secondary'); s.icon('med_stimpak', 1444, 312, 260); s.text(1574, 600, 'ITEM NAME 03', 32, anchor='ma')
    for i, (ic, lb, val) in enumerate([('inv_weight', 'WEIGHT', '0.5'), ('inv_value', 'VALUE', '12'), ('inv_condition', 'CONDITION', '100%')]):
        y = 670 + i*60; s.icon(ic, 1372, y, 44); s.text(1432, y + 22, lb, 26, T2, anchor='lm'); s.text(1780, y + 22, val, 28, anchor='rm')
    s.hints(H_MOVE + [('tv_remote_menu', 'ITEM ACTIONS')]); return s
def data():
    s = Screen('data', 'terminal'); s.status_bar('DATA'); s.tabs(2)
    s.panel(96, 268, 700, 682); s.heading(96, 268, 'QUESTS')
    rows = [(0, 'QUEST TITLE 01', 'sel_dot'), (1, 'OBJECTIVE 01', 'ctl_check'), (1, 'OBJECTIVE 02', 'sel_dot'), (0, 'QUEST TITLE 02', 'sel_dot'), (1, 'OBJECTIVE 01', 'sel_dot'), (0, 'QUEST TITLE 03', 'ctl_check')]
    for i, (lvl, lb, ic) in enumerate(rows):
        y = 350 + i*92; x = 148 + lvl*52
        if lvl: s.icon('tree_branch', x - 6, y + 14, 44)
        s.icon(ic, x + (46 if lvl else 0), y + 22, 36); s.text(x + (96 if lvl else 56), y + 40, lb, 28, anchor='lm')
    s.focus('tv_focus_row', 112, 350 + 92 - 2, 668, 92); s.tvicon('tv_focus_marker', 688, 350 + 92 + 16, 48)
    s.panel(820, 268, 1004, 420); s.heading(820, 268, 'QUEST TITLE 01')
    s.icon('ctl_check', 876, 364, 44); s.text(938, 386, 'OBJECTIVE 01', 28, T2, anchor='lm'); s.icon('sel_arrow', 876, 432, 44); s.text(938, 454, 'OBJECTIVE 02', 28, anchor='lm')
    for i, t in enumerate(['PLACEHOLDER DESCRIPTION TEXT FOR THE SELECTED', 'QUEST. THE APP SUPPLIES THE REAL TEXT FROM', 'THE GAME DATA.']): s.text(876, 520 + i*44, t, 24, T2)
    s.panel(820, 712, 1004, 238, 'tv_panel_secondary'); s.heading(820, 712, 'SUMMARY', 32)
    s.icon('data_browser', 876, 800, 64); s.text(960, 832, 'ACTIVE  07', 30, anchor='lm'); s.icon('status_ok', 1296, 800, 64); s.text(1380, 832, 'DONE  12', 30, anchor='lm')
    s.text(876, 892, 'SELECT TO TRACK  /  MENU FOR FILTERS', 22, T2)
    s.hints(H_MOVE + [('tv_remote_menu', 'FILTER')]); return s
def map_():
    s = Screen('map', 'terminal'); s.status_bar('MAP'); s.tabs(3)
    s.old('frame_screen_clean', 96, 268, 1200, 682)
    s.d.rectangle([140, 312, 1252, 906], fill=(11, 13, 10, 150)); s.note(140, 312, 1112, 594, 'viewport fill')
    ov = Image.open(R.EXIST + '/SHARED/TEXTURES/Overlays/overlay_reticle_grid.png').convert('RGBA').resize((1112, 594), Image.LANCZOS); USED.add('overlay_reticle_grid'); s.used.add('overlay_reticle_grid'); s.put(ov, 140, 312, 'reticle')
    s.icon('map_player', 660, 540, 96); s.icon('map_quest', 880, 420, 72); s.icon('map_custom', 440, 640, 64); s.icon('map_custom', 1000, 700, 64)
    s.text(696, 872, 'MAP IMAGE SUPPLIED BY APP', 22, T2, anchor='ma'); s.icon('map_compass', 1100, 330, 120)
    s.old('button_normal', 1090, 770, 140, 100); s.icon('map_zoom_in', 1126, 788, 64); s.focus('tv_focus_button', 1082, 762, 156, 116)
    s.old('button_normal', 940, 770, 140, 100); s.icon('map_zoom_out', 976, 788, 64)
    s.panel(1320, 268, 504, 682, 'tv_panel_secondary'); s.heading(1320, 268, 'LOCATIONS', 32, icon='map_location_browser')
    for i, (ic, lb) in enumerate([('map_player', 'CURRENT POSITION'), ('map_quest', 'QUEST MARKER'), ('map_custom', 'LOCATION 01'), ('map_custom', 'LOCATION 02'), ('map_workshop', 'WORKSHOP 01'), ('map_custom', 'LOCATION 03')]):
        y = 374 + i*90; s.icon(ic, 1372, y + 12, 56); s.text(1448, y + 40, lb, 24, anchor='lm')
    s.hints([('tv_remote_dpad', 'PAN'), ('tv_remote_select', 'ZOOM IN'), ('tv_remote_back', 'BACK'), ('tv_remote_menu', 'LAYERS')]); return s
def radio():
    s = Screen('radio', 'terminal'); s.status_bar('RADIO'); s.tabs(4)
    s.panel(96, 268, 820, 682); s.heading(96, 268, 'STATIONS')
    for i in range(6):
        y = 356 + i*94; s.icon('radio_station', 204, y + 14, 64); s.text(292, y + 46, f'STATION NAME 0{i+1}', 28, anchor='lm')
        if i == 0: s.tvicon('tv_focus_marker', 828, y + 20, 52)
    s.focus('tv_focus_row', 112, 356 + 94 - 1, 788, 94)
    s.panel(940, 268, 884, 682); s.heading(940, 268, 'NOW PLAYING'); s.icon('radio_wave', 992, 360, 110); s.text(1130, 392, 'STATION NAME 01', 34, anchor='lm'); s.text(1130, 440, 'SIGNAL STRENGTH', 22, T2, anchor='lm')
    s.old('button_normal', 992, 520, 180, 120); s.icon('ctl_chevron_left', 1042, 546, 80); s.old('button_selected', 1202, 520, 180, 120); s.tvicon('tv_remote_media', 1252, 540, 80, ('#4CFF7F', '#0B0D0A'))
    s.old('button_normal', 1412, 520, 180, 120); s.icon('ctl_chevron_right', 1462, 546, 80)
    s.text(1082, 662, 'PREVIOUS', 22, T2, anchor='ma'); s.text(1292, 662, 'PLAY / PAUSE', 22, T2, anchor='ma'); s.text(1502, 662, 'NEXT', 22, T2, anchor='ma')
    s.icon('radio_speaker', 992, 730, 64); s.bar(1078, 742, 560, 40, 0.65); s.text(1780, 762, '65%', 30, anchor='rm')
    s.icon('radio_tuner', 992, 826, 64); s.text(1078, 858, 'TUNING', 26, T2, anchor='lm'); s.bar(1210, 842, 570, 32, 0.4)
    s.hints([('tv_remote_dpad', 'MOVE'), ('tv_remote_select', 'TUNE'), ('tv_remote_media', 'PLAY / PAUSE'), ('tv_remote_back', 'BACK')]); return s
def rail(s, items, sel, focus=None):
    s.tvnine('tv_navigation_rail', 96, 168, 300, 780)
    for i, (ic, lb) in enumerate(items):
        y = 214 + i*104
        if i == focus: s.focus('tv_focus_navigation', 108, y - 8, 276, 100)
        s.icon(ic, 134, y + 16, 52); s.text(200, y + 42, lb, 24, C if i == sel else T2, anchor='lm')
        if i == sel and i != focus: s.tvicon('tv_focus_marker', 346, y + 26, 32)
def connection():
    s = Screen('connection', 'connection'); s.status_bar('CONNECT', mode='LIVE')
    rail(s, [('conn_connecting', 'DISCOVER'), ('conn_host_pc', 'SAVED PCS'), ('ctl_settings', 'MANUAL IP'), ('status_info', 'STATUS')], 0)
    s.tvnine('tv_connection_panel', 424, 168, 760, 380); s.text(500, 208, 'NETWORK DISCOVERY', 30, anchor='lm'); s.put(render(TV['tv_connection_discovery']['svg'], 400), 604, 248, 'tv_connection_discovery')
    s.icon('conn_connecting', 470, 492, 36); s.text(518, 510, 'SEARCHING FOR PCS ON THIS NETWORK', 22, T2, anchor='lm')
    s.panel(1208, 168, 616, 380, 'tv_panel_secondary'); s.icon('conn_host_pc', 1260, 192, 52); s.text(1326, 218, 'SAVED PCS', 30, anchor='lm')
    for i, (nm, on) in enumerate([('PC NAME 01', True), ('PC NAME 02', False), ('PC NAME 03', False)]):
        y = 262 + i*84; s.text(1318, y + 42, nm, 26, anchor='lm'); s.text(1696, y + 44, '000.000.000.000', 20, T2, anchor='rm'); s.icon('led_green' if on else 'led_off', 1716, y + 20, 44) if False else s.icon('led_green' if on else 'led_off', 1722, y + 20, 44)
    s.focus('tv_focus_row', 1226, 262, 580, 84)
    s.panel(424, 572, 1400, 378); s.text(500, 618, 'MANUAL IP', 32, anchor='lm'); s.put(render(TV['tv_connection_manual']['svg'], 300), 470, 648, 'tv_connection_manual')
    for k in range(4):
        x = 830 + k*186; s.old('panel_inset', x, 668, 150, 84); s.text(x + 75, 710, '000', 40, anchor='mm')
        if k < 3: s.text(x + 168, 732, '.', 40, anchor='mm')
    s.button(830, 808, 270, 100, 'conn_connected', 'CONNECT', None, 'normal', 30); s.focus('tv_focus_button', 824, 802, 282, 112)
    s.button(1130, 808, 270, 100, 'ctl_save', 'SAVE', None, 'normal', 30); s.button(1430, 808, 270, 100, 'ctl_search', 'SCAN', None, 'normal', 30)
    s.hints(H_MOVE + [('tv_remote_menu', 'OPTIONS'), ('tv_remote_media', 'RESCAN')]); return s
def settings():
    s = Screen('settings', 'settings'); s.status_bar('SETTINGS', mode='DEMO')
    rail(s, [('conn_connected', 'CONNECTION'), ('ctl_settings', 'DISPLAY'), ('radio_speaker', 'SOUND'), ('ind_health_ok', 'MEDICAL'), ('status_info', 'ABOUT')], 1)
    s.panel(424, 168, 1400, 782); s.text(476, 222, 'MODE', 32, anchor='lm')
    s.button(476, 254, 632, 104, 'status_ok', 'LIVE GAME', None, 'normal', 30); s.button(1136, 254, 632, 104, 'data_browser', 'DEMO MODE', 'ACTIVE', 'selected', 30)
    s.tvnine('tv_notification_panel', 476, 380, 1292, 124); s.icon('status_warning', 548, 416, 52); s.text(624, 442, 'DEMO MODE: NO GAME DATA IS BEING READ', 26, AMB, anchor='lm')
    s.text(476, 556, 'MEDICAL', 32, anchor='lm')
    for i, (lb, tg) in enumerate([('AUTO-STIMPAK', 'toggle_on'), ('SCANLINES', 'toggle_off'), ('SCREEN GLOW', 'toggle_on')]):
        y = 584 + i*104
        s.text(580, y + 48, lb, 30, anchor='lm'); s.put(render(OLD[tg]['svg'], 144), 1580, y + 14, tg); USED.add(tg); s.used.add(tg)
    s.focus('tv_focus_row', 456, 584 + 104 - 2, 1328, 100)
    s.hints(H_MOVE + [('tv_remote_menu', 'OPTIONS')]); return s
def help_():
    s = Screen('help', 'terminal'); s.status_bar('HELP')
    rail(s, [('conn_connected', 'REMOTE'), ('status_info', 'FOCUS GUIDE'), ('ctl_settings', 'TIPS')], 0)
    s.panel(424, 168, 1400, 520); s.heading(424, 168, 'REMOTE CONTROL', 34)
    items = [('tv_remote_dpad', 'D-PAD', 'MOVE FOCUS'), ('tv_remote_select', 'SELECT', 'ACTIVATE'), ('tv_remote_back', 'BACK', 'RETURN / CLOSE'), ('tv_remote_menu', 'MENU', 'OPTIONS'), ('tv_remote_media', 'PLAY / PAUSE', 'RADIO'), ('tv_remote_voice', 'VOICE', 'SEARCH (IF SUPPORTED)')]
    for i, (ic, lb, ds) in enumerate(items):
        col, row = i % 2, i // 2; x = 484 + col*690; y = 262 + row*136
        s.tvicon(ic, x, y, 104); s.text(x + 130, y + 30, lb, 32, anchor='lm'); s.text(x + 130, y + 76, ds, 24, T2, anchor='lm')
    s.panel(424, 712, 1400, 238, 'tv_panel_secondary'); s.heading(424, 712, 'FOCUS GUIDE', 30)
    for x, lb, st in [(480, 'NORMAL', 'normal'), (870, 'FOCUSED', 'focus'), (1260, 'PRESSED', 'pressed'), (1630, 'OFF', 'disabled')]:
        w = 330 if st != 'disabled' else 140
        if st == 'focus': s.button(x, 812, w, 90, None, lb, None, 'normal', 26); s.focus('tv_focus_button', x - 6, 806, w + 12, 102)
        else: s.button(x, 812, w, 90, None, lb, None, st if st in ('pressed', 'disabled') else 'normal', 26)
    s.hints([('tv_remote_back', 'BACK')]); return s
SCREENS = [('tv_screen_dashboard', dashboard), ('tv_screen_inventory', inventory), ('tv_screen_data', data), ('tv_screen_map', map_), ('tv_screen_radio', radio),
           ('tv_screen_connection', connection), ('tv_screen_settings', settings), ('tv_screen_help', help_)]
if __name__ == '__main__':
    os.makedirs('/tmp/screens', exist_ok=True)
    for name, fn in SCREENS:
        s = fn(); bad = s.check(); s.save(f'/tmp/screens/{name}.png'); print(name, 'safe-area violations:', len(bad), bad[:3])
    print('reused assets referenced:', len(USED))

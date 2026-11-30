"""Extract the authentic logotype from the approved app icon (no redrawing).
Glyph pixels are bright green; the CRT field behind them is dark green. Brightness becomes alpha and the
original colours are kept, so the lettering (glow and scanline texture included) is unchanged."""
import numpy as np
from PIL import Image
ICON = '/mnt/user-data/uploads/AppIcon-Original.png'
def icon(): return Image.open(ICON).convert('RGBA')
def wordmark():
    im = icon(); box = (165, 245, 815, 515); c = im.crop(box); a = np.asarray(c).astype(np.float32)
    g = a[..., 1]; alpha = np.clip((g - 105.0)/(205.0 - 105.0), 0, 1); alpha = alpha*alpha*(3 - 2*alpha)
    h, w = alpha.shape; yy, xx = np.mgrid[0:h, 0:w]; alpha[(xx > 568) & (yy > 175)] = 0; alpha[yy > 247] = 0
    out = a.copy(); out[..., 3] = alpha*255; img = Image.fromarray(out.astype(np.uint8), 'RGBA')
    bb = img.getchannel('A').point(lambda v: 255 if v > 20 else 0).getbbox(); return img.crop(bb)

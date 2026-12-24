"""Check the exact resource set shared by all five clients using only the standard library."""
from pathlib import Path
import base64
import hashlib
import re
import struct
import sys
import wave

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'Assets'
MAPS = {
    'London/mapgreyscale-4k.png',
    'Commonwealth/mapgreyscale.png',
    'Commonwealth/mapgreyscale-4k.png',
    'Commonwealth/mapcolor.png',
    'Commonwealth/mapthreatlevel-4k.png',
    'Commonwealth/satview.jpg',
    'Commonwealth/satview-color.jpg',
}
BRANDING = {'FalloutCompanion.png': (1024, 1024), 'TVBanner.png': (320, 180)}
AUDIO = {'menu_navigate.wav', 'button_confirm.wav'}
DEMOS = {'LONDON.txt', 'COMMONWEALTH.txt'}


def validate():
    wanted = {f'{folder}/{name}' for folder, names in [
        ('Audio', AUDIO), ('Maps', MAPS), ('Branding', BRANDING), ('Demo', DEMOS)
    ] for name in names}
    paths = {f.relative_to(ASSETS).as_posix() for f in ASSETS.rglob('*') if f.is_file() and f.name != '.DS_Store'}
    if paths != wanted:
        sys.exit(f'Asset inventory mismatch. Missing {sorted(wanted - paths)}. Unlisted {sorted(paths - wanted)}.')
    seen = {}
    for name in sorted(paths):
        file = ASSETS / name
        data = file.read_bytes()
        digest = hashlib.sha256(data).digest()
        if not data or data.startswith(b'version https://git-lfs.github.com/'):
            sys.exit(f'Empty file or unresolved LFS pointer at {name}')
        if digest in seen:
            sys.exit(f'Duplicate resources at {name} and {seen[digest]}')
        seen[digest] = name
        if file.suffix == '.png':
            if not data.startswith(b'\x89PNG\r\n\x1a\n') or b'IEND' not in data[-16:]:
                sys.exit(f'Invalid PNG at {name}')
            if file.name in BRANDING and struct.unpack('>II', data[16:24]) != BRANDING[file.name]:
                sys.exit(f'Unexpected dimensions at {name}')
        elif file.suffix == '.jpg' and not data.startswith(b'\xff\xd8'):
            sys.exit(f'Invalid JPEG at {name}')
        elif file.suffix == '.wav':
            with wave.open(str(file), 'rb') as sound:
                if sound.getnframes() <= 0:
                    sys.exit(f'Empty sound at {name}')
        elif file.suffix == '.txt':
            if not base64.b64decode(data.strip(), validate=True).startswith(b'\x08\x00\x00\x00\x00'):
                sys.exit(f'Missing object root in {name}')
    swift = ROOT / 'Apps/Apple/Sources'
    images, sounds = set(), set()
    for file in swift.glob('*.swift'):
        text = file.read_text(encoding='utf-8')
        images.update(re.findall(r'\bImage\s*\(\s*"([^"]+)"', text))
        sounds.update(name + '.wav' for name in re.findall(r'CompanionAudio\.shared\.play\("([^"]+)"\)', text))
    if images != {'CompanionMark'} or sounds != AUDIO:
        sys.exit(f'Unexpected Apple asset references. Images {images}, sounds {sounds}.')
    kotlin = (ROOT / 'Shared/kotlin/MapTextures.kt').read_text(encoding='utf-8')
    if set(re.findall(r'"((?:London|Commonwealth)/[^"]+)"', kotlin)) != MAPS:
        sys.exit('Update Kotlin map profiles and map inventory together.')
    print(f'Verified {len(paths)} unique resources including {len(MAPS)} map textures.')


if __name__ == '__main__':
    validate()

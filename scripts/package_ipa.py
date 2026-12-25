"""Package an unsigned app with plain ZIP headers compatible with LiveContainer."""
from pathlib import Path
import plistlib
import sys
import zipfile


def package(app: Path, output: Path):
    info = plistlib.loads((app / 'Info.plist').read_bytes())
    executable = app / info['CFBundleExecutable']
    if not executable.is_file() or not executable.stat().st_mode & 0o111:
        raise ValueError('Missing bundle executable or execute bit')
    if info['DTPlatformName'] != 'iphoneos':
        raise ValueError('A device build is required')
    files = [app / 'Info.plist', executable]
    rest = sorted(f for f in app.rglob('*') if f not in files)
    with zipfile.ZipFile(output, 'w', compression=zipfile.ZIP_STORED, allowZip64=False) as ipa:
        for directory in ['Payload/', f'Payload/{app.name}/']:
            entry = zipfile.ZipInfo(directory)
            entry.external_attr = (0o40755 << 16) | 16
            ipa.writestr(entry, b'')
        for f in files + rest:
            if f.is_symlink():
                raise ValueError(f'Unexpected symbolic link in bundle: {f.name}')
            ipa.write(f, 'Payload/' + f.relative_to(app.parent).as_posix())
    with zipfile.ZipFile(output) as ipa:
        if ipa.testzip() or any(f.extra or f.flag_bits & 9 or f.compress_type for f in ipa.infolist()):
            raise ValueError('Invalid archive or unsupported ZIP features')
        for f in files + rest:
            relative = 'Payload/' + f.relative_to(app.parent).as_posix()
            if f.is_file() and ipa.read(relative) != f.read_bytes():
                raise ValueError(f'File changed during packaging: {f.name}')
        if not ((ipa.getinfo(f'Payload/{app.name}/{executable.name}').external_attr >> 16) & 0o111):
            raise ValueError('Lost execute permission')
    print(f'Verified {output.name} for iPhone and iPad')


if __name__ == '__main__':
    package(Path(sys.argv[1]), Path(sys.argv[2]))

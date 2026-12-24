"""Stage only the verified user-facing resources for XcodeGen."""
import json
import shutil
from validate_assets import ASSETS, ROOT, AUDIO, DEMOS, MAPS, validate


def prepare():
    validate()
    generated = ROOT / "Apps/Apple/Generated"
    generated.mkdir(exist_ok=True)
    catalog = generated / "Assets.xcassets"
    info = {"author": "xcode", "version": 1}
    catalog.mkdir(exist_ok=True)
    (catalog / "Contents.json").write_text(json.dumps({"info": info}), encoding="utf-8")
    for group, name, image in [
        ("AppIcon.appiconset", "AppIcon.png", {"platform": "ios", "size": "1024x1024"}),
        ("CompanionMark.imageset", "CompanionMark.png", {"scale": "1x"}),
    ]:
        directory = catalog / group
        directory.mkdir(exist_ok=True)
        shutil.copyfile(ASSETS / "Branding/FalloutCompanion.png", directory / name)
        metadata = {"info": info, "images": [dict(image, idiom="universal", filename=name)]}
        if group.endswith(".appiconset"):
            metadata["properties"] = {"pre-rendered": True}
        (directory / "Contents.json").write_text(json.dumps(metadata, indent=2), encoding="utf-8")
    for folder, inventory in [("Maps", MAPS), ("Audio", AUDIO), ("Demo", DEMOS)]:
        for path in (generated / folder).rglob("*"):
            if path.is_file() and path.relative_to(generated / folder).as_posix() not in inventory:
                path.unlink()
        for name in inventory:
            target = generated / folder / name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ASSETS / folder / name, target)
    print("Generated Apple icon, in-app mark, sounds, maps and samples.")


if __name__ == "__main__":
    prepare()

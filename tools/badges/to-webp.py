"""Convertit les PNG rendus par build-assets.js en WebP (avec transparence) pour l'app.

Usage : python3 tools/badges/to-webp.py <dossier png> <app/src/main/assets/badges>
"""
import json
import pathlib
import shutil
import sys

from PIL import Image

src = pathlib.Path(sys.argv[1])
dst = pathlib.Path(sys.argv[2])
dst.mkdir(parents=True, exist_ok=True)
for old in dst.glob("*.webp"):
    old.unlink()
total = 0
for png in sorted(src.glob("*.png")):
    img = Image.open(png).convert("RGBA")
    target = dst / (png.stem + ".webp")
    img.save(target, "WEBP", quality=88, method=6, alpha_quality=90)
    total += target.stat().st_size
shutil.copy(src / "animations.json", dst / "animations.json")
json.load(open(dst / "animations.json"))
print(f"{len(list(dst.glob('*.webp')))} images, {total // 1024} Ko")

#!/usr/bin/env python3
"""KING M launcher icons from murad's ORIGINAL photo (NOT the cartoon avatar, NOT the mascot).

Source: icon-source/murad-photo.jpg (660x675, asal photo — murad ka hukam 7 Dec 09:19).
  -> icon-source/app-icon.png (1024x1024 square crop, head + shoulders)
  -> res/mipmap-*/ic_launcher.png + ic_launcher_round.png
  -> res/mipmap-*/ic_launcher_foreground.png (adaptive, face inside safe zone)

Usage: python3 tools/make-icon.py
Needs: Pillow (pip install pillow).
"""
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC = os.path.join(ROOT, "icon-source", "murad-photo.jpg")
RES = os.path.join(ROOT, "app", "src", "main", "res")

DENS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
FG = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}


def square_crop(im):
    """Top-aligned square crop: head + shoulders, face ~43% down."""
    w, h = im.size
    side = min(w, h)
    return im.crop((0, 0, side, side))


def circle(img):
    """Circular mask on a copy (transparent corners)."""
    out = img.convert("RGBA")
    mask = Image.new("L", out.size, 0)
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, out.size[0], out.size[1]), fill=255)
    out.putalpha(mask)
    return out


def main():
    if not os.path.isfile(SRC):
        print(f"ERROR: {SRC} nahi mila.")
        sys.exit(1)
    src = Image.open(SRC).convert("RGB")
    crop = square_crop(src)
    print(f"source {src.size} -> square crop {crop.size}")

    # 1024 reference icon.
    crop.resize((1024, 1024), Image.LANCZOS).save(
        os.path.join(ROOT, "icon-source", "app-icon.png")
    )

    # Adaptive foreground master: face at 80% of the 432 canvas, transparent pad.
    fg_master = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    inner = crop.resize((346, 346), Image.LANCZOS).convert("RGBA")
    fg_master.alpha_composite(inner, (43, 43))

    for dens, px in DENS.items():
        d = os.path.join(RES, f"mipmap-{dens}")
        os.makedirs(d, exist_ok=True)
        crop.resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher.png"))
        circle(crop.resize((px, px), Image.LANCZOS)).save(
            os.path.join(d, "ic_launcher_round.png")
        )
        fg_master.resize((FG[dens], FG[dens]), Image.LANCZOS).save(
            os.path.join(d, "ic_launcher_foreground.png")
        )

    # Self-check.
    for dens, px in DENS.items():
        for name in ("ic_launcher.png", "ic_launcher_round.png", "ic_launcher_foreground.png"):
            f = os.path.join(RES, f"mipmap-{dens}", name)
            assert os.path.getsize(f) > 0, f"khali: {f}"
        corner = Image.open(
            os.path.join(RES, f"mipmap-{dens}", "ic_launcher_round.png")
        ).convert("RGBA").getpixel((0, 0))
        assert corner[3] == 0, f"{dens} round icon ka kona transparent nahi: {corner}"
    print("OK: saare icons ban gaye (murad ASAL photo, cartoon nahi, mascot nahi).")
    print("Foreground: face 80% canvas par, safe zone ke andar.")


if __name__ == "__main__":
    main()

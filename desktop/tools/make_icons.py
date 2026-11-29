#!/usr/bin/env python3
"""The desktop packages' icons, made from the phone's 512 px store icon, a full square.

Writes desktop/icons: wm-chroma.icns (macOS), wm-chroma.ico (Windows), wm-chroma-512.png (Linux)
and wm-chroma-256.png (the window). Needs Pillow. Run it again after the icon changes.
"""
import pathlib

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "desktop/icons"


def rounded(image, inset):
    """The icon in a rounded square [inset] of its side in from each edge, as desktop icons are drawn."""
    side = 1024
    pad = round(side * inset)
    box = side - 2 * pad
    mask = Image.new("L", (box * 4, box * 4))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, box * 4 - 1, box * 4 - 1), round(box * 4 * 0.2237), fill=255)
    out = Image.new("RGBA", (side, side))
    out.paste(image.resize((box, box), Image.LANCZOS), (pad, pad), mask.resize((box, box), Image.LANCZOS))
    return out


def main():
    source = Image.open(ROOT / "app/src/main/ic_launcher-playstore.png").convert("RGB")
    OUT.mkdir(exist_ok=True)
    # macOS draws its icons with a margin, about a tenth of the side; the others fill the square.
    rounded(source, 100 / 1024).save(OUT / "wm-chroma.icns", format="ICNS")
    full = rounded(source, 0)
    full.save(OUT / "wm-chroma.ico", format="ICO", sizes=[(n, n) for n in (16, 24, 32, 48, 64, 128, 256)])
    for n in (256, 512):
        full.resize((n, n), Image.LANCZOS).save(OUT / f"wm-chroma-{n}.png")
    print("wrote", ", ".join(sorted(p.name for p in OUT.iterdir())))


if __name__ == "__main__":
    main()

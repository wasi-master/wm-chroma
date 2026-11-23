#!/usr/bin/env python3
"""Regenerates the WM Chroma launcher icon from one vector definition.

The mark follows the WM family lockup (WM Keyboard, WM Pass): the same white speech-bubble pin
and WM monogram, here over three overlapping lights, red, green and blue, where the keyboard or
the shield sits. They add as light does: yellow, cyan and magenta where two meet, near white in
the middle. The primaries are chosen in OKLCH so they sit together without one glaring. The WM
outlines in wm_outline.txt come from WM Keyboard's own icon, so the font is not needed.

Writes, under app/src/main:
  res/drawable/ic_launcher_background.xml   dark ink gradient
  res/drawable/ic_launcher_monochrome.xml   themed-icon layer
  res/mipmap-*/ic_launcher_fg.webp          the lockup, rendered per density
  res/mipmap-anydpi-v26/ic_launcher.xml     the adaptive icon
  ic_launcher-playstore.png                 512 px, for the store listing

Requires: Pillow, rsvg-convert, cwebp.

    python3 tools/gen_icon.py --preview /tmp/icon.png
    python3 tools/gen_icon.py --out .
"""

from __future__ import annotations

import argparse
import math
import os
import shutil
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))

# ---------------------------------------------------------------- colour


def _mul(m, v):
    return [sum(m[i][j] * v[j] for j in range(3)) for i in range(3)]


def oklch_hex(l: float, c: float, h: float) -> str:
    """OKLCH to sRGB hex with CSS Color 4's matrices, reducing chroma until it fits."""
    lms_from_lab = [[1.0, 0.3963377773761749, 0.2158037573099136],
                    [1.0, -0.1055613458156586, -0.0638541728258133],
                    [1.0, -0.0894841775298119, -1.2914855480194092]]
    lin_from_lms = [[4.0767416621, -3.3077115913, 0.2309699292],
                    [-1.2684380046, 2.6097574011, -0.3413193965],
                    [-0.0041960863, -0.7034186147, 1.7076147010]]
    while True:
        a, b = c * math.cos(math.radians(h)), c * math.sin(math.radians(h))
        lms = [x ** 3 for x in _mul(lms_from_lab, [l, a, b])]
        lin = _mul(lin_from_lms, lms)
        if all(-1e-4 <= x <= 1 + 1e-4 for x in lin) or c <= 0:
            break
        c -= 0.002
    def enc(x: float) -> int:
        x = min(1.0, max(0.0, x))
        v = 12.92 * x if x <= 0.0031308 else 1.055 * x ** (1 / 2.4) - 0.055
        return round(v * 255)
    return "#%02X%02X%02X" % tuple(enc(x) for x in lin)


# ---------------------------------------------------------------- palette
BG_TOP, BG_BOTTOM = oklch_hex(0.27, 0.025, 300), oklch_hex(0.17, 0.018, 300)
# The three lights: OKLCH lightness, chroma, hue.
LIGHTS = [(0.64, 0.22, 27.0), (0.80, 0.22, 146.0), (0.54, 0.25, 264.0)]
WM_A, WM_B = oklch_hex(0.60, 0.19, 28), oklch_hex(0.55, 0.19, 262)
PIN_FILL = "#FFFFFF"
SHADOW = oklch_hex(0.10, 0.02, 300)

# ---------------------------------------------------------------- geometry
C = 54.0
SAFE_R = 32.5

# Three circles in a triangle under the pin: red at left, green at right, blue below.
LIGHT_CX, LIGHT_CY, LIGHT_R, LIGHT_D = C, 74.5, 13.0, 7.6
LIGHT_ANGLES = (210.0, 330.0, 90.0)

# Identical to WM Keyboard's pin, so the monogram lands in the same place.
PIN_W, PIN_BODY, PIN_TIP, PIN_RX, PIN_TIPW, PIN_TOP = 41.0, 33.0, 9.5, 9.5, 4.9, 17.5
PIN_HALO = 1.6

DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}


def f(v: float) -> str:
    return f"{v:.2f}".rstrip("0").rstrip(".")


def lights() -> list[tuple[float, float]]:
    return [(LIGHT_CX + LIGHT_D * math.cos(math.radians(t)), LIGHT_CY + LIGHT_D * math.sin(math.radians(t))) for t in LIGHT_ANGLES]


def circle_path(x: float, y: float, r: float) -> str:
    return f"M{f(x - r)},{f(y)} A{f(r)},{f(r)} 0 1 0 {f(x + r)},{f(y)} A{f(r)},{f(r)} 0 1 0 {f(x - r)},{f(y)} Z"


def pin_path(grow: float = 0.0) -> str:
    w, body, tip = PIN_W + 2 * grow, PIN_BODY + 2 * grow, PIN_TIP + grow
    rx, tw, top = PIN_RX + grow, PIN_TIPW + grow * 1.05, PIN_TOP - grow
    l, r = C - w / 2, C + w / 2
    b, ty = top + body, top + body + tip
    return (
        f"M{f(l + rx)},{f(top)} H{f(r - rx)} A{f(rx)},{f(rx)} 0 0 1 {f(r)},{f(top + rx)} "
        f"V{f(b - rx)} A{f(rx)},{f(rx)} 0 0 1 {f(r - rx)},{f(b)} "
        f"H{f(C + tw)} L{f(C)},{f(ty)} L{f(C - tw)},{f(b)} "
        f"H{f(l + rx)} A{f(rx)},{f(rx)} 0 0 1 {f(l)},{f(b - rx)} "
        f"V{f(top + rx)} A{f(rx)},{f(rx)} 0 0 1 {f(l + rx)},{f(top)} Z"
    )


def lockup_scale() -> float:
    """Uniform scale about the centre that keeps everything inside the adaptive mask's safe zone."""
    worst = max(math.hypot(x - C, y - C) for x, y in [(C - PIN_W / 2, PIN_TOP), (C + PIN_W / 2, PIN_TOP)])
    for x, y in lights():
        worst = max(worst, math.hypot(x - C, y - C) + LIGHT_R)
    return min(1.0, SAFE_R / worst)


def gradient(gid: str, c1: str, c2: str, x2: float = 1, y2: float = 1) -> str:
    return (f'<linearGradient id="{gid}" x1="0" y1="0" x2="{x2}" y2="{y2}">'
            f'<stop offset="0" stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/>'
            f'</linearGradient>')


def svg(body: str, defs: str = "") -> str:
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" '
            f'viewBox="0 0 108 108"><defs>{defs}</defs>{body}</svg>')


def background_svg() -> str:
    return svg('<rect width="108" height="108" fill="url(#bg)"/>', gradient("bg", BG_TOP, BG_BOTTOM))


SHADOW_FILTER = ('<filter id="sh" x="-40%" y="-40%" width="180%" height="190%">'
                 f'<feDropShadow dx="0" dy="1.4" stdDeviation="1.5" flood-color="{SHADOW}" '
                 'flood-opacity="0.55"/></filter>')


def foreground_svg(wm: str) -> str:
    s = lockup_scale()
    defs = [SHADOW_FILTER, gradient("wmg", WM_A, WM_B, 1, 0)]
    # The pin's halo is cut out of the lights, as it is out of the keyboard's body.
    defs.append(f'<mask id="halo"><rect width="108" height="108" fill="white"/><path d="{pin_path(PIN_HALO)}" fill="black"/></mask>')
    circles = "".join(
        f'<circle cx="{f(x)}" cy="{f(y)}" r="{f(LIGHT_R)}" fill="{oklch_hex(*c)}" style="mix-blend-mode:screen"/>'
        for (x, y), c in zip(lights(), LIGHTS)
    )
    inner = (f'<g mask="url(#halo)"><g filter="url(#sh)"><g style="isolation:isolate">{circles}</g></g></g>'
             f'<g filter="url(#sh)"><path d="{pin_path()}" fill="{PIN_FILL}"/></g>'
             f'<path d="{wm}" fill="url(#wmg)"/>')
    return svg(f'<g transform="translate({C},{C}) scale({s:.4f}) translate({-C},{-C})">{inner}</g>', "".join(defs))


def background_xml() -> str:
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/gen_icon.py. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:type="linear">
                <item
                    android:color="#FF{BG_TOP[1:]}"
                    android:offset="0.0" />
                <item
                    android:color="#FF{BG_BOTTOM[1:]}"
                    android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
"""


def monochrome_xml(wm: str) -> str:
    s = lockup_scale()
    # The lights as three outlined rings (filled they would merge into one blob), and the pin's
    # halo, the pin and the monogram as one even-odd path so they knock out of each other.
    rings = "\n".join(
        f'        <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" '
        f'android:pathData="{circle_path(x, y, LIGHT_R)} {circle_path(x, y, LIGHT_R - 3.2)}" />'
        for x, y in lights()
    )
    pin = " ".join([pin_path(PIN_HALO), pin_path(), wm])
    return f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/gen_icon.py. Themed-icon layer. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:scaleX="{s:.4f}"
        android:scaleY="{s:.4f}">
{rings}
        <path
            android:fillColor="#FFFFFFFF"
            android:fillType="evenOdd"
            android:pathData="{pin}" />
    </group>
</vector>
"""


ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_fg" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""


def render(svg_text: str, px: int, tmp: str, name: str) -> str:
    src = os.path.join(tmp, f"{name}.svg")
    dst = os.path.join(tmp, f"{name}-{px}.png")
    with open(src, "w") as fh:
        fh.write(svg_text)
    subprocess.run(["rsvg-convert", "-w", str(px), "-h", str(px), src, "-o", dst], check=True)
    return dst


def to_webp(png: str, dst: str) -> None:
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    subprocess.run(["cwebp", "-lossless", "-exact", "-quiet", png, "-o", dst], check=True)


def composed(bg: str, fg: str, px: int, tmp: str, name: str) -> Image.Image:
    return Image.alpha_composite(
        Image.open(render(bg, px, tmp, f"bg-{name}")).convert("RGBA"),
        Image.open(render(fg, px, tmp, f"fg-{name}")).convert("RGBA"),
    )


def masked(img: Image.Image, round_icon: bool) -> Image.Image:
    """The icon as a launcher would crop it, for previews."""
    n = int(img.width * 72 / 108)
    crop = img.crop(((img.width - n) // 2,) * 2 + ((img.width + n) // 2,) * 2)
    mask = Image.new("L", crop.size, 0)
    d = ImageDraw.Draw(mask)
    if round_icon:
        d.ellipse((0, 0, crop.width - 1, crop.height - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, crop.width - 1, crop.height - 1), radius=int(crop.width * 0.22), fill=255)
    out = Image.new("RGBA", crop.size, (0, 0, 0, 0))
    out.paste(crop, (0, 0), mask)
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", help="repository root to write assets under")
    ap.add_argument("--preview", help="write a preview PNG (square and round crops) here")
    args = ap.parse_args()
    for tool in ("rsvg-convert", "cwebp"):
        if not shutil.which(tool):
            sys.exit(f"missing required tool: {tool}")
    with open(os.path.join(HERE, "wm_outline.txt")) as fh:
        wm = fh.read().strip()
    bg, fg = background_svg(), foreground_svg(wm)

    with tempfile.TemporaryDirectory() as tmp:
        full = composed(bg, fg, 768, tmp, "full")
        if args.preview:
            sheet = Image.new("RGBA", (1100, 540), (245, 243, 240, 255))
            sheet.alpha_composite(masked(full, False).resize((512, 512), Image.LANCZOS), (14, 14))
            sheet.alpha_composite(masked(full, True).resize((512, 512), Image.LANCZOS), (574, 14))
            sheet.save(args.preview)
        if not args.out:
            return
        main_dir = os.path.join(args.out, "app", "src", "main")
        res = os.path.join(main_dir, "res")
        os.makedirs(os.path.join(res, "drawable"), exist_ok=True)
        with open(os.path.join(res, "drawable", "ic_launcher_background.xml"), "w") as fh:
            fh.write(background_xml())
        with open(os.path.join(res, "drawable", "ic_launcher_monochrome.xml"), "w") as fh:
            fh.write(monochrome_xml(wm))
        os.makedirs(os.path.join(res, "mipmap-anydpi-v26"), exist_ok=True)
        with open(os.path.join(res, "mipmap-anydpi-v26", "ic_launcher.xml"), "w") as fh:
            fh.write(ADAPTIVE)
        for dpi, factor in DENSITIES.items():
            px = int(round(108 * factor))
            to_webp(render(fg, px, tmp, f"fg-{dpi}"), os.path.join(res, f"mipmap-{dpi}", "ic_launcher_fg.webp"))
        store = composed(bg, fg, 512, tmp, "store")
        store.save(os.path.join(main_dir, "ic_launcher-playstore.png"))
    print("icon assets written")


if __name__ == "__main__":
    main()

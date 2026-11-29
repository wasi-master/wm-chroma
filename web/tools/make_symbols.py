#!/usr/bin/env python3
"""
Draws web/src/wasmJsMain/resources/assets/symbols.ttf: the few symbols the app's text uses that
the font built into Compose for web does not have. Without them Compose asks Google Fonts, which
the site's content security policy refuses, and shows an empty box. Needs fontTools.

    python3 web/tools/make_symbols.py

The same shapes give the same file. A new symbol in the app's text needs a shape here.
"""
import math
import pathlib

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

OUT = pathlib.Path(__file__).resolve().parents[1] / "src/wasmJsMain/resources/assets/symbols.ttf"
# A fixed date (seconds since 1904), so a rerun makes the same file.
DATE = 3_800_000_000


def polygon(pen, points):
    # TrueType fills clockwise outlines; shapes that overlap must all turn the same way.
    area = sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(points, points[1:] + points[:1]))
    points = [(round(x), round(y)) for x, y in (points if area < 0 else points[::-1])]
    pen.moveTo(points[0])
    for p in points[1:]:
        pen.lineTo(p)
    pen.closePath()


def line(pen, a, b, width=84):
    (x0, y0), (x1, y1) = a, b
    d = math.hypot(x1 - x0, y1 - y0)
    nx, ny = -(y1 - y0) / d * width / 2, (x1 - x0) / d * width / 2
    polygon(pen, [(x0 + nx, y0 + ny), (x1 + nx, y1 + ny), (x1 - nx, y1 - ny), (x0 - nx, y0 - ny)])


def right_arrow(pen):
    line(pen, (90, 350), (820, 350))
    line(pen, (590, 610), (850, 320))
    line(pen, (590, 90), (850, 380))


def down_arrow(pen):
    line(pen, (350, 700), (350, 10))
    line(pen, (90, 240), (380, -20))
    line(pen, (610, 240), (320, -20))


def check(pen):
    line(pen, (90, 330), (315, 90), 96)
    line(pen, (265, 90), (710, 640), 96)


def cross(pen):
    line(pen, (110, 110), (640, 640), 96)
    line(pen, (110, 640), (640, 110), 96)


def circle(pen):
    cx, cy, r, n = 375, 350, 290, 8
    # Clockwise; each off-curve point is where its neighbours' tangents meet.
    k = r / math.cos(math.pi / n)
    pen.qCurveTo(*[(round(cx + k * math.cos(-2 * math.pi * i / n)), round(cy + k * math.sin(-2 * math.pi * i / n))) for i in range(n)], None)
    pen.closePath()


SHAPES = {
    "arrowright": ("→", 940, right_arrow),
    "arrowdown": ("↓", 700, down_arrow),
    "uptriangle": ("▲", 800, lambda pen: polygon(pen, [(60, 40), (400, 680), (740, 40)])),
    "diamond": ("◆", 780, lambda pen: polygon(pen, [(390, 690), (720, 350), (390, 10), (60, 350)])),
    "circle": ("●", 750, circle),
    "check": ("✓", 800, check),
    "cross": ("✕", 750, cross),
}


def box(pen):
    polygon(pen, [(60, 0), (60, 700), (440, 700), (440, 0)])


def main():
    glyphs, metrics = {}, {}
    for name, width, draw in [(".notdef", 500, box)] + [(n, w, d) for n, (_, w, d) in SHAPES.items()]:
        pen = TTGlyphPen(None)
        draw(pen)
        glyphs[name] = pen.glyph()
        metrics[name] = width
    fb = FontBuilder(1000, isTTF=True)
    fb.setupGlyphOrder(list(glyphs))
    fb.setupCharacterMap({ord(c): n for n, (c, _, _) in SHAPES.items()})
    fb.setupGlyf(glyphs)
    fb.setupHorizontalMetrics({n: (w, fb.font["glyf"][n].xMin) for n, w in metrics.items()})
    # No taller than the built-in font, so a line with a symbol keeps its height.
    fb.setupHorizontalHeader(ascent=800, descent=-200)
    fb.setupNameTable({"familyName": "WM Chroma Symbols", "styleName": "Regular"})
    fb.setupOS2(sTypoAscender=800, sTypoDescender=-200, usWinAscent=800, usWinDescent=200)
    fb.setupPost()
    fb.updateHead(created=DATE, modified=DATE)
    fb.font.recalcTimestamp = False
    OUT.parent.mkdir(parents=True, exist_ok=True)
    fb.save(OUT)
    print(f"{OUT.name}: {OUT.stat().st_size} bytes, {''.join(c for c, _, _ in SHAPES.values())}")


if __name__ == "__main__":
    main()

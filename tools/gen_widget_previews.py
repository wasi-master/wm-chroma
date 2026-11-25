#!/usr/bin/env python3
"""Draws the widget picker's preview images for launchers that ignore android:previewLayout.

Android 12 and up show res/layout/widget_*_preview.xml in the widget picker. Older launchers,
and some newer ones such as OPPO's, show android:previewImage instead. These are vector
drawables, so they stay sharp at any size, and a vector cannot hold text, so each preview's
text is drawn as Roboto glyph outlines, set at the same size and place as in the preview
layout. Keep the sample content here in step with those layouts and their strings.

Needs fontTools. The font is the variable Roboto that Android Studio's layout preview uses:

    python3 tools/gen_widget_previews.py [path/to/Roboto-Regular.ttf]
"""
import os
import sys

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "res", "drawable")
FONT = "/Applications/Android Studio.app/Contents/plugins/design-tools/resources/layoutlib/data/fonts/Roboto-Regular.ttf"

INK = "#FF1E1F22"       # title text on the light card
SOFT = "#FF5F6368"      # secondary text on the light card
LIGHT = "#FFFAFBFC"     # text on a dark colour, as inkOn() picks it
CARD = "#FFFAF7F5"      # drawable/widget_card
PILL = "#29808080"      # drawable/widget_pill


class Face:
    """One weight of Roboto, able to set a line of text as path data."""

    def __init__(self, path, weight):
        font = instantiateVariableFont(TTFont(path), {"wght": weight, "wdth": 100, "ital": 0})
        self.glyphs = font.getGlyphSet()
        self.cmap = font.getBestCmap()
        self.upm = font["head"].unitsPerEm
        self.hmtx = font["hmtx"]
        # Android's line box for Roboto: ascent and descent from hhea, as TextView lays it out.
        self.ascent = font["hhea"].ascent / self.upm
        self.descent = -font["hhea"].descent / self.upm

    def width(self, text, size):
        return sum(self.hmtx[self.cmap[ord(ch)]][0] for ch in text) * size / self.upm

    def path(self, text, size, x, baseline):
        pen = SVGPathPen(self.glyphs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
        k = size / self.upm
        for ch in text:
            name = self.cmap[ord(ch)]
            self.glyphs[name].draw(TransformPen(pen, (k, 0, 0, -k, x, baseline)))
            x += self.hmtx[name][0] * k
        return pen.getCommands()

    def line(self, size):
        return (self.ascent + self.descent) * size

    def baseline(self, top, size):
        """The baseline of a line of text whose box starts at [top]."""
        return top + self.ascent * size


def rrect(x, y, w, h, r, bottom=True):
    """A rounded rectangle; bottom=False keeps the lower corners square."""
    rb = r if bottom else 0
    p = f"M{x + r:g},{y:g}H{x + w - r:g}A{r:g},{r:g} 0,0 1,{x + w:g},{y + r:g}"
    p += f"V{y + h - rb:g}" + (f"A{rb:g},{rb:g} 0,0 1,{x + w - rb:g},{y + h:g}" if rb else "")
    p += f"H{x + rb:g}" + (f"A{rb:g},{rb:g} 0,0 1,{x:g},{y + h - rb:g}" if rb else "")
    p += f"V{y + r:g}A{r:g},{r:g} 0,0 1,{x + r:g},{y:g}Z"
    return p


def vector(name, w, h, what, parts):
    # A part is (colour, path data), or ("<", raw xml) for a group.
    body = "\n".join(d if c == "<" else f'    <path android:fillColor="{c}" android:pathData="{d}" />' for c, d in parts)
    with open(os.path.join(OUT, f"{name}.xml"), "w") as f:
        f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!--
  Picker preview of {what} for launchers that show android:previewImage, made by
  tools/gen_widget_previews.py from the same content as layout/{name.replace("_image", "")}.xml.
  The text is Roboto glyph outlines. Don't edit by hand: change the script and run it again.
-->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{w}dp"
    android:height="{h}dp"
    android:viewportWidth="{w}"
    android:viewportHeight="{h}">
{body}
</vector>
''')


def bands(colours, w, h):
    """Equal bands across the top [h] of a [w]-wide card with 24dp corners."""
    each = w / len(colours)
    clip = rrect(0, 0, w, h, 24, bottom=False)
    rects = "\n".join(
        f'        <path android:fillColor="{c}" android:pathData="M{i * each:g},0H{min(w, (i + 1) * each + 0.5):g}V{h:g}H{i * each:g}Z" />'
        for i, c in enumerate(colours)
    )
    return ("<", f'    <group>\n        <clip-path android:pathData="{clip}" />\n{rects}\n    </group>')


def main():
    font = sys.argv[1] if len(sys.argv) > 1 else FONT
    regular, bold = Face(font, 400), Face(font, 700)

    # Last colour, 110 x 110 (layout/widget_last_preview.xml). Bottom-aligned column, padding 14:
    # hex 20sp bold, name 13sp, then 6dp and a 32dp Copy pill with 12dp side padding.
    pill_top, pill_h = 110 - 14 - 32, 32
    name_top = pill_top - 6 - regular.line(13)
    hex_top = name_top - bold.line(20)
    copy_w = regular.width("Copy", 13) + 24
    vector("widget_last_preview_image", 110, 110, "Last colour", [
        ("#FF4169E1", rrect(0, 0, 110, 110, 24)),
        (LIGHT, bold.path("#4169e1", 20, 14, bold.baseline(hex_top, 20))),
        (LIGHT, regular.path("Royal Blue", 13, 14, regular.baseline(name_top, 13))),
        (PILL, rrect(14, pill_top, copy_w, pill_h, 16)),
        (LIGHT, regular.path("Copy", 13, 26, regular.baseline(pill_top + (pill_h - regular.line(13)) / 2, 13))),
    ])

    # Palette and Today's palette, 250 x 110: bands over a title row of 8 + 14sp line + 8.
    title_h = 8 + regular.line(14) + 8
    for name, what, colours, title in [
        ("widget_palette_preview_image", "Palette", ["#FF1D3557", "#FF457B9D", "#FFA8DADC", "#FFF1FAEE", "#FFE63946"], "Harbour"),
        ("widget_today_preview_image", "Today's palette", ["#FFE4572E", "#FFF3A712", "#FFA8C686", "#FF669BBC", "#FF29335C"], "Today's palette"),
    ]:
        vector(name, 250, 110, what, [
            (CARD, rrect(0, 0, 250, 110, 24)),
            bands(colours, 250, 110 - title_h),
            (INK, regular.path(title, 14, 14, regular.baseline(110 - title_h + 8, 14))),
        ])

    # Palette generator, 250 x 110: bands over a 44dp row of the rule's name and a 36dp shuffle button.
    row_top = 110 - 44
    btn = 36
    bx, by = 250 - 6 - btn, row_top + (44 - btn) / 2
    k = (btn - 16) / 24  # the 24dp icon inside 8dp padding
    shuffle = "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5L20,4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20L20,20v-5.5l-2.04,2.04 -3.13,-3.13z"
    vector("widget_generate_preview_image", 250, 110, "Palette generator", [
        (CARD, rrect(0, 0, 250, 110, 24)),
        bands(["#FF2A6F97", "#FFF4A259", "#FFBC4B51", "#FF8CB369", "#FFF4E285"], 250, row_top),
        (INK, regular.path("Triadic", 14, 14, regular.baseline(row_top + (44 - regular.line(14)) / 2, 14))),
        (PILL, rrect(bx, by, btn, btn, 16)),
        ("<", f'    <group android:translateX="{bx + 8:g}" android:translateY="{by + 8:g}" android:scaleX="{k:g}" android:scaleY="{k:g}">\n'
              f'        <path android:fillColor="{INK}" android:pathData="{shuffle}" />\n    </group>'),
    ])

    # Odd one out, 180 x 180 with 12dp padding: a header line, 6dp, then a 4 by 4 grid of
    # squares with 2dp margins, one of them a shade off.
    pad, n, odd = 12, 4, 6
    head_top = pad
    grid_top = head_top + regular.line(14) + 6
    cw = (180 - 2 * pad) / n
    ch = (180 - pad - grid_top) / n
    best = "Best 9"
    parts = [
        (CARD, rrect(0, 0, 180, 180, 24)),
        (INK, bold.path("Level 4", 14, pad + 2, bold.baseline(head_top, 14))),
        (SOFT, regular.path(best, 14, 180 - pad - 2 - regular.width(best, 14), regular.baseline(head_top, 14))),
    ]
    for i in range(n * n):
        x, y = pad + (i % n) * cw + 2, grid_top + (i // n) * ch + 2
        parts.append(("#FF6A9B89" if i == odd else "#FF5B8E7D", rrect(round(x, 2), round(y, 2), round(cw - 4, 2), round(ch - 4, 2), 6)))
    vector("widget_odd_preview_image", 180, 180, "Odd one out", parts)


if __name__ == "__main__":
    main()

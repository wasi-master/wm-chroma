#!/bin/sh
# Writes Latin-only subsets of the WM Suite theme's fonts to app/src/main/res/font, where they
# override the suite's copies of the same names. Chroma's text is English, so the Greek, Cyrillic
# and Vietnamese glyphs only cost space; a name typed in another script still draws, in the system
# font. The one Greek letter kept is the Δ of ΔE. Rerun when the suite's fonts change. Needs
# fontTools (pip install fonttools).
set -e
cd "$(dirname "$0")/.."
src=vendor/wm-suite/theme/src/main/res/font
out=app/src/main/res/font
mkdir -p "$out"
for f in "$src"/*.ttf; do
    pyftsubset "$f" --output-file="$out/$(basename "$f")" \
        --layout-features='*' --no-hinting --name-IDs='*' --notdef-outline \
        --unicodes='U+0000-024F,U+0259,U+02B0-02FF,U+0300-036F,U+0394,U+2000-206F,U+2070-209F,U+20A0-20CF,U+2100-214F,U+2150-218F,U+2190-21FF,U+2200-22FF,U+2300-23FF,U+25A0-25FF,U+2600-26FF,U+2700-27BF,U+FEFF,U+FFFD'
done

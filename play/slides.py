"""Store art for WM Chroma, in the style of WM Pass's play/slides.py and WM Keyboard's pipeline.

Each slide is a headline, a line under it, a row of feature chips and a framed screen from
app/build/play-shots/, which PlayShots.kt draws:

    ./gradlew :app:testDebugUnitTest --tests 'com.wasimaster.wmchroma.PlayShots'
    python3 play/slides.py

The look comes from the icon: its dark ink ground, and its three lights, red, green and blue,
as soft glows behind the phone. The accented words run through the hue wheel in OKLCH, at one
lightness, the way the app builds every ramp.

Play and F-Droid get separate sets, because Play takes at most eight phone screenshots and
F-Droid takes as many as it is given:

    fastlane/play/metadata/android/en-US/images/   Play: 8 phone, 6 + 6 tablet, feature graphic, icon
    fastlane/metadata/android/en-US/images/        F-Droid: 16 phone, 8 + 8 tablet, feature graphic, icon

Phone slides are 1200x2400 (1:2, the tallest shape Play takes). Tablet slides lie on their
side, words on the left and the tablet on the right, at 1920x1080 for the 7-inch set and
2560x1440 for the 10-inch one. Also written: .github/media/ (README banner, social preview and
the README's row of shots).

    python3 play/slides.py            # everything
    python3 play/slides.py phones     # only the phone sets
    python3 play/slides.py tablets    # only the tablet sets
    python3 play/slides.py art        # only the feature graphics, icons and .github/media
"""

from __future__ import annotations

import math
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
SHOTS = ROOT / "app/build/play-shots"
FONTS = ROOT / "vendor/wm-suite/theme/src/main/res/font"
ICON = ROOT / "app/src/main/ic_launcher-playstore.png"
PLAY = ROOT / "fastlane/play/metadata/android/en-US/images"
FDROID = ROOT / "fastlane/metadata/android/en-US/images"
MEDIA = ROOT / ".github/media"

SS = 2  # drawn at twice the size, then scaled down, so edges stay clean
W, H = 1200, 2400


# ---- colour, in OKLCH like the app ----

def oklch(l: float, c: float, h: float) -> tuple[int, int, int]:
    a, b = c * math.cos(math.radians(h)), c * math.sin(math.radians(h))
    l_ = l + 0.3963377774 * a + 0.2158037573 * b
    m_ = l - 0.1055613458 * a - 0.0638541728 * b
    s_ = l - 0.0894841775 * a - 1.2914855480 * b
    lc, mc, sc = l_ ** 3, m_ ** 3, s_ ** 3
    lin = (4.0767416621 * lc - 3.3077115913 * mc + 0.2309699292 * sc,
           -1.2684380046 * lc + 2.6097574011 * mc - 0.3413193965 * sc,
           -0.0041960863 * lc - 0.7034186147 * mc + 1.7076147010 * sc)

    def enc(x):
        x = min(1.0, max(0.0, x))
        return round((12.92 * x if x <= 0.0031308 else 1.055 * x ** (1 / 2.4) - 0.055) * 255)

    return tuple(enc(x) for x in lin)


GROUND = oklch(0.17, 0.018, 300)      # the icon's lower ink, #110E16
GROUND_TOP = oklch(0.22, 0.022, 300)
RED = oklch(0.64, 0.22, 27.0)          # the icon's three lights
GREEN = oklch(0.80, 0.22, 146.0)
BLUE = oklch(0.54, 0.25, 264.0)
AMBER = oklch(0.84, 0.16, 80.0)
CYAN = oklch(0.82, 0.13, 200.0)
WHITE = (255, 255, 255)
BODY = oklch(0.80, 0.02, 290)
CHIP_TEXT = oklch(0.92, 0.01, 290)
FOOTER = "No ads. No account. No internet permission."

# The accent runs from red through yellow and green to blue, as the hue slider does.
SWEEP = [oklch(0.80, 0.15, h) for h in (25, 60, 110, 150, 195, 240, 265)]

_fonts: dict[tuple, ImageFont.FreeTypeFont] = {}


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    key = (name, size)
    if key not in _fonts:
        _fonts[key] = ImageFont.truetype(str(FONTS / f"{name}.ttf"), size * SS)
    return _fonts[key]


def width(s: str, f) -> int:
    d = ImageDraw.Draw(Image.new("RGB", (8, 8)))
    b = d.textbbox((0, 0), s, font=f)
    return (b[2] - b[0]) // SS


def soft(im, radius):
    """A wide Gaussian blur, done at an eighth of the size: the same look in a fraction of the time."""
    f = 8 if radius >= 32 else 1
    if f == 1:
        return im.filter(ImageFilter.GaussianBlur(radius))
    small = im.resize((max(1, im.width // f), max(1, im.height // f)), Image.BILINEAR)
    return small.filter(ImageFilter.GaussianBlur(radius / f)).resize(im.size, Image.BILINEAR)


# ---- drawing ----

def ground(size):
    """The ink ground, a shade lighter at the top, as on the icon."""
    w, h = size
    g = Image.new("RGB", (1, 256))
    for y in range(256):
        t = y / 255
        g.putpixel((0, y), tuple(int(GROUND_TOP[i] + (GROUND[i] - GROUND_TOP[i]) * t) for i in range(3)))
    return g.resize((w, h))


def blob(img, cx, cy, r, color, alpha=80, blur=220):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).ellipse([(cx - r) * SS, (cy - r) * SS, (cx + r) * SS, (cy + r) * SS], fill=color + (alpha,))
    layer = soft(layer, blur * SS)
    img.paste(Image.alpha_composite(img.convert("RGBA"), layer).convert("RGB"))


def vignette(img, strength=110):
    w, h = img.size
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).ellipse([-w * 0.25, -h * 0.18, w * 1.25, h * 1.12], fill=strength)
    mask = soft(mask, min(w, h) // 6)
    img.paste(Image.composite(img, Image.new("RGB", (w, h)), mask.point(lambda p: 255 - (strength - p))))


def grain(img, opacity=6):
    w, h = img.size
    noise = Image.effect_noise((w // 2, h // 2), 22).resize((w, h))
    img.paste(Image.blend(img, Image.merge("RGB", (noise, noise, noise)), opacity / 255))


def sweep(width_px: int, stops=SWEEP) -> Image.Image:
    g = Image.new("RGB", (max(width_px, 2), 1))
    n = len(stops) - 1
    for x in range(g.width):
        t = x / (g.width - 1) * n
        i = min(int(t), n - 1)
        f = t - i
        g.putpixel((x, 0), tuple(int(stops[i][k] + (stops[i + 1][k] - stops[i][k]) * f) for k in range(3)))
    return g


def text(img, xy, s, f, fill=WHITE, anchor="la"):
    ImageDraw.Draw(img).text((xy[0] * SS, xy[1] * SS), s, font=f, fill=fill, anchor=anchor)


def sweep_text(img, xy, s, f, glow=6, anchor="la"):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).text((xy[0] * SS, xy[1] * SS), s, font=f, fill=255, anchor=anchor)
    box = mask.getbbox()
    if not box:
        return
    grad = Image.new("RGB", img.size)
    grad.paste(sweep(box[2] - box[0]).resize((box[2] - box[0], img.size[1])), (box[0], 0))
    if glow:
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        layer.paste(grad.convert("RGBA"), (0, 0), mask.filter(ImageFilter.GaussianBlur(glow * SS)))
        layer.putalpha(layer.getchannel("A").point(lambda p: p * 0.6))
        img.paste(Image.alpha_composite(img.convert("RGBA"), layer).convert("RGB"))
    img.paste(grad, (0, 0), mask)


def headline(img, x, y, parts, f, centre=False):
    """One line; parts is a list of (text, accented). x is the centre when centre is set."""
    if centre:
        x = x - sum(width(s, f) for s, _ in parts) // 2
    for s, accent in parts:
        if accent:
            sweep_text(img, (x, y), s, f)
        else:
            text(img, (x, y), s, f)
        x += width(s, f)


def icon(size: int) -> Image.Image:
    """The launcher icon, as a rounded square."""
    im = Image.open(ICON).convert("RGBA").resize((size * SS, size * SS), Image.LANCZOS)
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.width - 1, im.height - 1], int(im.width * 0.23), fill=255)
    im.putalpha(Image.composite(im.getchannel("A"), Image.new("L", im.size, 0), mask))
    return im


def brand_row(img, y=92, size=60, cx=W // 2):
    logo = icon(size)
    f = font("inter_semibold", 34)
    total = size + 20 + width("WM Chroma", f)
    x0 = cx - total // 2
    img.paste(logo, (x0 * SS, y * SS), logo)
    text(img, (x0 + size + 20, y + size // 2), "WM Chroma", f, fill=CHIP_TEXT, anchor="lm")


def chips(img, x, y, labels, size=29, room=None, centre=False):
    """A row of chips; wraps onto a new row past room. Returns the bottom edge."""
    f = font("inter_medium", size)
    pad_x, pad_y, gap, dot_w = int(size * 0.9), int(size * 0.52), int(size * 0.55), int(size * 0.62)
    h = int(size * 1.17) + pad_y * 2
    d = ImageDraw.Draw(img, "RGBA")
    widths = [width(s, f) + pad_x * 2 + (dot_w if a else 0) for s, a in labels]
    rows, row, used = [], [], 0
    for item, w in zip(labels, widths):
        if row and room and used + gap + w > room:
            rows.append(row)
            row, used = [], 0
        row.append((item, w))
        used += (gap if len(row) > 1 else 0) + w
    rows.append(row)
    for row in rows:
        total = sum(w for _, w in row) + gap * (len(row) - 1)
        cx = x - total // 2 if centre else x
        for (s, accent), w in row:
            outline = accent + (130,) if accent else (255, 255, 255, 30)
            d.rounded_rectangle([cx * SS, y * SS, (cx + w) * SS, (y + h) * SS], (h // 2) * SS,
                                fill=(255, 255, 255, 14), outline=outline, width=SS)
            tx = cx + pad_x
            if accent:
                mid = y + h / 2
                r = size * 0.16
                d.ellipse([(tx - 1) * SS, (mid - r) * SS, (tx - 1 + 2 * r) * SS, (mid + r) * SS], fill=accent + (255,))
                tx += dot_w
            d.text((tx * SS, (y + h / 2) * SS), s, font=f, fill=accent or CHIP_TEXT, anchor="lm")
            cx += w + gap
        y += h + gap
    return y - gap


def device(img, shot, x, y, w, bezel, radius, glow_split="vertical"):
    """The screen in a slim dark bezel, with the icon's red, green and blue as light behind it."""
    h = int(w * shot.height / shot.width)
    ob = (x - bezel, y - bezel, x + w + bezel, y + h + bezel)

    glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    if glow_split == "vertical":
        third = (ob[3] - ob[1]) / 3
        for i, c in enumerate((RED, GREEN, BLUE)):
            gd.rounded_rectangle([ob[0] * SS, (ob[1] + i * third) * SS, ob[2] * SS, (ob[1] + (i + 1) * third) * SS],
                                 (radius + bezel) * SS, fill=c + (52,))
    else:
        third = (ob[2] - ob[0]) / 3
        for i, c in enumerate((RED, GREEN, BLUE)):
            gd.rounded_rectangle([(ob[0] + i * third) * SS, ob[1] * SS, (ob[0] + (i + 1) * third) * SS, ob[3] * SS],
                                 (radius + bezel) * SS, fill=c + (48,))
    glow = soft(glow, 80 * SS)
    img.paste(Image.alpha_composite(img.convert("RGBA"), glow).convert("RGB"))

    shade = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(shade).rounded_rectangle([ob[0] * SS, (ob[1] + 28) * SS, ob[2] * SS, (ob[3] + 28) * SS],
                                            (radius + bezel) * SS, fill=(0, 0, 0, 180))
    shade = soft(shade, 42 * SS)
    img.paste(Image.alpha_composite(img.convert("RGBA"), shade).convert("RGB"))

    d = ImageDraw.Draw(img, "RGBA")
    d.rounded_rectangle([v * SS for v in ob], (radius + bezel) * SS, fill=(22, 20, 28, 255),
                        outline=(255, 255, 255, 30), width=SS)
    screen = shot.convert("RGB").resize((w * SS, h * SS), Image.LANCZOS)
    mask = Image.new("L", screen.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, screen.width, screen.height], radius * SS, fill=255)
    img.paste(screen, (x * SS, y * SS), mask)
    return ob


def finish(img, size, path: Path):
    vignette(img)
    grain(img)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.resize(size, Image.LANCZOS).save(path, optimize=True)


# ---- phone slides ----

LIGHTS = ((1010, 260, RED), (110, 1150, GREEN), (1060, 1950, BLUE))


def phone_slide(path, lines, sub, chip_labels, shot):
    img = ground((W * SS, H * SS))
    for cx, cy, c in LIGHTS:
        blob(img, cx, cy, 420, c, 42)
    brand_row(img)
    y = 210
    head = font("manrope_bold", 84)
    for parts in lines:
        headline(img, W // 2, y, parts, head, centre=True)
        y += 108
    text(img, (W // 2, y + 20), sub, font("inter_regular", 35), fill=BODY, anchor="ma")
    chips(img, W // 2, y + 104, chip_labels, centre=True, room=W - 120)
    ob = device(img, Image.open(SHOTS / f"{shot}.png"), (W - 860) // 2, y + 230, 860, bezel=9, radius=56)
    text(img, (W // 2, ob[3] + 78), FOOTER, font("inter_medium", 32), fill=BODY, anchor="ma")
    finish(img, (W, H), path)


# (headline lines, line under it, chips, shot). The first eight are Play's; F-Droid gets all.
PHONES = [
    ([[("Pick a colour,", False)], [("the app ", False), ("wears it", True)]],
     "Its bars and buttons take on the colour you're making.",
     [("Wheel", RED), ("Square", None), ("Spectrum", None), ("Grid", BLUE)], "pick"),
    ([[("From the ", False), ("camera,", True)], [("a photo or the screen", False)]],
     "Point, tap or drop a pin. Your wallpaper's colours too.",
     [("Camera", GREEN), ("Photo", None), ("Screen", None), ("Wallpaper", None)], "capture"),
    ([[("Pull down for", False)], [("a ", False), ("new palette", True)]],
     "Lock the colours you like. The rest change.",
     [("Shake to roll", AMBER), ("Locks", None), ("Today's palette", None)], "generate"),
    ([[("Will the text", False)], [("be ", False), ("readable?", True)]],
     "Every pair of your colours, scored as text on background.",
     [("WCAG 2", GREEN), ("APCA", None), ("Fixes keep the hue", None)], "contrast"),
    ([[("See it as ", False), ("others do", True)]],
     "Your colours through each common kind of colour blindness.",
     [("Hard to tell apart", CYAN), ("Whole app", None), ("Whole phone", None)], "vision"),
    ([[("A whole ", False), ("Material theme", True)], [("from one colour", False)]],
     "The scheme Android apps use, light and dark, with the code.",
     [("Compose", BLUE), ("XML", None), ("Flutter", None)], "theme"),
    ([[("Straight into", False)], [("your ", False), ("code", True)]],
     "CSS, Tailwind, Compose, SwiftUI, Flutter and swatch files.",
     [("Copy", AMBER), ("Save a file", None), ("Share", None)], "export"),
    ([[("Keep what ", False), ("you find", True)]],
     "Palettes, tags and a history, and a tray on every screen.",
     [("Tray", RED), ("History", None), ("Backups", None)], "library"),
    # F-Droid only from here.
    ([[("Honest about", False)], [("what ", False), ("hex can hold", True)]],
     "Past the edge, the right half shows what hex will really give.",
     [("Display P3", RED), ("oklch() keeps it whole", None)], "pick-outside"),
    ([[("A photo's ", False), ("main colours", True)]],
     "Pins land inside each colour. Drag them anywhere.",
     [("3 to 8 colours", GREEN), ("No permission needed", None)], "photo"),
    ([[("Colours that ", False), ("go together", True)]],
     "Found by turning the hue round the wheel.",
     [("Complementary", BLUE), ("Triadic", None), ("Analogous", None)], "harmony"),
    ([[("Gradients,", False)], [("as ", False), ("browsers draw them", True)]],
     "Linear, radial and conic, with the code to copy.",
     [("CSS", AMBER), ("Tailwind", None), ("Compose", None), ("SVG", None)], "gradient"),
    ([[("Mesh gradients", True)], [("you can bend", False)]],
     "Drag a point to bend the colours round it.",
     [("3 by 3", CYAN), ("4 by 4", None), ("Share as a picture", None)], "mesh"),
    ([[("Every way", False)], [("to ", False), ("write it", True)]],
     "Hex, rgb(), oklch() and more, with its name and contrast.",
     [("30,000 names", GREEN), ("Tap to copy", None)], "detail"),
    ([[("Try your colours", False)], [("on a ", False), ("real screen", True)]],
     "Judge them in use, not as squares. Hard-to-read text is marked.",
     [("Light and dark", AMBER), ("Who plays what", None)], "playground"),
    ([[("Train ", False), ("your eye", True)]],
     "Nine small games. Each keeps your best score.",
     [("Guess the hex", RED), ("Hue order", None), ("Odd one out", None)], "games"),
]


def phones():
    for out, count in ((PLAY / "phoneScreenshots", 8), (FDROID / "phoneScreenshots", len(PHONES))):
        if out.exists():
            shutil.rmtree(out)
        for i, (lines, sub, labels, shot) in enumerate(PHONES[:count], 1):
            phone_slide(out / f"{i}.png", lines, sub, labels, shot)
        print("wrote", count, "phone slides to", out.relative_to(ROOT))


# ---- tablets ----

TW, TH = 2560, 1440
TABLET_LEFT = 140
TABLET_SCREEN_W = 1500


def tablet_slide(path, size, lines, sub, chip_labels, shot):
    img = ground((TW * SS, TH * SS))
    for cx, cy, c in ((300, 200, RED), (2300, 240, GREEN), (1500, 1320, BLUE)):
        blob(img, cx, cy, 520, c, 40)
    screen = Image.open(SHOTS / f"{shot}.png")
    sx = TW - 120 - TABLET_SCREEN_W
    sh = int(TABLET_SCREEN_W * screen.height / screen.width)
    device(img, screen, sx, (TH - sh) // 2, TABLET_SCREEN_W, bezel=22, radius=34, glow_split="horizontal")

    room = sx - 22 - 80 - TABLET_LEFT
    logo_size = 64
    logo = icon(logo_size)
    img.paste(logo, (TABLET_LEFT * SS, 300 * SS), logo)
    text(img, (TABLET_LEFT + logo_size + 22, 300 + logo_size // 2), "WM Chroma", font("inter_semibold", 36),
         fill=CHIP_TEXT, anchor="lm")

    pt = 92
    while pt > 56 and max(sum(width(s, font("manrope_bold", pt)) for s, _ in parts) for parts in lines) > room:
        pt -= 2
    head = font("manrope_bold", pt)
    y = 430
    for parts in lines:
        headline(img, TABLET_LEFT, y, parts, head)
        y += int(pt * 1.26)

    body = font("inter_regular", 40)
    line = ""
    y += 26
    for word in sub.split():
        trial = f"{line} {word}".strip()
        if width(trial, body) > room and line:
            text(img, (TABLET_LEFT, y), line, body, fill=BODY)
            y += 56
            line = word
        else:
            line = trial
    text(img, (TABLET_LEFT, y), line, body, fill=BODY)
    chips(img, TABLET_LEFT, y + 96, chip_labels, size=34, room=room)
    text(img, (TABLET_LEFT, TH - 300), FOOTER, font("inter_medium", 36), fill=BODY)
    finish(img, size, path)


TABLETS = [
    ([[("Pick a colour,", False)], [("the app ", False), ("wears it", True)]],
     "The picker and every way to write the colour, side by side.",
     [("Wheel", RED), ("Square", None), ("Spectrum", None), ("Grid", BLUE)], "tab-pick"),
    ([[("A Lab full", False)], [("of ", False), ("colour tools", True)]],
     "Make, check and blend colours. Every tool explains itself.",
     [("Generator", AMBER), ("Harmonies", None), ("Scales", None), ("Games", None)], "tab-lab"),
    ([[("Will the text", False)], [("be ", False), ("readable?", True)]],
     "Every pair of your colours, scored as text on background.",
     [("WCAG 2", GREEN), ("APCA", None)], "tab-contrast"),
    ([[("A whole ", False), ("Material theme", True)]],
     "The scheme Android apps use, light and dark, with the code.",
     [("Compose", BLUE), ("XML", None), ("Flutter", None)], "tab-theme"),
    ([[("Straight into", False)], [("your ", False), ("code", True)]],
     "CSS, Tailwind, Compose, SwiftUI, Flutter and swatch files.",
     [("Copy", AMBER), ("Save a file", None)], "tab-export"),
    ([[("Keep what ", False), ("you find", True)]],
     "Palettes, tags and a history, and a tray on every screen.",
     [("Tray", RED), ("History", None), ("Backups", None)], "tab-library"),
    # F-Droid only from here.
    ([[("Colours that ", False), ("go together", True)]],
     "Found by turning the hue round the wheel.",
     [("Complementary", BLUE), ("Triadic", None)], "tab-harmony"),
    ([[("Gradients,", False)], [("as ", False), ("browsers draw them", True)]],
     "Linear, radial and conic, with the code to copy.",
     [("CSS", AMBER), ("Tailwind", None), ("SVG", None)], "tab-gradient"),
]

TABLET_SETS = [("sevenInchScreenshots", (1920, 1080)), ("tenInchScreenshots", (2560, 1440))]


def tablets():
    for root, count in ((PLAY, 6), (FDROID, len(TABLETS))):
        for folder, size in TABLET_SETS:
            out = root / folder
            if out.exists():
                shutil.rmtree(out)
            for i, (lines, sub, labels, shot) in enumerate(TABLETS[:count], 1):
                tablet_slide(out / f"{i}.png", size, lines, sub, labels, shot)
            print("wrote", count, "tablet slides to", out.relative_to(ROOT))


# ---- feature graphic, icon, README banner and social preview ----

STRIP = ["#c96b4a", "#e3c9a0", "#7a8b4f", "#2f5d50", "#5b5f8f", "#22252b"]


def hexrgb(h: str):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def banner(size, tagline, out: Path, chip_labels=None, phone_shots=()):
    """Icon, name and tagline on the left; screens leaning in from the right when given."""
    w, h = size
    img = ground((w * SS, h * SS))
    blob(img, int(w * 0.12), int(h * 0.1), int(h * 0.6), RED, 46, blur=int(h * 0.35))
    blob(img, int(w * 0.62), int(h * 0.95), int(h * 0.6), GREEN, 34, blur=int(h * 0.35))
    blob(img, int(w * 0.95), int(h * 0.2), int(h * 0.6), BLUE, 52, blur=int(h * 0.35))

    if phone_shots:
        pw = int(h * 0.62)
        for i, name in enumerate(phone_shots):
            shot = Image.open(SHOTS / f"{name}.png").convert("RGB")
            ph = int(pw * shot.height / shot.width)
            card = Image.new("RGBA", ((pw + 16) * SS, (ph + 16) * SS), (0, 0, 0, 0))
            cd = ImageDraw.Draw(card)
            cd.rounded_rectangle([0, 0, card.width - 1, card.height - 1], 30 * SS, fill=(22, 20, 28, 255),
                                 outline=(255, 255, 255, 40), width=SS)
            s = shot.resize((pw * SS, ph * SS), Image.LANCZOS)
            m = Image.new("L", s.size, 0)
            ImageDraw.Draw(m).rounded_rectangle([0, 0, s.width, s.height], 24 * SS, fill=255)
            card.paste(s, (8 * SS, 8 * SS), m)
            card = card.rotate(-8 + i * 6, resample=Image.BICUBIC, expand=True)
            cx = int(w * (0.70 + i * 0.17))
            cy = int(h * (0.22 + i * 0.1))
            shade = Image.new("RGBA", img.size, (0, 0, 0, 0))
            shade.paste((0, 0, 0, 170), (cx * SS, (cy + 20) * SS), card.getchannel("A").point(lambda p: p * 0.7))
            shade = soft(shade, 26 * SS)
            img.paste(Image.alpha_composite(img.convert("RGBA"), shade).convert("RGB"))
            img.paste(card, (cx * SS, cy * SS), card)

    left = int(w * 0.075)
    isz = int(h * 0.2)
    logo = icon(isz)
    top = int(h * 0.17)
    img.paste(logo, (left * SS, top * SS), logo)
    name = font("manrope_bold", int(h * 0.17))
    y = top + isz + int(h * 0.06)
    text(img, (left, y), "WM ", name)
    sweep_text(img, (left + width("WM ", name), y), "Chroma", name, glow=8)
    y += int(h * 0.23)
    text(img, (left, y), tagline, font("inter_medium", int(h * 0.06)), fill=BODY)
    y += int(h * 0.12)
    if chip_labels:
        chips(img, left, y, chip_labels, size=int(h * 0.036))
    # The tray, as a strip of swatches along the bottom edge.
    d = ImageDraw.Draw(img)
    sw = w / len(STRIP)
    for i, c in enumerate(STRIP):
        d.rectangle([int(i * sw) * SS, (h - int(h * 0.018)) * SS, int((i + 1) * sw) * SS, h * SS], fill=hexrgb(c))
    finish(img, size, out)


def art():
    tag = "Pick, build and check colours."
    for root in (PLAY, FDROID):
        banner((1024, 500), tag, root / "featureGraphic.png",
               chip_labels=[("Camera and screen", RED), ("No internet", GREEN), ("Open source", BLUE)],
               phone_shots=("pick", "generate"))
        Image.open(ICON).convert("RGBA").save(root / "icon.png", optimize=True)
        print("wrote feature graphic and icon to", root.relative_to(ROOT))
    MEDIA.mkdir(parents=True, exist_ok=True)
    banner((1600, 640), tag, MEDIA / "banner.png",
           chip_labels=[("Camera and screen", RED), ("No internet permission", GREEN), ("Open source", BLUE)],
           phone_shots=("pick", "generate"))
    banner((1280, 640), tag, MEDIA / "social_preview.png",
           chip_labels=[("Camera and screen", RED), ("No internet", GREEN), ("Open source", BLUE)],
           phone_shots=("pick", "generate"))
    shots = MEDIA / "shots"
    if shots.exists():
        shutil.rmtree(shots)
    shots.mkdir()
    for p in sorted((PLAY / "phoneScreenshots").glob("*.png"), key=lambda p: int(p.stem)):
        Image.open(p).resize((600, 1200), Image.LANCZOS).save(shots / p.name, optimize=True)
    print("wrote", MEDIA.relative_to(ROOT))


if __name__ == "__main__":
    want = set(sys.argv[1:]) or {"phones", "tablets", "art"}
    if "phones" in want:
        phones()
    if "tablets" in want:
        tablets()
    if "art" in want:
        art()

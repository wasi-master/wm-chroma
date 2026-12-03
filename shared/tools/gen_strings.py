#!/usr/bin/env python3
"""
Writes the phone app's text as Kotlin for the desktop and web apps, from app/src/main/res.
The result is R.string and R.plurals under the names the phone uses, with the American
spellings from values-en-rUS, so a screen copied from the phone keeps its text calls.

    python3 shared/tools/gen_strings.py          rewrite the files
    python3 shared/tools/gen_strings.py --check  fail if they are out of date

A few strings speak of the phone, its sensors or its camera; OFF_PHONE below rewords those.

Rerun after changing any string. An escape, format or plural this does not know stops it.
"""
import importlib.util
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
OUT = ROOT / "shared/src/commonMain/kotlin/com/wasimaster/wmchroma"
NOTE = "// Written by shared/tools/gen_strings.py from app/src/main/res. Do not edit.\n"
ESCAPES = {"'": "'", '"': '"', "n": "\n", "t": "\t", "\\": "\\", "@": "@", "?": "?"}
# What res/Strings.kt fills in.
KNOWN = re.compile(r"%(?:%|(?:[1-9]\$)?[sd])")


# What is different off the phone, in British spelling; the American is made from it.
OFF_PHONE = {
    "licence": "Free and open source under the MIT licence. No ads, no account, and your colours stay on this device.",
    "import_kinds": "ASE, ACO, GPL, Procreate swatches, design tokens, CSS and text. Files stay on this device.",
    "probe_help": "Click to add a pin, drag to move, hold to remove",
    "c_system": "Follow the system",
    "s_font_scale_sum": "On top of the system's own text size",
    "s_describe": "Screen readers read a colour as",
    "s_fine_drag_sum": "While you drag a slider, move up or down off the track to slow it to a half, a quarter, then a tenth",
    "s_printer_in_use": "%1$s. CMYK is written and read through it, relative colorimetric. Kept on this device only",
    "page_capture_sum": "Photos, sample size",
    "page_motion": "Motion",
    "page_motion_sum": "Animations, speed",
    "page_navigation_sum": "Tabs, the tray, guides",
    "page_about_sum": "Version, settings file",
    "daily_card_sum": "Today: %1$s. A new mood every day, the same for everyone",
    "daily_note": "Made from a mood, not rolled: these five colours are the same for everyone today. Remix them to change them in the Generator.",
    "guide_daily_what": "One palette a day, the same for everyone, each made from a mood such as Harbour, Desert or Neon. Unlike the Generator it does not roll: come back tomorrow for the next.",
    "tool_generate_sum": "A new palette at a press; lock the colours you like",
    "guide_generate_what": "Makes whole palettes for you. Each press swaps every colour you have not locked.",
    "guide_generate_1": "Press Generate.",
    "coach_gen_stripes_body": "Pull it down for a new one. Lock a colour to keep it through every roll.",
    "guide_harmony_1": "The base colour is the chip at the top. Click it to choose another, from a square, your saved colours or a photo.",
    "guide_vision_3": "See it outside this screen shows one type across the app, at full strength. A bar turns it off.",
    "coach_vision_everywhere_body": "Show one type across the whole app.",
    "coach_capture_body": "Colours from a photo, or from your screen where that is possible.",
    "coach_area_body": "Drag to choose. The sliders under it fine-tune.",
    "chooser_capture_note": "Photos open right here.",
    "tool_wall_sum": "A wallpaper from your colours, to save as a picture",
    "guide_wall_size": "Size changes the shape and resolution, for a phone, a tablet or another screen.",
    "guide_wall_4": "Save it as a picture, then set it as the wallpaper on the device it is for.",
    "coach_wall_preview_body": "Drawn at your screen's shape until you choose another under Size. Click it for a new layout.",
    "coach_wall_actions_body": "Save or share it as a picture.",
    "guide_recolour_what": "A photo in the Lab's colours, worked out in OKLab so it stays as light or dark as it was where it matters. Nothing leaves this device.",
    "guide_recolour_1": "Choose a photo.",
}


def respelled(value):
    """[value] in American spelling, by the rules the phone's values-en-rUS is made with."""
    path = ROOT / "tools/gen_en_us.py"
    spec = importlib.util.spec_from_file_location("gen_en_us", path)
    tool = importlib.util.module_from_spec(spec)
    sys.dont_write_bytecode = True
    spec.loader.exec_module(tool)
    return tool.PATTERN.sub(tool.american, value)


def reword(base, us):
    """Puts OFF_PHONE over the phone's text in both spellings."""
    left = dict(OFF_PHONE)
    for stem, (strings, _) in base.items():
        for i, (name, old) in enumerate(strings):
            if name not in left:
                continue
            new = left.pop(name)
            if sorted(KNOWN.findall(old)) != sorted(KNOWN.findall(new)):
                sys.exit(f"{name}: its arguments in OFF_PHONE are not the phone's")
            strings[i] = (name, new)
            spelled = [(n, v) for n, v in us.get(stem, ([], []))[0] if n != name]
            if respelled(new) != new:
                spelled.append((name, respelled(new)))
            us[stem] = (spelled, us.get(stem, ([], []))[1])
    if left:
        sys.exit("In OFF_PHONE but not in the phone's strings: " + ", ".join(left))


def text(element):
    """An element's text as Android reads it: space runs joined outside quotes, escapes undone."""
    if len(element):
        sys.exit(f"{element.get('name')}: markup inside a string is not supported")
    raw = element.text or ""
    out, quoted, space, i = [], False, False, 0

    def put(c):
        nonlocal space
        if space and out:
            out.append(" ")
        space = False
        out.append(c)

    while i < len(raw):
        c = raw[i]
        if c == "\\":
            e = raw[i + 1:i + 2]
            if e == "u" and re.fullmatch("[0-9a-fA-F]{4}", raw[i + 2:i + 6]):
                put(chr(int(raw[i + 2:i + 6], 16)))
                i += 6
                continue
            if e not in ESCAPES or not e:
                sys.exit(f"{element.get('name')}: unknown escape \\{e}")
            put(ESCAPES[e])
            i += 2
            continue
        if c == '"':
            quoted = not quoted
        elif c in " \t\r\n" and not quoted:
            space = True
        else:
            put(c)
        i += 1
    return "".join(out)


def check_format(name, value):
    """A string with a numbered argument is always formatted, so every % in it must be known."""
    if re.search(r"%\d+\$", value) and "%" in KNOWN.sub("", value):
        sys.exit(f"{name}: unknown format in {value!r}")


def literal(s):
    out = []
    for c in s:
        if c in '\\"$':
            out.append("\\" + c)
        elif c == "\n":
            out.append("\\n")
        elif c == "\t":
            out.append("\\t")
        elif ord(c) < 32 or c in " ​  ﻿":
            out.append(f"\\u{ord(c):04x}")
        else:
            out.append(c)
    return '"' + "".join(out) + '"'


def read(folder):
    """{file stem: ([(name, text)], [(name, one, other)])}"""
    files = {}
    for path in sorted((RES / folder).glob("*.xml")):
        strings, plurals = [], []
        for e in ET.parse(path).getroot():
            name = (e.get("name") or "").replace(".", "_")
            if e.tag == "string":
                value = text(e)
                check_format(name, value)
                strings.append((name, value))
            elif e.tag == "plurals":
                forms = {i.get("quantity"): text(i) for i in e}
                if set(forms) != {"one", "other"}:
                    sys.exit(f"{name}: plural forms {sorted(forms)}, expected one and other")
                for value in forms.values():
                    check_format(name, value)
                plurals.append((name, forms["one"], forms["other"]))
            elif e.tag == "string-array":
                sys.exit(f"{name}: string-array is not supported")
        if strings or plurals:
            files[path.stem] = (strings, plurals)
    return files


def camel(stem):
    return "".join(w.capitalize() for w in stem.split("_"))


def generate():
    base, us = read("values"), read("values-en-rUS")
    reword(base, us)
    string_id, plural_id = {}, {}
    for strings, plurals in base.values():
        for name, _ in strings:
            if name in string_id:
                sys.exit(f"{name}: defined twice")
            string_id[name] = len(string_id)
        for name, _, _ in plurals:
            if name in plural_id:
                sys.exit(f"{name}: defined twice")
            plural_id[name] = len(plural_id)

    r = [NOTE, "package com.wasimaster.wmchroma\n\n", "/** The phone's text by the phone's names. See res/Strings.kt. */\n", "object R {\n", "    object string {\n"]
    r += [f"        const val `{n}` = {i}\n" if n in KEYWORDS else f"        const val {n} = {i}\n" for n, i in string_id.items()]
    r += ["    }\n\n", "    object plurals {\n"]
    r += [f"        const val {n} = {i}\n" for n, i in plural_id.items()]
    r += ["    }\n", "}\n"]

    # One function a file: a single one for them all would pass the JVM's 64 KB for a method.
    t = [NOTE, "package com.wasimaster.wmchroma.res\n\n"]
    for stem, (strings, _) in base.items():
        if strings:
            t.append(f"private fun text{camel(stem)}() = arrayOf(\n")
            t += [f"    {literal(v)},\n" for _, v in strings]
            t.append(")\n\n")
    for stem, (strings, _) in us.items():
        if strings:
            t.append(f"private fun us{camel(stem)}(to: Array<String>) {{\n")
            for n, v in strings:
                if n not in string_id:
                    sys.exit(f"{n}: in values-en-rUS only")
                t.append(f"    to[{string_id[n]}] = {literal(v)}\n")
            t.append("}\n\n")
    t.append("/** Every string, at its number in R.string. */\n")
    t.append("internal fun britishText(): Array<String> = arrayOf(\n")
    t += [f"    *text{camel(s)}(),\n" for s, (strings, _) in base.items() if strings]
    t.append(")\n\n")
    t.append("/** The same, with the American spellings put over them. */\n")
    t.append("internal fun americanText(): Array<String> = britishText().also {\n")
    t += [f"    us{camel(s)}(it)\n" for s, (strings, _) in us.items() if strings]
    t.append("}\n\n")

    us_plurals = {n: (one, other) for _, plurals in us.values() for n, one, other in plurals}
    for n in us_plurals:
        if n not in plural_id:
            sys.exit(f"{n}: in values-en-rUS only")
    both = [p for _, plurals in base.values() for p in plurals]
    t.append("/** Every plural, at its number in R.plurals: its text for one, then for any other number. */\n")
    t.append("internal fun britishPlurals(): Array<Pair<String, String>> = arrayOf(\n")
    t += [f"    {literal(one)} to {literal(other)},\n" for _, one, other in both]
    t.append(")\n\n")
    t.append("internal fun americanPlurals(): Array<Pair<String, String>> = arrayOf(\n")
    for n, one, other in both:
        one, other = us_plurals.get(n, (one, other))
        t.append(f"    {literal(one)} to {literal(other)},\n")
    t.append(")\n")
    counts = (len(string_id), len(plural_id), sum(len(s) for s, _ in us.values()), len(us_plurals))
    return {OUT / "R.kt": "".join(r), OUT / "res/Text.kt": "".join(t)}, counts


KEYWORDS = set("as break class continue do else false for fun if in interface is null object package return super this throw true try typealias typeof val var when while".split())

if __name__ == "__main__":
    files, (strings, plurals, us, us_plurals) = generate()
    if "--check" in sys.argv[1:]:
        stale = [str(p.relative_to(ROOT)) for p, s in files.items() if not p.exists() or p.read_text(encoding="utf-8") != s]
        if stale:
            sys.exit("Out of date, run python3 shared/tools/gen_strings.py: " + ", ".join(stale))
        print("Up to date.")
    else:
        for path, s in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(s, encoding="utf-8")
        print(f"{strings} strings and {plurals} plurals; {us} and {us_plurals} with American spellings.")

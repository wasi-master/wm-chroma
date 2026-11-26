#!/usr/bin/env python3
"""
Writes the American spelling of the app's text to values-en-rUS, from the British text in
values. Only strings that change are written, so a phone set to English (United States) reads
"color" and "gray" and every other English reads the originals.

    python3 tools/gen_en_us.py          rewrite the files
    python3 tools/gen_en_us.py --check  fail if they are out of date (CI runs this)

Rerun after changing any string. Add a word to WORDS when a new British spelling turns up.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODULES = ["app", "capture"]

# British stem -> American stem, lower case. Endings (s, ed, ful, ish) follow the stem.
WORDS = {
    "colour": "color",
    "grey": "gray",
    "centre": "center",
    "neighbour": "neighbor",
    "favour": "favor",
    "harbour": "harbor",
    "licence": "license",
}
PATTERN = re.compile(r"\b(re)?(" + "|".join(WORDS) + r")", re.IGNORECASE)
ELEMENT = re.compile(r"[ \t]*<(string|plurals|string-array)\b([^>]*)>.*?</\1>\n?", re.DOTALL)
TAG = re.compile(r"(<[^>]+>)")
HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/gen_en_us.py from ../values/{name}. Do not edit. -->\n<resources>\n'


def american(match):
    prefix, word = match.group(1) or "", match.group(2)
    out = WORDS[word.lower()]
    if word.isupper():
        out = out.upper()
    elif word[0].isupper():
        out = out[0].upper() + out[1:]
    return prefix + out


def respell(element):
    # Text only: a name="..." attribute keeps its spelling, since code refers to it.
    return "".join(part if part.startswith("<") else PATTERN.sub(american, part) for part in TAG.split(element))


def generate():
    out = {}
    for module in MODULES:
        values = ROOT / module / "src/main/res/values"
        for src in sorted(values.glob("strings*.xml")):
            changed = []
            for m in ELEMENT.finditer(src.read_text(encoding="utf-8")):
                if 'translatable="false"' in m.group(2):
                    continue
                element = m.group(0).rstrip("\n")
                us = respell(element)
                if us != element:
                    changed.append(us)
            target = values.parent / "values-en-rUS" / src.name
            out[target] = HEADER.format(name=src.name) + "\n".join(changed) + "\n</resources>\n" if changed else None
    return out


def main():
    check = "--check" in sys.argv
    stale = []
    for target, text in generate().items():
        have = target.read_text(encoding="utf-8") if target.exists() else None
        if have == text:
            continue
        stale.append(str(target.relative_to(ROOT)))
        if check:
            continue
        if text is None:
            target.unlink()
        else:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(text, encoding="utf-8")
    if check and stale:
        sys.exit("Out of date, run python3 tools/gen_en_us.py: " + ", ".join(stale))
    print(("stale: " if check else "wrote: ") + (", ".join(stale) or "nothing"))


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Writes the colour names "Make this name" asks for, from the xkcd colour survey's list (CC0).

It uses no network. Save https://xkcd.com/color/rgb.txt yourself and give its path. The file is
only ever read as text: each line must be a plain name, a tab and a six-digit hex, or the script
stops and writes nothing.

REMOVED holds the names left out, each in full. They were chosen by reading the whole list, not
by matching words, so "blood orange" (a fruit) stays while "blood" goes. SHA256 is the file that
was read. If xkcd ever changes the list the script stops: read the new one through, change
REMOVED if it needs it, and only then change SHA256.

Names keep the survey's own spellings ("lavendar", "liliac").

    python3 -I tools/gen_xkcd_names.py path/to/rgb.txt
"""
import hashlib
import os
import re
import sys

SOURCE = "https://xkcd.com/color/rgb.txt"
LICENCE = "# License: https://creativecommons.org/publicdomain/zero/1.0/"
SHA256 = "450cca88fa6fa9a1e79c969969e05e6900b41a94f0a3a5f134e3d0b79077f890"
LINE = re.compile(r"([a-z][a-z0-9/' ]{0,39})\t#([0-9a-f]{6})\t?")
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "xkcdnames.txt")

REMOVED = {
    # Crude words.
    "baby shit brown", "baby shit green", "piss yellow", "shit", "shit brown", "shit green",
    # Bodily: waste, sickness, blood and injury.
    "baby poo", "baby poop", "baby poop green", "baby puke green", "barf green", "bile", "blood",
    "blood red", "booger", "booger green", "bruise", "diarrhea", "dried blood", "poo", "poo brown",
    "poop", "poop brown", "poop green", "puke", "puke brown", "puke green", "puke yellow",
    "sick green", "sickly green", "sickly yellow", "snot", "snot green", "vomit", "vomit green",
    "vomit yellow",
    # Named for the earth pigment, but read by many as a slur for a people.
    "indian red",
}


def read(data):
    """The list as (name, hex) rows, in the survey's order."""
    if hashlib.sha256(data).hexdigest() != SHA256:
        raise SystemExit("this is not the list that was read through: see the notes at the top of this script")
    lines = data.decode("ascii").splitlines()
    if not lines or lines[0].strip() != LICENCE:
        raise SystemExit("the first line is not the CC0 licence line")
    rows = []
    for n, line in enumerate(lines[1:], 2):
        m = LINE.fullmatch(line)
        if not m:
            raise SystemExit(f"line {n} is not a name, a tab and a hex value")
        rows.append((m.group(1), m.group(2)))
    names = [name for name, _ in rows]
    if len(set(names)) != len(names):
        raise SystemExit("a name is on the list twice")
    missing = REMOVED - set(names)
    if missing:
        raise SystemExit(f"names to remove that are not on the list: {sorted(missing)}")
    return rows


def main():
    if len(sys.argv) != 2:
        raise SystemExit("usage: python3 -I tools/gen_xkcd_names.py path/to/rgb.txt")
    with open(sys.argv[1], "rb") as f:
        rows = read(f.read(1_000_000))
    kept = sorted(r for r in rows if r[0] not in REMOVED)
    out = [
        f"# Colour names and their typical sRGB values from the xkcd colour survey: {SOURCE}",
        "# Licence: CC0 1.0, https://creativecommons.org/publicdomain/zero/1.0/",
        f"# {len(rows) - len(kept)} crude, offensive or bodily names removed. Made by tools/gen_xkcd_names.py.",
    ]
    out += [f"{name}\t{value}" for name, value in kept]
    with open(OUT, "w", encoding="ascii", newline="\n") as f:
        f.write("\n".join(out) + "\n")
    print(f"{len(rows)} names read, {len(rows) - len(kept)} removed, {len(kept)} kept; {os.path.getsize(OUT)} bytes")


if __name__ == "__main__":
    main()

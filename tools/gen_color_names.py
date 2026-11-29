#!/usr/bin/env python3
"""Packs meodai/color-names (MIT) into the binary table the app reads.

The lists are fetched once, at a pinned npm version, into tools/.cache (ignored by git); only the
packed table and the licence notice are committed.

meodai ships three lists, each inside the one before: the full list, "best of" (the names its
editors marked good) and "short" (the best-of names of 12 characters or fewer). They share one
table here. Each name carries a best-of bit, and the short list is not stored at all: the header
holds its length limit and the app keeps the best-of names that fit. The generator checks that
this rule still gives meodai's short list exactly, and fails if it ever stops doing so.

Format, all big-endian:
    "WMCN"            magic
    u16 version       3
    u32 count
    u8  short limit   a best-of name this many UTF-16 units long or shorter is on the short list
    count x varint    the colours, in Morton order (r, g, b bits interleaved, r highest): each is
                      the gap from the one before as an unsigned LEB128 varint
    ceil(count / 8)   best-of marks, one bit a name, low bit first
    UTF-8 names, one per colour, in the same order, joined by "\\n"

Why colour order: in name order the colours are noise, 3 bytes each that deflate cannot touch.
Sorted along a Morton curve the gaps are small and the colours take 40 KB instead of 94 KB; the
names lose their alphabetical neighbours, but deflate still finds the shared words, and the whole
table is about 220 KB once the APK compresses it, 8 KB less than the old name-sorted table that
held only the full list. Names that share a colour are sorted by name, so the nearest-name
lookup, which keeps the first of equals, still picks the alphabetically first.

    python3 tools/gen_color_names.py
"""
import csv
import io
import os
import struct
import urllib.request
import zlib

VERSION = "14.86.0"
LISTS = {"full": "colornames.csv", "best": "colornames.bestof.csv", "short": "colornames.short.csv"}
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "colornames.bin")
NOTICE = os.path.join(HERE, "..", "app", "src", "main", "assets", "colornames-LICENSE.txt")

LICENCE = """Colour names: meodai/color-names (npm color-name-list %s)
https://github.com/meodai/color-names

MIT License

Copyright (c) 2017 David Aerne

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
""" % VERSION


def fetch(file):
    """One list's CSV, as (name, 0xRRGGBB) rows in meodai's order."""
    base = file[: -len(".csv")]
    cache = os.path.join(HERE, ".cache", f"{base}-{VERSION}.csv")
    if not os.path.exists(cache):
        os.makedirs(os.path.dirname(cache), exist_ok=True)
        url = f"https://unpkg.com/color-name-list@{VERSION}/dist/{file}"
        req = urllib.request.Request(url, headers={"User-Agent": "gen_color_names"})
        with urllib.request.urlopen(req, timeout=60) as r:
            data = r.read()
        with open(cache, "wb") as f:
            f.write(data)
    rows = []
    with open(cache, encoding="utf-8") as f:
        for row in csv.DictReader(f):
            name = (row.get("name") or "").strip()
            hexv = (row.get("hex") or "").strip().lstrip("#")
            if name and len(hexv) == 6:
                rows.append((name, int(hexv, 16)))
    return rows


def units(name):
    """Length as Kotlin's String.length counts it."""
    return len(name.encode("utf-16-le")) // 2


def morton(rgb):
    r, g, b = rgb >> 16, (rgb >> 8) & 0xFF, rgb & 0xFF
    key = 0
    for i in range(8):
        key |= ((r >> i) & 1) << (3 * i + 2) | ((g >> i) & 1) << (3 * i + 1) | ((b >> i) & 1) << (3 * i)
    return key


def unmorton(key):
    r = g = b = 0
    for i in range(8):
        r |= ((key >> (3 * i + 2)) & 1) << i
        g |= ((key >> (3 * i + 1)) & 1) << i
        b |= ((key >> (3 * i)) & 1) << i
    return r << 16 | g << 8 | b


def varint(n):
    out = bytearray()
    while n >= 0x80:
        out.append(n & 0x7F | 0x80)
        n >>= 7
    out.append(n)
    return out


def main():
    rows = []
    seen = {}
    for name, rgb in fetch(LISTS["full"]):
        key = name.lower()
        if key in seen or "\n" in name:
            continue
        seen[key] = rgb
        rows.append((name, rgb))

    # The smaller lists must be the full one's names with the full one's colours, or one table
    # cannot hold them.
    def subset(which):
        found = set()
        for name, rgb in fetch(LISTS[which]):
            if seen.get(name.lower()) != rgb:
                raise SystemExit(f"{which}: {name!r} is not in the full list with that colour")
            found.add(name.lower())
        return found

    best = subset("best")
    short = subset("short")
    limit = max(units(n) for n, _ in rows if n.lower() in short)
    derived = {n.lower() for n, _ in rows if n.lower() in best and units(n) <= limit}
    if derived != short:
        raise SystemExit(f"the short list is no longer the best-of names of {limit} characters or fewer: "
                         f"{len(derived ^ short)} names differ, so it needs its own marks")

    rows.sort(key=lambda r: (morton(r[1]), r[0].lower()))
    out = io.BytesIO()
    out.write(b"WMCN")
    out.write(struct.pack(">HIB", 3, len(rows), limit))
    last = 0
    for _, rgb in rows:
        key = morton(rgb)
        out.write(varint(key - last))
        last = key
    marks = bytearray((len(rows) + 7) // 8)
    for i, (name, _) in enumerate(rows):
        if name.lower() in best:
            marks[i >> 3] |= 1 << (i & 7)
    out.write(marks)
    out.write("\n".join(n for n, _ in rows).encode("utf-8"))
    table = out.getvalue()

    check(table, rows, best, limit)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "wb") as f:
        f.write(table)
    with open(NOTICE, "w") as f:
        f.write(LICENCE)
    print(f"{len(rows)} names, {len(best)} best of, {len(short)} short (up to {limit}); "
          f"{len(table)} bytes, {len(zlib.compress(table, 9))} deflated")


def check(table, rows, best, limit):
    """Reads the table back the way Names.parse does and compares it with what went in."""
    assert table[:4] == b"WMCN"
    version, count, lim = struct.unpack(">HIB", table[4:11])
    assert (version, count, lim) == (3, len(rows), limit)
    at = 11
    key = 0
    colours = []
    for _ in range(count):
        gap = shift = 0
        while True:
            x = table[at]
            at += 1
            gap |= (x & 0x7F) << shift
            if x < 0x80:
                break
            shift += 7
        key += gap
        colours.append(unmorton(key))
    marks = table[at:at + (count + 7) // 8]
    at += len(marks)
    names = table[at:].decode("utf-8").split("\n")
    assert len(names) == count
    for i, (name, rgb) in enumerate(rows):
        assert names[i] == name and colours[i] == rgb, (i, name)
        assert bool(marks[i >> 3] >> (i & 7) & 1) == (name.lower() in best), name


if __name__ == "__main__":
    main()

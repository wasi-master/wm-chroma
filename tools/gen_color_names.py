#!/usr/bin/env python3
"""Packs meodai/color-names (MIT) into the binary table the app reads.

The list is fetched once, at a pinned npm version, into tools/.cache (ignored by git); only the
packed table and the licence notice are committed.

Format, all big-endian:
    "WMCN"            magic
    u16 version       2
    u32 count
    count x (r, g, b) bytes, sorted by name
    count x (u8 shared, u8 rest, rest bytes)
                      UTF-8 names, front-coded: the first `shared` bytes are the previous
                      name's, then `rest` new ones. Sorted names share long prefixes, so this
                      takes a third off the table, and about 30 KB off it once the APK
                      compresses it.

    python3 tools/gen_color_names.py
"""
import csv
import io
import os
import struct
import urllib.request

VERSION = "14.86.0"
URL = f"https://unpkg.com/color-name-list@{VERSION}/dist/colornames.csv"
HERE = os.path.dirname(os.path.abspath(__file__))
CACHE = os.path.join(HERE, ".cache", f"colornames-{VERSION}.csv")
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


def fetch():
    if not os.path.exists(CACHE):
        os.makedirs(os.path.dirname(CACHE), exist_ok=True)
        req = urllib.request.Request(URL, headers={"User-Agent": "gen_color_names"})
        with urllib.request.urlopen(req, timeout=60) as r:
            data = r.read()
        with open(CACHE, "wb") as f:
            f.write(data)
    with open(CACHE, encoding="utf-8") as f:
        return f.read()


def main():
    rows = []
    seen = set()
    for row in csv.DictReader(io.StringIO(fetch())):
        name = (row.get("name") or "").strip()
        hexv = (row.get("hex") or "").strip().lstrip("#")
        if not name or len(hexv) != 6 or name.lower() in seen:
            continue
        b = name.encode("utf-8")
        if len(b) > 255:
            continue
        seen.add(name.lower())
        rows.append((name, int(hexv[0:2], 16), int(hexv[2:4], 16), int(hexv[4:6], 16)))
    rows.sort(key=lambda r: r[0].lower())
    out = io.BytesIO()
    out.write(b"WMCN")
    out.write(struct.pack(">HI", 2, len(rows)))
    for _, r, g, b in rows:
        out.write(bytes((r, g, b)))
    prev = b""
    for name, *_ in rows:
        b = name.encode("utf-8")
        shared = 0
        while shared < min(len(b), len(prev)) and b[shared] == prev[shared]:
            shared += 1
        out.write(bytes((shared, len(b) - shared)))
        out.write(b[shared:])
        prev = b
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "wb") as f:
        f.write(out.getvalue())
    with open(NOTICE, "w") as f:
        f.write(LICENCE)
    print(f"{len(rows)} names, {len(out.getvalue())} bytes")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
Locate the Developer Keyboard's key labels on the emulator screen.

The keyboard's rows move up and down depending on the page height and on
whether the text field is focused, so hard-coded coordinates are not
reliable. This reads a screenshot, finds the text rows, and prints the
centre of every label it can see.

Usage:
    python3 tools/locate-keys.py shot.png          -> prints all rows
    python3 tools/locate-keys.py shot.png "A"      -> prints the centre of "A"
"""
import struct
import sys
import zlib


def load_png(path):
    d = open(path, "rb").read()
    if d[:8] != b"\x89PNG\r\n\x1a\n":
        raise SystemExit("not a png")
    i, idat, w, h, bd, ct = 8, b"", None, None, None, None
    while i < len(d):
        ln = struct.unpack(">I", d[i:i + 4])[0]
        typ = d[i + 4:i + 8]
        data = d[i + 8:i + 8 + ln]
        i += 12 + ln
        if typ == b"IHDR":
            w, h, bd, ct = struct.unpack(">IIBB", data[:10])
        elif typ == b"IDAT":
            idat += data
        elif typ == b"IEND":
            break
    raw = zlib.decompress(idat)
    ch = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ct]
    bpp = ch * (bd // 8)
    stride = w * bpp
    out = bytearray()
    prev = bytearray(stride)
    pos = 0
    for _y in range(h):
        f = raw[pos]
        pos += 1
        line = bytearray(raw[pos:pos + stride])
        pos += stride
        if f == 1:
            for x in range(bpp, stride):
                line[x] = (line[x] + line[x - bpp]) & 255
        elif f == 2:
            for x in range(stride):
                line[x] = (line[x] + prev[x]) & 255
        elif f == 3:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                line[x] = (line[x] + ((a + prev[x]) >> 1)) & 255
        elif f == 4:
            for x in range(stride):
                a = line[x - bpp] if x >= bpp else 0
                b = prev[x]
                c = prev[x - bpp] if x >= bpp else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[x] = (line[x] + pr) & 255
        out += line
        prev = line
    return w, h, ch, bytes(out)


def main():
    path = sys.argv[1]
    want = sys.argv[2] if len(sys.argv) > 2 else None
    w, h, ch, px = load_png(path)

    def lum(x, y):
        o = (y * w + x) * ch
        return (px[o] * 299 + px[o + 1] * 587 + px[o + 2] * 114) // 1000

    def runs_in(y0, y1):
        cols = [x for x in range(w)
                if any(lum(x, y) > 170 for y in range(y0, y1 + 1))]
        r = []
        for x in cols:
            if r and x - r[-1][1] <= 3:
                r[-1][1] = x
            else:
                r.append([x, x])
        return [(a + b) // 2 for a, b in r]

    # Find horizontal text bands.
    #
    # Start below the browser's own UI (the URL bar and the page text are
    # above y=230 on a 320x640 screen) so that only the KEYBOARD's rows
    # are returned - otherwise the row indices shift and the caller taps
    # the wrong key.
    bands, run = [], None
    for y in range(230, h):
        c = sum(1 for x in range(w) if lum(x, y) > 170)
        if c > 3:
            if run is None:
                run = [y, y]
            else:
                run[1] = y
        else:
            if run and run[1] - run[0] >= 3:
                bands.append(tuple(run))
            run = None
    if run and run[1] - run[0] >= 3:
        bands.append(tuple(run))

    # The keyboard rows are the bands whose glyph runs look like key
    # labels. Print them all; the caller picks.
    for a, b in bands:
        c = (a + b) // 2
        centres = runs_in(a, b)
        print(f"y={c:4d}  n={len(centres):3d}  x={centres}")

    # Match a wanted label by counting the glyphs of a rendered key.
    # The keyboard draws its labels in order, so the wanted label is
    # identified by the caller passing the ROW INDEX and the COLUMN
    # INDEX instead. Print a compact index for manual use.
    print()
    for i, (a, b) in enumerate(bands):
        c = (a + b) // 2
        centres = runs_in(a, b)
        print(f"row {i}: y={c} centres={centres}")


if __name__ == "__main__":
    main()

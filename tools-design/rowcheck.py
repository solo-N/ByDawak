#!/usr/bin/env python3
"""Check frame 1 of a theme: the three basket rows must be the same height and
fully drawn, with clear space above the add-medicine button.

Row cards are found by counting, for every pixel row, how many pixels across the
card area carry the card fill; a row card is a long wide run of that fill.
"""
import sys
from collections import Counter
from PIL import Image

key = sys.argv[1]
im = Image.open(f"/tmp/frames/{key}/board-1-till.png").convert("RGB")
px = im.load()
W, H = im.size
X0, X1 = 24, 696

page = px[5, 400]
cnt = Counter()
for y in range(150, 1010):
    for x in range(X0, X1, 2):
        c = px[x, y]
        if c != page:
            cnt[c] += 1
card = cnt.most_common(1)[0][0]

def wide(colour, y):
    n = 0
    for x in range(X0, X1, 2):
        if px[x, y] == colour:
            n += 1
    return n

def bands_of(colour, thresh):
    out, run = [], None
    for y in range(150, 1010):
        if wide(colour, y) > thresh:
            run = (y, y) if run is None else (run[0], y)
        elif run:
            out.append(run)
            run = None
    if run:
        out.append(run)
    return out

rows = [b for b in bands_of(card, 150) if b[1] - b[0] > 80]

print(f"{key}: frame {W}x{H}  page #%02X%02X%02X  card #%02X%02X%02X" % (page + card))
for i, b in enumerate(rows):
    print(f"  row {i+1}: {b[0]}-{b[1]}  {b[1]-b[0]+1} px")

last = rows[-1] if rows else None
if last:
    ink = None
    for y in range(last[1], last[0], -1):
        if any(sum(px[x, y]) < 520 for x in range(X0, X1, 2)):
            ink = y
            break
    print(f"  last row lowest ink row {ink}, {last[1]-ink} px above its own card bottom")
    # add-medicine button: first wide non-card, non-page band below the last row
    other = None
    for y in range(last[1] + 2, 1010):
        for colour in [px[X0 + 4, y]]:
            if colour != card and colour != page and wide(colour, y) > 150:
                other = (y, colour)
                break
        if other:
            break
    if other:
        y0 = other[0]
        y1 = y0
        while y1 < 1009 and wide(other[1], y1 + 1) > 150:
            y1 += 1
        print(f"  add button {y0}-{y1} (#%02X%02X%02X), gap below last row {y0-last[1]-1} px" % other[1])

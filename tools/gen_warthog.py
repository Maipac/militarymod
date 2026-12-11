#!/usr/bin/env python3
"""Pixel-art textures of the A-10 style ground attacker: the 16x16 item icon and the 256x256 entity texture.

The entity texture has four horizontal zones (see WarthogModel.java): camouflage (y 0-111), dark metal (112-183),
glass (184-223) and light grey (224-255). A model box takes its look from the zone its texture offset points into, so
every box must fit into its zone: this script reads the boxes from WarthogModel.java and stops if one does not.
No external libraries needed.
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_vehicles import ROOT, PAL, icon, write_png, clamp  # noqa: E402

W = H = 256
ZONES = {'CAMO': (0, 112), 'DARK': (112, 184), 'GLASS': (184, 224), 'LIGHT': (224, 256)}
MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'client', 'java', 'de', 'militarymod',
                     'client', 'WarthogModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F?'
    boxes = []
    # box(...) and pair(...) take blocks (pair is two boxes of the same size); loops over arrays are not read
    for m in re.finditer(r'(?:box|pair)\(\w+, (CAMO|DARK|GLASS|LIGHT), ' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) * 16.0 for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    for m in re.finditer(r'texOffs\(0, (CAMO|DARK|GLASS|LIGHT)\)\.addBox\(' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    assert len(boxes) >= 25, 'model boxes not found: %d' % len(boxes)
    for zone, w, h, d in boxes:
        width, height = 2 * (d + w), d + h
        lo, hi = ZONES[zone]
        assert width <= W, (zone, w, h, d, 'too wide', width)
        assert lo + height <= hi, (zone, w, h, d, 'too tall for its zone', height, hi - lo)
    print('model: %d boxes fit their texture zones' % len(boxes))


# ------------------------------------------------------------------ entity texture
# two-tone low-visibility grey with a hint of green, like the real thing
CAMO = [(98, 104, 100), (84, 90, 88), (116, 122, 118), (70, 76, 74)]


def entity_texture(seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    lo, hi = ZONES['CAMO']
    for y in range(lo, hi):
        for x in range(W):
            # big cells pick a grey, small noise breaks the edges up
            cx, cy = (x + (y // 9) * 5) // 13, y // 9
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            c = CAMO[r.randint(0, 3)] if r.random() < 0.55 else CAMO[0]
            j = random.randint(-4, 4)
            if x % 16 == 0 or y % 16 == 0:   # panel lines
                j -= 13
            if (x * 7 + y * 13) % 97 == 0:   # rivets
                j += 16
            put(x, y, (c[0] + j, c[1] + j, c[2] + j))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 44 + random.randint(-4, 4) + (8 if (x // 6 + y // 6) % 5 == 0 else 0)
            if x % 24 == 0:
                v -= 12
            put(x, y, (v, v + 2, v))
    lo, hi = ZONES['GLASS']
    for y in range(lo, hi):
        for x in range(W):
            glint = 50 if (x + y * 2) % 23 < 4 else 0
            put(x, y, (66 + glint, 112 + glint, 128 + glint))
    lo, hi = ZONES['LIGHT']
    for y in range(lo, hi):
        for x in range(W):
            v = 196 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 4))
    write_png(os.path.join(ROOT, 'entity', 'warthog.png'), W, H, px)


# ------------------------------------------------------------------ item icon (side view, nose to the left)
PAL.update({'G': (112, 118, 116, 255), 'H': (86, 92, 90, 255), 'h': (140, 146, 144, 255)})

ICON = [
    "............Gd..",
    "............Gd..",
    ".....ee..hHH.Gd.",
    "....eeeHHHHHHGGd",
    ".kGGGGGGGGGGGGGG",
    "kdGGGGGGGGGGGGd.",
    ".kddGGGGGGddkk..",
    "..kkdddddddd....",
    "...rg..gg..gr...",
    "...k.......k....",
]


def draw_icon():
    icon('warthog', ICON)


if __name__ == '__main__':
    check_model()
    entity_texture(10)
    draw_icon()
    print('ok')

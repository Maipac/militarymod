#!/usr/bin/env python3
"""Pixel-art textures of the stealth bomber and its guided nuclear bomb: the 16x16 item icons and the 512x512 entity texture.

The entity texture has four horizontal zones (see StealthBomberModel.java): coated dark grey (y 0-255), black metal
(256-383), glass (384-447) and light grey (448-511). A model box takes its look from the zone its texture offset points
into, so every box must fit into its zone: this script reads the boxes from StealthBomberModel.java and stops if one does not.
No external libraries needed.
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_vehicles import ROOT, PAL, icon, write_png, clamp  # noqa: E402

W = H = 512
ZONES = {'CAMO': (0, 256), 'DARK': (256, 384), 'GLASS': (384, 448), 'LIGHT': (448, 512)}
MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'client', 'java', 'de', 'militarymod',
                     'client', 'StealthBomberModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F?'
    boxes = []
    # box(...) and pair(...) take blocks (pair is two boxes of the same size)
    for m in re.finditer(r'(?:box|pair)\(\w+, (CAMO|DARK|GLASS|LIGHT), ' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) * 16.0 for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    assert len(boxes) >= 18, 'model boxes not found: %d' % len(boxes)
    for zone, w, h, d in boxes:
        width, height = 2 * (d + w), d + h
        lo, hi = ZONES[zone]
        assert width <= W, (zone, w, h, d, 'too wide', width)
        assert lo + height <= hi, (zone, w, h, d, 'too tall for its zone', height, hi - lo)
    print('model: %d boxes fit their texture zones' % len(boxes))


# ------------------------------------------------------------------ entity texture
def entity_texture(seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    lo, hi = ZONES['CAMO']
    for y in range(lo, hi):
        for x in range(W):
            # the radar-absorbing coat: very dark grey, big soft patches and a faint sheen
            cx, cy = x // 24, y // 24
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            base = 50 + r.randint(-5, 5)
            j = random.randint(-2, 2)
            if x % 32 == 0 or y % 32 == 0:   # panel seams
                j -= 9
            if (x * 5 + y * 11) % 131 == 0:   # fasteners
                j += 10
            put(x, y, (base + j, base + 2 + j, base + 6 + j))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 20 + random.randint(-3, 3) + (6 if (x // 8 + y // 8) % 4 == 0 else 0)
            if x % 40 == 0:
                v -= 6
            put(x, y, (v, v + 1, v + 2))
    lo, hi = ZONES['GLASS']
    for y in range(lo, hi):
        for x in range(W):
            glint = 40 if (x + y * 2) % 29 < 4 else 0
            put(x, y, (30 + glint, 40 + glint, 58 + glint))
    lo, hi = ZONES['LIGHT']
    for y in range(lo, hi):
        for x in range(W):
            v = 190 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 4))
    write_png(os.path.join(ROOT, 'entity', 'stealth_bomber.png'), W, H, px)


# ------------------------------------------------------------------ item icons
PAL.update({'G': (112, 118, 116, 255), 'a': (46, 50, 56, 255), 'u': (96, 130, 170, 255), 'T': (230, 190, 50, 255)})

# the flying wing seen from above, nose up
BOMBER = [
    ".......kk.......",
    "......kddk......",
    ".....kdueddk....",
    "....kdddddddk...",
    "...kdddgdddddk..",
    "..kdddddddddddk.",
    ".kddddddddddddgk",
    "kdddddddddddddgk",
    "kdk.kdddddk.kddk",
    ".k...kdddk...kk.",
    ".......kk.......",
]

# a finned bomb with the yellow band of a nuclear weapon, falling nose down
NUKE = [
    "......kkkk......",
    ".....kglllk.....",
    "....kglllllk....",
    "....kglllllL....",
    "....kyyyyyyk....",
    "....kykykykk....",
    "....kyyyyyyk....",
    "....kglllllL....",
    "....kglllllL....",
    ".....kgllLk.....",
    "......kggk......",
    ".....kdkkdk.....",
    "....kdk..kdk....",
    "...kdk....kdk...",
]


def draw_icons():
    icon('stealth_bomber', BOMBER)
    icon('guided_nuke', NUKE)


if __name__ == '__main__':
    check_model()
    entity_texture(21)
    draw_icons()
    print('ok')

#!/usr/bin/env python3
"""Pixel-art textures of the air superiority fighter and its two missiles: the 16x16 item icons and the 256x256 entity texture.

The entity texture has four horizontal zones (see RaptorModel.java): low-visibility grey paint (y 0-111), dark metal
(112-183), gold-tinted glass (184-223) and light grey (224-255). A model box takes its look from the zone its texture
offset points into, so every box must fit into its zone: this script reads the boxes from RaptorModel.java and stops if
one does not. No external libraries needed.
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
                     'client', 'RaptorModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F?'
    boxes = []
    # box(...) and pair(...) take blocks (pair is two boxes of the same size)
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
# the two-tone grey of a low-visibility fighter: a slightly warm and a slightly cool grey in big soft patches
GREYS = [(138, 141, 144), (124, 128, 132), (152, 155, 158), (112, 116, 120)]


def entity_texture(seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    lo, hi = ZONES['CAMO']
    for y in range(lo, hi):
        for x in range(W):
            # big, blurry cells pick one of the greys: no hard camouflage edges on a stealth jet
            cx, cy = (x + (y // 11) * 7) // 17, y // 11
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            c = GREYS[r.randint(0, 3)] if r.random() < 0.6 else GREYS[0]
            j = random.randint(-3, 3)
            if x % 24 == 0 or y % 24 == 0:   # panel seams
                j -= 11
            if (x * 5 + y * 9) % 113 == 0:   # fasteners
                j += 12
            put(x, y, (c[0] + j, c[1] + j, c[2] + j))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 36 + random.randint(-3, 3) + (7 if (x // 6 + y // 6) % 5 == 0 else 0)
            if x % 28 == 0:
                v -= 9
            put(x, y, (v, v + 1, v + 3))
    lo, hi = ZONES['GLASS']
    for y in range(lo, hi):
        for x in range(W):
            glint = 55 if (x + y * 2) % 23 < 4 else 0
            # the gold tint of the canopy
            put(x, y, (118 + glint, 96 + glint, 44 + glint // 2))
    lo, hi = ZONES['LIGHT']
    for y in range(lo, hi):
        for x in range(W):
            v = 190 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 4))
    write_png(os.path.join(ROOT, 'entity', 'raptor.png'), W, H, px)


# ------------------------------------------------------------------ item icons
PAL.update({'G': (112, 118, 124, 255), 'H': (86, 92, 100, 255), 'a': (200, 160, 70, 255), 'u': (150, 190, 210, 255)})


def centered(rows):
    return [r.center(16, '.') for r in rows]


# the fighter seen from above, nose up
RAPTOR = centered([
    "......kk......",
    ".....kLLk.....",
    ".....kllk.....",
    "....kgaagk....",
    "....kggggk....",
    "...kgggggdk...",
    "..kgggllgggk..",
    ".kgggggggggdk.",
    "kgggggggggggdk",
    "kgggggdggdgggk",
    "kdd.kgggdgk.dk",
    ".k..kdkkdk..k.",
    "....kk..kk....",
])

# AIM-120: long white missile with a dark seeker nose and small tail fins, flying up and to the right
AIM120 = centered([
    "............kk.",
    "...........kdbk",
    "..........kLddk",
    ".........kLLgk.",
    "........kLLlk..",
    ".......kLLlk...",
    "......kLLlk....",
    ".....kLLlk.....",
    "....kLLlk......",
    "..kkLLlk.......",
    ".kdkLlk........",
    "kdk.kk.........",
    "kk.............",
])

# AIM-9: shorter, with the four big fins of a heat seeker
AIM9 = centered([
    "...........kk..",
    "..........kuuk.",
    ".........kLddk.",
    "........kLLlk..",
    ".......kLLlk...",
    "......kLLlk....",
    ".....kLLlk.....",
    "..kk.kLlk......",
    ".kdkkLlk.......",
    "kdk.kkk........",
    "kk.............",
])


def draw_icons():
    icon('raptor', RAPTOR)
    icon('aim_120', AIM120)
    icon('aim_9', AIM9)


if __name__ == '__main__':
    check_model()
    entity_texture(22)
    draw_icons()
    print('ok')

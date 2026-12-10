#!/usr/bin/env python3
"""Pixel-art textures of the attack helicopter: the 16x16 item icon and the 256x256 entity texture.

The entity texture has four horizontal zones (see HelicopterModel.java): camouflage (y 0-111), dark metal (112-183),
glass (184-223) and light grey (224-255). A model box takes its look from the zone its texture offset points into, so
every box must fit into its zone: this script reads the boxes from HelicopterModel.java and stops if one does not.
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
                     'client', 'HelicopterModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F?'
    boxes = []
    for m in re.finditer(r'box\(\w+, (CAMO|DARK|GLASS|LIGHT), ' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) * 16.0 for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    for m in re.finditer(r'texOffs\(0, (CAMO|DARK|GLASS|LIGHT)\)\.addBox\(' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    assert len(boxes) >= 35, 'model boxes not found: %d' % len(boxes)
    for zone, w, h, d in boxes:
        width, height = 2 * (d + w), d + h
        lo, hi = ZONES[zone]
        assert width <= W, (zone, w, h, d, 'too wide', width)
        assert lo + height <= hi, (zone, w, h, d, 'too tall for its zone', height, hi - lo)
    print('model: %d boxes fit their texture zones' % len(boxes))


# ------------------------------------------------------------------ entity texture
CAMO = [(72, 84, 54), (58, 68, 42), (92, 102, 66), (46, 54, 34)]


def entity_texture(seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    lo, hi = ZONES['CAMO']
    for y in range(lo, hi):
        for x in range(W):
            # blotchy camouflage: big cells pick a colour, small noise breaks the edges up
            cx, cy = (x + (y // 9) * 5) // 11, y // 9
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            c = CAMO[r.randint(0, 3)] if r.random() < 0.65 else CAMO[0]
            j = random.randint(-5, 5)
            if x % 16 == 0 or y % 16 == 0:   # panel lines
                j -= 14
            put(x, y, (c[0] + j, c[1] + j, c[2] + j))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 48 + random.randint(-4, 4) + (9 if (x // 6 + y // 6) % 5 == 0 else 0)
            if x % 24 == 0:
                v -= 14
            put(x, y, (v, v + 3, v - 2))
    lo, hi = ZONES['GLASS']
    for y in range(lo, hi):
        for x in range(W):
            glint = 46 if (x + y * 2) % 23 < 4 else 0
            put(x, y, (50 + glint, 104 + glint, 136 + glint))
    lo, hi = ZONES['LIGHT']
    for y in range(lo, hi):
        for x in range(W):
            v = 198 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 6))
    write_png(os.path.join(ROOT, 'entity', 'attack_helicopter.png'), W, H, px)


# ------------------------------------------------------------------ item icon (side view, nose to the left)
def draw_icon():
    c = [['.'] * 16 for _ in range(16)]

    def rect(x0, y0, x1, y1, ch):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                c[y][x] = ch

    rect(1, 2, 14, 2, 'g')          # rotor blades
    rect(7, 2, 8, 2, 'l')
    rect(7, 3, 8, 3, 'k')           # mast
    rect(5, 4, 10, 4, 'O')          # engine hump
    rect(3, 5, 10, 8, 'o')          # fuselage
    rect(2, 6, 2, 7, 'o')
    rect(3, 5, 6, 5, 'O')
    rect(2, 5, 4, 6, 'e')           # canopy
    c[5][2] = 'L'
    rect(11, 6, 14, 7, 'o')         # tail boom
    rect(11, 7, 14, 7, 'O')
    rect(14, 3, 15, 6, 'O')         # fin
    c[3][15] = 'g'
    c[5][15] = 'g'
    rect(5, 9, 9, 9, 'd')           # rocket pod under the wing
    c[9][4] = 'f'
    rect(1, 8, 2, 8, 'k')           # chin gun
    rect(2, 11, 11, 11, 'k')        # skid
    c[10][4] = 'k'
    c[10][9] = 'k'
    c[11][1] = 'k'
    # shading
    for x in range(3, 11):
        c[8][x] = 'O'
    rows = [''.join(row) for row in c]
    while rows and set(rows[-1]) == {'.'}:
        rows.pop()
    while rows and set(rows[0]) == {'.'}:
        rows.pop(0)
    icon('attack_helicopter', rows)


if __name__ == '__main__':
    check_model()
    entity_texture(31)
    draw_icon()
    print('ok')

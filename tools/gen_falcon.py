#!/usr/bin/env python3
"""Pixel-art textures of the falcon loitering drone: the 16x16 item icon and the 64x64 entity texture.

The entity texture has three horizontal zones (see FalconModel.java): grey paint (y 0-31), dark metal (y 32-47) and
the orange nose tip (y 48-63). A model box takes its look from the zone its texture offset points into, so every box
must fit into its zone: this script reads the boxes from FalconModel.java and stops if one does not.
No external libraries needed.
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_vehicles import ROOT, PAL, icon, write_png, clamp  # noqa: E402

W = H = 64
ZONES = {'PAINT': (0, 32), 'DARK': (32, 48), 'ACCENT': (48, 64)}
MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'client', 'java', 'de', 'militarymod',
                     'client', 'FalconModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F'
    boxes = []
    for m in re.finditer(r'texOffs\(0, (PAINT|DARK|ACCENT)\)\.addBox\(' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    assert len(boxes) >= 20, 'model boxes not found: %d' % len(boxes)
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

    lo, hi = ZONES['PAINT']
    for y in range(lo, hi):
        for x in range(W):
            # pale grey airframe with a faint cool tint, panel seams and a little noise
            v = 188 + random.randint(-5, 5)
            if x % 16 == 0 or y % 12 == 0:
                v -= 22
            if (x // 8 + y // 8) % 4 == 0:
                v -= 6
            put(x, y, (v - 2, v, v + 5))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 52 + random.randint(-4, 4) + (9 if (x // 5 + y // 5) % 4 == 0 else 0)
            put(x, y, (v, v + 3, v - 2))
    lo, hi = ZONES['ACCENT']
    for y in range(lo, hi):
        for x in range(W):
            v = random.randint(-8, 8)
            c = (224, 96, 36) if (x // 4 + y // 4) % 5 else (204, 78, 28)
            put(x, y, (c[0] + v, c[1] + v, c[2] + v))
    write_png(os.path.join(ROOT, 'entity', 'falcon_drone.png'), W, H, px)


# ------------------------------------------------------------------ item icon (top view, nose up)
def draw_icon():
    mask = [[False] * 16 for _ in range(16)]
    for y in range(1, 15):               # fuselage and tail boom
        for x in (6, 7, 8, 9):
            mask[y][x] = True
    mask[0][7] = mask[0][8] = True       # nose tip
    for x in range(0, 6):                # swept wings, mirrored below
        lead = 4.5 + (6 - x) * (5.0 / 6.0)
        trail = 13.0 - (6 - x) * 0.4
        for y in range(16):
            if lead <= y <= trail:
                mask[y][x] = True
                mask[y][15 - x] = True
    for x in (4, 5, 10, 11):             # tailplanes
        mask[13][x] = True
        mask[14][x] = True
    c = [['.'] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if not mask[y][x]:
                continue
            edge = any(not (0 <= y + dy < 16 and 0 <= x + dx < 16 and mask[y + dy][x + dx])
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                c[y][x] = 'b'
            elif x in (7, 8):
                c[y][x] = 'L' if x == 7 else 's'
            else:
                c[y][x] = 'l' if x < 8 else 'g'
    for y in (1, 2):                     # orange nose tip
        for x in (7, 8):
            c[y][x] = 'f'
    for x in (7, 8):                     # sensor window, engine bay and exhaust
        c[5][x] = 'e'
        c[10][x] = 'd'
        c[13][x] = 'k'
    rows = [''.join(row) for row in c]
    while rows and set(rows[0]) == {'.'}:
        rows.pop(0)
    while rows and set(rows[-1]) == {'.'}:
        rows.pop()
    icon('falcon_drone', rows)


if __name__ == '__main__':
    check_model()
    entity_texture(53)
    draw_icon()
    print('ok')

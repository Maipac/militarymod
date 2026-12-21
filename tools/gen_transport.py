#!/usr/bin/env python3
"""Pixel-art textures of the transport plane and the parachute: the 16x16 item icons and the entity textures.

The transport plane's texture (512 x 512) has four horizontal zones (see TransportModel.java): olive drab paint (y 0-183),
dark metal (184-299), glass (300-359) and light grey (360-511). A model box takes its look from the zone its texture offset
points into, so every box must fit into its zone: this script reads the boxes from TransportModel.java and stops if one does not.
The parachute (256 x 128, ParachuteModel.java) has cloth stripes (0-63), dark lines (64-95) and wood (96-127).
No external libraries needed.
"""
import os
import random
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_vehicles import ROOT, PAL, icon, write_png, clamp  # noqa: E402

W = H = 512
ZONES = {'CAMO': (0, 184), 'DARK': (184, 300), 'GLASS': (300, 360), 'LIGHT': (360, 512)}
S = 8.0
MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'client', 'java', 'de', 'militarymod',
                     'client', 'TransportModel.java')


def check_model():
    """Every box of the model must keep its UV rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    num = r'(-?[\d.]+)F'
    boxes = []
    # box(...) and pair(...) take blocks (pair is two boxes of the same size)
    for m in re.finditer(r'(?:box|pair)\(\w+, (CAMO|DARK|GLASS|LIGHT), ' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) * S for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    # boxes in model units (propellers); the ramp's boxes are computed from the constants and checked by hand: 3.4 x 2.6 blocks
    for m in re.finditer(r'texOffs\(0, (CAMO|DARK|GLASS|LIGHT)\)\.addBox\(' + ', '.join([num] * 6) + r'\)', src):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    boxes.append(('CAMO', 3.4 * S, 2.6 * S, 2.0))
    boxes.append(('DARK', 3.0 * S, 2.6 * S - 4.0, 0.6))
    assert len(boxes) >= 35, 'model boxes not found: %d' % len(boxes)
    for zone, w, h, d in boxes:
        width, height = 2 * (d + w), d + h
        lo, hi = ZONES[zone]
        assert width <= W, (zone, w, h, d, 'too wide', width)
        assert lo + height <= hi, (zone, w, h, d, 'too tall for its zone', height, hi - lo)
    print('model: %d boxes fit their texture zones' % len(boxes))


# ------------------------------------------------------------------ entity texture
# olive drab of a tactical transport: a few close greens in big soft patches
GREENS = [(98, 104, 74), (88, 95, 66), (108, 112, 82), (80, 88, 60)]


def entity_texture(seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    lo, hi = ZONES['CAMO']
    for y in range(lo, hi):
        for x in range(W):
            cx, cy = (x + (y // 13) * 5) // 19, y // 13
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            c = GREENS[r.randint(0, 3)] if r.random() < 0.55 else GREENS[0]
            j = random.randint(-3, 3)
            if x % 32 == 0 or y % 32 == 0:      # panel seams
                j -= 14
            if (x * 7 + y * 11) % 97 == 0:       # rivets
                j += 14
            if y % 32 in (1, 2) and x % 32 not in (0, 1):   # light edge below each seam
                j += 4
            put(x, y, (c[0] + j, c[1] + j, c[2] + j))
    lo, hi = ZONES['DARK']
    for y in range(lo, hi):
        for x in range(W):
            v = 40 + random.randint(-3, 3) + (8 if (x // 8 + y // 8) % 5 == 0 else 0)
            if x % 40 == 0:
                v -= 10
            put(x, y, (v, v + 1, v + 3))
    lo, hi = ZONES['GLASS']
    for y in range(lo, hi):
        for x in range(W):
            glint = 50 if (x + y * 2) % 29 < 5 else 0
            put(x, y, (58 + glint, 86 + glint, 104 + glint))
    lo, hi = ZONES['LIGHT']
    for y in range(lo, hi):
        for x in range(W):
            v = 196 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 3))
    write_png(os.path.join(ROOT, 'entity', 'transport_plane.png'), W, H, px)


def parachute_texture(seed):
    """Cloth in olive and white stripes, dark lines, wooden planks."""
    random.seed(seed)
    pw, ph = 256, 128
    px = [(0, 0, 0, 255)] * (pw * ph)

    def put(x, y, c):
        px[y * pw + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    for y in range(0, 64):
        for x in range(pw):
            stripe = (x // 10) % 2 == 0
            base = (224, 224, 214) if stripe else (92, 106, 60)
            j = random.randint(-4, 4)
            if x % 10 == 0:
                j -= 22      # seam between two panels
            if y % 16 == 0:
                j -= 8
            put(x, y, (base[0] + j, base[1] + j, base[2] + j))
    for y in range(64, 96):
        for x in range(pw):
            v = 44 + random.randint(-4, 4)
            put(x, y, (v + 4, v + 2, v))
    for y in range(96, 128):
        for x in range(pw):
            grain = random.randint(-5, 5)
            plank = (y // 8) % 2 == 0
            base = (138, 98, 54) if plank else (124, 86, 46)
            j = grain - (18 if y % 8 == 0 else 0)
            put(x, y, (base[0] + j, base[1] + j, base[2] + j))
    write_png(os.path.join(ROOT, 'entity', 'parachute.png'), pw, ph, px)


# ------------------------------------------------------------------ item icons
PAL.update({'G': (112, 118, 70, 255), 'H': (86, 94, 56, 255), 'a': (200, 160, 70, 255), 'u': (150, 190, 210, 255),
            'W': (226, 226, 214, 255)})


def centered(rows):
    return [r.center(16, '.') for r in rows]


# the transport plane seen from above, nose up: straight wing with four engines, wide fuselage, tailplanes
TRANSPORT = centered([
    ".......kk.......",
    "......kuuk......",
    "......kGGk......",
    "kkkkkkkGGkkkkkk.",
    "kGkGkGkGGkGkGkGk",
    "kGGGGGGGHGGGGGGk",
    ".kkkkkkGGkkkkkk.",
    "......kGHk......",
    "......kGGk......",
    "......kGGk......",
    "....kkkGHkkk....",
    "....kGGGGGGk....",
    ".....kkkkkk.....",
])

# the parachute pack: a round canopy in stripes with lines to a small harness
PARACHUTE = centered([
    "....kkkkkkkk....",
    "..kkWWGWWGWWkk..",
    ".kWWWWGWWGWWWWk.",
    ".kGWWWWGGWWWWGk.",
    "kWGWWWWGGWWWWGWk",
    "kkkkkkkkkkkkkkkk",
    ".k.k..k..k..k.k.",
    "..k.k.k..k.k.k..",
    "...k.k.kk.k.k...",
    "....kkkkkkkk....",
    ".....kddddk.....",
    ".....kddddk.....",
])


def draw_icons():
    icon('transport_plane', TRANSPORT)
    icon('parachute_pack', PARACHUTE)


if __name__ == '__main__':
    check_model()
    entity_texture(31)
    parachute_texture(7)
    draw_icons()
    print('ok')

#!/usr/bin/env python3
"""Pixel-art textures of the tank destroyer and its armour-piercing shell: the two 16x16 item icons and the 256x256
entity texture of the vehicle.

The entity texture uses the zones of the convoy vehicles (see ConvoyModel.java and gen_vehicles.py): camouflage
(y 0-95), dark metal (96-143), glass (144-159), light grey (160-183) and tread (184-255). A model box takes its look
from the zone its texture offset points into, so every box has to fit into its zone: this script reads the boxes of
tankDestroyer() from ConvoyModel.java and stops if one does not. No external libraries needed.
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_vehicles import ZONES, icon, entity_texture  # noqa: E402

MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'client', 'java', 'de', 'militarymod',
                     'client', 'ConvoyModel.java')
TEXTURE_SIZE = 256

# olive and sand camouflage, a bit browner than the green convoy vehicles
CAMO = [(86, 88, 58), (66, 68, 42), (124, 108, 68), (48, 52, 36)]

ICON_TANK_DESTROYER = [
    "...........kk...",
    "......kkkkkkkkk.",
    "kkkkkkoooooooook",
    ".....kooooooooPk",
    "....kOOOOOOOOOOk",
    "..kkkkkkkkkkkkk.",
    "..kdgdgdgdgdgdk.",
    "...kkkkkkkkkkk..",
]

# a slim penetrator dart in a brass case
ICON_AP_SHELL = [
    ".......kk.......",
    "......kLLk......",
    "......kLsk......",
    "......kLgk......",
    "......kLgk......",
    "......kdgk......",
    ".....kkkkkk.....",
    ".....kyFyyk.....",
    ".....kyFyyk.....",
    ".....kyFyyk.....",
    ".....kyyyNk.....",
    ".....kyyyNk.....",
    ".....kNNNNk.....",
    "......kkkk......",
]


def check_model():
    """Every box of the model must keep its texture rectangle inside its zone and inside the texture."""
    src = open(MODEL, encoding='utf-8').read()
    start = src.index('private static void tankDestroyer(')
    body = src[start:src.index('public void setupAnim', start)]
    num = r'(-?[\d.]+)F?'
    boxes = []
    for m in re.finditer(r'box\(\w+, (CAMO|DARK|GLASS|LIGHT|TREAD), ' + ', '.join([num] * 6) + r'\)', body):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    for m in re.finditer(r'texOffs\(0, (CAMO|DARK|GLASS|LIGHT|TREAD)\)\.addBox\(' + ', '.join([num] * 6) + r'\)', body):
        x, y, z, w, h, d = (float(v) for v in m.groups()[1:])
        boxes.append((m.group(1), w, h, d))
    assert len(boxes) >= 15, 'model boxes not found: %d' % len(boxes)
    for zone, w, h, d in boxes:
        width, height = 2 * (d + w), d + h
        lo, hi = ZONES[zone.lower()]
        assert width <= TEXTURE_SIZE, (zone, w, h, d, 'too wide', width)
        assert lo + height <= hi, (zone, w, h, d, 'too tall for its zone', height, hi - lo)
    print('model: %d boxes fit their texture zones' % len(boxes))


if __name__ == '__main__':
    check_model()
    icon('tank_destroyer', ICON_TANK_DESTROYER)
    icon('ap_shell', ICON_AP_SHELL)
    entity_texture('tank_destroyer', CAMO, 31)
    print('ok')

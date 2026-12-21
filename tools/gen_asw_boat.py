#!/usr/bin/env python3
"""
The anti-submarine escort boat, the torpedo and the sea mine: box layout, UV packing, textures, the Java model code and a preview.

    python3 tools/gen_asw_boat.py            # writes the textures, the item icons and client/.../AswBoatParts.java
    python3 tools/gen_asw_boat.py --preview DIR   # additionally renders a preview PNG into DIR

It reuses the framework of tools/gen_ships.py (box packing, painting helpers, Java output, preview) but only imports it: nothing of the
warships is written. Frame of the boat (blocks): x to port, y up from the keel (the entity origin), z to the bow. The waterline
is 1.6 blocks above the keel (AswBoatEntity.DRAFT). The model is rendered with a scale of 4 (one model unit = a quarter of a block).

The torpedo and the sea mine are small hand-built models (see TorpedoModel / SeaMineModel); only their textures come from here.
"""
import math, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_ships as gs

gs.DRAFT = 0.0                      # the entity origin is the keel, not a waterline
OUT_TEX = os.path.join(gs.TEX_DIR, 'asw_boat.png')
OUT_TORPEDO = os.path.join(gs.TEX_DIR, 'torpedo.png')
OUT_MINE = os.path.join(gs.TEX_DIR, 'sea_mine.png')
ICON_DIR = os.path.join(gs.TEX_DIR, '..', 'item')
JAVA_OUT = os.path.join(HERE, '..', 'src', 'client', 'java', 'de', 'militarymod', 'client', 'AswBoatParts.java')

WATERLINE = 1.6
DECK = 3.4


def boat():
    s = gs.Ship('asw_boat', 26, 5, tex=512)
    # the radar antenna turns, the two screws turn, the mines on the stern rails vanish when they have been laid
    s.group('radar', 'hull', (0.0, 8.4, 1.625))
    s.group('prop0', 'hull', (1.0, 0.75, -13.35))
    s.group('prop1', 'hull', (-1.0, 0.75, -13.35))
    mine_x = [1.0, -1.0]
    mine_z = [-10.5, -9.0, -7.5, -6.0]
    for i in range(8):
        s.group(f'mine{i}', 'hull', (mine_x[i % 2], DECK + 0.4, mine_z[i // 2] + 0.375))

    # hull: sections from the stern to the bow, (z0, z1, half beam above the waterline, half beam below)
    for z0, z1, up, low in [(-13.0, -12.0, 2.0, 1.5), (-12.0, -6.0, 2.5, 2.0), (-6.0, 6.0, 2.5, 2.1), (6.0, 8.5, 2.25, 1.75),
                            (8.5, 10.5, 1.75, 1.25), (10.5, 12.0, 1.1, 0.75), (12.0, 13.0, 0.5, 0.25)]:
        s.box('hull', -up, WATERLINE, z0, 2 * up, DECK - WATERLINE, z1 - z0, sect=True)
        s.box('low', -low, 0.25, z0 + 0.02, 2 * low, WATERLINE - 0.25, z1 - z0 - 0.04)
    # the keel fin and the rudder
    s.box('low', -0.125, 0.0, -11.0, 0.25, 0.25, 21.0)
    s.box('hull', -0.125, 0.25, -13.4, 0.25, 1.5, 0.7, rud=True)

    # bridge with the roof and the mast
    s.box('super', -1.7, DECK, -0.5, 3.4, 2.6, 5.0)
    s.box('roof', -1.85, 6.0, -0.7, 3.7, 0.25, 5.4)
    s.box('mast', -0.125, 6.25, 1.5, 0.25, 2.15, 0.25)
    s.box('mast', -0.8, 7.6, 1.5, 1.6, 0.25, 0.25)
    s.box('dark', -0.25, 8.4, 1.5, 0.5, 0.25, 0.25, group='radar')
    s.box('radar', -1.25, 8.65, 1.5, 2.5, 0.5, 0.25, group='radar')
    # funnel behind the bridge
    s.box('funnel', -0.75, DECK, -3.75, 1.5, 1.5, 1.75)
    s.box('dark', -0.75, DECK + 1.5, -3.75, 1.5, 0.25, 1.75)
    # forward gun
    s.box('super', -0.5, DECK, 7.5, 1.0, 0.5, 1.25)
    s.box('hull', -0.5, DECK + 0.5, 7.5, 1.0, 0.5, 1.0)
    s.box('dark', -0.125, DECK + 0.65, 8.5, 0.25, 0.25, 1.5)
    # the two triple torpedo mounts beside the bridge
    for z in (1.3, 2.2, 3.1):
        s.sym('tube', 1.75, DECK + 0.25, z - 0.25, 1.5, 0.5, 0.5)
    s.sym('dark', 1.75, DECK, 0.95, 0.5, 0.25, 2.5)
    # the stern: A-frame with the towed sonar body, mine rails
    s.sym('dark', 0.85, DECK, -12.0, 0.25, 2.0, 0.25)
    s.box('dark', -1.1, DECK + 1.75, -12.0, 2.2, 0.25, 0.25)
    s.box('sonar', -0.4, DECK + 0.1, -11.5, 0.8, 0.7, 1.0)
    s.sym('dark', 0.75, DECK, -10.6, 0.25, 0.25, 5.0)
    for i in range(8):
        x = mine_x[i % 2]
        z = mine_z[i // 2]
        s.box('mine', x - 0.375, DECK + 0.25, z, 0.75, 0.75, 0.75, group=f'mine{i}')
    # two screws: a hub and two crossed blades each
    for i, x in enumerate((1.0, -1.0)):
        g = f'prop{i}'
        s.box('prop', x - 0.7, 0.65, -13.45, 1.4, 0.25, 0.25, group=g)
        s.box('prop', x - 0.125, 0.05, -13.45, 0.25, 1.4, 0.25, group=g)
        s.box('dark', x - 0.125, 0.625, -13.5, 0.25, 0.25, 0.375, group=g)
    return s


# ---------------------------------------------------------------------------------------------------- painting

PAL = dict(
    hull=(84, 94, 104), hull_d=(70, 79, 88), deck=(70, 76, 72), low=(118, 44, 40), super=(150, 158, 166), glass=(34, 56, 78), glass_l=(70, 104, 134),
    dark=(30, 32, 37), roof=(104, 112, 120), mast=(40, 42, 48), radar=(184, 190, 196), funnel=(110, 118, 128), tube=(62, 68, 76),
    white=(222, 226, 230), yellow=(214, 178, 60), mine=(40, 44, 50), prop=(150, 120, 52), sonar=(214, 170, 50), orange=(214, 110, 40),
)


def col(name, amp, rng, shape):
    base = np.array(PAL[name] if isinstance(name, str) else name, dtype=int)
    arr = np.zeros(shape + (3,), dtype=int) + base
    if amp:
        arr += rng.integers(-amp, amp + 1, shape + (1,))
    return arr


def paint(ship, b, face, W, H):
    rng = ship.rng
    m = b.mat
    side = face in ('bow', 'stern', 'port', 'stbd')
    if m == 'hull':
        if face == 'top':
            img = col('deck', 4, rng, (H, W))
            for y in range(0, H, 12):
                img[y, :] += 9
        else:
            img = col('hull', 4, rng, (H, W))
            if side:
                for x in range(0, W, 12):
                    img[:, x] -= 9
                if H >= 5:
                    img[H - 2:, :] = col('hull_d', 3, rng, (2, W))
        return np.clip(img, 0, 255)
    if m == 'low':
        return np.clip(col('low', 5, rng, (H, W)), 0, 255)
    if m == 'super':
        img = col('super', 4, rng, (H, W))
        if side and H >= 8:
            top = max(1, int(H * 0.3))
            bot = min(H - 2, top + max(3, int(H * 0.4)))
            for y in range(top, bot):
                for x in range(1, W - 1):
                    img[y, x] = col('glass_l', 0, rng, (1,))[0] if (x // 4) % 3 == 0 else col('glass', 0, rng, (1,))[0]
        if face == 'top':
            img = col('roof', 4, rng, (H, W))
        return np.clip(img, 0, 255)
    if m == 'roof':
        return np.clip(col('roof', 4, rng, (H, W)), 0, 255)
    if m == 'funnel':
        img = col('funnel', 4, rng, (H, W))
        if side and H >= 5:
            img[H // 3:H // 3 + 2, :] = col('yellow', 3, rng, (2, W))
        return np.clip(img, 0, 255)
    if m == 'tube':
        img = col('tube', 4, rng, (H, W))
        if face in ('port', 'stbd') and W >= 3 and H >= 3:
            # the muzzle: a dark disc on the outer end
            cx, cy = (W - 1) / 2.0, (H - 1) / 2.0
            r = min(W, H) / 2.0 - 0.4
            for y in range(H):
                for x in range(W):
                    if math.hypot(x - cx, y - cy) <= r:
                        img[y, x] = PAL['dark']
        elif side and H >= 2:
            img[0, :] = col('yellow', 0, rng, (W,))[0] if face in ('bow', 'stern') else img[0, :]
        return np.clip(img, 0, 255)
    if m == 'mine':
        img = col('mine', 4, rng, (H, W))
        if side and H >= 3:
            img[H // 2, :] = col('yellow', 2, rng, (W,))[0]
        return np.clip(img, 0, 255)
    if m == 'sonar':
        return np.clip(col('sonar', 5, rng, (H, W)), 0, 255)
    if m == 'radar':
        img = col('radar', 4, rng, (H, W))
        if face in ('bow', 'stern'):
            for x in range(0, W, 3):
                img[:, x] -= 18
        return np.clip(img, 0, 255)
    if m == 'mast':
        return np.clip(col('mast', 4, rng, (H, W)), 0, 255)
    if m == 'prop':
        return np.clip(col('prop', 5, rng, (H, W)), 0, 255)
    if m == 'dark':
        return np.clip(col('dark', 4, rng, (H, W)), 0, 255)
    raise KeyError(m)


# ---------------------------------------------------------------------------------------------------- small models

def noise(rng, color, amp, h, w):
    base = np.array(color, dtype=int)
    arr = np.zeros((h, w, 3), dtype=int) + base
    arr += rng.integers(-amp, amp + 1, (h, w, 1))
    return arr


def torpedo_texture():
    """64x64. Layout of TorpedoModel: body A (0,0) 20x34, body B (20,0) 20x36, nose (40,0) 16x8, tip (40,8) 8x5, fins (0,40) and (28,40)."""
    rng = np.random.default_rng(7)
    img = noise(rng, (84, 92, 100), 5, 64, 64)
    for x0, x1, y0, y1, color in [(0, 40, 4, 40, (84, 92, 100))]:
        img[y0:y1, x0:x1] = noise(rng, color, 5, y1 - y0, x1 - x0)
    img[6:10, 0:40] = noise(rng, (214, 178, 60), 3, 4, 40)              # a yellow band behind the warhead
    img[26:28, 0:40] = noise(rng, (30, 32, 37), 3, 2, 40)               # a dark seam
    img[0:4, 0:40] = noise(rng, (60, 66, 74), 4, 4, 40)                 # the end faces
    img[0:8, 40:56] = noise(rng, (190, 96, 40), 5, 8, 16)               # the nose
    img[8:13, 40:48] = noise(rng, (40, 44, 50), 4, 5, 8)                # the tip of the fuse
    img[40:64, 0:56] = noise(rng, (46, 50, 58), 5, 24, 56)              # fins and the propeller
    return img


def mine_texture():
    """128x64. Layout of SeaMineModel: core (0,0), A (40,0), B (80,0), C (0,24), horn (50,24), chain (64,24)."""
    rng = np.random.default_rng(11)
    img = noise(rng, (40, 44, 50), 5, 64, 128)
    for x in range(0, 128, 9):
        img[:, x] -= 9                                                     # rivet lines
    img[24:44, 50:60] = noise(rng, (190, 160, 54), 5, 20, 10)             # the horns
    img[28:38, 50:60] = noise(rng, (196, 66, 52), 5, 10, 10)
    img[24:44, 64:72] = noise(rng, (92, 80, 62), 6, 20, 8)               # the chain
    img[8:10, 0:40] = noise(rng, (190, 160, 54), 3, 2, 40)
    return np.clip(img, 0, 255)


# ---------------------------------------------------------------------------------------------------- item icons

def icon_from(rows, pal, name):
    rows = [r.ljust(16, '.')[:16] for r in rows]
    px = np.array([[pal[c] for c in row] for row in rows], dtype=np.uint8)
    Image.fromarray(px, 'RGBA').save(os.path.join(ICON_DIR, name + '.png'))


ICON_PAL = {
    '.': (0, 0, 0, 0), 'k': (22, 24, 28, 255), 'g': (84, 94, 104, 255), 'G': (140, 150, 160, 255), 'r': (118, 44, 40, 255), 'w': (222, 226, 230, 255),
    'y': (214, 178, 60, 255), 'b': (60, 120, 190, 255), 'B': (36, 84, 150, 255), 'o': (214, 110, 40, 255), 's': (40, 44, 50, 255), 'S': (92, 100, 110, 255),
    'c': (92, 80, 62, 255),
}

ICON_BOAT = [
    "................",
    ".........k......",
    "........kGk.....",
    ".......kGGGk....",
    "........k.k.....",
    ".....kkkkkk.....",
    "....kGwGwGGk....",
    "....kGGGGGGkkk..",
    "kkkkkgggggggggkk",
    "kgggggggggggggggk"[:16],
    ".krrrrrrrrrrrk..",
    "..krrrrrrrrrk...",
    "bBbBbBbBbBbBbBbB",
    ".B.B.B.B.B.B.B..",
    "................",
    "................",
]

ICON_TORPEDO = [
    "................",
    "............kk..",
    "...........kook.",
    "..........kooook",
    ".........kyyookk",
    "........kSgyyk..",
    ".......kSSgggk..",
    "......kSSgggk...",
    ".....kSSgggk....",
    "....kSSgggk.....",
    "...kSSgggk......",
    "..kkSgggk.......",
    ".kSkkgkk........",
    "kSSk.kk.........",
    ".kk.............",
    "................",
]

ICON_MINE = [
    "................",
    ".......yy.......",
    ".......yy.......",
    "..yy..kssk..yy..",
    "...yy.kssk.yy...",
    "....kkssSSskk...",
    "...ksSSsssssk...",
    "yykksSSssssssk.y"[:16],
    "yykkssssssssskyy"[:16],
    "...ksssssssssk..",
    "....kkssssskk...",
    "...yy.kssk.yy...",
    "..yy..kssk..yy..",
    ".......cc.......",
    ".......cc.......",
    ".......cc.......",
]


# ---------------------------------------------------------------------------------------------------- main

def main():
    s = boat()
    gs.paint_face = paint                    # make_texture looks the painter up in the module
    tex, used = gs.make_texture(s)
    Image.fromarray(tex, 'RGBA').save(OUT_TEX)
    Image.fromarray(np.dstack([torpedo_texture().astype(np.uint8), np.full((64, 64), 255, np.uint8)]), 'RGBA').save(OUT_TORPEDO)
    Image.fromarray(np.dstack([mine_texture().astype(np.uint8), np.full((64, 128), 255, np.uint8)]), 'RGBA').save(OUT_MINE)
    icon_from(ICON_BOAT, ICON_PAL, 'asw_boat')
    icon_from(ICON_TORPEDO, ICON_PAL, 'torpedo')
    icon_from(ICON_MINE, ICON_PAL, 'sea_mine')
    src = ['package de.militarymod.client;', '',
           'import net.minecraft.client.model.geom.PartPose;',
           'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
           'import net.minecraft.client.model.geom.builders.LayerDefinition;',
           'import net.minecraft.client.model.geom.builders.MeshDefinition;',
           'import net.minecraft.client.model.geom.builders.PartDefinition;', '',
           '/** GENERATED by tools/gen_asw_boat.py - do not edit by hand. Rendered at scale 4 (one unit = a quarter block). */',
           'public final class AswBoatParts {', '\tprivate AswBoatParts() {}', '',
           gs.java_for(s).replace('LayerDefinition asw_boat()', 'LayerDefinition aswBoat()'), '}', '']
    with open(JAVA_OUT, 'w') as fh:
        fh.write('\n'.join(src))
    print(f'asw boat: {len(s.boxes)} boxes, texture {used}/{s.tex} rows used')
    if '--preview' in sys.argv:
        outdir = sys.argv[sys.argv.index('--preview') + 1]
        os.makedirs(outdir, exist_ok=True)
        ppb = 840 / (s.length + 6)
        views = [gs.render(s, tex, 0, 12, ppb), gs.render(s, tex, 55, 28, ppb), gs.render(s, tex, 0, 86, ppb)]
        Image.fromarray(np.concatenate(views, axis=0)).save(os.path.join(outdir, 'asw_boat.png'))


if __name__ == '__main__':
    main()

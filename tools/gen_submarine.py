#!/usr/bin/env python3
"""
The ballistic missile submarine: box layout, UV packing, texture, the Java model code and a preview.

    python3 tools/gen_submarine.py            # writes the texture, the item icon and client/.../SubmarineParts.java
    python3 tools/gen_submarine.py --preview DIR   # additionally renders preview PNGs into DIR

It reuses the framework of tools/gen_ships.py (box packing, painting helpers, Java output, preview), but only imports it:
nothing of the warships is written. Frame of the boat (blocks): x to port, y up from the keel (the entity origin), z to the bow.
The model is rendered with a scale of 4 (one model unit = a quarter of a block). The hull is a stepped octagon of 5 blocks
across: three boxes per section (a tall one, a wide one and a middle one for the corners).
"""
import math, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_ships as gs

gs.DRAFT = 0.0                      # the entity origin is the keel, not a waterline
OUT_TEX = os.path.join(gs.TEX_DIR, 'submarine.png')
OUT_ICON = os.path.join(gs.TEX_DIR, '..', 'item', 'submarine.png')
JAVA_OUT = os.path.join(HERE, '..', 'src', 'client', 'java', 'de', 'militarymod', 'client', 'SubmarineParts.java')

CY = 2.5                            # axis height of the hull
TUBE_Z = [-1.8, -3.9, -6.0, -8.1]   # rows of missile hatches (SubmarineEntity.TUBE_Z)
TUBE_X = 0.75


def octagon(s, z0, z1, r, mat='hull'):
    """One section of the hull between z0 and z1 with the radius r: tall box, wide box and the corner box."""
    eps = 0.03
    s.box(mat, -0.6 * r, CY - r, z0, 1.2 * r, 2 * r, z1 - z0)
    s.box(mat, -r, CY - 0.6 * r, z0 + eps, 2 * r, 1.2 * r, z1 - z0 - 2 * eps, low=0)
    s.box(mat, -0.84 * r, CY - 0.84 * r, z0 + 2 * eps, 1.68 * r, 1.68 * r, z1 - z0 - 4 * eps, low=1)


def sub():
    s = gs.Ship('submarine', 30, 5, tex=512)
    s.group('prop', 'hull', (0.0, CY, -15.3))
    for i in range(8):
        x = TUBE_X if i % 2 == 0 else -TUBE_X
        hinge = x + (0.6 if x > 0 else -0.6)
        s.group(f'hatch{i}', 'hull', (hinge, CY * 2, TUBE_Z[i // 2]))
    # pressure hull: parallel body, tapered stern and bow
    octagon(s, -9.0, 10.5, 2.5)
    octagon(s, -11.0, -9.0, 2.2)
    octagon(s, -13.0, -11.0, 1.8)
    octagon(s, -14.5, -13.0, 1.3)
    octagon(s, -15.0, -14.5, 0.8, mat='dark')
    octagon(s, 10.5, 12.5, 2.3)
    octagon(s, 12.5, 14.0, 1.9)
    octagon(s, 14.0, 14.7, 1.3)
    octagon(s, 14.7, 15.0, 0.7, mat='dark')
    # stern planes (a cross) and the shaft
    s.box('hull', -3.2, CY - 0.15, -13.6, 6.4, 0.3, 1.5)
    s.box('hull', -0.15, CY + 0.2, -13.6, 0.3, 2.3, 1.5)
    s.box('hull', -0.15, CY - 2.5, -13.6, 0.3, 2.3, 1.5)
    s.box('dark', -0.2, CY - 0.2, -15.3, 0.4, 0.4, 0.4)
    # propeller: two crossed blades and the hub
    s.box('prop', -1.3, CY - 0.1, -15.45, 2.6, 0.2, 0.3, group='prop')
    s.box('prop', -0.1, CY - 1.3, -15.45, 0.2, 2.6, 0.3, group='prop')
    s.box('dark', -0.25, CY - 0.25, -15.5, 0.5, 0.5, 0.5, group='prop')
    # the sail with its dive planes, masts and antenna
    s.box('sail', -1.25, 4.9, 3.0, 2.5, 2.6, 5.0)
    s.box('sail', -1.0, 7.4, 3.5, 2.0, 0.25, 4.0)
    s.sym('hull', 1.25, 6.2, 4.8, 1.7, 0.25, 1.8)
    s.box('mast', -0.15, 7.6, 6.2, 0.3, 1.6, 0.3)
    s.box('mast', -0.15, 7.6, 4.5, 0.3, 1.1, 0.3)
    s.box('mast', -0.5, 9.2, 6.0, 1.0, 0.2, 0.7)
    s.box('mast', -0.1, 7.6, 7.4, 0.2, 0.9, 0.2)
    # missile deck: a raised rim round the eight hatches and the hatches themselves
    s.box('dark', -1.45, 4.98, TUBE_Z[0] + 1.2, 2.9, 0.12, 0.25)
    s.box('dark', -1.45, 4.98, TUBE_Z[3] - 1.45, 2.9, 0.12, 0.25)
    for i in range(8):
        x = TUBE_X if i % 2 == 0 else -TUBE_X
        z = TUBE_Z[i // 2]
        s.box('hatch', x - 0.6, 5.0, z - 0.8, 1.2, 0.15, 1.6, group=f'hatch{i}')
    return s


# ---------------------------------------------------------------------------------------------------- painting

PAL = dict(
    hull=(46, 52, 59), hull_top=(58, 64, 71), low=(92, 38, 36), sail=(66, 72, 80), glass=(30, 52, 72), glass_l=(64, 100, 128),
    dark=(26, 28, 32), mast=(32, 33, 38), prop=(150, 120, 52), hatch=(40, 44, 50), yellow=(218, 178, 52), white=(222, 226, 230),
    antenna=(170, 176, 182),
)


def col(name, amp, rng, shape):
    base = np.array(PAL[name], dtype=int)
    arr = np.zeros(shape + (3,), dtype=int) + base
    if amp:
        arr += rng.integers(-amp, amp + 1, shape + (1,))
    return arr


def paint(ship, b, face, W, H):
    rng = ship.rng
    m = b.mat
    side = face in ('bow', 'stern', 'port', 'stbd')
    if m == 'hull':
        img = col('hull_top' if face == 'top' else 'hull', 4, rng, (H, W))
        if face == 'bottom':
            img = col('low', 5, rng, (H, W))
        elif side:
            for x in range(0, W, 14):
                img[:, x] -= 9           # panel seams
            if b.opts.get('low') is not None and H >= 6:
                rows = max(2, int(H * 0.45)) if b.opts.get('low') == 1 else max(2, int(H * 0.3))
                if b.opts.get('low') == 1:
                    img[H - rows:, :] = col('low', 5, rng, (rows, W))
            elif H >= 14:
                # the tall box: anti-fouling red along the lowest part of the hull
                rows = max(2, int(H * 0.22))
                img[H - rows:, :] = col('low', 5, rng, (rows, W))
        elif face == 'top':
            for y in range(0, H, 10):
                img[y, :] -= 7
        return np.clip(img, 0, 255)
    if m == 'sail':
        img = col('sail', 4, rng, (H, W))
        if side and H >= 8:
            top = max(1, int(H * 0.18))
            bot = min(H - 2, top + max(3, int(H * 0.34)))
            for y in range(top, bot):
                for x in range(1, W - 1):
                    img[y, x] = col('glass_l', 0, rng, (1,))[0] if (x // 3) % 3 == 0 else col('glass', 0, rng, (1,))[0]
            img[bot + 1:, :] -= 6
        if face == 'top':
            img = col('hull_top', 4, rng, (H, W))
        return np.clip(img, 0, 255)
    if m == 'hatch':
        img = col('hatch', 4, rng, (H, W))
        if face == 'top':
            cx, cz = (W - 1) / 2.0, (H - 1) / 2.0
            r = min(W, H) / 2.0 - 1.2
            for y in range(H):
                for x in range(W):
                    d = math.hypot(x - cx, y - cz)
                    if r - 1.0 <= d <= r:
                        img[y, x] = PAL['yellow']
            img[int(cz), 1:W - 1] = PAL['yellow']
        return np.clip(img, 0, 255)
    if m == 'mast':
        return np.clip(col('antenna' if face == 'top' else 'mast', 4, rng, (H, W)), 0, 255)
    if m == 'prop':
        return np.clip(col('prop', 5, rng, (H, W)), 0, 255)
    if m == 'dark':
        return np.clip(col('dark', 4, rng, (H, W)), 0, 255)
    raise KeyError(m)


# ---------------------------------------------------------------------------------------------------- item icon

ICON_PAL = {
    '.': (0, 0, 0, 0), 'k': (22, 24, 28, 255), 'g': (64, 72, 82, 255), 'G': (88, 98, 110, 255), 'r': (120, 44, 40, 255),
    'w': (222, 226, 230, 255), 'y': (218, 178, 52, 255), 'b': (60, 120, 190, 255), 'B': (36, 84, 150, 255),
}
ICON = [
    "................",
    "................",
    "......k.........",
    "......kk........",
    ".....kGGk.......",
    ".....kgggk..yy..",
    "..kkkkggggkkkkk.",
    ".kGGGGGGGGGGGGGk",
    "kgggggggggggggggk",
    "kgggggggggggggggk",
    ".krrrrrrrrrrrrrk.",
    "..kkkkkkkkkkkkk.",
    "bBbBbBbBbBbBbBbB",
    ".B.B.B.B.B.B.B..",
    "................",
    "................",
]


def item_icon():
    rows = [r.ljust(16, '.')[:16] for r in ICON]
    px = np.array([[ICON_PAL[c] for c in row] for row in rows], dtype=np.uint8)
    Image.fromarray(px, 'RGBA').save(OUT_ICON)


# ---------------------------------------------------------------------------------------------------- main

def main():
    s = sub()
    gs.paint_face = paint                    # make_texture looks the painter up in the module
    tex, used = gs.make_texture(s)
    Image.fromarray(tex, 'RGBA').save(OUT_TEX)
    item_icon()
    src = ['package de.militarymod.client;', '',
           'import net.minecraft.client.model.geom.PartPose;',
           'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
           'import net.minecraft.client.model.geom.builders.LayerDefinition;',
           'import net.minecraft.client.model.geom.builders.MeshDefinition;',
           'import net.minecraft.client.model.geom.builders.PartDefinition;', '',
           '/** GENERATED by tools/gen_submarine.py - do not edit by hand. Rendered at scale 4 (one unit = a quarter block). */',
           'public final class SubmarineParts {', '\tprivate SubmarineParts() {}', '',
           gs.java_for(s).replace('LayerDefinition submarine()', 'LayerDefinition submarine()'), '}', '']
    with open(JAVA_OUT, 'w') as fh:
        fh.write('\n'.join(src))
    print(f'submarine: {len(s.boxes)} boxes, texture {used}/{s.tex} rows used')
    if '--preview' in sys.argv:
        outdir = sys.argv[sys.argv.index('--preview') + 1]
        os.makedirs(outdir, exist_ok=True)
        ppb = 840 / (s.length + 6)
        views = [gs.render(s, tex, 0, 12, ppb), gs.render(s, tex, 55, 28, ppb), gs.render(s, tex, 0, 86, ppb)]
        Image.fromarray(np.concatenate(views, axis=0)).save(os.path.join(outdir, 'submarine.png'))


if __name__ == '__main__':
    main()

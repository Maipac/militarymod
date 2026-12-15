#!/usr/bin/env python3
"""Draws the textures and models of the long-range radar (tower with a big rotating dish).

Standalone: python3 tools/gen_long_radar.py   (needs Pillow)
  -> assets/militarymod/textures/entity/long_radar.png   128x208, the turning dish (UV layout of LongRadarModel)
  -> assets/militarymod/textures/block/long_radar_*.png   cabin, base, mast, platform, dish (tower and inventory model)
  -> assets/militarymod/models/block/long_radar_lower.json  equipment cabin (lower half)
  -> assets/militarymod/models/block/long_radar_upper.json  lattice mast (upper half)
  -> assets/militarymod/models/item/long_radar.json         the whole tower with a static dish (inventory and hand)
  -> assets/militarymod/blockstates/long_radar.json, assets/militarymod/items/long_radar.json

The dish is a stepped bowl of square rings. DISH, FEED_ROD, HORN and MOUNT below are the cube list of src/client/java/de/militarymod/client/LongRadarModel.java
(pixels, model space: +Y up, the dish opens towards -Z, pivot in the middle of the dish); the item model is built from the
same numbers, so keep the two in step. The entity texture has five bands (dish y 0, mount/struts y 40, horn y 80, inner dish y 128, rim y 168; 40 rows each):
every cube of a band uses the band's top-left corner, so the paint is uniform and no UV can run out of its band.
"""
import json
import math
import os
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod')
NS = 'militarymod'

# --- the dish: (x, y, z, w, h, d, band), relative to the pivot (pixels, +Y up, it opens towards -Z).
# Five rings of a stepped bowl, each 8 pixels larger and 2 pixels further to the front than the last, around a small apex plate.
# Bands (rows of the 128x208 entity texture): INNER = apex and first ring (mid grey), DISH = light panels, RIM = red/white rim.
INNER, DISH_BAND, RIM = 128, 0, 168
DISH = [(-4, -4, -4, 8, 8, 2, INNER)]
RINGS = [(16, 8), (24, 16), (32, 24), (40, 32), (48, 40)]
for k, (outer, inner) in enumerate(RINGS, start=1):
    o, i = outer // 2, inner // 2
    t = o - i
    z = -4 - 2 * k
    band = INNER if k == 1 else RIM if k == len(RINGS) else DISH_BAND
    DISH += [(-o, i, z, outer, t, 2, band), (-o, -o, z, outer, t, 2, band), (-o, -i, z, t, inner, 2, band), (i, -i, z, t, inner, 2, band)]
# feed horn on a rod, held by a cross of two struts across the rim plane; the horn has its own (orange) band
FEED_ROD = [(-0.5, -0.5, -26, 1, 1, 24), (-24, -0.5, -15, 48, 1, 1), (-0.5, -24, -15, 1, 48, 1)]
HORN = [(-2.5, -2.5, -29, 5, 5, 3)]
MOUNT = [(-5, 0, -5, 10, 2, 10), (-2, 2, -2, 4, 24, 4)]
PIVOT_Y = 26          # height of the dish pivot over the top of the tower (pixels)
TILT_DEG = 22.5       # the dish looks a little upwards


def noise(x, y, salt=0):
    n = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n >> 8) & 255) / 255.0


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def fill(img, x0, y0, w, h, base, salt, spread=0.12):
    px = img.load()
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = shade(base, 0.94 + spread * noise(x, y, salt)) + (255,)


def entity_texture():
    img = Image.new('RGBA', (128, 208), (0, 0, 0, 255))
    px = img.load()
    fill(img, 0, 0, 128, 40, (236, 239, 243), 3)             # dish: light panels with seams
    for x in range(0, 128, 8):
        for y in range(40):
            px[x, y] = (176, 182, 190, 255)
    for y in range(0, 40, 6):
        for x in range(128):
            px[x, y] = (190, 196, 204, 255)
    fill(img, 0, 40, 128, 40, (96, 102, 110), 5)             # mount, post, struts: dark steel
    for y in range(40, 80, 10):
        for x in range(128):
            px[x, y] = (60, 64, 70, 255)
    fill(img, 0, 80, 128, 48, (226, 124, 40), 7)             # feed horn: orange
    fill(img, 0, 128, 128, 40, (150, 158, 170), 9)           # apex and first ring: darker, so the bowl reads as a bowl
    for y in range(128, 168, 6):
        for x in range(128):
            px[x, y] = (120, 128, 140, 255)
    for y in range(168, 208):                                # rim: red and white bands
        for x in range(128):
            red = (x // 6) % 2 == 0
            px[x, y] = shade((206, 52, 44) if red else (240, 240, 236), 0.94 + 0.12 * noise(x, y, 11)) + (255,)
    img.save(os.path.join(ASSETS, 'textures', 'entity', 'long_radar.png'))


def block_texture(name, painter):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    painter(img, img.load())
    img.save(os.path.join(ASSETS, 'textures', 'block', name + '.png'))


def paint_cabin(img, px):
    fill(img, 0, 0, 16, 16, (150, 154, 158), 11)
    for x in range(16):
        px[x, 0] = shade((150, 154, 158), 0.72) + (255,)
        px[x, 15] = shade((150, 154, 158), 0.72) + (255,)
    # a hatch with a hazard-striped frame and vent slits above it
    for y in range(5, 16):
        for x in range(4, 12):
            frame = x in (4, 11) or y == 5
            px[x, y] = ((214, 170, 70, 255) if (x + y) // 2 % 2 == 0 else (34, 35, 38, 255)) if frame else shade((92, 98, 106), 0.9 + 0.2 * noise(x, y, 4)) + (255,)
    px[10, 11] = (230, 230, 235, 255)
    for k in range(3):
        for x in range(3, 13):
            px[x, 1 + k * 1] = (60, 64, 70, 255) if k != 1 else px[x, 1 + k]


def paint_base(img, px):
    fill(img, 0, 0, 16, 16, (120, 124, 130), 13)
    for i in range(16):
        for p in ((i, 0), (i, 15), (0, i), (15, i)):
            px[p] = shade((120, 124, 130), 0.7) + (255,)


def paint_mast(img, px):
    for y in range(16):
        stripe = (y // 4) % 2 == 0
        base = (200, 48, 40) if stripe else (236, 236, 232)
        for x in range(16):
            px[x, y] = shade(base, 0.94 + 0.12 * noise(x, y, 17)) + (255,)


def paint_platform(img, px):
    fill(img, 0, 0, 16, 16, (58, 62, 68), 19)
    for i in range(0, 16, 3):
        for j in range(16):
            px[i, j] = (92, 98, 106, 255)
            px[j, i] = (92, 98, 106, 255)


def paint_dish(img, px):
    fill(img, 0, 0, 16, 16, (236, 239, 243), 23)
    for i in (0, 8):
        for j in range(16):
            px[i, j] = (176, 182, 190, 255)
            px[j, i] = (176, 182, 190, 255)


def paint_dish_inner(img, px):
    fill(img, 0, 0, 16, 16, (150, 158, 170), 29)
    for i in (0, 8):
        for j in range(16):
            px[i, j] = (120, 128, 140, 255)
            px[j, i] = (120, 128, 140, 255)


def paint_dish_rim(img, px):
    for y in range(16):
        for x in range(16):
            red = (x // 3) % 2 == 0
            px[x, y] = shade((206, 52, 44) if red else (240, 240, 236), 0.94 + 0.12 * noise(x, y, 31)) + (255,)


def paint_horn(img, px):
    fill(img, 0, 0, 16, 16, (226, 124, 40), 37)


def face(tex, uv=None):
    f = {'texture': '#' + tex}
    if uv:
        f['uv'] = uv
    return f


def cube(frm, to, tex, rotation=None):
    """Element with every face on the texture {tex} (a string) or {'up': ..., 'side': ..., 'down': ...}."""
    if isinstance(tex, str):
        tex = {'up': tex, 'side': tex, 'down': tex}
    e = {'from': [round(v, 4) for v in frm], 'to': [round(v, 4) for v in to], 'faces': {
        'north': face(tex['side']), 'south': face(tex['side']), 'east': face(tex['side']), 'west': face(tex['side']),
        'up': face(tex['up']), 'down': face(tex['down'])}}
    if rotation:
        e['rotation'] = rotation
    return e


def lower_elements():
    return [
        cube((1, 0, 1), (15, 2, 15), 'base'),
        cube((2, 2, 2), (14, 14, 14), 'cabin'),
        cube((1, 14, 1), (15, 16, 15), 'base'),
    ]


def upper_elements():
    els = []
    for x0 in (3, 11):
        for z0 in (3, 11):
            els.append(cube((x0, 0, z0), (x0 + 2, 14, z0 + 2), 'mast'))
    for y0 in (0, 6, 12):
        els.append(cube((5, y0, 3), (11, y0 + 1, 5), 'mast'))
        els.append(cube((5, y0, 11), (11, y0 + 1, 13), 'mast'))
        els.append(cube((3, y0, 5), (5, y0 + 1, 11), 'mast'))
        els.append(cube((11, y0, 5), (13, y0 + 1, 11), 'mast'))
    # 45 degree braces in every bay of every side (zigzag): bays are 6 wide and 6 high
    half = math.sqrt(72) / 2
    for bay, (cy, sign) in enumerate(((4.0, 1), (10.0, -1))):
        for side in range(4):
            s = sign if side % 2 == 0 else -sign
            t = 3.5 if side in (0, 1) else 11.5
            if side in (0, 1):        # plane x/y at z = 3.5 (north) or 11.5 (south)
                zc = 3.5 if side == 0 else 11.5
                els.append(cube((8 - half, cy - 0.5, zc - 0.5), (8 + half, cy + 0.5, zc + 0.5), 'mast',
                                {'origin': [8, cy, zc], 'axis': 'z', 'angle': 45 * s}))
            else:                     # plane z/y at x = 3.5 (west) or 11.5 (east)
                xc = 3.5 if side == 2 else 11.5
                els.append(cube((xc - 0.5, cy - 0.5, 8 - half), (xc + 0.5, cy + 0.5, 8 + half), 'mast',
                                {'origin': [xc, cy, 8], 'axis': 'x', 'angle': 45 * s}))
    els.append(cube((1, 14, 1), (15, 16, 15), {'up': 'platform', 'side': 'base', 'down': 'platform'}))
    return els


def write(rel, data):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


def block_model(elements):
    return {'parent': 'minecraft:block/block', 'textures': {
        'particle': f'{NS}:block/long_radar_cabin', 'cabin': f'{NS}:block/long_radar_cabin', 'base': f'{NS}:block/long_radar_base',
        'mast': f'{NS}:block/long_radar_mast', 'platform': f'{NS}:block/long_radar_platform', 'dish': f'{NS}:block/long_radar_dish',
        'dish_inner': f'{NS}:block/long_radar_dish_inner', 'dish_rim': f'{NS}:block/long_radar_dish_rim', 'horn': f'{NS}:block/long_radar_horn'},
        'elements': elements}


def item_model():
    """Tower plus a static dish in one model, shrunk by SCALE so it fits the 16 block units of an item."""
    els = lower_elements()
    for e in upper_elements():
        els.append(shift(e, 16))
    # the dish, in block coordinates: its pivot is PIVOT_Y above the top of the tower (y = 32), in the middle of the block
    py = 32 + PIVOT_Y
    tex_of_band = {INNER: 'dish_inner', DISH_BAND: 'dish', RIM: 'dish_rim'}
    rot = {'origin': [8, py, 8], 'axis': 'x', 'angle': TILT_DEG}
    for x, y, z, w, h, d, band in DISH:
        els.append(cube((8 + x, py + y, 8 + z), (8 + x + w, py + y + h, 8 + z + d), tex_of_band[band], dict(rot)))
    for x, y, z, w, h, d in FEED_ROD:
        els.append(cube((8 + x, py + y, 8 + z), (8 + x + w, py + y + h, 8 + z + d), 'platform', dict(rot)))
    for x, y, z, w, h, d in HORN:
        els.append(cube((8 + x, py + y, 8 + z), (8 + x + w, py + y + h, 8 + z + d), 'horn', dict(rot)))
    els.append(cube((6, 32, 6), (10, py, 10), 'platform'))
    top = max(e['to'][1] for e in els)
    scale = 27.0 / top
    out = []
    for e in els:
        out.append(scaled(e, scale))
    m = block_model(out)
    m['display'] = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, -3.2, 0], 'scale': [0.62, 0.62, 0.62]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.45, 0.45, 0.45]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, -1, 0], 'scale': [0.55, 0.55, 0.55]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.34, 0.34, 0.34]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
    }
    return m


def shift(e, dy):
    e = json.loads(json.dumps(e))
    e['from'][1] += dy
    e['to'][1] += dy
    if 'rotation' in e:
        e['rotation']['origin'][1] += dy
    return e


def scaled(e, s):
    e = json.loads(json.dumps(e))
    # shrink around the foot of the block's middle line, then keep the element inside the model
    for key in ('from', 'to'):
        e[key] = [round(8 + (v - 8) * s, 4) if i != 1 else round(v * s, 4) for i, v in enumerate(e[key])]
    if 'rotation' in e:
        o = e['rotation']['origin']
        e['rotation']['origin'] = [round(8 + (o[0] - 8) * s, 4), round(o[1] * s, 4), round(8 + (o[2] - 8) * s, 4)]
    return e


if __name__ == '__main__':
    entity_texture()
    for name, painter in (('long_radar_cabin', paint_cabin), ('long_radar_base', paint_base), ('long_radar_mast', paint_mast),
                          ('long_radar_platform', paint_platform), ('long_radar_dish', paint_dish), ('long_radar_dish_inner', paint_dish_inner),
                          ('long_radar_dish_rim', paint_dish_rim), ('long_radar_horn', paint_horn)):
        block_texture(name, painter)
    write('models/block/long_radar_lower.json', block_model(lower_elements()))
    write('models/block/long_radar_upper.json', block_model(upper_elements()))
    write('models/item/long_radar.json', item_model())
    write('blockstates/long_radar.json', {'variants': {
        'half=lower,alert=false': {'model': f'{NS}:block/long_radar_lower'},
        'half=lower,alert=true': {'model': f'{NS}:block/long_radar_lower'},
        'half=upper,alert=false': {'model': f'{NS}:block/long_radar_upper'},
        'half=upper,alert=true': {'model': f'{NS}:block/long_radar_upper'}}})
    write('items/long_radar.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/long_radar'}})
    print('ok')

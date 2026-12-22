#!/usr/bin/env python3
"""Everything the special forces need besides Java: textures, item models, recipes and language entries.

Standalone: python3 tools/gen_special_forces.py
Afterwards run tools/gen_recipe_advancements.py for the recipe-book unlocks.
The UVs of the extra gear (from y = 32 down) match client/SoldierModel.java.
"""
import json
import os
import random
import zlib

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'militarymod')
DATA = os.path.join(RES, 'data', 'militarymod')
NS = 'militarymod'

TEAMS = {'red': (208, 64, 64), 'blue': (64, 104, 216), 'green': (72, 184, 72), 'yellow': (224, 200, 48)}
ROLES = ('commando', 'breacher', 'heavy', 'railgunner')
SKIN = (214, 164, 126)
BLACK = (24, 25, 28)


def write_json(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(value, f, indent=2, ensure_ascii=False)
        f.write('\n')


def save(img, *parts):
    path = os.path.join(ASSETS, 'textures', *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# ---------------------------------------------------------------- soldier skins

def faces(u, v, w, h, d):
    """Texture rectangles (x0, y0, x1, y1) of a box."""
    return {
        'top': (u + d, v, u + d + w, v + d), 'bottom': (u + d + w, v, u + d + 2 * w, v + d),
        'right': (u, v + d, u + d, v + d + h), 'front': (u + d, v + d, u + d + w, v + d + h),
        'left': (u + d + w, v + d, u + 2 * d + w, v + d + h), 'back': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


class Skin:
    def __init__(self, seed):
        self.img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.rng = random.Random(seed)

    def rect(self, x0, y0, x1, y1, colour, noise=5):
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < 64 and 0 <= y < 64:
                    j = self.rng.randint(-noise, noise)
                    self.img.putpixel((x, y), tuple(max(0, min(255, c + j)) for c in colour) + (255,))

    def camo(self, box, base, dark):
        for x0, y0, x1, y1 in box.values():
            for y in range(y0, y1):
                for x in range(x0, x1):
                    patch = random.Random((x // 3) * 7919 + (y // 2) * 104729 + 11).random() < 0.4
                    self.rect(x, y, x + 1, y + 1, dark if patch else base, 4)

    def box(self, u, v, w, h, d, colour, noise=4, edge=None):
        for x0, y0, x1, y1 in faces(u, v, w, h, d).values():
            self.rect(x0, y0, x1, y1, colour, noise)
            if edge:
                self.rect(x0, y0, x1, y0 + 1, edge, 2)


STYLE = {
    # uniform, its dark patches, plate carrier, helmet
    'commando': ((46, 50, 46), (30, 33, 32), (34, 36, 34), (32, 34, 36)),
    'breacher': ((58, 60, 66), (40, 42, 48), (28, 29, 33), (44, 46, 52)),
    'heavy': ((62, 64, 44), (42, 44, 32), (50, 52, 40), (54, 58, 40)),
    'railgunner': ((48, 56, 70), (32, 38, 50), (30, 34, 44), (36, 42, 56)),
}


def soldier_skin(team, role):
    s = Skin(zlib.crc32((team + role).encode()))
    accent = TEAMS[team]
    uniform, dark, vest, helmet = STYLE[role]

    # head: a balaclava with only the eyes free
    for x0, y0, x1, y1 in faces(0, 0, 8, 8, 8).values():
        s.rect(x0, y0, x1, y1, BLACK, 3)
    fx0, fy0, _, _ = faces(0, 0, 8, 8, 8)['front']
    s.rect(fx0 + 1, fy0 + 3, fx0 + 7, fy0 + 5, SKIN, 4)
    s.rect(fx0 + 2, fy0 + 4, fx0 + 3, fy0 + 5, (30, 24, 20), 0)
    s.rect(fx0 + 5, fy0 + 4, fx0 + 6, fy0 + 5, (30, 24, 20), 0)

    # body with plate carrier, pouches, belt and team patch
    body = faces(16, 16, 8, 12, 4)
    s.camo(body, uniform, dark)
    bx0, by0, bx1, _ = body['front']
    s.rect(bx0, by0 + 1, bx1, by0 + 8, vest, 3)
    for px in (bx0 + 1, bx0 + 3, bx0 + 5):
        s.rect(px, by0 + 5, px + 2, by0 + 8, dark, 3)
        s.rect(px, by0 + 5, px + 2, by0 + 6, (110, 112, 100), 3)
    s.rect(bx0, by0 + 9, bx1, by0 + 10, (20, 18, 16), 2)
    s.rect(bx0 + 5, by0 + 2, bx0 + 7, by0 + 4, accent, 4)
    kx0, ky0, kx1, _ = body['back']
    s.rect(kx0, ky0 + 1, kx1, ky0 + 8, vest, 3)

    # arms: team armband and black gloves
    arm = faces(40, 16, 4, 12, 4)
    s.camo(arm, uniform, dark)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = arm[name]
        s.rect(x0, y0 + 2, x1, y0 + 4, accent, 4)
        s.rect(x0, y1 - 3, x1, y1, BLACK, 3)

    # legs: knee pads and boots
    leg = faces(0, 16, 4, 12, 4)
    s.camo(leg, uniform, dark)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = leg[name]
        s.rect(x0, y1 - 4, x1, y1, BLACK, 3)
        if name == 'front':
            s.rect(x0, y0 + 4, x1, y0 + 7, vest, 3)

    # helmet (the hat layer): covers the head down to above the eyes
    hat = faces(32, 0, 8, 8, 8)
    for name, (x0, y0, x1, y1) in hat.items():
        if name == 'bottom':
            continue
        deep = y1 if name == 'top' else y0 + (6 if name == 'back' else 3 if name == 'front' else 4)
        s.rect(x0, y0, x1, deep, helmet, 4)
    for name in ('right', 'left', 'back'):
        x0, y0, x1, _ = hat[name]
        s.rect(x0, y0 + 2, x1, y0 + 3, accent, 4)
    if role == 'heavy':
        # closed face shield with a narrow glowing slit
        x0, y0, x1, y1 = hat['front']
        s.rect(x0, y0 + 3, x1, y1, (30, 32, 34), 3)
        s.rect(x0 + 1, y0 + 4, x1 - 1, y0 + 5, (230, 150, 40), 8)

    # ---- extra gear, see client/SoldierModel.java
    s.box(0, 32, 2, 2, 3, (38, 40, 44), edge=(90, 94, 100))       # night vision tubes
    x0, y0, x1, y1 = faces(0, 32, 2, 2, 3)['front']
    s.rect(x0, y0, x1, y1, (110, 255, 120) if role == 'commando' else (90, 220, 255), 6)
    s.box(12, 32, 2, 2, 1, (26, 27, 30))                            # mount
    s.box(20, 32, 4, 3, 1, (40, 42, 46), edge=(80, 84, 90))         # gas mask
    x0, y0, _, _ = faces(20, 32, 4, 3, 1)['front']
    s.rect(x0 + 1, y0 + 1, x0 + 3, y0 + 3, (20, 20, 22), 2)
    s.box(32, 32, 5, 3, 5, vest, edge=(120, 122, 110))              # shoulder plates
    x0, y0, x1, y1 = faces(32, 32, 5, 3, 5)['top']
    s.rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, accent, 6)
    s.box(0, 40, 6, 8, 3, dark, edge=(100, 104, 92))                # backpack
    x0, y0, x1, y1 = faces(0, 40, 6, 8, 3)['back']
    s.rect(x0 + 1, y0 + 4, x1 - 1, y1 - 1, vest, 3)
    s.box(20, 40, 1, 7, 1, (30, 30, 32), 2)                         # antenna
    s.box(28, 40, 8, 9, 4, (54, 58, 42), edge=(130, 134, 110))      # ammunition box of the heavy
    x0, y0, x1, y1 = faces(28, 40, 8, 9, 4)['back']
    for px in range(x0 + 1, x1 - 1, 2):
        s.rect(px, y0 + 3, px + 1, y0 + 6, (214, 170, 70), 10)
    s.box(0, 56, 2, 2, 4, (30, 32, 36), edge=(90, 94, 100))         # scope eye of the railgunner
    x0, y0, x1, y1 = faces(0, 56, 2, 2, 4)['front']
    s.rect(x0, y0, x1, y1, (90, 220, 255), 6)
    return s.img


# ---------------------------------------------------------------- item sprites

PAL = {
    '.': (0, 0, 0, 0),
    'b': (16, 16, 18, 255), 'k': (34, 35, 38, 255), 'd': (58, 61, 66, 255), 'g': (92, 96, 102, 255),
    'l': (140, 145, 152, 255), 'L': (190, 194, 200, 255), 'w': (122, 80, 44, 255),
    'o': (96, 106, 56, 255), 'O': (64, 74, 38, 255), 'y': (214, 170, 70, 255), 'Y': (156, 116, 40, 255),
    'r': (180, 44, 40, 255), 's': (210, 212, 216, 255), 'e': (70, 140, 200, 255), 'c': (120, 230, 255, 255),
    'G': (110, 220, 100, 255), 'f': (240, 140, 40, 255),
}

SPRITES = {
    'special_carbine': [
        "................",
        "................",
        "................",
        "................",
        "......kkk.......",
        "......krk.......",
        "..kkkkkkkkkkkkkk",
        "kkkdddddddkbbbbk",
        "kdkggggggdkkkkkk",
        "kkkdddkkkkk.....",
        "kk..kdk.kk......",
        "....kk..kk......",
        "........kk......",
        "................",
        "................",
        "................",
    ],
    'minigun': [
        "................",
        "................",
        ".....kkkk.......",
        "....k....k......",
        "..kkkkkkkkkkkkk.",
        "..kddddkllllllk.",
        ".kkdggdkkkkkkkk.",
        "kkkdggdkllllllk.",
        "kkkddddkkkkkkkk.",
        ".kkkkkkkllllllk.",
        "..kyyYkkkkkkkkk.",
        "..kyYyk.kk......",
        "...kkk..kk......",
        "................",
        "................",
        "................",
    ],
    'railgun': [
        "................",
        "................",
        "................",
        "......kkkk......",
        "......kcek......",
        "..kkkkkkkkkkkkkk",
        "kkkdddkllckllckl",
        "kdkggdkccccccccc",
        "kkkdddkllckllckl",
        "kkk.kkkkkkkkkkkk",
        "kk..kdk..kk.....",
        "....kk...kk.....",
        "................",
        "................",
        "................",
        "................",
    ],
    'grenade_launcher': [
        "................",
        "................",
        "................",
        "......kk........",
        "....kkkkkk......",
        "...koooookkkkkkk",
        "kkkkoOoOokddddlk",
        "kwwkoooookddddlk",
        "kwwkoOoOokkkkkkk",
        "kwk.koooookk....",
        "kk...kkkkkok....",
        ".....kk..kk.....",
        "....kk..........",
        "................",
        "................",
        "................",
    ],
    'flashbang': [
        "................",
        ".F......F.......",
        "......kk....F...",
        "..F..ksskk......",
        ".....kkkk.k.....",
        "....kkkkkk.k....",
        "....klLLlk.k....",
        "....kbllbk......",
        "....klLLlk......",
        ".F..kbllbk...F..",
        "....klLLlk......",
        "....kcccck......",
        "....klLLlk......",
        "....kkkkkk......",
        "..F.......F.....",
        "................",
    ],
    'riot_shield': [
        "................",
        "...kkkkkkkkkk...",
        "..kddddddddddk..",
        "..kdkkkkkkkkdk..",
        "..kdkeeeccekdk..",
        "..kdkeeccee kdk.",
        "..kdkkkkkkkkdk..",
        "..kddddddddddk..",
        "..kdsdssdsdsdk..",
        "..kddddddddddk..",
        "..kddddddddddk..",
        "..kddddddddddk..",
        "..kddddddddddk..",
        "...kddddddddk...",
        "....kkkkkkkk....",
        "................",
    ],
    'minigun_belt': [
        "................",
        "................",
        "..kkkkkkkkkkk...",
        ".kooooooooooOk..",
        ".koOOOOOOOOoOk..",
        ".kooooooooooOk..",
        ".koooyyyyoooOk..",
        ".kooooooooooOk..",
        ".kkkkkkkkkkkkk..",
        ".....yk.yk.yk...",
        "......yk.yk.yk..",
        "......Yk.Yk.Yk..",
        "................",
        "................",
        "................",
        "................",
    ],
    'railgun_slug': [
        "................",
        "............kk..",
        "...........ksLk.",
        "..........ksLlk.",
        ".........kccck..",
        "........ksLlk...",
        ".......ksLlk....",
        "......kccck.....",
        ".....ksLlk......",
        "....ksLlk.......",
        "...kccck........",
        "..kyYYk.........",
        "..kYyk..........",
        "...kk...........",
        "................",
        "................",
    ],
    'strike_team_call': [
        "..........k.....",
        "..........k.....",
        "....rrrr..k.....",
        "..rrsrrsrrk.....",
        ".rsrrsrrsrrk....",
        ".r.k..k..k.r....",
        "....kkkkkkkk....",
        "....kOOOOOOk....",
        "....kOGGGGOk....",
        "....kOGkGkOk....",
        "....kOOOOOOk....",
        "....kObObObk....",
        "....kOOOOOOk....",
        "....kOrrOykk....",
        "....kkkkkkkk....",
        "................",
    ],
}
PAL['F'] = (255, 250, 200, 255)


def sprite(rows):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    assert len(rows) == 16
    for y, row in enumerate(rows):
        row = row.replace(' ', '')
        row = (row + '.' * 16)[:16]
        for x, ch in enumerate(row):
            img.putpixel((x, y), PAL[ch])
    return img


def unit_icon(role):
    rng = random.Random(zlib.crc32(role.encode()))
    uniform, _, vest, helmet = STYLE[role]
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))

    def rect(x0, y0, x1, y1, c, noise=4):
        for y in range(y0, y1):
            for x in range(x0, x1):
                j = rng.randint(-noise, noise)
                img.putpixel((x, y), tuple(max(0, min(255, v + j)) for v in c) + (255,))

    for y in range(1, 7):
        half = 3 + (y >= 3) + (y >= 5)
        rect(8 - half, y, 8 + half, y + 1, tuple(min(255, v + 26) for v in helmet))
    rect(3, 6, 13, 7, helmet)
    rect(4, 7, 12, 12, BLACK)
    rect(5, 8, 11, 10, SKIN)
    if role == 'commando':          # night vision
        rect(4, 7, 7, 10, (20, 20, 22))
        rect(9, 7, 12, 10, (20, 20, 22))
        rect(5, 8, 6, 9, (110, 255, 120), 0)
        rect(10, 8, 11, 9, (110, 255, 120), 0)
    elif role == 'breacher':        # gas mask
        rect(6, 8, 7, 9, (30, 24, 20), 0)
        rect(9, 8, 10, 9, (30, 24, 20), 0)
        rect(6, 10, 10, 12, (90, 94, 100))
    elif role == 'heavy':           # face shield
        rect(4, 7, 12, 11, (34, 36, 38))
        rect(5, 8, 11, 9, (240, 160, 40), 6)
    else:                           # scope over one eye
        rect(6, 8, 7, 9, (30, 24, 20), 0)
        rect(9, 7, 13, 10, (28, 30, 36))
        rect(10, 8, 12, 9, (90, 220, 255), 0)
    rect(2, 12, 14, 16, tuple(min(255, v + 18) for v in uniform))
    rect(5, 12, 11, 16, vest)
    # a gold star marks the special forces
    for x, y in ((13, 1), (12, 2), (13, 2), (14, 2), (13, 3)):
        img.putpixel((x, y), (250, 210, 80, 255))
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3] == 0:
                if any(0 <= x + dx < 16 and 0 <= y + dy < 16 and img.getpixel((x + dx, y + dy))[3]
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    out.putpixel((x, y), (14, 14, 16, 255))
    return out


def shield_texture():
    """32x32: the front plate with the window (left half 16x32) and the back (right half)."""
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    rng = random.Random(7)

    def rect(x0, y0, x1, y1, c, noise=3):
        for y in range(y0, y1):
            for x in range(x0, x1):
                j = rng.randint(-noise, noise)
                img.putpixel((x, y), tuple(max(0, min(255, v + j)) for v in c) + (255,))

    rect(0, 0, 32, 32, (44, 47, 52))
    for x0 in (0, 16):
        rect(x0, 0, x0 + 16, 1, (90, 94, 102))
        rect(x0, 0, x0 + 1, 32, (90, 94, 102))
        rect(x0 + 15, 0, x0 + 16, 32, (24, 26, 30))
        rect(x0, 31, x0 + 16, 32, (24, 26, 30))
    rect(2, 3, 14, 9, (16, 18, 22))
    rect(3, 4, 13, 8, (80, 150, 200), 8)
    rect(4, 4, 6, 5, (190, 230, 250), 4)
    for x in (2, 13):
        for y in (12, 20, 28):
            rect(x, y, x + 1, y + 1, (170, 174, 180), 0)
    rect(4, 14, 12, 17, (200, 202, 206), 6)     # white lettering block
    rect(20, 12, 28, 14, (20, 20, 22))          # grip
    rect(22, 14, 26, 24, (20, 20, 22))
    return img


# ---------------------------------------------------------------- models

def flat(name, parent='minecraft:item/generated'):
    write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'),
               {'parent': parent, 'textures': {'layer0': f'{NS}:item/{name}'}})
    write_json(os.path.join(ASSETS, 'items', name + '.json'),
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}})


def shield_models():
    """A curved plate with a window: a middle and two side pieces angled back."""
    def face(u0, u1):
        return {'uv': [u0, 0, u1, 16], 'texture': '#t'}

    def plate(x0, x1, z0, u0, u1):
        return {'from': [x0, -6, z0], 'to': [x1, 20, z0 + 1], 'faces': {
            'north': face(u0, u1), 'south': face(8, 16), 'east': face(7.5, 8), 'west': face(0, 0.5),
            'up': {'uv': [0, 0, 8, 0.5], 'texture': '#t'}, 'down': {'uv': [0, 15.5, 8, 16], 'texture': '#t'}}}

    elements = [plate(4, 12, 6, 2, 6), plate(1, 4, 7, 6, 8), plate(12, 15, 7, 0, 2)]
    base = {'textures': {'t': f'{NS}:item/riot_shield_model', 'particle': f'{NS}:item/riot_shield_model'},
            'elements': elements, 'gui_light': 'front'}
    # in the third person the hand's frame lies flat (model up points forward): 90 degrees about x stands the plate up
    held = {
        'thirdperson_righthand': {'rotation': [90, 0, 0], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]},
        'thirdperson_lefthand': {'rotation': [90, 0, 0], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]},
        'firstperson_righthand': {'rotation': [0, -10, 0], 'translation': [3, -3, -2], 'scale': [0.7, 0.7, 0.7]},
        # the game mirrors the left hand itself
        'firstperson_lefthand': {'rotation': [0, -10, 0], 'translation': [3, -3, -2], 'scale': [0.7, 0.7, 0.7]},
        'ground': {'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
    }
    write_json(os.path.join(ASSETS, 'models', 'item', 'riot_shield_held.json'), dict(base, display=held))
    raised = dict(held,
                  firstperson_righthand={'rotation': [0, 0, 0], 'translation': [-4, 0, -2], 'scale': [0.75, 0.75, 0.75]},
                  firstperson_lefthand={'rotation': [0, 0, 0], 'translation': [-4, 0, -2], 'scale': [0.75, 0.75, 0.75]},
                  thirdperson_righthand={'rotation': [45, 30, 0], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]},
                  thirdperson_lefthand={'rotation': [45, 30, 0], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]})
    write_json(os.path.join(ASSETS, 'models', 'item', 'riot_shield_blocking.json'), dict(base, display=raised))
    write_json(os.path.join(ASSETS, 'models', 'item', 'riot_shield.json'),
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/riot_shield'}})
    model = lambda name: {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
    # flat icon in the inventory, the plate in the hand, raised while blocking
    write_json(os.path.join(ASSETS, 'items', 'riot_shield.json'), {'model': {
        'type': 'minecraft:select', 'property': 'minecraft:display_context',
        'cases': [{'when': ['gui', 'fixed'], 'model': model('riot_shield')}],
        'fallback': {'type': 'minecraft:condition', 'property': 'minecraft:using_item',
                     'on_true': model('riot_shield_blocking'), 'on_false': model('riot_shield_held')}}})


# ---------------------------------------------------------------- recipes

def mod(name):
    return name if ':' in name else f'{NS}:{name}'


def shaped(name, pattern, key, count=1):
    write_json(os.path.join(DATA, 'recipe', name + '.json'), {
        'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'key': {k: mod(v) for k, v in key.items()},
        'pattern': pattern, 'result': {'id': mod(name), 'count': count}})


def shapeless(name, ingredients, count=1):
    write_json(os.path.join(DATA, 'recipe', name + '.json'), {
        'type': 'minecraft:crafting_shapeless', 'category': 'equipment', 'ingredients': [mod(i) for i in ingredients],
        'result': {'id': mod(name), 'count': count}})


def recipes():
    S, E = 'steel_ingot', 'electronics'
    I, D = 'minecraft:iron_ingot', 'minecraft:diamond'
    shapeless('special_carbine', ['assault_rifle', E, I])
    shaped('minigun', ['BBS', 'BME', ' S '], {'B': 'gun_barrel', 'M': 'gun_mechanism', 'S': S, 'E': E})
    shaped('minigun_belt', ['SSS', 'I I', 'SSS'], {'S': S, 'I': I})
    shaped('railgun', ['EDE', 'BBM', 'S S'], {'E': E, 'D': D, 'B': 'gun_barrel', 'M': 'gun_mechanism', 'S': S})
    shaped('railgun_slug', [' I ', 'CRC', ' I '], {'I': I, 'C': 'minecraft:copper_ingot', 'R': 'minecraft:redstone'}, 4)
    shaped('grenade_launcher', ['SBB', 'SMS', 'S  '], {'S': S, 'B': 'gun_barrel', 'M': 'gun_mechanism'})
    shaped('flashbang', [' S ', 'LGL', ' S '], {'S': S, 'L': 'minecraft:glowstone_dust', 'G': 'minecraft:gunpowder'}, 2)
    shaped('riot_shield', ['SGS', 'SSS', ' S '], {'S': S, 'G': 'minecraft:glass_pane'})
    # special forces: an ordinary recruit, their weapon and something on top
    shapeless('soldier_commando', ['soldier_rifleman', 'special_carbine', D])
    shapeless('soldier_breacher', ['soldier_rifleman', 'shotgun', 'riot_shield', 'flashbang'])
    shapeless('soldier_heavy', ['soldier_gunner', 'minigun', 'minecraft:iron_block'])
    shapeless('soldier_railgunner', ['soldier_sniper', 'railgun'])
    shapeless('strike_team_call', ['soldier_commando', 'soldier_breacher', 'soldier_heavy', 'soldier_railgunner',
                                   'parachute_pack', E])


# ---------------------------------------------------------------- language

LANG = {
    'item.militarymod.soldier_commando': ('Special Forces: Commando', 'Spezialeinheit: Kommandosoldat'),
    'item.militarymod.soldier_breacher': ('Special Forces: Breacher', 'Spezialeinheit: Brecher'),
    'item.militarymod.soldier_heavy': ('Special Forces: Heavy Gunner', 'Spezialeinheit: Minigun-Schütze'),
    'item.militarymod.soldier_railgunner': ('Special Forces: Railgunner', 'Spezialeinheit: Railgun-Schütze'),
    'item.militarymod.strike_team_call': ('Strike Team Radio Call', 'Einsatzfunk: Spezialtrupp'),
    'item.militarymod.special_carbine': ('Suppressed Carbine', 'Kommandokarabiner (Schalldämpfer)'),
    'item.militarymod.minigun': ('Minigun', 'Minigun'),
    'item.militarymod.minigun_belt': ('Minigun Ammo Box', 'Minigun-Munitionskasten'),
    'item.militarymod.railgun': ('Railgun', 'Railgun'),
    'item.militarymod.railgun_slug': ('Railgun Slug', 'Railgun-Geschoss'),
    'item.militarymod.grenade_launcher': ('Grenade Launcher', 'Granatwerfer'),
    'item.militarymod.flashbang': ('Flashbang', 'Blendgranate'),
    'item.militarymod.riot_shield': ('Ballistic Shield', 'Einsatzschild'),
    'entity.militarymod.flashbang': ('Flashbang', 'Blendgranate'),
    'entity.militarymod.launched_grenade': ('Grenade', 'Granate'),
    'entity.militarymod.soldier.commando': ('Commando', 'Kommandosoldat'),
    'entity.militarymod.soldier.breacher': ('Breacher', 'Brecher'),
    'entity.militarymod.soldier.heavy': ('Heavy Gunner', 'Minigun-Schütze'),
    'entity.militarymod.soldier.railgunner': ('Railgunner', 'Railgun-Schütze'),
    'message.militarymod.objective_secured': ('Objective secured at %s %s %s – your special forces are holding it',
                                              'Ziel gesichert bei %s %s %s – dein Spezialtrupp hält die Stellung'),
    'message.militarymod.team_drop_no_target': ('No target: look at the ground or carry a marked target memory',
                                             'Kein Ziel: auf den Boden schauen oder einen Zielspeicher mit Ziel dabeihaben'),
    'message.militarymod.team_drop_too_far': ('Too far away to jump there – get closer',
                                           'Zu weit weg zum Abspringen – geh näher ran'),
    'message.militarymod.team_drop_inbound': ('Strike team inbound: %s soldiers to %s %s %s',
                                           'Spezialtrupp im Anflug: %s Soldaten nach %s %s %s'),
    'tooltip.militarymod.soldier.commando.brief': ('Elite rifleman with a grenade launcher', 'Elite-Schütze mit Granatwerfer'),
    'tooltip.militarymod.soldier.commando': ('Suppressed carbine up to 56 blocks, lobs grenades into groups and at vehicles',
                                             'Kommandokarabiner bis 56 Blöcke, schießt Granaten in Gruppen und auf Fahrzeuge'),
    'tooltip.militarymod.soldier.breacher.brief': ('Shield, shotgun, flashbangs', 'Schild, Schrotflinte, Blendgranaten'),
    'tooltip.militarymod.soldier.breacher': ('Leads the way: blocks fire from the front and blows holes through walls on an assault',
                                             'Geht voran: fängt Beschuss von vorn ab und sprengt beim Stürmen Löcher in Wände'),
    'tooltip.militarymod.soldier.heavy.brief': ('Armoured minigun gunner', 'Gepanzerter Minigun-Schütze'),
    'tooltip.militarymod.soldier.heavy': ('Very tough and slow; his fire pins foes down',
                                          'Sehr zäh und langsam; sein Feuer nagelt Gegner fest'),
    'tooltip.militarymod.soldier.railgunner.brief': ('Railgun against armour', 'Railgun gegen Panzerung'),
    'tooltip.militarymod.soldier.railgunner': ('One shot goes through a whole line, double damage to vehicles, up to 80 blocks',
                                               'Ein Schuss durchschlägt eine ganze Reihe, doppelter Schaden gegen Fahrzeuge, bis 80 Blöcke'),
    'tooltip.militarymod.strike_team_call.brief': ('Drops six special forces on your target', 'Wirft sechs Elitesoldaten über dem Ziel ab'),
    'tooltip.militarymod.strike_team_call1': ('Right-click a place (up to 192 blocks) or, looking at the sky, use your target memory',
                                              'Rechtsklick auf einen Ort (bis 192 Blöcke) oder, in den Himmel schauend, Ziel vom Zielspeicher'),
    'tooltip.militarymod.strike_team_call2': ('2 commandos, 2 breachers, 1 heavy and 1 railgunner parachute in',
                                              '2 Kommandosoldaten, 2 Brecher, 1 Minigun- und 1 Railgun-Schütze springen ab'),
    'tooltip.militarymod.strike_team_call3': ('They storm the place, clear it and then hold it',
                                              'Sie stürmen den Ort, säubern ihn und halten ihn dann'),
    'tooltip.militarymod.special_carbine.brief': ('Accurate and quiet', 'Präzise und leise'),
    'tooltip.militarymod.minigun.brief': ('Spins up, then fires 20 rounds a second', 'Läuft an, dann 20 Schuss pro Sekunde'),
    'tooltip.militarymod.railgun.brief': ('Goes through a whole line of foes', 'Durchschlägt eine ganze Reihe Gegner'),
    'tooltip.militarymod.grenade_launcher.brief': ('Six grenades, explode on impact', 'Sechs Granaten, explodieren beim Aufschlag'),
    'tooltip.militarymod.flashbang.brief': ('Blinds and stuns foes', 'Blendet und lähmt Gegner'),
    'tooltip.militarymod.flashbang1': ('Whoever sees the flash within 9 blocks stops fighting for a moment; your team is spared',
                                       'Wer den Blitz im Umkreis von 9 Blöcken sieht, kämpft kurz nicht mehr; dein Team bleibt verschont'),
    'tooltip.militarymod.riot_shield.brief': ('Blocks bullets from the front', 'Fängt Beschuss von vorn ab'),
    'tooltip.militarymod.riot_shield1': ('Off hand or main hand, hold right-click to raise it',
                                         'In Haupt- oder Nebenhand, Rechtsklick halten zum Hochnehmen'),
}


def language():
    for index, code in enumerate(('en_us', 'de_de')):
        path = os.path.join(ASSETS, 'lang', code + '.json')
        with open(path, encoding='utf-8') as f:
            lang = json.load(f)
        for key, value in LANG.items():
            lang[key] = value[index]
        write_json(path, lang)


def main():
    for team in TEAMS:
        for role in ROLES:
            save(soldier_skin(team, role), 'entity', 'soldier', f'{team}_{role}.png')
    for role in ROLES:
        save(unit_icon(role), 'item', f'soldier_{role}.png')
        flat('soldier_' + role)
    for name, rows in SPRITES.items():
        save(sprite(rows), 'item', name + '.png')
    for name in ('special_carbine', 'minigun', 'railgun', 'grenade_launcher'):
        flat(name, f'{NS}:item/gun')
    for name in ('flashbang', 'minigun_belt', 'railgun_slug', 'strike_team_call'):
        flat(name)
    save(shield_texture(), 'item', 'riot_shield_model.png')
    shield_models()
    recipes()
    language()


if __name__ == '__main__':
    main()

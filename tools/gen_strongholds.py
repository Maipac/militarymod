#!/usr/bin/env python3
"""Everything the enemy strongholds need besides Java: the general's skin, his medal, the vault loot and language entries.

Standalone: python3 tools/gen_strongholds.py
"""
import json
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'militarymod')
DATA = os.path.join(RES, 'data', 'militarymod')
NS = 'militarymod'


def write_json(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(value, f, indent=2, ensure_ascii=False)
        f.write('\n')


def save(img, *parts):
    path = os.path.join(ASSETS, 'textures', *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# ---------------------------------------------------------------- the general

COAT = (38, 40, 46)
COAT_DARK = (28, 29, 34)
RED = (168, 34, 34)
GOLD = (224, 180, 58)
SKIN = (206, 156, 118)
HAIR = (168, 168, 170)
BOOT = (18, 18, 20)


def faces(u, v, w, h, d):
    """Texture rectangles (x0, y0, x1, y1) of a box."""
    return {
        'top': (u + d, v, u + d + w, v + d), 'bottom': (u + d + w, v, u + d + 2 * w, v + d),
        'right': (u, v + d, u + d, v + d + h), 'front': (u + d, v + d, u + d + w, v + d + h),
        'left': (u + d + w, v + d, u + 2 * d + w, v + d + h), 'back': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def general_skin():
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    rng = random.Random(1945)

    def rect(x0, y0, x1, y1, colour, noise=4):
        for y in range(y0, y1):
            for x in range(x0, x1):
                if 0 <= x < 64 and 0 <= y < 64:
                    j = rng.randint(-noise, noise)
                    img.putpixel((x, y), tuple(max(0, min(255, c + j)) for c in colour) + (255,))

    def whole(box, colour, noise=4):
        for area in box.values():
            rect(*area, colour, noise)

    # head: grey hair, heavy brows, a moustache and a scar over the left eye
    head = faces(0, 0, 8, 8, 8)
    whole(head, SKIN)
    rect(*head['top'], HAIR, 6)
    for name in ('right', 'left', 'back'):
        x0, y0, x1, y1 = head[name]
        rect(x0, y0, x1, y0 + (6 if name == 'back' else 3), HAIR, 6)
    fx, fy, _, _ = head['front']
    rect(fx, fy, fx + 8, fy + 2, HAIR, 6)
    rect(fx + 1, fy + 3, fx + 3, fy + 4, (90, 88, 88), 3)
    rect(fx + 5, fy + 3, fx + 7, fy + 4, (90, 88, 88), 3)
    for eye in (fx + 1, fx + 5):
        rect(eye, fy + 4, eye + 2, fy + 5, (228, 228, 228), 0)
        rect(eye + 1, fy + 4, eye + 2, fy + 5, (40, 34, 30), 0)
    for dy in (2, 3, 5):
        rect(fx + 6, fy + dy, fx + 7, fy + dy + 1, (150, 82, 72), 2)
    rect(fx + 2, fy + 6, fx + 6, fy + 7, (112, 108, 106), 6)
    rect(fx + 3, fy + 7, fx + 5, fy + 8, (130, 80, 70), 2)

    # peaked cap (the hat layer): dark top, red band, golden badge, black peak
    hat = faces(32, 0, 8, 8, 8)
    rect(*hat['top'], COAT_DARK)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, _ = hat[name]
        rect(x0, y0, x1, y0 + 1, COAT_DARK)
        rect(x0, y0 + 1, x1, y0 + 2, RED, 5)
    x0, y0, x1, _ = hat['front']
    rect(x0 + 3, y0, x0 + 5, y0 + 2, GOLD, 8)
    rect(x0, y0 + 2, x1, y0 + 3, BOOT, 3)

    # coat: red collar tabs, two rows of golden buttons, medals, a red sash and a belt
    body = faces(16, 16, 8, 12, 4)
    whole(body, COAT)
    bx, by, bx1, _ = body['front']
    rect(bx, by, bx + 3, by + 1, RED, 5)
    rect(bx + 5, by, bx + 8, by + 1, RED, 5)
    rect(bx + 3, by, bx + 5, by + 1, (222, 222, 218), 2)
    for dy in (2, 4, 6, 8):
        rect(bx + 2, by + dy, bx + 3, by + dy + 1, GOLD, 8)
        rect(bx + 5, by + dy, bx + 6, by + dy + 1, GOLD, 8)
    for i, colour in enumerate(((200, 50, 50), (60, 110, 200), (230, 230, 230))):
        rect(bx + 5 + i, by + 3, bx + 6 + i, by + 4, colour, 4)
    rect(bx + 6, by + 4, bx + 7, by + 5, GOLD, 8)
    for i in range(8):
        rect(bx + i, by + 1 + i, bx + i + 1, by + 3 + i, RED, 5)
    rect(bx, by + 9, bx1, by + 10, BOOT, 2)
    rect(bx + 3, by + 9, bx + 5, by + 10, GOLD, 8)
    kx, ky, kx1, _ = body['back']
    rect(kx, ky + 9, kx1, ky + 10, BOOT, 2)
    rect(kx + 3, ky + 10, kx + 4, ky + 12, COAT_DARK)

    # arms: rank stripes at the cuffs and black gloves
    arm = faces(40, 16, 4, 12, 4)
    whole(arm, COAT)
    rect(*arm['top'], GOLD, 10)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = arm[name]
        rect(x0, y0, x1, y0 + 1, GOLD, 10)
        rect(x0, y1 - 5, x1, y1 - 4, GOLD, 10)
        rect(x0, y1 - 3, x1, y1, BOOT, 3)

    # legs: red stripe down the side and high boots
    leg = faces(0, 16, 4, 12, 4)
    whole(leg, COAT_DARK)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = leg[name]
        if name in ('right', 'left'):
            rect(x0 + 1, y0, x0 + 2, y1 - 5, RED, 5)
        rect(x0, y1 - 5, x1, y1, BOOT, 3)
        rect(x0, y1 - 5, x1, y1 - 4, (60, 60, 66), 3)

    # golden epaulettes: the shoulder plates of client/SoldierModel.java
    plate = faces(32, 32, 5, 3, 5)
    whole(plate, COAT)
    rect(*plate['top'], GOLD, 14)
    x0, y0, x1, y1 = plate['top']
    rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, RED, 5)
    for name in ('right', 'front', 'left', 'back'):
        x0, _, x1, y1 = plate[name]
        for x in range(x0, x1):
            rect(x, y1 - 1, x + 1, y1, GOLD if x % 2 == 0 else COAT_DARK, 8)
    save(img, 'entity', 'soldier', 'general.png')


# ---------------------------------------------------------------- the medal

PAL = {'.': (0, 0, 0, 0), 'k': (40, 24, 8, 255), 'r': (176, 36, 36, 255), 'R': (120, 20, 24, 255),
       'w': (232, 232, 228, 255), 'y': (240, 196, 66, 255), 'Y': (178, 128, 36, 255), 'L': (255, 236, 150, 255)}

MEDAL = [
    "....RrwwrR......",
    "....RrwwrR......",
    "....RrwwrR......",
    ".....RrrR.......",
    ".....kYYk.......",
    "......kk........",
    "......kyk.......",
    ".....kyLyk......",
    ".kkkkkyLykkkkk..",
    ".kyyyyLLLyyyyk..",
    "..kYyyyLyyyYk...",
    "...kYyyyyyYk....",
    "...kyyyYyyyk....",
    "..kyyYk.kYyyk...",
    "..kYk.....kYk...",
    "..kk.......kk...",
]


def medal():
    img = Image.new('RGBA', (16, 16))
    for y, row in enumerate(MEDAL):
        for x, c in enumerate(row):
            img.putpixel((x, y), PAL[c])
    save(img, 'item', 'general_medal.png')
    write_json(os.path.join(ASSETS, 'items', 'general_medal.json'),
               {'model': {'type': 'minecraft:model', 'model': NS + ':item/general_medal'}})
    write_json(os.path.join(ASSETS, 'models', 'item', 'general_medal.json'),
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/general_medal'}})


# ---------------------------------------------------------------- the vault

def entry(name, weight, low=1, high=1):
    e = {'type': 'minecraft:item', 'name': name, 'weight': weight}
    if high > 1:
        e['functions'] = [{'function': 'minecraft:set_count',
                           'count': {'type': 'minecraft:uniform', 'min': low, 'max': high}}]
    return e


def pool(low, high, entries):
    return {'rolls': {'type': 'minecraft:uniform', 'min': low, 'max': high}, 'bonus_rolls': 0, 'entries': entries}


def loot():
    write_json(os.path.join(DATA, 'loot_table', 'chests', 'stronghold_vault.json'), {
        'type': 'minecraft:chest',
        'random_sequence': NS + ':chests/stronghold_vault',
        'pools': [
            pool(5, 8, [
                entry('minecraft:iron_ingot', 8, 8, 24),
                entry('minecraft:gold_ingot', 8, 6, 16),
                entry('minecraft:diamond', 5, 2, 6),
                entry('minecraft:emerald', 4, 4, 10),
                entry('minecraft:golden_apple', 4, 1, 3),
                entry('minecraft:ancient_debris', 1, 1, 2),
                entry(NS + ':steel_ingot', 8, 8, 24),
                entry(NS + ':electronics', 5, 2, 6),
            ]),
            pool(5, 8, [
                entry(NS + ':bullet_556', 8, 32, 64),
                entry(NS + ':bullet_50bmg', 7, 16, 32),
                entry(NS + ':rocket', 5, 4, 10),
                entry(NS + ':guided_missile', 4, 2, 5),
                entry(NS + ':railgun_slug', 3, 4, 8),
                entry(NS + ':tank_shell', 4, 4, 10),
                entry(NS + ':grenade', 5, 4, 10),
            ]),
            pool(1, 2, [
                entry(NS + ':grenade_launcher', 3),
                entry(NS + ':minigun', 3),
                entry(NS + ':riot_shield', 3),
                entry(NS + ':artillery_radio', 2),
                entry(NS + ':strike_team_call', 3),
                entry(NS + ':cruise_missile', 2),
            ]),
        ],
    })


# ---------------------------------------------------------------- language

LANG = {
    # key: (en_us, de_de)
    'entity.militarymod.general': ('General', 'General'),
    'entity.militarymod.general.named': ('General %s', 'General %s'),
    'item.militarymod.general_medal': ("General's Medal", 'Generalsorden'),
    'item.militarymod.general_medal.lore': ('Taken from General %1$s of %2$s', 'Erbeutet von General %1$s, %2$s'),
    'place.militarymod.stronghold': ('Stronghold', 'Hochburg'),
    'site.militarymod.stronghold': ('Enemy stronghold', 'Feindliche Hochburg'),
    'screen.militarymod.map.legend.stronghold': ('Stronghold', 'Hochburg'),
    'message.militarymod.stronghold_enter': ('General %s reigns here', 'Hier herrscht General %s'),
    'message.militarymod.stronghold_general': ('%1$s: defeat General %2$s first!', '%1$s: Erst General %2$s besiegen!'),
    'message.militarymod.general_bar': ('General %1$s of %2$s', 'General %1$s, Hochburg %2$s'),
    'message.militarymod.general_volley': ('%s: "Grenades!"', '%s: "Granaten!"'),
    'message.militarymod.general_strike': ('%s: "Fire on their position!" Get out of the ring!',
                                           '%s: "Feuer auf die Stellung!" Raus aus dem Ring!'),
    'message.militarymod.general_reinforce': ('%s: "Guards, to me!"', '%s: "Wachen, zu mir!"'),
    'message.militarymod.general_fallen': ('General %1$s of %2$s has been defeated by %3$s!',
                                           'General %1$s (Hochburg %2$s) wurde von %3$s besiegt!'),
    'message.militarymod.general_unknown': ('unknown hands', 'unbekannter Hand'),
    'message.militarymod.general_defeated': ('General %s is defeated', 'General %s ist besiegt'),
    'message.militarymod.general_take_post': ('Hold the command post to take the stronghold',
                                              'Halte den Kommandoposten, um die Hochburg einzunehmen'),
}


def language():
    for index, code in enumerate(('en_us', 'de_de')):
        path = os.path.join(ASSETS, 'lang', code + '.json')
        with open(path, encoding='utf-8') as f:
            lang = json.load(f)
        for key, value in LANG.items():
            lang[key] = value[index]
        write_json(path, lang)


if __name__ == '__main__':
    general_skin()
    medal()
    loot()
    language()

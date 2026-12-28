#!/usr/bin/env python3
"""Textures of the protective gear: the four item sprites, the skin of the worn gear and the night vision overlay.

Standalone: python3 tools/gen_protective_gear.py  (needs Pillow)
The boxes on the gear skin match client/GearModel.java.
"""
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEXTURES = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures')

OLIVE = (88, 96, 60)
OLIVE_DARK = (66, 72, 46)
OLIVE_LIGHT = (112, 120, 78)
VEST = (74, 78, 54)
VEST_DARK = (50, 53, 38)
WEBBING = (30, 31, 28)
BLACK = (28, 30, 34)
METAL = (62, 66, 74)
LENS = (120, 255, 130)


def save(img, *parts):
    path = os.path.join(TEXTURES, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print('ok', os.path.normpath(path))


# ---------------------------------------------------------------- the skin of the worn gear

def faces(u, v, w, h, d):
    """Texture rectangles (x0, y0, x1, y1) of a box."""
    return {
        'top': (u + d, v, u + d + w, v + d), 'bottom': (u + d + w, v, u + d + 2 * w, v + d),
        'right': (u, v + d, u + d, v + d + h), 'front': (u + d, v + d, u + d + w, v + d + h),
        'left': (u + d + w, v + d, u + 2 * d + w, v + d + h), 'back': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


class Skin:
    def __init__(self):
        self.img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.rng = random.Random(7)

    def rect(self, x0, y0, x1, y1, colour, noise=4):
        for y in range(y0, y1):
            for x in range(x0, x1):
                j = self.rng.randint(-noise, noise)
                self.img.putpixel((x, y), tuple(max(0, min(255, c + j)) for c in colour) + (255,))

    def box(self, u, v, w, h, d, colour, noise=4):
        for name, (x0, y0, x1, y1) in faces(u, v, w, h, d).items():
            shade = 12 if name == 'top' else -12 if name == 'bottom' else 0
            self.rect(x0, y0, x1, y1, tuple(max(0, min(255, c + shade)) for c in colour), noise)

    def camo(self, u, v, w, h, d, base, patches):
        """Blotches in two more shades over a box."""
        self.box(u, v, w, h, d, base)
        for x0, y0, x1, y1 in faces(u, v, w, h, d).values():
            for y in range(y0, y1):
                for x in range(x0, x1):
                    r = random.Random((x // 3) * 7919 + (y // 2) * 104729 + 5).random()
                    if r < 0.22:
                        self.rect(x, y, x + 1, y + 1, patches[0], 3)
                    elif r > 0.86:
                        self.rect(x, y, x + 1, y + 1, patches[1], 3)


def gear_skin():
    s = Skin()
    # helmet: shell, neck guard, ear pieces, brim, side rails
    s.camo(0, 0, 8, 3, 8, OLIVE, (OLIVE_DARK, OLIVE_LIGHT))
    s.camo(0, 40, 6, 1, 6, OLIVE, (OLIVE_DARK, OLIVE_LIGHT))
    s.camo(32, 0, 8, 3, 1, OLIVE, (OLIVE_DARK, OLIVE_LIGHT))
    s.camo(32, 4, 1, 2, 5, OLIVE, (OLIVE_DARK, OLIVE_LIGHT))
    s.box(0, 11, 8, 1, 1, OLIVE_DARK)
    s.box(48, 4, 1, 1, 5, WEBBING)
    # night vision: tubes with green lenses, the bar between them and the mount
    s.box(18, 11, 2, 2, 3, BLACK, 3)
    x0, y0, x1, y1 = faces(18, 11, 2, 2, 3)['front']
    s.rect(x0, y0, x1, y1, LENS, 6)
    s.rect(x0, y0, x0 + 1, y0 + 1, (215, 255, 220), 0)
    s.box(28, 11, 6, 1, 1, METAL, 3)
    s.box(42, 11, 2, 2, 1, METAL, 3)
    # the strap of the goggles worn without a helmet
    s.box(0, 16, 8, 1, 8, WEBBING, 3)

    # vest: carrier, front plate with a label, magazine pouches, back plate, shoulder straps
    s.box(0, 26, 8, 10, 4, VEST)
    body = faces(0, 26, 8, 10, 4)
    for name in ('front', 'back', 'right', 'left'):
        x0, _, x1, y1 = body[name]
        s.rect(x0, y1 - 2, x1, y1 - 1, WEBBING, 2)
    for name in ('right', 'left'):
        x0, y0, x1, _ = body[name]
        for y in (y0 + 3, y0 + 5):
            s.rect(x0, y, x1, y + 1, VEST_DARK, 2)
    s.box(24, 26, 6, 6, 1, VEST_DARK)
    x0, y0, x1, y1 = faces(24, 26, 6, 6, 1)['front']
    s.rect(x0, y0 + 1, x1, y0 + 2, WEBBING, 2)
    s.rect(x0 + 1, y0 + 2, x0 + 5, y0 + 3, (176, 172, 140), 6)
    s.box(38, 26, 2, 3, 1, (96, 98, 66))
    x0, y0, x1, y1 = faces(38, 26, 2, 3, 1)['front']
    s.rect(x0, y0, x1, y0 + 1, VEST_DARK, 2)
    s.rect(x0, y0 + 1, x1, y0 + 2, WEBBING, 2)
    s.box(24, 33, 6, 7, 1, VEST_DARK)
    x0, y0, x1, y1 = faces(24, 33, 6, 7, 1)['back']
    for y in (y0 + 2, y0 + 4):
        s.rect(x0, y, x1, y + 1, WEBBING, 2)
    s.box(44, 26, 2, 1, 6, VEST_DARK)
    return s.img


# ---------------------------------------------------------------- item sprites

PAL = {
    '.': (0, 0, 0, 0),
    'k': (20, 22, 18, 255), 'o': (88, 96, 60, 255), 'O': (66, 72, 46, 255), 'h': (120, 130, 84, 255),
    'v': (74, 78, 54, 255), 'V': (50, 53, 38, 255), 'p': (102, 104, 70, 255), 't': (176, 172, 140, 255),
    'b': (30, 31, 28, 255), 'g': (62, 66, 74, 255), 'l': (120, 126, 136, 255), 'G': (110, 240, 120, 255),
    'W': (220, 255, 224, 255),
}

SPRITES = {
    'combat_helmet': [
        "................",
        "................",
        ".....kkkkkk.....",
        "...kkhhhooOkk...",
        "..khhhooooOOOk..",
        "..khhooOOooooOk.",
        ".khoooOOOoooooOk",
        ".kooooooooOOoOOk",
        ".kbbbbbbbbbbbbbk",
        ".kOOkkkkkkkkOOOk",
        ".kOOk..b...kOOk.",
        "..kk....b..b.kk.",
        ".........bb.....",
        "................",
        "................",
        "................",
    ],
    'combat_helmet_nvg': [
        "................",
        ".....kkkkkk.....",
        "...kkhhhooOkk...",
        "..khhhooooOOOk..",
        "..khhoooggooOOk.",
        ".khooooggggooOOk",
        ".kbbbbbbggbbbbbk",
        ".kOkgggggggggkOk",
        ".kOkgllgkgllgkOk",
        "..kkgWGgkgWGgkk.",
        "...kgGGgkgGGgk..",
        "....kkkk.kkkk...",
        "................",
        "................",
        "................",
        "................",
    ],
    'night_vision_goggles': [
        "................",
        "................",
        "......kkkk......",
        "......kggk......",
        "......kggk......",
        ".bbbbbbllbbbbbb.",
        "b.kkkkkggkkkkk.b",
        "b.kllgk..kllgk.b",
        "..kgggk..kgggk..",
        "..kgggk..kgggk..",
        "..kgWGk..kgWGk..",
        "..kgGGk..kgGGk..",
        "...kkk....kkk...",
        "................",
        "................",
        "................",
    ],
    'kevlar_vest': [
        "................",
        "...kkk....kkk...",
        "...kVvk..kvVk...",
        "...kvvvkkvvvk...",
        "..kvvvvvvvvvvk..",
        "..kvVVVVVVVVvk..",
        "..kvVttttttVvk..",
        "..kvVVVVVVVVvk..",
        "..kvVVVVVVVVvk..",
        "..kbbbbbbbbbbk..",
        "..kppVkppVkppk..",
        "..kppVkppVkppk..",
        "..kpVVkpVVkpVk..",
        "..kvvvvvvvvvvk..",
        "...kkkkkkkkkk...",
        "................",
    ],
}


def item(rows):
    assert len(rows) == 16
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, row
        for x, ch in enumerate(row):
            img.putpixel((x, y), PAL[ch])
    return img


# ---------------------------------------------------------------- what one sees through the goggles

def overlay():
    """A green wash with darkened corners, stretched over the whole screen."""
    size = 256
    img = Image.new('RGBA', (size, size))
    rng = random.Random(3)
    for y in range(size):
        for x in range(size):
            dx = (x + 0.5) / size * 2 - 1
            dy = (y + 0.5) / size * 2 - 1
            r = math.hypot(dx, dy)
            edge = min(1.0, max(0.0, (r - 0.72) / 0.55))
            edge = edge * edge * (3 - 2 * edge)
            grain = rng.randint(-7, 7)
            green = (40, 255, 70)
            alpha = 46
            colour = tuple(int(c * (1 - edge)) for c in green)
            img.putpixel((x, y), colour + (max(0, min(255, int(alpha + (225 - alpha) * edge) + grain)),))
    return img


def main():
    save(gear_skin(), 'entity', 'protective_gear.png')
    for name, rows in SPRITES.items():
        save(item(rows), 'item', name + '.png')
    save(overlay(), 'misc', 'night_vision.png')


if __name__ == '__main__':
    main()

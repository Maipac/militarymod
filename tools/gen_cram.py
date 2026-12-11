#!/usr/bin/env python3
"""Draws the textures of the C-RAM close-in defence gun.

Standalone: python3 tools/gen_cram.py   (needs Pillow)
  -> assets/militarymod/textures/entity/cram.png         64x64, the turning gun (UV layout of CramModel)
  -> assets/militarymod/textures/block/cram_side.png     pedestal sides
  -> assets/militarymod/textures/block/cram_top.png      pedestal top
  -> assets/militarymod/textures/block/cram_head.png     static gun housing of the inventory model (models/item/cram.json)
  -> assets/militarymod/textures/block/cram_barrel.png   barrels of the inventory model

BOXES mirrors the cube list of src/client/java/de/militarymod/client/CramModel.java: (name, u, v, w, h, d).
"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures')

BOXES = [
    ('plate', 0, 0, 12, 2, 12),
    ('cheek', 0, 14, 2, 9, 8),
    ('radome', 22, 14, 6, 7, 6),
    ('cap', 46, 14, 4, 2, 4),
    ('housing', 0, 31, 8, 7, 10),
    ('drum', 36, 31, 6, 3, 8),
    ('hub', 0, 48, 6, 6, 2),
    ('barrel', 16, 48, 2, 2, 11),
    ('ring', 42, 48, 7, 7, 2),
]

PAINT = {
    # name: (base colour, edge shade)
    'plate': ((66, 70, 76), 0.78),
    'cheek': ((104, 112, 124), 0.80),
    'radome': ((226, 229, 233), 0.88),
    'cap': ((196, 202, 210), 0.85),
    'housing': ((168, 175, 185), 0.82),
    'drum': ((74, 80, 70), 0.78),
    'hub': ((46, 49, 55), 0.75),
    'barrel': ((58, 61, 68), 0.70),
    'ring': ((38, 40, 45), 0.75),
}


def noise(x, y, salt=0):
    n = (x * 73856093) ^ (y * 19349663) ^ (salt * 83492791)
    n = (n ^ (n >> 13)) * 1274126177
    return ((n >> 8) & 255) / 255.0


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def fill(img, x0, y0, w, h, base, edge, salt, rivets=False):
    px = img.load()
    for y in range(h):
        for x in range(w):
            f = 0.94 + 0.12 * noise(x0 + x, y0 + y, salt)
            if w > 2 and h > 2 and (x == 0 or y == 0 or x == w - 1 or y == h - 1):
                f *= edge
            px[x0 + x, y0 + y] = shade(base, f) + (255,)
    if rivets and w >= 5 and h >= 5:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[x0 + rx, y0 + ry] = shade(base, 1.3) + (255,)


def paint_box(img, name, u, v, w, h, d):
    base, edge = PAINT[name]
    salt = len(name)
    faces = [
        (u + d, v, w, d),                     # top
        (u + d + w, v, w, d),                 # bottom
        (u, v + d, d, h),                     # right
        (u + d, v + d, w, h),                 # front
        (u + d + w, v + d, d, h),             # left
        (u + 2 * d + w, v + d, w, h),         # back
    ]
    for i, (x, y, fw, fh) in enumerate(faces):
        fill(img, x, y, fw, fh, base, edge, salt + i, rivets=name in ('plate', 'cheek', 'housing'))
    px = img.load()
    if name == 'housing':
        # ventilation slits on both sides, a darker feed slot in front
        for fx in (u, u + d + w):
            for k in range(3):
                for x in range(fx + 2, fx + d - 2):
                    px[x, v + d + 2 + 2 * k] = (50, 54, 60, 255)
        for x in range(u + d + 2, u + d + w - 2):
            px[x, v + d + 3] = (44, 47, 52, 255)
            px[x, v + d + 4] = (44, 47, 52, 255)
    if name == 'radome':
        # panel seams
        for fx, fy, fw, fh in faces[2:]:
            for y in range(fy, fy + fh):
                px[fx + fw // 2, y] = (190, 195, 202, 255)
            px[fx, fy + fh // 2] = (190, 195, 202, 255)
    if name == 'barrel':
        # a bright line along the barrel
        for y in range(v, v + d):
            px[u + d, y] = (118, 122, 130, 255)
    if name == 'ring':
        for fx, fy, fw, fh in faces[2:]:
            for x in range(fx, fx + fw):
                px[x, fy] = (214, 170, 70, 255)


def entity_texture():
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for box in BOXES:
        paint_box(img, *box)
    img.save(os.path.join(OUT, 'entity', 'cram.png'))


def block_plate(base, salt, rivets=True):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    fill(img, 0, 0, 16, 16, base, 0.72, salt, rivets=rivets)
    return img


def side_texture():
    img = block_plate((92, 98, 106), 11)
    px = img.load()
    # yellow / black hazard band
    for y in range(6, 10):
        for x in range(16):
            stripe = ((x + y) // 2) % 2 == 0
            px[x, y] = ((214, 170, 70, 255) if stripe else (34, 35, 38, 255))
    for x in range(16):
        px[x, 5] = (46, 49, 55, 255)
        px[x, 10] = (46, 49, 55, 255)
    img.save(os.path.join(OUT, 'block', 'cram_side.png'))


def top_texture():
    img = block_plate((62, 66, 72), 23, rivets=False)
    px = img.load()
    for y in range(16):
        for x in range(16):
            r2 = (x - 7.5) ** 2 + (y - 7.5) ** 2
            if 30 <= r2 <= 42:
                px[x, y] = (150, 156, 164, 255)
            elif r2 < 30:
                px[x, y] = shade((40, 43, 48), 0.9 + 0.2 * noise(x, y, 5)) + (255,)
    img.save(os.path.join(OUT, 'block', 'cram_top.png'))


def head_texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    fill(img, 0, 0, 16, 16, (168, 175, 185), 0.8, 31, rivets=True)
    px = img.load()
    for k in range(3):
        for x in range(3, 13):
            px[x, 5 + 3 * k] = (50, 54, 60, 255)
    img.save(os.path.join(OUT, 'block', 'cram_head.png'))


def barrel_texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    fill(img, 0, 0, 16, 16, (58, 61, 68), 0.8, 41)
    px = img.load()
    for y in range(16):
        px[3, y] = (118, 122, 130, 255)
        px[11, y] = (30, 31, 35, 255)
    img.save(os.path.join(OUT, 'block', 'cram_barrel.png'))


if __name__ == '__main__':
    entity_texture()
    side_texture()
    top_texture()
    head_texture()
    barrel_texture()
    print('ok')

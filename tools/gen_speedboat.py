#!/usr/bin/env python3
"""Textures of the speedboat: the 256x160 entity texture (colour zones, see SpeedboatModel.java) and the 16x16 item icon.

The entity texture has five horizontal zones of 32 px: white (y 0), orange (32), dark grey (64), glass (96), navy (128).
A model box takes its look from the zone its texture offset points into. No external libraries needed.
"""
import os, random, struct, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures')


def write_png(path, w, h, pixels):
    raw = b''.join(b'\x00' + bytes(sum((list(p) for p in pixels[y * w:(y + 1) * w]), [])) for y in range(h))

    def chunk(t, d):
        c = struct.pack('>I', len(d)) + t + d
        return c + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(data)


ZONES = [(233, 238, 242), (240, 138, 36), (52, 56, 64), (120, 184, 220), (28, 58, 102)]


def entity_texture():
    w, h = 256, 160
    rnd = random.Random(7)
    px = []
    for y in range(h):
        base = ZONES[y // 32]
        for x in range(w):
            n = rnd.randint(-5, 5)
            # a faint panel line every 8 px keeps big flat areas from looking dead
            if x % 8 == 0 or y % 8 == 0:
                n -= 6
            px.append(tuple(max(0, min(255, c + n)) for c in base) + (255,))
    write_png(os.path.join(ROOT, 'entity', 'speedboat.png'), w, h, px)


PAL = {
    '.': (0, 0, 0, 0), 'k': (28, 30, 34, 255), 'w': (236, 241, 245, 255), 'W': (190, 200, 210, 255),
    'o': (240, 138, 36, 255), 'n': (28, 58, 102, 255), 'N': (18, 38, 72, 255), 'e': (120, 184, 220, 255),
    'd': (52, 56, 64, 255), 'b': (90, 150, 220, 255), 'B': (60, 110, 190, 255),
}

ICON = [
    "................",
    "................",
    "................",
    ".........ee.....",
    "........eekd....",
    ".....d.eekdd....",
    "....ddwwwwwwwww.",
    "..kdwwwwwwwwwwww",
    "kkkwwwwwwwwwwwwk",
    ".kooooooooooooo.",
    "..kwwwwwwwwwwwk.",
    "...kNnnnnnnnnk..",
    "....kkkkkkkkk...",
    "bBbBbBbBbBbBbBbB",
    ".B.B.B.B.B.B.B..",
    "................",
]


def item_icon():
    px = [PAL[c] for row in ICON for c in row]
    write_png(os.path.join(ROOT, 'item', 'speedboat.png'), 16, 16, px)


if __name__ == '__main__':
    entity_texture()
    item_icon()
    print('speedboat textures written')

#!/usr/bin/env python3
"""Textures of the supply terminal (the quartermaster's crate): olive steel, a screen with a coin, stencilled lid."""
import os
import random
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod',
                    'textures', 'block')


def write_png(path, w, h, pixels):
    raw = b''.join(b'\x00' + bytes(sum((list(p) for p in pixels[y * w:(y + 1) * w]), [])) for y in range(h))

    def chunk(t, d):
        return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)

    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def olive(x, y):
    v = random.randint(-4, 4)
    if x in (0, 15) or y in (0, 15):
        return (44, 50, 28, 255)
    return (92 + v, 102 + v, 56 + v, 255)


COIN = [
    "..yyyy..",
    ".yYYYYy.",
    "yYYyyYYy",
    "yYyYYYYy",
    "yYyYYYYy",
    "yYYyyYYy",
    ".yYYYYy.",
    "..yyyy..",
]


def side(x, y):
    if 3 <= x <= 12 and 2 <= y <= 11:
        if x in (3, 12) or y in (2, 11):
            return (30, 32, 34, 255)
        if 4 <= x <= 11 and 3 <= y <= 10:
            c = COIN[y - 3][x - 4]
            if c == 'y':
                return (250, 214, 90, 255)
            if c == 'Y':
                return (196, 150, 50, 255)
        return (24, 60, 44, 255)
    if y == 13 and x in (4, 5):
        return (110, 220, 90, 255)
    if y == 13 and x in (10, 11):
        return (220, 180, 40, 255)
    return olive(x, y)


def top(x, y):
    # two steel straps and a stencilled star
    if x in (3, 12):
        return (70, 74, 82, 255) if y % 5 != 2 else (170, 174, 180, 255)
    star = ["...##...", "...##...", "########", ".######.", "..####..", ".##..##.", ".#....#."]
    if 4 <= x <= 11 and 4 <= y <= 10 and star[y - 4][x - 4] == '#':
        return (226, 222, 200, 255)
    return olive(x, y)


for name, paint in (('supply_terminal_side', side), ('supply_terminal_top', top), ('supply_terminal_bottom', olive)):
    random.seed(sum(map(ord, name)))
    write_png(os.path.join(ROOT, name + '.png'), 16, 16, [paint(x, y) for y in range(16) for x in range(16)])

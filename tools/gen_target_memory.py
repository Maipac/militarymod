#!/usr/bin/env python3
"""Draws the 16x16 texture of the target memory (a rugged data drive with a crosshair on it).

Standalone: python3 tools/gen_target_memory.py  ->  src/main/resources/assets/militarymod/textures/item/target_memory.png
"""
import os
import struct
import zlib

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod',
                   'textures', 'item', 'target_memory.png')

# same palette letters as gen_textures.py
PAL = {
    '.': (0, 0, 0, 0),
    'k': (34, 35, 38, 255), 'd': (58, 61, 66, 255), 'g': (92, 96, 102, 255), 'l': (140, 145, 152, 255),
    'y': (214, 170, 70, 255), 'Y': (156, 116, 40, 255), 'r': (180, 44, 40, 255), 'G': (110, 200, 90, 255),
    'e': (70, 140, 200, 255), 's': (210, 212, 216, 255),
}

ROWS = [
    "................",
    "...kkkkkkkkkk...",
    "...kddddddddk...",
    "...kdgggrgggk...",
    "...kdgggrgggk...",
    "...kdgggggggk...",
    "...kdrrgrgrrk...",
    "...kdgggggggk...",
    "...kdgggrgggk...",
    "...kdgggrgggk...",
    "...kdddddddGk...",
    "...kkkkkkkkkk...",
    "....kyYyYyYk....",
    "....kyYyYyYk....",
    "....kkkkkkkk....",
    "................",
]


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


def main():
    assert len(ROWS) == 16
    pixels = []
    for row in ROWS:
        assert len(row) == 16, row
        pixels += [PAL[ch] for ch in row]
    write_png(OUT, 16, 16, pixels)
    print('ok', os.path.normpath(OUT))


if __name__ == '__main__':
    main()

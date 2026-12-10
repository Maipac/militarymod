#!/usr/bin/env python3
"""Pixel-art textures of the convoy vehicles: the 16x16 item icons and the 256x256 entity textures.

The entity texture has five horizontal zones (see ConvoyModel.java): camouflage (y 0-95), dark metal (96-143), glass
(144-159), light grey (160-183) and tread / tyre (184-255). A model box takes its look from the zone its texture
offset points into. No external libraries needed.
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


PAL = {
    '.': (0, 0, 0, 0),
    'b': (16, 16, 18, 255), 'k': (34, 35, 38, 255), 'd': (58, 61, 66, 255), 'g': (92, 96, 102, 255),
    'l': (140, 145, 152, 255), 'L': (190, 194, 200, 255), 'o': (96, 106, 56, 255), 'O': (64, 74, 38, 255),
    'P': (130, 140, 80, 255), 'y': (214, 170, 70, 255), 'r': (180, 44, 40, 255), 's': (210, 212, 216, 255),
    'e': (70, 140, 200, 255), 'n': (190, 175, 140, 255), 'N': (150, 135, 100, 255), 'f': (240, 140, 40, 255),
    'F': (250, 220, 90, 255), 'v': (40, 50, 30, 255), 'w': (122, 80, 44, 255),
}

ICONS = {}

# truck body of the two trucks (same wheels and cab as the missile truck icon)
TRUCK = [
    "kkkkkkkkkkkk....",
    "kooooooooookkkk.",
    "kOOOOOOOOOOkeek.",
    "kOOOOOOOOOOkOOk.",
    "kkdkkdkkkdkkdkk.",
    ".kbk.kbk.kbk.kbk",
]
ICONS['missile_defense_vehicle'] = [
    "..kk............",
    ".kLLk...........",
    ".kLdLk..........",
    "..kLdLk.........",
    "...kLdLk........",
    "....kLdLk.......",
    ".....kkkkk......",
] + TRUCK
ICONS['command_vehicle'] = [
    "....kssssk......",
    ".....kssk.......",
    "......kk........",
    "......kk........",
    "kkkkkkkkkkkk....",
    "kooooooooookkkk.",
    "kOOooooOOOOkeek.",
    "kOOOOOOOOOOkOOk.",
    "kkdkkdkkkdkkdkk.",
    ".kbk.kbk.kbk.kbk",
]
TRACKS = [
    ".kkkkkkkkkkkkkk.",
    "kdgdgdgdgdgdgdgk",
    ".kkkkkkkkkkkkkk.",
]
ICONS['anti_air_vehicle'] = [
    "............kk..",
    "...k.......kLLk.",
    "..ksk.....kLLk..",
    "...k.....kLLk...",
    "..kkkkkkkLLk....",
    ".kooooooooPk....",
    ".kOOOOOOOOOOk...",
    "kkkkkkkkkkkkkk..",
] + TRACKS
ICONS['self_propelled_howitzer'] = [
    "kk..............",
    ".kkk............",
    "..kkk...........",
    "...kkk..........",
    "....kkkkkkk.....",
    ".....kooooook...",
    "....kooooooook..",
    "..kkkkkkkkkkkkk.",
] + TRACKS
ICONS['troop_carrier'] = [
    "..........kk....",
    "........kkkskk..",
    "....kkkkkkkkkk..",
    "...kooooooooook.",
    "..kooeeooooeeok.",
    "..kOOOOOOOOOOOk.",
    "..kkkkkkkkkkkkk.",
    "..kbkk.kbkk.kbk.",
    "...kk...kk...kk.",
]
ICONS['recon_jeep'] = [
    "..........kk....",
    "....k.k..kkk....",
    "....kkkkkkk.....",
    "....keeok.......",
    "..kkkoooookkk...",
    ".kooooooooooook.",
    ".kOOOOOOOOOOOOk.",
    ".kkkkkkkkkkkkkk.",
    "..kbbk....kbbk..",
    "...kk......kk...",
]


def icon(name, rows):
    rows = list(rows)
    rows = ['.' * 16] * (15 - len(rows)) + rows + ['.' * 16]   # bottom-aligned with one empty row below
    assert len(rows) == 16, (name, len(rows))
    px = []
    for r in rows:
        r = r.ljust(16, '.')
        assert len(r) == 16, (name, r)
        px += [PAL[ch] for ch in r]
    write_png(os.path.join(ROOT, 'item', name + '.png'), 16, 16, px)


# ------------------------------------------------------------------ entity textures
W = H = 256
ZONES = {'camo': (0, 96), 'dark': (96, 144), 'glass': (144, 160), 'light': (160, 184), 'tread': (184, 256)}

# camouflage colours per vehicle
CAMO = {
    'missile_defense_vehicle': [(78, 90, 46), (64, 74, 38), (96, 104, 58), (52, 58, 32)],
    'anti_air_vehicle': [(70, 84, 52), (56, 68, 42), (86, 98, 62), (44, 54, 34)],
    'self_propelled_howitzer': [(82, 88, 50), (66, 70, 40), (100, 104, 62), (50, 54, 34)],
    'troop_carrier': [(88, 96, 56), (72, 80, 44), (104, 110, 66), (58, 64, 38)],
    'command_vehicle': [(150, 134, 94), (128, 112, 76), (170, 154, 112), (104, 90, 62)],
    'recon_jeep': [(160, 142, 98), (136, 118, 80), (176, 160, 118), (96, 84, 56)],
}


def clamp(v):
    return max(0, min(255, v))


def entity_texture(name, palette, seed):
    random.seed(seed)
    px = [(0, 0, 0, 255)] * (W * H)

    def put(x, y, c):
        px[y * W + x] = (clamp(c[0]), clamp(c[1]), clamp(c[2]), 255)

    for y in range(*ZONES['camo']):
        for x in range(W):
            cx, cy = x // 7, y // 7
            r = random.Random(cx * 7919 + cy * 104729 + seed)
            c = palette[r.randint(0, 3)] if r.random() < 0.6 else palette[0]
            j = random.randint(-5, 5)
            put(x, y, (c[0] + j, c[1] + j, c[2] + j))
    for y in range(*ZONES['dark']):
        for x in range(W):
            v = 50 + random.randint(-4, 4) + (8 if (x // 6 + y // 6) % 5 == 0 else 0)
            put(x, y, (v, v + 3, v - 3))
    for y in range(*ZONES['glass']):
        for x in range(W):
            glint = 40 if (x + y * 2) % 23 < 4 else 0
            put(x, y, (50 + glint, 100 + glint, 130 + glint))
    for y in range(*ZONES['light']):
        for x in range(W):
            v = 200 + random.randint(-6, 6)
            put(x, y, (v, v + 2, v + 6))
    for y in range(*ZONES['tread']):
        for x in range(W):
            v = 28 if (x + y) % 6 < 3 else 44
            if x % 8 == 0 or y % 8 == 0:
                v = 18
            put(x, y, (v, v, v + 3))
    write_png(os.path.join(ROOT, 'entity', name + '.png'), W, H, px)


if __name__ == '__main__':
    for n, rows in ICONS.items():
        icon(n, rows)
    for i, (n, pal) in enumerate(CAMO.items()):
        entity_texture(n, pal, 17 + i)
    print('ok')

#!/usr/bin/env python3
"""Generates the textures of the Ireal realm: Big Jahu's skin (64x64 humanoid layout) and the item icons."""
import os, random, struct, zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures')

def write_png(path, w, h, pixels):
    raw = b''.join(b'\x00' + bytes(sum((list(p) for p in pixels[y*w:(y+1)*w]), [])) for y in range(h))
    def chunk(t, d):
        c = struct.pack('>I', len(d)) + t + d
        return c + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(data)

random.seed(1337)

# ---------------------------------------------------------------- Big Jahu skin
W = H = 64
px = [(0, 0, 0, 0)] * (W * H)

def put(x, y, c):
    px[y * W + x] = c if len(c) == 4 else (*c, 255)

def shade(c, amount):
    return tuple(max(0, min(255, int(v + amount))) for v in c[:3])

def rect(x0, y0, w, h, base, noise=10):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            put(x, y, shade(base, random.randint(-noise, noise)))

def box(u, v, w, h, d, side, front=None, top=None, bottom=None, back=None):
    """Fills all faces of a model box in the standard skin layout (u, v = texture offset; w, h, d = box size)."""
    rect(u + d, v, w, d, top or side)                   # top
    rect(u + d + w, v, w, d, bottom or side)            # bottom
    rect(u, v + d, d, h, side)                          # right
    rect(u + d, v + d, w, h, front or side)             # front
    rect(u + d + w, v + d, d, h, side)                  # left
    rect(u + d + w + d, v + d, w, h, back or side)      # back

SKIN = (128, 84, 150)      # Ireal-violet skin
SKIN_D = (98, 60, 120)
BEARD = (40, 26, 30)
TUNIC = (130, 28, 36)
TUNIC_D = (92, 18, 26)
BELT = (60, 40, 24)
GOLD = (226, 178, 52)
GOLD_D = (170, 120, 30)
PANTS = (42, 40, 52)
BOOT = (30, 22, 18)
EYE = (255, 230, 90)

# Head: u0 v0, 8x8x8
box(0, 0, 8, 8, 8, SKIN, top=BEARD, bottom=BEARD, back=SKIN_D)
# hair on top/back of the head
rect(8, 0, 8, 8, BEARD, 6)
rect(24, 8, 8, 3, BEARD, 6)
# face (front = 8..16 x 8..16)
fx, fy = 8, 8
rect(fx, fy, 8, 2, BEARD, 6)                     # brow / hairline
for x in (fx + 1, fx + 2, fx + 5, fx + 6):        # glowing eyes
    put(x, fy + 3, EYE)
put(fx + 2, fy + 3, (255, 255, 200)); put(fx + 5, fy + 3, (255, 255, 200))
for x in range(fx + 1, fx + 7):                   # heavy brows
    put(x, fy + 2, shade(BEARD, -10))
put(fx + 3, fy + 4, SKIN_D); put(fx + 4, fy + 4, SKIN_D)   # nose
rect(fx, fy + 5, 8, 3, BEARD, 8)                 # big beard
put(fx + 3, fy + 6, (150, 40, 50)); put(fx + 4, fy + 6, (150, 40, 50))  # mouth
# beard also on the sides of the head
rect(0, 13, 8, 3, BEARD, 8)
rect(16, 13, 8, 3, BEARD, 8)

# Crown on the hat layer (u32 v0): a golden band around the head, spikes on the upper rows.
def crown_band(x0, w):
    for x in range(x0, x0 + w):
        put(x, 8 + 0, GOLD_D if x % 2 else GOLD)   # spikes (top row of the face)
        put(x, 8 + 1, GOLD)
    for x in range(x0, x0 + w, 3):
        put(x, 8 + 1, (200, 40, 220))               # amethyst gems
for x0, w in ((32, 8), (40, 8), (48, 8), (56, 8)):
    crown_band(x0, w)
# Remove every second spike pixel for a jagged crown edge.
for x in range(32, 64, 2):
    px[8 * W + x] = (0, 0, 0, 0)

# Body: u16 v16, 8x12x4
box(16, 16, 8, 12, 4, TUNIC, back=TUNIC_D)
bx, by = 20, 20                                   # body front
rect(bx, by + 7, 8, 2, BELT, 4)                   # belt
put(bx + 3, by + 7, GOLD); put(bx + 4, by + 7, GOLD); put(bx + 3, by + 8, GOLD); put(bx + 4, by + 8, GOLD)
for y in range(by, by + 7):                       # open collar / chest
    put(bx + 3, y, SKIN if y < by + 3 else TUNIC_D)
    put(bx + 4, y, SKIN if y < by + 3 else TUNIC_D)
rect(32, 27, 8, 2, BELT, 4)                       # belt on the back
rect(16, 27, 4, 2, BELT, 4); rect(28, 27, 4, 2, BELT, 4)

# Arm: u40 v16, 4x12x4 (the left arm mirrors it) - bare muscular arms with golden bracers
box(40, 16, 4, 12, 4, SKIN, top=TUNIC, back=SKIN_D)
for u in (40, 44, 48, 52):
    rect(u, 20, 4, 3, TUNIC, 6)                   # sleeve
    rect(u, 28, 4, 2, GOLD, 8)                    # bracer
    rect(u, 30, 4, 2, SKIN_D, 6)                  # fist
rect(48, 16, 4, 4, SKIN_D)                        # bottom of the fist

# Leg: u0 v16, 4x12x4
box(0, 16, 4, 12, 4, PANTS, bottom=BOOT)
for u in (0, 4, 8, 12):
    rect(u, 28, 4, 4, BOOT, 6)
    put(u + 1, 28, shade(BOOT, 20))

write_png(os.path.join(ROOT, 'entity', 'big_jahu.png'), W, H, px)

# ---------------------------------------------------------------- items (16x16)
PAL = {
    '.': (0, 0, 0, 0),
    'k': (30, 16, 40, 255), 'p': (150, 70, 210, 255), 'P': (200, 130, 250, 255), 'q': (100, 40, 150, 255),
    'g': (226, 178, 52, 255), 'G': (170, 120, 30, 255), 'w': (255, 240, 255, 255),
    'b': (220, 205, 170, 255), 'B': (170, 150, 110, 255), 'd': (110, 90, 60, 255), 'r': (130, 28, 36, 255),
}

def sprite(name, rows):
    assert len(rows) == 16, name
    out = []
    for r in rows:
        assert len(r) == 16, (name, r)
        out += [PAL[ch] for ch in r]
    write_png(os.path.join(ROOT, 'item', name + '.png'), 16, 16, out)

sprite('ireal_key', [
    "................",
    "..........kkkk..",
    ".........kPPPPk.",
    "........kPpwkpPk",
    "........kpk..kpk",
    "........kpk..kpk",
    "........kPpkkpqk",
    ".......kgkqppqk.",
    "......kgGk.kkk..",
    ".....kgGk.......",
    "....kgGk........",
    "...kgGk.........",
    "..kgGkgk........",
    ".kgGkgGk........",
    ".kGk.kk.........",
    "..k.............",
])

sprite('jahu_horn', [
    "................",
    "..........kkkk..",
    ".........kbbbbk.",
    "........kbBBBBbk",
    "........kbBddBbk",
    "........kbBddBbk",
    ".........kbBBbk.",
    "..........kgGk..",
    "..........kbBk..",
    ".........kbBdk..",
    "........kbBdk...",
    ".......kgGGk....",
    "..kkkkkbBdk.....",
    ".kGbbbbBdk......",
    "..kkkkkkk.......",
    "................",
])
print('Ireal textures written')

#!/usr/bin/env python3
"""Generates the mod's pixel-art textures (no external libraries needed)."""
import os, struct, zlib, random, sys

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

PAL = {
    '.': (0, 0, 0, 0),
    'b': (16, 16, 18, 255), 'k': (34, 35, 38, 255), 'd': (58, 61, 66, 255), 'g': (92, 96, 102, 255),
    'l': (140, 145, 152, 255), 'L': (190, 194, 200, 255), 'w': (122, 80, 44, 255), 'W': (84, 54, 30, 255),
    'o': (96, 106, 56, 255), 'O': (64, 74, 38, 255), 'P': (130, 140, 80, 255),
    'y': (214, 170, 70, 255), 'Y': (156, 116, 40, 255), 'c': (196, 108, 64, 255), 'C': (140, 70, 40, 255),
    'r': (180, 44, 40, 255), 'R': (110, 24, 22, 255), 's': (210, 212, 216, 255), 'e': (70, 140, 200, 255),
    'E': (40, 80, 130, 255), 'G': (110, 200, 90, 255), 'n': (190, 175, 140, 255), 'N': (150, 135, 100, 255),
    'f': (240, 140, 40, 255), 'F': (250, 220, 90, 255), 'v': (40, 50, 30, 255), 'm': (150, 150, 120, 255),
}

def sprite(name, rows):
    assert len(rows) == 16, name
    px = []
    for r in rows:
        r = r.ljust(16, '.')
        assert len(r) == 16, (name, r)
        px += [PAL[ch] for ch in r]
    write_png(os.path.join(ROOT, 'item', name + '.png'), 16, 16, px)

S = {}
S['pistol'] = [
"................",
"................",
"................",
"................",
"...kkkkkkkkkkk..",
"...kLllllllllLk.",
"...kgggggggggdkk",
"...kddddddddddk.",
"...kddkkbbkkkk..",
"...kddk.kb......",
"...kddkkk.......",
"..kddk..........",
"..kddk..........",
"..kddk..........",
"..kkkk..........",
"................"]
S['smg'] = [
"................",
"................",
"................",
"................",
".....kkkkkkkkk..",
"kk..kllllllllkkk",
"kdkkkgggggggggdk",
"kddddddddddddkk.",
"kkk.kddkkbkkk...",
"....kddk.kd.....",
"....kddk.kd.....",
"....kkkk.kd.....",
".........kd.....",
".........kk.....",
"................",
"................"]
S['assault_rifle'] = [
"................",
"................",
"................",
"................",
".......kk.......",
"....kkkkkkkk....",
"WWkkllllllllkkkk",
"wwkggggggggggdkk",
"wwkddddddddkkk..",
"wwWkkddkokk.....",
"Ww...kdkok......",
"......k.ok......",
"........ok......",
"........kk......",
"................",
"................"]
S['shotgun'] = [
"................",
"................",
"................",
"................",
"................",
"WW.......kkkkkkk",
"wwWkkkkkkllllllk",
"wwwwkdgggggggggk",
"Wwwwkdkkwwwwwwk.",
"WWW.kdkb.WWWWW..",
"....kkk.........",
"................",
"................",
"................",
"................",
"................"]
S['sniper_rifle'] = [
"................",
"................",
"................",
".....kkkkkk.....",
"....keddddek....",
".....kkkkkk.....",
"WW...k..k.......",
"wwkkkkkkkkkkkkkk",
"wwwkgggggggggggk",
"wwwkdddddkkkkkk.",
"WwWkkdkkkk......",
"W...kdkkb.......",
".....kk.........",
"................",
"................",
"................"]
S['rocket_launcher'] = [
"................",
"................",
"................",
"................",
"............RR..",
"...........RrrR.",
"kooooooooooRrrrR",
"kPPPPPPPPPPRrrrr",
"koooooooooorrrrR",
"kOOOOkkOOOORrrR.",
".....kd.k...RR..",
".....kd.........",
".....kk.........",
"................",
"................",
"................"]
S['guided_missile_launcher'] = [
"................",
"................",
"....kkkkk.......",
"....keeEk.......",
"....kkkkk.......",
"....kddk........",
"kkooooooooooook.",
"ooPPPPPPPPPPPPok",
"ooooooooooooooob",
"oOOOOOOOOOOOOOok",
"kkOOkddkOOOOOOk.",
".....kd.........",
".....kk.........",
"................",
"................",
"................"]
S['artillery_radio'] = [
"................",
"..........k.....",
"..........k.....",
"..........k.....",
"..........k.....",
"....kkkkkkkkk...",
"....koooooook...",
"....koGGGGGok...",
"....koGvGvGok...",
"....koooooook...",
"....kodkdkdok...",
"....kooooooOk...",
"....korrokdok...",
"....koooooook...",
"....kkkkkkkkk...",
"................"]
S['pistol_magazine'] = [
"................",
"................",
"................",
"......yy........",
".....kkkkk......",
".....kgggk......",
".....kdddk......",
"......kgggk.....",
"......kdddk.....",
"......kgggk.....",
".......kdddk....",
".......kgggk....",
".......kkkkk....",
"................",
"................",
"................"]
S['smg_magazine'] = [
"................",
"......yy........",
".....kkkkk......",
".....kgggk......",
".....kdddk......",
".....kgggk......",
".....kdddk......",
".....kgggk......",
".....kdddk......",
".....kgggk......",
".....kdddk......",
".....kgggk......",
".....kdddk......",
".....kkkkk......",
"................",
"................"]
S['rifle_magazine'] = [
"................",
"......yy........",
".....kkkkkk.....",
".....kooook.....",
".....kOOOOk.....",
".....kooook.....",
"......kOOOOk....",
"......kooook....",
"......kOOOOk....",
".......kooook...",
".......kOOOOk...",
"........kooook..",
"........kkkkkk..",
"................",
"................",
"................"]
S['sniper_magazine'] = [
"................",
"................",
"................",
"................",
"......yyyy......",
".....kkkkkkk....",
".....kgggggk....",
".....kdddddk....",
".....kgggggk....",
".....kdddddk....",
".....kkkkkkk....",
"................",
"................",
"................",
"................",
"................"]
S['bullet_9mm'] = [
"................",
"................",
"................",
"................",
"...l.....l......",
"..lgl...lgl.....",
"..ygy...ygy.....",
"..yyY...yyY.....",
"..yyY...yyY.....",
"..YYY...YYY.....",
"................",
".......l........",
"......lgl.......",
"......ygy.......",
"......yyY.......",
"......YYY......."]
S['bullet_556'] = [
"................",
"..c.....c.......",
"..c.....c.......",
".ccC...ccC......",
".yyY...yyY......",
".yyY...yyY......",
".yyY...yyY......",
".yyY...yyY......",
".yyY...yyY......",
".YYY...YYY......",
".........c......",
"........ccC.....",
"........yyY.....",
"........yyY.....",
"........yyY.....",
"........YYY....."]
S['bullet_50bmg'] = [
"................",
".......k........",
"......kgk.......",
"......cgc.......",
".....ccgCC......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....yyyyY......",
".....YYYYY......",
".....YYYYY......",
"................"]
S['shotgun_shell'] = [
"................",
"................",
"...rrr....rrr...",
"..rrrrR..rrrrR..",
"..rrrrR..rrrrR..",
"..rrrrR..rrrrR..",
"..RrrrR..RrrrR..",
"..rrrrR..rrrrR..",
"..yyyyY..yyyyY..",
"..YYYYY..YYYYY..",
"................",
"................",
"................",
"................",
"................",
"................"]
S['rocket'] = [
"................",
"................",
"................",
"................",
"................",
"...k........RR..",
"..kkk...oooRrrR.",
"kkdkkooooooRrrrR",
"kkdkkPPPPPPRrrrr",
"..kkk...oooRrrR.",
"...k........RR..",
"................",
"................",
"................",
"................",
"................"]
S['guided_missile'] = [
"................",
"................",
"................",
"................",
"...kk...........",
"...kdk..kk......",
"kkkdddddddddd...",
"kgggggggggggggs.",
"kdddddddddddddss",
"kkkdddddddddd...",
"...kdk..kk......",
"...kk...........",
"................",
"................",
"................",
"................"]
S['artillery_rocket'] = [
"................",
"................",
"................",
"................",
"..kk............",
"..kok.........s.",
"kkkoooooooooossl",
"kOOOOOOOOOOOOOsl",
"kkkoooooooooossl",
"..kok.........s.",
"..kk............",
"................",
"................",
"................",
"................",
"................"]
S['tank_shell'] = [
"................",
"................",
".......kk.......",
"......kggk......",
"......kgdk......",
".....kkddkk.....",
".....yyyyyy.....",
".....yyyyyY.....",
".....yyyyyY.....",
".....yyyyyY.....",
".....yyyyyY.....",
".....yyyyyY.....",
".....yyyyyY.....",
".....YYYYYY.....",
"................",
"................"]
S['grenade'] = [
"................",
"................",
".......kk.......",
"......kssk......",
".....k.kkk......",
".....s.kok......",
"......kkkkk.....",
".....kOoOoOk....",
"....kooOoOoOk...",
"....kOoOoOoOk...",
"....kooOoOoOk...",
"....kOoOoOoOk...",
".....kOoOoOk....",
"......kkkkk.....",
"................",
"................"]
S['tank'] = [
"................",
"................",
"................",
"................",
"................",
"......kkkk......",
".....kooook.....",
"....kooooookkkkk",
"..kkkkkkkkkkk...",
".koooooooooooo..",
"kooPPPPPPPPPPook",
"kOOOOOOOOOOOOOOk",
"kkdkdkdkdkdkdkkk",
".kkkkkkkkkkkkkk.",
"................",
"................"]
S['steel_ingot'] = [
"................",
"................",
"................",
"................",
"................",
"......kkkkkkk...",
"....kkLLLLLLgk..",
"...klllllllldk..",
"..kLLLLLLLLgdk..",
"..klllllllldk...",
"..kggggggggdk...",
"..kddddddddk....",
"..kkkkkkkkk.....",
"................",
"................",
"................"]
S['gun_barrel'] = [
"................",
"................",
"................",
"................",
"................",
"................",
"kkkkkkkkkkkkkkkk",
"gLLLLLLLLLLLLLLg",
"dddddddddddddddd",
"kkkkkkkkkkkkkkkk",
"................",
"................",
"................",
"................",
"................",
"................"]
S['gun_mechanism'] = [
"................",
"................",
"................",
"....kkkkkkkk....",
"...kggggggggk...",
"...kgdrdgdgdk...",
"...kgggggggdk...",
"...kgdgykdgdk...",
"...kggyyygddk...",
"...kgdgygdgdk...",
"...kddddddddk...",
"....kkkkkkkk....",
"......kd.k......",
"......kdk.......",
"......kk........",
"................"]
S['electronics'] = [
"................",
"................",
"..y..y..y..y....",
"..y..y..y..y....",
".kkkkkkkkkkkk...",
".kGGGGGGGGGGk...",
".kGkkkGGrGGGk...",
".kGkkkGGGGyGk...",
".kGGGGGyGGGGk...",
".kGrGGkkkkGGk...",
".kGGGGkkkkGGk...",
".kkkkkkkkkkkk...",
"..y..y..y..y....",
"..y..y..y..y....",
"................",
"................"]

S['cruise_missile'] = [
"..............k.",
".............krk",
"............krrk",
"...........ksssk",
"..........kslsk.",
".........kslsk..",
"........kslsk...",
".......krrrk....",
"......kslsk.....",
".....kslsk......",
"..kkkslsk.......",
"..kddlsk........",
"...kdsk.........",
"..kdkdk.........",
".kfk.kk.........",
".Fk............."]
S['ballistic_missile'] = [
"..............k.",
".............kbk",
"............kbbk",
"...........kooOk",
"..........koOok.",
".........kyky k.",
"........kOoOk...",
".......koOok....",
"......kyykk.....",
".....kOoOk......",
"..kkkoOok.......",
"..kddOok........",
"...kdok.........",
"..kdkdk.........",
".kfk.kk.........",
".Fk............."]
S['ballistic_missile'] = [r.replace(' ', '.') for r in S['ballistic_missile']]
S['target_designator'] = [
"................",
"................",
"................",
"................",
"..........kkk...",
"kkkkkkkkkkkEEk..",
"kLlllllllllkEEk.",
"kgggggggrggkEEk.",
"kddddddddddkkk..",
"kkkkkddkkkkk....",
".....kddk.......",
".....kddk.......",
".....kkkk.......",
"................",
"................",
"................"]


S['interceptor'] = [
"..............k.",
".............ksk",
"............kssk",
"...........kLsk.",
"..........kLsk..",
".........keek...",
"........kLsk....",
".......kLsk.....",
"......kLsk......",
".....kLsk.......",
"..kkkLsk........",
"..kddsk.........",
"...kdk..........",
"..kdkdk.........",
".kfk.kk.........",
".Fk............."]
S['nuclear_warhead'] = [
"................",
"......kkkk......",
".....kyyyyk.....",
"....kyykkyyk....",
"...kyykyykyyk...",
"...kykyyyykyk...",
"..kyyykyykyyyk..",
"..kyyyykkyyyyk..",
"..kyykyyyykyyk..",
"..kykyyyyyykyk..",
"..kyyyyyyyyyyk..",
"..kYYYYYYYYYYk..",
"..kddddddddddk..",
"..kgggggggggk...",
"...kkkkkkkkkk...",
"................"]
S['icbm'] = [
"..............k.",
".............kRk",
"............kssk",
"...........ksssk",
"..........ksyskk",
".........kssssk.",
"........kslssk..",
".......kkkkkk...",
"......kslssk....",
".....kslssk.....",
"....kslssk......",
"..kkkkkkk.......",
"..kddssk........",
"..kdddk.........",
".kfkdkk.........",
".Fk.kk.........."]
S['missile_truck'] = [
"................",
"................",
"................",
"................",
"..........kk....",
"........kkssk...",
"......kkssrk....",
"....kkssssk.....",
"..kksssskk......",
"kkkkkkkkkkkk....",
"kooooooooookkkk.",
"kOOOOOOOOOOkeek.",
"kOOOOOOOOOOkOOk.",
"kkdkkdkkkdkkdkk.",
".kbk.kbk.kbk.kbk",
"................"]

for n, rows in S.items():
    sprite(n, rows)

# ---- tank entity texture (256x256), camo + dark metal regions matching TankModel UVs ----
random.seed(7)
W = H = 256
px = []
base = [(78, 90, 46), (64, 74, 38), (96, 104, 58), (52, 58, 32)]
for y in range(H):
    for x in range(W):
        cx, cy = x // 7, y // 7
        r = random.Random(cx * 7919 + cy * 104729)
        c = base[r.randint(0, 3)] if r.random() < 0.6 else base[0]
        j = random.randint(-5, 5)
        px.append((max(0, min(255, c[0] + j)), max(0, min(255, c[1] + j)), max(0, min(255, c[2] + j)), 255))
def fill(x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[y * W + x] = fn(x, y)
# tracks (texOffs 0,0  box 10x14x64)
def tread(x, y):
    v = 28 if (x + y) % 6 < 3 else 44
    if x % 8 == 0 or y % 8 == 0:
        v = 18
    return (v, v, v + 3, 255)
fill(0, 0, 148, 78, tread)
# barrel, muzzle, mantlet: dark gun metal
def metal(x, y):
    v = 50 + random.randint(-4, 4)
    return (v, v + 3, v - 3, 255)
fill(150, 40, 226, 78, metal)
fill(0, 220, 80, 240, metal)
# hatch
fill(220, 150, 252, 160, metal)
write_png(os.path.join(ROOT, 'entity', 'tank.png'), W, H, px)

# ---- block textures (16x16) ----
def block_tex(name, fn):
    random.seed(sum(map(ord, name)))
    write_png(os.path.join(ROOT, 'block', name + '.png'), 16, 16, [fn(x, y) for y in range(16) for x in range(16)])

def steel(x, y):
    v = 112 + random.randint(-6, 6)
    if x in (0, 15) or y in (0, 15):
        v -= 30
    return (v, v + 2, v + 5, 255)
def pad_top(x, y):
    edge = x < 2 or x > 13 or y < 2 or y > 13
    if edge:
        return (220, 180, 30, 255) if ((x + y) // 2) % 2 == 0 else (30, 30, 30, 255)
    if 6 <= x <= 9 and 6 <= y <= 9:
        return (40, 42, 46, 255)
    return steel(x, y)
def pad_side(x, y):
    if y < 4:
        return (220, 180, 30, 255) if ((x + y) // 2) % 2 == 0 else (30, 30, 30, 255)
    return steel(x, y)
def missile_white(x, y):
    if 3 <= y <= 4:
        return (180, 40, 36, 255)
    v = 222 + random.randint(-6, 4)
    if x % 4 == 0:
        v -= 18
    return (v, v, v + 2, 255)
def missile_olive(x, y):
    if 3 <= y <= 4:
        return (210, 170, 40, 255) if (x // 2) % 2 == 0 else (25, 25, 25, 255)
    v = random.randint(-5, 5)
    c = (78 + v, 88 + v, 48 + v) if x % 4 else (60 + v, 70 + v, 36 + v)
    return c + (255,)
def nose_red(x, y):
    v = random.randint(-8, 8)
    return (170 + v, 36, 32, 255)
def nose_black(x, y):
    v = 30 + random.randint(-4, 4)
    return (v, v, v + 2, 255)
def console_side(x, y):
    v = 70 + random.randint(-4, 4)
    if y in (0, 15) or x in (0, 15) or y == 8:
        v = 45
    if 3 <= x <= 5 and 3 <= y <= 5:
        return (60, 200, 60, 255) if y == 4 and x == 4 else (40, 40, 44, 255)
    return (v, v + 2, v + 6, 255)
def console_top(x, y):
    v = 60 + random.randint(-4, 4)
    if x in (0, 15) or y in (0, 15):
        v = 40
    if 4 <= x <= 11 and 6 <= y <= 9:
        return (30, 30, 34, 255)
    return (v, v + 2, v + 6, 255)
def console_front(x, y):
    if x in (0, 15) or y in (0, 15):
        return (40, 42, 46, 255)
    if 1 <= x <= 14 and 1 <= y <= 9:
        cx, cy = x - 7.5, y - 5
        d = (cx * cx + cy * cy) ** 0.5
        g = 30
        if abs(d - 3.5) < 0.6 or x == 7 or y == 5:
            g = 120
        if (x, y) in ((10, 3), (5, 7)):
            return (230, 60, 50, 255)
        return (10, g + 40, 20, 255)
    if y >= 11:
        if y == 12 and x in (3, 6, 9, 12):
            return [(220, 50, 40, 255), (230, 190, 40, 255), (60, 200, 60, 255), (60, 120, 220, 255)][(x - 3) // 3]
        return (54, 56, 62, 255)
    return (70, 72, 78, 255)
block_tex('launch_pad_top', pad_top)
block_tex('launch_pad_side', pad_side)
block_tex('missile_cruise', missile_white)
block_tex('missile_ballistic', missile_olive)
block_tex('missile_nose_red', nose_red)
block_tex('missile_nose_black', nose_black)
block_tex('command_center_front', console_front)
block_tex('command_center_side', console_side)
block_tex('command_center_top', console_top)

def tubes(x, y):
    # 4 x 2 launch tubes seen from above
    cx, cy = x % 4, y % 8
    if x in (0, 15) or y in (0, 15):
        return (50, 54, 40, 255)
    if 1 <= cx <= 2 and 2 <= cy <= 5:
        return (20, 20, 22, 255) if (cx, cy) != (1, 2) else (60, 60, 64, 255)
    v = random.randint(-5, 5)
    return (84 + v, 92 + v, 60 + v, 255)
def ad_side(x, y):
    v = random.randint(-5, 5)
    c = (84 + v, 92 + v, 60 + v)
    if y in (0, 15) or x in (0, 15):
        c = (50, 54, 40)
    if 4 <= y <= 5 and 3 <= x <= 12:
        return (220, 220, 220, 255) if x % 3 else (30, 30, 30, 255)
    return c + (255,)
def ad_radar(x, y):
    if x in (0, 15) or y in (0, 15):
        return (40, 42, 46, 255)
    v = 120 + random.randint(-6, 6)
    if (x + y) % 4 == 0:
        v -= 30
    return (v - 20, v, v - 10, 255)
def complex_top(x, y):
    cx, cy = x - 7.5, y - 7.5
    if cx * cx + cy * cy < 30:
        v = 22 + random.randint(-4, 4)
        return (v, v, v, 255) if (x + y) % 2 else (60, 30, 20, 255)
    return pad_top(x, y)
def complex_side(x, y):
    if y < 3 or y > 12:
        return (220, 180, 30, 255) if ((x + y) // 2) % 2 == 0 else (30, 30, 30, 255)
    if 6 <= y <= 9 and 4 <= x <= 11:
        return (200, 40, 36, 255) if x in (4, 11) or y in (6, 9) else (30, 30, 30, 255)
    return steel(x, y)
def frame_deck(x, y):
    v = 92 + random.randint(-6, 6)
    if x in (0, 15) or y in (0, 15):
        v = 60
    if (x == 7 or y == 7) and random.random() < 0.9:
        v = 70
    if x in (3, 12) and y in (3, 12):
        return (40, 40, 44, 255)
    return (v, v + 2, v + 4, 255)
def frame_tower(x, y):
    # red steel lattice
    edge = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
    diag = abs(x - y) <= 1 or abs(x + y - 15) <= 1
    if edge or diag:
        v = random.randint(-8, 8)
        return (176 + v, 44 + v // 2, 36 + v // 2, 255)
    return (34, 30, 30, 255)
def frame_arm(x, y):
    if y in (0, 1, 14, 15):
        return (210, 170, 40, 255) if (x // 2) % 2 == 0 else (30, 30, 30, 255)
    v = 96 + random.randint(-6, 6)
    if x % 5 == 0:
        v -= 30
    return (v, v + 2, v + 4, 255)
block_tex('air_defense_tubes', tubes)
block_tex('air_defense_side', ad_side)
block_tex('air_defense_radar', ad_radar)
block_tex('icbm_complex_top', complex_top)
block_tex('icbm_complex_side', complex_side)
block_tex('launch_frame_deck', frame_deck)
block_tex('launch_frame_tower', frame_tower)
block_tex('launch_frame_arm', frame_arm)

# ---- long-range missile entity textures (64x64, regions match MissileModel) ----
def missile_entity(name, body_fn, nose_rgb, fin_rgb):
    random.seed(11)
    W2 = 64
    img = [(0, 0, 0, 0)] * (W2 * W2)
    def reg(x0, y0, x1, y1, fn):
        for y in range(y0, y1):
            for x in range(x0, x1):
                img[y * W2 + x] = fn(x, y)
    reg(0, 0, 24, 42, lambda x, y: body_fn(x, y % 16 if not (8 <= y <= 11 or 30 <= y <= 33) else 3))
    reg(24, 0, 40, 9, lambda x, y: nose_rgb)
    reg(24, 9, 32, 14, lambda x, y: nose_rgb)
    reg(24, 16, 40, 23, lambda x, y: (40, 40, 44, 255))
    reg(0, 44, 30, 53, lambda x, y: fin_rgb)
    reg(30, 42, 60, 64, lambda x, y: fin_rgb)
    write_png(os.path.join(ROOT, 'entity', name + '.png'), W2, W2, img)
missile_entity('cruise_missile', missile_white, (175, 38, 34, 255), (60, 62, 68, 255))
missile_entity('ballistic_missile', missile_olive, (30, 30, 32, 255), (40, 46, 28, 255))

def icbm_body(x, y):
    if 3 <= y <= 4:
        return (40, 40, 44, 255)
    v = 226 + random.randint(-5, 3)
    if x % 6 == 0:
        v -= 14
    return (v, v, v + 2, 255)
missile_entity('icbm', icbm_body, (36, 36, 40, 255), (50, 52, 58, 255))
def interceptor_body(x, y):
    if 3 <= y <= 4:
        return (40, 110, 200, 255)
    v = 214 + random.randint(-5, 5)
    return (v, v, v + 4, 255)
missile_entity('interceptor', interceptor_body, (60, 64, 70, 255), (90, 94, 100, 255))

# ---- missile truck entity texture (256x256), regions match TruckModel UVs ----
random.seed(21)
TW = 256
tpx = []
for y in range(TW):
    for x in range(TW):
        cx, cy = x // 6, y // 6
        r = random.Random(cx * 7919 + cy * 104729 + 3)
        c = base[r.randint(0, 3)] if r.random() < 0.55 else base[0]
        j = random.randint(-5, 5)
        tpx.append((max(0, min(255, c[0] + j)), max(0, min(255, c[1] + j)), max(0, min(255, c[2] + j)), 255))
def tfill(x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            tpx[y * TW + x] = fn(x, y)
def tyre(x, y):
    v = 26 if (x + y) % 4 < 2 else 36
    if 10 <= (x % 28) <= 17 and 13 <= y <= 16:
        v = 70
    return (v, v, v + 2, 255)
tfill(0, 0, 28, 20, tyre)
# cab windscreen on the front face (box at 0,120: front face u 16..46, v 136..153)
def glass(x, y):
    return (60, 90, 110, 255) if (x + y) % 7 else (140, 170, 190, 255)
tfill(18, 137, 44, 144, glass)
# rail: dark metal with yellow edge stripes
def rail(x, y):
    v = 52 + random.randint(-4, 4)
    if x % 30 == 0:
        return (210, 170, 40, 255)
    return (v, v + 2, v - 2, 255)
tfill(0, 160, 200, 230, rail)
write_png(os.path.join(ROOT, 'entity', 'missile_truck.png'), TW, TW, tpx)
print('generated', len(S), 'item textures + block, tank and missile textures')

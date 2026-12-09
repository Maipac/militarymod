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

# =====================================================================================
# ---- v1.2: jet, radar, satellite, sentry turret, silo, carrier, sniper scope ----
S2 = {}
S2['fighter_jet'] = [
"................",
".......kk.......",
"......kLlk......",
"......kele......",
"......klgk......",
".....kklgkk.....",
"...kkllggglkk...",
".kkllllggglllkk.",
"kllllllggglllllk",
".kkkkklggglkkkk.",
"......klgk......",
"......klgk......",
".....kklgkk.....",
"....kllkgkllk...",
"....kkkfkfkkk...",
"................"]
S2['spy_satellite'] = [
"................",
"................",
".......kk.......",
"......kssk......",
"eEeEk.kslk.kEeEe",
"EeEekkkslkkkeEeE",
"eEeEk.kslk.kEeEe",
"EeEek.kssk.keEeE",
"......kddk......",
".......kk.......",
"......kLLk......",
".....kL..Lk.....",
"....k......k....",
"................",
"................",
"................"]
S2['aircraft_bomb'] = [
"................",
".......kk.......",
"......kook......",
".....koPoOk.....",
".....kPooOk.....",
".....kPooOk.....",
".....kyyyYk.....",
".....kPooOk.....",
".....kPooOk.....",
".....koooOk.....",
"......kOOk......",
".......kk.......",
"......kddk......",
".....kdkkdk.....",
".....kk..kk.....",
"................"]
S2['aircraft_carrier'] = [
"................",
"................",
"................",
"................",
"...........kk...",
"..........kekk..",
"..........kggk..",
"kkkkkkkkkkkkkkkk",
"kggggsggggsggggk",
".klllllllllllll.",
"..kllllllllllk..",
"...kRRRRRRRRk...",
"eeeekkkkkkkkeeee",
"EeEeEeEeEeEeEeEe",
"................",
"................"]
for n, rows in S2.items():
    sprite(n, rows)

def hazard(x, y):
    return (220, 180, 30, 255) if ((x + y) // 3) % 2 == 0 else (28, 28, 30, 255)
def concrete(x, y):
    v = 128 + random.randint(-7, 7)
    if y in (0, 15) or x in (0, 15):
        v -= 22
    return (v, v, v + 3, 255)
def silo_top(x, y):
    if x < 2 or x > 13 or y < 2 or y > 13:
        return hazard(x, y)
    d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
    if d < 3.2:
        return (40, 42, 46, 255) if d < 2.2 else (200, 40, 36, 255)
    return concrete(x, y)
def silo_side(x, y):
    if 6 <= y <= 7:
        return hazard(x, y)
    return concrete(x, y)
def silo_lamp(x, y):
    if 5 <= x <= 10 and 5 <= y <= 10:
        return (255, 236, 160, 255) if 6 <= x <= 9 and 6 <= y <= 9 else (90, 90, 96, 255)
    return concrete(x, y)
def silo_hatch_top(x, y):
    if x in (0, 15) or y in (0, 15):
        return (60, 62, 66, 255)
    return (220, 180, 30, 255) if ((x - y) // 3) % 2 == 0 else (28, 28, 30, 255)
def grating(x, y):
    if x % 4 == 0 or y % 4 == 0:
        return (70, 72, 76, 255)
    return (26, 26, 28, 255)
def olive_metal(x, y):
    v = random.randint(-5, 5)
    if x in (0, 15) or y in (0, 15):
        return (44 + v, 52 + v, 30 + v, 255)
    if (x + 2 * y) % 11 == 0:
        return (58 + v, 66 + v, 38 + v, 255)
    return (78 + v, 88 + v, 50 + v, 255)
def turret_top(x, y):
    if 5 <= x <= 10 and 5 <= y <= 10:
        return (40, 42, 46, 255)
    return olive_metal(x, y)
def radar_side(x, y):
    v = 150 + random.randint(-6, 6)
    if x in (0, 15) or y in (0, 15):
        v -= 40
    if 3 <= y <= 12 and x % 3 == 1 and 2 <= x <= 13:
        v -= 55
    return (v, v + 2, v + 4, 255)
def radar_top(x, y):
    v = 140 + random.randint(-6, 6)
    if x in (0, 15) or y in (0, 15):
        v -= 40
    if 6 <= x <= 9 and 6 <= y <= 9:
        return (50, 52, 56, 255)
    return (v, v + 2, v + 4, 255)
def terminal_top(x, y):
    if x in (0, 15) or y in (0, 15):
        return (40, 42, 46, 255)
    if 2 <= x <= 13 and 2 <= y <= 9:
        r = random.Random(x * 31 + y * 17)
        land = r.random() < 0.6
        c = (40, 120, 60, 255) if land else (30, 70, 140, 255)
        if x == 8 and 4 <= y <= 7 or y == 5 and 6 <= x <= 10:
            c = (230, 50, 40, 255)
        return c
    if 11 <= y <= 13 and 2 <= x <= 13:
        return (90, 94, 100, 255) if (x + y) % 2 else (60, 62, 68, 255)
    return (70, 72, 78, 255)
def terminal_side(x, y):
    v = 72 + random.randint(-4, 4)
    if y in (0, 15) or x in (0, 15):
        v = 44
    d = ((x - 7.5) ** 2 + (y - 7) ** 2) ** 0.5
    if 3.5 < d < 5 and y < 9:
        return (70, 180, 230, 255)
    if 6 <= x <= 9 and 9 <= y <= 12:
        return (50, 52, 58, 255)
    return (v, v + 2, v + 6, 255)
def catapult_top(x, y):
    if 7 <= x <= 8:
        return (20, 20, 22, 255) if y % 4 else (220, 180, 30, 255)
    if x in (5, 10):
        return (220, 180, 30, 255)
    v = 72 + random.randint(-5, 5)
    return (v, v + 1, v + 3, 255)
block_tex('missile_silo_top', silo_top)
block_tex('missile_silo_side', silo_side)
block_tex('silo_wall', concrete)
block_tex('silo_lamp', silo_lamp)
block_tex('silo_hatch', silo_hatch_top)
block_tex('silo_floor', grating)
block_tex('sentry_turret_side', olive_metal)
block_tex('sentry_turret_top', turret_top)
block_tex('radar_station_side', radar_side)
block_tex('radar_station_top', radar_top)
block_tex('satellite_terminal_top', terminal_top)
block_tex('satellite_terminal_side', terminal_side)
block_tex('catapult_top', catapult_top)

def satellite_body(x, y):
    if 3 <= y <= 4:
        return (40, 170, 220, 255)
    v = 230 + random.randint(-5, 3)
    if x % 6 == 0:
        v -= 12
    return (v, v, v + 3, 255)
missile_entity('satellite_rocket', satellite_body, (40, 160, 220, 255), (70, 74, 82, 255))

def small_entity(name, w, h, base_fn, regions):
    random.seed(sum(map(ord, name)))
    img = [base_fn(x, y) for y in range(h) for x in range(w)]
    for (x0, y0, x1, y1, fn) in regions:
        for y in range(y0, y1):
            for x in range(x0, x1):
                img[y * w + x] = fn(x, y)
    write_png(os.path.join(ROOT, 'entity', name + '.png'), w, h, img)

def dark_metal(x, y):
    v = 40 + random.randint(-4, 4)
    return (v, v + 1, v + 3, 255)
small_entity('sentry_turret', 64, 32, olive_metal, [
    (16, 14, 40, 26, dark_metal),   # barrels
    (42, 6, 60, 12, dark_metal),    # muzzle brakes
    (32, 0, 44, 5, lambda x, y: (60, 160, 220, 255) if (x + y) % 3 else (30, 90, 140, 255)),  # sensor
])
def light_metal(x, y):
    v = 190 + random.randint(-6, 6)
    return (v, v + 2, v + 6, 255)
small_entity('radar_dish', 64, 32, light_metal, [
    (0, 0, 12, 7, dark_metal),
    (12, 0, 46, 8, dark_metal),
])

# fighter jet (256x256), regions match JetModel UVs
random.seed(31)
JW = 256
def jet_grey(x, y):
    v = random.randint(-4, 4)
    c = (112 + v, 120 + v, 128 + v)
    if x % 16 == 0 or y % 20 == 0:
        c = (92 + v, 98 + v, 106 + v)
    return c + (255,)
jpx = [jet_grey(x, y) for y in range(JW) for x in range(JW)]
def jfill(x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            jpx[y * JW + x] = fn(x, y)
def canopy(x, y):
    return (196, 160, 60, 255) if (x + y) % 9 == 0 else (70, 58, 30, 255)
jfill(60, 92, 112, 115, canopy)
jfill(40, 92, 60, 102, lambda x, y: (60, 64, 70, 255))                    # radome tip
jfill(160, 150, 200, 163, lambda x, y: (36, 34, 34, 255) if y % 3 else (70, 60, 50, 255))  # nozzles
jfill(60, 150, 70, 160, lambda x, y: (70, 72, 76, 255))                    # struts
jfill(70, 150, 86, 158, lambda x, y: (22, 22, 24, 255))                    # wheels
jfill(90, 150, 130, 170, lambda x, y: (230, 230, 232, 255) if x < 124 else (190, 40, 36, 255))  # rocket pods
jfill(130, 150, 160, 165, lambda x, y: (78, 88, 50, 255) if y != 156 else (210, 170, 40, 255))  # bombs
def fin(x, y):
    d = ((x - 218) ** 2 + (y - 172) ** 2) ** 0.5
    if d < 5:
        return (40, 60, 140, 255) if d >= 2.5 else (230, 230, 232, 255)
    return jet_grey(x, y)
jfill(200, 150, 236, 184, fin)
write_png(os.path.join(ROOT, 'entity', 'fighter_jet.png'), JW, JW, jpx)

# sniper scope overlay (256x256): black outside the lens, mil-dot reticle inside
SC = 256
spx = []
for y in range(SC):
    for x in range(SC):
        dx, dy = x - 127.5, y - 127.5
        d = (dx * dx + dy * dy) ** 0.5
        if d > 124:
            spx.append((0, 0, 0, 255))
            continue
        if d > 118:
            spx.append((0, 0, 0, int(255 * (d - 118) / 6)))
            continue
        ax, ay = abs(dx), abs(dy)
        on_h = ay < 1.0
        on_v = ax < 1.0
        thick_h = ay < 3.0 and ax > 60
        thick_v = ax < 3.0 and ay > 60
        if (thick_h or thick_v) and ((ax > 60 and ay < 3.0) or (ay > 60 and ax < 3.0)):
            spx.append((0, 0, 0, 255))
            continue
        if (on_h or on_v) and (ax > 3 or ay > 3):
            dot = False
            r = ax if on_h else ay
            if r > 6 and abs((r % 12) - 6) < 1.6 and r < 60:
                dot = True
            spx.append((0, 0, 0, 255) if True else (0, 0, 0, 0))
            continue
        if d < 1.6:
            spx.append((230, 30, 30, 255))
            continue
        # mil dots beside the thin lines
        hit = False
        for k in range(1, 5):
            for cx_, cy_ in ((k * 12, 0), (-k * 12, 0), (0, k * 12), (0, -k * 12)):
                if (dx - cx_) ** 2 + (dy - cy_) ** 2 < 4.0:
                    hit = True
        spx.append((0, 0, 0, 255) if hit else (0, 0, 0, 0))
write_png(os.path.join(ROOT, 'misc', 'sniper_scope.png'), SC, SC, spx)


# =====================================================================================
# ---- v1.3: gunship ----
S3 = {}
S3['gunship'] = [
"................",
".......kk.......",
"......kllk......",
"......kgek......",
"......kglk......",
".kk.kk.kglk.kk.kk",
"kLLkkLkglkkLkkLLk",
"kllllllgglllllllk",
".kkkkkkglgkkkkkk.",
"......kglk......",
"......kglk......",
"......kglk......",
".......kglk.....",
"....kkkkglkkkk..",
"....kllllllllk..",
".....kkkkkkkk..."]
S3['bofors_shell'] = [
"................",
"................",
".......kk.......",
"......kddk......",
"......kdgk......",
"......kddk......",
".....kryrRk.....",
".....kyyyYk.....",
".....kyFyYk.....",
".....kyyyYk.....",
".....kyFyYk.....",
".....kyyyYk.....",
".....kYYYYk.....",
"......kkkk......",
"................",
"................"]
S3['howitzer_shell'] = [
"................",
"......kkk.......",
".....kdgdk......",
".....kgldk......",
"....kdgldk......",
"....koooOk......",
"....kPooOk......",
"....kPooOk......",
"....kyyyYk......",
"....kyFyYk......",
"....kyyyYk......",
"....kyFyYk......",
"....kyyyYk......",
"....kYYYYk......",
".....kkkk.......",
"................"]
for n, rows in S3.items():
    rows = [r[:16] for r in rows]
    sprite(n, rows)

# gunship entity texture (256x256), regions match GunshipModel UVs
random.seed(130)
GW = 256
def gs_grey(x, y):
    v = random.randint(-3, 3)
    c = (72 + v, 76 + v, 80 + v)
    if x % 12 == 0 or y % 14 == 0:
        c = (60 + v, 63 + v, 67 + v)
    return c + (255,)
gpx = [gs_grey(x, y) for y in range(GW) for x in range(GW)]
def gfill(x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            gpx[y * GW + x] = fn(x, y)
def gs_dark(x, y):
    v = random.randint(-3, 3)
    return (40 + v, 42 + v, 45 + v, 255)
# portholes along both fuselage sides (west face 0..44, east face 68..112, rows 44..70)
for x0 in (0, 68):
    for k in range(4):
        cx = x0 + 6 + k * 11
        gfill(cx, 50, cx + 3, 53, lambda x, y: (24, 30, 38, 255))
# cockpit glazing: dark glass with frames
gfill(104, 72, 168, 88, lambda x, y: (70, 74, 78, 255) if x % 6 == 0 or y in (72, 87) else (24, 34, 48, 255))
# radome
gfill(64, 72, 104, 92, lambda x, y: (52, 55, 58, 255))
# engine nacelles slightly lighter, dark exhaust band
gfill(136, 104, 228, 152, lambda x, y: (34, 32, 30, 255) if 140 <= y < 144 else gs_grey(x, y)[:3] + (255,) if True else None)
# propellers: dark blades, yellow tips
gfill(184, 170, 190, 199, lambda x, y: (220, 190, 40, 255) if y < 172 or y > 196 else (28, 28, 30, 255))
gfill(192, 170, 250, 173, lambda x, y: (220, 190, 40, 255) if x < 195 or x > 246 else (28, 28, 30, 255))
# guns: dark gun metal, blackened muzzles
gfill(0, 208, 64, 220, gs_dark)
gfill(66, 208, 138, 224, gs_dark)
gfill(140, 208, 246, 232, gs_dark)
# sensor turret with lens
def sensor(x, y):
    if (x - 16) ** 2 + (y - 229) ** 2 < 6:
        return (60, 140, 210, 255)
    return gs_dark(x, y)
gfill(0, 222, 32, 236, sensor)
# rocket pods: olive with white noses
gfill(118, 234, 158, 254, lambda x, y: (230, 230, 232, 255) if x < 122 else (78, 88, 50, 255))
# wheels
gfill(92, 226, 116, 240, lambda x, y: (20, 20, 22, 255))
# tail fin: dark band near the top and a small yellow stripe
gfill(176, 0, 246, 84, lambda x, y: (46, 48, 52, 255) if 34 <= y < 40 else ((210, 170, 40, 255) if 44 <= y < 46 else gs_grey(x, y)))
write_png(os.path.join(ROOT, 'entity', 'gunship.png'), GW, GW, gpx)

# =====================================================================================
# ---- v1.4: SAM site, SAM missile, strike fighter ----
S4 = {}
S4['sam_missile'] = [
"..............k.",
".............ksk",
"............kssk",
"...........kssk.",
"..........krrk..",
".........kssk...",
"........kssk....",
".......kLsk.....",
"......kLsk......",
".....kLsk.......",
"..kkkLsk........",
"..kgdsk.........",
"...kdk..........",
"..kgkgk.........",
".kfk.kk.........",
".Fk............."]
S4['strike_jet'] = [
"................",
".......kk.......",
"......kddk......",
"......kede......",
"......keek......",
".....kkdgkk.....",
"..kkddggggddkk..",
".kdsdddggdddsdk.",
"kddsdddggdddsddk",
".kkkkkdggdkkkkk.",
"......kdgk......",
"......kdgk......",
".....kkdgkk.....",
"....kddkkddk....",
"....kkkfkfkkk...",
"................"]
for n, rows in S4.items():
    sprite(n, rows)

def sam_side(x, y):
    if y < 3:
        return hazard(x, y)
    return olive_metal(x, y)
def sam_top(x, y):
    d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
    if d < 5.5:
        return (40, 42, 46, 255) if d > 4.5 else (58, 62, 66, 255)
    return olive_metal(x, y)
def sam_tubes(x, y):
    cx, cy = (4 if x < 8 else 11), (4 if y < 8 else 11)
    d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    if d < 2.0:
        return (230, 230, 232, 255)
    if d < 3.2:
        return (180, 40, 36, 255)
    return olive_metal(x, y)
block_tex('sam_site_side', sam_side)
block_tex('sam_site_top', sam_top)
block_tex('sam_site_tubes', sam_tubes)

def sam_body(x, y):
    if 3 <= y <= 4:
        return (180, 40, 36, 255)
    if y == 7:
        return (40, 40, 44, 255)
    v = 226 + random.randint(-5, 3)
    return (v, v, v + 2, 255)
missile_entity('sam_missile', sam_body, (50, 52, 58, 255), (70, 74, 82, 255))

def dark_olive(x, y):
    v = random.randint(-4, 4)
    return (52 + v, 60 + v, 34 + v, 255)
def radar_panel(x, y):
    if x % 3 == 0 or y % 2 == 0:
        return (120, 124, 130, 255)
    return (36, 38, 42, 255)
def tube(x, y):
    # front caps (south face of the 4 x 3.5 x 14 box at 0,42)
    if 32 <= x < 36 and 56 <= y < 60:
        return (180, 40, 36, 255) if x in (32, 35) or y in (56, 59) else (230, 230, 232, 255)
    return olive_metal(x % 16, y % 16)
small_entity('sam_launcher', 64, 64, olive_metal, [
    (0, 14, 13, 25, dark_olive),   # cheeks
    (14, 14, 20, 25, dark_metal),  # mast
    (22, 14, 40, 20, radar_panel), # search radar
    (0, 26, 47, 41, dark_metal),   # launcher frame
    (0, 42, 36, 60, tube),         # tubes
])

# strike fighter (256x256), regions match StrikeJetModel UVs
random.seed(77)
SW = 256
def sj_grey(x, y):
    v = random.randint(-4, 4)
    c = (84 + v, 90 + v, 98 + v)
    if x % 16 == 0 or y % 20 == 0:
        c = (68 + v, 73 + v, 80 + v)
    return c + (255,)
spx = [sj_grey(x, y) for y in range(SW) for x in range(SW)]
def sfill(x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            spx[y * SW + x] = fn(x, y)
sfill(70, 96, 138, 127, lambda x, y: (196, 160, 60, 255) if (x + y) % 9 == 0 else (64, 54, 30, 255))      # tandem canopy
sfill(70, 96, 138, 127, lambda x, y: (60, 62, 66, 255) if x in (96, 97, 113) else spx[y * SW + x])          # canopy frames
sfill(44, 96, 70, 109, lambda x, y: (66, 70, 76, 255))                                                     # radome
sfill(138, 96, 184, 124, lambda x, y: (56, 60, 66, 255))                                                   # intakes
sfill(228, 0, 248, 13, lambda x, y: (36, 34, 34, 255) if y % 3 else (70, 60, 50, 255))                    # nozzles
sfill(192, 34, 200, 41, lambda x, y: (70, 72, 76, 255))                                                    # struts
sfill(200, 34, 216, 42, lambda x, y: (22, 22, 24, 255))                                                    # wheels
sfill(0, 208, 54, 235, lambda x, y: (176, 178, 182, 255) if (x + y) % 7 else (150, 152, 156, 255))       # cruise missiles
sfill(24, 232, 27, 235, lambda x, y: (40, 40, 44, 255))                                                    # seeker heads
sfill(54, 208, 78, 212, lambda x, y: (70, 72, 78, 255))                                                    # missile wings
sfill(78, 208, 102, 220, lambda x, y: (52, 55, 60, 255))                                                   # pylons
def sj_fin(x, y):
    d = ((x - 210) ** 2 + (y - 20) ** 2) ** 0.5
    if d < 5:
        return (40, 60, 140, 255) if d >= 2.5 else (230, 230, 232, 255)
    if 6 <= y < 8:
        return (200, 160, 40, 255)
    return sj_grey(x, y)
sfill(192, 0, 228, 34, sj_fin)
write_png(os.path.join(ROOT, 'entity', 'strike_jet.png'), SW, SW, spx)

# ---- v1.5: soldiers, teams, mines, spy plane, bomber, drones (see gen_textures_v15.py)
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gen_textures_v15.py'), encoding='utf-8').read(), 'gen_textures_v15.py', 'exec'))

print('generated', len(S), 'item textures + block, tank and missile textures')

# Textures of v1.5: soldiers, command tablet, team badge, landmine, spy plane, heavy bomber, bombs, drone, claymore, C4, smoke grenade.
# Executed at the end of gen_textures.py (shares its helpers: write_png, ROOT, random).
import math

TEAM_RGB = {'red': (208, 64, 64), 'blue': (64, 104, 216), 'green': (72, 184, 72), 'yellow': (224, 200, 48)}
MINE_MARKS = dict(TEAM_RGB, none=(150, 150, 154))


def canvas(w, h, fill=(0, 0, 0, 0)):
    return [fill] * (w * h)


def put(img, w, x, y, c):
    if 0 <= x < w and 0 <= y < len(img) // w:
        img[y * w + x] = c if len(c) == 4 else c + (255,)


def rect(img, w, x0, y0, x1, y1, fn):
    """Fill [x0, x1) x [y0, y1); fn is a colour or a function (x, y) -> colour."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            put(img, w, x, y, fn(x, y) if callable(fn) else fn)


def jitter(c, amount, rng):
    j = rng.randint(-amount, amount)
    return (max(0, min(255, c[0] + j)), max(0, min(255, c[1] + j)), max(0, min(255, c[2] + j)), 255)


# ---------------------------------------------------------------- soldier skins (64x64, HumanoidModel UVs)
SKIN = (222, 170, 130)
UNIFORM = (84, 96, 56)
UNIFORM_DARK = (60, 70, 40)
VEST = (66, 72, 54)
BOOTS = (34, 30, 28)


def box_faces(u, v, w, h, d):
    """Texture rectangles of a box, as dict name -> (x0, y0, x1, y1)."""
    return {
        'top': (u + d, v, u + d + w, v + d), 'bottom': (u + d + w, v, u + 2 * d + w, v + d),
        'right': (u, v + d, u + d, v + d + h), 'front': (u + d, v + d, u + d + w, v + d + h),
        'left': (u + d + w, v + d, u + 2 * d + w, v + d + h), 'back': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def soldier_skin(team, role):
    rng = random.Random(zlib.crc32((team + role).encode()))
    t = TEAM_RGB[team]
    img = canvas(64, 64)
    W = 64

    def camo(x, y):
        r = random.Random(x * 7919 + y * 104729 + 5)
        c = UNIFORM_DARK if (x // 3 + y // 3) % 3 == 0 and r.random() < 0.7 else UNIFORM
        return jitter(c, 6, r)

    # --- head (0,0 8x8x8): skin with a face on the front
    for name, (x0, y0, x1, y1) in box_faces(0, 0, 8, 8, 8).items():
        rect(img, W, x0, y0, x1, y1, lambda x, y: jitter(SKIN, 5, rng))
    fx0, fy0, fx1, fy1 = box_faces(0, 0, 8, 8, 8)['front']
    put(img, W, fx0 + 2, fy0 + 3, (36, 28, 24))
    put(img, W, fx0 + 5, fy0 + 3, (36, 28, 24))
    rect(img, W, fx0 + 3, fy0 + 6, fx0 + 5, fy0 + 7, (150, 90, 80))
    # hair on top / back of the head
    for name in ('top', 'back'):
        x0, y0, x1, y1 = box_faces(0, 0, 8, 8, 8)[name]
        rect(img, W, x0, y0, x1, y1, lambda x, y: jitter((70, 52, 36), 6, rng))
    # --- body (16,16 8x12x4)
    for name, (x0, y0, x1, y1) in box_faces(16, 16, 8, 12, 4).items():
        rect(img, W, x0, y0, x1, y1, camo)
    bx0, by0, bx1, by1 = box_faces(16, 16, 8, 12, 4)['front']
    rect(img, W, bx0 + 1, by0 + 1, bx1 - 1, by0 + 8, lambda x, y: jitter(VEST, 4, rng))       # plate carrier
    rect(img, W, bx0 + 1, by0 + 5, bx0 + 3, by0 + 7, lambda x, y: (46, 50, 38, 255))           # pouches
    rect(img, W, bx1 - 3, by0 + 5, bx1 - 1, by0 + 7, lambda x, y: (46, 50, 38, 255))
    rect(img, W, bx0, by0 + 9, bx1, by0 + 10, (50, 40, 30))                                     # belt
    rect(img, W, bx0 + 5, by0 + 2, bx0 + 7, by0 + 4, t + (255,))                                # team patch
    bk = box_faces(16, 16, 8, 12, 4)['back']
    rect(img, W, bk[0] + 2, bk[1] + 2, bk[2] - 2, bk[1] + 5, t + (255,))                        # team marking on the back
    # --- arms (40,16 4x12x4)
    for name, (x0, y0, x1, y1) in box_faces(40, 16, 4, 12, 4).items():
        rect(img, W, x0, y0, x1, y1, camo)
    for name in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = box_faces(40, 16, 4, 12, 4)[name]
        rect(img, W, x0, y0 + 1, x1, y0 + 3, t + (255,))                                        # armband
        rect(img, W, x0, y1 - 3, x1, y1, lambda x, y: jitter((40, 36, 32), 4, rng))             # gloves
    # --- legs (0,16 4x12x4)
    for name, (x0, y0, x1, y1) in box_faces(0, 16, 4, 12, 4).items():
        rect(img, W, x0, y0, x1, y1, camo)
        rect(img, W, x0, y1 - 3, x1, y1, lambda x, y: jitter(BOOTS, 4, rng))
    # --- hat layer (32,0 8x8x8): helmet / hat
    hat = box_faces(32, 0, 8, 8, 8)
    if role == 'sniper':
        def leaf(x, y):
            r = random.Random(x * 31 + y * 17)
            return jitter((50, 78, 36) if r.random() < 0.6 else (72, 96, 48), 8, r)
        for name, (x0, y0, x1, y1) in hat.items():
            rect(img, W, x0, y0, x1, y1 if name in ('top', 'bottom') else y0 + 6, leaf)
    elif role == 'medic':
        for name, (x0, y0, x1, y1) in hat.items():
            rect(img, W, x0, y0, x1, y1 if name in ('top', 'bottom') else y0 + 4, lambda x, y: jitter((232, 232, 236), 4, rng))
        x0, y0, x1, y1 = hat['front']
        rect(img, W, x0 + 3, y0, x0 + 5, y0 + 4, (200, 36, 36))                                  # red cross on the helmet
        rect(img, W, x0 + 2, y0 + 1, x0 + 6, y0 + 3, (200, 36, 36))
    else:
        for name, (x0, y0, x1, y1) in hat.items():
            rect(img, W, x0, y0, x1, y1 if name in ('top', 'bottom') else y0 + 4, lambda x, y: jitter((70, 80, 46), 5, rng))
        for name in ('right', 'front', 'left', 'back'):
            x0, y0, x1, y1 = hat[name]
            rect(img, W, x0, y0 + 3, x1, y0 + 4, t + (255,))                                    # team stripe on the helmet
        if role == 'gunner':
            x0, y0, x1, y1 = hat['front']
            rect(img, W, x0, y0 + 4, x1, y0 + 5, (30, 30, 30))                                  # shades / goggles strap
    return img


for _team in TEAM_RGB:
    for _role in ('rifleman', 'gunner', 'sniper', 'medic'):
        write_png(os.path.join(ROOT, 'entity', 'soldier', f'{_team}_{_role}.png'), 64, 64, soldier_skin(_team, _role))


# ---------------------------------------------------------------- item sprites (16x16)
def soldier_icon(role):
    rng = random.Random(len(role) * 13)
    img = canvas(16, 16)
    helmet = (70, 80, 46)
    if role == 'medic':
        helmet = (228, 228, 232)
    if role == 'sniper':
        helmet = (58, 86, 40)
    # helmet dome
    for y in range(2, 8):
        half = 3 + (1 if y >= 4 else 0) + (1 if y >= 6 else 0)
        for x in range(8 - half, 8 + half):
            put(img, 16, x, y, jitter(helmet, 6, rng))
    rect(img, 16, 3, 7, 13, 8, lambda x, y: jitter((helmet[0] - 18, helmet[1] - 18, helmet[2] - 18), 3, rng))   # brim
    # face
    rect(img, 16, 5, 8, 11, 12, lambda x, y: jitter(SKIN, 5, rng))
    put(img, 16, 6, 9, (36, 28, 24))
    put(img, 16, 9, 9, (36, 28, 24))
    # shoulders
    rect(img, 16, 2, 12, 14, 16, lambda x, y: jitter(UNIFORM, 5, rng))
    rect(img, 16, 6, 12, 10, 13, lambda x, y: jitter(SKIN, 4, rng))
    # role accent
    if role == 'medic':
        rect(img, 16, 7, 3, 9, 7, (200, 36, 36))
        rect(img, 16, 6, 4, 10, 6, (200, 36, 36))
    elif role == 'gunner':
        for x in range(3, 13, 2):
            put(img, 16, x, 14, (230, 190, 60))
    elif role == 'sniper':
        for x, y in ((4, 3), (11, 4), (6, 2), (9, 6), (5, 6)):
            put(img, 16, x, y, (96, 120, 60))
    else:
        rect(img, 16, 4, 5, 12, 6, (190, 190, 196))
    # outline
    out = list(img)
    for y in range(16):
        for x in range(16):
            if img[y * 16 + x][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and img[ny * 16 + nx][3] != 0:
                        out[y * 16 + x] = (20, 22, 16, 255)
                        break
    return out


for _role in ('rifleman', 'gunner', 'sniper', 'medic'):
    write_png(os.path.join(ROOT, 'item', f'soldier_{_role}.png'), 16, 16, soldier_icon(_role))


def tablet_icon():
    img = canvas(16, 16)
    rect(img, 16, 3, 1, 13, 15, (36, 38, 42))
    rect(img, 16, 4, 2, 12, 12, (14, 40, 22))
    for i in range(4, 12):
        put(img, 16, i, 7, (40, 120, 60))
    for i in range(2, 12):
        put(img, 16, 8, i, (40, 120, 60))
    for x, y in ((6, 4), (10, 9), (5, 10)):
        put(img, 16, x, y, (240, 70, 60))
    put(img, 16, 8, 7, (250, 230, 90))
    rect(img, 16, 6, 13, 10, 14, (90, 94, 100))
    rect(img, 16, 3, 1, 13, 2, (70, 74, 80))
    rect(img, 16, 3, 14, 13, 15, (24, 26, 30))
    return img


write_png(os.path.join(ROOT, 'item', 'command_tablet.png'), 16, 16, tablet_icon())


def badge_icon():
    img = canvas(16, 16)
    cols = [TEAM_RGB['red'], TEAM_RGB['blue'], TEAM_RGB['green'], TEAM_RGB['yellow']]
    # shield, split into four quarters
    for y in range(1, 15):
        w = 6 if y < 9 else max(0, 6 - (y - 8))
        for x in range(8 - w, 8 + w):
            q = (0 if x < 8 else 1) + (0 if y < 8 else 2)
            put(img, 16, x, y, cols[q] + (255,))
    out = list(img)
    for y in range(16):
        for x in range(16):
            if img[y * 16 + x][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and img[ny * 16 + nx][3] != 0:
                        out[y * 16 + x] = (30, 30, 34, 255)
                        break
    return out


write_png(os.path.join(ROOT, 'item', 'team_badge.png'), 16, 16, badge_icon())


# ---------------------------------------------------------------- landmine block textures (16x16)
def mine_top(mark):
    rgb = MINE_MARKS[mark]

    def fn(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        r = random.Random(x * 13 + y * 7)
        if d > 7.6:
            return (0, 0, 0, 0)
        if d > 6.2:
            return jitter((52, 56, 50), 4, r)          # rim
        if d < 2.0:
            return jitter((30, 30, 32), 3, r)          # pressure plate
        if 3.6 < d < 4.8:
            return rgb + (255,)                        # team ring
        return jitter((92, 100, 64), 6, r)             # olive casing
    return fn


for _mark in MINE_MARKS:
    img = [mine_top(_mark)(x, y) for y in range(16) for x in range(16)]
    # the model uses a square footprint, so fill the corners with the rim colour instead of transparency
    img = [p if p[3] else (44, 48, 42, 255) for p in img]
    write_png(os.path.join(ROOT, 'block', f'landmine_top_{_mark}.png'), 16, 16, img)


def mine_side(x, y):
    r = random.Random(x * 5 + y * 11)
    return jitter((60, 66, 48), 6, r) if y not in (0, 15) else (40, 44, 36, 255)


block_tex('landmine_side', mine_side)


# ---------------------------------------------------------------- spy plane (256x256, regions match SpyPlaneModel)
def spy_plane_texture():
    W = 256
    img = canvas(W, W, (0, 0, 0, 0))
    rng = random.Random(1956)

    def paint(x, y):
        # matte black-blue composite skin with panel lines
        v = rng.randint(-3, 3)
        c = (36 + v, 40 + v, 49 + v)
        if x % 24 == 0 or y % 20 == 0:
            c = (27 + v, 30 + v, 38 + v)
        elif (x * 7 + y * 13) % 97 == 0:
            c = (50 + v, 55 + v, 64 + v)
        return c + (255,)

    rect(img, W, 0, 0, 200, 60, paint)
    # canopy glass: dark amber with frames and glints
    rect(img, W, 0, 64, 50, 88, lambda x, y: (190, 150, 52, 255) if (x + y) % 11 == 0 else (66, 54, 30, 255) if x % 14 else (30, 30, 34, 255))
    # dark parts: intakes, radome, camera bay, nozzle
    rect(img, W, 0, 90, 120, 126, lambda x, y: jitter((22, 24, 28), 3, rng) if y % 6 else jitter((12, 12, 14), 2, rng))
    # tyres and struts
    rect(img, W, 0, 128, 30, 142, lambda x, y: (16, 16, 18, 255) if (x + y) % 5 else (58, 60, 64, 255))
    rect(img, W, 60, 128, 80, 142, lambda x, y: jitter((92, 96, 102), 4, rng))
    # tail fin: paint with a pale roundel and a thin red stripe
    def fin(x, y):
        # fin boxes are 2 x 14 x 14 at (130, 64): the large side faces are x 130-144 and 146-160, y 78-92
        for cx in (137, 153):
            d = math.hypot(x - cx, y - 85)
            if d < 4.0:
                return (200, 204, 210, 255) if d > 2.0 else (60, 70, 120, 255)
        if y in (80, 81) and (130 <= x < 144 or 146 <= x < 160):
            return (150, 40, 36, 255)
        return paint(x, y)

    rect(img, W, 130, 64, 170, 96, fin)
    write_png(os.path.join(ROOT, 'entity', 'spy_plane.png'), W, W, img)


spy_plane_texture()

sprite('spy_plane', [
    "................",
    ".......kk.......",
    ".......kk.......",
    "......kddk......",
    "......kdek......",
    "......kddk......",
    "kkkkkkkddkkkkkkk",
    "kddddddddddddddk",
    ".kkkkkkddkkkkkk.",
    "......kddk......",
    "......kddk......",
    "......kddk......",
    ".....kkddkk.....",
    "....kddddddk....",
    ".....kkkkkk.....",
    "................"])


# ---------------------------------------------------------------- heavy bomber (256x256, regions match HeavyBomberModel)
def bomber_texture():
    W = 256
    img = canvas(W, W, (0, 0, 0, 0))
    rng = random.Random(1944)

    def paint(x, y):
        # olive drab skin, riveted panels
        v = rng.randint(-3, 3)
        c = (82 + v, 92 + v, 64 + v)
        if x % 32 == 0 or y % 24 == 0:
            c = (62 + v, 70 + v, 48 + v)
        elif (x * 5 + y * 11) % 61 == 0:
            c = (104 + v, 114 + v, 84 + v)
        return c + (255,)

    rect(img, W, 0, 0, 200, 90, paint)
    # glazing: pale glass in a dark frame grid
    rect(img, W, 0, 92, 90, 136, lambda x, y: (40, 44, 46, 255) if x % 7 == 0 or y % 7 == 0 else (150 + rng.randint(-6, 6), 186, 200, 255))
    # dark parts: turret, radome, bomb bay doors, propeller hubs
    rect(img, W, 0, 138, 120, 182, lambda x, y: jitter((30, 32, 34), 3, rng) if (x + y) % 9 else (52, 54, 56, 255))

    def fin(x, y):
        # fin boxes are 4 x 34 x 34 at (130, 92): large side faces x 130-164 and 168-202, y 126-160
        if 130 <= x < 164 or 168 <= x < 202:
            for cx in (147, 185):
                d = math.hypot(x - cx, y - 143)
                if d < 7.0:
                    return (222, 224, 228, 255) if d > 4.0 else (50, 64, 120, 255)
            if 128 <= y < 133:
                return (214, 176, 44, 255)       # yellow identification band
        return paint(x, y)

    rect(img, W, 130, 92, 206, 160, fin)
    rect(img, W, 0, 186, 50, 210, lambda x, y: (18, 18, 20, 255) if (x + y) % 6 else (60, 62, 66, 255))
    rect(img, W, 60, 186, 80, 200, lambda x, y: jitter((96, 100, 106), 4, rng))
    rect(img, W, 100, 186, 170, 216, lambda x, y: (214, 176, 44, 255) if y % 29 in (0, 1) or x % 58 < 2 else (26, 26, 28, 255))
    write_png(os.path.join(ROOT, 'entity', 'heavy_bomber.png'), W, W, img)


bomber_texture()

sprite('heavy_bomber', [
    ".......kk.......",
    ".......kk.......",
    "......kddk......",
    "..kk..keek..kk..",
    "..kd..kddk..dk..",
    "kkkkkkkooOkkkkkk",
    "kooooooooooooook",
    "kooooooooooooook",
    "kkkkkkkooOkkkkkk",
    "..kd..kooOk.dk..",
    "..kk..kooOk.kk..",
    "......kooOk.....",
    ".....kkooOkk....",
    "....kooooooOk...",
    ".....kkkkkkk....",
    "................"])
sprite('giant_bomb', [
    "................",
    "......kkkk......",
    ".....kooooOk....",
    "....kPooooOOk...",
    "....kPooooOOk...",
    "....kyyyyyYYk...",
    "....kPooooOOk...",
    "....kPooooOOk...",
    "....kPooooOOk...",
    ".....kooooOk....",
    "......kOOOk.....",
    ".....kddkdk.....",
    "....kdkkkkdk....",
    "....kk....kk....",
    "................",
    "................"])
sprite('incendiary_bomb', [
    "................",
    "........ff......",
    ".......fFFf.....",
    "......kffffk....",
    ".....krrrrrRk...",
    ".....krrrrrRk...",
    ".....kyyyyyYk...",
    ".....krrrrrRk...",
    ".....krrrrrRk...",
    "......krrrRk....",
    ".......kRRk.....",
    "......kddkdk....",
    ".....kdkkkkdk...",
    ".....kk....kk...",
    "................",
    "................"])
sprite('bunker_buster', [
    ".......kk.......",
    "......kLsk......",
    "......kLsk......",
    ".....kdLsgk.....",
    ".....kdgggk.....",
    ".....kdggdk.....",
    ".....kyyyyk.....",
    ".....kdggdk.....",
    ".....kdggdk.....",
    ".....kdggdk.....",
    ".....kkdgkk.....",
    "......kddk......",
    ".....kdkkdk.....",
    ".....kk..kk.....",
    "................",
    "................"])


# ---------------------------------------------------------------- drones (64x64, regions match DroneModel)
def drone_texture(kamikaze):
    W = 64
    img = canvas(W, W, (0, 0, 0, 0))
    rng = random.Random(77 if kamikaze else 78)
    base = (92, 100, 62) if kamikaze else (204, 208, 214)
    line = (66, 74, 44) if kamikaze else (150, 156, 166)
    stripe = (214, 170, 52) if kamikaze else (60, 120, 200)

    def paint(x, y):
        c = base
        if x % 8 == 0 or y % 8 == 0:
            c = line
        elif y == 11 or y == 12:
            c = stripe
        return jitter(c, 4, rng)

    rect(img, W, 0, 0, 32, 16, paint)
    rect(img, W, 0, 16, 40, 32, lambda x, y: jitter((30, 32, 36), 3, rng) if (x + y) % 9 else jitter((18, 18, 20), 2, rng))
    rect(img, W, 0, 32, 40, 40, lambda x, y: jitter((52, 54, 58), 3, rng))
    lens = (200, 50, 40, 255) if kamikaze else (60, 130, 220, 255)
    rect(img, W, 40, 16, 56, 24, lambda x, y: lens if (x + y) % 5 == 0 else (14, 18, 26, 255))

    def warhead(x, y):
        if (x // 3) % 4 == 3:
            return jitter((214, 170, 52), 3, rng)
        return jitter((100, 108, 66) if kamikaze else base, 4, rng)

    rect(img, W, 0, 40, 32, 56, warhead)
    # nose cap of the warhead: red
    rect(img, W, 0, 51, 32, 56, lambda x, y: jitter((176, 40, 36), 3, rng) if kamikaze else jitter(base, 3, rng))
    write_png(os.path.join(ROOT, 'entity', 'kamikaze_drone.png' if kamikaze else 'recon_drone.png'), W, W, img)


drone_texture(False)
drone_texture(True)

sprite('recon_drone', [
    "................",
    "..kk........kk..",
    ".kLLk......kLLk.",
    "..kk.k....k.kk..",
    "....kkk..kkk....",
    ".....kddddk.....",
    "......kssdk.....",
    ".....kssssdk....",
    ".....kseesdk....",
    ".....kseesdk....",
    "......kddk......",
    "....kkk..kkk....",
    "..kk.k....k.kk..",
    ".kLLk......kLLk.",
    "..kk........kk..",
    "................"])
sprite('kamikaze_drone', [
    "................",
    "..kk........kk..",
    ".kLLk......kLLk.",
    "..kk.k....k.kk..",
    "....kkk..kkk....",
    ".....kooook.....",
    "......krrk......",
    ".....kryyrk.....",
    ".....koyyok.....",
    ".....koooOk.....",
    "......kOOk......",
    "....kkk..kkk....",
    "..kk.k....k.kk..",
    ".kLLk......kLLk.",
    "..kk........kk..",
    "................"])
sprite('smoke_grenade', [
    "................",
    ".....ss.........",
    "....sLLs..s.....",
    "...sLLs..sLs....",
    "....ss....ss....",
    ".....kddk.......",
    "....kLddgk......",
    "....kgyyggk.....",
    "....kdddddk.....",
    "....kgdddgk.....",
    "....kgyyggk.....",
    "....kdddddk.....",
    "....kkddkkk.....",
    ".....kkkk.......",
    "................",
    "................"])
sprite('detonator', [
    "................",
    "..........kk....",
    "..........kd....",
    "..........kd....",
    "...kkkkkkkkkkk..",
    "..kddddddddddgk.",
    "..kdggggggggdgk.",
    "..kdgbbbbbbgdgk.",
    "..kdgbrrrrbgdgk.",
    "..kdgbrrrrbgdgk.",
    "..kdgbbbbbbgdgk.",
    "..kdggggggggdgk.",
    "..kddydyddydd.k.",
    "..kddddddddddgk.",
    "...kkkkkkkkkkk..",
    "................"])


# ---------------------------------------------------------------- claymore and C4 block textures (16x16)
def claymore_front(mark):
    rgb = MINE_MARKS[mark]

    def fn(x, y):
        r = random.Random(x * 17 + y * 3 + 1)
        if y in (0, 15) or x in (0, 15):
            return jitter((44, 50, 34), 3, r)
        if y in (2, 3):
            return rgb + (255,)                      # team stripe
        # "FRONT TOWARD ENEMY" as a few dark dashes
        if y in (7, 9, 11) and 3 <= x <= 12 and (x + y) % 3:
            return jitter((30, 34, 24), 3, r)
        return jitter((84, 94, 56), 5, r)
    return fn


for _mark in MINE_MARKS:
    write_png(os.path.join(ROOT, 'block', f'claymore_front_{_mark}.png'), 16, 16,
              [claymore_front(_mark)(x, y) for y in range(16) for x in range(16)])


def claymore_side(x, y):
    r = random.Random(x * 5 + y * 11 + 2)
    return jitter((58, 66, 44), 5, r) if y not in (0, 15) else (38, 44, 32, 255)


block_tex('claymore_side', claymore_side)


def c4_top(mark):
    rgb = MINE_MARKS[mark]

    def fn(x, y):
        r = random.Random(x * 31 + y * 7 + 3)
        if y in (0, 15) or x in (0, 15):
            return jitter((176, 164, 132), 3, r)
        if 5 <= y <= 7 and 2 <= x <= 13:
            return rgb + (255,)                       # team tape
        if 10 <= y <= 12 and 3 <= x <= 7:
            return (30, 34, 30, 255) if (x + y) % 2 else (60, 220, 90, 255)   # little display
        return jitter((206, 194, 160), 5, r)
    return fn


for _mark in MINE_MARKS:
    write_png(os.path.join(ROOT, 'block', f'c4_top_{_mark}.png'), 16, 16, [c4_top(_mark)(x, y) for y in range(16) for x in range(16)])


def c4_side(x, y):
    r = random.Random(x * 3 + y * 13 + 4)
    if y in (0, 15):
        return jitter((170, 158, 126), 3, r)
    return jitter((196, 184, 150), 5, r)


block_tex('c4_side', c4_side)


# ---------------------------------------------------------------- artillery (regions match ArtilleryModel)
def paint_box(img, W, u, v, w, h, d, base, rng, edge=None, mark=None):
    """Paints the six faces of a box laid out like ModelPart does (see box_faces)."""
    for name, (x0, y0, x1, y1) in box_faces(u, v, w, h, d).items():
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = base
                if edge and (x == x0 or x == x1 - 1 or y == y0 or y == y1 - 1):
                    c = edge
                elif mark and (x + y) % 7 == 0:
                    c = mark
                put(img, W, x, y, jitter(c, 4, rng))


OLIVE, OLIVE_DARK, STEEL, STEEL_DARK, TYRE = (86, 98, 62), (62, 72, 44), (92, 96, 104), (48, 51, 57), (30, 30, 32)


def mortar_texture():
    W = 64
    img = canvas(W, W, (0, 0, 0, 0))
    rng = random.Random(311)
    paint_box(img, W, 0, 0, 14, 2, 14, STEEL, rng, STEEL_DARK)          # base plate
    paint_box(img, W, 0, 16, 2, 12, 2, STEEL_DARK, rng)                 # bipod legs
    paint_box(img, W, 8, 16, 2, 12, 2, STEEL_DARK, rng)
    paint_box(img, W, 16, 16, 6, 4, 6, OLIVE_DARK, rng, STEEL_DARK)     # mount
    paint_box(img, W, 0, 26, 3, 3, 24, OLIVE, rng, OLIVE_DARK, STEEL)   # tube
    paint_box(img, W, 0, 54, 5, 5, 3, STEEL_DARK, rng)                  # muzzle ring
    paint_box(img, W, 20, 54, 4, 4, 3, STEEL_DARK, rng)                 # breech cap
    write_png(os.path.join(ROOT, 'entity', 'mortar.png'), W, W, img)


def howitzer_texture():
    W = 128
    img = canvas(W, W, (0, 0, 0, 0))
    rng = random.Random(312)

    def tyre(x, y):
        return jitter(TYRE if (x + y) % 4 else (44, 44, 46), 3, rng)

    for name, (x0, y0, x1, y1) in box_faces(0, 0, 3, 20, 20).items():
        for y in range(y0, y1):
            for x in range(x0, x1):
                hub = name in ('right', 'left') and 5 <= x - x0 <= 14 and 5 <= y - y0 <= 14
                put(img, W, x, y, jitter(STEEL, 4, rng) if hub else tyre(x, y))
    paint_box(img, W, 0, 42, 22, 6, 20, OLIVE, rng, OLIVE_DARK, STEEL)  # carriage
    paint_box(img, W, 0, 70, 4, 3, 26, OLIVE_DARK, rng, STEEL_DARK)     # trails
    paint_box(img, W, 64, 70, 22, 12, 2, OLIVE, rng, OLIVE_DARK, STEEL) # gun shield
    paint_box(img, W, 64, 86, 12, 5, 12, OLIVE_DARK, rng, STEEL_DARK)   # mount
    paint_box(img, W, 48, 0, 5, 5, 34, STEEL, rng, STEEL_DARK)          # barrel
    paint_box(img, W, 88, 42, 8, 8, 6, STEEL_DARK, rng)                 # muzzle brake
    paint_box(img, W, 0, 100, 8, 8, 20, OLIVE, rng, OLIVE_DARK)         # recoil cradle
    paint_box(img, W, 60, 100, 7, 7, 8, STEEL_DARK, rng)                # breech
    write_png(os.path.join(ROOT, 'entity', 'howitzer.png'), W, W, img)


mortar_texture()
howitzer_texture()

sprite('mortar', [
    "................",
    "..........kkk...",
    ".........kLLlk..",
    "........kLllgk..",
    ".......kLllgk...",
    "......kLllgk....",
    ".....kLllgk.....",
    "....kLlgdk......",
    "...kolgdk.......",
    "...kPoOk.k......",
    "..kk.kOk.dk.....",
    "..kd.k.k..dk....",
    ".kd..k.k...dk...",
    "kkkkkkkkkkkkkkk.",
    "kddddddddddddgk.",
    "kkkkkkkkkkkkkkk."])
sprite('howitzer', [
    "................",
    "............kkk.",
    "...........kLLk.",
    "..........kLlgk.",
    ".........kLlgk..",
    "........kLlgk...",
    "...kkk.kLlgk....",
    "..kooPkLlgk.....",
    "..kooOkkgk......",
    ".kkoookkOk......",
    "kddkkkkkkkk.....",
    "kdgdkOooPOk.....",
    "kdgdkkkkkkkk....",
    "kddkdkk.....kk..",
    ".kkk.kdk...kddk.",
    "......kkkkkkkkk."])
sprite('mortar_shell', [
    "................",
    "......kkk.......",
    ".....kLlgk......",
    ".....klggk......",
    "....koPooOk.....",
    "....kPooooOk....",
    "....kPooooOk....",
    "....kyyyyYk.....",
    "....kPooooOk....",
    "....kPooooOk....",
    ".....kPooOk.....",
    ".....kooOOk.....",
    "....kdkkkkdk....",
    "...kdgk..kgdk...",
    "...kkk....kkk...",
    "................"])
sprite('smoke_mortar_shell', [
    "................",
    "......kkk.......",
    ".....kLlgk......",
    ".....klggk......",
    "....kgLlllgk....",
    "....kLsssslk....",
    "....kLsssslk....",
    "....kssssssk....",
    "....kLsssslk....",
    "....kLlllllk....",
    ".....kgllgk.....",
    ".....kgggdk.....",
    "....kdkkkkdk....",
    "...kdgk..kgdk...",
    "...kkk....kkk...",
    "................"])

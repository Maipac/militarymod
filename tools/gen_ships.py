#!/usr/bin/env python3
"""
Warship models for the mod: box layouts, automatic UV packing, textures, the Java model code and a preview.

    python3 tools/gen_ships.py            # writes textures + client/.../ShipParts.java
    python3 tools/gen_ships.py --preview DIR   # additionally renders preview PNGs into DIR

Ship frame (blocks): x to port (left), y above the waterline, z to the bow.  The model is rendered with a scale
of 4 (one model unit = a quarter of a block), so every box size is rounded to quarter blocks.

UV layout (as in vanilla): a box of (w, h, d) units takes (2d + 2w) x (d + h) texels.  Orientation of the faces
(derived from ModelPart.Cube):
  top    : u -> +x (port),  v -> toward the bow          bottom : u -> +x,  v -> toward the stern
  bow    : u -> +x,  v down                              stern  : u -> -x,  v down
  starb. : u -> toward the bow, v down                   port   : u -> toward the stern, v down
"""
import math, os, sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
TEX_DIR = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures', 'entity')
JAVA_OUT = os.path.join(HERE, '..', 'src', 'client', 'java', 'de', 'militarymod', 'client', 'ShipParts.java')
SCALE = 4.0          # model units per block
DRAFT = 1.2          # the entity origin is this far below the waterline
TEX = 512


class Box:
    def __init__(self, mat, x, y, z, w, h, d, group='hull', rot=None, wl=0, **opts):
        self.mat, self.group, self.rot, self.wl, self.opts = mat, group, rot, wl, opts
        self.x, self.y, self.z = x, y, z
        # sizes in whole units
        self.W, self.H, self.D = max(1, round(w * SCALE)), max(1, round(h * SCALE)), max(1, round(d * SCALE))
        self.w, self.h, self.d = self.W / SCALE, self.H / SCALE, self.D / SCALE
        self.u = self.v = 0

    @property
    def tex_w(self):
        return 2 * (self.D + self.W)

    @property
    def tex_h(self):
        return self.D + self.H


class Ship:
    def __init__(self, key, length, beam, tex=TEX):
        self.key, self.length, self.beam, self.tex = key, length, beam, tex
        self.boxes = []
        self.groups = {'hull': dict(parent=None, pivot=None)}
        self.rng = np.random.default_rng(abs(hash(key)) % 2**32)

    def group(self, name, parent='hull', pivot=None):
        self.groups[name] = dict(parent=parent, pivot=pivot)

    def box(self, *a, **k):
        b = Box(*a, **k)
        self.boxes.append(b)
        return b

    def sym(self, mat, x, y, z, w, h, d, **k):
        """Mirrored pair of boxes: x is the port-side min corner, the twin is mirrored about the centreline."""
        self.box(mat, x, y, z, w, h, d, **k)
        self.box(mat, -x - w, y, z, w, h, d, **k)

    def bow(self, mat, z0, z1, half, y, h, wl=0, plate=0.75):
        """Pointed bow: two thin rotated plates along the hull lines, the inside filled with stepped boxes."""
        L = z1 - z0
        phi = math.atan2(half, L)
        slope = half / L
        inset = plate / math.cos(phi)
        for sgn in (1, -1):
            # the plate is built at the pivot; local x runs inward from the hull line, z along it towards the tip
            b = Box(mat, -plate if sgn > 0 else 0.0, y, 0.0, plate, h, math.hypot(half, L), rot=(sgn * half, z0, -sgn * math.degrees(phi)), wl=wl)
            if sgn < 0:
                b.y -= 0.02    # keep the two plates from fighting over the same top face
            self.boxes.append(b)
        step = 0.9 * inset / slope
        z = z0
        while half - slope * (z - z0) - inset > 0.2:
            w = half - slope * (z - z0) - inset
            n = max(1, round(min(step, z1 - z) * SCALE) / SCALE)
            self.boxes.append(Box(mat, -w, y, z, 2 * w, h, n))
            z += n


# ---------------------------------------------------------------------------------------------------- painting

PAL = dict(
    hull=(98, 106, 114), hull_d=(78, 84, 92), deck=(76, 80, 78), deck_l=(92, 96, 92), super=(150, 156, 162), super_d=(112, 118, 126),
    glass=(40, 62, 84), glass_l=(70, 100, 128), dark=(46, 48, 53), black=(24, 24, 27), red=(150, 40, 36), white=(215, 218, 222),
    funnel=(120, 126, 134), radar=(176, 180, 186), vls=(52, 56, 60), jet=(142, 150, 158), asphalt=(60, 64, 64), yellow=(214, 178, 60),
    olive=(78, 88, 64), array=(60, 92, 104),
)


def col(name, amp=0, rng=None, shape=None):
    base = np.array(PAL[name] if isinstance(name, str) else name, dtype=int)
    if shape is None:
        return base
    arr = np.zeros(shape + (3,), dtype=int) + base
    if amp and rng is not None:
        arr += rng.integers(-amp, amp + 1, shape + (1,))
    return arr


def paint_face(ship, b, face, W, H):
    """Returns an (H, W, 3) array for a face of box b (rows run downward, columns as in the UV layout)."""
    rng = ship.rng
    m = b.mat
    img = np.zeros((H, W, 3), dtype=int)
    side = face in ('bow', 'stern', 'port', 'stbd')
    if m == 'hull':
        if side:
            img = col('hull', 5, rng, (H, W))
            for x in range(0, W, 12):
                img[:, x] -= 12
            for y in range(H // 2, H, max(6, H // 3)):
                img[y, :] -= 10
            if b.wl:
                rows = min(H, b.wl)
                img[H - rows:, :] = col('red', 6, rng, (rows, W))
                if H - rows - 1 >= 0:
                    img[H - rows - 1, :] = col('white')
        elif face == 'top':
            img = col('deck', 5, rng, (H, W))
            for y in range(0, H, 14):
                img[y, :] += 12
            for x in range(0, W, 16):
                img[:, x] += 8
        else:
            img = col('red', 6, rng, (H, W))
    elif m == 'super':
        if side:
            img = col('super', 5, rng, (H, W))
            if H >= 6:
                # window band: two thirds up, every second column
                top = max(1, int(H * 0.35))
                bot = min(H - 1, top + max(2, int(H * 0.28)))
                for y in range(top, bot):
                    for x in range(1, W - 1):
                        img[y, x] = col('glass') if (x // 2) % 2 == 0 else col('glass_l')
            for y in range(0, H, 8):
                img[y, :] -= 14
        elif face == 'top':
            img = col('super_d', 5, rng, (H, W))
            img[0, :] -= 15; img[-1, :] -= 15; img[:, 0] -= 15; img[:, -1] -= 15
        else:
            img = col('super_d', 5, rng, (H, W))
    elif m == 'bridge':  # superstructure with an unbroken window strip towards the bow
        img = col('super', 5, rng, (H, W))
        if face in ('bow', 'port', 'stbd') and H >= 6:
            top = max(1, int(H * 0.3))
            bot = min(H - 1, top + max(3, int(H * 0.35)))
            img[top:bot, 1:W - 1] = col('glass', 4, rng, (bot - top, W - 2))
            for x in range(3, W - 2, 6):
                img[top:bot, x] = col('super_d')
        if face == 'top':
            img = col('super_d', 5, rng, (H, W))
    elif m == 'funnel':
        if side:
            img = col('funnel', 5, rng, (H, W))
            r = max(2, H // 8)
            img[:r, :] = col('black', 3, rng, (r, W))
            if b.opts.get('band'):
                y0 = int(H * 0.45)
                img[y0:y0 + max(2, H // 7), :] = col(b.opts['band'])
        elif face == 'top':
            img = col('black', 3, rng, (H, W))
        else:
            img = col('funnel', 5, rng, (H, W))
    elif m in ('dark', 'barrel'):
        img = col('dark' if m == 'dark' else 'black', 4, rng, (H, W))
        if H > 3 and W > 3:
            img[0, :] += 10
    elif m == 'radar':
        img = col('radar', 5, rng, (H, W))
        if face == 'top':
            for x in range(0, W, 3):
                img[:, x] -= 18
    elif m == 'array':
        img = col('array', 5, rng, (H, W))
        for y in range(0, H, 3):
            img[y, :] -= 10
        for x in range(0, W, 3):
            img[:, x] -= 10
    elif m == 'vls':
        img = col('vls', 4, rng, (H, W))
        if face == 'top':
            cells = b.opts.get('cells', [])
            for (cx, cz, s) in cells:
                # cell centre in blocks relative to the box: cx from x_min (u), cz from z_min (v, grows toward the bow)
                u0 = int(round(cx * SCALE - s * SCALE / 2)); v0 = int(round(cz * SCALE - s * SCALE / 2))
                n = int(round(s * SCALE))
                img[max(0, v0):v0 + n, max(0, u0):u0 + n] = col('dark')
                img[max(0, v0):v0 + n, max(0, u0)] = col('black')
                img[max(0, v0):v0 + n, min(W - 1, u0 + n - 1)] = col('black')
                img[max(0, v0), max(0, u0):u0 + n] = col('black')
                img[min(H - 1, v0 + n - 1), max(0, u0):u0 + n] = col('black')
                img[v0 + n // 2 - 1:v0 + n // 2 + 1, u0 + 1:u0 + n - 1] = col('yellow')
    elif m == 'flightdeck':
        if face == 'top':
            img = deck_marks(ship, b, W, H)
        elif face == 'bottom':
            img = col('dark', 4, rng, (H, W))
        else:
            img = col('hull_d', 5, rng, (H, W))
            if side:
                img[0, :] = col('yellow')
    elif m == 'jet':
        img = col('jet', 5, rng, (H, W))
        if face == 'top':
            img[:, W // 2] = col('hull_d')
    elif m == 'white':
        img = col('white', 4, rng, (H, W))
    elif m == 'olive':
        img = col('olive', 5, rng, (H, W))
    else:
        raise KeyError(m)
    return np.clip(img, 0, 255)


def put(img, r0, r1, c0, c1, color):
    """Paint a rectangle, clipped to the image (negative slice indices would wrap round)."""
    H, W = img.shape[:2]
    r0, r1, c0, c1 = max(0, r0), min(H, r1), max(0, c0), min(W, c1)
    if r0 < r1 and c0 < c1:
        img[r0:r1, c0:c1] = color


def deck_marks(ship, b, W, H):
    """Flight deck: asphalt with centreline, edge lines, catapult tracks and an elevator outline (u -> +x, v -> bow)."""
    rng = ship.rng
    img = col('asphalt', 4, rng, (H, W))
    xm = lambda x: int(round((x - b.x) * SCALE))
    zm = lambda z: int(round((z - b.z) * SCALE))
    white, yellow, grey = col('white'), col('yellow'), col((130, 134, 136))
    put(img, 0, H, 0, 1, white); put(img, 0, H, W - 1, W, white)                  # edge lines
    for z in range(-36, 34, 4):                                                    # dashed centreline
        put(img, zm(z), zm(z) + 6, xm(0) - 1, xm(0) + 1, white)
    for xs in (-2.8, 2.8):                                                         # catapult tracks
        put(img, zm(12), zm(32), xm(xs) - 1, xm(xs), col('dark'))
        put(img, zm(12), zm(32), xm(xs) + 3, xm(xs) + 4, col('dark'))
    for z in range(-34, 10, 6):                                                    # landing-area stripes
        put(img, zm(z), zm(z) + 1, xm(-6.3), xm(6.3), grey)
    ex0, ex1, ez0, ez1 = xm(6.2), xm(9.6), zm(-18.0), zm(-8.0)                     # elevator, port side
    put(img, ez0, ez1, ex0, ex1, col((54, 60, 58)))
    put(img, ez0, ez0 + 1, ex0, ex1, yellow); put(img, ez1 - 1, ez1, ex0, ex1, yellow)
    put(img, ez0, ez1, ex0, ex0 + 1, yellow); put(img, ez0, ez1, ex1 - 1, ex1, yellow)
    for z in range(-35, -23, 2):                                                   # landing lights on the port edge
        put(img, zm(z), zm(z) + 1, xm(9.4), xm(9.4) + 1, col('red'))
    return img


# ---------------------------------------------------------------------------------------------------- UV packing

def pack(ship):
    x = y = row_h = 0
    for b in sorted(ship.boxes, key=lambda b: -b.tex_h):
        if x + b.tex_w > ship.tex:
            x, y, row_h = 0, y + row_h, 0
        b.u, b.v = x, y
        x += b.tex_w
        row_h = max(row_h, b.tex_h)
    if y + row_h > ship.tex:
        raise SystemExit(f'{ship.key}: texture overflow ({y + row_h} > {ship.tex})')
    return y + row_h


def faces(b):
    """Face name -> (u, v, W, H) texture rect."""
    u, v, W, H, D = b.u, b.v, b.W, b.H, b.D
    return {
        'top': (u + D, v, W, D), 'bottom': (u + D + W, v, W, D),
        'stbd': (u, v + D, D, H), 'bow': (u + D, v + D, W, H), 'port': (u + D + W, v + D, D, H), 'stern': (u + 2 * D + W, v + D, W, H),
    }


def make_texture(ship):
    used = pack(ship)
    tex = np.zeros((ship.tex, ship.tex, 4), dtype=np.uint8)
    for b in ship.boxes:
        for name, (u, v, W, H) in faces(b).items():
            tex[v:v + H, u:u + W, :3] = paint_face(ship, b, name, W, H)
            tex[v:v + H, u:u + W, 3] = 255
    return tex, used


# ---------------------------------------------------------------------------------------------------- Java output

def f(v):
    s = ('%.2f' % v).rstrip('0').rstrip('.')
    return (s if s not in ('', '-0') else '0') + 'F'


def model_pivot(p):
    return (SCALE * p[0], 24 - SCALE * (p[1] + DRAFT), -SCALE * p[2])


def java_for(ship):
    lines = []
    out = lines.append
    out(f'\tpublic static LayerDefinition {ship.key}() {{')
    out('\t\tMeshDefinition mesh = new MeshDefinition();')
    out('\t\tPartDefinition root = mesh.getRoot();')
    plain, rotated = {}, []
    for b in ship.boxes:
        if b.rot:
            rotated.append(b)
        else:
            plain.setdefault(b.group, []).append(b)

    def abs_pivot(g):
        p = ship.groups[g]['pivot']
        return model_pivot(p) if p else (0.0, 0.0, 0.0)

    for g, info in ship.groups.items():
        gp = abs_pivot(g)
        if g == 'hull':
            parent, pv = 'root', (0.0, 0.0, 0.0)
        else:
            pp = abs_pivot(info['parent'])
            parent, pv = ('root' if info['parent'] == 'hull' else info['parent']), (gp[0] - pp[0], gp[1] - pp[1], gp[2] - pp[2])
        out(f'\t\tPartDefinition {"hull" if g == "hull" else g} = {parent}.addOrReplaceChild("{g}", CubeListBuilder.create()')
        for b in plain.get(g, []):
            x0 = SCALE * b.x - gp[0]
            y0 = 24 - SCALE * (b.y + b.h + DRAFT) - gp[1]
            z0 = -SCALE * (b.z + b.d) - gp[2]
            out(f'\t\t\t.texOffs({b.u}, {b.v}).addBox({f(x0)}, {f(y0)}, {f(z0)}, {b.W}F, {b.H}F, {b.D}F)')
        out(f'\t\t\t, PartPose.offset({f(pv[0])}, {f(pv[1])}, {f(pv[2])}));')
    for i, b in enumerate(rotated):
        pvx, pvz, phi = b.rot
        pm = model_pivot((pvx, b.y, pvz))
        out(f'\t\troot.addOrReplaceChild("rot{i}", CubeListBuilder.create()')
        out(f'\t\t\t.texOffs({b.u}, {b.v}).addBox({f(SCALE * b.x)}, {f(-SCALE * b.h)}, {f(-SCALE * b.d)}, {b.W}F, {b.H}F, {b.D}F),')
        out(f'\t\t\tPartPose.offsetAndRotation({f(pm[0])}, {f(pm[1])}, {f(pm[2])}, 0.0F, {f(-math.radians(phi))}, 0.0F));')
    out(f'\t\treturn LayerDefinition.create(mesh, {ship.tex}, {ship.tex});')
    out('\t}')
    return '\n'.join(lines)


# ---------------------------------------------------------------------------------------------------- preview

def box_corners_world(b):
    """Face name -> function (s, t in 0..1) -> ship-frame point, for the (rotated) box."""
    def local(lx, ly, lz):
        if not b.rot:
            return np.stack([lx, ly, lz], axis=-1)
        pvx, pvz, phi = [b.rot[0], b.rot[1], math.radians(b.rot[2])]
        px, pz = math.cos(phi), -math.sin(phi)
        dx, dz = math.sin(phi), math.cos(phi)
        return np.stack([pvx + lx * px + lz * dx, ly, pvz + lx * pz + lz * dz], axis=-1)
    X0, Y0, Z0, w, h, d = b.x, b.y, b.z, b.w, b.h, b.d
    return {
        'top': lambda c, r: local(X0 + c * w, np.full_like(c, Y0 + h), Z0 + r * d),
        'bottom': lambda c, r: local(X0 + c * w, np.full_like(c, Y0), Z0 + d - r * d),
        'bow': lambda c, r: local(X0 + c * w, Y0 + h - r * h, np.full_like(c, Z0 + d)),
        'stern': lambda c, r: local(X0 + w - c * w, Y0 + h - r * h, np.full_like(c, Z0)),
        'stbd': lambda c, r: local(np.full_like(c, X0), Y0 + h - r * h, Z0 + c * d),
        'port': lambda c, r: local(np.full_like(c, X0 + w), Y0 + h - r * h, Z0 + d - c * d),
    }


NORMALS = {'top': (0, 1, 0), 'bottom': (0, -1, 0), 'bow': (0, 0, 1), 'stern': (0, 0, -1), 'stbd': (-1, 0, 0), 'port': (1, 0, 0)}


def render(ship, tex, yaw, pitch, px_per_block=18, size=(900, 520), pose=None):
    """Orthographic software render. yaw 0 = looking at the ship from the port side; positive turns towards the bow."""
    W, H = size
    img = np.zeros((H, W, 3), dtype=np.uint8) + np.array([150, 190, 225], dtype=np.uint8)
    # water plane
    yy = np.arange(H)[:, None]
    img[yy[:, 0] > H * 0.62] = (40, 90, 140)
    ya, pa = math.radians(yaw), math.radians(pitch)
    pts, cols, depth = [], [], []
    light = np.array([0.4, 0.8, 0.45]); light /= np.linalg.norm(light)
    for b in ship.boxes:
        fcs = faces(b)
        fn = box_corners_world(b)
        for name, (u, v, fw, fh) in fcs.items():
            sub = int(px_per_block * 0.25) + 2
            cc, rr = np.meshgrid((np.arange(fw * sub) + 0.5) / (fw * sub), (np.arange(fh * sub) + 0.5) / (fh * sub))
            P = fn[name](cc, rr)
            texel = tex[v + (rr * fh).astype(int).clip(0, fh - 1), u + (cc * fw).astype(int).clip(0, fw - 1), :3]
            n = np.array(NORMALS[name], dtype=float)
            if b.rot:
                phi = math.radians(b.rot[2])
                n = np.array([n[0] * math.cos(phi) + n[2] * math.sin(phi), n[1], -n[0] * math.sin(phi) + n[2] * math.cos(phi)])
            shade = 0.45 + 0.55 * max(0.0, float(n @ light))
            pts.append(P.reshape(-1, 3)); cols.append((texel.reshape(-1, 3) * shade).astype(np.uint8)); depth.append(None)
    P = np.concatenate(pts); C = np.concatenate(cols)
    # camera: looking at the ship from the port side (+x) for yaw 0
    x, y, z = P[:, 0], P[:, 1], P[:, 2]
    # rotate about the vertical axis, then tilt
    xr = x * math.cos(ya) - z * math.sin(ya)
    zr = x * math.sin(ya) + z * math.cos(ya)
    # screen right = -z (bow to the left when viewed from port) -> use zr as horizontal, xr as depth
    sx = -zr
    dep = xr * math.cos(pa) + y * math.sin(pa)
    sy = y * math.cos(pa) - xr * math.sin(pa)
    cx = W / 2 - 0 * px_per_block
    px = (cx + sx * px_per_block).astype(int)
    py = (H * 0.62 - sy * px_per_block).astype(int)
    ok = (px >= 0) & (px < W) & (py >= 0) & (py < H)
    order = np.argsort(dep[ok])  # far to near (small dep = far)
    img[py[ok][order], px[ok][order]] = C[ok][order]
    return img


def preview(ships, outdir):
    os.makedirs(outdir, exist_ok=True)
    for ship, tex in ships:
        ppb = 840 / (ship.length + 6)
        views = [render(ship, tex, 0, 18, ppb), render(ship, tex, 55, 28, ppb), render(ship, tex, 0, 86, ppb, size=(900, 520))]
        sheet = np.concatenate(views, axis=0)
        Image.fromarray(sheet).save(os.path.join(outdir, f'ship_{ship.key}.png'))



# ---------------------------------------------------------------------------------------------------- item icons

def item_icons():
    """16x16 side-view icons, bow to the right."""
    item_dir = os.path.join(TEX_DIR, '..', 'item')
    C = dict(hull=(98, 106, 114), hull_l=(140, 148, 156), red=(150, 40, 36), super=(176, 182, 188), glass=(60, 96, 130), dark=(40, 42, 46),
             deck=(66, 70, 70), white=(225, 228, 232), yellow=(214, 178, 60), black=(24, 24, 27), sea=(52, 110, 170), sea_l=(110, 170, 220))

    def canvas():
        return np.zeros((16, 16, 4), dtype=np.uint8)

    def rect(a, x0, y0, x1, y1, c):  # inclusive
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if 0 <= x < 16 and 0 <= y < 16:
                    a[y, x] = (*C[c], 255)

    def hull(a, x0, x1, y0, y1):
        rect(a, x0, y0, x1, y1, 'hull')
        rect(a, x0, y1, x1, y1, 'red')
        rect(a, x0, y0, x1, y0, 'hull_l')
        a[y0, x1] = (0, 0, 0, 0)            # raked bow
        a[y1, x1] = (0, 0, 0, 0)
        a[y1, x1 - 1] = (*C['red'], 255)
        rect(a, x0, y1 + 1, x1 - 1, y1 + 1, 'sea')   # waterline foam
        rect(a, x0 + 1, y1 + 2, x1 - 2, y1 + 2, 'sea_l')

    out = {}
    a = canvas()                                        # destroyer
    hull(a, 1, 15, 9, 11)
    rect(a, 6, 6, 9, 8, 'super'); rect(a, 7, 7, 8, 7, 'glass'); rect(a, 7, 3, 7, 5, 'dark'); rect(a, 6, 3, 8, 3, 'dark')
    rect(a, 3, 6, 4, 8, 'hull_l'); rect(a, 3, 5, 4, 5, 'black')
    rect(a, 11, 7, 12, 8, 'dark'); rect(a, 13, 7, 14, 7, 'dark')
    out['destroyer'] = a
    a = canvas()                                        # missile cruiser
    hull(a, 0, 15, 9, 11)
    rect(a, 7, 5, 10, 8, 'super'); rect(a, 8, 6, 9, 6, 'glass'); rect(a, 9, 2, 9, 4, 'dark'); rect(a, 8, 2, 10, 2, 'white')
    rect(a, 2, 6, 3, 8, 'hull_l'); rect(a, 2, 5, 3, 5, 'black'); rect(a, 4, 7, 5, 8, 'hull_l'); rect(a, 4, 6, 5, 6, 'black')
    for x in (11, 13):
        rect(a, x, 8, x + 1, 8, 'yellow')
    out['missile_cruiser'] = a
    a = canvas()                                        # carrier
    hull(a, 0, 15, 10, 12)
    rect(a, 0, 8, 15, 9, 'deck'); rect(a, 1, 8, 14, 8, 'hull_l'); rect(a, 2, 9, 3, 9, 'white'); rect(a, 6, 9, 7, 9, 'white'); rect(a, 10, 9, 11, 9, 'white')
    rect(a, 4, 4, 6, 7, 'super'); rect(a, 4, 5, 6, 5, 'glass'); rect(a, 5, 1, 5, 3, 'dark'); rect(a, 4, 1, 6, 1, 'white')
    rect(a, 9, 6, 12, 7, 'hull_l'); rect(a, 10, 5, 11, 5, 'hull_l'); a[7, 13] = (*C['hull_l'], 255)
    out['carrier_ship'] = a
    os.makedirs(item_dir, exist_ok=True)
    for name, arr in out.items():
        Image.fromarray(arr, 'RGBA').save(os.path.join(item_dir, name + '.png'))

# ---------------------------------------------------------------------------------------------------- the ships

def destroyer():
    s = Ship('destroyer', 30, 5)
    s.group('turret', 'hull', (0, 2.7, 8.5))
    s.group('barrel', 'turret', (0, 2.7, 9.6))
    s.group('aa', 'hull', (0, 3.4, -11.0))
    s.group('aagun', 'aa', (0, 3.25, -11.0))
    s.group('radar', 'hull', (0, 8.2, -1.5))
    s.group('samrack', 'hull', (0, 2.6, -13.6))
    # hull: straight midbody and V bow
    s.box('hull', -2.5, -1.25, -15.0, 5.0, 3.0, 20.5, wl=5)
    s.bow('hull', 5.5, 15.0, 2.5, -1.25, 3.0, wl=5)
    # stern transom deck edge and foredeck bulwark
    s.box('dark', -2.5, 1.75, -15.0, 5.0, 0.25, 0.25)
    s.sym('dark', 2.3, 1.75, -15.0, 0.2, 0.5, 20.5)   # bulwarks along both sides
    # deckhouse, bridge, mast
    s.box('super', -1.75, 1.75, -4.0, 3.5, 1.75, 6.5)
    s.box('bridge', -1.5, 3.5, -3.0, 3.0, 1.0, 3.0)
    s.box('super', -0.25, 4.5, -2.5, 0.5, 0.25, 0.5)
    s.box('dark', -0.2, 4.75, -2.2, 0.4, 2.5, 0.4)
    s.box('dark', -1.0, 6.4, -2.15, 2.0, 0.25, 0.3)
    s.box('olive', -2.25, 3.5, -1.5, 0.75, 0.25, 1.5)   # bridge wings
    s.box('olive', 1.5, 3.5, -1.5, 0.75, 0.25, 1.5)
    s.box('radar', -1.25, 8.0, -1.65, 2.5, 0.25, 0.3, group='radar')
    s.box('dark', -0.2, 7.25, -2.15, 0.4, 0.75, 0.4)
    # funnels
    s.box('funnel', -1.0, 1.75, -7.0, 2.0, 2.75, 2.5, band='red')
    s.box('funnel', -0.9, 1.75, -10.0, 1.8, 2.25, 2.0)
    # forward turret + barrels (barrel pitches around its own pivot)
    s.box('olive', -1.25, 1.75, 7.25, 2.5, 1.75, 2.5, group='turret')
    s.box('dark', -0.2, 2.5, 9.75, 0.4, 0.4, 4.0, group='barrel')
    s.box('dark', -0.35, 2.35, 9.5, 0.7, 0.7, 0.5, group='barrel')
    # AA mount
    s.box('dark', -1.0, 1.75, -12.0, 2.0, 1.0, 2.0)
    s.box('olive', -0.75, 2.75, -11.75, 1.5, 0.75, 1.5, group='aa')
    s.box('dark', -0.45, 3.1, -10.4, 0.3, 0.3, 1.8, group='aagun')
    s.box('dark', 0.15, 3.1, -10.4, 0.3, 0.3, 1.8, group='aagun')
    # SAM rack aft
    s.box('dark', -0.9, 1.75, -14.5, 1.8, 0.75, 1.8, group='samrack')
    s.box('white', -0.6, 2.5, -14.2, 0.3, 0.3, 0.9, group='samrack')
    s.box('white', 0.3, 2.5, -14.2, 0.3, 0.3, 0.9, group='samrack')
    # boats and life rafts on the foredeck
    s.sym('white', 1.55, 1.75, 2.75, 0.5, 0.25, 1.5)
    return s


def cruiser():
    s = Ship('cruiser', 34, 6)
    s.group('radar', 'hull', (0, 9.7, -1.5))
    s.group('gun', 'hull', (0, 2.2, 11.0))
    s.box('hull', -3.0, -1.25, -17.0, 6.0, 3.0, 26.0, wl=5)
    s.bow('hull', 9.0, 17.0, 3.0, -1.25, 3.0, wl=5)
    s.sym('dark', 2.8, 1.75, -17.0, 0.2, 0.5, 26.0)
    # VLS block with 8 hatches (2 columns x 4 rows)
    cells = [(1.15 + c * 1.6, 0.65 + r * 1.5, 1.2) for c in range(2) for r in range(4)]
    s.box('vls', -1.9, 1.75, 2.5, 3.8, 0.4, 6.4, cells=cells)
    # big deckhouse and bridge
    s.box('super', -2.25, 1.75, -4.0, 4.5, 2.25, 5.5)
    s.box('bridge', -1.75, 4.0, -3.0, 3.5, 1.25, 2.5)
    s.box('array', -1.4, 4.4, -0.45, 2.8, 0.8, 0.2)
    s.box('dark', -0.2, 5.25, -2.2, 0.4, 4.0, 0.4)
    s.box('dark', -1.2, 7.8, -2.1, 2.4, 0.25, 0.25)
    s.box('radar', -1.5, 9.5, -1.65, 3.0, 0.25, 0.3, group='radar')
    s.box('dark', -0.2, 9.25, -1.65, 0.4, 0.25, 0.3, group='radar')
    # funnels
    s.box('funnel', -1.2, 1.75, -9.0, 2.4, 2.75, 3.0, band='red')
    s.box('funnel', -1.2, 1.75, -13.0, 2.4, 2.25, 2.5)
    # forward gun
    s.box('olive', -0.9, 1.75, 10.0, 1.8, 0.9, 2.0, group='gun')
    s.box('dark', -0.15, 2.15, 12.0, 0.3, 0.3, 2.5, group='gun')
    # SAM mount aft
    s.box('dark', -0.9, 1.75, -16.5, 1.8, 0.75, 1.8)
    s.box('white', -0.6, 2.5, -16.2, 0.3, 0.3, 0.9)
    s.box('white', 0.3, 2.5, -16.2, 0.3, 0.3, 0.9)
    return s


def carrier():
    s = Ship('carrier', 72, 20, tex=1024)
    s.group('radar', 'hull', (-8.0, 13.3, -5.15))
    for i in range(6):
        s.group(f'jet{i}', 'hull', None)
    # hull and bow
    s.box('hull', -7.5, -1.25, -36.0, 15.0, 4.25, 56.0, wl=5)
    s.bow('hull', 20.0, 36.0, 7.5, -1.25, 4.25, wl=5, plate=1.0)
    # flight deck: rectangle with a trimmed bow
    s.box('flightdeck', -10.0, 3.0, -36.0, 20.0, 0.4, 59.0)
    s.box('flightdeck', -8.0, 3.0, 23.0, 16.0, 0.4, 5.0)
    s.box('flightdeck', -5.5, 3.0, 28.0, 11.0, 0.4, 4.0)
    s.box('flightdeck', -3.0, 3.0, 32.0, 6.0, 0.4, 3.0)
    # island (starboard = -x)
    s.box('super', -10.0, 3.4, -8.0, 4.5, 3.2, 12.0)
    s.box('bridge', -9.8, 6.6, -6.5, 4.1, 2.0, 8.5)
    s.box('dark', -8.2, 8.6, -5.5, 0.4, 4.5, 0.4)
    s.box('dark', -9.4, 10.6, -5.4, 2.8, 0.25, 0.25)
    s.box('radar', -9.4, 13.3, -5.3, 3.0, 0.25, 0.3, group='radar')
    s.box('dark', -8.1, 13.05, -5.3, 0.4, 0.25, 0.3, group='radar')
    s.box('array', -9.7, 7.1, 2.5, 3.6, 0.9, 0.2)
    # funnel in the island
    s.box('funnel', -9.6, 8.6, -4.0, 2.6, 1.8, 2.2, band='red')
    # port-side SAM sponson
    s.box('dark', 7.9, 3.4, -27.0, 2.0, 0.9, 2.0)
    s.box('white', 8.3, 4.3, -26.7, 0.3, 0.3, 1.0)
    s.box('white', 9.2, 4.3, -26.7, 0.3, 0.3, 1.0)
    # parked aircraft (shown according to the hangar)
    slots = [(7.0, 22.0), (7.0, 14.0), (7.0, 6.0), (7.0, -2.0), (-6.5, 14.0), (-6.5, 22.0)]
    for i, (x, z) in enumerate(slots):
        g = f'jet{i}'
        s.box('jet', x - 0.4, 3.4, z - 2.4, 0.8, 0.7, 4.8, group=g)
        s.box('jet', x - 2.2, 3.4, z - 0.5, 4.4, 0.15, 1.6, group=g)
        s.box('jet', x - 0.1, 4.1, z - 2.4, 0.2, 0.8, 1.0, group=g)
        s.box('dark', x - 0.3, 3.9, z + 1.2, 0.6, 0.25, 1.0, group=g)
    return s


def main():
    ships = [destroyer(), cruiser(), carrier()]
    os.makedirs(TEX_DIR, exist_ok=True)
    rendered = []
    java = []
    for ship in ships:
        tex, used = make_texture(ship)
        Image.fromarray(tex, 'RGBA').save(os.path.join(TEX_DIR, f'ship_{ship.key}.png'))
        java.append(java_for(ship))
        rendered.append((ship, tex))
        print(f'{ship.key}: {len(ship.boxes)} boxes, texture {used}/{ship.tex} rows used')
    item_icons()
    src = ['package de.militarymod.client;', '',
           'import net.minecraft.client.model.geom.PartPose;',
           'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
           'import net.minecraft.client.model.geom.builders.LayerDefinition;',
           'import net.minecraft.client.model.geom.builders.MeshDefinition;',
           'import net.minecraft.client.model.geom.builders.PartDefinition;', '',
           '/** GENERATED by tools/gen_ships.py - do not edit by hand. Rendered at scale 4 (one unit = a quarter block). */',
           'public final class ShipParts {', '\tprivate ShipParts() {}', '', '\n\n'.join(java), '}', '']
    with open(JAVA_OUT, 'w') as fh:
        fh.write('\n'.join(src))
    if '--preview' in sys.argv:
        preview(rendered, sys.argv[sys.argv.index('--preview') + 1])


if __name__ == '__main__':
    main()

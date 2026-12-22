"""Skins of the civilians: 64x64 humanoid textures (the left arm and leg mirror the right ones)."""
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "militarymod",
                   "textures", "entity", "civilian")

# faces of each box in the texture: name -> (x, y, width, height)
def box(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h),
        "back": (u + d + w + d, v + d, w, h),
    }


HEAD = box(0, 0, 8, 8, 8)
HAT = box(32, 0, 8, 8, 8)
BODY = box(16, 16, 8, 12, 4)
ARM = box(40, 16, 4, 12, 4)
LEG = box(0, 16, 4, 12, 4)
SIDES = ("right", "front", "left", "back")

SKIN = [(244, 208, 177), (224, 172, 136), (189, 134, 98), (140, 94, 66), (99, 66, 47)]
HAIR = {"black": (33, 28, 26), "brown": (94, 62, 38), "blond": (214, 178, 105), "red": (160, 72, 36),
        "grey": (176, 176, 178)}


def shade(colour, rng, spread=7):
    step = rng.randint(-spread, spread)
    return tuple(max(0, min(255, c + step)) for c in colour) + (255,)


class Skin:
    def __init__(self, seed):
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.rng = random.Random(seed)

    def rect(self, face, colour, x0=0, y0=0, w=None, h=None, spread=7):
        fx, fy, fw, fh = face
        w = fw - x0 if w is None else w
        h = fh - y0 if h is None else h
        for x in range(fx + x0, fx + x0 + w):
            for y in range(fy + y0, fy + y0 + h):
                self.img.putpixel((x, y), shade(colour, self.rng, spread))

    def all(self, part, colour, spread=7):
        for face in part.values():
            self.rect(face, colour, spread=spread)


def paint(spec, seed):
    s = Skin(seed)
    skin, hair = SKIN[spec["skin"]], HAIR[spec["hair"]]
    shirt, pants, shoes = spec["shirt"], spec["pants"], spec.get("shoes", (52, 44, 40))

    # head and face
    s.all(HEAD, skin, 4)
    s.rect(HEAD["top"], hair)
    s.rect(HEAD["back"], hair, h=8 if spec.get("long") else 6)
    for side in ("right", "left"):
        s.rect(HEAD[side], hair, h=3)
        s.rect(HEAD[side], hair, x0=0 if side == "right" else 4, w=4, y0=3, h=5 if spec.get("long") else 2)
    s.rect(HEAD["front"], hair, h=2)
    if spec.get("long"):
        s.rect(HEAD["front"], hair, w=1, h=6)
        s.rect(HEAD["front"], hair, x0=7, w=1, h=6)
    front = HEAD["front"]
    for x in (1, 5):
        s.rect(front, (245, 245, 245), x0=x, y0=4, w=2, h=1, spread=0)
    iris = spec.get("eyes", (62, 92, 140))
    s.rect(front, iris, x0=2, y0=4, w=1, h=1, spread=0)
    s.rect(front, iris, x0=5, y0=4, w=1, h=1, spread=0)
    s.rect(front, tuple(int(c * 0.82) for c in skin), x0=3, y0=5, w=2, h=1, spread=0)
    s.rect(front, (150, 84, 78), x0=3, y0=6, w=2, h=1, spread=0)
    if spec.get("beard"):
        s.rect(front, hair, x0=1, y0=6, w=6, h=2)
        s.rect(front, (150, 84, 78), x0=3, y0=6, w=2, h=1, spread=0)

    # body and arms
    s.all(BODY, shirt)
    s.rect(BODY["bottom"], pants)
    sleeve = 12 if spec.get("sleeves", "long") == "long" else 4
    s.all(ARM, skin, 4)
    for side in SIDES:
        s.rect(ARM[side], shirt, h=sleeve)
        if sleeve == 12:
            s.rect(ARM[side], skin, y0=10, h=2, spread=4)
    s.rect(ARM["top"], shirt)

    # legs, shoes and, for skirts, bare shins
    s.all(LEG, pants)
    for side in SIDES:
        if spec.get("skirt"):
            s.rect(LEG[side], skin, y0=6, spread=4)
        s.rect(LEG[side], shoes, y0=10, h=2)
    s.rect(LEG["bottom"], shoes)
    if spec.get("skirt"):
        for side in SIDES:
            s.rect(BODY[side], pants, y0=9, h=3)
    elif not spec.get("overalls"):
        for side in SIDES:
            s.rect(BODY[side], (44, 36, 30), y0=11, h=1)

    body = BODY["front"]
    if "tie" in spec:
        s.rect(body, (240, 240, 240), x0=2, y0=0, w=4, h=4)
        s.rect(body, spec["tie"], x0=3, y0=0, w=2, h=7)
    if "open" in spec:  # an open jacket or coat over a shirt
        s.rect(body, spec["open"], x0=3, y0=0, w=2, h=11)
    if spec.get("overalls"):
        s.rect(body, pants, x0=1, y0=4, w=6, h=8)
        s.rect(body, pants, x0=1, y0=0, w=1, h=4)
        s.rect(body, pants, x0=6, y0=0, w=1, h=4)
        for side in ("right", "left", "back"):
            s.rect(BODY[side], pants, y0=7)
    if spec.get("vest"):
        for side in SIDES:
            s.rect(BODY[side], spec["vest"], h=10, spread=4)
            s.rect(BODY[side], (215, 215, 205), y0=6, h=1, spread=2)
    if spec.get("stripes"):
        for side in SIDES:
            for y in (2, 5, 8):
                s.rect(BODY[side], spec["stripes"], y0=y, h=1, spread=3)
    if spec.get("cross"):
        s.rect(body, (200, 40, 40), x0=5, y0=2, w=1, h=3, spread=0)
        s.rect(body, (200, 40, 40), x0=4, y0=3, w=3, h=1, spread=0)

    if "hat" in spec:
        colour = spec["hat"]
        s.rect(HAT["top"], colour)
        for side in SIDES:
            s.rect(HAT[side], colour, h=2)
        if spec.get("brim"):
            for side in SIDES:
                s.rect(HAT[side], tuple(int(c * 0.85) for c in colour), y0=2, h=1)
        else:
            s.rect(HAT["front"], tuple(int(c * 0.8) for c in colour), y0=2, h=1)
    return s.img


NAVY, CHARCOAL, KHAKI, DENIM = (34, 44, 74), (52, 52, 58), (172, 150, 106), (62, 92, 138)

# The order matters: CivilianEntity picks farmers from the last two.
SPECS = [
    dict(skin=0, hair="brown", shirt=NAVY, pants=NAVY, tie=(150, 36, 40)),
    dict(skin=2, hair="black", shirt=CHARCOAL, pants=CHARCOAL, tie=(40, 80, 150)),
    dict(skin=1, hair="blond", long=True, shirt=(178, 52, 60), pants=CHARCOAL, skirt=True),
    dict(skin=3, hair="black", long=True, shirt=(232, 196, 60), pants=DENIM, sleeves="short"),
    dict(skin=0, hair="red", long=True, shirt=(62, 128, 92), pants=(46, 46, 52), skirt=True, eyes=(60, 120, 70)),
    dict(skin=1, hair="brown", shirt=(70, 130, 190), pants=KHAKI, sleeves="short", beard=True),
    dict(skin=4, hair="black", shirt=(214, 214, 218), pants=DENIM, sleeves="short", eyes=(64, 42, 28)),
    dict(skin=0, hair="blond", shirt=(96, 96, 104), pants=(40, 40, 46), hat=(150, 40, 40)),
    dict(skin=2, hair="brown", long=True, shirt=(110, 70, 140), pants=DENIM, open=(230, 230, 230)),
    dict(skin=0, hair="grey", shirt=(126, 98, 70), pants=(88, 80, 70), open=(215, 205, 180), beard=True),
    dict(skin=1, hair="grey", long=True, shirt=(132, 156, 178), pants=(92, 70, 96), skirt=True),
    dict(skin=1, hair="black", shirt=(70, 80, 90), pants=DENIM, vest=(236, 140, 24), hat=(232, 190, 40)),
    dict(skin=2, hair="black", long=True, shirt=(244, 244, 246), pants=(120, 170, 190), cross=True),
    dict(skin=3, hair="black", shirt=(236, 236, 236), pants=(40, 44, 60), stripes=(44, 70, 140), sleeves="short"),
    dict(skin=0, hair="brown", shirt=(160, 52, 44), pants=DENIM, overalls=True, hat=(214, 186, 104), brim=True),
    dict(skin=1, hair="red", long=True, shirt=(84, 122, 62), pants=(110, 80, 52), overalls=True, hat=(214, 186, 104), brim=True),
]

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    for n, spec in enumerate(SPECS):
        paint(spec, 1000 + n).save(os.path.join(OUT, f"civilian_{n}.png"))
    print(len(SPECS), "skins")

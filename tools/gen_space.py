#!/usr/bin/env python3
"""Textures of the space update: icons of the combat satellite and the anti-satellite rocket, and the entity textures
of the two rockets (same layout as satellite_rocket.png, so they fit the missile model).

The icons are made from the spy satellite and the ballistic missile icons, the rockets from the satellite rocket, so
all of them look like part of the same family. Run it after changing the colours; it writes straight into the resources.
"""
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'textures')


def load(path):
    return Image.open(os.path.join(ROOT, path)).convert('RGBA')


def save(img, path):
    img.save(os.path.join(ROOT, path))


def recolor(img, table):
    """Replaces exact colours by others (colours that are not in the table stay)."""
    out = img.copy()
    px = out.load()
    for y in range(img.height):
        for x in range(img.width):
            p = px[x, y]
            if p in table:
                px[x, y] = table[p]
    return out


# --- combat satellite icon: the spy satellite with dark red panels, a red lens and a laser beam below it
spy = load('item/spy_satellite.png')
weapon = recolor(spy, {
    (70, 140, 200, 255): (205, 62, 52, 255),    # panel light
    (40, 80, 130, 255): (120, 28, 30, 255),     # panel dark
    (210, 212, 216, 255): (112, 114, 120, 255), # body
    (140, 145, 152, 255): (255, 90, 70, 255),   # window becomes the red lens
    (190, 194, 200, 255): (236, 72, 56, 255),   # emitter
})
wp = weapon.load()
for y, color in ((13, (255, 140, 110, 255)), (14, (255, 200, 170, 255)), (15, (255, 245, 230, 255))):
    wp[7, y] = color
    wp[8, y] = color
save(weapon, 'item/weapon_satellite.png')

# --- anti-satellite rocket icon: a white rocket with a cyan band instead of the olive ballistic missile
ballistic = load('item/ballistic_missile.png')
asat = recolor(ballistic, {
    (96, 106, 56, 255): (226, 229, 234, 255),   # body
    (64, 74, 38, 255): (164, 172, 184, 255),    # shade
    (214, 170, 70, 255): (62, 172, 232, 255),   # band
})
save(asat, 'item/asat_missile.png')


# --- rocket entity textures (64x64, the layout of the satellite rocket)
def rocket(body, stripe, nose):
    """body(v) maps a white body grey value to a colour, the blue parts become stripe or nose colour."""
    src = load('entity/satellite_rocket.png')
    out = src.copy()
    px = out.load()
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if b > r + 50 and b > g:
                # the broad blue surfaces at the top of the sheet are the nose cone, the stripes are on the body
                px[x, y] = nose if y < 14 and x >= 24 else stripe
            elif r > 200 and g > 200 and b > 200:
                px[x, y] = body(r)
    return out


save(rocket(lambda v: (v // 3 + 12, v // 3 + 13, v // 3 + 16, 255), (214, 50, 40, 255), (200, 36, 36, 255)), 'entity/weapon_satellite_rocket.png')
save(rocket(lambda v: (v, v, min(255, v + 3), 255), (240, 140, 30, 255), (240, 96, 28, 255)), 'entity/asat_rocket.png')

# --- plain white texture of the orbital beam (colour and opacity come from the vertex colours)
save(Image.new('RGBA', (16, 16), (255, 255, 255, 255)), 'entity/orbital_beam.png')
print('ok')

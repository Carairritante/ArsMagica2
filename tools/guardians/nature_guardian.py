#!/usr/bin/env python3
"""Nature Guardian: writes its model (boxes and where each face is on the texture) and paints its two textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/nature_guardian.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
It keeps what the old one was: a body of logs over green tendrils, a carved grin, a scythe of steel and a shield with a painted beast.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw

ASSETS = 'src/main/resources/assets/arsmagica2/'
TEXTURES = ASSETS + 'textures/guardian/'
RES = 2       # texels per unit
SIZE = 512
MATERIAL = {'bark': 'stone', 'ring': 'stone', 'leaf': 'stone', 'deep': 'stone', 'vine': 'stone', 'void': 'stone', 'petal': 'gold', 'steel': 'gold', 'crystal': 'crystal', 'core': 'core', 'eye': 'eye'}
BONES = [('hips', '-', (0, 26, 0)), ('chest', 'hips', (0, 32, 0)), ('head', 'chest', (0, 52, 2))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), mark=0):
    boxes.append((bone, mat, c, s, r, mark))


def seg(bone, mat, p, q, thick, mark=0, over=1.0):
    """A box from one point to another. Its y runs along it."""
    d = [b - a for a, b in zip(p, q)]
    n = math.sqrt(sum(k * k for k in d))
    a, b = math.degrees(math.acos(d[1] / n)), math.degrees(math.atan2(d[0], d[2]))
    w, z = thick if isinstance(thick, tuple) else (thick, thick)
    box(bone, mat, [(i + j) / 2 for i, j in zip(p, q)], (w, n + over, z), (a, b, 0), mark)


def both(f):
    for s, n in ((1, 'L'), (-1, 'R')): f(s, n)


# ---- the trunk: logs stacked and leaning, bound with vines, a seed that shines in a hollow of the chest
box('hips', 'bark', (0, 23, -.6), (8.4, 9, 8), (4, 12, 0))
box('hips', 'bark', (0, 29.6, -1), (9.4, 6, 8.6), (-3, -8, 0))
box('hips', 'vine', (0, 26.4, -.8), (10, 1.6, 9.6), (6, 0, 9))
box('chest', 'bark', (0, 36, -.8), (11, 7.4, 9), (-4, 5, 0))
box('chest', 'bark', (0, 43.6, -.6), (15.4, 8.4, 10.4), (5, 0, 0))
box('chest', 'void', (0, 42.6, 4.2), (7, 8, 1.6))
box('chest', 'core', (0, 42.6, 5.2), (3.8, 3.8, 2.4), (0, 0, 45))
for s in (1, -1):
    # ribs of branch around the seed
    for k, (y, w) in enumerate(((46.6, 6.4), (43.2, 6.8), (39.8, 5.8))): box('chest', 'bark', (4.7 * s, y, 5.0), (w * .72, 1.5, 2.2), (0, 24 * s, (14 - 9 * k) * s))
    box('chest', 'vine', (3.6 * s, 37.6, 4.2), (1.3, 7, 1.3), (0, 0, -18 * s))
    # the ends of the logs, cut, at the shoulders
    box('chest', 'ring', (8.6 * s, 45.6, 0), (4.4, 6.4, 7), (0, 0, -10 * s))
box('chest', 'bark', (0, 49.6, -.4), (12, 4, 8), (3, 0, 0))
box('chest', 'vine', (0, 47.6, .2), (16.6, 1.5, 11.6), (3, 0, -7))

# ---- the head: a stump with a carved face, four beams of branch over it and horns that fork
box('head', 'bark', (0, 57.6, 1.6), (9.6, 9.6, 9.4), (0, 0, 0))
box('head', 'bark', (0, 54.8, 6.8), (8.2, 5.2, 4.6), (-4, 0, 0), 1)
box('head', 'bark', (0, 61.8, 5.2), (10.4, 2.4, 4.6), (12, 0, 0))
box('head', 'bark', (0, 52.4, 4.8), (6.4, 2.2, 7.4), (6, 0, 0))
box('head', 'ring', (0, 62.9, .8), (8, 1.8, 7.6))
for s in (1, -1):
    box('head', 'void', (2.7 * s, 59.1, 6.2), (4, 2.6, 1), (0, 0, 16 * s))
    box('head', 'eye', (2.7 * s, 59.0, 6.6), (3.4, 1.4, .8), (0, 0, 20 * s))
    box('head', 'bark', (5.6 * s, 58.2, 4.6), (2.2, 2.4, 12), (-6, 7 * s, 0))
    box('head', 'ring', (6.3 * s, 58.9, 10.7), (2.4, 2.6, .7), (-6, 7 * s, 0))
    box('head', 'bark', (4.7 * s, 53.6, 6), (1.8, 2, 9), (4, 5 * s, 0))
    # antlers
    path = [(3.4 * s, 62.4, 0), (7.6 * s, 67.4, -2.6), (12.8 * s, 70.6, -3.4), (16.2 * s, 76.6, -1.4), (15.2 * s, 83, 2)]
    for i in range(4): seg('head', 'bark', path[i], path[i + 1], 2.9 - .5 * i)
    for i, tip in ((1, (8.6 * s, 74.8, 1.4)), (2, (18.6 * s, 71.4, 2.4)), (3, (20.2 * s, 80.6, -3.8)), (1, (4.6 * s, 71.4, -6.4))): seg('head', 'bark', path[i], tip, 1.5)
    for c in ((8.8 * s, 75.4, 1.6), (15.2 * s, 83.4, 2.2), (20.4 * s, 81.2, -3.8), (19 * s, 71.8, 2.6)): box('head', 'petal', c, (2.6, 2.6, 2.6), (30, 40, 20))
    box('head', 'leaf', (13.6 * s, 73.4, -2), (5, .8, 3.6), (20, 30 * s, 30 * s), 2)
# a mane of leaves behind the head
BONES += [('mane', 'head', (0, 58, -3)), ('mane2', 'mane', (0, 50, -7))]
for i, x in enumerate((-4.6, 0, 4.6)):
    box('mane', 'leaf' if i % 2 else 'deep', (x, 56, -4.8 - .6 * (i % 2)), (5.6, 12, 1), (16, 0, x * 1.4), 2)
    box('mane2', 'deep' if i % 2 else 'leaf', (x * 1.25, 45.6, -8.4 - .6 * (i % 2)), (5.4, 12.6, .9), (12, 0, x * 1.8), 2)
for s in (1, -1): box('mane', 'deep', (6.2 * s, 55, -1.6), (1, 11, 6), (8, 0, 12 * s), 2)

# ---- arms: leaves lie on the shoulders like plates, the fingers are twigs
BONES += [('armL', 'chest', (9.6, 46, 0)), ('foreL', 'armL', (12.4, 36, 0)), ('handL', 'foreL', (13, 26, 0)),
          ('armR', 'chest', (-9.6, 46, 0)), ('foreR', 'armR', (-12.4, 36, 0)), ('handR', 'foreR', (-13, 26, 0))]


def arm(s, n):
    seg('arm' + n, 'bark', (9.8 * s, 46.6, 0), (12.4 * s, 36, 0), 5.2)
    box('arm' + n, 'vine', (11.4 * s, 40.4, 0), (6.2, 1.3, 6), (0, 0, 22 * s))
    for i, (x, y, w, mat) in enumerate(((13.6, 46.4, 10, 'deep'), (12.4, 48.8, 9, 'leaf'), (11, 50.8, 7.4, 'deep'))): box('arm' + n, mat, (x * s, y, 0), (w, 1.1, 10.6 - i * 1.8), (0, 0, (-34 + 7 * i) * s), 2)
    seg('fore' + n, 'bark', (12.4 * s, 36.6, 0), (13 * s, 26.6, .2), 5.8)
    box('fore' + n, 'ring', (12.4 * s, 36.6, -.2), (4.6, 4.6, 6.6))
    box('fore' + n, 'leaf', (15.9 * s, 31.6, -.8), (.9, 9.4, 6), (6, 0, 10 * s), 2)
    seg('fore' + n, 'vine', (10 * s, 34.4, 2.6), (15.6 * s, 28.4, 2.6), 1.2)
    box('hand' + n, 'bark', (13 * s, 24.8, .3), (4, 4, 4.2))
    for k in (-1, 0, 1): seg('hand' + n, 'bark', (13 * s + k * 1.4, 23.6, 1.2), (13 * s + k * 1.8, 19.6, 2.6), 1.1)


both(arm)
box('armR', 'petal', (-12.8, 52.4, 3.4), (3.4, 3.4, 3.4), (30, 45, 10))
box('armR', 'petal', (-9.8, 52.8, 5), (2.4, 2.4, 2.4), (10, 20, 50))

# ---- the scythe, held through the right hand: a branch with a bend, and a crescent of steel with an edge of light
BONES += [('scythe', 'handR', (-13, 24, 2))]
X, Z = -13, 2
staff = [(X, -4, Z - 1), (X, 14, Z + .8), (X, 34, Z - .4), (X, 54, Z + .8), (X, 70, Z - 2.4)]
for p, q in zip(staff, staff[1:]): seg('scythe', 'bark', p, q, 2.2)
box('scythe', 'ring', (X, -4.4, Z - 1), (2.8, 1.4, 2.8))
for y in (15, 33): box('scythe', 'vine', (X, y, Z), (3.2, 4, 3.2), (0, 30, 0))
box('scythe', 'bark', (X, 70.6, Z - .6), (4.4, 5.6, 7.4), (-14, 0, 0))
box('scythe', 'core', (X, 70.8, Z + .4), (5.0, 2.6, 2.6), (45, 0, 0))
box('scythe', 'petal', (X, 74.4, Z - 3.6), (3, 3, 3), (30, 40, 0))
blade = []
for i in range(8):
    a = math.radians(100 - i * 17.5)
    blade.append((Z + 6 + 26 * math.cos(a) * 1.12 + 1, 47 + 26 * math.sin(a)))
for i in range(7):
    (z0, y0), (z1, y1) = blade[i], blade[i + 1]
    w = (7.4, 7.8, 7.2, 6.2, 4.8, 3.2, 1.6)[i]
    d = math.hypot(z1 - z0, y1 - y0)
    # inward is where the edge is
    nz, ny = (y1 - y0) / d, -(z1 - z0) / d
    back = lambda z, y, k: (X, y + ny * k, z + nz * k)
    seg('scythe', 'steel', back(z0, y0, w * .42), back(z1, y1, w * .42), (1.5, w), 3)
    seg('scythe', 'crystal', back(z0, y0, w * .96), back(z1, y1, w * .9), (.7, 1.3))
    if i in (1, 3): seg('scythe', 'steel', back((z0 + z1) / 2, (y0 + y1) / 2, 0), back((z0 + z1) / 2, (y0 + y1) / 2, -3.4), 1.3)

# ---- the shield, on the left arm: a plate of steel in a frame of logs, and the beast that somebody painted on it
BONES += [('shield', 'foreL', (14, 31, 3))]
CX, CY, CZ = 14, 31, 10.2
box('shield', 'steel', (CX, CY, CZ), (16, 27, 1.6), (0, 0, 0), 4)
for s in (1, -1):
    seg('shield', 'bark', (CX + 9 * s, CY - 13, CZ - .2), (CX + 9.6 * s, CY + 13, CZ - .2), 3.6)
    box('shield', 'leaf', (CX + 12.4 * s, CY + 5, CZ - .6), (6, 13, .9), (0, -16 * s, -24 * s), 2)
    box('shield', 'deep', (CX + 11.6 * s, CY - 6, CZ - .6), (5.4, 12, .9), (0, -16 * s, -150 * s), 2)
    seg('shield', 'bark', (CX + 1 * s, CY + 15.4, CZ + .2), (CX + 9.6 * s, CY + 12.6, CZ + .2), 3.4)
    seg('shield', 'bark', (CX + 1 * s, CY - 18.4, CZ + .2), (CX + 9.4 * s, CY - 12, CZ + .2), 3.2)
    for y in (11, -10): box('shield', 'ring', (CX + 9.4 * s, CY + y, CZ + 1.6), (2.6, 2.6, 1.6), (0, 0, 45))
box('shield', 'crystal', (CX, CY + 15.6, CZ + 1.8), (3.2, 3.2, 1.8), (0, 0, 45))
box('shield', 'petal', (CX + 7.6, CY + 14.8, CZ + 2.2), (2.8, 2.8, 2.4), (20, 20, 30))
box('shield', 'bark', (CX, CY, CZ - 3.6), (4, 5, 6.2))

# ---- a skirt of long leaves
for i in range(7):
    a = i * 360 / 7 + 26
    t = math.radians(a)
    sx, cz = math.sin(t), math.cos(t)
    n = 'leaf%d' % i
    BONES += [(n + 'a', 'hips', (sx * 4, 28, cz * 4)), (n + 'b', n + 'a', (sx * 6.6, 18.6, cz * 6.6))]
    m = ('leaf', 'deep')[i % 2]
    box(n + 'a', m, (sx * 5.6, 23, cz * 5.4), (6.6, 10.6, 1), (-15, a, 0), 2)
    box(n + 'b', m, (sx * 7.8, 14, cz * 7.8), (5, 10, .9), (-15, a, 0), 2)

# ---- and what it stands on: tendrils, three pieces each, that are never still
for i in range(8):
    a = math.radians(i * 45 + 10)
    sx, cz = math.sin(a), math.cos(a)
    far = 1 + .18 * (i % 2)
    p = [(sx * 2.6, 22, cz * 2.6), (sx * 8 * far, 14.5 + 2 * (i % 2), cz * 8 * far), (sx * 12.4 * far, 5, cz * 12.4 * far), (sx * 17.6 * far, 1, cz * 17.6 * far)]
    n = 'root%d' % i
    for k, letter in enumerate('abc'):
        BONES.append((n + letter, 'hips' if k == 0 else n + 'abc'[k - 1], p[k]))
        seg(n + letter, ('bark', 'bark', 'vine')[k], p[k], p[k + 1], (4.2, 3.2, 2)[k])
    if i % 2: seg(n + 'b', 'vine', (p[1][0], p[1][1] + 1.6, p[1][2]), (p[2][0] * 1.06, p[2][1] + 1.6, p[2][2] * 1.06), 1.2)

rnd = random.Random(77)
nprnd = np.random.default_rng(77)
body = np.zeros((SIZE, SIZE, 4), np.uint8)
veins = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'bark': [(38, 25, 18), (58, 39, 26), (82, 57, 35), (108, 77, 46), (138, 102, 62), (172, 134, 84)],
           'ring': [(92, 62, 36), (126, 88, 50), (160, 118, 70), (190, 146, 92), (212, 170, 114), (232, 196, 142)],
           'leaf': [(16, 62, 28), (26, 90, 36), (42, 122, 44), (68, 154, 54), (106, 186, 70), (164, 218, 100)],
           'deep': [(10, 44, 30), (16, 62, 38), (24, 84, 46), (36, 108, 54), (58, 136, 62), (98, 170, 78)],
           'vine': [(14, 58, 22), (24, 88, 30), (40, 122, 38), (62, 156, 48), (100, 190, 64), (158, 224, 104)],
           'void': [(9, 7, 6), (12, 9, 8), (16, 12, 10), (20, 15, 12), (26, 20, 15), (34, 26, 19)],
           'petal': [(176, 62, 104), (208, 88, 130), (232, 118, 156), (246, 152, 182), (253, 188, 208), (255, 226, 234)],
           'steel': [(58, 68, 72), (88, 100, 104), (124, 138, 140), (164, 176, 176), (204, 214, 210), (240, 246, 242)],
           'crystal': [(120, 120, 120), (150, 150, 150), (182, 182, 182), (212, 212, 212), (236, 236, 236), (255, 255, 255)],
           'core': [(150, 150, 150), (176, 176, 176), (200, 200, 200), (224, 224, 224), (244, 244, 244), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def paint(mat, w, h, face, kind):
    """One face in flat shades, like cel animation. The second picture is where it shines: sap in the cracks, the beast on the shield."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    glow = Image.new('L', (w, h), 0)
    g = ImageDraw.Draw(glow)
    top = face in (0, 1)
    if mat == 'bark' and not (top and min(w, h) > 5):
        wave = noise(w, h, 7)
        ridge = np.sin((x + 3.2 * wave) * 1.25 + rnd.uniform(0, 6))
        v = 2.0 + 1.15 * ridge + .8 * (noise(w, h, 4) - .5) + .6 * (1 - y / max(1, h))
        v = np.where(noise(w, h, 3) > .8, v - 1.3, v)
        if min(w, h) >= 7:
            for _ in range(max(1, w * h // 230)):
                px, py = rnd.uniform(1, w - 1), rnd.uniform(0, h)
                for step in range(rnd.randint(3, 6)):
                    qx, qy = px + rnd.uniform(-1.6, 1.6), py + rnd.uniform(2, 4)
                    g.line([px, py, qx, qy], fill=255, width=1)
                    px, py = qx, qy
    elif mat in ('bark', 'ring'):
        d = np.maximum(np.abs(x - (w - 1) / 2), np.abs(y - (h - 1) / 2) * w / max(1, h)) + 1.2 * (noise(w, h, 5) - .5)
        v = 3.4 - 1.5 * ((d.astype(int) % 3) == 0) + .5 * (noise(w, h, 3) - .5)
        mat = 'ring'
    elif mat in ('leaf', 'deep'):
        across, along = np.abs(x - (w - 1) / 2), y
        v = 2.1 + .9 * (((across * .9 + along) % 5) < 2) + .7 * (noise(w, h, 5) - .5) + .5 * (x < w / 2)
        v = np.where(across < 1, v + 1.9, v)
        if kind == 2 and min(w, h) > 5:
            g.line([(w - 1) / 2, 0, (w - 1) / 2, h], fill=255)
            for k in range(2, h, 5): g.line([((w - 1) / 2, k + w * .3), (0, k)], fill=170), g.line([((w - 1) / 2, k + w * .3), (w, k)], fill=170)
    elif mat == 'vine':
        v = 2.2 + 1.3 * np.sin((x + y) * .9) + .8 * (noise(w, h, 4) - .5)
    elif mat == 'petal':
        v = 3.0 + 1.4 * (1 - np.hypot(x - w / 2, y - h / 2) / max(1, w / 2)) + .8 * (noise(w, h, 3) - .5)
    elif mat == 'steel':
        v = 2.7 + 1.5 * (((x + y * .6) % 13) < 3) + .9 * (noise(w, h, 6) - .5) - .8 * (noise(w, h, 3) > .82)
    elif mat == 'void':
        v = 2.2 + noise(w, h, 5)
    else:
        v = 2.6 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    if min(w, h) > 5 and mat != 'void':
        edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)) < 1
        v = np.where(edge & ((x < 1) | (y < 1)), v + .9, np.where(edge, v - 1.2, v))
    dark = Image.new('L', (w, h), 0)
    if kind == 1 and face == 3:
        # the grin, as it always was
        d = ImageDraw.Draw(dark)
        teeth = [(1 + k * (w - 3) / 10, h * .52 + (2.2 if k % 2 else -1.6)) for k in range(11)]
        d.line(teeth, fill=255, width=2), g.line(teeth, fill=255, width=1)
    if kind == 4 and face == 3:
        # the beast on the shield: horns, two rings for eyes, and paint that ran
        g.rectangle([0, 0, w, h], fill=0)
        cx = w / 2 - .5
        for s in (1, -1):
            g.line([(cx + 5 * s, 17), (cx + 11 * s, 12), (cx + 12 * s, 5), (cx + 9 * s, 1)], fill=255, width=2)
            g.ellipse([cx + 5.4 * s - 3.6, 18, cx + 5.4 * s + 3.6, 25], outline=255, width=2), g.point([(cx + 5.4 * s, 21), (cx + 5.4 * s, 22)], fill=255)
            g.line([(cx + 10 * s, 15), (cx + 10.6 * s, 24), (cx + 6 * s, 32), (cx + 1 * s, 38)], fill=255, width=2)
            g.line([(cx + 2 * s, 25), (cx + 1.4 * s, 31)], fill=255, width=2)
            for k, n in ((3, 47), (7, 42), (9.6, 50)): g.line([(cx + k * s, 34 - k), (cx + k * s, n - (4 if s > 0 else 0))], fill=235, width=1)
        g.line([(cx - 8, 15), (cx, 12), (cx + 8, 15)], fill=255, width=2)
        v = np.where(np.asarray(glow) > 0, 1, v)
    shades = np.array(PALETTE[mat], np.float32)
    colour = shades[np.clip(np.round(v), 0, 5).astype(int)]
    colour = np.where(np.asarray(dark)[..., None] > 0, 8, colour)
    return np.clip(colour, 0, 255).astype(np.uint8), np.asarray(glow)


# shelves: tallest first
faces = []
for i, (bone, mat, c, s, r, kind) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))): faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
place = {}
x = y = 1
row = 0
for h, w, i, f in sorted(faces, reverse=True):
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    colour, glow = paint(boxes[i][1], w, h, f, boxes[i][5])
    # a border of its own colour, so that nothing bleeds in from the next face
    body[y - 1:y + h + 1, x - 1:x + w + 1, :3] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    body[y - 1:y + h + 1, x - 1:x + w + 1, 3] = 255
    veins[y:y + h, x:x + w] = glow
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

os.makedirs(TEXTURES, exist_ok=True)
os.makedirs(ASSETS + 'models/guardian', exist_ok=True)
Image.fromarray(body[..., :3]).quantize(96, dither=Image.Dither.NONE).save(TEXTURES + 'nature_body.png', optimize=True)
Image.fromarray(np.dstack([np.full(veins.shape, 255, np.uint8)] * 3 + [veins]), 'RGBA').save(TEXTURES + 'nature_veins.png', optimize=True)
with open(ASSETS + 'models/guardian/nature.txt', 'w') as out:
    out.write('# written by tools/guardians/nature_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (bone, mat, c, s, r, kind) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, MATERIAL[mat], ' '.join('%g' % round(n, 3) for n in numbers)))
print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

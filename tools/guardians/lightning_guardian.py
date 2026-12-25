#!/usr/bin/env python3
"""Lightning Guardian: writes its model (boxes and where each face is on the texture) and paints its two textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/lightning_guardian.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
As the old one: a body of lightning with no legs, in old bronze, with heavy bands on the wrists. New are the horned
mask, the hair that stands on end and the six drums at his back.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw

ASSETS = 'src/main/resources/assets/arsmagica2/'
TEXTURES = ASSETS + 'textures/guardian/'
RES = 2       # texels per unit
SIZE = 512
MATERIAL = {'bronze': 'stone', 'cloth': 'stone', 'mask': 'stone', 'gold': 'gold', 'flesh': 'crystal', 'core': 'core', 'eye': 'eye'}
BONES = [('hips', '-', (0, 27, 0)), ('chest', 'hips', (0, 31, 0)), ('head', 'chest', (0, 50, 0))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), rune=0): boxes.append((bone, mat, c, s, r, rune))


def both(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone + 'L', mat, c, s, r, rune)
    box(bone + 'R', mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


def pair(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone, mat, c, s, r, rune)
    box(bone, mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


# ---- the trunk: a wide chest on a thin waist, bare lightning under a harness of bronze
box('hips', 'flesh', (0, 28.4, 0), (8.6, 7, 6.2))
box('chest', 'flesh', (0, 35, 0), (10.4, 7, 7))
box('chest', 'flesh', (0, 42.6, 0), (17, 9.4, 9.6))
pair('chest', 'flesh', (4.2, 43, 4.6), (7.6, 6.4, 2.2), (0, 6, 0))
box('chest', 'flesh', (0, 48.6, -.4), (7, 4, 6))
box('chest', 'core', (0, 39.4, 4.9), (3.6, 3.6, 2.4), (0, 0, 45))
for a in range(4):
    t = math.radians(45 + 90 * a)
    box('chest', 'gold', (math.cos(t) * 3.3, 39.4 + math.sin(t) * 3.3, 4.8), (1.4, 6.4, 1.7), (0, 0, 45 + 90 * a))
pair('chest', 'bronze', (5.4, 41, 0), (3, 13.4, 10.8), (0, 0, -20), 1)
box('chest', 'bronze', (0, 47.2, -1), (15.4, 3, 9.4), (6, 0, 0))
box('chest', 'gold', (0, 47.6, 4.1), (11, 1.4, 1.4))
box('chest', 'bronze', (0, 40.6, -5), (12, 11, 1.8), (4, 0, 0), 2)

# ---- the belt, with a twisted rope and four plates that swing
box('hips', 'cloth', (0, 26.2, 0), (10.8, 4, 8.2))
box('hips', 'gold', (0, 28.8, 0), (11.4, 1.7, 8.8))
box('hips', 'gold', (0, 27, 4.9), (5, 5, 1.4), (0, 0, 45))
box('hips', 'core', (0, 27, 5.6), (1.8, 1.8, 1), (0, 0, 45))
for name, a in (('plateF', 0), ('plateL', 90), ('plateB', 180), ('plateR', 270)):
    t = math.radians(a)
    sx, cz = math.sin(t), math.cos(t)
    r = 4.6 if a % 180 == 0 else 5.8
    w = 7 if a % 180 == 0 else 6.4
    BONES += [(name, 'hips', (sx * r, 26, cz * r))]
    box(name, 'cloth', (sx * (r + .8), 20.6, cz * (r + .8)), (w, 11, 1.2), (-10, a, 0), 3)
    box(name, 'bronze', (sx * (r + 1.2), 22.6, cz * (r + 1.2)), (w + 1, 6, 1.6), (-10, a, 0), 0)
    box(name, 'gold', (sx * (r + 2.1), 15.4, cz * (r + 2.1)), (w + .6, 1.2, 1.7), (-10, a, 0))

# ---- instead of legs, lightning that comes to a point
BONES += [('tailA', 'hips', (0, 25, 0)), ('tailB', 'tailA', (0, 18, -1)), ('tailC', 'tailB', (0, 11, -2)), ('tailD', 'tailC', (0, 5.5, -3))]
box('tailA', 'flesh', (0, 21, -.6), (7.4, 9, 5.6), (6, 0, 7))
box('tailB', 'flesh', (0, 14.4, -1.4), (5.4, 8.4, 4.4), (6, 0, -10))
box('tailC', 'flesh', (0, 8.2, -2.4), (3.6, 7, 3), (8, 0, 13))
box('tailD', 'flesh', (0, 3, -3.4), (1.8, 6.4, 1.6), (10, 0, -14))

# ---- the head: a mask with horns, over hair that stands on end
box('head', 'flesh', (0, 55, -.6), (8.4, 9, 8))
box('head', 'mask', (0, 57.6, 3.4), (8.8, 4, 2.4), (-6, 0, 0))
box('head', 'mask', (0, 51.6, 3.2), (7, 4, 2.2), (8, 0, 0))
pair('head', 'mask', (3.7, 54, 3.2), (1.8, 5, 2.4), (0, 14, 0))
box('head', 'mask', (0, 54, 4.3), (1.5, 4, 1.2))
pair('head', 'eye', (2.1, 55, 4.0), (2.7, 1.2, .7), (0, 0, 17))
pair('head', 'gold', (2.5, 57, 4.9), (4.6, 1.4, 1), (0, 0, 22))
pair('head', 'gold', (1.7, 50.4, 4.3), (.9, 2.6, 1), (0, 0, 0))
box('head', 'gold', (0, 59.4, 4.4), (2.6, 2.6, 1.2), (0, 0, 45))
pair('head', 'gold', (4.4, 60.6, 2.6), (2.1, 5, 2.1), (-10, 0, -34))
pair('head', 'gold', (6.8, 64.4, 2), (1.6, 5, 1.6), (-8, 0, -14))
pair('head', 'gold', (6.9, 68, 1.6), (1, 3.4, 1), (-6, 0, 16))
for i, (x, y, z, w, h, rx, rz) in enumerate(((0, 63, -1, 4.6, 9, -10, 0), (3.2, 62, -1.6, 3.8, 8.6, -14, -24), (-3.2, 62, -1.6, 3.8, 8.6, -14, 24), (1.8, 61, -4.6, 4, 9.6, -44, -12), (-1.8, 61, -4.6, 4, 9.6, -44, 12),
                                             (4.4, 56.4, -4.4, 3.2, 8.6, -62, -36), (-4.4, 56.4, -4.4, 3.2, 8.6, -62, 36), (0, 55.6, -6.4, 4.4, 9, -84, 0))):
    n = 'hair%d' % i
    BONES += [(n, 'head', (x * .6, y - 3, z * .7))]
    box(n, 'flesh', (x, y, z), (w, h, w * .8), (rx, 0, rz))
    k = math.radians(rx), math.radians(rz)
    d = (-math.sin(k[1]) * math.cos(0), math.cos(k[0]) * math.cos(k[1]), math.sin(k[0]))
    box(n, 'flesh', (x + d[0] * h * .72, y + d[1] * h * .72, z + d[2] * h * .72), (w * .5, h * .62, w * .42), (rx, 0, rz * .4))

# ---- arms: spiked plates on the shoulders, bare arms, and the great bands of the old one
BONES += [('armL', 'chest', (10.4, 45.4, 0)), ('foreL', 'armL', (13, 36, 0)), ('handL', 'foreL', (13.6, 25.4, 0)),
          ('armR', 'chest', (-10.4, 45.4, 0)), ('foreR', 'armR', (-13, 36, 0)), ('handR', 'foreR', (-13.6, 25.4, 0))]
both('arm', 'bronze', (12.6, 47.4, 0), (9, 6, 10), (0, 0, -20), 4)
both('arm', 'gold', (13.4, 44.4, 0), (9.6, 1.4, 10.6), (0, 0, -20))
both('arm', 'gold', (13.4, 52, 2.4), (1.8, 5.4, 1.8), (12, 0, -20))
both('arm', 'gold', (13.4, 52, -2.4), (1.8, 5.4, 1.8), (-12, 0, -20))
both('arm', 'flesh', (12.4, 40, 0), (6, 9.4, 6.2), (0, 0, -10))
both('fore', 'flesh', (13.2, 33.8, 0), (5.4, 6.4, 5.6))
both('fore', 'bronze', (13.5, 29, 0), (8.4, 6.6, 8.8), (0, 0, 0), 5)
both('fore', 'gold', (13.5, 32.6, 0), (9.2, 1.3, 9.6))
both('fore', 'gold', (13.5, 25.6, 0), (9.2, 1.3, 9.6))
both('fore', 'core', (17.7, 29, 0), (1, 2.6, 2.6), (45, 0, 0))
both('hand', 'flesh', (13.6, 22.6, .2), (5, 5, 5.4))
for k in (-1, 0, 1): both('hand', 'flesh', (13.8 + k * 1.7, 18.6, 1.0), (1.4, 4.6, 1.6), (-12, 0, k * 6))
both('hand', 'flesh', (11, 21, 1.4), (1.5, 4, 1.6), (0, 0, -24))

# ---- six drums on a ring behind him, the first one on top
RING = 19.5
MID = 47
BONES += [('drums', 'chest', (0, MID, -9))]
for i in range(6):
    t = math.radians(90 - 60 * i)
    x, y = math.cos(t) * RING, MID + math.sin(t) * RING
    n = 'drum%d' % i
    BONES += [(n, 'drums', (x, y, -9))]
    turn = -60 * i
    box(n, 'bronze', (x, y, -9.4), (9.4, 9.4, 4.4), (0, 0, turn), 0)
    box(n, 'bronze', (x, y, -9.4), (7.6, 7.6, 4.8), (0, 0, turn + 45), 0)
    MATERIAL['skin%d' % i] = 'plate%d' % i
    box(n, 'skin%d' % i, (x, y, -6.9), (7.4, 7.4, .9), (0, 0, turn), 6)
    box(n, 'skin%d' % i, (x, y, -11.9), (7.4, 7.4, .9), (0, 0, turn), 6)
    for s in (1, -1):
        a = t + s * math.radians(15)
        box(n, 'gold', (x + math.cos(t) * 4.7 * s, y + math.sin(t) * 4.7 * s, -9.4), (2.2, 2.2, 5.6), (0, 0, turn + 45))
        # the ring between two drums
    t2 = t - math.radians(30)
    box('drums', 'gold', (math.cos(t2) * RING, MID + math.sin(t2) * RING, -9.4), (1.6, 11, 1.6), (0, 0, turn - 30 - 90))
for i in range(3): box('drums', 'gold', (0, MID, -9.6), (1.3, 32, 1.2), (0, 0, 30 + 60 * i))

rnd = random.Random(31)
nprnd = np.random.default_rng(31)
body = np.zeros((SIZE, SIZE, 4), np.uint8)
marks = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'bronze': [(30, 20, 26), (50, 32, 34), (78, 50, 42), (108, 72, 52), (144, 100, 66), (190, 142, 92)],
           'cloth': [(14, 16, 40), (20, 24, 58), (28, 34, 80), (38, 48, 104), (54, 68, 134), (84, 104, 176)],
           'mask': [(22, 18, 32), (36, 30, 50), (54, 46, 72), (76, 66, 98), (104, 92, 128), (146, 132, 170)],
           'gold': [(74, 44, 14), (122, 78, 22), (176, 120, 34), (218, 164, 54), (246, 208, 98), (255, 240, 176)],
           'flesh': [(108, 112, 140), (142, 148, 176), (178, 186, 206), (212, 220, 232), (238, 244, 250), (255, 255, 255)],
           'core': [(200, 200, 200), (216, 216, 216), (228, 228, 228), (240, 240, 240), (250, 250, 250), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6,
           'skin': [(120, 120, 130), (150, 150, 158), (186, 186, 194), (214, 214, 220), (238, 238, 242), (255, 255, 255)]}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def bolt(d, x0, y0, x1, y1, fill=255, w=1, n=4):
    """A zigzag, as lightning is drawn on old armour."""
    p = [(x0, y0)]
    for i in range(1, n):
        k = i / n
        s = (1 if i % 2 else -1) * math.hypot(x1 - x0, y1 - y0) * .16
        q = math.atan2(y1 - y0, x1 - x0) + math.pi / 2
        p.append((x0 + (x1 - x0) * k + math.cos(q) * s, y0 + (y1 - y0) * k + math.sin(q) * s))
    d.line(p + [(x1, y1)], fill=fill, width=w)


def paint(mat, w, h, face, rune):
    """One face in flat shades, like cel animation, and the marks on it that glow."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y))
    mark = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(mark)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    if mat == 'flesh':
        # muscle lit from inside, with veins of white
        v = 2.5 + 1.8 * (noise(w, h, 7) - .5) + .9 * (1 - y / max(1, h)) - .9 * (edge < 1)
        vein = Image.new('L', (w, h), 0)
        e = ImageDraw.Draw(vein)
        for _ in range(max(1, w * h // 150)):
            a, b = rnd.uniform(0, w), rnd.uniform(0, h)
            bolt(e, a, b, a + rnd.uniform(-5, 5), b + rnd.uniform(5, 11))
        v = np.where(np.asarray(vein) > 0, 5, v)
    elif mat == 'cloth':
        v = 1.8 + 1.0 * np.sin(x * .8 + rnd.uniform(0, 6)) + .8 * (1 - y / max(1, h))
    elif mat == 'gold':
        v = 2.4 + .9 * (1 - y / max(1, h)) + .8 * (noise(w, h, 4) - .5) + 1.6 * (np.abs((x + y) % 22 - 6) < 2)
    elif mat == 'skin':
        # three commas that chase each other, the sign of thunder
        r, a = np.hypot(x - cx, y - cy) / (w / 2), np.arctan2(y - cy, x - cx)
        v = np.where(r > .94, 0, np.where(r > .80, 5, 3.6))
        for k in range(3):
            t = a - k * math.tau / 3
            t = (t + math.tau) % math.tau
            head = np.hypot(x - cx - math.cos(k * math.tau / 3) * w * .2, y - cy - math.sin(k * math.tau / 3) * w * .2) < w * .13
            tail = (t < 1.7) & (np.abs(r - .4 - .16 * t) < .2 * (1 - t / 1.7))
            v = np.where((head | tail) & (r < .78), 0, v)
        if face not in (2, 3): v = np.full((h, w), 4.0)
    else:
        v = 2.1 + 1.4 * (noise(w, h, 5) - .5) + .9 * (1 - y / max(1, h))
    if mat in ('bronze', 'mask', 'gold') and min(w, h) > 5:
        up = (np.minimum(x, y) < 1) & (np.minimum(x, y) <= np.minimum(w - 1 - x, h - 1 - y))
        down = (np.minimum(w - 1 - x, h - 1 - y) < 1) & ~up
        v = v + 1.3 * up - 1.2 * down
    if mat == 'bronze' and min(w, h) > 10:
        for px, py in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)): v[py, px] = 5
    if rune == 1 and face in (3, 4, 5): bolt(d, cx, 2, cx, h - 3, w=1, n=5)
    if rune == 2 and face == 2: d.ellipse([cx - 7, cy - 7, cx + 7, cy + 7], outline=255), bolt(d, cx, cy - 6, cx, cy + 6, n=3)
    if rune == 3 and face == 3: bolt(d, cx - 3, 3, cx + 3, h - 8, n=3), bolt(d, cx + 3, 3, cx - 3, h - 8, n=3)
    if rune == 4 and face in (1, 3, 2, 4, 5):
        d.arc([cx - 5, cy - 4, cx + 5, cy + 6], 180, 520, fill=255), d.point((cx, cy), fill=255)
    if rune == 5 and face in (2, 3, 4, 5):
        for k in range(0, w, 6): d.line([(k, cy + 3), (k + 3, cy - 3), (k + 6, cy + 3)], fill=255)
    if rune in (1, 2, 3, 4, 5): v = np.where(np.asarray(mark) > 0, 1, v)
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = np.array(PALETTE['skin' if mat.startswith('skin') else mat], np.float32)[level] + nprnd.integers(-2, 3, (h, w, 1))
    return np.clip(colour, 0, 255).astype(np.uint8), np.asarray(mark)


# shelves: tallest first; faces painted alike share a place
faces = []
for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
        faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
place, seen = {}, {}
x = y = 1
row = 0
for h, w, i, f in sorted(faces, reverse=True):
    bone, mat, _, _, _, rune = boxes[i]
    mat = 'skin' if mat.startswith('skin') else mat
    key = (mat, w, h, f if rune else 0, rune) if bone.startswith('drum') else (mat, w, h, f, rune, i)
    if key in seen:
        place[i, f] = seen[key]
        continue
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    colour, mark = paint(mat, w, h, f, rune)
    # a border of its own colour, so that nothing bleeds in from the next face
    body[y - 1:y + h + 1, x - 1:x + w + 1, :3] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    body[y - 1:y + h + 1, x - 1:x + w + 1, 3] = 255
    marks[y:y + h, x:x + w] = mark
    seen[key] = place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

os.makedirs(TEXTURES, exist_ok=True)
Image.fromarray(body, 'RGBA').quantize(200, Image.FASTOCTREE).save(TEXTURES + 'lightning_body.png', optimize=True)
light = np.dstack([np.full(marks.shape, 255, np.uint8)] * 3 + [marks])
light[marks == 0] = 0
Image.fromarray(light, 'RGBA').quantize(4, Image.FASTOCTREE).save(TEXTURES + 'lightning_marks.png', optimize=True)
with open(ASSETS + 'models/guardian/lightning.txt', 'w') as out:
    out.write('# written by tools/guardians/lightning_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, MATERIAL[mat], ' '.join('%g' % round(n, 3) for n in numbers)))
print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

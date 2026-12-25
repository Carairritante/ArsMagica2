#!/usr/bin/env python3
"""Arcane Guardian: writes its model (boxes and where each face is on the texture) and paints the textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/arcane_guardian.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = 'src/main/resources/assets/arsmagica2/'
TEXTURES = ASSETS + 'textures/guardian/'
RES = 2       # texels per unit
SIZE = 512

# what each thing is painted as, and the material it is for GuardianModel
MATERIAL = {'robe': 'stone', 'lining': 'stone', 'void': 'stone', 'page': 'stone', 'leather': 'stone', 'glove': 'stone',
            'gold': 'gold', 'crystal': 'crystal', 'core': 'core', 'eye': 'eye'}
BONES = [('hips', '-', (0, 27, 0)), ('chest', 'hips', (0, 30, 0)), ('head', 'chest', (0, 49, 0)), ('peak', 'head', (0, 62, -3)), ('peak2', 'peak', (0, 65, -9))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), rune=0):
    boxes.append((bone, mat, c, s, r, rune))


def both(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone + 'L', mat, c, s, r, rune)
    box(bone + 'R', mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


# ---- the chest, narrow at the waist and wide at the shoulders
box('chest', 'core', (0, 41, 5.2), (3.6, 3.6, 2.2), (0, 0, 45))
for a in range(4):
    t = math.radians(45 + 90 * a)
    box('chest', 'gold', (math.cos(t) * 3.4, 41 + math.sin(t) * 3.4, 5.1), (1.4, 6.6, 1.6), (0, 0, 45 + 90 * a))
box('hips', 'robe', (0, 28.5, 0), (9, 6, 6.6))
box('hips', 'gold', (0, 31.2, 0), (9.8, 2, 7.4))
box('hips', 'gold', (0, 28.2, 3.8), (3, 5, 1), (0, 0, 0))
box('chest', 'robe', (0, 35.6, 0), (10.4, 7.6, 7))
box('chest', 'robe', (0, 42.6, 0), (14.4, 8.4, 8.4), (0, 0, 0), 1)
box('chest', 'lining', (0, 38.4, 4.2), (5.4, 13, 1))
box('chest', 'gold', (3.5, 39.6, 4.4), (1.1, 13.4, 1.2), (0, 0, -9))
box('chest', 'gold', (-3.5, 39.6, 4.4), (1.1, 13.4, 1.2), (0, 0, 9))
box('chest', 'robe', (0, 47.6, -.4), (11, 3, 8.4))
# the high collar behind the head
box('chest', 'robe', (0, 51.2, -4.8), (12.6, 9, 1.4), (14, 0, 0), 2)
box('chest', 'gold', (0, 55.6, -5.9), (13.2, 1.1, 1.8), (14, 0, 0))
for side in (1, -1): box('chest', 'robe', (6.6 * side, 50.4, -2), (1.3, 7.6, 6.4), (6, 24 * side, -8 * side))

# ---- the hood, black inside, with only the eyes in it
box('head', 'void', (0, 54.8, .9), (7.4, 8.4, 6.6))
box('head', 'robe', (0, 60, -.4), (10, 2.4, 9.6), (-4, 0, 0))
box('head', 'robe', (0, 55, -4.4), (9.6, 10, 2))
for side in (1, -1):
    box('head', 'robe', (4.6 * side, 55, -.2), (1.8, 10.4, 9.6), (0, 0, 3 * side))
    box('head', 'gold', (4.9 * side, 54.8, 4.9), (1.5, 11, 1.1), (0, 0, 3 * side))
    box('head', 'eye', (1.9 * side, 55.6, 4.35), (2.6, 1.0, .5), (0, 0, 16 * side))
box('head', 'gold', (0, 60.7, 4.7), (9.6, 1.6, 1.3), (0, 0, 0))
box('head', 'gold', (0, 62.2, 4.9), (2.2, 3.4, 1.1), (0, 0, 45))
box('head', 'crystal', (0, 62.2, 5.5), (1.2, 1.9, .8), (0, 0, 45))
box('peak', 'robe', (0, 62, -4), (7, 4, 6.6), (-14, 0, 0))
box('peak2', 'robe', (0, 63.6, -9.4), (4.4, 3.2, 6), (-6, 0, 0))
box('peak2', 'gold', (0, 63.2, -12.8), (1.6, 1.6, 1.6), (45, 0, 45))

# ---- arms: a plate on the shoulder, a wide sleeve, a glove
BONES += [('armL', 'chest', (8.4, 46, 0)), ('foreL', 'armL', (10.2, 37.4, 0)), ('handL', 'foreL', (10.6, 28, 0)),
          ('armR', 'chest', (-8.4, 46, 0)), ('foreR', 'armR', (-10.2, 37.4, 0)), ('handR', 'foreR', (-10.6, 28, 0))]
both('arm', 'robe', (9.8, 47, 0), (7, 5, 8), (0, 0, -16), 3)
both('arm', 'gold', (10.4, 44.7, 0), (7.4, 1.2, 8.4), (0, 0, -16))
both('arm', 'gold', (12, 50.2, 0), (2.4, 6, 2.4), (0, 0, -32))
both('arm', 'robe', (9.6, 41.4, 0), (4.6, 8, 4.8), (0, 0, 0))
both('fore', 'robe', (10.4, 34.6, 0), (5.4, 6.4, 5.8))
both('fore', 'robe', (10.6, 30.4, -.6), (7, 5, 8.2), (0, 0, 0), 4)
both('fore', 'gold', (10.6, 27.9, -.6), (7.6, 1.3, 8.8))
both('fore', 'lining', (10.6, 25.8, -3.4), (5.2, 5.4, 2.4), (-10, 0, 0))
both('hand', 'glove', (10.6, 26, .2), (3.4, 3.6, 3.4))
for k in (-1, 0, 1): both('hand', 'glove', (10.6 + k * 1.2, 23, .9), (.9, 3.4, 1.0), (-8, 0, k * 5))
both('hand', 'glove', (8.8, 24.6, .8), (.9, 2.8, 1.0), (0, 0, -20))

# ---- the staff, held through the right hand
BONES += [('staff', 'handR', (-10.6, 24.4, 1.6))]
box('staff', 'leather', (-10.6, 30, 1.6), (1.4, 52, 1.4))
for y in (8, 21, 36, 52): box('staff', 'gold', (-10.6, y, 1.6), (2.2, 1.4, 2.2))
box('staff', 'gold', (-10.6, 3.4, 1.6), (1, 5, 1), (0, 45, 0))
for side in (1, -1):
    box('staff', 'gold', (-10.6 + 3.4 * side, 57.4, 1.6), (1.5, 7, 1.7), (0, 0, -42 * side))
    box('staff', 'gold', (-10.6 + 5.2 * side, 63, 1.6), (1.4, 6.6, 1.5), (0, 0, 4 * side))
    box('staff', 'gold', (-10.6 + 3.8 * side, 68, 1.6), (1.1, 5, 1.2), (0, 0, 32 * side))
box('staff', 'crystal', (-10.6, 62.6, 1.6), (3.4, 6, 3.4), (0, 45, 0))
box('staff', 'core', (-10.6, 62.6, 1.6), (4.2, 2.2, 4.2), (0, 0, 0))

# ---- the robe: eight panels around the waist, each of three pieces that follow one another
for i in range(8):
    a = i * 45
    t = math.radians(a)
    sx, cz = math.sin(t), math.cos(t)
    front = i in (0,)
    wide = 6.2 if i % 2 == 0 else 5.4
    r0, r1, r2 = 3.8, 5.2, 6.8
    n = 'skirt%d' % i
    BONES += [(n + 'a', 'hips', (sx * 3.6, 27, cz * 3)), (n + 'b', n + 'a', (sx * r1, 18, cz * r1)), (n + 'c', n + 'b', (sx * r2, 10, cz * r2))]
    box(n + 'a', 'lining' if front else 'robe', (sx * r0 * 1.12, 22.6, cz * r0 * 1.05), (wide, 10.4, 1.5), (-9, a, 0))
    box(n + 'b', 'lining' if front else 'robe', (sx * r1 * 1.14, 14.2, cz * r1 * 1.14), (wide + 1.6, 9.2, 1.4), (-11, a, 0), 5 if i % 2 == 0 else 0)
    box(n + 'c', 'robe', (sx * r2 * 1.13, 6.6, cz * r2 * 1.13), ((wide + 1) * (1 if i % 2 else .72), 8 if i % 2 else 11, 1.3), (-14, a, 0))
    if i % 2 == 0: box(n + 'b', 'gold', (sx * r2 * 1.06, 9.8, cz * r2 * 1.06), (wide + 2, 1.2, 1.8), (-11, a, 0))

# ---- two long tails of cloth from the shoulders
for side, s in (('L', 1), ('R', -1)):
    n = 'tail' + side
    BONES += [(n + 'a', 'chest', (6 * s, 46, -4.8)), (n + 'b', n + 'a', (7 * s, 35, -7)), (n + 'c', n + 'b', (8 * s, 24, -9)), (n + 'd', n + 'c', (9 * s, 13, -11))]
    box(n + 'a', 'robe', (6.6 * s, 40.6, -6.4), (6.4, 12, 1.2), (10, 0, 6 * s))
    box(n + 'b', 'robe', (7.6 * s, 29.6, -8.4), (6, 12, 1.1), (10, 0, 6 * s), 5)
    box(n + 'c', 'robe', (8.6 * s, 18.6, -10.4), (5.2, 12, 1), (10, 0, 6 * s))
    box(n + 'd', 'gold', (9.3 * s, 12.6, -11.4), (5, 1.1, 1.4), (10, 0, 6 * s))
    box(n + 'd', 'robe', (9.8 * s, 8, -12.2), (4, 9, .9), (10, 0, 6 * s))

# ---- the grimoire: it floats by itself, its two halves open around the spine
BONES += [('book', '-', (15, 34, 13)), ('coverL', 'book', (15, 34, 12)), ('coverR', 'book', (15, 34, 12))]
box('book', 'gold', (15, 34, 11.6), (1.6, 12.4, 1.2))
for side, n in ((1, 'coverL'), (-1, 'coverR')):
    box(n, 'leather', (15 + 4.9 * side, 34, 12), (8.8, 12, 1), (0, 0, 0), 6)
    box(n, 'page', (15 + 4.4 * side, 34, 13.1), (7.6, 10.6, 1.4), (0, 0, 0), 7)
    for y in (-5.4, 5.4): box(n, 'gold', (15 + 8.6 * side, 34 + y, 12.1), (2.2, 1.9, 1.5))

# ---- a crown of splinters that turns behind the head
BONES += [('halo', 'chest', (0, 56, -9))]
for k in range(8):
    t = math.radians(k * 45 + 22.5)
    r = 14.5 if k % 2 else 12.5
    box('halo', 'crystal' if k % 2 else 'gold', (math.cos(t) * r, 56 + math.sin(t) * r, -9), (1.5, 6 if k % 2 else 3.6, 1.2), (0, 0, k * 45 + 22.5 - 90))

rnd = random.Random(19)
nprnd = np.random.default_rng(19)
body = np.zeros((SIZE, SIZE, 4), np.uint8)
runes = np.zeros((SIZE, SIZE), np.uint8)
cracks = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'robe': [(26, 14, 44), (40, 22, 68), (56, 31, 94), (74, 43, 122), (96, 60, 152), (128, 88, 188)],
           'lining': [(66, 8, 34), (92, 14, 46), (122, 22, 58), (152, 34, 72), (184, 54, 92), (216, 92, 122)],
           'void': [(8, 5, 14), (11, 7, 19), (14, 9, 24), (18, 12, 31), (22, 15, 38), (28, 20, 46)],
           'glove': [(24, 20, 34), (38, 32, 52), (54, 46, 72), (74, 64, 96), (98, 86, 122), (130, 116, 154)],
           'leather': [(40, 14, 18), (60, 22, 24), (84, 32, 32), (108, 46, 42), (138, 66, 56), (170, 92, 74)],
           'page': [(170, 146, 108), (196, 172, 130), (216, 196, 154), (232, 216, 178), (244, 232, 202), (253, 246, 226)],
           'gold': [(74, 44, 14), (122, 78, 22), (176, 120, 34), (218, 164, 54), (246, 208, 98), (255, 240, 176)],
           'crystal': [(120, 120, 120), (150, 150, 150), (182, 182, 182), (212, 212, 212), (236, 236, 236), (255, 255, 255)],
           'core': [(150, 150, 150), (176, 176, 176), (200, 200, 200), (224, 224, 224), (244, 244, 244), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def glyph(d, cx, cy, s, kind, w=1):
    """A letter of a script that does not exist."""
    P = lambda *q: d.line([(cx + a * s, cy + b * s) for a, b in q], fill=255, width=w)
    k = kind % 7
    if k == 0: P((-1, 1), (0, -1), (1, 1)), P((-.5, .2), (.5, .2))
    if k == 1: P((-1, -1), (1, -1), (0, 0), (1, 1), (-1, 1))
    if k == 2: P((0, -1), (0, 1)), P((-1, -.4), (0, -1), (1, -.4))
    if k == 3: P((-1, 0), (0, -1), (1, 0), (0, 1), (-1, 0)), P((0, -.2), (0, .3))
    if k == 4: P((-1, -1), (-1, 1), (1, 1)), P((0, -1), (1, -.2))
    if k == 5: P((1, -1), (-1, -.3), (1, .3), (-1, 1))
    if k == 6: P((-1, -1), (0, 0), (1, -1)), P((0, 0), (0, 1)), P((-.7, .6), (.7, .6))


def paint(mat, w, h, face, rune):
    """One face in flat shades, like cel animation. Cloth has long folds and a lighter hem."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    if mat in ('robe', 'lining'):
        fold = np.sin(x * .72 + 2.2 * noise(w, h, 9) + rnd.uniform(0, 6)) + .5 * np.sin(x * .31 + rnd.uniform(0, 6))
        v = 1.9 + .95 * fold + .7 * (1 - y / max(1, h)) + (.7 if face == 1 else -.7 if face == 0 else 0)
    elif mat == 'gold':
        v = 2.4 + .9 * (1 - y / max(1, h)) + .8 * (noise(w, h, 4) - .5) + 1.6 * (np.abs((x + y) % 22 - 6) < 2)
    elif mat == 'page':
        v = 3.6 + .8 * (noise(w, h, 6) - .5) - 1.3 * (np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)) < 1)
        if face != 3: v = v - 1.4 * (((y if face in (0, 1) else x) % 2) == 0)
    elif mat in ('glove', 'leather', 'void'):
        v = 2.2 + 1.3 * (noise(w, h, 5) - .5) + .8 * (1 - y / max(1, h))
    else:
        v = 2.6 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    if min(w, h) > 5 and mat not in ('void', 'page'):
        v = np.where((np.minimum(x, y) < 1) & (np.minimum(x, y) <= np.minimum(w - 1 - x, h - 1 - y)), v + 1.1, v)
        v = np.where((np.minimum(w - 1 - x, h - 1 - y) < 1) & (np.minimum(x, y) > np.minimum(w - 1 - x, h - 1 - y)), v - 1.2, v)
    glow = Image.new('L', (w, h), 0)
    mark = Image.new('L', (w, h), 0)
    if mat in ('robe', 'lining', 'leather') and min(w, h) >= 8:
        # where light tears through the cloth
        g = ImageDraw.Draw(glow)
        for _ in range(max(1, w * h // 260)):
            px, py, a = rnd.uniform(0, w), rnd.uniform(0, h), math.pi / 2 + rnd.uniform(-.5, .5)
            for step in range(rnd.randint(3, 7)):
                a += rnd.uniform(-.7, .7)
                qx, qy = px + math.cos(a) * rnd.uniform(2, 4), py + math.sin(a) * rnd.uniform(2, 4)
                g.line([px, py, qx, qy], fill=255, width=2 if step == 1 else 1)
                px, py = qx, qy
    d = ImageDraw.Draw(mark)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    line = lambda *p: d.line([(cx + a, cy + b) for a, b in p], fill=255)
    if rune == 1 and face == 2:
        d.ellipse([cx - 6, cy - 6, cx + 6, cy + 6], outline=255), line((0, -6), (5, 3), (-5, 3), (0, -6)), line((0, 6), (5, -3), (-5, -3), (0, 6))
    if rune == 2 and face in (2, 3):
        for k in range(-2, 3): glyph(d, cx + k * 4.6, cy, 1.8, k + 9)
    if rune == 3 and face in (1, 2, 3, 4, 5):
        line((0, -3), (4, 0), (0, 3), (-4, 0), (0, -3)), line((-6, 0), (-4, 0)), line((4, 0), (6, 0))
    if rune == 4 and face in (2, 3, 4, 5):
        for k in range(-(w // 12), w // 12 + 1): glyph(d, cx + k * 5, cy, 1.8, k * 3 + face + 8)
    if rune == 5 and face in (2, 3):
        for k in range(-(w // 14), w // 14 + 1): glyph(d, cx + k * 5, cy + 3, 1.9, k * 2 + w + 8)
        line((-w / 2 + 1, -3), (w / 2 - 1, -3))
    if rune == 6 and face == 2:
        d.ellipse([cx - 6, cy - 6, cx + 6, cy + 6], outline=255), glyph(d, cx, cy, 3, 3), d.rectangle([2, 2, w - 3, h - 3], outline=255)
    if rune == 7 and face == 3:
        for row in range(3, h - 2, 3):
            if row < 11: d.line([(3, row), (3 + rnd.randint(6, max(7, w - 7)), row)], fill=190)
        glyph(d, cx, h - 5, 2.6, w)
    if rune and rune != 7:
        near = np.asarray(mark.filter(ImageFilter.MaxFilter(3)))
        v = np.where(near > 0, v - 1.0, v)
    shades = np.array(PALETTE[mat], np.float32)
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = shades[level] + nprnd.integers(-2, 3, (h, w, 1))
    if mat == 'robe' and h > 14 and face in (2, 3, 4, 5):
        # a thread of gold along the hem
        colour[h - 2] = np.where(x[h - 2:h - 1].T % 4 < 3, PALETTE['gold'][3], colour[h - 2])
    return np.clip(colour, 0, 255).astype(np.uint8), np.asarray(mark), np.asarray(glow)


# shelves: tallest first
faces = []
for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
        faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
place = {}
x = y = 1
row = 0
for h, w, i, f in sorted(faces, reverse=True):
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    bone, mat, _, _, _, rune = boxes[i]
    colour, mark, glow = paint(mat, w, h, f, rune)
    # a border of its own colour, so that nothing bleeds in from the next face
    body[y - 1:y + h + 1, x - 1:x + w + 1, :3] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    body[y - 1:y + h + 1, x - 1:x + w + 1, 3] = 255
    runes[y:y + h, x:x + w], cracks[y:y + h, x:x + w] = mark, glow
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

os.makedirs(TEXTURES, exist_ok=True)
os.makedirs(ASSETS + 'models/guardian', exist_ok=True)
Image.fromarray(body, 'RGBA').save(TEXTURES + 'arcane_body.png')


def light(alpha, name, blur=False):
    a = np.asarray(alpha)
    Image.fromarray(np.dstack([np.full(a.shape, 255, np.uint8)] * 3 + [a.astype(np.uint8)]), 'RGBA').save(TEXTURES + name + '.png')
    if blur: open(TEXTURES + name + '.png.mcmeta', 'w').write('{"texture":{"blur":true}}\n')


light(runes, 'arcane_runes')
light(cracks, 'arcane_tears')
with open(ASSETS + 'models/guardian/arcane.txt', 'w') as out:
    out.write('# written by tools/guardians/arcane_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, MATERIAL[mat], ' '.join('%g' % round(n, 3) for n in numbers)))

# ---- the seals: K times larger, then made smaller
K, S = 3, 512
N = S * K
C = N / 2


def canvas():
    im = Image.new('L', (N, N), 0)
    return im, ImageDraw.Draw(im)


pt = lambda r, a: (C + r * C * math.cos(a), C + r * C * math.sin(a))


def finish(im, name, blur=7, more=.9):
    im = im.resize((S, S), Image.LANCZOS)
    a = np.asarray(im).astype(float)
    b = np.asarray(im.filter(ImageFilter.GaussianBlur(blur))).astype(float)
    a = np.clip(a + b * more, 0, 255)
    a[0] = a[-1] = 0
    a[:, 0] = a[:, -1] = 0
    light(a, name, True)


def ring(d, r, w): d.ellipse([C - r * C, C - r * C, C + r * C, C + r * C], outline=255, width=int(w * K))


def poly(d, n, r, off, w, skip=1): d.line([pt(r, off + k * skip * math.tau / n) for k in range(n + 2)], fill=255, width=int(w * K), joint='curve')


def letters(im, r, count, size, w, seed):
    """Letters around a ring, each turned to stand on it."""
    pick = random.Random(seed)
    for k in range(count):
        s = int(size * 3)
        tile = Image.new('L', (s, s), 0)
        glyph(ImageDraw.Draw(tile), s / 2, s / 2, size, pick.randrange(7), int(w * K))
        a = k * math.tau / count
        tile = tile.rotate(-math.degrees(a) - 90, Image.BICUBIC)
        px, py = pt(r, a)
        im.paste(255, (int(px - s / 2), int(py - s / 2)), tile)


# the seal of the book: two rings of letters around a star of seven points, with an open eye
im, d = canvas()
ring(d, .965, 4), ring(d, .925, 1.4), ring(d, .775, 2.6), ring(d, .565, 1.8), ring(d, .535, 1.2), ring(d, .30, 2.4)
letters(im, .85, 28, 26, 2.2, 5)
letters(im, .435, 14, 20, 1.8, 6)
poly(d, 7, .775, -math.pi / 2, 3, 3), poly(d, 7, .775, -math.pi / 2, 1.6, 2)
for k in range(7):
    a = -math.pi / 2 + k * math.tau / 7
    x0, y0 = pt(.775, a)
    d.ellipse([x0 - 15 * K, y0 - 15 * K, x0 + 15 * K, y0 + 15 * K], fill=0, outline=255, width=int(2.4 * K))
    glyph(d, x0, y0, 8 * K, k, int(2 * K))
d.line([pt(.27, a) for a in np.linspace(math.pi, 0, 3)], fill=0)
arc = [(C + q * .25 * C, C - (1 - q * q) * .15 * C) for q in np.linspace(-1, 1, 24)] + [(C + q * .25 * C, C + (1 - q * q) * .15 * C) for q in np.linspace(1, -1, 24)]
d.line(arc + arc[:2], fill=255, width=int(3 * K), joint='curve')
d.ellipse([C - .085 * C, C - .085 * C, C + .085 * C, C + .085 * C], outline=255, width=int(3 * K))
d.ellipse([C - .03 * C, C - .03 * C, C + .03 * C, C + .03 * C], fill=255)
finish(im, 'arcane_seal')

# the ward: plain rings and many small letters, for what turns around him
im, d = canvas()
ring(d, .97, 5), ring(d, .80, 3)
letters(im, .885, 36, 24, 2.4, 9)
for k in range(36):
    a = (k + .5) * math.tau / 36
    d.line([pt(.80, a), pt(.765, a)], fill=255, width=int(2 * K))
finish(im, 'arcane_ring', 5)

# the eye that waits for a spell
im, d = canvas()
ring(d, .96, 5), ring(d, .88, 2)
for k in range(24):
    a = k * math.tau / 24
    d.polygon([pt(.88, a - .05), pt(.88, a + .05), pt(.70 if k % 2 else .60, a)], fill=255)
arc = [(C + q * .56 * C, C - (1 - abs(q) ** 1.7) * .34 * C) for q in np.linspace(-1, 1, 40)] + [(C + q * .56 * C, C + (1 - abs(q) ** 1.7) * .34 * C) for q in np.linspace(1, -1, 40)]
d.line(arc + arc[:2], fill=255, width=int(7 * K), joint='curve')
ring(d, .28, 6), ring(d, .20, 2)
d.polygon([(C, C - .25 * C), (C + .05 * C, C), (C, C + .25 * C), (C - .05 * C, C)], fill=255)
finish(im, 'arcane_eye', 8, 1.0)

# a page: a leaf of the book with its writing
W, H = 64, 80
im = Image.new('RGBA', (W, H), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
edge = [(3 + rnd.uniform(-1, 2), 2 + k * 7.6) for k in range(11)] + [(61 + rnd.uniform(-2, 1), 78 - k * 7.6) for k in range(11)]
d.polygon(edge, fill=(238, 224, 188, 255), outline=(150, 118, 78, 255))
for k in range(11, 66, 6): d.line([(11, k), (rnd.randint(34, 53), k)], fill=(104, 52, 130, 255), width=2)
mark = Image.new('L', (W, H), 0)
glyph(ImageDraw.Draw(mark), 44, 62, 8, 3, 2)
im.paste((168, 40, 96, 255), (0, 0), mark)
im.save(TEXTURES + 'arcane_page.png')

# the letters by themselves, eight in a row, for the ones that fly
L = 64
im = Image.new('L', (L * 8, L), 0)
for k in range(8): glyph(ImageDraw.Draw(im), L * k + L / 2, L / 2, 19, k if k < 7 else 3, 6)
a = np.asarray(im).astype(float)
light(np.clip(a + 1.1 * np.asarray(im.filter(ImageFilter.GaussianBlur(5))).astype(float), 0, 255), 'arcane_letters', True)
print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

#!/usr/bin/env python3
"""Air Guardian: writes its model (boxes and where each face is on the texture) and paints the textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/air_guardian.py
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
MATERIAL = {'white': 'stone', 'mask': 'stone', 'panel': 'stone', 'cloth': 'stone', 'feather': 'stone', 'dark': 'stone',
            'gold': 'gold', 'crystal': 'crystal', 'core': 'core', 'eye': 'eye'}
BONES = [('hips', '-', (0, 26, 0)), ('chest', 'hips', (0, 31, 0)), ('head', 'chest', (0, 48, 0))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), rune=0):
    boxes.append((bone, mat, c, s, r, rune))


def both(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone + 'L', mat, c, s, r, rune)
    box(bone + 'R', mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


# ---- the two crossed cubes it always floated over, in frames of gold
for name, size, y in (('cubeA', 10.4, 12), ('cubeB', 9.2, 12)):
    BONES.append((name, '-', (0, y, 0)))
    box(name, 'panel', (0, y, 0), (size, size, size), (0, 0, 0), 1)
    h = size / 2
    for a in (1, -1):
        for b in (1, -1):
            box(name, 'gold', (0, y + a * h, b * h), (size + 1.6, 1.5, 1.5))
            box(name, 'gold', (a * h, y, b * h), (1.5, size - 1.4, 1.5))
            box(name, 'gold', (a * h, y + b * h, 0), (1.5, 1.5, size - 1.4))
BONES.append(('seed', '-', (0, 12, 0)))
box('seed', 'core', (0, 21.4, 0), (2.4, 2.4, 2.4), (45, 0, 45))

# ---- a slim body of porcelain
box('hips', 'gold', (0, 24.6, 0), (4.4, 2.2, 4.2), (0, 45, 0))
box('hips', 'white', (0, 27.6, 0), (7, 4.6, 5.4))
box('hips', 'gold', (0, 30.2, 0), (6.4, 1.2, 5.2))
box('chest', 'dark', (0, 32.6, 0), (4.6, 4.4, 3.8))
box('chest', 'white', (0, 36.4, .1), (9, 5, 6))
box('chest', 'white', (0, 41.6, 0), (12.6, 6.6, 7.4), (0, 0, 0), 2)
box('chest', 'gold', (0, 45.2, 0), (9.4, 1.4, 6.6))
box('chest', 'gold', (3.9, 39.2, 3.9), (1, 9, 1), (0, 0, -24))
box('chest', 'gold', (-3.9, 39.2, 3.9), (1, 9, 1), (0, 0, 24))
box('chest', 'gold', (0, 41.6, 4), (4.6, 4.6, 1), (0, 0, 45))
box('chest', 'core', (0, 41.6, 4.4), (3, 3, 1.4), (0, 0, 45))
box('chest', 'crystal', (0, 34.4, 3.2), (1.6, 3, 1), (0, 0, 0))
for side in (1, -1): box('chest', 'cloth', (3.4 * side, 47, -.6), (7.6, 2.8, 8.4), (0, 0, 14 * side))
box('chest', 'cloth', (0, 46.8, 3.6), (7, 3, 2), (-14, 0, 0))

# ---- the mask, with a crest of gold and hair of wind
box('head', 'white', (0, 53, -.6), (7.6, 8.6, 7.4))
box('head', 'mask', (0, 52.8, 3.7), (7.2, 9, 1.4))
box('head', 'mask', (0, 47.9, 3.4), (3.8, 2.4, 1.4), (0, 0, 45))
box('head', 'gold', (0, 55.6, 4.5), (1.3, 6.4, .9))
box('head', 'gold', (0, 60.2, 4), (1.9, 6.6, 1.5), (12, 0, 0))
box('head', 'crystal', (0, 57.8, 4.8), (1.7, 1.7, 1), (0, 0, 45))
for side in (1, -1):
    box('head', 'dark', (2.05 * side, 53, 4.3), (3.2, 1.9, .5), (0, 0, 18 * side))
    box('head', 'eye', (2.05 * side, 53, 4.5), (2.6, 1, .5), (0, 0, 18 * side))
    box('head', 'gold', (2 * side, 54.8, 4.6), (4.2, .9, .8), (0, 0, 22 * side))
    box('head', 'gold', (4.7 * side, 56, .8), (1, 9, 3.2), (-24, 0, -16 * side))
    box('head', 'white', (5.5 * side, 58.4, -2.4), (.9, 9.6, 2.6), (-40, 0, -20 * side))
for i, x in enumerate((-2.4, 0, 2.4)):
    n = 'hair%d' % i
    up = 1.2 if i == 1 else 0
    BONES += [(n + 'a', 'head', (x, 57 + up, -2.4)), (n + 'b', n + 'a', (x, 57.4 + up, -9)), (n + 'c', n + 'b', (x, 57 + up, -16))]
    box(n + 'a', 'cloth', (x, 57.4 + up, -5.6), (3, 3.4, 7.4))
    box(n + 'b', 'cloth', (x, 57.2 + up, -12.6), (2.5, 2.7, 7.2))
    box(n + 'c', 'feather', (x, 57 + up, -19.4), (1.7, 1.7, 7.4))

# ---- arms: the shoulders float apart from the body, and so do the gauntlets
BONES += [('padL', 'chest', (8, 45, 0)), ('armL', 'chest', (8.4, 43.4, 0)), ('foreL', 'armL', (9.6, 35, 0)), ('handL', 'foreL', (9.8, 25.4, 0)),
          ('padR', 'chest', (-8, 45, 0)), ('armR', 'chest', (-8.4, 43.4, 0)), ('foreR', 'armR', (-9.6, 35, 0)), ('handR', 'foreR', (-9.8, 25.4, 0))]
both('pad', 'white', (11.6, 47.2, 0), (7.6, 4.6, 8.2), (0, 0, -20), 3)
both('pad', 'gold', (12.4, 44.8, 0), (8, 1.2, 8.8), (0, 0, -20))
both('pad', 'white', (13.6, 51, -.4), (2.2, 8, 4.8), (0, 0, -40))
both('pad', 'gold', (16.6, 54, -.4), (1.4, 5.6, 2.8), (0, 0, -40))
both('pad', 'crystal', (11.8, 47.6, 4.3), (2, 2, 1), (0, 0, 45))
both('arm', 'dark', (9.2, 40, 0), (2.6, 7.6, 2.8))
both('arm', 'gold', (9.4, 36.6, 0), (3.6, 1.2, 3.8))
both('fore', 'white', (9.8, 31.8, 0), (5, 6, 5.4), (0, 0, 0), 4)
both('fore', 'gold', (9.8, 35, 0), (6, 1.3, 6.4))
both('fore', 'white', (9.8, 27.4, 0), (4, 3.6, 4.4))
both('fore', 'white', (12.8, 33.4, -1), (1, 10, 4), (0, 0, -10))
both('fore', 'crystal', (9.8, 32, 2.9), (1.6, 3, .8))
both('hand', 'white', (9.8, 24, .2), (3.2, 3, 3.2))
for k in (-1, 0, 1): both('hand', 'gold', (9.8 + k * 1.1, 21, .6), (.8, 3.6, .9), (-8, 0, k * 6))
both('hand', 'gold', (8.2, 22.8, .7), (.8, 2.6, .9), (0, 0, -20))

# ---- ribbons around the waist, that hang down over the cubes
for i in range(6):
    a = i * 60 + 30
    sx, cz = math.sin(math.radians(a)), math.cos(math.radians(a))
    n = 'sash%d' % i
    BONES += [(n + 'a', 'hips', (sx * 3, 27, cz * 2.6)), (n + 'b', n + 'a', (sx * 4.6, 19.6, cz * 4.6))]
    box(n + 'a', 'white' if i % 2 else 'cloth', (sx * 4.3, 23.2, cz * 4.1), (4, 8, .9), (-12, a, 0))
    box(n + 'b', 'cloth' if i % 2 else 'white', (sx * 5.6, 15.8, cz * 5.6), (3, 8.4, .8), (-12, a, 0), 5)
    box(n + 'b', 'gold', (sx * 6.5, 11.4, cz * 6.5), (3.2, 1.2, 1.1), (-12, a, 0))

# ---- the scarf
for side, s in (('L', 1), ('R', -1)):
    n = 'scarf' + side
    BONES += [(n + 'a', 'chest', (2.6 * s, 47, -4)), (n + 'b', n + 'a', (3 * s, 46, -12)), (n + 'c', n + 'b', (3.4 * s, 45, -20)), (n + 'd', n + 'c', (3.8 * s, 44, -28))]
    for k, (j, w) in enumerate((('a', 4.4), ('b', 4), ('c', 3.4), ('d', 2.6))):
        box(n + j, 'cloth', ((2.8 + .4 * k) * s, 46.6 - k, -8 - 8 * k), (w, .9, 8.6), (-7, 0, 0))

# ---- the wings: four blades each, one for each point of its concentration
for side, s in (('L', 1), ('R', -1)):
    BONES.append(('wing' + side, 'chest', (3.4 * s, 43, -5)))
    box('wing' + side, 'gold', (3.4 * s, 43, -5.4), (3.4, 5.6, 2.4), (0, 0, -20 * s))
    box('wing' + side, 'crystal', (3.4 * s, 43, -6.8), (1.8, 1.8, 1.2), (0, 0, 45))
    for k, long in enumerate((27, 33, 29, 22)):
        n = 'feather%s%d' % (side, k)
        x, y, z = 3.4 * s, 43, -6.6 - .9 * k
        BONES.append((n, 'wing' + side, (x, y, z)))
        box(n, 'gold', (x, y + 6, z), (2.4, 5, 1.6))
        box(n, 'gold', (x, y + 8.8, z), (3.8, 1.2, 1.8))
        # a blade: its point is a square stood on its corner, right where the blade ends
        top = y + 9 + long * .86
        box(n, 'feather', (x, y + 9 + long * .43, z), (6, long * .86, .8), (0, 0, 0), 6)
        box(n, 'feather', (x, top, z), (4.24, 4.24, .78), (0, 0, 45), 7)
        # and the vane on its outer side, shorter
        low = y + 9 + long * .46
        box(n, 'feather', (x + 3.4 * s, y + 9 + long * .23, z - .2), (3, long * .46, .6), (0, 0, 0), 8)
        box(n, 'feather', (x + 3.4 * s, low, z - .2), (2.12, 2.12, .58), (0, 0, 45), 8)
        box(n, 'crystal', (x, y + 9 + long * .36, z), (1, long * .74, 1.2))

rnd = random.Random(23)
nprnd = np.random.default_rng(23)
body = np.zeros((SIZE, SIZE, 4), np.uint8)
runes = np.zeros((SIZE, SIZE), np.uint8)
cracks = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'white': [(112, 132, 176), (152, 174, 212), (192, 210, 236), (222, 235, 249), (241, 248, 255), (255, 255, 255)],
           'mask': [(150, 130, 100), (194, 176, 142), (224, 212, 184), (243, 235, 214), (252, 248, 236), (255, 255, 252)],
           'panel': [(42, 44, 118), (60, 66, 156), (82, 92, 194), (110, 124, 226), (146, 162, 247), (192, 206, 255)],
           'cloth': [(20, 74, 120), (28, 104, 152), (40, 142, 182), (70, 182, 208), (120, 216, 228), (184, 244, 244)],
           'feather': [(92, 138, 208), (128, 176, 232), (168, 210, 247), (206, 234, 253), (236, 249, 255), (255, 255, 255)],
           'dark': [(18, 20, 44), (26, 30, 62), (36, 42, 84), (50, 58, 108), (68, 78, 136), (92, 104, 168)],
           'gold': [(96, 60, 20), (146, 98, 30), (196, 142, 46), (230, 182, 72), (250, 218, 116), (255, 244, 190)],
           'crystal': [(120, 120, 120), (150, 150, 150), (182, 182, 182), (212, 212, 212), (236, 236, 236), (255, 255, 255)],
           'core': [(150, 150, 150), (176, 176, 176), (200, 200, 200), (224, 224, 224), (244, 244, 244), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6}

def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def curl(d, cx, cy, r, turn, way=1, w=1):
    """The sign of the wind: a line that winds up on itself."""
    d.line([(cx + r * (1 - k / 26) * math.cos(turn + way * k * .34), cy + r * (1 - k / 26) * math.sin(turn + way * k * .34)) for k in range(24)], fill=255, width=w)


def paint(mat, w, h, face, rune):
    """One face in flat shades, like cel animation."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    up = 1 - y / max(1, h)
    if mat == 'cloth':
        fold = np.sin(x * .8 + 2 * noise(w, h, 9) + rnd.uniform(0, 6))
        v = 2.2 + .8 * fold + .8 * up + (.8 if face == 1 else -.6 if face == 0 else 0)
    elif mat == 'feather':
        # the barbs run up and out from the middle, and the tip is the colour of the sky
        v = {6: 5 - 2.4 * up ** 1.5, 7: 2.6 - .7 * up, 8: 3.4 - 1.6 * up}.get(rune, 3.9) + .9 * ((np.abs(x - (w - 1) / 2) + y) % 5 < 1.4) * -1 + .5 * (noise(w, h, 5) - .5)
    elif mat == 'gold':
        v = 2.5 + .9 * up + .7 * (noise(w, h, 4) - .5) + 1.6 * (np.abs((x + y) % 22 - 6) < 2)
    elif mat == 'panel':
        v = 1.7 + 1.5 * up + 1.1 * (np.abs((x + y) % 34 - 12) < 4) + .5 * (noise(w, h, 6) - .5)
    elif mat in ('white', 'mask'):
        v = 2.7 + 1.1 * up + 1.2 * (np.abs((x + y) % 30 - 9) < 2.5) + .4 * (noise(w, h, 6) - .5) + (.6 if face == 1 else -1 if face == 0 else 0)
    elif mat == 'dark':
        v = 1.8 + 1.0 * up + 1.0 * (y % 4 == 0)
    else:
        v = 2.6 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    if min(w, h) > 5 and mat != 'feather':
        v = np.where((np.minimum(x, y) < 1) & (np.minimum(x, y) <= np.minimum(w - 1 - x, h - 1 - y)), v + 1.1, v)
        v = np.where((np.minimum(w - 1 - x, h - 1 - y) < 1) & (np.minimum(x, y) > np.minimum(w - 1 - x, h - 1 - y)), v - 1.3, v)
    glow = Image.new('L', (w, h), 0)
    mark = Image.new('L', (w, h), 0)
    if mat in ('white', 'mask', 'panel', 'feather') and min(w, h) >= 7:
        # where the wind inside of it shows
        g = ImageDraw.Draw(glow)
        for _ in range(max(1, w * h // 200)):
            px, py, a = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(0, 6.28)
            for step in range(rnd.randint(3, 6)):
                a += rnd.uniform(-.8, .8)
                qx, qy = px + math.cos(a) * rnd.uniform(2, 4), py + math.sin(a) * rnd.uniform(2, 4)
                g.line([px, py, qx, qy], fill=255, width=1)
                px, py = qx, qy
    d = ImageDraw.Draw(mark)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    if rune == 1: curl(d, cx - 1.5, cy, min(w, h) * .3, 0), curl(d, cx + 1.5, cy, min(w, h) * .3, math.pi)
    if rune == 2 and face == 3:
        for s in (1, -1): d.line([(cx + s * 11, cy + 3), (cx + s * 7, cy - 3), (cx + s * 6, cy + 4)], fill=255)
    if rune in (3, 4) and face in (2, 3, 4, 5): curl(d, cx, cy, min(w, h) * .32, face, 1 if face % 2 else -1)
    if rune == 5 and face in (2, 3): d.line([(cx, 2), (cx, h - 4)], fill=255), d.line([(cx - 2, 4), (cx, 2), (cx + 2, 4)], fill=255)
    if rune == 6 and face in (2, 3):
        for k in range(8, h - 6, 14): d.line([(1, k + 3), (cx, k), (w - 2, k + 3)], fill=200)
    if rune and rune < 6:
        near = np.asarray(mark.filter(ImageFilter.MaxFilter(3)))
        v = np.where(near > 0, v - .9, v)
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = np.array(PALETTE[mat], np.float32)[level] + nprnd.integers(-2, 3, (h, w, 1))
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
Image.fromarray(body, 'RGBA').save(TEXTURES + 'air_body.png')


def light(alpha, name, blur=False):
    a = np.asarray(alpha)
    Image.fromarray(np.dstack([np.full(a.shape, 255, np.uint8)] * 3 + [a.astype(np.uint8)]), 'RGBA').save(TEXTURES + name + '.png')
    if blur: open(TEXTURES + name + '.png.mcmeta', 'w').write('{"texture":{"blur":true}}\n')


light(runes, 'air_runes')
light(cracks, 'air_tears')
with open(ASSETS + 'models/guardian/air.txt', 'w') as out:
    out.write('# written by tools/guardians/air_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, MATERIAL[mat], ' '.join('%g' % round(n, 3) for n in numbers)))

print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

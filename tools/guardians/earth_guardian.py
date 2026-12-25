#!/usr/bin/env python3
"""Earth Guardian: writes its model (boxes and where each face is on the texture) and paints the textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/earth_guardian.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = 'src/main/resources/assets/arsmagica2/'
TEXTURES = ASSETS + 'textures/guardian/'
RES = 2       # texels per unit
SIZE = 512

# bone: parent, pivot
BONES = [('chest', '-', (0, 42, 0)), ('spine', 'chest', (0, 38, 0)), ('orbit', 'spine', (0, 24, 0)), ('head', 'chest', (0, 61, 3)),
         ('armL', 'chest', (15, 57, 0)), ('foreL', 'armL', (21, 41, 0)), ('handL', 'foreL', (21.5, 22, 0)),
         ('armR', 'chest', (-15, 57, 0)), ('foreR', 'armR', (-21, 41, 0)), ('handR', 'foreR', (-21.5, 22, 0))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), rune=0):
    boxes.append((bone, mat, c, s, r, rune))


def both(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone + 'L', mat, c, s, r, rune)
    box(bone + 'R', mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


# the core first: it is what the rest gathers around
box('chest', 'core', (0, 51, 8.2), (6, 6, 6), (0, 0, 45))
for a in range(4):
    t = math.radians(45 + 90 * a)
    box('chest', 'gold', (math.cos(t) * 5.6, 51 + math.sin(t) * 5.6, 8.4), (2.4, 11, 3.4), (0, 0, 45 + 90 * a))
box('chest', 'stone', (0, 52, 0), (24, 14, 13))
box('chest', 'stone', (8.4, 54, 5.6), (10, 11, 5), (-8, 14, 6), 1)
box('chest', 'stone', (-8.4, 54, 5.6), (10, 11, 5), (-8, -14, -6), 1)
box('chest', 'stone', (0, 60, -1.5), (21, 5, 11))
box('chest', 'stone', (0, 43, 0), (15, 7, 10))
box('chest', 'gold', (0, 39, 0), (12, 2.4, 9))
box('chest', 'stone', (0, 68, -8), (7, 20, 7), (-30, 0, 0))
box('chest', 'stone', (8, 64, -7), (6, 16, 6), (-30, 0, -20))
box('chest', 'stone', (-8, 64, -7), (6, 16, 6), (-30, 0, 20))
box('spine', 'crystal', (0, 30, 0), (5, 14, 5), (0, 45, 0))
box('spine', 'crystal', (0, 18, 0), (3.2, 11, 3.2), (0, 20, 0))
box('spine', 'crystal', (0, 10, 0), (1.8, 6, 1.8), (0, 45, 0))
for a in range(4):
    t = math.radians(90 * a)
    box('orbit', 'stone', (math.cos(t) * 9, 25 + (a % 2) * 5, math.sin(t) * 9), (4, 9 + (a % 2) * 3, 4), (12 * math.sin(t), 30 * a, -12 * math.cos(t)))
box('head', 'stone', (0, 66.5, 4), (11, 9, 11), (0, 0, 0), 2)
box('head', 'stone', (0, 61.8, 6), (8.6, 3.6, 8))
box('head', 'stone', (0, 69.8, 9.4), (12.4, 2.6, 3.4), (14, 0, 0))
box('head', 'gold', (0, 71.6, 4), (11.8, 1.8, 11.8))
box('head', 'eye', (2.9, 67, 9.5), (3.2, 1.5, .6), (0, 0, 12))
box('head', 'eye', (-2.9, 67, 9.5), (3.2, 1.5, .6), (0, 0, -12))
box('head', 'stone', (6.2, 76, 2.4), (3, 11, 3), (-14, 0, -20))
box('head', 'stone', (-6.2, 76, 2.4), (3, 11, 3), (-14, 0, 20))
box('head', 'crystal', (0, 76.4, 6), (2.6, 9, 2.6), (-12, 45, 0))
both('arm', 'stone', (20, 59.5, 0), (14, 13, 16), (0, 0, -12), 3)
both('arm', 'gold', (20.6, 53.2, 0), (14.6, 2, 16.6), (0, 0, -12))
both('arm', 'stone', (21.5, 69.5, 0), (5, 13, 5), (0, 0, -20))
both('arm', 'stone', (27, 65, -2.5), (4, 11, 4), (-8, 0, -48))
both('arm', 'stone', (18, 67, -5), (4, 9, 4), (-26, 0, -8))
both('arm', 'stone', (21, 46.5, 0), (8, 12, 8))
both('fore', 'crystal', (21, 40.5, 0), (5, 5, 5), (0, 45, 0))
both('fore', 'stone', (21.7, 31, .5), (12, 17, 13), (0, 0, 0), 4)
both('fore', 'gold', (21.7, 37.2, .5), (12.8, 2.4, 13.8))
both('fore', 'gold', (21.7, 25, .5), (12.8, 1.6, 13.8))
both('fore', 'stone', (28.4, 33, -1), (3, 16, 7), (0, 0, -9))
both('hand', 'stone', (21.6, 17.6, .5), (10.4, 7.6, 11.4))
for k in (-1, 0, 1):
    both('hand', 'stone', (21.6 + k * 3.5, 12.8, 5), (3.1, 6.4, 4.6), (-10, 0, 0))
both('hand', 'stone', (16.4, 14.6, 1), (3, 6.4, 4), (0, 0, 12))

# its armour: six plates over all of that, the last two over the core. They fall in this order
box('foreR', 'plate0', (-22.4, 31, .8), (15.4, 13, 16.4), (0, 0, 3), 5)
box('foreR', 'plate0', (-30.6, 33, 0), (4, 21, 11), (0, 0, 10))
box('foreL', 'plate1', (22.4, 31, .8), (15.4, 13, 16.4), (0, 0, -3), 5)
box('foreL', 'plate1', (30.6, 33, 0), (4, 21, 11), (0, 0, -10))
for i, (bone, k) in enumerate((('armR', -1), ('armL', 1))):
    box(bone, 'plate%d' % (2 + i), (k * 22.5, 62, 0), (18, 15, 20), (0, 0, k * -14), 5)
    box(bone, 'plate%d' % (2 + i), (k * 24, 71, 0), (15, 5, 15), (0, 0, k * -24))
    box(bone, 'plate%d' % (2 + i), (k * 32, 58, 0), (5, 14, 17), (0, 0, k * -8))
for i, k in enumerate((-1, 1)):
    box('chest', 'plate%d' % (4 + i), (k * 6.8, 53, 12.2), (13.4, 17, 4.4), (-7, k * 17, k * 5), 5)
    box('chest', 'plate%d' % (4 + i), (k * 5.6, 42.4, 9.6), (10.6, 8, 4.4), (12, k * 14, k * -6))
    box('chest', 'plate%d' % (4 + i), (k * 11.4, 63, 5), (7, 5, 13), (-14, k * 10, k * -16))

rnd = random.Random(7)
nprnd = np.random.default_rng(7)
stone = np.zeros((SIZE, SIZE, 4), np.uint8)
runes = np.zeros((SIZE, SIZE), np.uint8)
cracks = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'stone': [(56, 48, 52), (82, 71, 72), (110, 97, 92), (138, 123, 112), (168, 152, 136), (202, 186, 164)],
           'plate': [(38, 44, 56), (58, 67, 82), (82, 94, 111), (109, 123, 140), (141, 156, 170), (184, 198, 206)],
           'gold': [(74, 44, 14), (122, 78, 22), (176, 120, 34), (218, 164, 54), (246, 208, 98), (255, 240, 176)],
           'crystal': [(120, 120, 120), (150, 150, 150), (182, 182, 182), (212, 212, 212), (236, 236, 236), (255, 255, 255)],
           'core': [(150, 150, 150), (176, 176, 176), (200, 200, 200), (224, 224, 224), (244, 244, 244), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def paint(mat, w, h, face, rune):
    """One face in flat shades, like cel animation: light from the top left, chipped edges, a few cuts."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    hard = mat[:5] == 'plate'
    if hard: mat = 'plate'
    if mat == 'stone' or hard:
        v = 1.9 + 1.5 * (noise(w, h, 7) - .5) + 1.4 * (noise(w, h, 3) - .5) + .9 * (1 - y / max(1, h)) + (.6 if face == 1 else -.7 if face == 0 else 0)
    elif mat == 'gold':
        v = 2.4 + .9 * (1 - y / max(1, h)) + .8 * (noise(w, h, 4) - .5) + 1.6 * (np.abs((x + y) % 26 - 6) < 2)
    else:
        v = 2.6 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y))
    chip = noise(w, h, 3) > .30
    if min(w, h) > 5:
        v = np.where((np.minimum(x, y) < 1 + chip) & (np.minimum(x, y) <= np.minimum(w - 1 - x, h - 1 - y)), v + 1.5, v)
        v = np.where((np.minimum(w - 1 - x, h - 1 - y) < 1 + chip) & (np.minimum(x, y) > np.minimum(w - 1 - x, h - 1 - y)), v - 1.5, v)
    c = Image.new('L', (w, h), 0)
    glow = Image.new('L', (w, h), 0)
    mark = Image.new('L', (w, h), 0)
    if (mat == 'stone' or hard) and min(w, h) >= 8:
        d, g = ImageDraw.Draw(c), ImageDraw.Draw(glow)
        for _ in range(max(1, w * h // 420)):
            px, py, a = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(0, math.tau)
            for step in range(rnd.randint(4, 9)):
                a += rnd.uniform(-.9, .9)
                qx, qy = px + math.cos(a) * rnd.uniform(2, 5), py + math.sin(a) * rnd.uniform(2, 5)
                d.line([px, py, qx, qy], fill=255)
                g.line([px, py, qx, qy], fill=255, width=1 if step % 3 else 2)
                if step % 3 == 1:
                    b = a + rnd.choice([-1, 1]) * 1.1
                    g.line([qx, qy, qx + math.cos(b) * 4, qy + math.sin(b) * 4], fill=200)
                px, py = qx, qy
        v = np.where(np.asarray(c) > 0, v - 1.6, v)
    if rune and (mat == 'stone' or hard):
        d = ImageDraw.Draw(mark)
        cx, cy = (w - 1) / 2, (h - 1) / 2
        line = lambda *p: d.line([(cx + a, cy + b) for a, b in p], fill=255)
        if rune == 1 and face == 3:
            line((-6, -6), (0, -2), (6, -6)), line((-6, -1), (0, 3), (6, -1)), line((-4, 5), (0, 8), (4, 5))
        if rune == 2 and face in (3, 4, 5):
            line((-9, 5), (-6, 1), (-6, -6)), line((9, 5), (6, 1), (6, -6))
            if face == 3: line((0, 2), (0, 7))
        if rune == 3 and face in (1, 2, 3, 4, 5):
            line((0, -8), (8, 0), (0, 8), (-8, 0), (0, -8)), line((0, -3), (3, 0), (0, 3), (-3, 0), (0, -3))
            line((-12, 0), (-8, 0)), line((8, 0), (12, 0))
        if rune == 4 and face in (2, 3, 4, 5):
            for k in (-6, 0, 6): line((-5, k + 2), (0, k - 2), (5, k + 2))
            line((-9, -9), (-9, 9)), line((9, -9), (9, 9))
        if rune == 5:
            a, b = w * .36, h * .36
            line((-a, -b), (a, -b), (a, b), (-a, b), (-a, -b))
            line((0, -b), (a * .5, 0), (0, b), (-a * .5, 0), (0, -b))
        near = np.asarray(mark.filter(ImageFilter.MaxFilter(3)))
        v = np.where(near > 0, v - 1.2, v)
    shades = np.array(PALETTE[mat], np.float32)
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = shades[level] + nprnd.integers(-3, 4, (h, w, 1))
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
    stone[y - 1:y + h + 1, x - 1:x + w + 1, :3] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    stone[y - 1:y + h + 1, x - 1:x + w + 1, 3] = 255
    runes[y:y + h, x:x + w], cracks[y:y + h, x:x + w] = mark, glow
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

os.makedirs(TEXTURES, exist_ok=True)
os.makedirs(ASSETS + 'models/guardian', exist_ok=True)
Image.fromarray(stone, 'RGBA').save(TEXTURES + 'earth_body.png')


def light(alpha, name, blur=False):
    a = np.asarray(alpha)
    Image.fromarray(np.dstack([np.full(a.shape, 255, np.uint8)] * 3 + [a.astype(np.uint8)]), 'RGBA').save(TEXTURES + name + '.png')
    if blur: open(TEXTURES + name + '.png.mcmeta', 'w').write('{"texture":{"blur":true}}\n')


light(runes, 'earth_runes')
light(cracks, 'earth_cracks')
with open(ASSETS + 'models/guardian/earth.txt', 'w') as out:
    out.write('# written by tools/guardians/earth_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + p))
    for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, mat, ' '.join('%g' % round(n, 3) for n in numbers)))

# ---- the seal on the ground: a mountain in a square turned twice, stone runes around it
K, S = 3, 512
N = S * K
C = N / 2
pt = lambda r, a: (C + r * C * math.cos(a), C + r * C * math.sin(a))
im = Image.new('L', (N, N), 0)
d = ImageDraw.Draw(im)
ring = lambda r, w: d.ellipse([C - r * C, C - r * C, C + r * C, C + r * C], outline=255, width=int(w * K))
poly = lambda n, r, off, w: d.line([pt(r, off + k * math.tau / n) for k in range(n + 2)], fill=255, width=int(w * K), joint='curve')
ring(.965, 4), ring(.90, 1.6), ring(.70, 2.4)
for k in range(16):
    a = k * math.tau / 16
    ur, ut = (math.cos(a), math.sin(a)), (-math.sin(a), math.cos(a))
    P = lambda i, j: (C + (ur[0] * (.80 + j * .055) + ut[0] * i * .05) * C, C + (ur[1] * (.80 + j * .055) + ut[1] * i * .05) * C)
    kind = rnd.randrange(4)
    shapes = [[(-1, -1), (0, 1), (1, -1)], [(-1, -1), (-1, 1), (1, 1), (1, -1)], [(-1, 0), (0, 1), (1, 0), (0, -1), (-1, 0)], [(-1, 1), (1, 1), (0, 1), (0, -1)]]
    d.line([P(*q) for q in shapes[kind]], fill=255, width=int(3 * K))
poly(4, .70, 0, 3.4), poly(4, .70, math.pi / 4, 3.4), poly(4, .495, 0, 1.6)
for k in range(8): d.line([pt(.70, k * math.tau / 8), pt(.90, k * math.tau / 8)], fill=255, width=int(1.6 * K))
for k in range(4):
    a = k * math.tau / 4 + math.pi / 4
    q = lambda r, t: pt(r, a + t)
    d.line([q(.12, -1.1), q(.33, 0), q(.12, 1.1)], fill=255, width=int(3 * K))
    d.line([q(.22, -.9), q(.44, 0), q(.22, .9)], fill=255, width=int(1.8 * K))
im = im.resize((S, S), Image.LANCZOS)
a = np.asarray(im).astype(float)
b = np.asarray(im.filter(ImageFilter.GaussianBlur(7))).astype(float)
a = np.clip(a + b * .9, 0, 255)
a[0] = a[-1] = 0
a[:, 0] = a[:, -1] = 0
light(a, 'earth_seal', True)

# ---- dust as it is drawn: round lumps with a lit side and a shaded one, hard edges
S = 128
yy, xx = np.mgrid[0:S, 0:S] / S * 2 - 1
lump = np.full((S, S), 9.0)
rr = random.Random(3)
for k in range(9):
    a, q = k * math.tau / 8, .44 if k < 8 else 0
    lump = np.minimum(lump, np.hypot(xx - math.cos(a) * q, yy - math.sin(a) * q) / (rr.uniform(.30, .42) if k < 8 else .5))
body = np.clip((1 - lump) * 14 + .5, 0, 1)
shade = np.full((S, S), .62)
shifted = np.full((S, S), 9.0)
rr = random.Random(3)
for k in range(9):
    a, q = k * math.tau / 8, .44 if k < 8 else 0
    shifted = np.minimum(shifted, np.hypot(xx + .10 - math.cos(a) * q, yy + .13 - math.sin(a) * q) / (rr.uniform(.30, .42) if k < 8 else .5))
shade = np.where(shifted < .92, .84, shade)
shade = np.where(np.hypot(xx + .24, yy + .28) < .42, 1.0, shade)
Image.fromarray(np.dstack([shade * 255] * 3 + [body * 255]).astype(np.uint8), 'RGBA').save(TEXTURES + 'dust.png')
open(TEXTURES + 'dust.png.mcmeta', 'w').write('{"texture":{"blur":true}}\n')
print(len(boxes), 'boxes; texture filled to', y + row)

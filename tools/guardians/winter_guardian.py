#!/usr/bin/env python3
"""Winter Guardian: writes its model (boxes and where each face is on the texture) and paints the textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/winter_guardian.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
Only the body has textures. The seals, the ice and the snow of its moves are drawn by am2.client.guardian.
"""
import math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = 'src/main/resources/assets/arsmagica2/'
TEXTURES = ASSETS + 'textures/guardian/'
RES = 2       # texels per unit
SIZE = 512

# bone: parent, pivot. The forearm and the hand leave together when it throws a fist
BONES = [('chest', '-', (0, 40, 0)), ('belly', 'chest', (0, 36, 0)), ('cubeA', 'belly', (0, 20, 0)), ('cubeB', 'belly', (0, 11, 0)),
         ('cage', 'belly', (0, 15, 0)), ('orn', 'belly', (0, 17, 0)), ('head', 'chest', (0, 60, 2)),
         ('shL', 'chest', (25, 55, 0)), ('armL', 'chest', (25, 52, 0)), ('foreL', 'armL', (26, 40, 0)), ('handL', 'foreL', (26.5, 15, 0)),
         ('shR', 'chest', (-25, 55, 0)), ('armR', 'chest', (-25, 52, 0)), ('foreR', 'armR', (-26, 40, 0)), ('handR', 'foreR', (-26.5, 15, 0))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0), rune=0):
    boxes.append((bone, mat, c, s, r, rune))


def both(bone, mat, c, s, r=(0, 0, 0), rune=0):
    box(bone + 'L', mat, c, s, r, rune)
    box(bone + 'R', mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]), rune)


# 'ice' is solid ice; in the game it is drawn as 'stone' is. 'gold' is the dark steel under the helmet
box('chest', 'core', (0, 47, 8.6), (6, 6, 6), (0, 0, 45))
for a in range(4):
    t = math.radians(45 + 90 * a)
    box('chest', 'gold', (math.cos(t) * 5.4, 47 + math.sin(t) * 5.4, 8.6), (2, 10, 3), (0, 0, 45 + 90 * a))
box('chest', 'ice', (0, 51.5, 0), (35, 12, 17), (0, 0, 0), 1)
box('chest', 'ice', (0, 58.6, -1), (25, 3.4, 13))
box('chest', 'stone', (11.5, 59.2, -.5), (12.5, 5, 16.5), (0, 0, -7))
box('chest', 'stone', (-11.5, 59.2, -.5), (12.5, 5, 16.5), (0, 0, 7))
box('chest', 'stone', (0, 41.5, 0), (17.5, 10, 17.5), (0, 45, 0))
box('chest', 'gold', (0, 45.2, 0), (24, 1.6, 15))
box('belly', 'stone', (0, 33, 0), (13.6, 8, 13.6), (0, 45, 0))
box('belly', 'ice', (0, 27, 0), (11, 5, 11))
# a mantle of icicles behind it
for x, y, s, w, tilt in ((0, 70, 24, 5.2, 0), (7.5, 68.5, 21, 4.6, 19), (14.5, 65, 18, 4.2, 38), (20, 60, 13, 3.6, 58)):
    for k in ((1, -1) if x else (1,)): box('chest', 'ice', (k * x, y, -10), (w, s, w * .8), (-20, 0, -k * tilt))
box('cubeA', 'ice', (0, 19.5, 0), (9, 8.4, 9))
box('cubeB', 'stone', (0, 11, 0), (6.4, 6.4, 6.4))
box('cubeB', 'crystal', (0, 5.6, 0), (3, 4.8, 3), (0, 45, 0))
for a in range(4):
    t = math.radians(90 * a)
    c, s = math.cos(t), math.sin(t)
    box('cage', 'ice', (c * 11, 15.5, s * 11), (2.8, 19, 2.8), (9 * s, 0, -9 * c))
    box('cage', 'crystal', (c * 11.1, 15.5, s * 11.1), (1.4, 12, 3.2), (9 * s, 0, -9 * c))
    t += math.radians(45)
    c, s = math.cos(t), math.sin(t)
    box('orn', 'stone', (c * 14.5, 19 + (a % 2) * 5, s * 14.5), (3.8, 3.8, 3.8), (45, 45 * a, 30))
    box('orn', 'crystal', (c * 14.5, 19 + (a % 2) * 5, s * 14.5), (2, 5.6, 2), (45, 45 * a, 30))
# the helmet: two halves of snow over dark steel, a slit for the eyes and a grille
box('head', 'gold', (0, 66.6, 3), (13.4, 10.8, 12.2))
box('head', 'stone', (4.5, 70.6, 3), (8, 7.6, 14.4), (0, 0, -4), 2)
box('head', 'stone', (-4.5, 70.6, 3), (8, 7.6, 14.4), (0, 0, 4), 2)
box('head', 'stone', (5.4, 62.4, 4), (5.4, 5, 13), (0, 0, 6))
box('head', 'stone', (-5.4, 62.4, 4), (5.4, 5, 13), (0, 0, -6))
box('head', 'stone', (7, 66.2, 0), (2.4, 4, 8.6))
box('head', 'stone', (-7, 66.2, 0), (2.4, 4, 8.6))
for k in (-1, 0, 1): box('head', 'gold', (k * 2, 61.6, 9.6), (1, 5, 1.2))
box('head', 'eye', (3.4, 66.1, 9.3), (3.8, 1.5, .8), (0, 0, 11))
box('head', 'eye', (-3.4, 66.1, 9.3), (3.8, 1.5, .8), (0, 0, -11))
box('head', 'ice', (7.4, 77.6, 1), (3, 11, 3), (-12, 0, -24))
box('head', 'ice', (-7.4, 77.6, 1), (3, 11, 3), (-12, 0, 24))
box('head', 'ice', (4, 78, 0), (2.4, 8, 2.4), (-16, 0, -9))
box('head', 'ice', (-4, 78, 0), (2.4, 8, 2.4), (-16, 0, 9))
box('head', 'crystal', (0, 78, 6), (2.4, 10, 2.4), (-10, 45, 0))
# shoulders: cubes that turn, with a window on every side
both('sh', 'stone', (25, 55, 0), (11.4, 11.4, 11.4), (0, 0, 0), 3)
both('sh', 'crystal', (25, 55, 0), (5, 5, 12))
both('sh', 'crystal', (25, 55, 0), (12, 5, 5))
both('arm', 'ice', (25.6, 45.4, 0), (6, 9, 6))
both('arm', 'gold', (25.6, 43, 0), (7, 2, 7))
both('fore', 'stone', (26.5, 27.6, 1), (10.6, 22, 12), (0, 0, 0), 4)
both('fore', 'crystal', (26.5, 27.6, 1), (3, 16, 12.8))
both('fore', 'crystal', (26.5, 27.6, 1), (11.4, 16, 3))
both('fore', 'ice', (26.5, 38.4, 1), (12.8, 4, 14.2))
both('fore', 'ice', (26.5, 16.6, 1), (12.2, 3, 13.4))
both('fore', 'ice', (32.6, 36, -2), (3, 13, 5), (-8, 0, -14))
both('hand', 'ice', (26.5, 12, 1), (9.6, 6, 10))
for k in (-1, 0, 1): both('hand', 'ice', (26.5 + k * 3.4, 6, 4.6), (2.7, 9, 3.2), (-13, 0, k * 4))
both('hand', 'ice', (20.6, 8.4, 1.6), (2.7, 8, 3.2), (0, 0, 13))

# the shell that fire melts, in the order it goes: shoulders, chest, collar, and the pane over the core
for i, k in enumerate((-1, 1)):
    n = 'plate%d' % i
    box('chest', n, (k * 25.5, 63.4, 0), (18, 5, 18), (0, 0, k * -10))
    box('chest', n, (k * 27, 67.4, -1), (11, 4.4, 11), (0, 20, k * -10))
    for j in (-1, 0, 1): box('chest', n, (k * 33.4, 57.4 + abs(j), j * 5.4), (2.2, 9 - 2 * abs(j), 2.2), (0, 0, k * -6))
    n = 'plate%d' % (2 + i)
    box('chest', n, (k * 13, 50.4, 9.6), (11, 13, 4.4), (0, k * 8, k * 3), 5)
    box('chest', n, (k * 9.4, 41.4, 9.4), (3, 9, 3), (6, 0, k * 5))
    box('chest', n, (k * 14.4, 42, 9.2), (2.6, 7, 2.6), (6, 0, k * 3))
box('chest', 'plate4', (0, 57.4, 8.4), (22, 4.6, 5), (-8, 0, 0))
for x in (-8, -4.4, 4.4, 8): box('chest', 'plate4', (x, 53.6, 11), (1.9, 6, 1.9), (4, 0, 0))
box('chest', 'plate5', (0, 47, 13), (13, 12, 2.6), (0, 0, 45), 5)

nprnd = np.random.default_rng(12)
body = np.zeros((SIZE, SIZE, 4), np.uint8)
runes = np.zeros((SIZE, SIZE), np.uint8)
PALETTE = {'stone': [(112, 134, 176), (146, 168, 206), (180, 202, 230), (212, 228, 244), (237, 246, 253), (255, 255, 255)],
           'ice': [(14, 54, 88), (26, 88, 126), (44, 128, 162), (78, 170, 196), (134, 212, 226), (214, 247, 250)],
           'plate': [(72, 134, 172), (102, 168, 200), (138, 198, 222), (176, 223, 238), (212, 242, 250), (244, 254, 255)],
           'gold': [(12, 18, 36), (22, 32, 56), (36, 52, 82), (56, 78, 112), (90, 118, 152), (150, 182, 204)],
           'crystal': [(120, 120, 120), (150, 150, 150), (182, 182, 182), (212, 212, 212), (236, 236, 236), (255, 255, 255)],
           'core': [(150, 150, 150), (176, 176, 176), (200, 200, 200), (224, 224, 224), (244, 244, 244), (255, 255, 255)],
           'eye': [(255, 255, 255)] * 6}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    big = g.resize((gw * cell, gh * cell), Image.BICUBIC)
    return np.asarray(big)[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def flake(d, cx, cy, r):
    """Six arms with two pairs of twigs."""
    for k in range(6):
        a = k * math.pi / 3 + math.pi / 6
        p = lambda q, b=0: (cx + math.cos(a + b) * q * r, cy + math.sin(a + b) * q * r)
        d.line([(cx, cy), p(1)], fill=255)
        for q, o in ((.45, .42), (.72, .24)):
            for s in (-1, 1):
                x, y = p(q)
                d.line([(x, y), (x + math.cos(a + s * .9) * o * r, y + math.sin(a + s * .9) * o * r)], fill=255)


def paint(mat, w, h, face, rune):
    """One face in flat shades, like cel animation: snow is soft and lit from above, ice is cut in slanted planes."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    if mat[:5] == 'plate': mat = 'plate'
    up = .7 if face == 1 else -.9 if face == 0 else 0
    if mat == 'stone':
        v = 3.1 + 1.5 * (noise(w, h, 9) - .5) + .8 * (noise(w, h, 3) - .5) + 1.0 * (.5 - y / max(1, h)) + up
        # snow lies on its upper edge, ragged
        if face not in (0, 1) and h > 7: v = np.where(y < 1.5 + 3.4 * noise(w, h, 4)[0:1].repeat(h, 0), v + 1.4, v)
    elif mat in ('ice', 'plate'):
        bend = 5 * noise(w, h, 11)
        v = 2.3 + 1.7 * (((x + y * .55 + bend) % 23) < 8) - 1.0 * (((x + y * .55 + bend) % 23) > 18) + .9 * (.5 - y / max(1, h)) + .7 * (noise(w, h, 4) - .5) + up
    elif mat == 'gold':
        v = 1.7 + 1.0 * (1 - y / max(1, h)) + .6 * (noise(w, h, 4) - .5) + up * .6
    else:
        v = 2.8 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    if min(w, h) > 5:
        lit, dark = np.minimum(x, y), np.minimum(w - 1 - x, h - 1 - y)
        chip = noise(w, h, 3) > .34
        v = np.where((lit < 1 + chip) & (lit <= dark), v + 1.6, v)
        v = np.where((dark < 1 + chip) & (lit > dark), v - 1.3, v)
    mark = Image.new('L', (w, h), 0)
    if rune:
        d = ImageDraw.Draw(mark)
        cx, cy = (w - 1) / 2, (h - 1) / 2
        line = lambda *p: d.line([(cx + a, cy + b) for a, b in p], fill=255)
        if rune == 1 and face == 2: flake(d, cx, cy, min(w, h) * .46)
        if rune == 1 and face in (4, 5): flake(d, cx, cy, min(w, h) * .40)
        if rune == 2 and face in (3, 4, 5): line((-w * .36, h * .1), (0, -h * .26), (w * .36, h * .1))
        if rune == 3 and face in (1, 2, 3, 4, 5):
            a = w * .40
            for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1)): line((i * a, j * a * .5), (i * a, j * a), (i * a * .5, j * a))
            if face == 1: flake(d, cx, cy, a * .8)
        if rune == 4 and face in (2, 3, 4, 5):
            for i in (-1, 1):
                line((i * w * .36, -h * .40), (i * w * .36, h * .40))
                for j in (-.24, 0, .24): line((i * w * .36, j * h), (i * w * .24, j * h + 4))
        if rune == 5 and face == 3: flake(d, cx, cy, min(w, h) * .42)
        near = np.asarray(mark.filter(ImageFilter.MaxFilter(3)))
        v = np.where(near > 0, v - 1.0, v)
    shades = np.array(PALETTE[mat], np.float32)
    return shades[np.clip(np.round(v), 0, 5).astype(int)].astype(np.uint8), np.asarray(mark)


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
    colour, mark = paint(mat, w, h, f, rune)
    # a border of its own colour, so that nothing bleeds in from the next face
    body[y - 1:y + h + 1, x - 1:x + w + 1, :3] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    body[y - 1:y + h + 1, x - 1:x + w + 1, 3] = 255
    runes[y:y + h, x:x + w] = mark
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

os.makedirs(TEXTURES, exist_ok=True)
os.makedirs(ASSETS + 'models/guardian', exist_ok=True)
# few flat colours: a palette keeps the file small
Image.fromarray(body, 'RGBA').quantize(64, method=Image.Quantize.FASTOCTREE).save(TEXTURES + 'winter_body.png', optimize=True)
Image.fromarray(np.dstack([np.full(runes.shape, 255, np.uint8)] * 3 + [runes]), 'RGBA').save(TEXTURES + 'winter_runes.png', optimize=True)
with open(ASSETS + 'models/guardian/winter.txt', 'w') as out:
    out.write('# written by tools/guardians/winter_guardian.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + p))
    for i, (bone, mat, c, s, r, rune) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, mat, ' '.join('%g' % round(n, 3) for n in numbers)))
print(len(boxes), 'boxes; texture filled to', y + row)

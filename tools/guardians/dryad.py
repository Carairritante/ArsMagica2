#!/usr/bin/env python3
"""Dryad: writes her model (boxes on bones, and where each face is on the texture) and paints her texture.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/dryad.py
y up, the ground at 0, facing +z, her left at +x. 70 units are from the sole to the top of the hair: DryadModel scales them to
the height of the creature. Everything is drawn by code, after a picture by Nicolas: nothing comes from another mod.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw

ASSETS = 'src/main/resources/assets/arsmagica2/'
RES, SIZE = 2, 512
BONES, boxes = [], []
rnd = random.Random(12)


def bone(name, parent, *p): BONES.append((name, parent, p))


def box(b, mat, c, s, r=(0, 0, 0), kind=None): boxes.append((b, mat, tuple(c), tuple(s), tuple(r), kind))


def seg(b, mat, p, q, thick, kind=None, over=.4):
    """A box from one point to another. Its y runs along it."""
    d = [j - i for i, j in zip(p, q)]
    n = math.sqrt(sum(k * k for k in d))
    w, z = thick if isinstance(thick, tuple) else (thick, thick)
    box(b, mat, [(i + j) / 2 for i, j in zip(p, q)], (w, n + over, z), (math.degrees(math.acos(d[1] / n)), math.degrees(math.atan2(d[0], d[2])), 0), kind)


def rot(r):
    a, b, c = (math.radians(v) for v in r)
    x = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return z @ y @ x


def hang(b, mat, base, around, out, pieces, thick, roll=0):
    """Pieces (length, width, sideways) hanging from a point one after another: around is where it faces, out how far it leans."""
    r = (-out, around, roll)
    m, down, whole = rot(r), 0, sum(p[0] for p in pieces)
    for n, w, side in pieces:
        c = np.array(base) + m @ np.array([side, -down - n / 2, 0])
        box(b, mat, c, (w, n + .02, thick), r, (down / whole, (down + n) / whole))
        down += n


def leaf(b, base, around, out, n, w, mat='leaf', roll=0):
    hang(b, mat, base, around, out, [(n * .16, w * .7, 0), (n * .4, w, 0), (n * .18, w * .76, 0), (n * .14, w * .48, 0), (n * .12, w * .22, 0)], .9, roll)


SIDES = ((1, 'L'), (-1, 'R'))

# ---- the trunk: a tunic, a belt, a strap and its bag
bone('hips', '-', 0, 38, 0)
bone('chest', 'hips', 0, 41, 0)
box('hips', 'cloth', (0, 35.6, 0), (10.6, 6.4, 7.4))
box('hips', 'cloth', (0, 31.6, 0), (12, 4, 8.6))
box('hips', 'belt', (0, 39.2, 0), (11.4, 2.8, 8.4))
box('hips', 'gold', (0, 39.2, 4.4), (4, 4, .9), (0, 0, 0), 'buckle')
box('chest', 'cloth', (0, 43.4, 0), (9.6, 6, 6.8))
box('chest', 'cloth', (0, 49.8, 0), (12, 8, 7.8), (0, 0, 0), 'tunic')
box('chest', 'cloth', (0, 54, -1.4), (9.6, 1.2, 4.4))
box('chest', 'skin', (0, 55.4, .2), (4.4, 5, 4.4))
for s, n in SIDES:
    box('chest', 'trim', (4.4 * s, 48.6, 4), (1, 9.4, .5), (0, 0, 5 * s))
    box('chest', 'cloth', (4.0 * s, 53.9, 1.2), (2.4, 1.4, 5.4), (0, 0, -16 * s))
for z in (4.35, -4.25):
    seg('chest', 'strap', (6.2, 54, z * .86), (1.4, 46.4, z), (2, .7))
    seg('chest', 'strap', (1.4, 46.4, z), (-5.6, 40.4, z), (2, .7))
box('chest', 'strap', (5.9, 54.6, 0), (2.2, .8, 7.6), (0, 0, -20))
box('chest', 'gold', (1.3, 46.4, 4.8), (3.2, 3.2, .7), (0, 0, -42), 'buckle')
bone('bag', 'hips', -6.4, 39, 2.6)
box('bag', 'strap', (-6.7, 37.8, 3.2), (1.8, 5, 1), (0, -30, 0))
R = (0, -32, 0)
box('bag', 'belt', (-7.6, 32.6, 4.2), (7.4, 7, 3.6), R)
box('bag', 'strap', (-7.75, 34.2, 4.4), (8, 4.6, 4.2), R, 'sprout')

# ---- leaves over the shoulders, on the chest so that the arms move under them
for s, n in SIDES:
    bone('pad' + n, 'chest', 6 * s, 54, 0)
    for row, (y, x, out, size, w, turns) in enumerate(((51.6, 8.4, 40, 6.6, 4.4, (-72, -25, 25, 72)), (53.2, 7.6, 52, 6.6, 4.4, (-50, 0, 50)), (54.8, 6.0, 64, 6.4, 4.4, (-62, -21, 21, 62)))):
        for t in turns:
            a = 90 * s + t * s
            leaf('pad' + n, (x * s - 2.2 * s + 2.4 * math.sin(math.radians(a)), y, 3.6 * math.cos(math.radians(a))), a, out, size, w, 'leaf' if row == 1 else 'lime')

# ---- the skirt: panels with a hem, and leaves lying on the hips
def panel(name, around, n, w, out, sewn=True, side=0):
    sx, cz = math.sin(math.radians(around)), math.cos(math.radians(around))
    bone(name, 'hips', 5 * sx, 38, 3.6 * cz)
    base = np.array((5.2 * sx, 38.4, 3.7 * cz))
    m, r = rot((-out, around, 0)), (-out, around, 0)
    put = lambda mat, x, top, w, h, thick, kind=None: box(name, mat, base + m @ np.array([x, -top - h / 2, 0]), (w, h, thick), r, kind)
    if not sewn:
        put('panel', 0, 0, w * .8, n * .5, .8, (0, .5))
        put('panel', 0, n * .5, w, n * .5, .8, (.5, .9))
        put('cream', 0, n, w, 1.1, .9)
        put('cream', 0, n + 1, w * .5, 1, .9)
        return
    # the hem comes down in steps to its outer corner, with a cream edge below and along the inner side
    put('panel', 0, 0, w * .72, n * .36, .8, (0, .3))
    put('panel', 0, n * .36, w, n * .64, .8, (.3, 1))
    put('cream', -side * w * .46, n * .4, .9, n * .6 + 1, .95)
    for i in range(4):
        x, drop = side * w * (-.375 + .25 * i), 1.35 * i
        if drop: put('panel', x, n, w * .25, drop, .8, (.6, .9))
        put('cream', x, n + drop, w * .25 + .02, 1.2, .9)


panel('front', 0, 11, 5.2, 9, False)
for s, n in SIDES:
    panel('front' + n, 36 * s, 15, 7.4, 20, True, s)
    panel('side' + n, 90 * s, 15.5, 7.4, 24, True, -s)
    panel('back' + n, 143 * s, 15, 7.4, 20, True, -s)
    for row, (y, r, out, turns) in enumerate(((27.8, 9.6, 30, (-20, 20)), (32.4, 7.6, 36, (-30, 0, 30)), (37.2, 5.6, 42, (-36, 0, 36)))):
        for t in turns:
            a = (90 + t) * s
            leaf('side' + n, (r * math.sin(math.radians(a)), y, r * .8 * math.cos(math.radians(a))), a, out, 7.2, 4.6, 'lime' if row == 1 else 'leaf')
panel('back', 180, 15, 6.4, 17, False)
for s in (1, -1): seg('front', 'trim', (1.9 * s, 38, 5), (2.5 * s, 28.4, 6.4), (1, .5))

# ---- arms
for s, n in SIDES:
    bone('arm' + n, 'chest', 7.6 * s, 52, 0)
    bone('fore' + n, 'arm' + n, 8.6 * s, 43.4, 0)
    bone('hand' + n, 'fore' + n, 8.6 * s, 33.6, 0)
    box('arm' + n, 'cloth', (8.4 * s, 50.4, 0), (5, 6, 5.4))
    box('arm' + n, 'linen', (8.6 * s, 46, 0), (4.2, 6.4, 4.2))
    box('arm' + n, 'strap', (8.6 * s, 44, 0), (4.7, 1.2, 4.7))
    box('fore' + n, 'linen', (8.6 * s, 40.2, 0), (4.6, 6.6, 4.6), (0, 0, 0), 'vines')
    box('fore' + n, 'strap', (8.6 * s, 36.9, 0), (5.4, 1.6, 5.4))
    box('fore' + n, 'belt', (8.6 * s, 34.8, 0), (5.8, 2.8, 5.8))
    box('hand' + n, 'skin', (8.6 * s, 31.4, -.1), (4, 4.8, 3))
    box('hand' + n, 'skin', (6.3 * s, 32.0, .5), (1.2, 2.6, 1.6), (0, 0, -14 * s))

# ---- legs and boots
for s, n in SIDES:
    bone('leg' + n, 'hips', 4.3 * s, 33, 0)
    bone('shin' + n, 'leg' + n, 4.3 * s, 17.4, 0)
    box('leg' + n, 'linen', (4.3 * s, 24.6, 0), (5.0, 16.6, 5.2), (0, 0, 0), 'vines')
    box('shin' + n, 'linen', (4.3 * s, 15.8, 0), (4.8, 4, 5.0))
    box('shin' + n, 'belt', (4.3 * s, 9.4, -.2), (5.2, 10, 5.4))
    box('shin' + n, 'belt', (4.3 * s, 15.1, 0), (5.7, 1.8, 6.1))
    box('shin' + n, 'strap', (4.3 * s, 13.2, 0), (6.2, 2.2, 6.6))
    box('shin' + n, 'strap', (4.3 * s, 5.2, .1), (5.8, 1.6, 6.4))
    box('shin' + n, 'strap', (4.3 * s, 7.0, 2.9), (2, 3.6, 1), (0, 0, 18 * s))
    box('shin' + n, 'belt', (4.3 * s, 2.6, 1), (5.7, 3.8, 8))
    box('shin' + n, 'strap', (4.3 * s, 2.0, 4.9), (5.2, 2.4, 1.6))
    box('shin' + n, 'sole', (4.3 * s, .5, 1.1), (6.1, 1, 9.2))

# ---- the head
bone('head', 'chest', 0, 56, 0)
box('head', 'skin', (0, 62.3, 0), (11.4, 10.6, 11), (0, 0, 0), 'face')
box('head', 'skin', (0, 56.6, -.2), (10.4, 1.2, 10.2), (0, 0, 0), 'jaw')
bone('lids', 'head', 0, 60.4, 5.6)


def chain(points, widths, z, thick=1.7, mat='hair', b='head'):
    """A strand that lies on the brow: from one point to the next, each piece a little over the last."""
    for i, ((x0, y0), (x1, y1)) in enumerate(zip(points, points[1:])):
        n, a = math.hypot(x1 - x0, y1 - y0), math.degrees(math.atan2(x1 - x0, y0 - y1))
        box(b, mat, ((x0 + x1) / 2, (y0 + y1) / 2, z + .1 * i), (widths[i], n + 1.1, thick), (0, 0, a), (i / len(widths), (i + 1) / len(widths)))


def lock(x, y, z, around, out, n, w, side=0, thick=1.8):
    """A lock that hangs beside or behind the head, cut square, one corner longer than the other."""
    hang('head', 'hair', (x, y, z), around, out, [(n * .38, w * .94, 0), (n * .4, w, 0), (n * .22, w * .62, w * .19 * side)], thick)


for s, n in SIDES:
    box('lids', 'skin', (3.2 * s, 61.35, 5.55), (4.1, 4.2, .2), (0, 0, 0), 'lid')
    # ears of an elf: the upper edge is level, the lower one runs up to the tip
    away = math.radians(20)
    for i in range(7):
        h, d = 4.0 - .6 * i, .5 + i * .95
        box('head', 'skin', ((5.9 + d * math.cos(away)) * s, 62.4 - h / 2 + .13 * i, -.2 - d * math.sin(away)), (1.0, h, 1.5 - .12 * i), (0, 20 * s, 0), 'ear%d' % i)
    seg('head', 'skin', (6.0 * s, 58.4, -.4), (12.6 * s, 63.0, -2.7), (1.5, 1.1))
# the top of the hair, with its edges cut off
box('head', 'hair', (0, 67.4, -.4), (13.6, 3.2, 13.4))
box('head', 'hair', (0, 69.4, -.4), (11.6, 2, 11.4))
box('head', 'hair', (0, 70.6, -.4), (7.6, 1, 7.6))
for s in (1, -1):
    box('head', 'hair', (5.6 * s, 68.9, -.4), (2.5, 2.5, 11.2), (0, 0, 45))
    box('head', 'hair', (0, 68.9, -.4 + 5.5 * s), (11.4, 2.5, 2.5), (45, 0, 0))
    box('head', 'hair', (3.8 * s, 70.3, -.4), (1.5, 1.5, 7.4), (0, 0, 45))
box('head', 'hair', (0, 62.6, -5.6), (13, 11, 3.4))
# the fringe, parted on her left: three sheets swept across the brow, the upper over the lower
chain([(3.4, 70.4), (2.0, 68.2), (-.6, 65.9), (-3.8, 64.3), (-6.8, 63.0)], (2.8, 3.2, 3.3, 3.1), 5.9)
chain([(2.4, 70.6), (-.6, 68.9), (-3.6, 66.9), (-6.8, 64.5)], (3.2, 3.8, 4.0), 6.5)
chain([(.2, 70.9), (-3.2, 69.7), (-6.4, 67.4)], (3.0, 3.6), 7.0)
chain([(3.6, 70.4), (5.6, 68.6), (6.7, 65.6), (6.9, 61.0)], (2.7, 2.4, 1.9), 6.0)
hang('head', 'hair', (6.9, 62.6, 5.6), 0, 0, [(4, 2.2, 0), (3.6, 2.0, .1), (1.6, 1.3, .4)], 2)
hang('head', 'hair', (-6.7, 65, 5.8), 0, 0, [(4, 3.0, 0), (4.4, 3.4, 0), (2.8, 2.2, -.6)], 2.2)
for s, n in SIDES:
    # beside the face, over the ear and behind it, down to the shoulders
    for z, k, y, out, w, side in ((3.4, 9.6, 68.0, 4, 4.0, 1), (.2, 6.2, 68.4, 5, 4.0, -1), (-3.4, 11.4, 68.2, 6, 4.2, 1), (-5.6, 14.4, 67.6, 8, 3.8, -1)): lock(6.4 * s, y, z, 90 * s, out, k, w, side)
    lock(6.2 * s, 60.2, 3.2, 90 * s, 3, 6.4, 3.4, -1)
    lock(5.8 * s, 59.4, -.4, 90 * s, 5, 5.0, 3.6, 1, 1.4)
    for x, k, y in ((5.0, 14.6, 67.8), (1.9, 12.6, 68.6)): lock(x * s, y, -6.6, 180, 7, k, 4.1, s)
    lock(3.9 * s, 68.8, -7.0, 180, 9, 6.6, 4.0, s)
lock(0, 69.2, -7.0, 180, 10, 7.4, 4.2, 1)
# a braid down her back, with a tie of gold at the belt
bone('braid1', 'head', 0, 58, -7.4)
bone('braid2', 'braid1', 0, 49.6, -8.6)
bone('braid3', 'braid2', 0, 41.2, -8.2)
box('braid1', 'hair', (0, 53.4, -8.0), (3.4, 9, 1.8), (0, 0, 0), 'inner')
box('braid2', 'hair', (0, 45, -8.1), (2.8, 9.6, 1.8), (0, 0, 0), 'inner')
for i in range(5):
    y, w = 56.6 - i * 3.4, 5.6 - .34 * i
    for s in (1, -1): box('braid1' if i < 3 else 'braid2', 'hair', (1.35 * s * w / 5, y - (1.1 if s > 0 else 0), -8.9 - .12 * s), (w * .72, 3.8, 2.8 - .16 * i), (0, 0, 36 * s), 'strand')
box('braid3', 'gold', (0, 38.9, -8.4), (3.6, 2.2, 3))
for y, w, k in ((36.4, 4, 3.4), (33.4, 5, 3.8), (30.3, 3.9, 3), (28.0, 2.1, 2)): box('braid3', 'hair', (0, y, -8.4), (w, k, w * .7), (0, 0, 0), 'tail')
# two locks that fall on her chest
for x, y, n, w in ((-5.0, 56.5, 9.5, 2.6), (5.4, 56, 5, 2.2)): hang('chest', 'hair', (x, y, 4.4), 0, 2, [(n * .5, w, 0), (n * .34, w * .9, .1), (n * .16, w * .55, .3)], 1.4)

# a crown of leaves strung on a vine, one flower, and two antlers that bud
ring = [(x, 7.9) for x in (-2.2, 1.4, 5.0)] + [(7.7, z) for z in (4.6, .8, -3.2)] + [(x, -9.0) for x in (5.4, 1.8, -1.8, -5.4)] + [(-7.7, z) for z in (-3.2, .8, 4.6)]
rise = lambda x, z: 68.9 + .3 * x if z > 7 else 65.6 if z < -8 else 67.6 + .13 * z if x < 0 else 68.0 + .22 * z
for i, (x, z) in enumerate(ring):
    a = 0 if z > 7 else 180 if z < -8 else 90 if x > 0 else -90
    box('head', 'bud' if i % 2 else 'lime', (x, rise(x, z), z), (2.5, 2.4, 1.5), (0, a, (9, -7, 12)[i % 3]), 'gem')
    x2, z2 = ring[(i + 1) % len(ring)] if i < len(ring) - 1 else (-5, 7.6)
    if (z > 7) == (z2 > 7) and (z < -8) == (z2 < -8): seg('head', 'vine', (x, rise(x, z), z * .98), (x2, rise(x2, z2), z2 * .98), .9)
seg('head', 'vine', (-5.4, 67.2, 7.8), (-2.2, rise(-2.2, 7.9), 7.8), .9)
FX, FY, FZ = -5.7, 66.9, 8.7
bone('flower', 'head', FX, FY, FZ)
for i in range(5):
    a = math.radians(i * 72 + 78)
    box('flower', 'petal', (FX + 1.9 * math.cos(a), FY + 1.9 * math.sin(a), FZ), (2.3, 1.9, .8), (0, 0, i * 72 + 78))
box('flower', 'gold', (FX, FY, FZ + .5), (1.7, 1.7, .9), (0, 0, 12))
for s, n in SIDES:
    seg('head', 'bark', (4.6 * s, 68.8, .2), (6.6 * s, 72, 0), 2.3)
    for c, size, tilt in (((7.0 * s, 73.6, 0), (2, 4, 2), -5), ((8.0 * s, 76.6, 0), (1.7, 3.6, 1.8), -8), ((9.2 * s, 74.0, 0), (3, 1.6, 1.7), 4), ((5.5 * s, 75.2, .1), (2.2, 1.6, 1.7), 6), ((4.9 * s, 76.4, .1), (1.5, 2.2, 1.6), 0)):
        box('head', 'bark', c, size, (0, 0, tilt * s))
    for c, size in (((8.3 * s, 79.2, 0), 2.1), ((11.6 * s, 74.9, .1), 2.2), ((4.8 * s, 78.4, .1), 2.2)): box('head', 'bud', c, (size, size, 1.9), (0, 12 * s, -8 * s), 'gem')

# ---- what floats over her hand: a seed that sprouts. It stands at 0 and is put where the hand is
bone('sprout', '-', 0, 0, 0)
box('sprout', 'seed', (0, 1.6, 0), (2.4, 2.6, 2.4), (0, 45, 0), 'gem')
box('sprout', 'seed', (0, -.1, 0), (1.2, 1.2, 1.2), (0, 45, 0))
box('sprout', 'bud', (0, 4, 0), (.7, 3.2, .7), (0, 0, 0), (.4, .8))
for s in (1, -1):
    for x, y, n, w, a in ((1.3, 5.9, 2.2, 1.6, 30), (3.1, 7.2, 2.6, 2.8, 36), (4.9, 8.6, 2.0, 2.2, 38), (6.0, 9.6, 1.1, 1.1, 40)): box('sprout', 'bud', (x * s, y, 0), (n, w, 1), (-20, 0, a * s), 'half')

PALETTE = {
    'cloth': [(13, 40, 27), (17, 50, 32), (21, 60, 37), (26, 71, 42), (33, 84, 48)],
    'panel': [(15, 46, 29), (19, 58, 34), (25, 72, 39), (32, 86, 45), (42, 101, 51)],
    'hair': [(12, 42, 33), (19, 58, 41), (27, 75, 49), (39, 96, 57), (58, 122, 69)],
    'leaf': [(24, 66, 24), (38, 90, 28), (58, 116, 32), (84, 144, 38), (118, 174, 48)],
    'lime': [(44, 92, 26), (70, 124, 32), (102, 156, 38), (136, 184, 46), (172, 210, 62)],
    'bud': [(88, 144, 30), (122, 176, 38), (156, 204, 46), (190, 226, 62), (216, 242, 92)],
    'vine': [(28, 62, 26), (36, 76, 30), (46, 92, 34), (58, 108, 38), (74, 126, 46)],
    'trim': [(70, 118, 34), (88, 140, 38), (108, 162, 44), (130, 182, 52), (154, 202, 66)],
    'cream': [(176, 160, 112), (196, 180, 132), (212, 198, 150), (224, 212, 168), (236, 226, 186)],
    'linen': [(196, 172, 128), (208, 186, 142), (220, 200, 157), (230, 212, 172), (240, 224, 188)],
    'skin': [(214, 138, 92), (232, 160, 110), (246, 180, 128), (252, 194, 144), (255, 206, 160)],
    'belt': [(44, 26, 17), (56, 33, 21), (68, 41, 26), (82, 50, 31), (98, 61, 38)],
    'strap': [(80, 46, 26), (96, 56, 31), (112, 67, 37), (130, 80, 45), (150, 95, 55)],
    'sole': [(28, 17, 12), (34, 21, 15), (40, 25, 18), (47, 30, 21), (54, 35, 25)],
    'bark': [(74, 44, 25), (90, 54, 31), (106, 66, 38), (124, 79, 47), (144, 95, 58)],
    'gold': [(150, 100, 20), (186, 130, 28), (216, 162, 40), (240, 192, 62), (255, 220, 104)],
    'petal': [(206, 202, 190), (222, 220, 210), (236, 235, 228), (246, 246, 242), (255, 255, 255)],
    'seed': [(226, 140, 24), (240, 164, 36), (250, 188, 54), (255, 210, 84), (255, 234, 140)]}
npr = np.random.default_rng(5)


def stamp(img, rows, x, y, colours):
    for j, row in enumerate(rows):
        for i, c in enumerate(row):
            if c in colours and 0 <= y + j < img.shape[0] and 0 <= x + i < img.shape[1]: img[y + j, x + i] = colours[c]


SPROUT = ['GG.....GG', 'GGG...GGG', '.GGG.GGG.', '..GGGGG..', '....G....', '....G....', '....G....']
TWIG = ['....L....', '....L....', '..L.L.L..', '..LLL.L..', '....LLL..', 'L...L....', 'LL..L..L.', '.LLLL.LL.', '....LLL..', '.L..L....', '.LLLL....', '....L....', '....L....']


FINE = 8      # texels per unit of the front of the face: its lines are thinner than the tiles of the rest


def face(w, h):
    """The front of the face, drawn four times as large. Units: x from the middle, y from the lower edge of the box."""
    k = 4
    im = Image.new('RGB', (w * k, h * k))
    d = ImageDraw.Draw(im)
    for y in range(h * k):
        t = y / (h * k)
        d.line([0, y, w * k, y], fill=tuple(int(a + (b - a) * t) for a, b in zip((255, 194, 138), (252, 184, 126))))
    X, Y = lambda x: (x * FINE + w / 2) * k, lambda y: (h - y * FINE) * k
    def rect(x0, y0, x1, y1, c): d.rectangle([min(X(x0), X(x1)), Y(y1), max(X(x0), X(x1)) - 1, Y(y0) - 1], fill=c)
    def poly(points, c): d.polygon([(X(x), Y(y)) for x, y in points], fill=c)
    # the hair throws a shadow on the brow
    poly([(-5.7, 6.0), (-1.6, 7.4), (1.8, 10.6), (-5.7, 10.6)], (222, 148, 100))
    for s in (1, -1):
        rect(1.55 * s, 2.55, 3.5 * s, 5.3, (17, 84, 96))
        rect(1.55 * s, 2.55, 3.5 * s, 3.85, (38, 164, 158))
        rect(1.75 * s, 2.55, 3.3 * s, 3.1, (70, 198, 186))
        rect(3.5 * s, 2.55, 4.75 * s, 5.3, (246, 238, 230))
        rect(3.5 * s, 4.5, 4.75 * s, 5.3, (222, 208, 200))
        rect(1.45 * s, 2.55, 1.65 * s, 5.0, (16, 50, 58))
        rect(2.2 * s, 3.65, 2.95 * s, 5.3, (12, 24, 30))
        poly([(2.2 * s, 3.66), (2.4 * s, 3.4), (2.75 * s, 3.4), (2.95 * s, 3.66)], (12, 24, 30))
        # the lashes: thick, arched, and down the outer corner
        poly([(1.35 * s, 4.95), (1.35 * s, 5.45), (2.1 * s, 6.0), (4.2 * s, 6.1), (5.2 * s, 5.5), (5.2 * s, 3.5), (4.75 * s, 3.9), (4.75 * s, 5.0), (4.2 * s, 5.35), (2.1 * s, 5.3)], (34, 25, 23))
        poly([(1.35 * s, 7.1), (1.35 * s, 8.3), (4.9 * s, 8.25), (5.1 * s, 7.0), (4.7 * s, 7.15)], (42, 31, 26))
        # light in the eye, from the same side in both
        for x, y, q in ((2.52 * s - .62, 4.6, .52), (2.52 * s + .62, 4.75, .34)): rect(x - q / 2, y - q / 2, x + q / 2, y + q / 2, (236, 252, 250))
        for x, y, q in ((3.0, 1.55, .62), (3.9, 1.95, .5), (4.5, 1.35, .42), (2.2, 1.75, .34)): rect(x * s - q / 2, y - q / 2, x * s + q / 2, y + q / 2, (232, 152, 104))
    poly([(-.1, 2.35), (.55, 2.2), (.6, 1.95), (.4, 1.85)], (226, 150, 104))
    # a small smile, open by a hair
    poly([(-1.55, 1.25), (-1.0, .98), (1.0, .98), (1.55, 1.25), (1.0, .42), (.4, .25), (-.4, .25), (-1.0, .42)], (212, 104, 82))
    d.line([(X(x), Y(y)) for x, y in ((-1.6, 1.3), (-1.0, .99), (0, .88), (1.0, .99), (1.6, 1.3))], fill=(112, 52, 42), width=k + 1)
    return np.asarray(im.resize((w, h), Image.BOX)).astype(np.float32)


def paint(mat, w, h, f, kind, tone=0):
    """Small tiles of one colour each, a little lighter on their upper edge, as in the picture."""
    if kind == 'face' and f == 3: return np.clip(face(w, h), 0, 255).astype(np.uint8)
    cw, ch = (w + 1) // 2, (h + 1) // 2
    along = (np.arange(ch) + .5) / ch
    v = npr.normal(2.0, .55, (ch, cw)) + (.5 - along[:, None]) * .7
    if mat in ('leaf', 'lime', 'bud') and isinstance(kind, tuple):
        # folded along the middle: one half in the light, darker where the next leaf lies on it
        a, b = kind
        v = np.repeat((-.1 + 3.5 * (a + (b - a) * along[:, None]) ** 1.15), cw, 1) + tone * .35
        v = v + np.where(np.arange(cw) < cw / 2, .55, -.45)[None, :]
    elif mat == 'panel':
        a, b = kind if isinstance(kind, tuple) else (0, 1)
        v = npr.normal(0, .16, (ch, cw)) + 2.4 - 1.1 * (a + (b - a) * along[:, None])
    elif mat == 'hair':
        # one clean tone to a piece, like cut paper
        v = npr.normal(0, .16, (ch, cw)) + (1.5 if f in (0, 2, 4, 5) else 1.9) + tone + (.5 - along[:, None]) * (1.1 if kind not in ('strand', 'tail') else 2.4) + (.9 if kind == 'tail' else .5 if kind == 'strand' else -1.6 if kind == 'inner' else 0)
    elif mat == 'skin':
        v = np.full((ch, cw), 2.5) + (.5 - along[:, None]) * .5
    elif mat in ('gold', 'petal', 'seed'):
        v = npr.normal(2.6, .22, (ch, cw)) + (.5 - along[:, None]) * 1.1
    if f == 1: v = v + .4
    if f == 0: v = v - .8
    v = np.repeat(np.repeat(v, 2, 0), 2, 1)[:h, :w]
    shades = np.array(PALETTE[mat], np.float32)
    c = np.clip(v, 0, 4)
    lo = np.floor(c).astype(int)
    img = shades[lo] + (shades[np.minimum(lo + 1, 4)] - shades[lo]) * np.round((c - lo) * 3)[..., None] / 3
    if mat not in ('skin', 'hair'):
        y, x = np.mgrid[0:h, 0:w]
        if mat not in ('leaf', 'lime', 'bud'): img = img * (1 + .05 * (y % 2 == 0) - .05 * ((x % 2 == 1) & (y % 2 == 1)))[..., None]
    cx = w // 2
    if kind in ('face', 'jaw') and f == 0: img *= .82
    if kind == 'jaw' and f == 3: img[:] = (222, 148, 100)
    if kind == 'lid' and f == 3:
        img[-3:-1, :] = (34, 25, 23)
    if isinstance(kind, str) and kind.startswith('ear') and f == 3 and kind < 'ear5': img[2:-2] = (222, 144, 98)
    if kind == 'strand' and f in (2, 3):
        img[-1:] *= .62
        img[:, :1] *= .8
        img[:, -1:] *= .8
    if kind == 'half':
        img = np.array(PALETTE['bud'][3], np.float32) * np.where(np.arange(h) < h / 2, 1.08, .84)[:, None, None] * np.ones((h, w, 1))
    if kind == 'gem':
        # cut like a stone: four sides, the light on the upper two
        y, x = np.mgrid[0:h, 0:w]
        a, b = (x + .5) / w, (y + .5) / h
        k = np.where(b < np.minimum(a, 1 - a), 1.12, np.where(b > np.maximum(a, 1 - a), .8, np.where(a < b, 1.0, .9)))
        img = np.array(PALETTE[mat][3], np.float32) * k[..., None]
    if kind == 'tunic' and f == 3:
        stamp(img, SPROUT, cx - 8, 3, {'G': (238, 192, 56)})
        img[:3, cx - 3:cx + 3] = PALETTE['skin'][3]
        img[3, cx - 2:cx + 2] = PALETTE['skin'][2]
    if kind == 'sprout' and f == 3: stamp(img, SPROUT, cx - 4, 1, {'G': (190, 200, 48)})
    if kind == 'buckle' and f == 3:
        img[2:-2, 2:-2] = PALETTE['belt'][1]
        img[2:-2, cx - 1:cx + 1] = PALETTE['belt'][3]
    if kind == 'vines' and f > 1:
        x, y = npr.integers(1, max(2, cw - 1)), npr.integers(0, 3)
        while y < ch:
            shade = PALETTE['lime'][int(npr.integers(0, 3))]
            img[y * 2:y * 2 + 2, max(0, x) * 2:x * 2 + 2] = shade
            if npr.random() < .55: img[y * 2:y * 2 + 2, min(cw - 1, x + 1) * 2:min(cw - 1, x + 1) * 2 + 2] = PALETTE['leaf'][3]
            if npr.random() < .7: x = int(np.clip(x + npr.choice((-1, 1)), 0, cw - 1))
            y += 1 if npr.random() < .8 else 3
    if mat == 'panel' and f in (2, 3) and isinstance(kind, tuple) and kind[1] > .95: stamp(img, TWIG[:h], cx - 4, max(0, (h - 13) // 2), {'L': (134, 184, 46)})
    return np.clip(img, 0, 255).astype(np.uint8)


# shelves: tallest first
faces = []
for i, (b, mat, c, s, r, kind) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
        k = FINE if kind == 'face' and f == 3 else 6 if kind == 'gem' and f > 1 else RES
        faces.append((max(1, round(h * k)), max(1, round(w * k)), i, f))
atlas = np.zeros((SIZE, SIZE, 3), np.uint8)
tones = npr.uniform(-.8, .9, len(boxes))
place, x, y, row = {}, 1, 1, 0
for h, w, i, f in sorted(faces, reverse=True):
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    colour = paint(boxes[i][1], w, h, f, boxes[i][5], tones[i])
    # a border of its own colour, so that nothing bleeds in from the next face
    atlas[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

Image.fromarray(atlas).save(ASSETS + 'textures/mobs/dryad.png', optimize=True)
with open(ASSETS + 'models/guardian/dryad.txt', 'w') as out:
    out.write('# written by tools/guardians/dryad.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (b, mat, c, s, r, kind) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (b, 'core' if b == 'sprout' else 'stone', ' '.join('%g' % round(float(n), 3) for n in numbers)))
print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

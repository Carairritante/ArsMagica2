#!/usr/bin/env python3
"""Dryad: writes her model (boxes on bones, and where each face is on the texture) and paints her texture.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/dryad.py
y up, the ground at 0, facing +z, her left at +x. 70 units are from the sole to the top of the hair: DryadModel scales them to
the height of the creature. Everything is drawn by code, after a picture by Nicolas: nothing comes from another mod.
"""
import math, os, random
import numpy as np
from PIL import Image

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
    hang(b, mat, base, around, out, [(n * .2, w * .72, 0), (n * .36, w, 0), (n * .24, w * .7, 0), (n * .2, w * .36, 0)], .8, roll)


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
    seg('chest', 'strap', (6.2, 54, z * .86), (.6, 47.2, z), (2, .7))
    seg('chest', 'strap', (.6, 47.2, z), (-5.6, 40.4, z), (2, .7))
box('chest', 'strap', (5.9, 54.6, 0), (2.2, .8, 7.6), (0, 0, -20))
box('chest', 'gold', (-.3, 46.3, 4.8), (3.2, 3.2, .7), (0, 0, -42), 'buckle')
bone('bag', 'hips', -6.4, 39, 2.6)
box('bag', 'strap', (-6.7, 37.8, 3.2), (1.8, 5, 1), (0, -30, 0))
R = (0, -32, 0)
box('bag', 'belt', (-7.6, 32.6, 4.2), (7.4, 7, 3.6), R)
box('bag', 'strap', (-7.75, 34.2, 4.4), (8, 4.6, 4.2), R, 'sprout')

# ---- leaves over the shoulders, on the chest so that the arms move under them
for s, n in SIDES:
    bone('pad' + n, 'chest', 6 * s, 54, 0)
    for row, (y, x, out, size, w, turns) in enumerate(((52.0, 8.6, 27, 7.6, 3.6, (-68, -34, 0, 34, 68)), (53.4, 7.6, 40, 7.0, 3.6, (-52, -17, 17, 52)), (54.8, 5.8, 56, 6.2, 3.4, (-40, 0, 40)))):
        for t in turns:
            a = 90 * s + t * s
            leaf('pad' + n, (x * s - 1.6 * s + 1.9 * math.sin(math.radians(a)), y, 3.4 * math.cos(math.radians(a))), a, out, size, w, 'leaf' if (row + turns.index(t)) % 2 else 'lime')

# ---- the skirt: panels with a hem, and leaves lying on the hips
def panel(name, around, n, w, out, sewn=True, side=0):
    sx, cz = math.sin(math.radians(around)), math.cos(math.radians(around))
    bone(name, 'hips', 5 * sx, 38, 3.6 * cz)
    base = (5.2 * sx, 38.4, 3.7 * cz)
    k = side
    hang(name, 'panel' if sewn else 'cloth', base, around, out, [(n * .34, w * .66, 0), (n * .3, w * .84, 0), (n * .36, w, 0)], .8)
    # the hem falls to a point on one side
    m = rot((-out, around, 0))
    for i, (d, ww, off) in enumerate(((1.4, .72, .14), (1.4, .44, .28), (1.2, .2, .4)) if k else ((1.2, .6, 0), (1.0, .28, 0))):
        down = n + sum((1.4, 1.4, 1.2)[:i]) if k else n + 1.2 * i
        box(name, 'cream', np.array(base) + m @ np.array([off * w * k, -down - d / 2, 0]), (w * ww, d, .8), (-out, around, 0))
        if i == 0: box(name, 'cream', np.array(base) + m @ np.array([0, -n + .5, .06]), (w + .1, 1.1, .9), (-out, around, 0))


panel('front', 0, 11, 5.6, 9, False)
for s, n in SIDES:
    panel('front' + n, 38 * s, 17, 7.6, 21, True, s)
    panel('side' + n, 88 * s, 17, 7.6, 24, True, s)
    panel('back' + n, 141 * s, 17, 7.6, 21, True, -s)
    for row, (y, r, out, turns) in enumerate(((27.6, 9.4, 26, (-36, -4, 28)), (32.4, 7.3, 30, (-46, -16, 14, 44)), (37.4, 5.4, 36, (-32, 0, 32)))):
        for t in turns:
            a = (90 + t) * s
            leaf('side' + n, (r * math.sin(math.radians(a)), y, r * .8 * math.cos(math.radians(a))), a, out, 7.4, 4, 'leaf' if (row + turns.index(t)) % 2 else 'lime')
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
    box('hand' + n, 'skin', (8.6 * s, 31.8, 0), (3.6, 4, 4.2))
    box('hand' + n, 'skin', (7.0 * s, 32.4, 1.9), (1.3, 2.8, 1.3), (-14, 0, 0))

# ---- legs and boots
for s, n in SIDES:
    bone('leg' + n, 'hips', 3.9 * s, 33, 0)
    bone('shin' + n, 'leg' + n, 3.9 * s, 17.4, 0)
    box('leg' + n, 'linen', (3.9 * s, 24.6, 0), (5.6, 16.6, 5.8), (0, 0, 0), 'vines')
    box('shin' + n, 'linen', (3.9 * s, 15.8, 0), (5.3, 4, 5.5))
    box('shin' + n, 'belt', (3.9 * s, 9.4, -.2), (5.8, 10, 6.2))
    box('shin' + n, 'belt', (3.9 * s, 15.1, 0), (6.4, 1.8, 6.8))
    box('shin' + n, 'strap', (3.9 * s, 13.2, 0), (7, 2.2, 7.4))
    box('shin' + n, 'strap', (3.9 * s, 5.2, .2), (6.6, 1.6, 7.2))
    box('shin' + n, 'strap', (3.9 * s, 7.0, 3.4), (2.2, 3.6, 1), (0, 0, 18 * s))
    box('shin' + n, 'belt', (3.9 * s, 2.6, 1), (6.8, 3.8, 9))
    box('shin' + n, 'strap', (3.9 * s, 2.2, 5.4), (6.2, 2.8, 1.6))
    box('shin' + n, 'sole', (3.9 * s, .5, 1.2), (7.3, 1, 10.2))

# ---- the head
bone('head', 'chest', 0, 56, 0)
box('head', 'skin', (0, 61.9, 0), (11.4, 11.4, 11), (0, 0, 0), 'face')
bone('lids', 'head', 0, 60.4, 5.6)
for s, n in SIDES:
    box('lids', 'skin', (2.95 * s, 60.6, 5.62), (3.1, 3.4, .3), (0, 0, 0), 'lid')
    # ears of an elf
    for i, (x, w, h) in enumerate(((6.8, 2.4, 3.8), (8.6, 2, 2.8), (10.2, 1.7, 1.8), (11.5, 1.2, .9))): box('head', 'skin', (x * s, 60.7 + .5 * i, -.4 - .7 * i), (w, h, 1.4 - .15 * i), (0, 22 * s, 10 * s), 'ear')
box('head', 'hair', (0, 68, -.4), (13.4, 3.4, 13))
box('head', 'hair', (0, 69.9, -.6), (10.6, 1.4, 10.4))
box('head', 'hair', (0, 62.6, -5.6), (13, 11, 3.4))


def lock(x, y, z, around, out, n, w, roll=0, b='head'):
    hang(b, 'hair', (x, y, z), around, out, [(n * .3, w * .92, 0), (n * .42, w, 0), (n * .28, w * .6, 0)], 1.5, roll)


# the fringe, parted on her left and swept across the brow
for x, y, n, w, roll, z in ((4.4, 69, 5.0, 3.2, 24, 6.2), (2.2, 69.4, 6.2, 3.6, -26, 6.5), (.2, 69.2, 7.0, 3.6, -30, 6.9), (-1.9, 68.8, 7.8, 3.6, -28, 7.2), (-3.9, 68, 9, 3.4, -18, 7.0), (-5.6, 66.8, 11.4, 3, -5, 6.6), (6.1, 67.6, 9, 2.6, 8, 6.3)): lock(x, y, z, 0, -2, n, w, roll)
for s, n in SIDES:
    # beside the face, down to the shoulders
    for z, k, y, out in ((5.2, 15.5 if s < 0 else 13.5, 68, 3), (2.6, 9.4, 68.6, 6), (-2.8, 14.5, 68.4, 7), (-5.4, 15, 68, 9)): lock(6.6 * s, y, z, 90 * s, out, k, 3.3, 0)
    lock(6.4 * s, 57.4, 3.9, 90 * s, 2, 5, 2.4)
    lock(6.7 * s, 68.6, 0, 90 * s, 5, 6.4, 3.2)
    for x, k, y in ((5.6, 14.6, 68), (3.4, 13.4, 68.6), (1.2, 11.4, 69)): lock(x * s, y, -6.8, 180, 7, k, 3.2, -10 * s)
# a braid down her back, with a tie of gold at the belt
bone('braid1', 'head', 0, 58, -7.4)
bone('braid2', 'braid1', 0, 49.6, -8.6)
bone('braid3', 'braid2', 0, 41.2, -8.2)
for i in range(7):
    y, w = 57 - i * 2.75, 5.0 - .3 * i
    b = 'braid1' if i < 3 else 'braid2'
    for s in (1, -1): box(b, 'hair', (1.5 * s * w / 5, y - (.7 if s > 0 else 0), -8.7 - .1 * s), (w * .8, 3.6, 2.9 - .16 * i), (0, 0, 38 * s), 'strand')
box('braid3', 'gold', (0, 38.9, -8.4), (3.2, 2, 2.9))
for y, w, k in ((36.4, 3.4, 3.4), (33.6, 4.2, 3.6), (30.6, 3.2, 3), (28.4, 1.7, 1.8)): box('braid3', 'hair', (0, y, -8.4), (w, k, w * .74), (0, 0, 0), 'strand')

# a crown of leaves, one flower and two antlers that bud
ring = [(x, 7.7) for x in (-3.4, -.6, 2.2, 5)] + [(7.6, z) for z in (5.4, 2.4, -.6, -3.6, -6.4)] + [(x, -8.1) for x in (5, 2, -1, -4)] + [(-7.6, z) for z in (-6.4, -3.6, -.6, 2.4)]
for i, (x, z) in enumerate(ring):
    a = 0 if z > 7 else 180 if z < -7.5 else 90 if x > 0 else -90
    y = 66.6 + (.5 if i % 2 else -.3) + (.9 if a == 0 else 0) + .16 * (z if a in (90, -90) else 8 if a == 0 else -8)
    if a == 0: y += .22 * x
    box('head', 'lime' if i % 3 else 'bud', (x, y, z), (2.9, 2, 1.1), (0, a + rnd.uniform(-10, 10), 18 if i % 2 else -16), (.3, 1))
    box('head', 'vine', (x, y - .1, z * .97), (3.4, .7, .7), (0, a, 0))
FX, FY, FZ = -5.4, 66.6, 8.4
bone('flower', 'head', FX, FY, FZ)
for i in range(5):
    a = math.radians(i * 72 + 90)
    box('flower', 'petal', (FX + 1.75 * math.cos(a), FY + 1.75 * math.sin(a), FZ), (2.3, 1.9, .7), (0, 0, i * 72 + 90))
box('flower', 'gold', (FX, FY, FZ + .4), (1.7, 1.7, .8))
for s, n in SIDES:
    path = [(4.9 * s, 68.6, .4), (6.8 * s, 72.4, 0), (8.2 * s, 74.6, 0), (8.8 * s, 78, .2)]
    for i in range(3): seg('head', 'bark', path[i], path[i + 1], 1.9 - .25 * i)
    for i, tip in ((1, (10.2 * s, 73.0, .8)), (2, (11.6 * s, 76.4, -.4)), (1, (5.6 * s, 75.4, .8))): seg('head', 'bark', path[i], tip, 1.2)
    for c in ((8.9 * s, 78.8, .2), (12.1 * s, 76.9, -.4), (10.9 * s, 73.4, .9), (5.4 * s, 76.1, .9)): box('head', 'bud', c, (1.7, 1.6, 1.7), (0, 20 * s, 12 * s), (.5, 1))

# ---- what floats over her hand: a seed that sprouts. It stands at 0 and is put where the hand is
bone('sprout', '-', 0, 0, 0)
box('sprout', 'seed', (0, 1.6, 0), (2, 2.2, 2), (0, 45, 0))
box('sprout', 'seed', (0, .2, 0), (1, 1, 1), (0, 45, 0))
box('sprout', 'bud', (0, 4, 0), (.7, 3.2, .7), (0, 0, 0), (.4, .8))
for s in (1, -1):
    box('sprout', 'bud', (1.5 * s, 5.8, 0), (2.4, 1.2, 1.5), (0, 0, 28 * s), (.3, .8))
    box('sprout', 'bud', (3.2 * s, 7.0, 0), (2.4, 1.7, 1.9), (0, 0, 40 * s), (.4, 1))
    box('sprout', 'bud', (4.5 * s, 8.4, 0), (1.4, 1.2, 1.1), (0, 0, 46 * s), (.7, 1))

PALETTE = {
    'cloth': [(13, 40, 27), (17, 50, 32), (21, 60, 37), (26, 71, 42), (33, 84, 48)],
    'panel': [(15, 46, 29), (19, 58, 34), (25, 72, 39), (32, 86, 45), (42, 101, 51)],
    'hair': [(10, 40, 32), (14, 53, 40), (20, 67, 48), (28, 83, 58), (44, 110, 75)],
    'leaf': [(24, 66, 24), (38, 90, 28), (58, 116, 32), (84, 144, 38), (118, 174, 48)],
    'lime': [(44, 92, 26), (70, 124, 32), (102, 156, 38), (136, 184, 46), (172, 210, 62)],
    'bud': [(88, 144, 30), (122, 176, 38), (156, 204, 46), (190, 226, 62), (216, 242, 92)],
    'vine': [(28, 62, 26), (36, 76, 30), (46, 92, 34), (58, 108, 38), (74, 126, 46)],
    'trim': [(70, 118, 34), (88, 140, 38), (108, 162, 44), (130, 182, 52), (154, 202, 66)],
    'cream': [(176, 160, 112), (196, 180, 132), (212, 198, 150), (224, 212, 168), (236, 226, 186)],
    'linen': [(178, 160, 122), (194, 176, 138), (208, 192, 154), (220, 206, 170), (232, 220, 188)],
    'skin': [(206, 146, 104), (222, 164, 120), (234, 180, 136), (242, 192, 150), (250, 206, 166)],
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


def face(img):
    """23 by 24 texels: brows, eyes, freckles and a small smile."""
    h, w = img.shape[:2]
    P = {'D': (28, 22, 26), 'W': (250, 252, 250), 'T': (20, 128, 134), 'C': (62, 196, 190), 'K': (10, 52, 66), 'B': (62, 38, 26), 'F': (214, 142, 100), 'M': (150, 70, 58), 'N': (220, 160, 118), 'P': (244, 166, 134)}
    right = ['.BBBBB.', '.......', 'DDDDDD.', 'WTTKTD.', 'WCTKTW.', 'WCCTTW.', '.WCCW..']
    for rows, x in ((right, 3), ([r[::-1] for r in right], w - 10)): stamp(img, rows, x, 9, P)
    img[8, 3:5] = img[9, 3:5]
    for x, y in ((4, 18), (6, 17), (7, 19), (w - 5, 18), (w - 7, 17), (w - 8, 19)): img[y, x] = P['F']
    img[17, w // 2 - 1:w // 2 + 1] = P['N']
    img[20, w // 2 - 3] = img[20, w // 2 + 3] = P['M']
    img[21, w // 2 - 2:w // 2 + 3] = P['M']


def paint(mat, w, h, f, kind):
    """Small tiles of one colour each, a little lighter on their upper edge, as in the picture."""
    cw, ch = (w + 1) // 2, (h + 1) // 2
    along = (np.arange(ch) + .5) / ch
    v = npr.normal(2.0, .55, (ch, cw)) + (.5 - along[:, None]) * .7
    if mat in ('leaf', 'lime', 'bud', 'panel') and isinstance(kind, tuple):
        a, b = kind
        v = npr.normal(0, .3, (ch, cw)) + .7 + 3.1 * (a + (b - a) * along[:, None]) if mat != 'panel' else npr.normal(0, .4, (ch, cw)) + 2.6 - 1.2 * (a + (b - a) * along[:, None])
        if mat != 'panel' and f in (2, 3) and cw > 2: v[:, cw // 2] += .8
    elif mat == 'hair':
        v = npr.normal(1.7, .3, (ch, cw)) + npr.normal(0, .55, (1, cw)) + (.5 - along[:, None]) * (1.0 if kind != 'strand' else 3.0) + (.5 if kind == 'strand' else 0)
    elif mat in ('skin', 'gold', 'petal', 'seed'):
        v = npr.normal(2.6, .22, (ch, cw)) + (.5 - along[:, None]) * (1.1 if mat != 'skin' else .5)
    if f == 1: v = v + .4
    if f == 0: v = v - .8
    v = np.repeat(np.repeat(v, 2, 0), 2, 1)[:h, :w]
    shades = np.array(PALETTE[mat], np.float32)
    c = np.clip(v, 0, 4)
    lo = np.floor(c).astype(int)
    img = shades[lo] + (shades[np.minimum(lo + 1, 4)] - shades[lo]) * np.round((c - lo) * 3)[..., None] / 3
    if mat != 'skin':
        y, x = np.mgrid[0:h, 0:w]
        img = img * (1 + .05 * (y % 2 == 0) - .05 * ((x % 2 == 1) & (y % 2 == 1)))[..., None]
    cx = w // 2
    if kind == 'face' and f == 3: face(img)
    if kind == 'face' and f == 0: img *= .86
    if kind == 'lid' and f == 3:
        img[-2, :] = (62, 38, 26)
    if kind == 'ear' and f == 3 and h > 3: img[1:-1, w // 4:] *= .9
    if kind == 'tunic' and f == 3:
        stamp(img, SPROUT, cx - 7, 4, {'G': (238, 192, 56)})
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
    if mat == 'panel' and f in (2, 3) and isinstance(kind, tuple) and kind[1] > .95: stamp(img, TWIG[:h], cx - 4, max(0, h - 13 - 2), {'L': (134, 184, 46)})
    return np.clip(img, 0, 255).astype(np.uint8)


# shelves: tallest first
faces = []
for i, (b, mat, c, s, r, kind) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))): faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
atlas = np.zeros((SIZE, SIZE, 3), np.uint8)
place, x, y, row = {}, 1, 1, 0
for h, w, i, f in sorted(faces, reverse=True):
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    colour = paint(boxes[i][1], w, h, f, boxes[i][5])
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

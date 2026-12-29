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


quads = []


def solid(b, mat, rings, tones, caps=True):
    """A body with flat sides through rings of points. tones(i, j): how light the side j of the piece i is, from 0 to 4."""
    rings = [np.array(r, float) for r in rings]
    def side(p, tone, centre):
        n = np.cross(p[2] - p[0], p[3] - p[1])
        if np.linalg.norm(n) < 1e-6: return
        quads.append((b, mat, p if n @ (p.mean(0) - centre) >= 0 else p[::-1], tone))
    for i, (r, q) in enumerate(zip(rings, rings[1:])):
        centre = (r.mean(0) + q.mean(0)) / 2
        for j in range(len(r)):
            k = (j + 1) % len(r)
            side(np.array([r[j], r[k], q[k], q[j]]), tones(i, j), centre)
    if caps:
        for i, r, other in ((0, rings[0], rings[1]), (len(rings) - 2, rings[-1], rings[-2])):
            n = len(r)
            for j in range(1, n - 1, 2): side(np.array([r[0], r[j], r[j + 1], r[min(j + 2, n - 1)]]), tones(i, 0) - .5, other.mean(0))


def block(b, mat, c, s, turn=(0, 0, 0), tone=2.6, edge=.2, point=None):
    """A box of one plain colour with its front edges cut off. With a point, its front is cut like a stone instead."""
    m, c, (x, y, z) = rot(turn), np.array(c, float), (k / 2 for k in s)
    ring = lambda k, d: [c + m @ np.array((i * k[0], j * k[1], d)) for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
    front = [ring((0, 0), z + point)] if point else [ring((x - edge, y - edge), z)]
    solid(b, mat, [ring((x, y), -z), ring((x, y), z if point else z - edge)] + front, lambda i, j: tone + ((-.5, -.2, .4, -.2), (-.6, .1, .9, .5))[i][j] if i < 2 else tone)


def branch(b, points, widths, mat='bark', tone=2.3, vary=.7):
    """Wood that bends and grows thinner, square across. Also the rim of an ear."""
    P, rings = [np.array(p, float) for p in points], []
    for i, p in enumerate(P):
        t = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]
        t /= np.linalg.norm(t)
        side, w = np.cross(t, (0, 0, 1)), widths[i] / 2
        rings.append([p + side * u * w + np.array((0, 0, v * w)) for u, v in ((-1, -1), (1, -1), (1, 1), (-1, 1))])
    each = [rnd.uniform(-vary, vary) for p in P]
    solid(b, mat, rings, lambda i, j: tone + each[i] + (-.6, 0, .5, .2)[j])


def leaf(b, base, around, out, n, w, mat='leaf', roll=0, bend=.16, thick=.8):
    """A leaf with a point: a fold along the middle, facets on both halves, and a tip that droops."""
    m, base = rot((-out, around, roll)), np.array(base, float)
    tone = rnd.uniform(-.25, .35)
    rings = []
    for t, k, lift in ((0, .5, .3), (.36, 1, 1), (.7, .72, .9), (1, 0, 0)):
        x, y, z = w * k / 2, -n * t, -bend * n * t * t
        rim = thick * (.45 if k else 0)
        rings.append([base + m @ np.array(q) for q in ((-x, y, z), (0, y, z + thick * lift * .8), (x, y, z), (x * .94, y, z - rim), (-x * .94, y, z - rim))])
    light = [(1.9, 1.1), (3.2, 2.1), (4.0, 3.0)]
    solid(b, mat, rings, lambda i, j: tone + (light[i][j] if j < 2 else 3.9 if j in (2, 4) else .6 if mat != 'bud' else 2))


def strand(b, points, widths, outward, thick=1.3, cut=0, tone=0, mat='hair', bevel=.34, steps=None):
    """A lock of hair, cut square like paper: through points, with its outer side towards outward (one for all, or one each)."""
    P = [np.array(p, float) for p in points]
    O = [np.array(o, float) for o in (outward if isinstance(outward[0], (tuple, list, np.ndarray)) else [outward] * len(P))]
    rings = []
    for i, p in enumerate(P):
        t = P[min(i + 1, len(P) - 1)] - P[max(i - 1, 0)]
        t /= np.linalg.norm(t)
        side = np.cross(t, O[i]); side /= np.linalg.norm(side)
        o = np.cross(side, t)
        w, e = widths[i] / 2, min(bevel, widths[i] / 4)
        slant = lambda x: t * (cut * x / w if i == len(P) - 1 else 0)
        rings.append([p + side * x + o * z + slant(x) for x, z in ((-w + e, thick / 2), (w - e, thick / 2), (w, thick / 2 - e), (w, -thick / 2), (-w, -thick / 2), (-w, thick / 2 - e))])
    each = [tone + rnd.uniform(-.7, 1.1) - .15 * i for i in range(len(P))] if steps is None else [tone + s for s in steps]
    solid(b, mat, rings, lambda i, j: 1.75 + each[i] + (0, 1.1, -.5, -1.5, -.4, 1.3)[j])


SIDES = ((1, 'L'), (-1, 'R'))

# ---- the trunk: a tunic, a belt, a strap and its bag
bone('hips', '-', 0, 38, 0)
bone('chest', 'hips', 0, 41, 0)
box('hips', 'cloth', (0, 35.6, 0), (10.6, 6.4, 7.4))
box('hips', 'cloth', (0, 31.6, 0), (12, 4, 8.6))
box('hips', 'belt', (0, 39.2, 0), (11.4, 2.8, 8.4))
box('hips', 'gold', (0, 39.2, 4.4), (4, 4, .9), (0, 0, 0), 'buckle')
box('chest', 'cloth', (0, 43.4, 0), (9.6, 6, 6.8))
box('chest', 'cloth', (0, 49.8, 0), (12, 8, 7.8))
box('chest', 'cloth', (0, 54, -1.4), (9.6, 1.2, 4.4))
# the neck: in the shade of the chin above, wider where it meets the shoulders
neck = [(y, [(-x, y, -2), (x, y, -2), (x, y, z - .7), (x - .7, y, z), (-x + .7, y, z), (-x, y, z - .7)]) for y, x, z in ((57.6, 2.2, 2.5), (56.5, 2.1, 2.4), (55.5, 2.1, 2.4), (54.8, 2.35, 2.6), (54.3, 3.0, 3.1), (53.8, 3.9, 3.95))]
solid('chest', 'skin', [q for y, q in neck], lambda i, j: (.4, 1.2, 1.5, 1.0, .9)[i] + (0, -.4, -.2, .1, -.2, -.4)[j])
# two muscles that run down to the hollow of the throat, and the collar bones
for s in (1, -1):
    branch('chest', [(1.7 * s, 56.6, 1.9), (1.1 * s, 55.3, 2.35), (.45 * s, 54.35, 3.0)], (.5, .55, .35), 'skin', 1.5, .1)
    branch('chest', [(.6 * s, 53.95, 3.7), (1.9 * s, 54.15, 3.3), (3.2 * s, 54.2, 2.5)], (.4, .5, .4), 'skin', 1.5, .1)
# the collar: open, with a notch, and a border of a lighter cloth
for y0, x0, y1, x1, tone in ((53.8, 3.2, 52.7, 1.25, 2.6), (52.7, .95, 51.3, .55, 2.2)):
    quads.append(('chest', 'skin', np.array([(-x1, y1, 3.95), (x1, y1, 3.95), (x0, y0, 3.95), (-x0, y0, 3.95)], float), tone))
for s in (1, -1):
    for p, q in (((3.5, 53.95), (1.2, 52.6)), ((1.2, 52.75), (.75, 51.2)), ((.8, 51.25), (0, 51.15))):
        strand('chest', [(p[0] * s, p[1], 4.0), (q[0] * s, q[1], 4.0)], (.55, .55), (0, 0, 1), .35, 0, .6, 'cloth', .1, (.6, .6))
block('chest', 'gold', (0, 48.4, 4.1), (.8, 2.8, .5), edge=.12)
for s in (1, -1):
    out = [(.0, 49.4), (.5 * s, 49.3), (2.2 * s, 50.4), (2.3 * s, 51.3), (1.2 * s, 51.0), (0, 50.0)]
    solid('chest', 'gold', [[(x, y, z) for x, y in out] for z in (3.9, 4.4)], lambda i, j: 2.0)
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

# ---- leaves over the shoulders, on the chest so that the arms move under them: three rows, the upper over the lower
for s, n in SIDES:
    bone('pad' + n, 'chest', 6 * s, 54, 0)
    # (height, how far out, how far to the front, lean, length, width, where they face from the side)
    for row, (y, x, deep, out, size, w, turns) in enumerate((
            (52.6, 9.4, 3.2, 50, 5.6, 3.5, (-80, -46, -15, 15, 46, 80)),
            (54.2, 8.8, 3.0, 64, 5.8, 3.6, (-76, -38, 0, 38, 76)),
            (55.5, 7.8, 2.6, 80, 5.8, 3.6, (-80, -28, 28, 80)),
            (56.2, 6.2, 1.6, 92, 5.2, 3.4, (-50, 0, 50)))):
        for t in turns:
            a = math.radians(t)
            leaf('pad' + n, ((x - 1.6 + 1.6 * math.cos(a)) * s, y - .5 * abs(math.sin(a)), deep * math.sin(a) * 1.15), (90 - t) * s, out - 10 * abs(math.sin(a)), size, w, 'lime' if row > 1 else 'leaf', rnd.uniform(-6, 6))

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
# the front of the face has a picture of its own, dryad_face.png, fine enough to be seen from near
ring = lambda x, y, z0, z1: [(-x, y, z0), (x, y, z0), (x, y, z1), (-x, y, z1)]
bone('face', 'head', 0, 56, 0)
quads.append(('face', None, np.array([(-5.7, 57, 5.5), (5.7, 57, 5.5), (5.7, 67.6, 5.5), (-5.7, 67.6, 5.5)], float), 0))
FACE = len(quads) - 1
solid('head', 'skin', [ring(5.7, 57, -5.5, 5.5), ring(5.7, 67.6, -5.5, 5.5)], lambda i, j: 2.5)
quads[:] = [q for i, q in enumerate(quads) if i <= FACE or not (q[2][:, 2] == 5.5).all()]
solid('head', 'skin', [ring(4.9, 55.9, -4.7, 4.5), ring(5.5, 56.1, -5.3, 5.36), ring(5.7, 57, -5.5, 5.5)], lambda i, j: (1.8, 3.6)[i])


def hull(around, y, far=0):
    """A point on the outside of her hair: around 0 is the front, 90 her left. Rounder than the head, but still with corners."""
    r = float(np.interp(y, (54, 58, 62, 66, 68.6, 70.4, 71.4), (7.7, 8.2, 8.1, 7.8, 7.0, 5.4, 3.2))) + far
    a = math.radians(around)
    k = (abs(math.sin(a)) ** 3.4 + abs(math.cos(a)) ** 3.4) ** (-1 / 3.4)
    return np.array([r * k * math.sin(a), y, -.5 + r * k * math.cos(a) * .97])


def away(around, up=0): return (math.sin(math.radians(around)), up, math.cos(math.radians(around)))


def fall(around, top, low, w, far=0, flare=.5, cut=0, tone=0, thick=1.3, turn=0, b='head'):
    """A lock that lies on the hair from one height to another and stands off a little at its end."""
    ys = [top, top + (low - top) * .4, top + (low - top) * .74, low]
    strand(b, [hull(around + turn * i / 3, y, far - .5 + (flare * (i / 3) ** 2 if i else -.35)) for i, y in enumerate(ys)], (w * .9, w, w, w * .84), [away(around + turn * i / 3) for i in range(4)], thick, cut, tone)


for s, n in SIDES:
    # ears of an elf: the upper edge is level, the lower one runs up to the tip
    # the hollow of the ear lies deeper than its rim, with a fold in it
    ear = []
    for x, top, low, z, t in ((6.0, 62.5, 58.2, .1, 1.1), (8.4, 62.9, 59.3, -.6, 1.0), (11.0, 63.0, 61.2, -1.6, .7), (13.3, 63.8, 63.6, -2.6, .25)):
        ear.append([(x * s, top, z - t / 2), (x * s, top, z + t / 2), (x * s, (top + low) / 2, z + t / 2 - .45 * t), (x * s, low, z + t / 2), (x * s, low, z - t / 2)])
    solid('head', 'skin', ear, lambda i, j: (3.0, .2 + .35 * i, .7 + .4 * i, 1.4, 1.8)[j])
    branch('head', [(6.0 * s, 62.5, .5), (8.4 * s, 62.95, -.1), (11.0 * s, 63.1, -1.2), (13.7 * s, 64.0, -2.6)], (.95, .95, .75, .2), 'skin', 3.1, .1)
    branch('head', [(6.0 * s, 58.3, .5), (7.4 * s, 58.6, .15), (9.4 * s, 59.9, -.5), (11.4 * s, 61.6, -1.5), (13.4 * s, 63.7, -2.5)], (1.05, 1.0, .8, .6, .2), 'skin', 2.7, .1)
    branch('head', [(6.0 * s, 60.2, .45), (7.5 * s, 60.8, .1), (9.2 * s, 61.9, -.55), (10.6 * s, 62.5, -1.1)], (.6, .65, .5, .2), 'skin', 2.2, .1)
# the top of the hair: a dome of tiles, open over the face. The sides under it are what is seen between the locks
levels = [(71.4, 0), (70.4, 0), (68.6, 0), (66.4, 0), (62.5, -.7), (58, -1.2), (55.4, -1.6)]
step = 18
for i, ((y0, f0), (y1, f1)) in enumerate(zip(levels, levels[1:])):
    for a in range(0, 360, step):
        middle = (a + step / 2 + 180) % 360 - 180
        if i >= 3 and abs(middle) < 50 or i == 2 and abs(middle) < 38: continue
        p = np.array([hull(a, y0, f0), hull(a + step, y0, f0), hull(a + step, y1, f1), hull(a, y1, f1)])
        n = np.cross(p[2] - p[0], p[3] - p[1])
        quads.append(('head', 'hair', p if n @ (p.mean(0) - np.array([0, 62, -.5])) > 0 else p[::-1], (3.0, 2.6, 2.1, 1.5, .4, .1)[i] + rnd.uniform(-.45, .45)))
r = [hull(a, 71.4) for a in range(0, 360, step)]
for k in range(1, len(r) - 2, 2): quads.append(('head', 'hair', np.array([r[0], r[k], r[k + 1], r[k + 2]]), 2.5 + rnd.uniform(-.2, .2)))
# round the back and the sides in rows, the upper over the lower. (around, top, low, width, tone); her right and her left differ
for a, top, low, w, tone in ((180, 63, 56.4, 4.6, -.6), (154, 63, 54.6, 4.4, -.4), (206, 63, 55.0, 4.4, -.5), (131, 63, 53.8, 4.2, 0), (229, 63, 54.2, 4.2, -.2), (110, 62.4, 54.8, 3.8, -.3), (250, 62.4, 55.4, 3.8, 0)):
    fall(a, top, low, w, -.5, .5 if 145 < a < 215 else 1.3, rnd.choice((-.5, .5)), tone)
for a, top, low, w, tone in ((192, 67, 59.6, 4.4, .1), (167, 67, 58.8, 4.4, .4), (143, 67, 58.0, 4.3, 0), (217, 67, 58.6, 4.3, .3), (120, 66.8, 57.0, 4.0, .4), (240, 66.8, 57.6, 4.0, -.1)):
    fall(a, top, low, w, .25, .6 if 135 < a < 225 else 1.2, rnd.choice((-.5, .5)), tone)
for a, top, low, w, tone in ((180, 69.2, 62.2, 4.6, .3), (156, 69.2, 63.4, 4.4, -.1), (204, 69.2, 63.0, 4.4, .1), (132, 69, 62.0, 4.4, .3), (228, 69, 62.4, 4.4, -.1), (108, 69, 63.4, 4.2, 0), (252, 69, 63.8, 4.2, .3), (87, 69, 64.0, 4.2, .4), (273, 69, 63.6, 4.2, 0)):
    fall(a, top, low, w, .95, .6, rnd.choice((-.4, .4)), tone)
# in front of the ears: long locks beside the face, in two layers
for s, low in ((1, 56.0), (-1, 54.8)):
    fall(64 * s, 66, low + .4, 3.4, -.2, .3, -.5, -.3)
    fall(47 * s, 67, low - .6 if s < 0 else low + 1.4, 2.8 if s > 0 else 3.4, -.1, .1, .5 * s, .2)
    fall(66 * s, 69, 61.6, 4.0, .8, .6, .4, .3)
fall(-49, 66, 58.4, 3.8, .7, .4, .6, .4)
def tiles(path, w, far, count, over=1.55, tone=0, thick=1.05, lift=.55, end=.86):
    """A row of short tiles along a path of (around, height) on the hair. Each stands off at its end and lies over the next."""
    t = np.arange(len(path))
    at = lambda u: (float(np.interp(u, t, [p[0] for p in path])), float(np.interp(u, t, [p[1] for p in path])))
    size = (len(path) - 1) / count
    for i in range(count):
        us = [min(len(path) - 1 + .25, i * size + k * size * over) for k in (0, .5, 1)]
        points = [hull(*at(u), far + f) for u, f in zip(us, (-.5, .1, lift - .1))]
        k = w * rnd.uniform(.9, 1.1)
        strand('head', points, (k * .86, k, k * end), [away(at(u)[0] * .9, .12) for u in us], thick, rnd.choice((-.45, .3, .5)), tone + (.55 if i % 2 else -.35) + rnd.uniform(-.25, .25), 'hair', .28)


# the fringe, parted on her left: rows of tiles that sweep over the brow and round the corner, the upper over the lower
tiles([(22, 69.4), (10, 67.6), (-10, 65.9), (-30, 64.2), (-50, 62.8), (-68, 61.4)], 3.0, .1, 5, tone=-.2)
tiles([(20, 70.5), (6, 69.2), (-14, 67.7), (-36, 66.0), (-58, 64.2), (-76, 62.6)], 3.3, .55, 5, tone=.15)
tiles([(12, 71.0), (-8, 70.2), (-30, 69.0), (-52, 67.2), (-72, 65.0)], 3.4, .95, 4, tone=0)
# and to the other side, down past the eye
tiles([(20, 70.4), (32, 69.0), (41, 66.8), (46, 64.0), (48, 61.0), (48, 58.0)], 2.5, .1, 5, tone=-.1, end=.75)
tiles([(26, 71.0), (42, 69.6), (56, 67.4), (64, 64.6), (66, 61.8)], 3.0, .6, 4, tone=.25)
# steps on the long locks beside the face
for a, top, low, w, far, tone in ((-49, 62.0, 58.0, 3.0, .85, .5), (-44, 59.4, 55.4, 2.2, .35, .1), (-58, 60.4, 56.6, 2.6, .55, -.3), (52, 60.6, 57.0, 2.0, .45, .5)):
    fall(a, top, low, w, far, .35, rnd.choice((-.4, .4)), tone, .9)
# loose hairs: thin, with a point
for path, w in (([(17, 67.6), (11, 65.8), (7, 64.2), (6, 62.9)], .75), ([(13, 68.0), (4, 66.0), (-3, 64.6), (-6, 63.6)], .9), ([(37, 63.0), (35.5, 60.6), (36, 58.6), (38, 57.0)], .7), ([(-37, 60.6), (-35.5, 58.6), (-36, 56.8), (-38, 55.6)], .8)):
    strand('head', [hull(a, y, -.55 if y > 64 else -1.0) for a, y in path], (w, w, w * .75, .12), [away(a, .1) for a, y in path], .45, 0, .5, 'hair', .12)

# a braid down her back: two thick strands that meet in a V and cross all the way down, and a tie of gold at the belt
bone('braid1', 'head', 0, 58, -7.4)
bone('braid2', 'braid1', 0, 49.6, -8.6)
bone('braid3', 'braid2', 0, 41.2, -8.2)


def plait(b, p, q, w, thick, tone=0):
    """One turn of the braid: thick in the middle and drawn in at both ends."""
    p, q = np.array(p, float), np.array(q, float)
    t = (q - p) / np.linalg.norm(q - p)
    side = np.cross(t, (0, 0, -1)); side /= np.linalg.norm(side)
    rings = []
    for f, k in ((0, .5), (.28, 1), (.7, 1), (1, .42)):
        c, x, z = p + (q - p) * f, w * k / 2, thick * (.55 + .45 * k) / 2
        rings.append([c + side * u + np.array([0, 0, -v]) for u, v in ((-x, 0), (-x * .45, z), (x * .45, z), (x, 0), (x * .6, -z), (-x * .6, -z))])
    solid(b, 'hair', rings, lambda i, j: tone + (2.7, 2.2, 1.6)[i] + (1.5, .6, -.9, -2, -2, -1.6)[j])


box('braid1', 'hair', (0, 53.4, -8.0), (3.4, 9, 1.8), (0, 0, 0), 'inner')
box('braid2', 'hair', (0, 45, -8.1), (2.8, 9.6, 1.8), (0, 0, 0), 'inner')
for s in (1, -1): plait('braid1', (4.9 * s, 62.0, -8.6), (.2 * s, 54.6 - .7 * s, -9.8), 4.0, 2.8, .1 * s)
for i in range(5):
    y, k = 55.2 - i * 3.5, 1 - .07 * i
    for s in (1, -1):
        d = 1.75 if s > 0 else 0
        plait('braid1' if i < 2 else 'braid2', (3.2 * s * k, y - d + 1.3, -9.0), (-1.0 * s * k, y - d - 3.0, -9.9), 3.5 * k, 2.8 * k, .15 * s)
box('braid3', 'gold', (0, 38.9, -8.4), (3.6, 2.2, 3))
for a in (0, 90, 180, 270):
    o = (math.sin(math.radians(a)), 0, -math.cos(math.radians(a)))
    strand('braid3', [(o[0] * r, y, -8.4 + o[2] * r) for y, r in ((38, .8), (35.6, 1.7), (32.4, 1.9), (29.6, 1.1), (27.4, .1))], (2.0, 3.6, 4.0, 2.6, .7), o, 1.0, 0, .2, 'hair', .5)
# locks that fall on her chest
strand('chest', [(-5.0, 57, 4.2), (-5.2, 53.6, 5.0), (-4.9, 50, 5.1), (-4.7, 46.6, 4.8)], (3.0, 3.2, 3.0, 2.4), (0, 0, 1), 1.2, .6, .2)
strand('chest', [(-3.3, 56, 4.0), (-3.2, 53, 4.7), (-3.1, 50.4, 4.7)], (2.2, 2.2, 1.8), (0, 0, 1), 1.0, -.4, -.4)

# a crown of leaves strung on a vine, one flower, and two antlers that bud
ring = [(a, 69.0 + .055 * a) if -40 < a < 45 else (a, 67.4) if 45 <= a < 130 else (a, 65.6) if a <= 230 else (a, 66.6) for a in (-22, -2, 18, 38, 66, 92, 118, 143, 167, 192, 216, 241, 266, 290)]
place_on = lambda a, y: hull(a, y, 1.5)
for i, (a, y) in enumerate(ring):
    p, q = place_on(a, y), place_on(*ring[(i + 1) % len(ring)])
    block('head', 'bud' if i % 3 else 'lime', p, (2.3, 2.1, 1.3), (-8, a if abs((a + 45) % 90 - 45) < 28 else round(a / 45) * 45, (9, -7, 12)[i % 3]), 2.7 if i % 3 else 3.2, point=.55)
    seg('head', 'vine', p, q, .9)
FX, FY, FZ = -6.4, 66.9, 9.2
bone('flower', 'head', FX, FY, FZ)
# each petal is a bone of its own: DryadModel opens, closes and withers them by her mood
for i in range(5): bone('petal%d' % i, 'flower', FX, FY, FZ)
for i in range(5):
    a = math.radians(i * 72 + 78)
    block('petal%d' % i, 'petal', (FX + 1.55 * math.cos(a), FY + 1.55 * math.sin(a), FZ), (1.9, 1.6, .8), (0, 0, i * 72 + 78), 2.9 - .5 * (i % 2), .25)
block('flower', 'gold', (FX, FY, FZ + .4), (1.4, 1.4, .8), (0, 0, 12), 2.6, point=.3)
for s, n in SIDES:
    branch('head', [(4.2 * s, 68.4, .2), (6.3 * s, 71.4, 0), (7.0 * s, 74.0, 0), (7.9 * s, 76.6, 0), (8.3 * s, 78.8, 0)], (2.6, 2.3, 2.0, 1.7, 1.3))
    branch('head', [(6.9 * s, 73.4, .05), (9.4 * s, 73.9, .05), (11.2 * s, 74.8, .1)], (1.7, 1.5, 1.2))
    branch('head', [(7.2 * s, 74.4, .1), (5.4 * s, 75.0, .1), (4.8 * s, 76.4, .1), (4.8 * s, 78.0, .1)], (1.6, 1.5, 1.3, 1.1))
    for c, size in (((8.3 * s, 79.2, 0), 2.1), ((11.6 * s, 74.9, .1), 2.2), ((4.8 * s, 78.4, .1), 2.2)): block('head', 'bud', c, (size, size, 1.7), (0, 12 * s, -8 * s), 2.8, point=.5)

# ---- what floats over her hand: a seed that sprouts. It stands at 0 and is put where the hand is
bone('sprout', '-', 0, 0, 0)
box('sprout', 'seed', (0, 1.6, 0), (2.4, 2.6, 2.4), (0, 45, 0), 'gem')
box('sprout', 'seed', (0, -.1, 0), (1.2, 1.2, 1.2), (0, 45, 0))
box('sprout', 'bud', (0, 4, 0), (.7, 3.2, .7), (0, 0, 0), (.4, .8))
for s in (1, -1):
    leaf('sprout', (.2 * s, 5.2, 0), 90 * s, 128, 7.4, 3.2, 'bud', 0, -.1, .7)

PALETTE = {
    'cloth': [(13, 40, 27), (17, 50, 32), (21, 60, 37), (26, 71, 42), (33, 84, 48)],
    'panel': [(15, 46, 29), (19, 58, 34), (25, 72, 39), (32, 86, 45), (42, 101, 51)],
    'hair': [(12, 42, 33), (19, 58, 41), (27, 75, 49), (42, 106, 62), (72, 144, 82)],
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


def curve(points, n=12):
    """A smooth line through points."""
    P = [points[0]] + list(points) + [points[-1]]
    out = []
    for a, b, c, d in zip(P, P[1:], P[2:], P[3:]):
        for i in range(n):
            t = i / n
            out.append(tuple(.5 * (2 * q + (r - p) * t + (2 * p - 5 * q + 4 * r - s) * t * t + (3 * q - p - 3 * r + s) * t ** 3) for p, q, r, s in zip(a, b, c, d)))
    return out + [points[-1]]


def face(shut=False, angry=False):
    """The front of the face with clean lines, its eyes open, shut or angry, drawn larger and made smaller. Units: x from the middle, y from its lower edge."""
    k = SIZE * 4
    im = Image.new('RGB', (k, k))
    d = ImageDraw.Draw(im)
    X, Y = lambda x: (x / 11.4 + .5) * k, lambda y: (1 - y / 10.6) * k
    poly = lambda points, c: d.polygon([(X(x), Y(y)) for x, y in points], fill=c)
    rect = lambda x0, y0, x1, y1, c: poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], c)
    for y in range(k):
        t = y / k
        d.line([0, y, k, y], fill=tuple(int(round(a + (b - a) * t)) for a, b in zip((255, 196, 142), (251, 183, 126))))
    # the hair throws a shadow on the brow
    poly(curve([(-5.8, 5.9), (-3.4, 6.5), (-.8, 7.8), (1.0, 9.4), (1.9, 10.7)]) + [(-5.8, 10.7)], (226, 153, 104))
    for s in (1, -1):
        m = lambda points: [(x * s, y) for x, y in points]
        if shut:
            # the lid, a little darker than the skin, and the lashes along its lower edge
            poly(m(curve([(1.4, 3.7), (1.7, 5.3), (3.0, 5.9), (4.4, 5.5), (5.0, 3.9)]) + curve([(5.0, 3.9), (3.9, 3.2), (2.6, 3.15), (1.4, 3.7)])), (240, 170, 118))
            poly(m(curve([(1.3, 3.75), (2.6, 3.25), (3.9, 3.3), (5.25, 4.3)]) + curve([(5.2, 3.7), (4.6, 3.1), (3.9, 2.8), (2.6, 2.75), (1.3, 3.75)])), (32, 24, 24))
        keep = im.copy() if shut else None
        poly(m([(3.3, 2.55), (4.7, 2.6), (4.75, 5.2), (3.3, 5.4)]), (250, 244, 238))
        poly(m([(3.3, 4.75), (4.75, 4.55), (4.75, 5.3), (3.3, 5.5)]), (218, 206, 202))
        # the iris: dark above, light below
        iris = m([(1.6, 2.65), (1.75, 2.5), (3.3, 2.5), (3.45, 2.65), (3.45, 5.5), (1.6, 5.5)])
        poly(iris, (16, 78, 92))
        poly(m([(1.72, 2.62), (3.33, 2.62), (3.33, 4.1), (1.72, 4.1)]), (32, 150, 150))
        poly(m([(1.85, 2.62), (3.2, 2.62), (3.05, 3.2), (2.0, 3.2)]), (84, 208, 194))
        poly(m(curve([(2.1, 5.5), (2.1, 3.8), (2.3, 3.4), (2.75, 3.4), (2.95, 3.8), (2.95, 5.5)], 8)), (10, 24, 32))
        # the lashes: thick, arched, and down the outer corner
        poly(m(curve([(1.3, 5.0), (1.7, 5.75), (2.7, 6.15), (3.9, 6.08), (4.8, 5.65), (5.25, 5.0)]) + [(5.1, 3.7), (4.72, 4.1)] + curve([(4.72, 4.85), (4.0, 5.3), (2.8, 5.42), (1.9, 5.2), (1.3, 5.0)])), (32, 24, 24))
        if shut: im.paste(keep)
        # the brow
        if angry:
            # the lid comes down towards the nose, and the brow with it
            poly(m([(1.2, 4.6), (5.3, 6.0), (5.3, 6.6), (1.2, 6.6)]), (246, 178, 122))
            poly(m([(1.2, 4.35), (3.0, 5.1), (5.3, 5.75), (5.3, 6.3), (3.0, 5.75), (1.2, 5.05)]), (32, 24, 24))
            poly(m([(1.0, 5.7), (3.0, 6.9), (5.1, 7.5), (5.0, 8.3), (3.0, 7.85), (1.0, 6.75)]), (42, 31, 27))
        else: poly(m(curve([(1.35, 7.25), (2.8, 7.4), (4.0, 7.35), (5.1, 6.85)]) + curve([(5.0, 7.6), (3.9, 8.2), (2.6, 8.3), (1.35, 8.1)])), (42, 31, 27))
        for x, y, q in () if shut else ((2.52 * s - .6, 4.65, .5), (2.52 * s + .62, 4.4, .3)): rect(x - q / 2, y - q / 2, x + q / 2, y + q / 2, (240, 254, 252))
        for x, y, q in ((3.0, 1.55, .5), (3.85, 1.95, .42), (4.5, 1.35, .36), (2.3, 1.8, .26)): rect(x * s - q / 2, y - q / 2, x * s + q / 2, y + q / 2, (234, 156, 108))
    d.line([(X(x), Y(y)) for x, y in curve([(-.05, 2.45), (.5, 2.2), (.35, 1.95)])], fill=(224, 146, 100), width=int(.13 * k / 11.4), joint='curve')
    if angry:
        poly(curve([(-1.15, .85), (0, 1.3), (1.15, .85)]) + curve([(1.15, .7), (0, 1.08), (-1.15, .7)]), (122, 56, 46))
        poly(curve([(-.55, .62), (0, .72), (.55, .62)]) + curve([(.4, .48), (0, .52), (-.4, .48)]), (238, 164, 112))
        return im.resize((SIZE, SIZE), Image.LANCZOS)
    # a small smile: the line between the lips, deeper at the corners, the lower lip in the light and a shade under it
    top = curve([(-1.28, 1.52), (-.75, 1.2), (0, 1.08), (.75, 1.2), (1.28, 1.52)])
    poly(curve([(-.62, .5), (0, .4), (.62, .5)]) + curve([(.4, .3), (0, .24), (-.4, .3)]), (238, 164, 112))
    poly(curve([(-1.1, 1.42), (-.45, 1.38), (-.18, 1.42), (0, 1.35), (.18, 1.42), (.45, 1.38), (1.1, 1.42)]) + top[::-1], (232, 146, 110))
    poly(top + curve([(1.28, 1.52), (.8, .85), (.3, .64), (-.3, .64), (-.8, .85), (-1.28, 1.52)]), (208, 104, 84))
    poly(curve([(-.6, .98), (0, .9), (.6, .98)]) + curve([(.42, .78), (0, .72), (-.42, .78)]), (232, 142, 116))
    # the line itself is thick in the middle and thin at its ends
    poly(curve([(-1.4, 1.62), (-.75, 1.25), (0, 1.13), (.75, 1.25), (1.4, 1.62)]) + curve([(1.28, 1.48), (.75, 1.1), (0, .97), (-.75, 1.1), (-1.28, 1.48)]), (122, 56, 46))
    for s in (1, -1): poly([(1.34 * s, 1.72), (1.5 * s, 1.6), (1.4 * s, 1.44), (1.28 * s, 1.52)], (214, 134, 94))
    return im.resize((SIZE, SIZE), Image.LANCZOS)


def paint(mat, w, h, f, kind, tone=0):
    """Small tiles of one colour each, a little lighter on their upper edge, as in the picture."""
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
    if isinstance(kind, str) and kind.startswith('ear') and f == 3 and kind < 'ear5': img[2:-2] = (222, 144, 98)
    if kind == 'strand' and f in (2, 3):
        img[-1:] *= .62
        img[:, :1] *= .8
        img[:, -1:] *= .8
    if kind == 'gem':
        # cut like a stone: four sides, the light on the upper two
        y, x = np.mgrid[0:h, 0:w]
        a, b = (x + .5) / w, (y + .5) / h
        k = np.where(b < np.minimum(a, 1 - a), 1.12, np.where(b > np.maximum(a, 1 - a), .8, np.where(a < b, 1.0, .9)))
        img = np.array(PALETTE[mat][3], np.float32) * k[..., None]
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


def swatch(mat, tone):
    """The colour of a side of a lock or a leaf: one tone."""
    shades = np.array(PALETTE[mat], np.float32)
    v = np.clip(np.full(6, tone), 0, 4)
    lo = np.floor(v).astype(int)
    c = shades[lo] + (shades[np.minimum(lo + 1, 4)] - shades[lo]) * (v - lo)[:, None]
    return np.clip(np.repeat(c[:, None], 6, 1), 0, 255).astype(np.uint8)


# shelves: tallest first
faces = []
for i, (b, mat, c, s, r, kind) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
        k = 6 if kind == 'gem' and f > 1 else RES
        faces.append((max(1, round(h * k)), max(1, round(w * k)), i, f))
for q in quads:
    if q[1]: faces.append((6, 6, q[1], round(max(0, min(4, q[3])) * 5)))
faces = list(dict.fromkeys(faces))
atlas = np.zeros((SIZE, SIZE, 3), np.uint8)
tones = npr.uniform(-.8, .9, len(boxes))
place, x, y, row = {}, 1, 1, 0
for h, w, i, f in sorted(faces, key=lambda q: (-q[0], -q[1], str(q[2]), q[3])):
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    colour = swatch(i, f / 5) if isinstance(i, str) else paint(boxes[i][1], w, h, f, boxes[i][5], tones[i])
    # a border of its own colour, so that nothing bleeds in from the next face
    atlas[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(colour, ((1, 1), (1, 1), (0, 0)), 'edge')
    place[i, f] = (x, y, w, h)
    x += w + 2
    row = max(row, h)

Image.fromarray(atlas).save(ASSETS + 'textures/mobs/dryad.png', optimize=True)
face().save(ASSETS + 'textures/mobs/dryad_face.png', optimize=True)
face(True).save(ASSETS + 'textures/mobs/dryad_face_shut.png', optimize=True)
face(angry=True).save(ASSETS + 'textures/mobs/dryad_face_angry.png', optimize=True)
with open(ASSETS + 'models/guardian/dryad.txt', 'w') as out:
    out.write('# written by tools/guardians/dryad.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (b, mat, c, s, r, kind) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (b, 'core' if b == 'sprout' else 'stone', ' '.join('%g' % round(float(n), 3) for n in numbers)))
    for b, mat, p, tone in quads:
        x, y, w, h = place[mat, round(max(0, min(4, tone)) * 5)] if mat else (0, SIZE, SIZE, -SIZE)
        out.write('quad %s %s\n' % (b, ' '.join('%g' % round(float(n), 2) for q, (u, v) in zip(p, ((x, y), (x + w, y), (x + w, y + h), (x, y + h))) for n in (*q, u, v))))
print(len(boxes), 'boxes', len(quads), 'sides', len(BONES), 'bones; texture filled to', y + row)

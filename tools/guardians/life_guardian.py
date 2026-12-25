#!/usr/bin/env python3
"""Life Guardian: writes its model. It is the old one twice as large, cut into petals that open and fingers that close.

Run from the root of the repository:  python3 tools/guardians/life_guardian.py
It paints nothing: the old texture (textures/mobs/bosses/life_guardian.png) is used again, so every box takes the part of
it that the same piece had. Units are 1/16 of a block, y up, the ground at 0, facing +z.
"""
import math

OUT = 'src/main/resources/assets/arsmagica2/models/guardian/life.txt'
PX = 4                       # texels for each unit of the old model
bones, boxes = [], []


def bone(name, parent, at): bones.append((name, parent, at))


def box(where, material, middle, size, turn, faces): boxes.append((where, material, middle, size, turn, faces))


def old(u, v, dx, dy, dz):
    """Where the old model kept each side of a box: down, up, north, south, west, east as x, y, width, height."""
    sides = [(u + dz + dx, v, dx, dz), (u + dz, v, dx, dz), (u + dz, v + dz, dx, dy), (u + 2 * dz + dx, v + dz, dx, dy), (u, v + dz, dz, dy), (u + dz + dx, v + dz, dz, dy)]
    return [tuple(n * PX for n in s) for s in sides]


def half(r, right): return (r[0] + (r[2] / 2 if right else 0), r[1], r[2] / 2, r[3])


def quarter(r, right, low): return (r[0] + (r[2] / 2 if right else 0), r[1] + (r[3] / 2 if low else 0), r[2] / 2, r[3] / 2)


NONE = [(0, 0, 4, 4)] * 6     # drawn without a texture

# ---- the seed: eight layers of the old one, each cut in four
LAYERS = [(6, 1, 79, 2.5), (8, 1, 69, 3), (10, 1, 57, 3), (12, 6, 38, 11), (10, 3, 24, 6), (8, 2, 13, 5), (6, 1, 5, 3), (3, 1, 0, 3)]
bone('seed', '-', (0, 40, 0))
for i, (sx, sz) in enumerate(((1, 1), (1, -1), (-1, -1), (-1, 1))):
    hinge = (sx * 5, 25, sz * 5)
    bone('petal%d' % i, 'seed', hinge)
    bone('leaf%d' % i, 'petal%d' % i, hinge)
    y = 23
    for wide, tall, v, high in LAYERS:
        f = old(0, v, wide, tall, wide)
        inner = (4 * 14, 4 * 51, wide * 2, tall * 4)
        faces = [quarter(f[0], sx > 0, sz > 0), quarter(f[1], sx > 0, sz > 0),
                 half(f[2], sx < 0) if sz < 0 else inner, half(f[3], sx > 0) if sz > 0 else inner,
                 half(f[4], sz > 0) if sx < 0 else inner, half(f[5], sz < 0) if sx > 0 else inner]
        box('leaf%d' % i, 'stone', (sx * wide / 2, y + high / 2, sz * wide / 2), (wide, high, wide), (0, 0, 0), faces)
        y += high

# ---- what is inside
bone('heart', 'seed', (0, 40, 0))
box('heart', 'core', (0, 40, 0), (9, 9, 9), (45, 0, 45), NONE)
box('heart', 'core', (0, 40, 0), (8, 8, 8), (0, 45, 0), NONE)
box('heart', 'core', (0, 48, 0), (4, 9, 4), (0, 45, 0), NONE)

# ---- the hand of marble that holds it
bone('cage', 'seed', (0, 40, 0))
beam = old(0, 104, 16, 2, 2)
for a in (0, 90): box('cage', 'gold', (0, 21, 0), (31, 3.6, 3.6), (45, a, 0), beam)
finger = old(0, 109, 2, 11, 2)
claw = old(36, 114, 1, 7, 1)
for i in range(4):
    a = math.radians(i * 90)
    s, c = math.sin(a), math.cos(a)
    root, joint = (s * 15, 21, c * 15), (s * 15, 45, c * 15)
    bone('finger%d' % i, 'cage', root)
    bone('hold%d' % i, 'finger%d' % i, root)
    box('hold%d' % i, 'gold', (s * 15, 33, c * 15), (4.4, 25, 4.4), (0, i * 90, 0), finger)
    box('hold%d' % i, 'crystal', (s * 15, 45, c * 15), (3.6, 3.6, 3.6), (45, i * 90, 45), NONE)
    box('hold%d' % i, 'gold', (s * 15, 21, c * 15), (6, 5, 6), (0, i * 90 + 45, 0), beam)
    bone('nail%d' % i, 'hold%d' % i, joint)
    bone('tip%d' % i, 'nail%d' % i, joint)
    box('tip%d' % i, 'gold', (s * 15, 53, c * 15), (3, 16, 3), (0, i * 90, 0), claw)
    box('tip%d' % i, 'crystal', (s * 15, 62.5, c * 15), (1.8, 6, 1.8), (0, i * 90 + 45, 0), NONE)

# ---- the root it hangs from
for y, w, h in ((17, 7, 5), (12, 5, 6), (7, 3, 5)): box('cage', 'gold', (0, y, 0), (w, h, w), (0, 45, 0), finger)
box('cage', 'crystal', (0, 2.5, 0), (2, 6, 2), (0, 45, 0), NONE)

with open(OUT, 'w') as out:
    out.write('# written by tools/guardians/life_guardian.py\n')
    for name, parent, p in bones: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(n, 3) for n in p)))
    for where, material, middle, size, turn, faces in boxes:
        out.write('box %s %s %s\n' % (where, material, ' '.join('%g' % round(n, 3) for n in (*middle, *size, *turn, *(n for f in faces for n in f)))))
print(len(bones), 'bones', len(boxes), 'boxes')

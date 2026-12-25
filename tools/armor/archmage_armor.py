#!/usr/bin/env python3
"""Archmage armour: writes its model (boxes and where each face is on the texture) and paints its one small texture.

Run from the root of the repository, with Pillow and numpy:  python3 tools/armor/archmage_armor.py
Units are 1/16 of a block, y up, the ground at 0, facing +z, on the body of a player (head 24 to 32, hips at 12).
Everything is drawn by code: nothing comes from another mod.
"""
import math, random
import numpy as np
from PIL import Image

ASSETS = 'src/main/resources/assets/arsmagica2/'
RES = 2        # texels per unit
SIZE = 256
# GuardianModel reads places on a texture of 512
READ = 512 // SIZE

# what each thing is painted as, and the material it is for GuardianModel. plate0 to plate3 shine: fire, earth, water, ender
MATERIAL = {'porcelain': 'stone', 'cloth': 'stone', 'lining': 'stone', 'under': 'stone', 'gold': 'gold', 'core': 'core',
            'fire': 'plate0', 'earth': 'plate1', 'water': 'plate2', 'ender': 'plate3'}
# the first ones follow the limbs of whoever wears it (ArchmageBody.LIMBS); one name for each piece of armour
BONES = [('head', '-', (0, 24, 0)), ('body', '-', (0, 24, 0)), ('armL', '-', (5, 22, 0)), ('armR', '-', (-5, 22, 0)),
         ('waist', '-', (0, 24, 0)), ('legL', '-', (1.9, 12, 0)), ('legR', '-', (-1.9, 12, 0)), ('bootL', '-', (1.9, 12, 0)), ('bootR', '-', (-1.9, 12, 0))]
boxes = []


def box(bone, mat, c, s, r=(0, 0, 0)):
    boxes.append((bone, mat, c, s, r))


def both(bone, mat, c, s, r=(0, 0, 0)):
    """On the left side, at +x, and its mirror on the right."""
    l, m = (bone + 'L', bone + 'R') if (bone + 'L') in [b[0] for b in BONES] else (bone, bone)
    box(l, mat, c, s, r)
    box(m, mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]))


# ======================================================================== the hood, with the crown of the phoenix
box('head', 'cloth', (0, 28.2, -4.75), (9.8, 9.4, 1.3))
box('head', 'cloth', (0, 32.9, -1), (10, 1.3, 8.4), (5, 0, 0))
both('head', 'cloth', (4.85, 28.4, -1.7), (1.2, 9, 6.2))
both('head', 'lining', (4.6, 27.6, 1.7), (.9, 7.4, .9), (0, 0, 2))
BONES += [('peak', 'head', (0, 32, -4.4)), ('peak2', 'peak', (0, 31.4, -8))]
box('peak', 'cloth', (0, 31.6, -6.2), (7, 3.6, 4.6), (-20, 0, 0))
box('peak2', 'cloth', (0, 29.8, -9.6), (4.4, 2.6, 4.4), (-34, 0, 0))
box('peak2', 'gold', (0, 28.2, -11.6), (1.7, 1.7, 1.7), (45, 0, 45))
# the diadem
box('head', 'gold', (0, 31.1, 4.55), (9.6, 1.3, 1))
both('head', 'gold', (5.2, 31.4, 1.3), (1, 1.5, 6.6), (6, 0, 0))
both('head', 'porcelain', (2.7, 32.5, 4.7), (4.6, 1.7, 1.1), (0, -10, 22))
both('head', 'gold', (1.15, 33.9, 5.2), (1, 4.6, 1), (0, 0, -24))
box('head', 'gold', (0, 32.1, 5.1), (2.9, 2.9, .9), (0, 0, 45))
box('head', 'fire', (0, 32.1, 5.6), (1.7, 1.7, .9), (0, 0, 45))
# feathers of the phoenix swept back from the temples
for x, y, z, length, tilt, out in ((5.9, 33.4, -.6, 7.2, -52, -14), (6.2, 31.2, -2.2, 6.2, -72, -20), (6.0, 29.2, -2.8, 4.8, -94, -24)):
    both('head', 'porcelain', (x, y, z), (.7, length, 1.6), (tilt, 0, out))
    s, c = math.sin(math.radians(tilt)), math.cos(math.radians(tilt))
    # the tip, further along the feather
    reach = length / 2 + .5
    both('head', 'gold', (x - reach * c * math.sin(math.radians(out)), y + reach * c, z + reach * s), (.8, 1.8, 1.1), (tilt, 0, out))
both('head', 'gold', (5.65, 30.7, 1.6), (1.3, 2.7, 2.7), (45, 0, 0))
both('head', 'fire', (6.1, 30.7, 1.6), (1.1, 1.5, 1.5), (45, 0, 0))
# the guards of the cheeks
both('head', 'porcelain', (4.95, 26.3, 2.5), (1.1, 5, 2.6), (-14, 0, -3))
both('head', 'gold', (5.0, 24.1, 3.5), (1.3, 1.2, 2.4), (-14, 0, -3))

# ======================================================================== the robe: plates of porcelain on a dark coat
box('body', 'under', (0, 18, 0), (8.7, 12.4, 4.7))
both('body', 'porcelain', (2.25, 21.3, 2.7), (4.3, 4.8, 1.5), (-5, 13, 5))
both('body', 'gold', (2.6, 18.7, 2.8), (4.7, .9, 1.3), (0, 13, 18))
both('body', 'porcelain', (1.9, 16.7, 2.45), (3.2, 2.2, 1.1), (0, 10, 12))
both('body', 'porcelain', (1.6, 14.6, 2.4), (2.6, 1.8, 1), (0, 10, 12))
both('body', 'cloth', (4.0, 16, 0), (1.4, 6.6, 5.2), (0, 0, 4))
# its heart: a stone of the earth in a frame of gold
box('body', 'gold', (0, 20.6, 3.5), (3.7, 3.7, 1), (0, 0, 45))
box('body', 'earth', (0, 20.6, 4), (2.2, 2.2, 1), (0, 0, 45))
for side in (1, -1): box('body', 'gold', (1.9 * side, 23.0, 3.1), (.9, 3.6, .9), (0, 0, -38 * side))
box('body', 'gold', (0, 17.4, 3.1), (.9, 3.4, .8))
# the back
both('body', 'porcelain', (2.2, 20.8, -2.8), (4.1, 5.6, 1.2), (0, -8, -4))
box('body', 'gold', (0, 19.4, -3.4), (1.2, 8.4, 1))
box('body', 'earth', (0, 22, -3.9), (1.5, 1.5, .8), (0, 0, 45))
# the high collar, open in front
box('body', 'cloth', (0, 25.7, -4.2), (9.6, 5.2, 1), (-14, 0, 0))
box('body', 'gold', (0, 28.2, -4.9), (10, .8, 1.3), (-14, 0, 0))
both('body', 'cloth', (5.3, 25, -1.6), (1, 4.2, 5.6), (0, 0, -16))
both('body', 'gold', (5.9, 27, -1.6), (1.2, .8, 6), (0, 0, -16))
both('body', 'gold', (3.6, 23.9, 1.8), (3.4, 1, 2.4), (0, 24, -12))
# shoulders: three blades one over another, the highest with a fin
both('arm', 'porcelain', (6.6, 24.2, 0), (6.4, 1.9, 6.6), (0, 0, -13))
both('arm', 'gold', (6.9, 23.1, 0), (6.9, .8, 7.1), (0, 0, -13))
both('arm', 'porcelain', (8.1, 21.9, 0), (3.6, 2, 6), (0, 0, -34))
both('arm', 'gold', (8.4, 20.9, 0), (3.6, .7, 6.4), (0, 0, -34))
both('arm', 'porcelain', (8.3, 19.6, 0), (2.4, 2, 5.2), (0, 0, -48))
both('arm', 'porcelain', (9.4, 26.3, -.6), (.8, 6.4, 3), (-16, 0, -34))
both('arm', 'gold', (11.3, 29.1, -1.5), (1.1, 1.6, 2.4), (-16, 0, -34))
both('arm', 'gold', (9.0, 25.4, 2.2), (1.1, 4.8, .9), (-16, 0, -34))
both('arm', 'gold', (6.9, 24.6, 3), (2.7, 2.7, 1.1), (0, 0, 32))
both('arm', 'earth', (6.9, 24.6, 3.5), (1.5, 1.5, .9), (0, 0, 32))
# sleeves and gauntlets
both('arm', 'under', (6, 18.6, 0), (4.6, 6.4, 4.6))
both('arm', 'gold', (6, 17.1, 0), (5.7, .8, 5.7))
both('arm', 'porcelain', (6, 14.7, 0), (5.2, 4.2, 5.2))
both('arm', 'gold', (6, 12.7, 0), (5.5, .7, 5.5))
both('arm', 'porcelain', (8.9, 16.3, -.7), (.9, 6.8, 3), (-24, 0, -10))
both('arm', 'gold', (9.6, 19.3, -2.2), (1, 1.6, 1.9), (-24, 0, -10))
both('arm', 'earth', (8.9, 14.6, .6), (.8, 1.5, 1.5), (45, 0, 0))
# the cape: two tails of four pieces each
for side, s in (('L', 1), ('R', -1)):
    n = 'cape' + side
    BONES += [(n + 'a', 'body', (2.6 * s, 23.4, -3.4)), (n + 'b', n + 'a', (2.9 * s, 18.4, -4)), (n + 'c', n + 'b', (3.2 * s, 13.4, -4.6)), (n + 'd', n + 'c', (3.5 * s, 8.4, -5.2))]
    box(n + 'a', 'cloth', (2.75 * s, 20.9, -4), (5, 5.6, .7), (6, 0, 3 * s))
    box(n + 'b', 'cloth', (3.1 * s, 15.9, -4.6), (5.4, 5.6, .7), (6, 0, 3 * s))
    box(n + 'c', 'cloth', (3.4 * s, 10.9, -5.2), (5.6, 5.6, .7), (6, 0, 3 * s))
    box(n + 'd', 'cloth', (3.8 * s, 6.4, -5.7), (5, 4.4, .7), (6, 0, 3 * s))
    box(n + 'd', 'gold', (3.9 * s, 4.1, -5.9), (5.2, .9, .9), (6, 0, 3 * s))
    box(n + 'd', 'lining', (4.5 * s, 2.6, -6), (3, 2.4, .6), (6, 0, 14 * s))

# ======================================================================== the leggings: a skirt of plates and the tide at the hips
box('waist', 'gold', (0, 12.5, 0), (9.6, 1.5, 5.7))
box('waist', 'cloth', (0, 13.7, 0), (9.2, 1.5, 5.2))
box('waist', 'gold', (0, 12.6, 3.1), (3.1, 3.1, .9), (0, 0, 45))
box('waist', 'water', (0, 12.6, 3.6), (1.9, 1.9, .9), (0, 0, 45))
BONES += [('tab', 'waist', (0, 12, 2.9)), ('tab2', 'tab', (0, 7.6, 3.3))]
box('tab', 'lining', (0, 9.4, 3.2), (3, 4.8, .6), (-3, 0, 0))
box('tab2', 'lining', (0, 5.6, 3.5), (3, 4.2, .6), (-3, 0, 0))
box('tab2', 'gold', (0, 3.4, 3.65), (3.3, .8, .8), (-3, 0, 0))
for side, s in (('L', 1), ('R', -1)):
    n = 'coat' + side
    BONES += [(n, 'waist', (3.9 * s, 12.2, -1.4)), (n + '2', n, (4.8 * s, 7.6, -2))]
    box(n, 'cloth', (4.6 * s, 9.6, -1.6), (.8, 5.6, 5.4), (0, 0, 8 * s))
    box(n + '2', 'cloth', (5.4 * s, 5.2, -2), (.8, 4.4, 5.4), (0, 0, 8 * s))
    box(n + '2', 'gold', (5.7 * s, 2.9, -2), (1, .8, 5.7), (0, 0, 8 * s))
both('leg', 'under', (2, 8.2, 0), (4.5, 7.8, 4.6))
both('leg', 'porcelain', (3.2, 9.9, 2.6), (3.5, 4.6, 1), (-6, 14, 8))
both('leg', 'gold', (3.6, 7.6, 2.8), (3.7, .8, 1.3), (-6, 14, 8))
both('leg', 'porcelain', (4.6, 10, .7), (1, 5, 3.6), (0, 0, 9))
both('leg', 'gold', (5.0, 7.5, .7), (1.2, .8, 3.9), (0, 0, 9))
both('leg', 'porcelain', (2, 6, 2.6), (3.6, 2.6, 1.3))
both('leg', 'gold', (2, 6.1, 3.2), (2.3, 2.3, .8), (0, 0, 45))
both('leg', 'water', (2, 6.1, 3.6), (1.3, 1.3, .7), (0, 0, 45))

# ======================================================================== the boots: greaves with the wings of the end at the ankle
both('boot', 'porcelain', (2, 2.9, -.1), (5.1, 4.6, 5.1))
both('boot', 'gold', (2, 5.2, -.1), (5.6, .8, 5.6))
both('boot', 'gold', (2, 3.3, 2.7), (1.3, 5, .9), (-4, 0, 0))
both('boot', 'porcelain', (2, 1, 1), (5, 1.9, 6.6))
both('boot', 'gold', (2, .9, 4.1), (3.4, 1.4, 1.3))
both('boot', 'gold', (4.8, 3.5, -.6), (.7, 2.4, 2.4), (45, 0, 0))
both('boot', 'ender', (5.1, 3.5, -.6), (.7, 1.4, 1.4), (45, 0, 0))
for y, z, length, tilt in ((5.2, -2.6, 5.2, -46), (3.6, -3.2, 4.2, -68), (2.2, -3.2, 3, -92)):
    both('boot', 'ender', (5.3, y, z), (.5, length, 1.4), (tilt, 0, -14))
both('boot', 'ender', (2, .25, 1), (5.3, .5, 6.9))

# ======================================================================== the four stones that float behind, one of each piece
for k, mat in enumerate(('fire', 'earth', 'water', 'ender')):
    BONES.append(('orb%d' % k, '-', (0, 0, 0)))
    box('orb%d' % k, mat, (0, 0, 0), (2, 2.8, 2), (0, 45, 0))
    for side in (1, -1):
        box('orb%d' % k, mat, (0, 1.9 * side, 0), (1.4, 1.2, 1.4), (0, 45, 0))
        box('orb%d' % k, mat, (0, 2.9 * side, 0), (.7, 1.2, .7), (0, 45, 0))
    box('orb%d' % k, 'gold', (0, 0, 0), (2.6, .6, 2.6), (0, 45, 0))

rnd = random.Random(7)
nprnd = np.random.default_rng(7)
SHINE = [(140, 140, 140), (168, 168, 168), (196, 196, 196), (222, 222, 222), (244, 244, 244), (255, 255, 255)]
PALETTE = {'porcelain': [(112, 122, 160), (150, 162, 198), (190, 201, 228), (220, 228, 244), (240, 244, 252), (255, 255, 255)],
           'cloth': [(12, 13, 34), (18, 20, 50), (25, 29, 70), (34, 41, 94), (48, 58, 124), (70, 84, 160)],
           'lining': [(58, 10, 52), (84, 14, 72), (112, 22, 92), (142, 34, 112), (176, 56, 136), (212, 92, 168)],
           'under': [(12, 11, 22), (18, 17, 32), (25, 24, 43), (33, 32, 56), (44, 43, 72), (60, 60, 94)],
           'gold': [(96, 54, 16), (146, 92, 26), (196, 136, 42), (232, 178, 64), (252, 216, 112), (255, 244, 190)],
           'core': SHINE, 'fire': SHINE, 'earth': SHINE, 'water': SHINE, 'ender': SHINE}


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    return np.asarray(g.resize((gw * cell, gh * cell), Image.BICUBIC))[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def paint(mat, w, h, face):
    """One face in flat shades, like cel animation."""
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    down = y / max(1, h - 1)
    if mat in ('cloth', 'lining'):
        v = 1.9 + .9 * np.sin(x * .9 + 1.6 * noise(w, h, 6) + rnd.uniform(0, 6)) + .8 * (.5 - down) + (.6 if face == 1 else 0)
    elif mat == 'porcelain':
        # a hard edge between light and shade, and one streak of light across
        v = 3.6 - 2.0 * (down + .25 * x / max(1, w) > .72) + 1.6 * (np.abs((x + y) % 13 - 3) < 1) + (.6 if face == 1 else -.8 if face == 0 else 0)
    elif mat == 'gold':
        v = 2.7 + 1.1 * (.5 - down) + 1.6 * ((x + y) % 9 < 2)
    elif mat == 'under':
        v = 1.8 + 1.0 * ((x + (y // 2)) % 4 == 0) + .8 * (.5 - down)
    else:
        v = 2.8 + 2.2 * ((x / max(1, w) + y * .6 / max(1, h)) % .6 < .25)
    if min(w, h) > 5 and mat in ('porcelain', 'cloth', 'under'):
        edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)) < 1
        v = np.where(edge, v + (1.2 if mat == 'porcelain' else .9), v)
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = np.array(PALETTE[mat], np.uint8)[level]
    if mat in ('cloth', 'lining') and h >= 8 and w >= 6 and face > 1:
        # stars sewn into the cloth, like a night sky
        for _ in range(max(1, w * h // 55)):
            sx, sy = rnd.randrange(1, w - 1), rnd.randrange(1, h - 1)
            colour[sy, sx] = (246, 226, 160) if rnd.random() < .5 else (170, 190, 250)
    return colour


# shelves: tallest first
faces = []
for i, (bone, mat, c, s, r) in enumerate(boxes):
    sx, sy, sz = s
    for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
        faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
body = np.zeros((SIZE, SIZE, 3), np.uint8)
place, same = {}, {}
x = y = 1
row = 0
for h, w, i, f in sorted(faces, reverse=True):
    # small faces of one kind share their place: that is what keeps the picture small
    key = (boxes[i][1], w, h, min(f, 2))
    if key in same:
        place[i, f] = same[key]
        continue
    if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
    assert y + h < SIZE, 'the texture is full'
    body[y - 1:y + h + 1, x - 1:x + w + 1] = np.pad(paint(boxes[i][1], w, h, f), ((1, 1), (1, 1), (0, 0)), 'edge')
    place[i, f] = same[key] = (x, y, w, h)
    x += w + 2
    row = max(row, h)
Image.fromarray(body, 'RGB').quantize(128, dither=Image.Dither.NONE).save(ASSETS + 'textures/guardian/archmage_armor.png', optimize=True)

with open(ASSETS + 'models/guardian/archmage.txt', 'w') as out:
    out.write('# written by tools/armor/archmage_armor.py\n')
    for name, parent, p in BONES: out.write('bone %s %s %g %g %g\n' % ((name, parent) + tuple(round(v, 3) for v in p)))
    for i, (bone, mat, c, s, r) in enumerate(boxes):
        numbers = [*c, *s, *r] + [n * READ for f in range(6) for n in place[i, f]]
        out.write('box %s %s %s\n' % (bone, MATERIAL[mat], ' '.join('%g' % round(n, 3) for n in numbers)))
print(len(boxes), 'boxes', len(BONES), 'bones; texture filled to', y + row)

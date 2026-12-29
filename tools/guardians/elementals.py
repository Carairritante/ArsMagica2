#!/usr/bin/env python3
"""The four elementals: writes their models (boxes on bones, and where each face is on the texture) and paints the textures.

Run from the root of the repository, with Pillow and numpy:  python3 tools/guardians/elementals.py
Units are 1/16 of a block, y up, the ground at 0, facing +z. Everything is drawn by code: nothing comes from another mod.
Each one has two pictures of the same places: the body, and what shines by itself even at night.
"""
import math, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ASSETS = 'src/main/resources/assets/arsmagica2/'
RES, SIZE = 2, 512

# material: how it is painted, six shades from dark to light, colour of its cracks or None
MATERIALS = {
    'rock': ('rock', [(58, 48, 42), (84, 71, 60), (112, 96, 80), (140, 122, 101), (168, 149, 124), (200, 182, 153)], None),
    'slate': ('rock', [(38, 40, 44), (55, 58, 63), (74, 78, 84), (95, 100, 106), (120, 126, 131), (152, 158, 160)], None),
    'moss': ('rock', [(38, 58, 24), (54, 82, 31), (73, 108, 39), (96, 136, 50), (123, 165, 66), (158, 196, 92)], None),
    'amber': ('glow', [(196, 92, 8), (226, 120, 14), (246, 152, 28), (255, 186, 56), (255, 218, 108), (255, 246, 190)], None),
    'basalt': ('rock', [(26, 20, 23), (40, 31, 34), (56, 44, 46), (74, 59, 59), (96, 78, 75), (126, 105, 98)], (255, 118, 22)),
    'lava': ('lava', [(176, 30, 4), (222, 58, 6), (250, 98, 12), (255, 146, 28), (255, 196, 66), (255, 244, 176)], None),
    'horn': ('rock', [(50, 30, 28), (78, 46, 38), (112, 68, 50), (150, 96, 66), (192, 134, 90), (232, 184, 130)], None),
    'water': ('water', [(10, 56, 128), (16, 84, 172), (26, 118, 208), (50, 156, 232), (104, 200, 248), (214, 246, 255)], None),
    'deep': ('water', [(7, 30, 80), (10, 44, 108), (14, 62, 138), (22, 84, 168), (40, 116, 198), (92, 172, 232)], None),
    'foam': ('water', [(150, 206, 232), (176, 222, 240), (200, 234, 246), (220, 243, 250), (238, 250, 254), (255, 255, 255)], None),
    'shell': ('rock', [(26, 44, 62), (38, 64, 84), (54, 88, 108), (74, 116, 134), (104, 148, 162), (150, 190, 196)], None),
    'gold': ('gold', [(74, 44, 14), (122, 78, 22), (176, 120, 34), (218, 164, 54), (246, 208, 98), (255, 240, 176)], None),
    'pearl': ('glow', [(70, 214, 230), (104, 230, 240), (146, 242, 248), (188, 250, 252), (224, 254, 255), (255, 255, 255)], None),
    'vinteum': ('crystal', [(32, 18, 70), (50, 28, 106), (72, 42, 146), (100, 64, 188), (138, 100, 224), (194, 164, 250)], (206, 120, 255)),
    'mana': ('glow', [(140, 40, 220), (170, 66, 240), (198, 100, 252), (218, 142, 255), (236, 188, 255), (255, 238, 255)], None),
    'eye': ('glow', [(255, 255, 255)] * 6, None)}

boxes, bones = [], []


def bone(name, parent, x, y, z): bones.append((name, parent, x, y, z))


def box(b, mat, c, s, r=(0, 0, 0)): boxes.append((b, mat, c, s, r))


def both(b, mat, c, s, r=(0, 0, 0)):
    """On both sides: L and R bones when the name asks for them with a star, the same bone otherwise."""
    box(b.replace('*', 'L'), mat, c, s, r)
    box(b.replace('*', 'R'), mat, (-c[0], c[1], c[2]), s, (r[0], -r[1], -r[2]))


def limbs(shoulder, elbow, hip=None, knee=None):
    for side, k in (('L', 1), ('R', -1)):
        bone('arm' + side, 'chest', k * shoulder[0], *shoulder[1:])
        bone('fore' + side, 'arm' + side, k * elbow[0], *elbow[1:])
        if hip:
            bone('leg' + side, 'hips', k * hip[0], *hip[1:])
            bone('shin' + side, 'leg' + side, k * knee[0], *knee[1:])


def earth():
    """A walking hill: all shoulders and fists, its head sunk between them, moss and amber on its back."""
    bone('hips', '-', 0, 20, 0), bone('chest', 'hips', 0, 24, 0), bone('head', 'chest', 0, 44, 8)
    limbs((16, 43, 1), (20, 27, 1), (8, 19, 0), (8.5, 10, 0))
    box('hips', 'slate', (0, 20, 0), (19, 8, 13))
    box('hips', 'rock', (0, 17, 5), (9, 8, 5), (8, 0, 0))
    box('chest', 'slate', (0, 27.5, 0), (21, 9, 14))
    box('chest', 'rock', (0, 39, 0), (32, 17, 19), (6, 0, 0))
    both('chest', 'rock', (8.5, 38, 8.6), (13, 13, 6), (-4, 14, 5))
    box('chest', 'amber', (0, 35.5, 10.6), (6.4, 6.4, 4), (0, 0, 45))
    both('chest', 'slate', (5, 31, 8), (8, 6, 5), (12, 8, -8))
    box('chest', 'slate', (0, 46, -8), (25, 13, 12), (-16, 0, 0))
    box('chest', 'moss', (0, 52, -7), (22, 3, 14), (-16, 0, 3))
    both('chest', 'moss', (11, 47.8, 3), (9, 2.4, 11), (6, 10, -8))
    box('chest', 'amber', (3, 57, -10), (4.4, 14, 4.4), (-24, 30, -10))
    box('chest', 'amber', (-5, 55, -11), (3.6, 11, 3.6), (-30, 10, 16))
    box('chest', 'amber', (9, 53, -11), (3, 9, 3), (-30, 40, -26))
    box('chest', 'slate', (-11, 53, -9), (5, 12, 5), (-22, 20, 20))
    box('head', 'rock', (0, 46, 12), (12, 10, 11))
    box('head', 'slate', (0, 50.4, 14.6), (14.4, 3.8, 9), (12, 0, 0))
    box('head', 'slate', (0, 41.6, 14), (13, 4, 11), (-6, 0, 0))
    both('head', 'rock', (4.6, 44.4, 19), (2.4, 4, 2), (0, 0, -6))
    both('head', 'eye', (3.1, 47.2, 17.6), (3.4, 1.7, .8), (0, 0, 10))
    box('head', 'moss', (0, 52.8, 12), (12, 1.8, 9), (10, 0, 0))
    both('arm*', 'rock', (22, 45, 0), (17, 15, 18), (0, 0, -10))
    both('arm*', 'slate', (25, 53, -1), (13, 5, 14), (0, 0, -20))
    both('arm*', 'moss', (23.5, 56, -1), (10, 1.8, 11), (0, 0, -20))
    both('arm*', 'slate', (31, 49, -3), (5, 13, 6), (-10, 0, -34))
    both('arm*', 'slate', (20.6, 32.5, .5), (10, 14, 11))
    both('fore*', 'amber', (20.6, 26.6, .5), (7, 4, 7), (0, 45, 0))
    both('fore*', 'rock', (22, 18.5, 1.6), (16, 14, 17))
    both('fore*', 'slate', (29.6, 20, 1), (4, 17, 11), (0, 0, -8))
    both('fore*', 'slate', (22, 24.6, 1.6), (17.4, 3.4, 18.4))
    both('fore*', 'rock', (22, 7.6, 2.4), (15, 9, 15))
    for k in (-1, 0, 1): both('fore*', 'slate', (22 + k * 5, 5.4, 9.4), (4.4, 7.4, 5), (-8, 0, 0))
    both('fore*', 'slate', (14, 8, 5), (4, 7, 6), (0, 0, 14))
    both('leg*', 'rock', (8.4, 14.6, 0), (12, 11, 13))
    both('shin*', 'slate', (8.8, 6, 0), (13, 11, 14))
    both('shin*', 'rock', (8.8, 8.4, 6.4), (9, 7, 4), (-8, 0, 0))
    both('shin*', 'rock', (8.8, 1.6, 2), (14.4, 3.2, 18))


def fire():
    """A furnace on legs: lava inside, plates of cooled stone over it, horns, claws. Its flames are drawn in the game."""
    bone('hips', '-', 0, 21, 0), bone('chest', 'hips', 0, 25, 0), bone('head', 'chest', 0, 45, 5)
    limbs((14, 42, 0), (19, 28, 0), (6.5, 20, 0), (7.5, 11, 0))
    box('hips', 'lava', (0, 21, 0), (13, 7, 9))
    box('hips', 'basalt', (0, 19, 3.6), (9, 9, 5), (6, 0, 0))
    both('hips', 'basalt', (7.4, 20, 0), (5, 9, 12), (0, 0, 12))
    box('chest', 'lava', (0, 30, 0), (14, 12, 10))
    box('chest', 'lava', (0, 39.5, .4), (23, 11, 13.6))
    for k in range(3): both('chest', 'basalt', (5.4 + k * .4, 27 + k * 3.7, 4.6), (8.6, 2.6, 4), (0, 16, -8))
    both('chest', 'basalt', (7.8, 41, 6), (13.6, 11, 5), (-8, 15, 10))
    box('chest', 'basalt', (0, 39, -6.4), (24, 14, 5), (8, 0, 0))
    box('chest', 'basalt', (0, 29, -5), (11, 12, 4))
    for k in range(4): box('chest', 'basalt', (0, 28 + k * 5.6, -9.6 - k * .9), (3.4, 5, 7), (-38, 0, 0))
    both('chest', 'basalt', (8, 47, 0), (13, 4.4, 14), (0, 0, -14))
    box('head', 'lava', (0, 50, 6), (9, 9, 9))
    box('head', 'basalt', (0, 54, 6), (11, 4, 11.4), (6, 0, 0))
    both('head', 'basalt', (5, 49.6, 6), (2.4, 9, 10))
    box('head', 'basalt', (0, 52, 11), (10, 2.4, 3), (18, 0, 0))
    box('head', 'basalt', (0, 45.6, 8.4), (10, 3.2, 8.4), (-10, 0, 0))
    both('head', 'basalt', (3, 47.6, 11.6), (1.6, 3.4, 1.4), (0, 0, 6))
    both('head', 'eye', (2.7, 50.2, 10.7), (3, 1.4, .7), (0, 0, 16))
    both('head', 'horn', (7, 55.6, 4), (4, 4, 5), (0, 0, -34))
    both('head', 'horn', (10, 59.4, 3), (3.2, 7, 3.6), (-8, 0, -24))
    both('head', 'horn', (11, 64.6, 2.6), (2, 6, 2.4), (8, 0, 10))
    both('arm*', 'basalt', (19, 45, 0), (13, 10, 14), (0, 0, -14))
    both('arm*', 'basalt', (23, 51, 0), (4.4, 9, 5), (0, 0, -30))
    both('arm*', 'basalt', (19.6, 50, -4), (3.4, 7, 4), (-20, 0, -12))
    both('arm*', 'lava', (18.4, 35, 0), (7, 13, 7), (0, 0, -4))
    both('arm*', 'basalt', (20.8, 35.4, 0), (4.4, 9, 8.6), (0, 0, -4))
    both('fore*', 'lava', (19.4, 20.4, 0), (8, 16, 8))
    both('fore*', 'basalt', (20.4, 20, .4), (11, 11.6, 11.6))
    both('fore*', 'basalt', (26, 24, -1), (3, 13, 7), (0, 0, -14))
    both('fore*', 'basalt', (19.8, 11, .6), (10, 6.4, 10.6))
    for k in (-1, 0, 1): both('fore*', 'horn', (19.8 + k * 3.6, 6.4, 4.4), (2.4, 7, 2.8), (-16, 0, k * 5))
    both('fore*', 'horn', (14.4, 8.4, 1.6), (2.4, 6, 2.8), (0, 0, 16))
    both('leg*', 'lava', (7, 15.6, 0), (7.6, 11, 8))
    both('leg*', 'basalt', (8, 15.8, 1), (9.4, 8, 10.4), (0, 0, -4))
    both('shin*', 'basalt', (7.8, 6.6, 0), (9.4, 10, 10))
    both('shin*', 'horn', (7.8, 11.4, 5), (4, 5, 3), (-20, 0, 0))
    both('shin*', 'basalt', (7.8, 1.5, 2), (11, 3, 14))
    for k in (-1, 0, 1): both('shin*', 'horn', (7.8 + k * 3.4, 1.2, 9.8), (2.2, 2.4, 3.4))


def water():
    """A wave that stood up: a spout instead of legs, shells and gold for armour, a crest that breaks over its back."""
    bone('hips', '-', 0, 24, 0)
    bone('spout1', 'hips', 0, 20, 0), bone('spout2', 'spout1', 0, 12, 0), bone('spout3', 'spout2', 0, 5, 0)
    bone('chest', 'hips', 0, 25, 0), bone('head', 'chest', 0, 46, 5), bone('orbit', 'hips', 0, 14, 0)
    limbs((15, 43, 0), (20, 28, 0))
    box('hips', 'deep', (0, 24, 0), (15, 8, 11))
    box('hips', 'gold', (0, 25.4, 0), (16.6, 2.4, 12.6))
    box('hips', 'pearl', (0, 25.2, 6.8), (4, 4, 2), (0, 0, 45))
    for i, (b, y, w) in enumerate((('spout1', 18, 17), ('spout1', 14, 15), ('spout2', 10.4, 13), ('spout2', 7, 15), ('spout3', 3.6, 20), ('spout3', 1.2, 27))):
        box(b, 'deep' if i % 2 else 'water', (0, y, 0), (w, 5, w), (0, 22 * i, 0))
        for a in range(4):
            t = math.radians(90 * a + 22 * i + 20)
            box(b, 'foam' if i > 3 else 'water', (math.sin(t) * w * .52, y + .6, math.cos(t) * w * .52), (w * .5, 2.6, 3), (0, 90 * a + 22 * i + 20, 14))
    box('chest', 'water', (0, 30.6, 0), (18, 9, 12))
    box('chest', 'water', (0, 40, 0), (29, 14, 17), (5, 0, 0))
    both('chest', 'deep', (7.2, 40, 7.4), (12.6, 10, 5), (-6, 12, 5))
    both('chest', 'shell', (8.4, 35, 6.6), (9, 4, 5), (8, 14, -14))
    box('chest', 'gold', (0, 38, 10), (8, 8, 3), (0, 0, 45))
    box('chest', 'pearl', (0, 38, 11), (5, 5, 3.4), (0, 0, 45))
    for k, (y, z, s, r) in enumerate(((44, -9, 11, -20), (50, -11, 10, 6), (55.4, -8.4, 8, 40), (57.6, -3.4, 6, 78))):
        box('chest', 'water' if k < 2 else 'foam', (0, y, z), (22 - k * 3, s, 4.6 - k * .6), (r, 0, 0))
        if k < 3: both('chest', 'deep' if k < 2 else 'foam', (12 - k, y - 1.6, z + 1.2), (6, s, 4), (r, -14, -16))
    box('head', 'water', (0, 50, 6), (11, 10, 11))
    box('head', 'shell', (0, 55, 5.6), (12.4, 3.4, 12), (5, 0, 0))
    box('head', 'gold', (0, 53.4, 11.4), (12.8, 1.8, 2.4), (8, 0, 0))
    box('head', 'shell', (0, 58, 3), (2.4, 8, 13), (-14, 0, 0))
    both('head', 'shell', (7.4, 51.6, 3), (2, 8, 9), (-20, -24, -10))
    both('head', 'eye', (2.9, 50.8, 11.6), (3.2, 1.6, .8), (0, 0, 12))
    box('head', 'deep', (0, 46.4, 9.4), (9.6, 4, 7), (-8, 0, 0))
    both('head', 'foam', (3.4, 43.6, 11), (2, 5, 2), (0, 0, 4))
    box('head', 'foam', (0, 42.8, 11.6), (2.6, 6, 2))
    both('arm*', 'shell', (20.4, 46.4, 0), (15, 11, 16), (0, 0, -14))
    both('arm*', 'gold', (21, 41.4, 0), (15.6, 2, 16.6), (0, 0, -14))
    both('arm*', 'shell', (25, 53, 0), (3.4, 9, 11), (0, 0, -34))
    both('arm*', 'water', (19.6, 34.4, 0), (9.4, 14, 9.4), (0, 0, -3))
    both('fore*', 'deep', (20.4, 27.4, 0), (8, 5, 8), (0, 45, 0))
    both('fore*', 'water', (21, 19.4, .6), (14, 13, 14))
    both('fore*', 'shell', (27, 21, 0), (3.6, 15, 11), (0, 0, -10))
    both('fore*', 'gold', (21, 14, .6), (14.8, 2.2, 14.8))
    both('fore*', 'water', (21, 9, 1.4), (12.4, 8.4, 12.4))
    for k in (-1, 0, 1): both('fore*', 'foam', (21 + k * 4.2, 5, 6), (3.4, 6.4, 4), (-14, 0, 0))
    both('fore*', 'foam', (14.6, 8, 3), (3.2, 6, 4), (0, 0, 14))
    for a in range(5):
        t = math.radians(72 * a)
        box('orbit', 'water', (math.sin(t) * 19, 14 + 3 * (a % 2), math.cos(t) * 19), (3.6, 3.6, 3.6), (35, 72 * a, 45))


def mana():
    """Shards of vinteum that raw mana holds together: nothing of it touches the rest."""
    bone('hips', '-', 0, 24, 0), bone('spine', 'hips', 0, 22, 0), bone('chest', 'hips', 0, 28, 0)
    bone('head', 'chest', 0, 48, 4), bone('orbit', 'hips', 0, 14, 0), bone('crown', 'chest', 0, 50, -8)
    limbs((16, 45, 0), (21, 29, 0))
    box('hips', 'vinteum', (0, 25, 0), (13, 6, 10))
    box('hips', 'gold', (0, 28.4, 0), (10, 1.6, 8))
    for y, w, h in ((18.6, 9, 7), (11.8, 6.4, 7), (5.4, 3.6, 7)): box('spine', 'vinteum', (0, y, 0), (w, h, w), (0, 45, 0))
    for y in (15.2, 8.6): box('spine', 'mana', (0, y, 0), (3, 3.4, 3), (0, 20, 0))
    box('chest', 'mana', (0, 39.4, 1), (10, 10, 10), (45, 0, 35))
    both('chest', 'vinteum', (9.4, 41, 4), (13, 16, 8), (-6, 18, 9))
    both('chest', 'gold', (4.6, 43, 8.8), (1.8, 14, 2), (-6, 18, 24))
    both('chest', 'vinteum', (7, 32, 2), (9, 7, 10), (0, 10, -14))
    box('chest', 'vinteum', (0, 41, -7), (22, 18, 6), (7, 0, 0))
    both('chest', 'vinteum', (8, 50.6, -1), (13, 4, 12), (0, 0, -16))
    for k, (x, h, r) in enumerate(((0, 19, 0), (8.4, 15, -20), (15, 11, -42))):
        for s in ((1, -1) if x else (1,)):
            box('crown', 'vinteum', (s * x, 57 - k * 2.2, -10), (4.4 - k * .4, h, 4.4 - k * .4), (-16, 45, s * r))
            box('crown', 'mana', (s * (x + (1.2 if x else 0)), 50.4 - k * 1.6, -9.4), (2.4, 4, 2.4), (-16, 45, s * r))
    box('head', 'vinteum', (0, 53, 5), (10.4, 11, 10.4), (0, 0, 0))
    box('head', 'vinteum', (0, 59.4, 4), (8, 8, 8), (-14, 45, 0))
    both('head', 'vinteum', (5.6, 53, 7), (3, 13, 9), (0, -14, 6))
    box('head', 'mana', (0, 53, 9.4), (7, 6, 2.6))
    both('head', 'eye', (2, 53.8, 10.8), (2.8, 1.6, .6), (0, 0, 14))
    box('head', 'gold', (0, 57.4, 9.8), (11, 1.8, 2.4), (10, 0, 0))
    box('head', 'vinteum', (0, 46.6, 8.4), (6, 5, 5), (20, 45, 0))
    both('arm*', 'vinteum', (22, 47.6, 0), (14, 12, 15), (0, 0, -16))
    both('arm*', 'gold', (22.6, 42, 0), (14.6, 1.8, 15.6), (0, 0, -16))
    both('arm*', 'vinteum', (26, 56, -1), (4.4, 13, 4.4), (0, 45, -26))
    both('arm*', 'vinteum', (30.6, 50, -1), (3.6, 10, 3.6), (0, 45, -48))
    both('arm*', 'mana', (20.6, 38, 0), (4, 4, 4), (45, 0, 35))
    both('arm*', 'vinteum', (20.8, 33, 0), (8, 6, 8), (0, 45, 0))
    both('fore*', 'mana', (21, 28, 0), (3.6, 3.6, 3.6), (45, 0, 35))
    both('fore*', 'vinteum', (21.6, 18.6, .6), (13, 15, 13))
    both('fore*', 'gold', (21.6, 24, .6), (13.8, 1.8, 13.8))
    both('fore*', 'vinteum', (28.4, 20, 0), (3.6, 19, 6), (0, 0, -10))
    both('fore*', 'mana', (21.6, 9.6, .8), (4.6, 4.6, 4.6), (45, 0, 35))
    for k in (-1, 0, 1): both('fore*', 'vinteum', (21.6 + k * 4.4, 5.4, 5 - abs(k)), (3.2, 9, 3.2), (-16, 45, k * 10))
    both('fore*', 'vinteum', (15, 8, 1), (3, 7, 3), (0, 45, 22))
    for a in range(6):
        t = math.radians(60 * a)
        box('orbit', 'vinteum' if a % 2 else 'mana', (math.sin(t) * 21, 14 + 4 * (a % 2), math.cos(t) * 21), (3.2 - a % 2 * -1.4, 8, 3.2 - a % 2 * -1.4), (0, 60 * a + 45, 16))


def noise(w, h, cell):
    gw, gh = w // cell + 3, h // cell + 3
    g = Image.fromarray((nprnd.random((gh, gw)) * 255).astype(np.uint8))
    return np.asarray(g.resize((gw * cell, gh * cell), Image.BICUBIC))[cell // 2:cell // 2 + h, cell // 2:cell // 2 + w] / 255.0


def paint(mat, w, h, face):
    """One face in flat shades, like cel animation: light from the top left, chipped edges. Gives the colours and what shines."""
    kind, shades, crack = MATERIALS[mat]
    x, y = np.meshgrid(np.arange(w), np.arange(h))
    top = .6 if face == 1 else -.7 if face == 0 else 0
    shine = np.zeros((h, w), bool)
    if kind == 'rock': v = 1.7 + 1.5 * (noise(w, h, 7) - .5) + 1.4 * (noise(w, h, 3) - .5) + 1.1 * (1 - y / max(1, h)) + top
    elif kind == 'gold': v = 2.4 + .9 * (1 - y / max(1, h)) + .8 * (noise(w, h, 4) - .5) + 1.6 * (np.abs((x + y) % 26 - 6) < 2)
    elif kind == 'lava':
        n = noise(w, h, 6) * .65 + noise(w, h, 3) * .35
        v = 1.2 + 7.5 * np.abs(n - .5) ** .8 + .8 * (y / max(1, h))
    elif kind == 'water':
        # bands that bend, the pale ones thin, as water is drawn
        wave = (y + 2.6 * np.sin(x * .33 + nprnd.random() * 6) + 3 * noise(w, h, 8)) % 11
        v = 1.8 + top + 1.0 * (1 - y / max(1, h)) + np.where(wave < 1.3, 2.2, np.where(wave < 4.2, .9, 0))
    elif kind == 'crystal':
        # facets: flat pieces cut by straight lines
        a, b = nprnd.uniform(.4, 1.2), nprnd.uniform(-1.2, -.4)
        v = 1.7 + top + ((y - a * x) > h * .35) * -.7 + ((y - b * x) < h * .9) * 1.0 + ((x + y * .5) % 19 < 2) * 1.4 + .5 * (noise(w, h, 5) - .5)
    else: v = 2.6 + 2.0 * ((x * 1.0 / w + y * .6 / h) % .55 < .22) + 1.0 * (noise(w, h, 5) - .5)
    if min(w, h) > 5 and kind != 'lava':
        chip = noise(w, h, 3) > (.30 if kind == 'rock' else 2)
        low, high = np.minimum(x, y), np.minimum(w - 1 - x, h - 1 - y)
        v = np.where((low < 1 + chip) & (low <= high), v + 1.4, v)
        v = np.where((high < 1 + chip) & (low > high), v - 1.4, v)
    if kind == 'rock' or crack:
        im = Image.new('L', (w, h), 0)
        if min(w, h) >= 8:
            d = ImageDraw.Draw(im)
            for _ in range(max(1, w * h // (260 if crack else 420))):
                px, py, a = rnd.uniform(0, w), rnd.uniform(0, h), rnd.uniform(0, math.tau)
                for step in range(rnd.randint(4, 8)):
                    a += rnd.uniform(-.9, .9)
                    qx, qy = px + math.cos(a) * rnd.uniform(2, 5), py + math.sin(a) * rnd.uniform(2, 5)
                    d.line([px, py, qx, qy], fill=255)
                    px, py = qx, qy
        line = np.asarray(im) > 0
        near = np.asarray(im.filter(ImageFilter.MaxFilter(3))) > 0
        v = np.where(near if crack else line, v - 1.5, v)
        if crack: shine = line
    level = np.clip(np.round(v), 0, 5).astype(int)
    colour = np.array(shades, np.float32)[level]
    if crack: colour = np.where(shine[..., None], np.array(crack, np.float32), colour)
    if kind in ('glow', 'lava'): shine[:] = True
    return np.clip(colour, 0, 255).astype(np.uint8), shine


def write(name, build):
    global rnd, nprnd
    rnd, nprnd = random.Random(name), np.random.default_rng(sum(map(ord, name)))
    boxes.clear(), bones.clear()
    build()
    body, light = np.zeros((SIZE, SIZE, 3), np.uint8), np.zeros((SIZE, SIZE, 4), np.uint8)
    faces = []
    for i, (_, _, _, (sx, sy, sz), _) in enumerate(boxes):
        for f, (w, h) in enumerate(((sx, sz), (sx, sz), (sx, sy), (sx, sy), (sz, sy), (sz, sy))):
            faces.append((max(1, round(h * RES)), max(1, round(w * RES)), i, f))
    place, x, y, row = {}, 1, 1, 0
    for h, w, i, f in sorted(faces, reverse=True):
        if x + w + 1 > SIZE: x, y, row = 1, y + row + 2, 0
        assert y + h < SIZE, 'the texture is full'
        colour, shine = paint(boxes[i][1], w, h, f)
        pad = lambda a, *more: np.pad(a, ((1, 1), (1, 1)) + more, 'edge')
        body[y - 1:y + h + 1, x - 1:x + w + 1] = pad(colour, (0, 0))
        light[y - 1:y + h + 1, x - 1:x + w + 1, :3] = pad(colour, (0, 0))
        light[y - 1:y + h + 1, x - 1:x + w + 1, 3] = pad(shine) * 255
        place[i, f] = (x, y, w, h)
        x += w + 2
        row = max(row, h)
    light[light[..., 3] == 0] = 0
    at = ASSETS + 'textures/mobs/elemental_' + name
    Image.fromarray(body, 'RGB').quantize(256, dither=0).save(at + '.png', optimize=True)
    Image.fromarray(light, 'RGBA').save(at + '_light.png', optimize=True)
    with open(ASSETS + 'models/guardian/elemental_%s.txt' % name, 'w') as out:
        out.write('# written by tools/guardians/elementals.py\n')
        for b in bones: out.write('bone %s %s %g %g %g\n' % b)
        for i, (b, mat, c, s, r) in enumerate(boxes):
            numbers = [*c, *s, *r] + [n for f in range(6) for n in place[i, f]]
            out.write('box %s stone %s\n' % (b, ' '.join('%g' % round(n, 3) for n in numbers)))
    print(name, len(boxes), 'boxes; texture filled to', y + row)


for name, build in (('earth', earth), ('fire', fire), ('water', water), ('mana', mana)): write(name, build)

#!/usr/bin/env python3
"""Writes the body of the Ender Guardian: boxes on bones, in the format of GuardianModel.

He has no texture of his own. His plates are the game's obsidian and his bones its end stone, one pixel to a unit, so
the numbers here are only where on that texture each side begins. The wings are drawn by EnderBody.

    python3 tools/guardians/ender_guardian.py
"""
import os
import random

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "resources", "assets", "arsmagica2", "models", "guardian", "ender.txt")
BLACK, BONE, VOID, CORE, EYE = "stone", "gold", "crystal", "core", "eye"
lines = []
chance = random.Random(490)


def bone(name, parent, x, y, z):
    lines.append("bone %s %s %g %g %g" % (name, parent or "-", x, y, z))


def box(on, material, x, y, z, w, h, d, rx=0, ry=0, rz=0):
    """Middle, size and turn. Units are sixteenths of a block; the ground is 0, and he looks along +z."""
    uv = []
    for a, b in ((w, d), (w, d), (w, h), (w, h), (d, h), (d, h)):
        uv += [chance.randrange(16) * 32, chance.randrange(16) * 32, a * 32, b * 32]
    lines.append("box %s %s %s" % (on, material, " ".join("%g" % round(n, 3) for n in [x, y, z, w, h, d, rx, ry, rz] + uv)))


def both(on, material, x, y, z, w, h, d, rx=0, ry=0, rz=0):
    """The same on his left, which is +x, and mirrored on his right."""
    box(on + "L", material, x, y, z, w, h, d, rx, ry, rz)
    box(on + "R", material, -x, y, z, w, h, d, rx, -ry, -rz)


def pair(on, material, x, y, z, w, h, d, rx=0, ry=0, rz=0):
    box(on, material, x, y, z, w, h, d, rx, ry, rz)
    box(on, material, -x, y, z, w, h, d, rx, -ry, -rz)


bone("hips", None, 0, 30, 0)
bone("chest", "hips", 0, 37, 0)
bone("neck", "chest", 0, 52, 0)
bone("head", "neck", 0, 55, 1.5)
bone("jaw", "head", 0, 56.4, 1.5)
for s, x in (("L", 1), ("R", -1)):
    bone("arm" + s, "chest", 9 * x, 50, 0)
    bone("fore" + s, "arm" + s, 10 * x, 36, 0)
    bone("hand" + s, "fore" + s, 10 * x, 21.5, 0)
    bone("leg" + s, "hips", 3.6 * x, 30, 0)
    bone("shin" + s, "leg" + s, 3.8 * x, 19, 1)
    bone("foot" + s, "shin" + s, 3.8 * x, 7, 0)
    bone("wing" + s, "chest", 3.5 * x, 49, -4)
bone("tail0", "hips", 0, 30.5, -2.5)
for i in range(1, 7):
    bone("tail%d" % i, "tail%d" % (i - 1), 0, 30.5, -2.5 - 5.5 * i)
for i in range(4):
    x = (-4.2, 4.2, -2.2, 2.2)[i]
    z = (1.2, 1.2, -2.6, -2.6)[i]
    bone("cloth%da" % i, "hips", x, 29, z)
    bone("cloth%db" % i, "cloth%da" % i, x, 21, z)
    bone("cloth%dc" % i, "cloth%db" % i, x, 13, z)

# hips and the bare spine
box("hips", BLACK, 0, 30, 0, 9, 3.6, 5.4)
pair("hips", BONE, 3.9, 31.8, 0.6, 3.4, 4.2, 5.8, 0, 0, -26)
box("hips", BLACK, 0, 28.2, 2.2, 3.4, 4.4, 1.6, -10)
for y in (33.4, 35.8, 38.2):
    box("hips" if y < 37 else "chest", BONE, 0, y, -1.2, 3, 1.7, 3)
    box("hips" if y < 37 else "chest", BLACK, 0, y, -3.4, 1.1, 1.1, 2.6, 28)

# the chest: a cage of ribs with the void in it
box("chest", BLACK, 0, 46, -3.1, 4.2, 14, 3, 4)
box("chest", VOID, 0, 45.2, 0.2, 8.6, 9.6, 5)
box("chest", CORE, 0, 45.4, 2.2, 3.4, 3.4, 2.2, 0, 0, 45)
for i, (y, w) in enumerate(((50.0, 7.6), (47.2, 7.9), (44.4, 7.3), (41.8, 6.0))):
    pair("chest", BONE, w - 0.6, y, -0.6, 1.2, 1.5, 6.6, 8, 0, 0)
    pair("chest", BONE, w - 2.6, y - 0.7, 3.3, 4.2, 1.4, 1.2, 0, 24, 10)
box("chest", BLACK, 0, 50.4, 3.6, 3, 3.4, 1.6, -8)
pair("chest", BLACK, 4.6, 51.9, 0.6, 7, 2.6, 6.6, 0, 0, -9)
for i, y in enumerate((50.4, 47.4, 44.4)):
    box("chest", BLACK, 0, y, -5.7, 1.3, 1.5, 4.4 - 0.6 * i, 34)

# shoulders with horns of their own
both("arm", BLACK, 10, 50.6, 0, 6.4, 5.2, 7, 0, 0, -14)
both("arm", BLACK, 12.4, 54, -0.6, 1.8, 6, 2.2, -8, 0, -28)
both("arm", BLACK, 12.9, 51.6, 2.2, 1.3, 4, 1.5, 24, 0, -46)
both("arm", BLACK, 12.9, 51.6, -2.8, 1.3, 4, 1.5, -28, 0, -46)
both("arm", BONE, 10, 43, 0, 2.6, 13, 2.8)
both("arm", BLACK, 10.5, 43.6, -0.2, 3.6, 7.4, 4, 0, 0, 2)
both("fore", BONE, 10, 36, 0, 3.4, 3, 3.6)
both("fore", BLACK, 10, 35.4, -3, 1.4, 1.5, 4.6, 30)
both("fore", BONE, 9.2, 29, 0, 1.4, 12.6, 1.6)
both("fore", BONE, 10.9, 29, 0, 1.4, 12.6, 1.6)
both("fore", BLACK, 10.4, 26.8, 0, 4.6, 8.4, 4.8, 0, 0, 1)
both("fore", BLACK, 12.9, 28.2, -0.8, 1.2, 1.4, 5.2, 36)
both("fore", BLACK, 12.7, 24.8, -0.8, 1.1, 1.3, 4.2, 36)
# hands made for tearing
both("hand", BLACK, 10, 20, 0, 3.8, 3.4, 4.6)
for i, z in enumerate((-1.9, 0, 1.9)):
    both("hand", BLACK, 10.8, 16.8, z, 1.3, 4.8, 1.3, -5 * (i - 1), 0, 10)
    both("hand", BONE, 10.8, 12.2, z * 1.25, 0.95, 5.6, 1.1, -7 * (i - 1), 0, -10)
both("hand", BLACK, 7.9, 18, 1.2, 1.2, 4, 1.3, -10, 0, -34)
both("hand", BONE, 7.1, 14.6, 1.7, 0.9, 4, 1.0, -10, 0, 8)

# legs: thighs, long shins, the feet of a bird of prey
both("leg", BLACK, 3.8, 25.6, 0.4, 4, 9, 4.6, 6)
both("leg", BONE, 3.8, 20.4, 0.9, 2.6, 5, 2.8, 6)
both("shin", BLACK, 3.8, 19, 1.8, 3.2, 3.2, 3.2, 10)
both("shin", BLACK, 3.8, 21, 3, 1.1, 4.4, 1.2, 14)
both("shin", BONE, 3.8, 13, 0.4, 2, 11.6, 2.2, -5)
both("shin", BLACK, 3.8, 14, 1.1, 2.8, 7, 2, -5)
both("foot", BLACK, 3.8, 6, 0.6, 2.8, 2.8, 4)
for x, ry in ((2.7, -14), (3.8, 0), (4.9, 14)):
    both("foot", BLACK, x, 4.2, 3.2, 1.1, 1.3, 4.6, 34, ry)
    both("foot", BONE, x + (x - 3.8) * 0.5, 2, 5.2, 0.8, 0.9, 3, 58, ry)
both("foot", BONE, 3.8, 4.6, -2.2, 0.9, 0.9, 3.4, -34)

# neck and head: a horned skull, black, with a jaw that opens
box("neck", BONE, 0, 53.4, 0.2, 2.8, 4, 2.8, 10)
box("neck", BLACK, 0, 53.4, -1.8, 1.2, 1.3, 2.8, 30)
box("head", BLACK, 0, 60.4, 1.5, 8, 6.4, 8.4)
box("head", BLACK, 0, 58, 5.6, 5.6, 2.6, 3.2, 8)
box("head", BLACK, 0, 64, 0.6, 5.4, 1.6, 6.4, -6)
pair("head", EYE, 2.3, 60.1, 5.5, 2.7, 1.15, 0.9, 0, 6, 20)
pair("head", BLACK, 2.4, 61.6, 5.8, 3.6, 1.1, 1.1, 0, 4, 22)
pair("head", BLACK, 4.1, 58.2, 2.4, 1.2, 3, 4.4, 10)
for x in (-1.9, -0.65, 0.65, 1.9):
    box("head", BONE, x, 56.3, 6.7, 0.75, 1.5, 0.7)
# the horns sweep back and up, one piece after another
pair("head", BLACK, 4.6, 63.4, 0.2, 3.2, 3, 3.4, 0, 0, -30)
pair("head", BLACK, 6.4, 65.6, -1.6, 2.3, 4.6, 2.5, -34, 0, -34)
pair("head", BLACK, 7.6, 68.9, -3.8, 1.7, 4.6, 1.8, -30, 0, -10)
pair("head", BONE, 7.6, 72.6, -5, 1.0, 4.2, 1.1, -12, 0, 10)
pair("head", BLACK, 2.2, 65.6, -1.8, 1.2, 4, 1.4, -40, 0, -8)
box("jaw", BLACK, 0, 55.4, 3.6, 5.8, 1.5, 6, 4)
pair("jaw", BLACK, 2.8, 56.2, 0.8, 1, 2.6, 2.4)
box("jaw", BLACK, 0, 53.8, 6, 1.4, 2.6, 1.2, -18)
for x in (-2.2, -1.1, 0, 1.1, 2.2):
    box("jaw", BONE, x, 56.6, 6.1, 0.6, 1.2, 0.6)

# the tail
for i in range(7):
    s = 3.6 - 0.4 * i
    z = -2.5 - 5.5 * i - 2.75
    box("tail%d" % i, BLACK if i % 2 == 0 else BONE, 0, 30.5, z, s, s, 5.8)
    box("tail%d" % i, BLACK, 0, 30.5 + s * 0.5 + 0.7, z - 0.6, 0.9, 2.4, 1.6, -36)
box("tail6", BONE, 0, 30.5, -45, 1.1, 1.3, 7)
pair("tail6", BLACK, 1.5, 30.5, -42.6, 0.8, 1.1, 5, 0, 30)

# strips of the night itself, that hang from his hips
for i in range(4):
    x = (-4.2, 4.2, -2.2, 2.2)[i]
    z = (1.2, 1.2, -2.6, -2.6)[i]
    for j, (y, w) in enumerate(((25, 4.4), (17, 3.8), (9.4, 2.6))):
        box("cloth%d%s" % (i, "abc"[j]), VOID, x, y, z, w, 8.4 if j < 2 else 7.6, 0.5)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", newline="\n") as f:
    f.write("# written by tools/guardians/ender_guardian.py\n" + "\n".join(lines) + "\n")
print(sum(l.startswith("box") for l in lines), "boxes")

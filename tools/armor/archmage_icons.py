#!/usr/bin/env python3
"""The four 16x16 icons of the Archmage armour, in the colours of its model.  Run from the root of the repository, with Pillow."""
from PIL import Image

OUT = 'src/main/resources/assets/arsmagica2/textures/items/%s_archmage.png'
INK = {'#': (22, 16, 40), 'w': (246, 243, 236), 'v': (201, 196, 214), 'g': (255, 208, 84), 'd': (190, 122, 34), 'n': (38, 34, 92), 'b': (70, 66, 150),
       'm': (196, 44, 120), 'f': (255, 112, 40), 'e': (92, 214, 96), 'a': (72, 190, 255), 'p': (196, 96, 255), 's': (232, 236, 255)}
ART = {
    'helmet': """
.......##.......
......#gg#......
..#..#gffg#..#..
.#g#.#gffg#.#g#.
.#gg##gffg##gg#.
..#dgggggggggd#.
..#wwvggggvwww#.
.#wwnnnddnnnvww#
.#wwnb####nnvww#
.#wn########nvw#
.#wn#aa##aa#nvw#
.#wv########vvw#
..#wn######nvw#.
..#gmn####nmgd#.
...##mmnnmm##...
.....######.....""",
    'chest': """
..##........##..
.#gg##....##gg#.
#gwwwg####gwwwd#
#wwvwwgnngwwvww#
#gdddwwggwwdddd#
.##ndwwggwwdn##.
.#w#gwgeegwg#w#.
.#g#wgeeeegw#g#.
.#w#vwgeegwv#w#.
.#g##ggddgg##g#.
..#.#nwggwn#.#..
....#bnggnb#....
...#mnngdnnm#...
...#mnsggnnm#...
..#gmnnddnnmg#..
..############..""",
    'legs': """
................
...##########...
..#gggaaaaggg#..
..#ddgaaaagdd#..
..#wwggaaggww#..
.#wwvnngdnnvww#.
.#wvvnsggnnvvw#.
.#gdnnngdnnndg#.
.#mnnb#gg#bnnm#.
.#mnnn#dd#nnnm#.
.#wwvb#..#bvww#.
.#gggn#..#nggg#.
.#wwvn#..#nvww#.
.#wvvn#..#nvvw#.
.#gddg#..#gddg#.
..####....####..""",
    'boots': """
................
.####......####.
#gggg#....#gggg#
#wwvn#....#nvww#
#gddn#....#nddg#
#wvvn#....#nvvw#
#wwvb##..##bvww#
#wggppp##pppggw#
#wwvpsp##pspvww#
#wvvnpp##ppnvvw#
#gddnn####nnddg#
#wwwvng##gnvwww#
#wwwwvg##gvwwww#
#ggggdd##ddgggg#
.######..######.
................"""}

for name, art in ART.items():
    rows = art.strip('\n').split('\n')
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.':
                im.putpixel((x, y), INK[c] + (255,))
    im.quantize(32).save(OUT % name, optimize=True)

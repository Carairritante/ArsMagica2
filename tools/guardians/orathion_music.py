#!/usr/bin/env python3
"""The music of Orathion's scenes: two calm pieces by Rafael Krux, cut on their own bars so that a chord falls where the scene turns.
Both are in the public domain (CC0 1.0); where they come from and how to check them is in music.md.

`Nostalgic Piano` has a bar of 4 seconds, 80 ticks, and is the player's: what they stand to lose, and what is left at the end.
`Shining Stars` has a bar of 4.807 seconds, 96 ticks, and is his place: its strings come in at bar 8, when he does.
Bars are counted from 0. Ticks are the scene's (20 a second): change them only together with the `score` of the scene.

usage: orathion_music.py <folder with the two mp3> [name ...]    (writes assets/arsmagica2/sounds/orathion/score)
needs: ffmpeg, numpy, scipy"""
import os
import subprocess
import sys
import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/orathion/score')
PIANO, STARS = ('Nostalgic Piano', .34, 4.0), ('Shining Stars', .45, 4.807)
LOUD = -19.0  # LUFS, near enough: behind everything else

# name: piece, bar it starts with, tick of the scene's cue that bar falls on, tick it is over, ticks it takes to come in and to go away
PIECES = {
    'call': (PIANO, 0, 6, 510, 0, 70),
    # the strings of bar 8 on tick 366, where he is there; bar 9 on 462, where the last plate of him closes
    'arrival': (STARS, 8, 366, 583, 60, 50),
    # his line is said over nothing; the piano comes in when the player looks at their world, and bar 24 would be the shield's
    'fall': (PIANO, 16, 62, 702, 0, 8),
    # three times the same two chords: it can go round for as long as they hold
    'hold': (PIANO, 24, 0, 480, 0, 0),
    'saved': (PIANO, 30, 0, 160, 0, 60),
    # four bars, the strings left to ring in the silence of the pieces, and the way home when the blast is over
    'cut': [(PIANO, 26, 48, 368, 0, 0), (PIANO, 30, 456, 536, 0, 40)],
    # its own last bars: the last chord on tick 440
    'ending': (PIANO, 42, 40, 545, 0, 60),
    'lost': (PIANO, 46, 0, 150, 0, 40),
}


def heard(folder, piece):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', os.path.join(folder, piece[0] + '.mp3'), '-ac', '2', '-ar', str(RATE), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, '<f4').reshape(-1, 2).astype(float)


def onset(x, piece, bar):
    """Where a bar really starts, looked for around where it should: a hand is never exact."""
    at = piece[1] + bar * piece[2]
    a = int((at - .16) * RATE)
    y = np.abs(np.diff(x[max(0, a):a + int(.34 * RATE)].mean(1), prepend=0))
    n = 220
    e = y[:len(y) // n * n].reshape(-1, n).mean(1) + 1e-6
    rise = np.array([e[i:i + 4].mean() / e[max(0, i - 6):i].mean() if i >= 3 else 0 for i in range(len(e) - 4)])
    return max(0, max(0, a) + (int(rise.argmax()) - 1) * n)


def loudness(x):
    y = sosfilt(butter(2, 120, 'high', fs=RATE, output='sos'), x, axis=0)
    n = int(.4 * RATE)
    e = np.array([(y[i:i + n] ** 2).mean() for i in range(0, len(y) - n, n // 4)])
    e = e[e > e.max() * .01]
    return 10 * np.log10(e.mean() * 2) - .7


def hall(x):
    """A little room, so that what is cut rings on."""
    n = int(2.6 * RATE)
    t = np.arange(n) / RATE
    room = np.random.default_rng(3).standard_normal((n, 2)) * np.exp(-t / .55)[:, None]
    room = sosfilt(butter(1, [220, 3800], 'band', fs=RATE, output='sos'), room, axis=0)
    room /= np.sqrt((room ** 2).sum(0))
    return x + .16 * np.stack([fftconvolve(x[:, c], room[:, c])[:len(x)] for c in (0, 1)], 1)


def cut(folder, parts, loop):
    end = max(p[3] for p in parts)
    out = np.zeros((int((end / 20 + (0 if loop else .1)) * RATE), 2))
    for piece, bar, tick, over, fade_in, fade_out in parts:
        x = heard(folder, piece)
        first = onset(x, piece, bar)
        start = max(0, first - int(tick / 20 * RATE)) if fade_in else first
        at = int(tick / 20 * RATE) - (first - start)
        n = int(over / 20 * RATE) - at
        y = x[start:start + n].copy()
        for ticks, side in ((max(fade_in, .3), slice(None)), (max(fade_out, .6), slice(None, None, -1))):
            if loop: break
            m = int(ticks / 20 * RATE)
            y[side][:m] *= np.sin(np.linspace(0, np.pi / 2, m))[:, None] ** 2
        out[at:at + len(y)] += y
        if loop:
            # the end runs into the beginning over 40 ms, both on the breath before a chord
            last, m = onset(x, piece, bar + round((over - tick) / 20 / piece[2])), int(.04 * RATE)
            out = x[first:last].copy()
            w = np.linspace(0, 1, m)[:, None]
            out[-m:] = out[-m:] * (1 - w) + x[first - m:first] * w
    if loop:
        twice = hall(np.concatenate([out, out]))
        return twice[len(out):]
    return hall(out)


def main():
    folder, names = sys.argv[1], sys.argv[2:]
    for name, parts in PIECES.items():
        if names and name not in names: continue
        x = cut(folder, parts if isinstance(parts, list) else [parts], name == 'hold')
        x *= 10 ** ((LOUD - loudness(x)) / 20)
        top = np.abs(x).max()
        if top > .8: x = np.where(np.abs(x) > .5, np.sign(x) * (.5 + .4 * np.tanh((np.abs(x) - .5) / .4)), x)
        path = os.path.join(OUT, name + '.ogg')
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                        '-c:a', 'libvorbis', '-q:a', '2', path], input=x.astype('<f4').tobytes(), check=True)
        print('%-8s %6.2f s  peak %.2f  %d KB' % (name, len(x) / RATE, top, os.path.getsize(path) // 1024))


main()

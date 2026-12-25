#!/usr/bin/env python3
"""Synthesises the Nature Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
His voice is wood that groans, leaves in the wind and a blade of steel, with a choir of dryads far behind.

usage: nature_sounds.py   (writes assets/arsmagica2/sounds/guardian/nature/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/nature')
rnd = np.random.default_rng(41)


def T(s): return np.arange(int(s * RATE)) / RATE


def noise(s, low, high, slope=0.0):
    """Noise between two frequencies; a slope above 0 is darker."""
    n = int(s * RATE)
    f = np.fft.rfftfreq(n, 1 / RATE)
    spec = np.fft.rfft(rnd.standard_normal(n))
    gain = 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4) / np.maximum(f, 30) ** slope
    x = np.fft.irfft(spec * gain, n)
    return x / np.abs(x).max()


def tone(f, phase=0.0):
    return np.sin(2 * np.pi * np.cumsum(f) / RATE + phase)


def env(t, attack, decay): return np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / decay)


def put(into, sound, at, gain=1.0):
    i = int(at * RATE)
    n = min(len(sound), len(into) - i)
    if n > 0: into[i:i + n] += sound[:n] * gain


def boom(s, start=95, end=32, drop=0.09, decay=0.5):
    t = T(s)
    return tone(end + (start - end) * np.exp(-t / drop)) * env(t, .003, decay)


def glass(f, s=.9, decay=.25):
    """A thin glass that is struck: partials that do not agree."""
    t = T(s)
    return sum(tone(np.full(len(t), min(f * r, 15000)), r) * env(t, .001, decay / r ** .7) * g for r, g in ((1, 1), (2.76, .5), (5.4, .25), (8.9, .1)))


def splinters(s, count, low=1800, high=6500, tight=2.2):
    x = np.zeros(int(s * RATE))
    for _ in range(count): put(x, glass(rnd.uniform(low, high), .4, .07), s * .85 * rnd.random() ** tight, rnd.uniform(.1, .5))
    return x


def leaves(s, count, bright=1.0):
    """Many dry leaves: short breaths of high noise, never together."""
    x = np.zeros(int(s * RATE))
    for _ in range(count):
        d = rnd.uniform(.03, .13)
        t = T(d)
        put(x, noise(d, 1800 * bright, 9000) * np.sin(np.pi * np.minimum(1, t / d)) ** 2, s * .92 * rnd.random(), rnd.uniform(.15, .8))
    return x


def creak(s, a, b, rough=34):
    """Wood that bends: little slips of a rubbed fibre, each one a knock on a hollow trunk."""
    x = np.zeros(int(s * RATE))
    at = 0.0
    while at < s - .05:
        k = at / s
        f = a * (b / a) ** k * rnd.uniform(.93, 1.07)
        t = T(.05)
        put(x, sum(tone(np.full(len(t), f * r)) * env(t, .0008, .010 / r ** .5) * g for r, g in ((1, 1), (2.3, .55), (3.9, .3), (6.1, .15))), at, rnd.uniform(.5, 1) * np.sin(np.pi * min(1, k * .9 + .08)))
        at += 1 / (rough * (1 + 1.4 * k) * rnd.uniform(.6, 1.5))
    return x


def crackle(s, count, tight=2.0):
    """Roots and twigs that snap."""
    x = np.zeros(int(s * RATE))
    for _ in range(count):
        t = T(.06)
        f = rnd.uniform(300, 1500)
        put(x, noise(.06, f, f * 5) * env(t, .0006, .009) + .5 * tone(np.full(len(t), f)) * env(t, .0006, .012), s * .9 * rnd.random() ** tight, rnd.uniform(.2, 1))
    return x


def steel(f, s=1.0, decay=.3):
    """A long blade that rings."""
    t = T(s)
    return sum(tone(np.full(len(t), min(f * r, 15000)), r) * env(t, .0012, decay / r ** .5) * g for r, g in ((1, 1), (1.51, .7), (2.27, .6), (3.43, .45), (4.9, .3), (7.1, .2)))


def choir(s, notes, open_=lambda k: k):
    """Voices with no words."""
    t = T(s)
    k = t / s
    x = np.zeros(len(t))
    for f, g in notes:
        for d in (-.006, 0, .007):
            p = 2 * np.pi * np.cumsum(f * (1 + d) * (1 + .004 * np.sin(2 * np.pi * 5.3 * t + f + d * 900))) / RATE
            x += g * sum(np.sin(p * n) * np.exp(-((f * n - 480 - 500 * open_(k)) / 420) ** 2) + .25 * np.sin(p * n) / n ** 1.6 for n in range(1, 9))
    return x / np.abs(x).max()


def sweep(s, a, b, wide=.5, power=1.0):
    """Noise whose pitch goes from a to b."""
    t = T(s)
    k = (t / s) ** power
    f = a * (b / a) ** k
    p = 2 * np.pi * np.cumsum(f) / RATE
    slow = noise(s, 1, max(30, min(a, b) * wide * .5))
    quad = noise(s, 1, max(30, min(a, b) * wide * .5))
    x = slow * np.cos(p) + quad * np.sin(p)
    return x / np.abs(x).max()


def room(x, seconds=1.1, wet=.28):
    n = int(seconds * RATE)
    tail = noise(seconds, 90, 2400, .3) * np.exp(-np.arange(n) / RATE / (seconds * .28))
    size = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(tail, size), size)
    y /= np.abs(y).max() + 1e-9
    out = np.concatenate([x, np.zeros(n)])
    return out + wet * np.abs(x).max() * y


def save(name, x, drive=1.6, peak=.95):
    x = np.tanh(x / np.abs(x).max() * drive)
    x *= peak / np.abs(x).max()
    fade = min(len(x), int(.08 * RATE))
    x[-fade:] *= np.linspace(1, 0, fade)
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '1', os.path.join(OUT, name + '.ogg')], input=(x * 32767).astype('<i2').tobytes(), check=True)


def sweep_():
    x = np.zeros(int(.8 * RATE))
    put(x, sweep(.34, 700, 4200, .7, .7) * np.sin(np.pi * (T(.34) / .34) ** .7) ** 2, 0, 1.0)
    put(x, steel(1240, .6, .14), .07, .28)
    put(x, boom(.35, 150, 55, .05, .1), .06, .6)
    put(x, leaves(.5, 22), .1, .5)
    save('sweep', room(x, .5, .2), 1.7, .9)


def crescent():
    x = np.zeros(int(1.2 * RATE))
    put(x, sweep(.9, 2600, 420, .7) * env(T(.9), .01, .35), 0, .9)
    put(x, boom(.8, 130, 38, .08, .28), 0, .9)
    put(x, crackle(.9, 40, 1.0), .03, .5)
    save('crescent', room(x, .6, .22), 1.8, .9)


def throw():
    x = np.zeros(int(.9 * RATE))
    put(x, sweep(.4, 300, 3200, .7) * env(T(.4), .05, .16), 0, .9)
    put(x, steel(880, .8, .25), .04, .4)
    save('throw', room(x, .6, .22), 1.6, .9)


def whirl():
    """One turn of something long and heavy."""
    s = .55
    t = T(s)
    x = noise(s, 180, 2600, .2) * np.sin(np.pi * t / s) ** 2 * (.7 + .3 * np.sin(2 * np.pi * 9 * t))
    x += .5 * sweep(s, 500, 1500, .5) * np.sin(np.pi * t / s) ** 3
    save('whirl', room(x, .3, .15), 1.4, .85)


def clang():
    x = np.zeros(int(1.6 * RATE))
    put(x, steel(523, 1.5, .5), 0, .8)
    put(x, steel(784, 1.2, .35), .004, .5)
    put(x, noise(.15, 600, 9000) * env(T(.15), .001, .03), 0, .9)
    put(x, boom(.8, 170, 45, .05, .2), 0, 1.0)
    save('clang', room(x, .9, .28), 1.9, .92)


def grow():
    x = np.zeros(int(1.0 * RATE))
    put(x, creak(.8, 190, 420, 46), 0, .8)
    put(x, leaves(.8, 34, 1.2), .1, .6)
    for i, f in enumerate((587.3, 740, 880, 1174.7)): put(x, glass(f, .6, .16), .2 + .07 * i, .16)
    save('grow', room(x, .6, .25), 1.4, .85)


def ground():
    x = np.zeros(int(1.4 * RATE))
    put(x, noise(1.2, 30, 260) * np.sin(np.pi * T(1.2) / 1.2), 0, 1.0)
    put(x, crackle(1.1, 60, 1.0), .05, .55)
    put(x, boom(.7, 80, 30, .1, .25), 0, .9)
    save('ground', room(x, .5, .2), 1.7, .9)


def root():
    x = np.zeros(int(.9 * RATE))
    put(x, boom(.6, 160, 42, .05, .18), 0, 1.0)
    put(x, crackle(.5, 34, 2.4), 0, 1.0)
    put(x, noise(.25, 200, 3500) * env(T(.25), .001, .06), 0, .7)
    save('root', room(x, .4, .2), 1.9, .92)


def bloom():
    s = 2.0
    x = np.zeros(int(s * RATE))
    put(x, boom(1.2, 110, 36, .1, .4), 0, .9)
    put(x, choir(1.8, ((293.7, .5), (440, .45), (587.3, .35), (740, .25))) * env(T(1.8), .08, .7), 0, .9)
    put(x, leaves(1.2, 60, 1.2), .05, .5)
    for i, f in enumerate((587.3, 740, 880, 1108.7, 1480)): put(x, glass(f, 1.2, .35), .08 + .09 * i, .25)
    save('bloom', room(x, 1.2, .35), 1.6, .9)


def free():
    """The voice of one dryad, and she is gone."""
    s = 1.7
    t = T(s)
    x = choir(s, ((587.3, .6), (880, .4), (1174.7, .2))) * np.sin(np.pi * np.minimum(1, t / s) ** .5) ** 1.5
    for i, f in enumerate((880, 1108.7, 1318.5, 1760)): put(x, glass(f, 1.0, .3), .05 + .1 * i, .28)
    put(x, leaves(1.0, 30, 1.3), .1, .3)
    save('free', room(x, 1.2, .4), 1.2, .85)


def leaves_():
    x = np.zeros(int(.6 * RATE))
    put(x, leaves(.45, 34), 0, 1.0)
    put(x, boom(.2, 150, 80, .04, .05), 0, .4)
    save('leaves', room(x, .3, .15), 1.3, .8)


def harvest():
    """Silence, one very long blade, and the field falls."""
    s = 3.0
    x = np.zeros(int(s * RATE))
    put(x, sweep(.45, 9000, 500, .6) * env(T(.45), .002, .15), 0, 1.0)
    put(x, steel(660, 2.4, .8), 0, .5)
    put(x, steel(990, 1.8, .5), .01, .3)
    put(x, boom(2.2, 150, 26, .09, .7), .06, 1.4)
    put(x, noise(1.0, 60, 4000, .2) * env(T(1.0), .002, .25), .06, .9)
    put(x, crackle(1.6, 90, 1.6), .08, .6)
    put(x, leaves(2.4, 120), .3, .5)
    save('harvest', room(x, 1.6, .35), 2.1)


def block():
    x = np.zeros(int(.6 * RATE))
    put(x, steel(392, .5, .09), 0, .5)
    put(x, creak(.12, 260, 200, 90), 0, .7)
    put(x, boom(.35, 190, 70, .03, .08), 0, 1.0)
    put(x, noise(.08, 500, 5000) * env(T(.08), .001, .015), 0, .8)
    save('block', room(x, .3, .18), 1.7, .88)


def shatter():
    x = np.zeros(int(2.0 * RATE))
    put(x, noise(.4, 250, 9000) * env(T(.4), .001, .09), 0, 1.0)
    put(x, boom(1.4, 140, 32, .09, .4), 0, 1.1)
    put(x, crackle(1.4, 90, 2.6), 0, 1.0)
    put(x, steel(466, 1.6, .45), .005, .4)
    put(x, splinters(1.2, 30, 1400, 5000), .02, .5)
    save('shatter', room(x, 1.1, .3), 2.0)


def stagger():
    s = 1.8
    x = np.zeros(int(s * RATE))
    put(x, creak(1.4, 210, 70, 40), 0, 1.0)
    put(x, boom(1.0, 95, 28, .12, .35), .25, 1.1)
    put(x, choir(1.4, ((146.8, .5), (174.6, .4)), lambda k: 1 - k) * env(T(1.4), .02, .5), 0, .6)
    put(x, leaves(1.4, 40), .2, .4)
    save('stagger', room(x, .8, .26), 1.7, .9)


def charge():
    x = np.zeros(int(1.1 * RATE))
    put(x, sweep(.8, 160, 1500, .8) * env(T(.8), .04, .35), 0, 1.0)
    put(x, boom(.7, 90, 34, .1, .25), 0, 1.0)
    for i in range(5): put(x, boom(.2, 130, 60, .03, .05), .12 * i, .7)
    put(x, creak(.6, 120, 240, 50), 0, .4)
    save('charge', room(x, .5, .2), 1.8, .9)


def gather():
    s = 2.7
    t = T(s)
    k = t / s
    x = choir(s, ((98, .5), (146.8, .45), (233.1, .35), (293.7, .3))) * k ** 1.3
    x += sweep(s, 160, 3600, .7, 1.4) * .5 * k ** 2
    x += creak(s, 90, 300, 30) * .5 * np.sin(np.pi * k) + leaves(s, 160) * .5 * k
    save('gather', x * np.minimum(1, (s - t) / .06), 1.5, .92)


def open_():
    """The bud bursts: wood, wind, and all of them at once."""
    s = 2.8
    x = np.zeros(int(s * RATE))
    put(x, boom(2.2, 130, 28, .1, .7), 0, 1.3)
    put(x, noise(.6, 100, 6000) * env(T(.6), .001, .12), 0, .9)
    put(x, crackle(1.2, 80, 2.6), 0, .8)
    put(x, choir(2.6, ((146.8, .5), (220, .5), (293.7, .4), (370, .35), (587.3, .25)), lambda k: 1 - k) * env(T(2.6), .02, .8), 0, 1.1)
    put(x, leaves(2.2, 140), .1, .5)
    save('open', room(x, 1.5, .35), 2.0)


def rise():
    """The bud opens at 98 ticks: 4.9 s."""
    s = 5.7
    t = T(s)
    x = np.zeros(int(s * RATE))
    swell = np.clip(t / 4.6, 0, 1) ** 1.3 * np.clip((4.86 - t) / .06, 0, 1)
    put(x, choir(s, ((73.4, .5), (110, .5), (146.8, .4), (185, .3), (293.7, .2))) * (.18 + .82 * swell) * np.minimum(1, t / .5) * np.clip((s - t) / .8, 0, 1), 0, .9)
    for i in range(5): put(x, glass(587.3 * 2 ** ((0, 4, 7, 12, 16)[i] / 12), 1.4, .4), .15 + .25 * i, .3)
    put(x, creak(3.4, 60, 190, 26), 1.0, .9)
    put(x, noise(3.6, 28, 170) * np.sin(np.pi * T(3.6) / 3.6), .9, .8)
    put(x, crackle(3.2, 90, 1.0), 1.1, .35)
    put(x, sweep(1.2, 220, 5200, .6) * (T(1.2) / 1.2) ** 2.4, 3.65, .7)
    save('rise', room(x, 1.0, .3), 1.6, .9)


def dying():
    """150 ticks: the wood groans, winter, silence; at 116 ticks (5.8 s) spring, all at once."""
    s = 8.4
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, creak(2.4, 230, 60, 34), 0, 1.0)
    put(x, leaves(3.2, 110), .5, .5)
    put(x, noise(4.6, 350, 1400, .2) * np.sin(np.pi * T(4.6) / 4.6) ** 2 * (.6 + .4 * np.sin(2 * np.pi * .7 * T(4.6))), .8, .35)
    put(x, sweep(1.3, 260, 6000, .6) * (T(1.3) / 1.3) ** 2.5, 4.45, .7)
    put(x, boom(1.8, 110, 28, .14, .7), 5.8, 1.3)
    put(x, choir(2.5, ((293.7, .5), (370, .4), (440, .45), (587.3, .4), (880, .25))) * env(T(2.5), .03, 1.0), 5.8, 1.1)
    for i, f in enumerate((587.3, 740, 880, 1174.7, 1480, 1760)): put(x, glass(f, 1.5, .5), 5.85 + i * .09, .28)
    save('dying', room(x, 1.6, .34), 1.7)


for make in (sweep_, crescent, throw, whirl, clang, grow, ground, root, bloom, free, leaves_, harvest, block, shatter, stagger, charge, gather, open_, rise, dying): make()

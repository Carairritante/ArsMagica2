#!/usr/bin/env python3
"""Synthesises the Arcane Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
His voice is glass, paper and a choir with no words, over the low thud of a heavy book.

usage: arcane_sounds.py   (writes assets/arsmagica2/sounds/guardian/arcane/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/arcane')
rnd = np.random.default_rng(23)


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


def paper(s=.12):
    """A page that turns."""
    t = T(s)
    return noise(s, 1200, 7500) * np.sin(np.pi * np.minimum(1, t / s)) ** 1.5 * (.6 + .4 * np.sin(2 * np.pi * 38 * t))


def pages(s, count):
    x = np.zeros(int(s * RATE))
    for _ in range(count): put(x, paper(rnd.uniform(.06, .17)), s * .9 * rnd.random(), rnd.uniform(.2, .7))
    return x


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


def seal():
    x = np.zeros(int(1.0 * RATE))
    for i, f in enumerate((622, 932, 1245, 1865)): put(x, glass(f, .8, .22), i * .045, .5)
    put(x, sweep(.4, 400, 2600) * np.sin(np.pi * T(.4) / .4) ** 2, 0, .35)
    save('seal', room(x, .9, .35), 1.2, .8)


def lance():
    x = np.zeros(int(.7 * RATE))
    put(x, sweep(.35, 5200, 700) * env(T(.35), .004, .1), 0, .9)
    put(x, glass(1480, .6, .12), 0, .5)
    put(x, boom(.3, 240, 80, .03, .09), 0, .5)
    save('lance', room(x, .5, .2), 1.7, .9)


def hit():
    x = np.zeros(int(.6 * RATE))
    put(x, noise(.2, 300, 6000) * env(T(.2), .001, .04), 0, .8)
    put(x, boom(.4, 170, 60, .04, .12), 0, .8)
    put(x, splinters(.5, 12), 0, .7)
    save('hit', room(x, .4, .2), 1.8, .9)


def rune():
    x = np.zeros(int(.8 * RATE))
    put(x, sweep(.3, 900, 3800, .4) * np.sin(np.pi * T(.3) / .3) ** 2, 0, .5)
    put(x, glass(988, .7, .16), .02, .5)
    put(x, glass(1397, .7, .16), .09, .4)
    save('rune', room(x, .6, .3), 1.2, .8)


def cut():
    """The air is cut: silence, a very thin blade, and then the weight of it."""
    x = np.zeros(int(1.5 * RATE))
    put(x, sweep(.22, 9000, 1800, .5) * env(T(.22), .002, .07), 0, 1.0)
    put(x, glass(2637, 1.1, .32), 0, .45)
    put(x, glass(3520, .9, .25), .012, .3)
    put(x, boom(1.1, 150, 34, .06, .3), .05, 1.0)
    put(x, noise(.5, 120, 2600) * env(T(.5), .002, .1), .05, .6)
    save('cut', room(x, .9, .25), 2.0)


def counter():
    """The eye opens and waits: a chord that holds its breath."""
    s = 2.6
    t = T(s)
    x = choir(s, ((220, .5), (311.1, .5), (440, .35), (622.3, .25))) * np.minimum(1, t / .25) * np.minimum(1, (s - t) / .5)
    x *= .75 + .25 * np.sin(2 * np.pi * 7 * t)
    put(x, sweep(.5, 200, 1800) * np.sin(np.pi * T(.5) / .5) ** 2, 0, .6)
    put(x, glass(1865, 1.2, .5), .22, .4)
    save('counter', room(x, 1.0, .3), 1.3, .9)


def countered():
    x = np.zeros(int(1.6 * RATE))
    y = np.zeros(int(.35 * RATE))
    put(y, sweep(.35, 2600, 300), 0, 1)
    put(x, y * (T(.35) / .35) ** 2, 0, .7)
    put(x, boom(1.1, 120, 30, .08, .4), .33, 1.2)
    put(x, splinters(1.0, 40, 1200, 5200), .33, .9)
    put(x, noise(.4, 150, 5000) * env(T(.4), .001, .07), .33, .8)
    save('countered', room(x, .9, .28), 2.1)


def veil():
    x = np.zeros(int(.7 * RATE))
    put(x, sweep(.42, 500, 5200, .7) * np.sin(np.pi * (T(.42) / .42) ** 1.6) ** 2, 0, .9)
    put(x, pages(.35, 9), .1, .6)
    put(x, boom(.25, 90, 50, .05, .08), .3, .7)
    save('veil', room(x, .5, .22), 1.4, .85)


def burst():
    x = np.zeros(int(1.1 * RATE))
    put(x, boom(.9, 140, 40, .07, .28), 0, 1.1)
    put(x, sweep(.5, 500, 4200, .7) * env(T(.5), .01, .14), 0, .7)
    put(x, splinters(.7, 16), .03, .5)
    save('burst', room(x, .7, .25), 1.9, .9)


def crack():
    x = np.zeros(int(.7 * RATE))
    for i in range(4): put(x, glass(rnd.uniform(1500, 3600), .5, .1), .018 * i, .7 - .1 * i)
    put(x, noise(.12, 900, 8000) * env(T(.12), .001, .02), 0, .7)
    save('crack', room(x, .5, .22), 1.6, .85)


def shatter():
    s = 2.2
    x = np.zeros(int(s * RATE))
    put(x, noise(.35, 500, 11000) * env(T(.35), .001, .07), 0, 1.1)
    put(x, boom(1.4, 130, 34, .09, .4), 0, 1.0)
    put(x, splinters(2.0, 110, 1400, 7500), 0, 1.0)
    for f in (1174.7, 1661.2, 2349.3): put(x, glass(f, 1.5, .5), .01, .3)
    save('shatter', room(x, 1.4, .35), 2.0)


def drank():
    s = 1.2
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, sweep(.6, 3600, 260, .6) * np.sin(np.pi * (T(.6) / .6) ** .8) ** 2, 0, .9)
    put(x, choir(.8, ((392, .5), (523.3, .5), (784, .3))) * np.sin(np.pi * T(.8) / .8) ** 2, .35, .6)
    save('drank', room(x, .8, .3), 1.3, .85)


def stagger():
    s = 1.8
    t = T(s)
    x = choir(s, ((233.1, .5), (277.2, .4), (349.2, .3)), lambda k: 1 - k)
    x = np.interp(np.cumsum(1 - .45 * t / s) / RATE, t, x) * np.exp(-t / .7)
    put(x, boom(1.0, 100, 30, .1, .35), 0, 1.0)
    put(x, pages(1.0, 16), .1, .5)
    save('stagger', room(x, .9, .28), 1.6, .9)


def gather():
    s = 2.4
    t = T(s)
    k = t / s
    x = choir(s, ((110, .5), (164.8, .45), (220, .4), (329.6, .3))) * k ** 1.2
    x += sweep(s, 180, 4200, .6, 1.4) * .5 * k ** 2
    x += .3 * tone(55 * 2 ** (1.5 * k ** 2)) * k
    for i in range(16): put(x, glass(660 * 2 ** (i / 9), .35, .08), s * (i / 16) ** .7, .07 + .012 * i)
    save('gather', x * np.minimum(1, (s - t) / .06), 1.5, .92)


def open_():
    """The book opens: the first word is said."""
    s = 2.8
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, boom(2.2, 130, 29, .1, .7), 0, 1.3)
    put(x, noise(.5, 120, 7000) * env(T(.5), .001, .1), 0, .9)
    put(x, choir(2.6, ((146.8, .5), (220, .5), (293.7, .4), (440, .35), (587.3, .25)), lambda k: 1 - k) * env(T(2.6), .02, .8), 0, 1.2)
    put(x, pages(2.0, 60), .05, .6)
    for i, f in enumerate((587.3, 880, 1174.7, 1760)): put(x, glass(f, 1.6, .5), .05 + .06 * i, .25)
    save('open', room(x, 1.6, .35), 2.0)


def rise():
    s = 5.4
    t = T(s)
    x = np.zeros(int(s * RATE))
    swell = np.clip(t / 4.3, 0, 1) ** 1.3 * np.clip((4.55 - t) / .06, 0, 1)
    put(x, choir(s, ((73.4, .5), (110, .5), (146.8, .4), (220, .3), (293.7, .2))) * (.18 + .82 * swell) * np.minimum(1, t / .5) * np.clip((s - t) / .8, 0, 1), 0, .9)
    # a ring closes every seven ticks
    for i in range(6):
        put(x, glass(440 * 2 ** (i * 2 / 12), 1.0, .3), .5 + .35 * i, .32)
        put(x, boom(.4, 110, 55, .04, .1), .5 + .35 * i, .4)
    put(x, pages(3.0, 120), 1.2, .55)
    put(x, sweep(1.2, 220, 5200, .6) * (T(1.2) / 1.2) ** 2.4, 3.3, .7)
    save('rise', room(x, 1.0, .3), 1.6, .9)


def domain():
    """Everything is drawn in, and the world is somewhere else."""
    s = 3.6
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, boom(3.2, 95, 24, .25, 1.1), 0, 1.5)
    put(x, noise(1.2, 60, 5000, .3) * env(T(1.2), .001, .3), 0, .9)
    put(x, sweep(2.2, 3800, 90, .7, .6) * env(T(2.2), .01, .7), 0, .7)
    put(x, choir(3.4, ((98, .5), (146.8, .5), (185, .4), (277.2, .35), (392, .25))) * env(T(3.4), .25, 1.3), 0, 1.1)
    for i in range(12): put(x, glass(523.3 * 2 ** (rnd.integers(0, 24) / 12), 1.2, .4), .5 + .2 * i, .09)
    save('domain', room(x, 2.0, .4), 2.0)


def beam():
    s = 3.0
    t = T(s)
    hold = np.minimum(1, t / .015) * np.clip((s - .12 - t) / .3, 0, 1)
    x = np.zeros(int(s * RATE))
    f = 82.4 * (1 + .01 * np.sin(2 * np.pi * 11 * t))
    saw = sum(tone(f * n) / n ** .75 for n in range(1, 30))
    x += saw / np.abs(saw).max() * hold * (.8 + .2 * np.sin(2 * np.pi * 23 * t)) * .8
    x += noise(s, 400, 6500) * hold * .45
    x += choir(s, ((164.8, .5), (247, .5), (329.6, .4), (493.9, .3))) * hold * .7
    put(x, boom(1.5, 150, 30, .08, .5), 0, 1.4)
    save('beam', room(x, .8, .22), 2.2)


def dying():
    """128 ticks: three seals break, the book gives up its pages, all is drawn in, and goes at 5.4 s."""
    s = 7.0
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, choir(1.6, ((233.1, .5), (277.2, .5), (349.2, .4)), lambda k: 1 - k) * env(T(1.6), .03, .6), 0, .8)
    hold = np.clip((t - 1.2) / 2.2, 0, 1) * np.clip((5.36 - t) / .06, 0, 1)
    x += choir(s, ((146.8, .5), (185, .4), (220, .4), (293.7, .35), (440, .25))) * hold * .8
    put(x, pages(3.2, 130), 2.2, .6)
    put(x, sweep(1.1, 260, 6500, .6) * (T(1.1) / 1.1) ** 2.5, 4.3, .8)
    put(x, boom(1.6, 110, 26, .14, .7), 5.4, 1.4)
    put(x, splinters(1.4, 60, 1600, 7000), 5.4, .8)
    for i, f in enumerate((587.3, 740, 880, 1174.7, 1480)): put(x, glass(f, 1.5, .5), 5.45 + i * .07, .25)
    save('dying', room(x, 1.6, .32), 1.7)


for make in (seal, lance, hit, rune, cut, counter, countered, veil, burst, crack, shatter, drank, stagger, gather, open_, rise, domain, beam, dying): make()

#!/usr/bin/env python3
"""Synthesises the Air Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
Its voice is wind that whistles through something hollow, with small bells of porcelain in it.

usage: air_sounds.py   (writes assets/arsmagica2/sounds/guardian/air/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/air')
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


def env(t, attack, decay): return np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / decay)


def hump(s, peak=.5, sharp=2.0):
    """Swells and dies away, highest at a share of its time."""
    k = T(s) / s
    return np.where(k < peak, np.sin(np.pi / 2 * k / peak), np.cos(np.pi / 2 * (k - peak) / (1 - peak))) ** sharp


def put(into, sound, at, gain=1.0):
    i = int(at * RATE)
    n = min(len(sound), len(into) - i)
    if n > 0: into[i:i + n] += sound[:n] * gain


def boom(s, start=95, end=32, drop=0.09, decay=0.5):
    t = T(s)
    return np.sin(2 * np.pi * np.cumsum(end + (start - end) * np.exp(-t / drop)) / RATE) * env(t, .003, decay)


def bell(f, s=.9, decay=.25):
    """Thin porcelain that is struck."""
    t = T(s)
    return sum(np.sin(2 * np.pi * min(f * r, 15000) * t + r) * env(t, .001, decay / r ** .8) * g for r, g in ((1, 1), (2.32, .45), (4.25, .2), (6.6, .1)))


def wind(f, wide=.35):
    """Noise around a pitch that is given for every sample: air that is in a hurry."""
    s = len(f) / RATE
    p = 2 * np.pi * np.cumsum(f) / RATE
    slow, quad = noise(s, 1, max(25, f.min() * wide)), noise(s, 1, max(25, f.min() * wide))
    x = slow * np.cos(p) + quad * np.sin(p)
    return x / np.abs(x).max()


def sweep(s, a, b, wide=.5, power=1.0): return wind(a * (b / a) ** ((T(s) / s) ** power), wide)


def howl(s, f, move=.25, rate=.9):
    """The wind in a chimney: a whistle that wanders, over its own breath."""
    t = T(s)
    bend = f * (1 + move * np.sin(2 * np.pi * rate * t + 1) + .4 * move * np.sin(2 * np.pi * rate * 2.7 * t))
    return wind(bend, .06) * .8 + wind(bend * 2.02, .1) * .25 + noise(s, 150, 2200, .4) * .5


def room(x, seconds=1.1, wet=.28):
    n = int(seconds * RATE)
    tail = noise(seconds, 90, 3200, .3) * np.exp(-np.arange(n) / RATE / (seconds * .28))
    size = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(tail, size), size)
    y /= np.abs(y).max() + 1e-9
    return np.concatenate([x, np.zeros(n)]) + wet * np.abs(x).max() * y


def save(name, x, drive=1.6, peak=.95):
    x = np.tanh(x / np.abs(x).max() * drive)
    x *= peak / np.abs(x).max()
    fade = min(len(x), int(.08 * RATE))
    x[-fade:] *= np.linspace(1, 0, fade)
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-c:a', 'libvorbis', '-q:a', '1', os.path.join(OUT, name + '.ogg')], input=(x * 32767).astype('<i2').tobytes(), check=True)


def of(s): return np.zeros(int(s * RATE))


def gust():
    x = of(.8)
    put(x, sweep(.6, 1500, 320, .8) * hump(.6, .15), 0, 1)
    put(x, noise(.5, 200, 3000) * hump(.5, .2), 0, .5)
    put(x, boom(.3, 120, 60, .04, .09), 0, .5)
    save('gust', room(x, .5, .2), 1.6, .9)


def whirl():
    """Around and around, coming nearer each time."""
    s = 1.7
    t = T(s)
    x = wind(520 + 260 * np.sin(2 * np.pi * 3.4 * t), .3) * (.55 + .45 * np.sin(2 * np.pi * 3.4 * t)) * hump(s, .3, 1.2)
    put(x, noise(s, 200, 1800, .3) * hump(s, .3), 0, .4)
    save('whirl', room(x, .5, .2), 1.4, .85)


def blade():
    x = of(.6)
    put(x, sweep(.32, 6200, 1100, .5) * env(T(.32), .006, .09), 0, 1)
    put(x, bell(2093, .5, .12), 0, .28)
    put(x, sweep(.2, 700, 2400) * hump(.2, .8), 0, .4)
    save('blade', room(x, .45, .2), 1.6, .9)


def draw():
    """A blade that is half out of its sheath, and all the air that waits for it."""
    x = of(.75)
    put(x, sweep(.6, 500, 3600, .4, 1.6) * hump(.6, .85), 0, .9)
    put(x, bell(2794, .7, .2), .02, .4)
    save('draw', room(x, .5, .25), 1.3, .85)


def step():
    x = of(.5)
    put(x, sweep(.28, 700, 5600, .8) * hump(.28, .3), 0, 1)
    put(x, boom(.3, 160, 60, .03, .08), 0, .8)
    save('step', room(x, .5, .2), 1.7, .9)


def cut():
    x = of(1.4)
    put(x, sweep(.24, 9500, 1700, .5) * env(T(.24), .002, .07), 0, 1)
    put(x, bell(2637, 1.0, .3), 0, .4)
    put(x, bell(3951, .9, .22), .015, .25)
    put(x, sweep(.5, 1800, 350, .8) * hump(.5, .1), .05, .6)
    put(x, boom(.9, 140, 38, .06, .24), .04, .9)
    save('cut', room(x, .8, .25), 2.0)


def spin():
    """Seven seconds of a hurricane that turns faster and faster."""
    s = 7.2
    t = T(s)
    k = t / s
    turns = 2 * np.pi * np.cumsum(1.6 + 3.2 * k) / RATE
    x = wind((300 + 420 * k) * (1 + .3 * np.sin(turns)), .3) * (.6 + .4 * np.sin(turns))
    x += .8 * howl(s, 610, .2, .5) * (.4 + .6 * k)
    x += .7 * noise(s, 60, 700, .4) * (.7 + .3 * np.sin(turns + 1))
    save('spin', x * np.minimum(1, t / 1.0) * np.minimum(1, (s - t) / .25) * (.55 + .45 * k), 1.6, .92)


def burst():
    x = of(1.9)
    put(x, boom(1.4, 130, 30, .09, .45), 0, 1.1)
    put(x, sweep(1.1, 3200, 240, .9) * hump(1.1, .06), 0, 1)
    put(x, noise(.4, 300, 9000) * env(T(.4), .001, .08), 0, .8)
    save('burst', room(x, 1.2, .3), 2.1)


def soar():
    x = of(1.2)
    put(x, sweep(.9, 260, 4200, .7, .8) * hump(.9, .4), 0, 1)
    put(x, boom(.5, 60, 130, .2, .16), 0, .6)
    for i, f in enumerate((784, 1175, 1568)): put(x, bell(f, .7, .2), .06 * i, .22)
    save('soar', room(x, .8, .25), 1.5, .9)


def dive():
    """A falcon's cry, and it falls."""
    s = .75
    t = T(s)
    x = of(1.0)
    f = 3400 * np.exp(-t * 1.4) * (1 + .02 * np.sin(2 * np.pi * 31 * t))
    cry = sum(np.sin(2 * np.pi * np.cumsum(f * n) / RATE) / n ** 1.4 for n in (1, 2, 3)) * hump(s, .12, 1)
    put(x, cry * (.75 + .25 * noise(s, 100, 900)), 0, .45)
    put(x, sweep(.9, 900, 3600, .6, 1.5) * hump(.9, .85), 0, .9)
    save('dive', room(x, .4, .25), 1.5, .92)


def storm():
    """Nine seconds and a half inside of it."""
    s = 9.4
    t = T(s)
    slow = .75 + .25 * np.sin(2 * np.pi * .43 * t)
    x = 1.1 * noise(s, 40, 420, .5) * slow + .8 * howl(s, 430, .3, .37) + .5 * howl(s, 830, .22, .61) * (1.4 - slow)
    x += .45 * noise(s, 900, 5000) * (.5 + .5 * np.sin(2 * np.pi * .43 * t + 2))
    for at in (1.5, 4.1, 6.9): put(x, noise(1.6, 30, 260, .3) * env(T(1.6), .03, .5), at, 1.3)
    save('storm', x * np.minimum(1, t / 1.4) * np.minimum(1, (s - t) / .5), 1.6, .92)


def feather():
    x = of(.6)
    put(x, bell(1661, .5, .13), 0, .7)
    put(x, bell(2489, .4, .09), .03, .4)
    put(x, sweep(.25, 2600, 1000) * hump(.25, .2), 0, .45)
    save('feather', room(x, .5, .28), 1.3, .85)


def rise():
    """Four seconds and a bit: the clouds come, turn, and close."""
    s = 4.15
    t = T(s)
    k = t / s
    turns = 2 * np.pi * np.cumsum(.8 + 4 * k ** 2) / RATE
    x = noise(s, 50, 600, .4) * (.4 + .6 * k) + howl(s, 390, .3, .5) * (.4 + .5 * k)
    x += .9 * wind((240 + 900 * k ** 2) * (1 + .25 * np.sin(turns)), .3) * k * (.6 + .4 * np.sin(turns))
    for i, f in enumerate((523, 587, 784, 880, 1047, 1175, 1568, 1760)): put(x, bell(f, 1.2, .35), 2.0 + .19 * i, .28)
    save('rise', x * np.minimum(1, t / .5) * np.minimum(1, (s - t) / .05), 1.5, .92)


def open_():
    s = 2.6
    x = of(s)
    put(x, boom(2.0, 125, 33, .1, .6), 0, 1)
    put(x, sweep(1.8, 4200, 260, .9, .7) * hump(1.8, .04), 0, .9)
    for i, f in enumerate((392, 587, 784, 1175, 1568)): put(x, bell(f, 2.4, .9), .015 * i, .4)
    put(x, howl(2.4, 520, .15, .8) * hump(2.4, .15), 0, .5)
    save('open', room(x, 1.4, .35), 1.9)


def dying():
    """The last breath of the wind: it falls in pitch, holds, and rises for the last time."""
    s = 5.4
    t = T(s)
    k = t / s
    f = 760 * np.where(k < .5, 1 - 1.1 * k, .45 + 1.4 * np.maximum(0, k - .5) ** 1.5)
    x = (wind(f, .06) + .4 * wind(f * 2.02, .1)) * (.35 + .65 * k) + .5 * noise(s, 80, 900, .4) * (.3 + .7 * k)
    for i, n in enumerate((1568, 1318, 1175, 1047, 880, 784, 659, 587)): put(x, bell(n, 1.4, .45), 1.0 + .3 * i, .3)
    save('dying', x * np.minimum(1, t / .3) * np.minimum(1, (s - t) / .1), 1.5, .92)


for make in (gust, whirl, blade, draw, step, cut, spin, burst, soar, dive, storm, feather, rise, open_, dying): make()

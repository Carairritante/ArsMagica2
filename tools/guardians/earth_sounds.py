#!/usr/bin/env python3
"""Synthesises the Earth Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.

usage: earth_sounds.py   (writes assets/arsmagica2/sounds/guardian/earth/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/earth')
rnd = np.random.default_rng(11)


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


def rock(s=.16, high=2600):
    """One stone against another."""
    t = T(s)
    f = rnd.uniform(180, 520)
    return (noise(s, 150, high) * .8 + tone(np.full(len(t), f)) * .35 + tone(np.full(len(t), f * 2.71)) * .2) * env(t, .001, s * .22)


def rubble(s, count, fade=1.0, high=2600):
    x = np.zeros(int(s * RATE))
    for _ in range(count):
        at = s * .92 * rnd.random() ** 1.7
        put(x, rock(rnd.uniform(.05, .2), high), at, rnd.uniform(.15, .8) * (1 - fade * at / s))
    return x


def rumble(s, low=28, high=140): return noise(s, low, high, .6)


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
                    '-c:a', 'libvorbis', '-q:a', '4', os.path.join(OUT, name + '.ogg')], input=(x * 32767).astype('<i2').tobytes(), check=True)


def impact():
    x = np.zeros(int(1.7 * RATE))
    put(x, boom(1.6), 0, 1.2)
    put(x, noise(.25, 60, 3500) * env(T(.25), .001, .05), 0, .9)
    put(x, rumble(1.5) * env(T(1.5), .01, .45), 0, .7)
    put(x, rubble(1.5, 34), .06, .55)
    save('impact', room(x, .9, .22), 2.2)


def crack():
    x = np.zeros(int(.95 * RATE))
    for i in range(9): put(x, rock(.12, 5200), .02 + .035 * i * rnd.uniform(.6, 1.3), 1 - i * .08)
    put(x, noise(.6, 200, 5200) * env(T(.6), .002, .09), 0, .8)
    put(x, boom(.7, 130, 48, .05, .2), 0, .7)
    save('crack', room(x, .6, .2), 1.8)


def whoosh():
    t = T(.62)
    k = t / t[-1]
    x = noise(.62, 90, 420) * np.sin(np.pi * k ** .8) ** 2 + noise(.62, 380, 1500) * np.sin(np.pi * k ** .65) ** 4 * .55
    save('whoosh', x, 1.2, .8)


def rise():
    s = 5.2
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, rumble(s, 26, 170) * np.minimum(1, t / .6) * (1 - .7 * np.maximum(0, (t - 4) / 1.2)) * (.8 + .2 * np.sin(2 * np.pi * 9 * t)), 0, .75)
    put(x, rubble(2.2, 46), .35, .55)
    # the pieces snap into their places, closer and closer together
    for i in range(17): put(x, rock(.2, 3800) + .7 * np.pad(boom(.2, 120, 60, .03, .06), (0, 0)), 1.45 + 2.3 * (i / 16) ** .8, .55 + .02 * i)
    # its core sings under it
    for f, g in ((110, .16), (164.8, .12), (220, .1), (329.6, .06)): put(x, tone(f * (1 + .5 * np.maximum(0, (t - 3.2) / 2) ** 2)) * np.minimum(1, t / 2.5) * (.7 + .3 * np.sin(2 * np.pi * (5 + f / 90) * t)), 0, g)
    save('rise', room(x, 1.0, .2), 1.6, .9)


def voice(s, base, shape):
    """A throat of stone: a rough saw through a few moving mouths."""
    t = T(s)
    f = base * shape(t / s) * (1 + .05 * noise(s, 4, 30))
    phase = np.cumsum(f) / RATE
    saw = sum(np.sin(2 * np.pi * phase * n) / n ** .8 for n in range(1, 26))
    sub = sum(np.sin(np.pi * phase * n) / n for n in range(1, 12))
    raw = (saw + .9 * sub) * (.62 + .38 * np.sin(2 * np.pi * 27 * t + 2 * noise(s, 3, 20)))
    raw += noise(s, 120, 2800) * 1.1
    size = 2048
    hop = size // 4
    win = np.hanning(size)
    out = np.zeros(len(raw) + size)
    freq = np.fft.rfftfreq(size, 1 / RATE)
    for i in range(0, len(raw) - size, hop):
        k = i / len(raw)
        open_ = np.sin(np.pi * min(1, k * 1.25) ** .7)
        gain = sum(g * np.exp(-((freq - c) / w) ** 2) for c, w, g in ((260 + 330 * open_, 170, 1), (820 + 420 * open_, 230, .55), (2300, 700, .16), (90, 80, .9)))
        out[i:i + size] += np.fft.irfft(np.fft.rfft(raw[i:i + size] * win) * gain, size) * win
    return out[:len(raw)]


def roar():
    s = 2.3
    t = T(s)
    v = voice(s, 74, lambda k: .8 + .55 * np.sin(np.pi * np.minimum(1, k * 1.3)) - .25 * k)
    low = voice(s, 49, lambda k: .9 + .4 * np.sin(np.pi * np.minimum(1, k * 1.2)) - .2 * k)
    x = (v / np.abs(v).max() + .8 * low / np.abs(low).max()) * np.minimum(1, t / .07) * np.minimum(1, (s - t) / .8) ** 1.4
    x += rumble(s) * .5 * env(t, .05, .9)
    save('roar', room(x, 1.6, .35), 2.4)


def gather():
    s = 4.6
    t = T(s)
    k = t / s
    x = rumble(s, 30, 200) * (.25 + .75 * k) * .7
    for f, g in ((55, .4), (82.4, .3), (110, .25), (164.8, .15), (220, .12)): x += g * tone(f * 2 ** (k ** 1.6)) * (.3 + .7 * k) * (.75 + .25 * np.sin(2 * np.pi * (4 + 9 * k) * t))
    x += noise(s, 500, 3000) * .22 * k ** 2
    for i in range(24): put(x, rock(.18, 3200), .5 + 3.6 * i / 24, .3 + .015 * i)
    save('gather', x * np.minimum(1, t / .3) * np.minimum(1, (s - t) / .12), 1.5, .9)


def shatter():
    s = 2.4
    x = np.zeros(int(s * RATE))
    put(x, noise(.5, 90, 7000) * env(T(.5), .001, .08), 0, 1.1)
    put(x, boom(2.0, 120, 28, .12, .7), 0, 1.3)
    put(x, rubble(2.3, 90, 1, 4200), .03, .8)
    for i in range(14):
        f = rnd.uniform(1400, 4200)
        d = T(.5)
        put(x, tone(np.full(len(d), f)) * env(d, .001, .1), .03 + rnd.random() * .9, .09)
    save('shatter', room(x, 1.4, .3), 2.2)


def dying():
    """112 ticks: it falls to its knees, everything floats, is drawn in, and bursts at 4.9 s."""
    s = 6.6
    t = T(s)
    x = np.zeros(int(s * RATE))
    g = voice(1.7, 58, lambda k: 1.15 - .6 * k)
    put(x, g / np.abs(g).max() * np.minimum(1, (1.7 - T(1.7)) / .9), 0, .8)
    put(x, boom(1.0), .85, .8)
    put(x, rubble(1.2, 26), .85, .5)
    # a chord that opens while the stones float
    hold = np.clip((t - 1.3) / 1.4, 0, 1) * np.clip((4.9 - t) / .05, 0, 1)
    for f, a in ((146.8, .16), (220, .15), (293.7, .13), (370, .1), (440, .09), (587.3, .05)):
        x += a * hold * tone(np.full(len(t), f) * (1 + np.clip((t - 4.0) / .9, 0, 1) ** 2 * .5)) * (.7 + .3 * np.sin(2 * np.pi * (.7 + f / 400) * t + f))
    d = T(.95)
    put(x, noise(.95, 300, 6000) * (d / .95) ** 3, 3.94, .6)
    put(x, boom(1.6, 110, 26, .14, .7), 4.9, 1.4)
    put(x, noise(1.2, 200, 7000) * env(T(1.2), .001, .22), 4.9, .7)
    put(x, rubble(1.5, 40), 4.95, .5)
    for i, f in enumerate((587.3, 740, 880, 1174.7, 1480)):
        d = T(1.4)
        put(x, tone(np.full(len(d), f)) * env(d, .004, .45), 4.95 + i * .07, .12)
    save('dying', room(x, 1.5, .28), 1.7)


for make in (impact, crack, whoosh, rise, roar, gather, shatter, dying): make()

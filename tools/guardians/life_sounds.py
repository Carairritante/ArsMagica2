#!/usr/bin/env python3
"""Synthesises the Life Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
Its voice is a heart: two low beats, with bells, a harp and a choir that has no words over them.

usage: life_sounds.py   (writes assets/arsmagica2/sounds/guardian/life/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/life')
rnd = np.random.default_rng(67)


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
                    '-c:a', 'libvorbis', '-q:a', '4', os.path.join(OUT, name + '.ogg')], input=(x * 32767).astype('<i2').tobytes(), check=True)


def beat_of(gain=1.0):
    """One beat of a heart, without its room."""
    x = np.zeros(int(.6 * RATE))
    put(x, boom(.5, 105, 38, .05, .16), 0, 1.0)
    put(x, noise(.12, 60, 420) * env(T(.12), .002, .03), 0, .5)
    return x * gain


def harp(notes, step, s=2.0, decay=.5):
    """Strings plucked one after another."""
    x = np.zeros(int(s * RATE))
    for i, f in enumerate(notes):
        t = T(min(1.6, s))
        put(x, sum(tone(np.full(len(t), f * n)) / n ** 1.4 * np.exp(-t * n / decay) for n in (1, 2, 3, 4)) * np.minimum(1, t / .003), i * step, .5)
    return x


def leaves(s):
    """Many leaves, or feathers, moved by air."""
    t = T(s)
    return noise(s, 1500, 8000) * (.55 + .45 * np.sin(2 * np.pi * 21 * t + 2 * np.sin(2 * np.pi * 3 * t)))


def rise():
    s = 5.0
    t = T(s)
    x = choir(s, ((146.8, .5), (220, .5), (293.7, .4), (370, .3)), lambda k: k * 2.2) * (t / s) ** 1.3 * np.minimum(1, (s - t) / .25) * .9
    put(x, harp((293.7, 370, 440, 587.3, 740, 880, 1174.7), .24, 4), .7, .5)
    for at, g in ((4.0, .9), (4.45, 1.1)): put(x, beat_of(g), at)
    save('rise', room(x, 1.1, .3), 1.4)


def open_():
    x = np.zeros(int(2.6 * RATE))
    put(x, boom(1.6, 130, 34, .09, .5), 0, 1.2)
    put(x, sweep(.8, 300, 5200, .6) * env(T(.8), .02, .25), 0, .7)
    put(x, choir(2.2, ((293.7, .5), (440, .5), (587.3, .4), (740, .3)), lambda k: 2.2) * env(T(2.2), .03, .8), .03, .9)
    put(x, harp((587.3, 740, 880, 1174.7, 1480), .045, 2), .05, .6)
    put(x, leaves(1.3) * env(T(1.3), .05, .4), .05, .35)
    save('open', room(x, 1.2, .3), 2.0)


def gather():
    s = 2.0
    t = T(s)
    x = choir(s, ((196, .5), (293.7, .5), (392, .4)), lambda k: k * 2) * (t / s) ** 2
    put(x, sweep(s, 180, 3600, .5) * (t / s) ** 2.5, 0, .6)
    for i in range(5): put(x, beat_of(.35 + .12 * i), .15 + 1.75 * (1 - (1 - i / 5) ** 1.5))
    save('gather', room(x, .7, .25), 1.5, .9)


def summon():
    x = np.zeros(int(1.9 * RATE))
    put(x, boom(.9, 120, 46, .07, .28), 0, .9)
    put(x, harp((370, 440, 587.3, 740, 880, 1174.7), .06, 1.8), 0, .8)
    put(x, sweep(.6, 500, 3200, .5) * np.sin(np.pi * T(.6) / .6) ** 2, 0, .5)
    put(x, choir(1.4, ((440, .5), (587.3, .5)), lambda k: 1.8) * env(T(1.4), .08, .4), .1, .5)
    save('summon', room(x, .9, .3), 1.5, .9)


def thread():
    """A string that is struck and gives."""
    t = T(.7)
    f = 330 * (1 + .25 * np.exp(-t / .05)) * (1 + .01 * np.sin(2 * np.pi * 24 * t))
    x = sum(tone(f * n) / n * np.exp(-t * n / .22) for n in range(1, 7))
    put(x, boom(.3, 150, 60, .04, .08), 0, .7)
    save('thread', room(x, .5, .22), 1.5, .85)


def snap():
    x = np.zeros(int(1.1 * RATE))
    t = T(.5)
    put(x, sum(tone(620 * n * np.exp(-t * 2.4)) / n * np.exp(-t * n / .1) for n in range(1, 8)), 0, .8)
    put(x, noise(.1, 1500, 9000) * env(T(.1), .001, .02), 0, .9)
    put(x, splinters(.8, 16, 2200, 6000), .03, .7)
    save('snap', room(x, .7, .26), 1.8, .9)


def soul():
    s = 1.6
    t = T(s)
    x = choir(s, ((587.3, .5), (880, .4)), lambda k: 1.5 + k) * np.sin(np.pi * t / s) ** 1.3
    put(x, harp((1174.7, 880, 740, 587.3), .11, 1.5), 0, .45)
    save('soul', room(x, .9, .35), 1.2, .8)


def caught():
    save('caught', room(harp((587.3, 740, 880, 1174.7, 1480, 1760), .05, 1.4, .4), .9, .35), 1.3, .85)


def seed():
    x = np.zeros(int(.6 * RATE))
    put(x, sweep(.3, 700, 2600, .4) * np.sin(np.pi * (T(.3) / .3) ** .6) ** 2, 0, .8)
    put(x, glass(1174.7, .5, .09), 0, .4)
    save('seed', room(x, .4, .2), 1.4, .8)


def bloom():
    x = np.zeros(int(1.0 * RATE))
    put(x, boom(.6, 135, 50, .05, .16), 0, 1.0)
    put(x, leaves(.6) * env(T(.6), .01, .14), 0, .7)
    put(x, harp((440, 554.4, 659.3), .03, .9, .25), .02, .5)
    save('bloom', room(x, .6, .25), 1.8, .9)


def feather():
    x = np.zeros(int(1.1 * RATE))
    put(x, sweep(.7, 6200, 1500, .5) * np.sin(np.pi * (T(.7) / .7) ** .8) ** 2, 0, .8)
    for i in range(6): put(x, glass(1760 + 120 * i, .5, .1), .05 + .06 * i, .2)
    save('feather', room(x, .6, .25), 1.3, .8)


def strike():
    x = np.zeros(int(.8 * RATE))
    put(x, sweep(.12, 7000, 900, .5) * (T(.12) / .12), 0, .7)
    put(x, boom(.5, 180, 55, .04, .13), .1, 1.0)
    put(x, glass(2349, .6, .14), .1, .5)
    save('strike', room(x, .5, .22), 1.8, .9)


def beat():
    x = np.zeros(int(1.1 * RATE))
    put(x, boom(1.0, 115, 33, .06, .32), 0, 1.3)
    put(x, noise(.25, 50, 500) * env(T(.25), .002, .06), 0, .6)
    put(x, sweep(.6, 900, 160, .5) * env(T(.6), .02, .18), .03, .35)
    save('beat', room(x, .7, .22), 2.2)


def sweep_():
    x = np.zeros(int(1.0 * RATE))
    put(x, sweep(.45, 260, 2400, .8) * np.sin(np.pi * (T(.45) / .45) ** 1.4) ** 2, 0, 1.0)
    put(x, leaves(.6) * np.sin(np.pi * T(.6) / .6) ** 2, .05, .5)
    put(x, boom(.5, 110, 45, .05, .14), .3, .8)
    save('sweep', room(x, .5, .22), 1.6, .9)


def renew():
    s = 5.0
    t = T(s)
    x = choir(s, ((220, .4), (293.7, .5), (440, .4), (587.3, .3)), lambda k: 1 + k) * np.minimum(1, t / .8) * np.minimum(1, (s - t) / .8) * .8
    for i in range(9): put(x, beat_of(.7), .5 + .48 * i)
    put(x, harp((293.7, 370, 440, 587.3, 440, 370) * 3, .24, 4.6, .35), .4, .35)
    save('renew', room(x, .9, .3), 1.3, .85)


def tie():
    x = np.zeros(int(2.0 * RATE))
    t = T(1.6)
    put(x, sum(tone(155.6 * n * (1 + .012 * np.sin(2 * np.pi * 6 * t))) / n * np.exp(-t * n / .7) for n in range(1, 9)), .06, .7)
    put(x, sweep(.3, 4800, 500, .5) * env(T(.3), .004, .1), 0, .8)
    put(x, boom(.9, 140, 36, .06, .3), .06, .9)
    save('tie', room(x, 1.0, .3), 1.7, .9)


def stagger():
    x = np.zeros(int(1.9 * RATE))
    t = T(1.4)
    put(x, choir(1.4, ((440, .5), (466.2, .4), (622.3, .3)), lambda k: 2 - 2 * k) * np.exp(-t / .5) * np.minimum(1, t / .02), 0, .8)
    put(x, sweep(1.1, 1900, 220, .4) * env(T(1.1), .01, .35), 0, .4)
    put(x, splinters(1.0, 24), 0, .6)
    put(x, boom(.8, 95, 30, .1, .3), 0, .9)
    save('stagger', room(x, .8, .28), 1.8, .9)


def dying():
    """The heart slows and stops. A breath. Then something grows, and flowers."""
    s = 8.4
    t = T(s)
    x = np.zeros(len(t))
    for at, g in ((0.0, 1.1), (.6, .9), (1.4, .6)): put(x, beat_of(g), at)
    put(x, boom(1.2, 80, 28, .12, .4), 2.15, .9)
    grow = choir(s, ((146.8, .4), (220, .5), (293.7, .5), (440, .4), (587.3, .3)), lambda k: k * 2.4)
    x += grow * np.clip((t - 2.4) / 3.6, 0, 1) ** 1.4 * np.where(t > 6.1, np.exp(-(t - 6.1) / .9), 1) * .8
    put(x, harp((293.7, 370, 440, 587.3, 740, 880, 1174.7, 1480, 1760), .3, 4), 3.0, .4)
    put(x, boom(1.6, 125, 32, .1, .6), 6.1, 1.3)
    put(x, harp((587.3, 740, 880, 1174.7, 1480, 1760), .05, 2.2), 6.1, .7)
    put(x, leaves(2.0) * env(T(2.0), .05, .7), 6.1, .35)
    save('dying', room(x, 1.2, .3), 1.8)


if __name__ == '__main__':
    for make in (rise, open_, gather, summon, thread, snap, soul, caught, seed, bloom, feather, strike, beat, sweep_, renew, tie, stagger, dying): make()

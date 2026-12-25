#!/usr/bin/env python3
"""Synthesises the Lightning Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
His voice is thunder: cracks that tear the air, the hum of a wire and the skin of six old drums.

usage: lightning_sounds.py   (writes assets/arsmagica2/sounds/guardian/lightning/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/lightning')
rnd = np.random.default_rng(70)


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


def crackle(s, rate=90, low=900, high=9000, shape=lambda k: 1):
    """Small discharges, one after another, never in time."""
    x = np.zeros(int(s * RATE))
    for _ in range(int(s * rate)):
        at = rnd.random()
        if rnd.random() > shape(at): continue
        d = rnd.uniform(.004, .03)
        put(x, noise(d, low, high) * env(T(d), .0004, d * .3), at * s, rnd.uniform(.2, 1) ** 2)
    return x


def clap(s=1.6, bright=1.0):
    """The crack of a near bolt: the tear, the blow, and what rolls away from it."""
    x = np.zeros(int(s * RATE))
    for i in range(5): put(x, noise(.09, 700, 12000) * env(T(.09), .0006, .018), .013 * i * rnd.uniform(.6, 1.4), bright * (1 - .13 * i))
    put(x, noise(.4, 90, 2600, .4) * env(T(.4), .002, .11), .01, 1.0)
    put(x, boom(min(1.2, s), 130, 30, .06, .35), .012, 1.1)
    t = T(s)
    put(x, noise(s, 30, 420, .7) * env(t, .05, s * .32) * (.6 + .4 * noise(s, 1, 9)), .03, .9)
    return x


def hum(s, f=100, buzz=.6):
    """A wire that carries too much."""
    t = T(s)
    x = sum(tone(np.full(len(t), f * n), n * .7) / n ** buzz for n in range(1, 24))
    return x / np.abs(x).max() * (.8 + .2 * np.sin(2 * np.pi * 13 * t))


def skin(f=92, s=.9):
    """A drum of thunder."""
    t = T(s)
    x = tone(f * (1 + .7 * np.exp(-t / .018))) * env(t, .002, .26) + .35 * tone(np.full(len(t), f * 1.59)) * env(t, .002, .12)
    return x + .35 * noise(s, 200, 2500) * env(t, .001, .02)


def drum():
    x = np.zeros(int(1.0 * RATE))
    put(x, skin(), 0, 1)
    put(x, crackle(.4, 120, shape=lambda k: 1 - k), .02, .4)
    save('drum', room(x, .7, .25), 1.7, .9)


def bolt(): save('bolt', room(clap(1.7), 1.2, .3), 2.3)


def mark():
    s = .5
    k = T(s) / s
    x = crackle(s, 160, 1800, 10000, lambda q: .3 + .7 * q) * .8 + sweep(s, 900, 3800, .3) * k ** 2 * .4
    save('mark', x, 1.3, .7)


def short():
    x = np.zeros(int(1.5 * RATE))
    put(x, clap(1.0), 0, .8)
    put(x, crackle(1.3, 170, shape=lambda k: (1 - k) ** 1.5), 0, .9)
    t = T(1.2)
    put(x, tone(60 + 520 * np.exp(-t / .28)) * env(t, .003, .4) * np.sign(np.sin(2 * np.pi * 47 * t)), 0, .5)
    save('short', room(x, .7, .22), 1.9)


def rune():
    x = np.zeros(int(.9 * RATE))
    for i, f in enumerate((294, 440, 587)): put(x, hum(.3, f, 1.0) * env(T(.3), .004, .09), .06 * i, .5)
    put(x, crackle(.7, 110, shape=lambda k: 1 - k), .05, .7)
    put(x, skin(120, .4), 0, .6)
    save('rune', room(x, .6, .25), 1.4, .85)


def lift():
    s = 2.4
    t = T(s)
    x = hum(s, 73) * (.4 + .6 * t / s) * .8 + crackle(s, 90) * .5
    x += tone(110 * 2 ** (1.6 * t / s)) * .35 * t / s
    x *= np.minimum(1, t / .03) * np.clip((s - t) / .25, 0, 1)
    put(x, clap(.8), 0, .9)
    save('lift', room(x, .8, .25), 1.8, .9)


def static():
    """112 ticks; the discharges at 3.75 s and after are played as bolts."""
    s = 5.5
    t = T(s)
    k = t / s
    x = hum(s, 60, .8) * k ** 1.3 * .8 + crackle(s, 130, shape=lambda q: .1 + .9 * q) * .7
    x += noise(s, 25, 260, .5) * (.4 + .6 * k) * (.6 + .4 * noise(s, 1, 6)) * .8
    save('static', x * np.minimum(1, t / .4) * np.clip((s - t) / .3, 0, 1), 1.5, .85)


def gather():
    s = 1.8
    k = T(s) / s
    x = sweep(s, 160, 4600, .5, 1.5) * k ** 2 * .8 + hum(s, 55, .8) * k * .6 + crackle(s, 150, shape=lambda q: q) * .7
    save('gather', x * np.minimum(1, (s - T(s)) / .05), 1.5, .85)


def ring():
    s = 1.6
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, clap(1.0, .6), 0, .8)
    wobble = tone(420 * 2 ** (-1.2 * t / s) * (1 + .12 * np.sin(2 * np.pi * 9 * t)))
    put(x, wobble * np.sign(np.sin(2 * np.pi * 31 * t)) * env(t, .01, .5), 0, .55)
    put(x, sweep(1.2, 2600, 260, .6) * env(T(1.2), .01, .4), 0, .7)
    save('ring', room(x, .8, .25), 1.7, .9)


def step():
    x = np.zeros(int(1.2 * RATE))
    put(x, sweep(.2, 700, 9000, .6) * (T(.2) / .2) ** 1.5, 0, .7)
    put(x, clap(1.0), .12, 1.1)
    put(x, crackle(.6, 150, shape=lambda k: 1 - k), .2, .5)
    save('step', room(x, .7, .22), 2.1, .93)


def throat(s, f):
    """Thunder that has a voice."""
    t = T(s)
    p = 2 * np.pi * np.cumsum(f * (1 + .03 * noise(s, 1, 25))) / RATE
    x = sum(np.sin(p * n + n) / n ** .55 * np.exp(-((np.log2(np.maximum(1, f * n / 520))) / 1.5) ** 2) for n in range(1, 40))
    return x / np.abs(x).max() * (.7 + .3 * np.sin(2 * np.pi * 27 * t))


def roar():
    s = 3.0
    t = T(s)
    x = np.zeros(int(s * RATE))
    f = 62 + 46 * np.exp(-((t - .35) / .5) ** 2)
    put(x, throat(s, f) * env(t, .06, .95), 0, 1.0)
    put(x, clap(2.4), 0, 1.0)
    put(x, noise(s, 30, 380, .6) * env(t, .1, 1.0) * (.5 + .5 * noise(s, 1, 8)), 0, 1.0)
    put(x, crackle(1.6, 110, shape=lambda k: 1 - k), .05, .5)
    save('roar', room(x, 1.6, .35), 2.1)


def rise():
    """Drums from .7 s every .45 s, the body at 3.3 s, his name at 4.5 s: those have their own sounds over this."""
    s = 5.8
    t = T(s)
    swell = np.clip(t / 3.3, 0, 1) ** 1.6 * np.where(t < 3.3, 1, np.exp(-(t - 3.3) / .9))
    x = noise(s, 25, 300, .6) * (.3 + .7 * swell) * (.5 + .5 * noise(s, 1, 5)) * 1.1
    x += hum(s, 55, .8) * swell * .5 + crackle(s, 90, shape=lambda k: .15 + .85 * min(1, k * 1.7) * (k < .6)) * .5
    put(x, sweep(1.1, 200, 5200, .5) * (T(1.1) / 1.1) ** 2.4, 2.2, .8)
    save('rise', x * np.minimum(1, t / .5) * np.clip((s - t) / .8, 0, 1), 1.6, .9)


def judge():
    """The spear falls at 7.3 s, which is another sound: this one grows until then and stops."""
    s = 7.3
    t = T(s)
    k = t / s
    x = noise(s, 25, 320, .5) * (.35 + .65 * k) * (.5 + .5 * noise(s, 1, 6))
    x += hum(s, 49, .8) * k ** 1.5 * .7 + tone(98 * 2 ** (2 * k ** 2)) * k ** 2 * .3 + crackle(s, 110, shape=lambda q: .1 + .9 * q ** 2) * .6
    for i in range(14): put(x, skin(74 + 2 * i, .6), s * (i / 14) ** .72, .35 + .03 * i)
    save('judge', x * np.minimum(1, t / .2) * np.minimum(1, (s - t) / .05), 1.7, .93)


def spear():
    s = 3.6
    x = np.zeros(int(s * RATE))
    put(x, clap(3.2, 1.4), 0, 1.3)
    put(x, clap(2.0), .09, .9)
    put(x, boom(3.0, 95, 22, .2, 1.0), 0, 1.6)
    put(x, crackle(2.2, 130, shape=lambda k: (1 - k) ** 2), .1, .6)
    save('spear', room(x, 2.2, .4), 2.4)


def dying():
    """132 ticks: the drums burst with their own sound; what is under them is the storm that comes to take him, until 5.6 s."""
    s = 7.2
    t = T(s)
    hold = np.clip(t / 5.4, 0, 1) ** 1.4 * np.clip((5.6 - t) / .05, 0, 1)
    x = noise(s, 25, 300, .5) * (.25 + .75 * hold) * np.clip((s - t) / 1.6, 0, 1) * (.5 + .5 * noise(s, 1, 5))
    x += hum(s, 41, .8) * hold * .7 + crackle(s, 90, shape=lambda k: .8 * (k < .77)) * .5
    put(x, throat(2.0, np.linspace(96, 44, int(2.0 * RATE))) * env(T(2.0), .05, .8), 0, .8)
    put(x, sweep(1.1, 220, 6800, .5) * (T(1.1) / 1.1) ** 2.5, 4.5, .9)
    save('dying', room(x, 1.2, .25), 1.7)


for make in (rise, drum, bolt, roar, gather, mark, static, lift, short, rune, ring, step, judge, spear, dying): make()

#!/usr/bin/env python3
"""Synthesises the Fire Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
His voice is a furnace: a roar with crackle in it, hammers on hot iron, and the hiss of water.

usage: fire_sounds.py   (writes assets/arsmagica2/sounds/guardian/fire/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/fire')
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


def fire(s, crackle=26):
    """Flames: a low roar that flutters, air above it, and wood that cracks."""
    t = T(s)
    flutter = .7 + .3 * noise(s, 2, 14)
    x = noise(s, 45, 420, .5) * flutter + .35 * noise(s, 700, 4200, .3) * (.6 + .4 * noise(s, 4, 22))
    for _ in range(int(crackle * s)): put(x, noise(.03, 1200, 9000) * env(T(.03), .0005, .006), (s - .04) * rnd.random(), rnd.uniform(.15, .6))
    return x / np.abs(x).max()


def beast(s, low, high, fall=1.0):
    """A throat: a saw that shakes, through two formants."""
    t = T(s)
    k = t / s
    f = (low + (high - low) * np.sin(np.pi * np.minimum(1, k * 1.6)) ** .6 * np.exp(-fall * k)) * (1 + .05 * noise(s, 8, 40))
    p = 2 * np.pi * np.cumsum(f) / RATE
    x = sum(np.sin(p * n) / n ** .55 * (np.exp(-((f * n - 520) / 260) ** 2) + .6 * np.exp(-((f * n - 1250) / 420) ** 2) + .25) for n in range(1, 26))
    x = np.tanh(1.6 * x / np.abs(x).max()) * (.7 + .3 * noise(s, 20, 70))
    return x / np.abs(x).max()


def hiss(s, decay):
    t = T(s)
    return noise(s, 2200, 11000) * env(t, .012, decay) * (.8 + .2 * noise(s, 3, 18))


def anvil(f=740, s=1.4):
    return glass(f, s, .5) + .7 * glass(f * 1.51, s, .35) + .5 * glass(f * .5, s, .3)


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


def rise():
    """The ground melts, rock after rock clamps on, and all holds its breath before it catches."""
    s = 5.0
    t = T(s)
    x = fire(s) * np.clip(t / 2.5, 0, 1) * np.clip((4.3 - t) / .08, 0, 1) * .8
    x += noise(s, 28, 110, .6) * np.clip(t / 1.2, 0, 1) * np.clip((4.3 - t) / .1, 0, 1) * .9
    for i in range(15):
        at = 1.2 + 2.2 * i / 15
        put(x, boom(.35, 170, 60, .03, .09), at, .55)
        put(x, noise(.15, 300, 3600) * env(T(.15), .001, .03), at, .5)
    put(x, sweep(1.0, 160, 3600, .7) * (T(1.0) / 1.0) ** 2.4, 3.3, .9)
    save('rise', room(x, .9, .25), 1.8, .92)


def roar():
    s = 2.6
    x = np.zeros(int(s * RATE))
    put(x, beast(2.2, 70, 210, .9) * env(T(2.2), .05, 1.1), 0, 1.0)
    put(x, beast(2.2, 47, 140, .9) * env(T(2.2), .05, 1.0), .02, .7)
    put(x, fire(2.4) * env(T(2.4), .02, .8), 0, .9)
    put(x, boom(1.8, 120, 28, .1, .6), 0, 1.2)
    save('roar', room(x, 1.5, .33), 2.2)


def quench():
    x = np.zeros(int(2.0 * RATE))
    put(x, hiss(1.9, .5), 0, 1.0)
    put(x, boom(.5, 130, 45, .05, .14), 0, .8)
    put(x, splinters(.9, 14, 900, 3200), .1, .4)
    save('quench', room(x, .8, .22), 1.5, .9)


def gather():
    s = 1.3
    t = T(s)
    k = t / s
    x = fire(s) * k ** 1.5 + sweep(s, 140, 2400, .7, 1.5) * k ** 2 + .5 * tone(48 * 2 ** (1.6 * k ** 2)) * k
    save('gather', x * np.minimum(1, (s - t) / .05), 1.6, .9)


def burst():
    x = np.zeros(int(2.0 * RATE))
    put(x, boom(1.6, 140, 27, .09, .55), 0, 1.4)
    put(x, noise(1.3, 60, 3800, .4) * env(T(1.3), .002, .28), 0, 1.0)
    put(x, fire(1.8, 60) * env(T(1.8), .02, .55), 0, .9)
    save('burst', room(x, 1.3, .3), 2.4)


def ignite():
    x = np.zeros(int(.9 * RATE))
    put(x, sweep(.4, 240, 1500, .8) * np.sin(np.pi * (T(.4) / .4) ** .6) ** 1.5, 0, 1.0)
    put(x, fire(.85, 40) * env(T(.85), .06, .3), 0, .9)
    save('ignite', room(x, .5, .2), 1.6, .88)


def bolt():
    x = np.zeros(int(.8 * RATE))
    put(x, sweep(.5, 1500, 260, .8) * env(T(.5), .008, .15), 0, 1.0)
    put(x, fire(.7, 30) * env(T(.7), .01, .18), 0, .8)
    put(x, boom(.3, 190, 70, .04, .08), 0, .6)
    save('bolt', room(x, .4, .18), 1.7, .88)


def hit():
    x = np.zeros(int(.9 * RATE))
    put(x, boom(.6, 170, 48, .05, .17), 0, 1.1)
    put(x, noise(.6, 120, 4200, .3) * env(T(.6), .001, .1), 0, .9)
    put(x, fire(.8, 50) * env(T(.8), .01, .2), 0, .6)
    save('hit', room(x, .5, .2), 2.0, .9)


def claw():
    """Three edges, one after another, and what they burn."""
    x = np.zeros(int(.9 * RATE))
    for i in range(3): put(x, sweep(.26, 5200 - 500 * i, 900, .5) * env(T(.26), .004, .07), .028 * i, .8)
    put(x, fire(.7, 30) * env(T(.7), .03, .18), .03, .9)
    put(x, boom(.4, 150, 50, .05, .12), .05, .7)
    save('claw', room(x, .5, .2), 1.9, .9)


def breath():
    s = 3.3
    t = T(s)
    hold = np.minimum(1, t / .06) * np.clip((s - .1 - t) / .4, 0, 1)
    x = fire(s, 40) * hold + noise(s, 180, 2600, .35) * hold * .7 * (.8 + .2 * np.sin(2 * np.pi * 17 * t))
    x += beast(s, 60, 95, .1) * hold * .4
    put(x, boom(1.0, 140, 34, .07, .3), 0, 1.0)
    save('breath', room(x, .7, .18), 2.0)


def whoosh():
    x = np.zeros(int(1.2 * RATE))
    put(x, sweep(.9, 180, 1900, .8, .7) * np.sin(np.pi * (T(.9) / .9) ** .7) ** 1.4, 0, 1.0)
    put(x, fire(1.1, 30) * env(T(1.1), .1, .4), 0, .9)
    save('whoosh', room(x, .6, .2), 1.6, .9)


def impact():
    x = np.zeros(int(1.5 * RATE))
    put(x, boom(1.3, 125, 27, .08, .42), 0, 1.5)
    put(x, noise(.7, 70, 2600, .4) * env(T(.7), .001, .13), 0, 1.0)
    for i in range(16): put(x, noise(.09, 300, 3000) * env(T(.09), .001, .02), .06 + .9 * rnd.random() ** 1.8, rnd.uniform(.15, .5))
    save('impact', room(x, .9, .25), 2.3)


def burrow():
    s = .8
    x = noise(s, 35, 260, .5) * np.sin(np.pi * T(s) / s) ** .8
    for _ in range(18): put(x, noise(.06, 200, 1900) * env(T(.06), .001, .015), .7 * rnd.random(), rnd.uniform(.2, .6))
    save('burrow', room(x, .4, .15), 1.8, .85)


def forge():
    """A hammer on white iron."""
    x = np.zeros(int(1.6 * RATE))
    put(x, anvil(), 0, .9)
    put(x, noise(.1, 900, 9000) * env(T(.1), .0005, .015), 0, .9)
    put(x, boom(.4, 150, 60, .04, .1), 0, .8)
    put(x, hiss(.9, .25), .08, .25)
    save('forge', room(x, .9, .28), 1.6, .9)


def sun():
    """Six seconds: a second sun is drawn together, higher and higher."""
    s = 6.0
    t = T(s)
    k = t / s
    x = fire(s, 14) * (.25 + .75 * k) * .8
    x += sum(tone(f * 2 ** (.5 * k ** 3) * (1 + .003 * np.sin(2 * np.pi * 5 * t + f))) * g for f, g in ((55, .7), (82.4, .5), (110, .4), (164.8, .3), (220, .22))) * k ** .8 * .5
    x += sweep(s, 200, 4800, .5, 2.2) * k ** 4 * .8
    save('sun', x * np.minimum(1, t / .4) * np.minimum(1, (s - t) / .05), 1.6, .92)


def stagger():
    s = 1.8
    t = T(s)
    x = beast(s, 52, 130, 2.2) * env(t, .03, .55)
    put(x, boom(1.0, 100, 30, .1, .35), 0, 1.0)
    put(x, hiss(1.2, .3), .05, .35)
    save('stagger', room(x, .9, .28), 1.8, .9)


def shatter():
    """Hot rock in cold water: it goes to pieces."""
    x = np.zeros(int(1.8 * RATE))
    put(x, noise(.3, 500, 9000) * env(T(.3), .001, .05), 0, 1.1)
    put(x, boom(1.0, 130, 36, .08, .3), 0, .9)
    put(x, splinters(1.5, 80, 1100, 6500), 0, 1.0)
    put(x, hiss(1.4, .35), .02, .6)
    save('shatter', room(x, 1.0, .28), 2.0)


def dying():
    """104 ticks: he flares, his armour falls off, and a coal draws its last breath."""
    s = 5.25
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, beast(2.0, 48, 190, 1.8) * env(T(2.0), .04, .7), 0, 1.0)
    put(x, fire(s, 18), 0, .55)
    x *= np.interp(t, (0, .4, 2.6, 3.6, 5.2), (1, 1, .25, .25, .9))
    for i in range(20): put(x, boom(.3, rnd.uniform(130, 220), 60, .03, .07) + .5 * noise(.3, 300, 3400) * env(T(.3), .001, .04), 1.9 + 2.4 * rnd.random(), rnd.uniform(.2, .5))
    put(x, sweep(1.5, 180, 4600, .6) * (T(1.5) / 1.5) ** 2.6, 3.7, .9)
    save('dying', x * np.minimum(1, (s - t) / .03), 1.7)


def phoenix():
    """A bird that cries once, far above, over fire and bells."""
    s = 3.2
    x = np.zeros(int(s * RATE))
    t = T(1.5)
    k = t / 1.5
    f = 900 + 1500 * np.sin(np.pi * np.minimum(1, k * 1.25)) ** .7 - 350 * k
    f = f * (1 + .012 * np.sin(2 * np.pi * 11 * t))
    put(x, (tone(f) + .5 * tone(2 * f) + .25 * tone(3 * f)) * env(t, .08, .55), .15, .45)
    put(x, sweep(2.4, 260, 1500, .8, .8) * env(T(2.4), .15, .9), 0, .6)
    put(x, fire(3.0, 30) * env(T(3.0), .1, 1.0), 0, .6)
    for i, n in enumerate((659.3, 880, 1108.7, 1318.5, 1760)): put(x, glass(n, 1.6, .55), .3 + .12 * i, .22)
    save('phoenix', room(x, 1.8, .4), 1.5, .92)


def eruption():
    """The ground tears from one end to the other, and fire stands up in it."""
    s = 2.6
    x = np.zeros(int(s * RATE))
    put(x, boom(2.0, 82, 22, .16, .7), 0, 1.2)
    put(x, noise(1.2, 60, 900, .4) * env(T(1.2), .004, .3), 0, 1.0)
    for i in range(9): put(x, boom(.5, rnd.uniform(90, 160), 38, .04, .12) + .6 * noise(.5, 300, 4000) * env(T(.5), .001, .05), .03 + .055 * i, .55)
    put(x, sweep(2.2, 160, 1300, .9, .5) * env(T(2.2), .06, .7), .05, .8)
    put(x, fire(2.4, 40) * env(T(2.4), .05, .8), .05, .9)
    save('eruption', room(x, 1.6, .3), 2.1)


def nova():
    """156 ticks and what goes before a star falls into itself: a chord that is pulled higher, wind that runs inwards, a heart that beats faster, and silence."""
    s = 7.8
    t = T(s)
    k = t / s
    x = fire(s, 10) * (.2 + .5 * k)
    x += sum(tone(f * 2 ** (1.2 * k ** 4) * (1 + .004 * np.sin(2 * np.pi * (4 + 6 * k) * t + f))) * g for f, g in ((49, .8), (73.4, .5), (98, .4), (146.8, .3), (196, .25), (293.7, .15))) * (.2 + .6 * k)
    x += sweep(s, 120, 6000, .6, 2.4) * k ** 3 * .9
    at = .3
    while at < 7.2:
        put(x, boom(.6, 70, 34, .05, .16), at, .5 + .7 * at / 7.2)
        at += .85 - .68 * (at / 7.2) ** .8
    save('nova', x * np.minimum(1, t / .5) * np.clip((7.55 - t) / .12, 0, 1), 1.7, .93)


for make in (rise, roar, quench, gather, burst, ignite, bolt, hit, claw, breath, whoosh, impact, burrow, forge, sun, stagger, shatter, dying, phoenix, eruption, nova): make()

#!/usr/bin/env python3
"""Synthesises the Ender Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
He speaks with the roar and the wings he always had; these are the sounds of the void: low, hollow and drawn in backwards.

usage: ender_sounds.py   (writes assets/arsmagica2/sounds/guardian/ender/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/ender')
rnd = np.random.default_rng(490)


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


def choir(s, notes):
    """Voices from far under: they beat against each other."""
    t = T(s)
    x = np.zeros(len(t))
    for f, g in notes:
        for d in (-.013, 0, .011):
            p = 2 * np.pi * np.cumsum(f * (1 + d) * (1 + .008 * np.sin(2 * np.pi * 3.1 * t + f + d * 700))) / RATE
            x += g * sum(np.sin(p * n) / n ** 1.15 * np.exp(-((f * n - 340) / 520) ** 2) for n in range(1, 11))
    return x / np.abs(x).max()


def inhale(s, a=300, b=2600, power=2.2):
    """Air that is drawn in, faster and faster."""
    return sweep(s, a, b, .7) * (T(s) / s) ** power


def step():
    """Into the ground, or out of it: something wet and very large."""
    x = np.zeros(int(.8 * RATE))
    put(x, sweep(.5, 1500, 110, .8) * np.sin(np.pi * (T(.5) / .5) ** .6) ** 2, 0, .9)
    put(x, boom(.6, 130, 38, .1, .18), .05, 1.0)
    put(x, choir(.6, ((92.5, .5), (130.8, .5))) * np.sin(np.pi * T(.6) / .6) ** 2, .05, .5)
    save('step', room(x, .7, .3), 1.6, .85)


def claw():
    x = np.zeros(int(.8 * RATE))
    for i in range(4): put(x, sweep(.24, 6800 - 700 * i, 900, .5) * env(T(.24), .004, .06), .028 * i, .7)
    put(x, boom(.5, 170, 46, .05, .15), .03, .9)
    put(x, noise(.25, 300, 5200) * env(T(.25), .001, .05), .02, .5)
    save('claw', room(x, .5, .2), 1.9, .92)


def pearl():
    x = np.zeros(int(.7 * RATE))
    put(x, sweep(.3, 300, 2400, .5) * env(T(.3), .01, .1), 0, .6)
    t = T(.5)
    put(x, tone(520 * 2 ** (-1.6 * t / .5) * (1 + .05 * np.sin(2 * np.pi * 27 * t))) * env(t, .003, .12), 0, .8)
    put(x, glass(1244.5, .5, .12), 0, .3)
    save('pearl', room(x, .6, .3), 1.5, .85)


def tear():
    """The world is torn like cloth."""
    x = np.zeros(int(1.9 * RATE))
    t = T(.7)
    rip = noise(.7, 700, 7800) * (.35 + .65 * (noise(.7, 40, 140) > .12)) * np.sin(np.pi * (t / .7) ** .7)
    put(x, rip, 0, 1.0)
    put(x, sweep(.7, 500, 4200, .6) * (t / .7), 0, .5)
    put(x, boom(1.4, 105, 27, .12, .45), .06, 1.2)
    put(x, choir(1.5, ((69.3, .5), (98, .5), (138.6, .4))) * env(T(1.5), .05, .5), .1, .7)
    save('tear', room(x, 1.1, .3), 2.0)


def dash():
    x = np.zeros(int(1.2 * RATE))
    put(x, sweep(.45, 700, 5200, .8) * np.sin(np.pi * (T(.45) / .45) ** 1.8) ** 2, 0, 1.0)
    put(x, sweep(.5, 4200, 160, .8) * env(T(.5), .004, .14), .3, .9)
    put(x, boom(.8, 150, 32, .07, .25), .3, 1.2)
    save('dash', room(x, .8, .25), 2.0)


def hole():
    """Opens after 1.2 s, and hums while it pulls, until 5.7 s."""
    s = 6.0
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, inhale(1.2, 180, 3400), 0, .9)
    put(x, boom(2.4, 90, 23, .22, .9), 1.2, 1.4)
    hold = np.clip((t - 1.2) / .4, 0, 1) * np.clip((5.75 - t) / .25, 0, 1)
    x += choir(s, ((36.7, .5), (55, .6), (77.8, .5), (110, .3))) * hold * (.75 + .25 * np.sin(2 * np.pi * 2.4 * t)) * .9
    x += noise(s, 90, 1500, .4) * hold * (.5 + .5 * np.sin(2 * np.pi * 1.35 * t) ** 2) * .5
    save('hole', room(x, 1.0, .25), 1.8, .92)


def hands():
    """Dry fingers and breath with no throat."""
    s = 1.7
    t = T(s)
    x = choir(s, ((103.8, .5), (110, .5), (155.6, .4), (164.8, .3))) * np.sin(np.pi * t / s) ** 1.4 * .8
    x += noise(s, 500, 3200) * np.sin(np.pi * t / s) ** 2 * (.5 + .5 * np.sin(2 * np.pi * 4 * t)) * .35
    for i in range(34): put(x, noise(.02, 900, 6000) * env(T(.02), .001, .004), .1 + 1.4 * rnd.random(), rnd.uniform(.2, .8))
    save('hands', room(x, .9, .35), 1.4, .88)


def eye():
    """A lid that opens on something that already looks: a chord that climbs, 1.7 s."""
    s = 1.8
    t = T(s)
    k = t / s
    x = np.zeros(int(s * RATE))
    put(x, boom(.9, 80, 30, .1, .3), 0, 1.0)
    put(x, sweep(.4, 250, 1200) * np.sin(np.pi * T(.4) / .4) ** 2, 0, .5)
    x += choir(s, ((116.5, .5), (123.5, .5), (174.6, .4))) * np.minimum(1, t / .2) * (.4 + .6 * k) * .7
    x += tone(233 * 2 ** (1.5 * k ** 2)) * k ** 2 * .3 * (.6 + .4 * np.sin(2 * np.pi * (5 + 14 * k) * t))
    save('eye', x * np.minimum(1, (s - t) / .05), 1.5, .88)


def gaze():
    x = np.zeros(int(1.6 * RATE))
    put(x, noise(.4, 400, 9500) * env(T(.4), .001, .08), 0, .8)
    put(x, boom(1.2, 190, 30, .09, .4), 0, 1.2)
    for f in (1108.7, 1174.7, 1661.2): put(x, glass(f, 1.3, .4), 0, .35)
    put(x, sweep(.8, 5200, 260, .4) * env(T(.8), .003, .2), 0, .6)
    save('gaze', room(x, 1.1, .32), 2.0)


def rise():
    """The aurem falls in on itself until 1.6 s, the pool opens, and he climbs, one pull after another, until 4.4 s."""
    s = 4.6
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, inhale(1.6, 160, 4200, 2.6), 0, .8)
    put(x, boom(2.2, 100, 24, .16, .8), 1.6, 1.4)
    swell = np.clip((t - 1.4) / 2.6, 0, 1) * np.clip((4.42 - t) / .06, 0, 1)
    x += choir(s, ((49, .6), (73.4, .5), (77.8, .4), (116.5, .3))) * swell * .9
    for i in range(3):
        put(x, boom(.6, 120, 40, .06, .16), 2.35 + .5 * i, 1.0)
        put(x, noise(.35, 200, 2600) * env(T(.35), .01, .1), 2.35 + .5 * i, .6)
    put(x, inhale(.9, 260, 5200, 2.2), 3.5, .7)
    save('rise', room(x, 1.0, .3), 1.7, .92)


for make in (step, claw, pearl, tear, dash, hole, hands, eye, gaze, rise): make()

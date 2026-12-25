#!/usr/bin/env python3
"""Synthesises the Water Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
Its voice is bubbles, a stream, and the low body of a wave.

usage: water_sounds.py   (writes assets/arsmagica2/sounds/guardian/water/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/water')
rnd = np.random.default_rng(64)


def T(s): return np.arange(int(s * RATE)) / RATE


def noise(s, low, high, slope=0.0):
    """Noise between two frequencies; a slope above 0 is darker."""
    n = int(s * RATE)
    f = np.fft.rfftfreq(n, 1 / RATE)
    gain = 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4) / np.maximum(f, 30) ** slope
    x = np.fft.irfft(np.fft.rfft(rnd.standard_normal(n)) * gain, n)
    return x / np.abs(x).max()


def tone(f): return np.sin(2 * np.pi * np.cumsum(f) / RATE)


def env(t, attack, decay): return np.minimum(1, t / attack) * np.exp(-np.maximum(0, t - attack) / decay)


def bell(s, power=1.0): return np.sin(np.pi * (T(s) / s) ** power) ** 2


def put(into, sound, at, gain=1.0):
    i = int(at * RATE)
    n = min(len(sound), len(into) - i)
    if n > 0: into[i:i + n] += sound[:n] * gain


def boom(s, start=95, end=32, drop=0.09, decay=0.5):
    t = T(s)
    return tone(end + (start - end) * np.exp(-t / drop)) * env(t, .003, decay)


def bubble(f, s=.09):
    """A bubble rings higher as it rises."""
    t = T(s)
    return tone(f * (1 + 1.1 * (t / s) ** 1.5)) * env(t, .002, s * .3)


def bubbles(s, count, low=260, high=1500, power=1.0):
    x = np.zeros(int(s * RATE))
    for _ in range(count):
        f = low * (high / low) ** rnd.random()
        put(x, bubble(f, min(.2, 45 / f)), s * .92 * rnd.random() ** power, rnd.uniform(.15, .8) * (low / f) ** .3)
    return x


def sweep(s, a, b, wide=.6, power=1.0):
    """Noise whose pitch goes from a to b."""
    t = T(s)
    p = 2 * np.pi * np.cumsum(a * (b / a) ** ((t / s) ** power)) / RATE
    w = max(30, min(a, b) * wide * .5)
    x = noise(s, 1, w) * np.cos(p) + noise(s, 1, w) * np.sin(p)
    return x / np.abs(x).max()


def rush(s, low=250, high=5000):
    """A stream: noise that is never even."""
    slow = noise(s, .5, 14)
    return noise(s, low, high, .35) * (.62 + .38 * slow)


def splash(s=.9, body=1.0):
    x = np.zeros(int(s * RATE))
    put(x, noise(s, 350, 6500, .3) * env(T(s), .008, s * .20), 0, .9)
    put(x, boom(min(s, .7), 170, 52, .06, .16), 0, .8 * body)
    put(x, bubbles(s, int(45 * s), 320, 1900, 1.3), .05, .7)
    return x


def glass(f, s=.9, decay=.25):
    t = T(s)
    return sum(tone(np.full(len(t), min(f * r, 15000.0))) * env(t, .001, decay / r ** .7) * g for r, g in ((1, 1), (2.76, .5), (5.4, .25), (8.9, .1)))


def splinters(s, count, low=1800, high=7000):
    x = np.zeros(int(s * RATE))
    for _ in range(count): put(x, glass(rnd.uniform(low, high), .4, .07), s * .85 * rnd.random() ** 2.2, rnd.uniform(.1, .5))
    return x


def song(s, notes):
    """Whales, far away."""
    t = T(s)
    x = np.zeros(len(t))
    for f, g, bend in notes: x += g * sum(tone(f * n * (1 + bend * np.sin(np.pi * t / s) + .006 * np.sin(2 * np.pi * 4.1 * t + f))) / n ** 1.7 for n in range(1, 6))
    return x / np.abs(x).max()


def room(x, seconds=1.1, wet=.28):
    n = int(seconds * RATE)
    tail = noise(seconds, 90, 1800, .3) * np.exp(-np.arange(n) / RATE / (seconds * .28))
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
                    '-c:a', 'libvorbis', '-q:a', '4', os.path.join(OUT, name + '.ogg')], input=(x * 32767).astype('<i2').tobytes(), check=True)


def mix(s, *parts):
    x = np.zeros(int(s * RATE))
    for sound, at, gain in parts: put(x, sound, at, gain)
    return x


def make():
    save('needle', room(mix(.6, (sweep(.28, 4200, 700) * env(T(.28), .003, .08), 0, .9), (bubble(720, .12), 0, .6), (bubble(1100, .1), .05, .4)), .4, .2), 1.6, .85)
    save('hit', room(mix(.6, (splash(.5, .8), 0, 1), (noise(.08, 500, 6000) * env(T(.08), .001, .02), 0, .6)), .4, .18), 1.7, .85)
    save('through', room(mix(.6, (sweep(.4, 1500, 420) * bell(.4, .6), 0, .8), (bubbles(.5, 16, 400, 1400), .03, .9)), .4, .25), 1.3, .8)
    save('hurt', room(mix(.7, (bubbles(.5, 20, 180, 700), 0, 1), (song(.5, ((310, .6, -.35), (466, .4, -.3))) * env(T(.5), .02, .16), 0, .7)), .5, .25), 1.5, .85)
    save('cut', room(mix(1.2, (sweep(.24, 8000, 1300) * env(T(.24), .002, .08), 0, 1), (boom(.8, 140, 38, .06, .22), .03, .8), (rush(.8) * env(T(.8), .02, .2), .03, .7)), .7, .22), 1.9)
    save('melt', room(mix(1.0, (sweep(.7, 1600, 160) * bell(.7, .7), 0, .9), (bubbles(.9, 40, 160, 900), .05, .9), (boom(.6, 120, 48, .12, .2), 0, .7)), .6, .25), 1.5, .9)
    save('geyser', room(mix(1.5, (boom(1.0, 160, 34, .07, .32), 0, 1.2), (rush(1.4, 300, 7000) * env(T(1.4), .02, .35), 0, 1), (bubbles(1.2, 50, 250, 1600), .1, .6)), .8, .25), 2.0)
    t = T(4.8)
    hold = np.minimum(1, t / .7) * np.clip((4.8 - t) / .35, 0, 1)
    save('spin', room(rush(4.8, 180, 4200) * hold * (.72 + .28 * np.sin(2 * np.pi * (2.2 + .5 * t) * t)) + .5 * tone(58 + 26 * t / 4.8) * hold + .5 * bubbles(4.8, 170, 180, 900) * hold, .8, .22), 1.6, .92)
    save('burst', room(mix(1.8, (splash(1.6, 1.3), 0, 1.1), (boom(1.3, 130, 30, .08, .42), 0, 1.1), (rush(1.5) * env(T(1.5), .01, .3), 0, .5)), 1.0, .3), 2.0)
    t = T(5.2)
    save('fury', room(mix(5.2, (song(1.6, ((233, .5, .25), (349, .4, .25), (466, .3, .3))) * env(T(1.6), .05, .55), 0, 1.1), (rush(5.2, 300, 6500) * np.minimum(1, t / .6) * np.clip((5.2 - t) / .5, 0, 1) * (.7 + .3 * np.sign(np.sin(2 * np.pi * 10 * t))), 0, .7), (bubbles(5.0, 220, 300, 1700), .1, .6)), .7, .25), 1.7)
    t = T(4.0)
    save('wave', room(mix(4.0, (rush(4.0, 90, 3800) * np.clip(t / 1.1, .1, 1) ** 1.4 * np.exp(-np.maximum(0, t - 2.4) / .6), 0, 1.1), (boom(2.6, 60, 27, .5, 1.1), .9, 1.2), (sweep(1.0, 200, 2400) * (T(1.0) / 1.0) ** 2, .1, .5), (bubbles(3.0, 90, 200, 1100), .8, .4)), 1.2, .3), 2.0)
    t = T(4.4)
    save('flood', room(mix(4.4, (boom(3.4, 80, 24, .3, 1.3), 0, 1.4), (rush(4.4, 80, 3000) * np.minimum(1, t / .3) * np.exp(-np.maximum(0, t - 1.6) / .9), 0, 1), (song(3.4, ((98, .5, .12), (147, .5, .1), (220, .35, .15))) * bell(3.4), .3, .8), (bubbles(4.0, 160, 140, 900), .2, .6)), 1.6, .36), 1.9)
    save('dragon', room(mix(2.6, (song(2.0, ((87, .6, .5), (131, .5, .45), (196, .4, .55), (311, .25, .5))) * env(T(2.0), .08, .75) * (.7 + .3 * np.sin(2 * np.pi * 27 * T(2.0))), 0, 1.3), (rush(2.4, 200, 5000) * env(T(2.4), .1, .7), 0, .8), (boom(1.6, 110, 32, .12, .5), 0, 1)), 1.3, .32), 2.2)
    t = T(2.2)
    k = t / 2.2
    save('gather', (rush(2.2, 200, 4000) * k ** 1.6 + sweep(2.2, 160, 3200, .6, 1.4) * .5 * k ** 2 + .35 * tone(52 * 2 ** (1.6 * k ** 2)) * k + bubbles(2.2, 110, 200, 1600, .6) * .6) * np.minimum(1, (2.2 - t) / .06), 1.5, .92)
    save('open', room(mix(2.8, (boom(2.2, 120, 28, .1, .7), 0, 1.3), (splash(2.0, 1.2), 0, 1), (song(2.4, ((147, .5, .1), (220, .5, .08), (294, .4, .1), (440, .3, .12))) * env(T(2.4), .03, .8), 0, 1.1)), 1.6, .35), 2.0)
    t = T(5.4)
    swell = np.clip(t / 3.9, 0, 1) ** 1.3 * np.clip((4.15 - t) / .06, 0, 1)
    rise = mix(5.4, (rush(5.4, 150, 4500) * (.12 + .88 * swell) * np.minimum(1, t / .4) * np.clip((5.4 - t) / .8, 0, 1), 0, .9), (song(4.1, ((73, .5, .15), (110, .5, .12), (165, .4, .15))) * (T(4.1) / 4.1), 0, .8), (bubbles(4.1, 190, 150, 1300, .7), 0, .7))
    for i in range(3): put(rise, splash(.8, .8), .9 + .6 * i, .5 + .15 * i)
    save('rise', room(rise, 1.0, .3), 1.6, .9)
    save('collapse', room(mix(1.9, (splash(1.5, 1.2), 0, 1.1), (sweep(1.0, 1800, 130) * env(T(1.0), .01, .35), 0, .7), (song(1.4, ((262, .5, -.4), (392, .4, -.4))) * env(T(1.4), .02, .4), 0, .8)), 1.0, .3), 1.8)
    save('chill', room(mix(.9, (splinters(.7, 16, 2400, 7500), 0, 1), (glass(1865, .8, .2), 0, .4), (noise(.4, 3000, 11000) * bell(.4), 0, .3)), .7, .3), 1.3, .8)
    save('freeze', room(mix(1.7, (noise(.25, 700, 10000) * env(T(.25), .001, .05), .0, 1), (splinters(1.4, 60, 1300, 6500), 0, 1), (boom(1.0, 150, 44, .06, .3), 0, 1), (glass(1175, 1.4, .5), .02, .4), (glass(1760, 1.4, .5), .06, .3)), 1.2, .35), 1.9)
    save('shatter', room(mix(1.8, (noise(.3, 500, 11000) * env(T(.3), .001, .06), 0, 1.1), (splinters(1.7, 90, 1500, 7500), 0, 1), (boom(.9, 130, 40, .08, .28), 0, .8)), 1.1, .3), 1.9)
    save('drank', room(mix(1.1, (sweep(.7, 300, 2600) * bell(.7), 0, .7), (bubbles(.9, 40, 300, 1800, .7), 0, 1), (song(.8, ((392, .5, .1), (523, .4, .1))) * bell(.8), .2, .5)), .7, .3), 1.3, .85)
    t = T(6.6)
    hold = np.clip(t / 3.4, 0, 1) * np.clip((5.2 - t) / .05, 0, 1)
    dying = mix(6.6, (song(1.9, ((233, .5, -.35), (311, .4, -.35), (466, .3, -.4))) * env(T(1.9), .04, .7), 0, 1), (rush(6.6, 200, 6000) * hold, 0, .8), (bubbles(5.1, 230, 200, 1700, .6), 0, .6), (sweep(1.1, 240, 6000) * (T(1.1) / 1.1) ** 2.5, 4.1, .7), (splash(1.3, 1.2), 5.2, 1.3), (boom(1.3, 110, 27, .13, .6), 5.2, 1.3))
    for i, f in enumerate((587.3, 740, 880, 1174.7, 1480, 1760)): put(dying, glass(f, 1.2, .5), 5.3 + i * .09, .22)
    save('dying', room(dying, 1.6, .32), 1.7)


make()

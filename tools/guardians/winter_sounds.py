#!/usr/bin/env python3
"""Synthesises the Winter Guardian's sounds. Needs numpy and ffmpeg. Nothing is sampled: noise, sines and filters.
Its voice is wind through ice: storms, frozen lakes that crack, and a very low growl.
What it shares with the other guardians (blows, glass that shatters) is theirs, named again in sounds.json.

usage: winter_sounds.py   (writes assets/arsmagica2/sounds/guardian/winter/*.ogg, mono so that they have a place in the world)
"""
import os
import subprocess
import numpy as np

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/guardian/winter')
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


def wind(s, low=260, high=900, howl=.5):
    """Wind that howls: bands of noise whose pitch wanders."""
    t = T(s)
    x = noise(s, 90, 1500, .4) * .6
    for i in range(3):
        f = low + (high - low) * (.5 + .5 * np.sin(2 * np.pi * (.23 + .17 * i) * t + i * 2.1)) * (.6 + .3 * i)
        p = 2 * np.pi * np.cumsum(f) / RATE
        x += howl * (noise(s, 1, 38) * np.cos(p) + noise(s, 1, 38) * np.sin(p))
    return x / np.abs(x).max()


def growl(s, f=52):
    t = T(s)
    p = 2 * np.pi * np.cumsum(f * (1 + .25 * np.sin(np.pi * t / s) + .03 * noise(s, 1, 14))) / RATE
    x = sum(np.sin(p * n + n) / n ** .7 * np.exp(-((f * n - 420) / 500) ** 2) for n in range(1, 26))
    return x / np.abs(x).max() * (.7 + .3 * noise(s, 8, 32))


def lake(s=1.0):
    """The ice of a lake that splits: a tone that falls in a moment and rings under the ice."""
    t = T(s)
    return tone(90 + 2600 * np.exp(-t / .035)) * env(t, .001, .16) + .5 * tone(60 + 1500 * np.exp(-t / .06), 1) * env(t, .001, .22)


def rise():
    s = 5.0
    t = T(s)
    swell = np.clip(t / 4.0, 0, 1) ** 1.4 * np.clip((4.22 - t) / .05, 0, 1)
    x = wind(s, 240, 1100, .8) * (.12 + .88 * swell) * np.minimum(1, t / .3) * np.clip((4.6 - t) / .4, 0, 1)
    for i in range(9): put(x, lake(.8), 1.2 + .3 * i + .1 * rnd.random(), .18 + .03 * i)
    put(x, splinters(2.6, 60, tight=.5), 1.5, .35)
    put(x, sweep(.9, 200, 4200, .6) * (T(.9) / .9) ** 2.4, 3.3, .6)
    save('rise', room(x, .8, .25), 1.6, .9)


def roar():
    s = 2.4
    x = np.zeros(int(s * RATE))
    put(x, growl(2.2) * env(T(2.2), .05, .7), 0, 1.2)
    put(x, wind(2.2, 400, 1500, 1.0) * env(T(2.2), .06, .7), 0, .8)
    put(x, boom(1.2, 110, 28, .1, .45), 0, 1.1)
    put(x, splinters(1.0, 40), 0, .5)
    save('roar', room(x, 1.2, .3), 2.2)


def spikes():
    x = np.zeros(int(1.0 * RATE))
    for i in range(7): put(x, lake(.5), .085 * i, .75 - .07 * i)
    put(x, noise(.7, 300, 5200) * env(T(.7), .01, .22), 0, .5)
    put(x, splinters(.8, 30, 2200, 7000, 1), .03, .6)
    save('spikes', room(x, .5, .2), 1.8, .9)


def charge():
    s = .9
    x = np.zeros(int(s * RATE))
    put(x, sweep(s - .05, 240, 2100, .5) * (T(s - .05) / s) ** 1.6, 0, .8)
    for i in range(7): put(x, glass(1300 * 2 ** (i / 7), .3, .07), .11 * i, .1 + .03 * i)
    save('charge', room(x, .4, .2), 1.3, .8)


def launch():
    x = np.zeros(int(1.0 * RATE))
    put(x, boom(.7, 190, 42, .05, .2), 0, 1.1)
    put(x, sweep(.6, 3200, 420, .8) * env(T(.6), .006, .18), 0, .9)
    put(x, lake(.6), 0, .6)
    # the chain runs out
    for i in range(14): put(x, glass(rnd.uniform(2300, 3300), .12, .025), .05 + .035 * i, .28 - .015 * i)
    save('launch', room(x, .5, .2), 1.9, .92)


def grab():
    x = np.zeros(int(.8 * RATE))
    for i in range(3): put(x, lake(.5), .03 * i, .7)
    put(x, noise(.25, 250, 6500) * env(T(.25), .001, .05), 0, .9)
    put(x, boom(.5, 140, 48, .05, .14), .03, 1.0)
    put(x, splinters(.6, 20), .02, .6)
    save('grab', room(x, .5, .22), 2.0, .92)


def dock():
    x = np.zeros(int(.5 * RATE))
    put(x, boom(.35, 150, 60, .04, .09), 0, 1.0)
    put(x, glass(740, .4, .08), 0, .5)
    put(x, noise(.12, 500, 5000) * env(T(.12), .001, .025), 0, .6)
    save('dock', room(x, .3, .2), 1.7, .85)


def cut():
    x = np.zeros(int(1.2 * RATE))
    put(x, sweep(.8, 6200, 900, .4) * env(T(.8), .004, .2), 0, 1.0)
    put(x, wind(1.0, 900, 2200, 1.2) * env(T(1.0), .02, .3), 0, .6)
    for f in (2093, 3136): put(x, glass(f, .9, .28), 0, .3)
    put(x, boom(.4, 130, 45, .04, .12), 0, .5)
    save('cut', room(x, .6, .25), 1.8, .92)


def avalanche():
    s = 1.7
    t = T(s)
    x = noise(s, 45, 900, .5) * env(t, .05, .6) * (.75 + .25 * noise(s, 3, 18)) * 1.2
    put(x, wind(1.5, 300, 900, .8) * env(T(1.5), .04, .5), 0, .6)
    for _ in range(26): put(x, boom(.2, rnd.uniform(100, 210), 50, .03, .05), rnd.random() * 1.1, rnd.uniform(.2, .55))
    put(x, splinters(1.2, 40, tight=1), 0, .4)
    save('avalanche', room(x, .7, .22), 2.0)


def zero():
    """All sound is drawn out of the world, until only one thin note is left: 98 ticks."""
    s = 4.9
    t = T(s)
    k = t / s
    x = wind(s, 300, 1500, .9) * np.sin(np.pi * np.minimum(1, k * 1.25)) ** .8 * .8
    x += .35 * sum(tone(f * 2 ** (1.6 * k ** 1.5)) * g for f, g in ((220, .6), (331, .5), (497, .3))) * k ** 1.5
    x += .4 * tone(48 * (1 + .4 * k)) * np.minimum(1, t / .5) * (.7 + .3 * np.sin(2 * np.pi * (2 + 6 * k) * t))
    for i in range(30): put(x, glass(900 * 2 ** (i / 12), .4, .09), s * (i / 30) ** .75, .05 + .008 * i)
    save('zero', x * np.minimum(1, (s - t) / .03), 1.6, .92)


def freeze():
    x = np.zeros(int(1.8 * RATE))
    put(x, boom(1.4, 120, 27, .08, .5), 0, 1.2)
    put(x, noise(.6, 600, 9000) * env(T(.6), .001, .12), 0, .9)
    for i in range(5): put(x, lake(.8), .02 + .06 * i, .7 - .1 * i)
    put(x, splinters(1.5, 80, 2400, 8000, 1.6), 0, .7)
    for f in (1760, 2637, 3520): put(x, glass(f, 1.5, .5), .02, .22)
    save('freeze', room(x, 1.3, .35), 2.0)


def melt():
    """Its shell goes to steam and water."""
    s = 1.7
    t = T(s)
    x = noise(s, 1800, 9000) * env(t, .02, .5) * .9
    put(x, growl(1.1, 70) * env(T(1.1), .03, .35), 0, .7)
    put(x, boom(.7, 120, 40, .07, .2), 0, .8)
    for _ in range(26):
        d = T(.09)
        f = rnd.uniform(500, 1300)
        put(x, tone(f + f * 1.2 * d / .09) * env(d, .004, .025), .2 + 1.3 * rnd.random(), .22)
    save('melt', room(x, .6, .22), 1.7, .9)


def dying():
    """118 ticks: the ice takes it (1.7 s), silence, light through the cracks, and it bursts at 4.8 s."""
    s = 6.8
    t = T(s)
    x = np.zeros(int(s * RATE))
    put(x, growl(1.7, 60) * np.clip((1.7 - T(1.7)) / .4, 0, 1), 0, .8)
    for i in range(12): put(x, lake(.7), .3 + 1.4 * (i / 12) ** .8, .3 + .03 * i)
    put(x, glass(1318.5, 1.8, .7), 1.72, .5)
    for i in range(14): put(x, lake(.4), 2.4 + 2.3 * (i / 14) ** .7, .12 + .03 * i)
    x += .5 * sum(tone(np.full(len(t), f)) * g for f, g in ((329.6, .4), (493.9, .4), (659.3, .3), (987.8, .2))) * np.clip((t - 2.6) / 2.1, 0, 1) ** 1.5 * np.clip((4.78 - t) / .05, 0, 1)
    put(x, sweep(1.0, 300, 6000, .6) * T(1.0) ** 2.5, 3.78, .8)
    put(x, boom(1.6, 115, 26, .13, .65), 4.8, 1.4)
    put(x, splinters(1.8, 90, 1600, 7500), 4.8, .9)
    put(x, wind(1.9, 300, 800, .6) * env(T(1.9), .05, .7), 4.85, .4)
    for i, f in enumerate((659.3, 987.8, 1318.5, 1975.5)): put(x, glass(f, 1.7, .6), 4.9 + i * .1, .25)
    save('dying', room(x, 1.5, .32), 1.7)


for make in (rise, roar, spikes, charge, launch, grab, dock, cut, avalanche, zero, freeze, melt, dying): make()

#!/usr/bin/env python3
"""The score of Orathion's scenes, written and played from nothing: every instrument here is a sum of waves, no recording is used.

One theme each. His is four low notes that never reach home (D, E flat, A flat, G). The player's is the same step upwards,
and it does (A, B flat, D, F). It is heard alone when they look at their own world, under the shield in halves, and whole only
when the planet goes back up. Times are in ticks of the scenes (20 a second): change them only together with the scenes.

usage: orathion_score.py [name ...]     (writes assets/arsmagica2/sounds/orathion/score, stereo)
needs: ffmpeg, numpy, scipy
"""
import os
import subprocess
import sys
import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds/orathion/score')
NAMES = dict(C=0, D=2, E=4, F=5, G=7, A=9, B=11)
SIZE = 2048
rng = np.random.default_rng(1)


def hz(note):
    """'Eb3' or a midi number."""
    if isinstance(note, str):
        step = NAMES[note[0]] + note.count('b', 1) * -1 + note.count('#')
        note = 12 * (int(note[-1]) + 1) + step
    return 440 * 2 ** ((note - 69) / 12)


def table(weights):
    wave = np.zeros(SIZE)
    x = 2 * np.pi * np.arange(SIZE) / SIZE
    for n, w in enumerate(weights, 1):
        if w > 1e-5: wave += w * np.sin(n * x + (n * n * .7) % 6.28)
    return wave / np.sqrt((wave ** 2).mean())


def saw(f, tilt):
    """Harmonics of a bowed string or a horn: `tilt` 1 is a bare saw, 2 is dark."""
    return table([1 / n ** tilt * min(1, (9000 / (f * n)) ** 4) for n in range(1, min(200, int(15000 / f) + 1))])


VOWELS = dict(ah=((620, 230, 1), (1100, 280, .38), (2800, 600, .1)), oh=((400, 190, 1), (780, 220, .3), (2700, 600, .05)), oo=((310, 150, 1), (650, 200, .12), (2500, 500, .02)))


def voice(f, vowel):
    return table([sum(g * np.exp(-((f * n - c) / w) ** 2 / 2) for c, w, g in VOWELS[vowel]) + .16 / n ** 1.4 for n in range(1, int(8000 / f) + 1)])


def play(wave, freq):
    phase = np.cumsum(freq) / RATE * SIZE + rng.random() * SIZE
    i = phase.astype(np.int64)
    u = phase - i
    return wave[i % SIZE] * (1 - u) + wave[(i + 1) % SIZE] * u


def ramp(n, attack, release, hold=1.0):
    """Rises and falls like a breath; `hold` is the level it leans to before the release."""
    t, d = np.arange(n) / RATE, n / RATE
    up = np.clip(t / max(attack, 1e-3), 0, 1)
    down = np.clip((d - t) / max(release, 1e-3), 0, 1)
    lean = 1 + (hold - 1) * np.clip((t - attack) / max(d - attack, .01), 0, 1)
    return np.sin(up * np.pi / 2) ** 2 * np.sin(down * np.pi / 2) ** 2 * lean


def low(x, cut, order=2):
    return sosfilt(butter(order, cut, fs=RATE, output='sos'), x, axis=0)


def high(x, cut, order=2):
    return sosfilt(butter(order, cut, 'high', fs=RATE, output='sos'), x, axis=0)


class Piece:
    def __init__(self, ticks, tail=2.0):
        self.n = int((ticks / 20 + tail) * RATE)
        self.dry, self.wet = np.zeros((self.n, 2)), np.zeros((self.n, 2))

    def put(self, sound, tick, gain=0, pan=0.0, room=.5):
        at = int(tick / 20 * RATE)
        if at < 0: sound, at = sound[-at:], 0
        sound = sound[:self.n - at]
        g = 10 ** (gain / 20)
        a = (pan + 1) * np.pi / 4
        two = sound if sound.ndim == 2 else np.stack([sound * np.cos(a), sound * np.sin(a)], 1) * 1.2
        self.dry[at:at + len(two)] += two * g
        self.wet[at:at + len(two)] += two * g * room

    # ---------------------------------------------------------------- the orchestra

    def section(self, notes, tick, ticks, gain, waves, attack, release, hold, players, spread, wobble, room, glide=None):
        n = int(ticks / 20 * RATE + release * RATE)
        t = np.arange(n) / RATE
        env = ramp(n, attack, release, hold)
        for note in notes if isinstance(notes, (list, tuple)) else [notes]:
            f = hz(note)
            to = hz(glide) / f if glide else 1
            dark, bright = waves(f)
            for p in range(players):
                cents = spread * (rng.random() * 2 - 1)
                vib = wobble * np.sin(2 * np.pi * (4.7 + rng.random()) * t + rng.random() * 6) * np.clip(t / .7, 0, 1)
                drift = 3 * np.sin(2 * np.pi * (.2 + .3 * rng.random()) * t + rng.random() * 6)
                freq = f * 2 ** ((cents + vib + drift) / 1200) * to ** np.linspace(0, 1, n)
                e = env ** (1 + .3 * rng.random())
                x = play(dark, freq) * (1 - .8 * e) + play(bright, freq) * .8 * e if bright is not None else play(dark, freq)
                self.put(x * e * .13 / np.sqrt(players), tick + 40 * .012 * rng.random(), gain, (p / max(1, players - 1) - .5) * 1.5, room)

    def strings(self, notes, tick, ticks, gain=0, attack=.6, release=.8, hold=1.0, room=.6, glide=None, players=6):
        self.section(notes, tick, ticks, gain, lambda f: (saw(f, 2.0), saw(f, 1.25)), attack, release, hold, players, 9, 9, room, glide)

    def horns(self, notes, tick, ticks, gain=0, attack=.12, release=.5, hold=.8, room=.6):
        self.section(notes, tick, ticks, gain, lambda f: (saw(f, 2.6), saw(f, 1.1)), attack, release, hold, 4, 5, 3, room)

    def choir(self, notes, tick, ticks, gain=0, vowel='ah', attack=.7, release=1.0, hold=1.0, room=.9):
        self.section(notes, tick, ticks, gain, lambda f: (voice(f, vowel), None), attack, release, hold, 7, 14, 16, room)

    def solo(self, line, gain=0, room=.7, bright=1.5):
        """One cello or violin: (note, tick, ticks) joined by the bow."""
        for note, tick, ticks in line:
            f = hz(note)
            n = int((ticks / 20 + .35) * RATE)
            t = np.arange(n) / RATE
            vib = 14 * np.sin(2 * np.pi * 5.3 * t) * np.clip((t - .15) / .6, 0, 1)
            scoop = -45 * np.exp(-t / .05)
            x = play(saw(f, bright), f * 2 ** ((vib + scoop) / 1200))
            x = x + .02 * high(rng.standard_normal(n), 2500) * 3
            body = x + .6 * sosfilt(butter(2, [260, 520], 'band', fs=RATE, output='sos'), x)
            self.put(body * ramp(n, .16, .35, .85) * .12, tick, gain, -.15, room)

    def pluck(self, note, tick, gain=0, pan=0.0, ring=1.6, room=.6, soft=1.0):
        """A felted piano, or with a short `ring` the low strings struck by the bow."""
        f = hz(note)
        n = int(ring * 2.2 * RATE)
        t = np.arange(n) / RATE
        x = np.zeros(n)
        for h in range(1, 13):
            g = f * h * np.sqrt(1 + .0004 * h * h)
            if g > 12000: break
            x += np.sin(2 * np.pi * g * t + h) / h ** (1.1 + .5 * soft) * np.exp(-t * (1 + .45 * h) / ring * 2)
        x += .05 * low(rng.standard_normal(n), 1800) * np.exp(-t / .012)
        self.put(x * np.clip(t / .004, 0, 1) * .22, tick, gain, pan, room)

    def bell(self, note, tick, gain=0, pan=0.0, ring=3.0, room=.9):
        f = hz(note)
        n = int(ring * 1.6 * RATE)
        t = np.arange(n) / RATE
        x = sum(g * np.sin(2 * np.pi * f * r * t + r) * np.exp(-t * d / ring) for r, g, d in ((.5, .3, 2), (1, 1, 3), (1.19, .35, 4), (2, .55, 5), (2.76, .4, 7), (4.1, .22, 10), (5.4, .15, 14)))
        self.put(x * np.clip(t / .002, 0, 1) * .11, tick, gain, pan, room)

    def drum(self, tick, gain=0, pan=0.0, size=1.0, room=.55):
        """A skin a metre wide. The knock at 180 Hz is what a phone lets through."""
        n = int(1.6 * RATE)
        t = np.arange(n) / RATE
        f = (46 + 70 * np.exp(-t / .03)) / size
        x = np.sin(2 * np.pi * np.cumsum(f) / RATE) * np.exp(-t / (.34 * size))
        x += .5 * np.sin(2 * np.pi * np.cumsum(f * 2.9) / RATE) * np.exp(-t / .11)
        x += .5 * low(rng.standard_normal(n), 900) * np.exp(-t / .03) + .12 * high(rng.standard_normal(n), 1500) * np.exp(-t / .008)
        self.put(np.tanh(1.6 * x) * .5, tick, gain, pan, room)

    def blow(self, tick, gain=0, note='D1'):
        """The hit of a film trailer: the drum, a low cluster of horns falling in pitch and the room behind it."""
        self.drum(tick, gain + 2, 0, 1.3, .9)
        self.drum(tick + .3, gain - 2, .3, .8, .9)
        n = int(3.4 * RATE)
        t = np.arange(n) / RATE
        f = hz(note)
        for k, r in enumerate((1, 2, 2.996, 4.02, 6.03)):
            x = play(saw(f * r, 1.15), f * r * (1 - .03 * np.clip(t / 3, 0, 1)))
            self.put(low(x, 1500) * np.exp(-t / .9) * np.clip(t / .01, 0, 1) * .1, tick, gain - k, (-.4, .4, -.7, .7, 0)[k], .9)
        self.put(low(rng.standard_normal(n), 700) * np.exp(-t / .5) * .12, tick, gain, 0, 1)

    def rise(self, tick, ticks, gain=0, note='D2', stop=True):
        """Air and strings that only go up, cut where it ends."""
        n = int(ticks / 20 * RATE)
        t = np.linspace(0, 1, n)
        noise = rng.standard_normal((n, 2))
        air = np.zeros((n, 2))
        for lo, hi, a, b in ((200, 700, 0, .5), (600, 1800, .3, .8), (1600, 5000, .6, 1.05)):
            shape = np.clip(1 - abs(t - (a + b) / 2) / ((b - a) / 2 + .15), 0, 1) if b < 1 else np.clip((t - a) / (1 - a), 0, 1)
            air += sosfilt(butter(2, [lo, hi], 'band', fs=RATE, output='sos'), noise, axis=0) * shape[:, None]
        cut = np.ones(n) if not stop else np.clip((1 - t) * n / (.02 * RATE), 0, 1)
        self.put(air * (t ** 2 * cut)[:, None] * .22, tick, gain, 0, .5)
        for k in range(4):
            f = hz(note) * 2 ** (k * 7 / 12)
            x = play(saw(f, 1.4), f * 2 ** (t * 1.0) * (1 + .003 * np.sin(2 * np.pi * 7 * t * n / RATE + k)))
            self.put(x * t ** 2.2 * cut * .05, tick, gain, (k - 1.5) / 2, .7)

    def pulse(self, notes, tick, until, step, gain=0, grow=0.0, accent=4, ring=.22):
        """Low strings in short strokes: the engine of every chase."""
        k, at = 0, tick
        while at < until - .01:
            u = (at - tick) / max(1, until - tick)
            g = gain + grow * u + (3 if k % accent == 0 else -1.5)
            note = notes[k % len(notes)]
            f = hz(note)
            n = int((ring + .25) * RATE)
            t = np.arange(n) / RATE
            for side in (-1, 1):
                x = play(saw(f, 1.3), np.full(n, f * 2 ** (side * 6 / 1200))) * np.exp(-t / ring) * np.clip(t / .008, 0, 1)
                x += .15 * high(rng.standard_normal(n), 1800) * np.exp(-t / .02)
                self.put(low(x, 2600) * .16, at, g, side * .45, .35)
            k, at = k + 1, at + step

    def drone(self, notes, tick, ticks, gain=0, attack=2.0, release=2.0):
        self.strings(notes, tick, ticks, gain, attack, release, 1, .5, None, 4)
        n = int((ticks / 20 + release) * RATE)
        t = np.arange(n) / RATE
        air = sosfilt(butter(2, [300, 900], 'band', fs=RATE, output='sos'), rng.standard_normal((n, 2)), axis=0)
        slow = .6 + .4 * np.sin(2 * np.pi * .11 * t + 1)
        self.put(air * (slow * ramp(n, attack, release))[:, None] * .035, tick, gain, 0, .8)

    # ---------------------------------------------------------------- the hall and the desk

    def mix(self):
        n = int(4.2 * RATE)
        t = np.arange(n) / RATE
        hall = np.random.default_rng(7).standard_normal((n, 2)) * np.exp(-t / .75)[:, None]
        hall = high(low(hall, 5200, 1), 160, 1)
        hall[:int(.004 * RATE)] = 0
        hall /= np.sqrt((hall ** 2).sum(0))
        late = np.stack([fftconvolve(self.wet[:, c], hall[:, c])[:self.n] for c in (0, 1)], 1)
        late = np.roll(late, int(.028 * RATE), 0)
        late[:int(.028 * RATE)] = 0
        x = high(self.dry + .55 * late, 28)
        # what a phone cannot play gets a shadow an octave above
        bass = low(x, 130, 2)
        x += .5 * high(np.tanh(4 * bass) / 2.2, 180) * .5
        return x


# ==================================================================== the scenes

HIS = ('D', 'Eb', 'Ab', 'G')


def his(p, tick, step, gain=0, octave=2):
    """His theme in horns, two octaves."""
    for k, name in enumerate(HIS):
        long = step * (1 if k < 3 else 2)
        p.horns([name + str(octave), name + str(octave + 1)], tick + k * step, long, gain, .1, .5)


def ours(p, tick, step, gain=0, octave=4, solo=True):
    line = [(n, tick + k * step, step * (2.4 if k == 3 else 1)) for k, n in enumerate(('A%d' % octave, 'Bb%d' % octave, 'D%d' % (octave + 1), 'F%d' % (octave + 1)))]
    if solo: p.solo(line, gain)
    else:
        for n, t, d in line: p.horns(n, t, d, gain, .1, .6)


def call():
    """Voice and call: sunset, the sky opens at 156, the hand at 212, the flight at 283, caught at 356, taken at 418, gone at 474."""
    p = Piece(510)
    p.drone(['D2', 'A2'], 0, 150, -3, 1.5)
    p.solo([('D4', 14, 22), ('F4', 36, 12), ('E4', 48, 26)], -7)
    p.bell('D4', 70, -9)
    p.strings(['D3', 'Ab3'], 70, 40, -6, .9, .8)
    p.bell('Ab3', 112, -9)
    p.strings(['D3', 'Eb4', 'Ab4'], 108, 46, -7, 1.4, .1, 1.5)
    p.rise(118, 38, -5, 'D3')
    p.blow(156, 0)
    p.choir(['D4', 'Eb4', 'Ab4'], 158, 50, -4, 'ah', .5, 1.5)
    p.choir(['D3', 'A3'], 158, 60, -5, 'oh', .4, 1.5)
    his(p, 193, 14, -4)
    p.strings(['D5', 'Eb5'], 193, 88, -13, 1.5, .3, 1.6)
    p.pulse(['D2', 'D2', 'D3', 'D2', 'Eb2', 'D2', 'F2', 'D2'], 250, 356, 3, -6, 5)
    for t in range(250, 356, 12): p.drum(t, -5 + (t - 250) / 40, (-.3, .3)[t // 12 % 2])
    p.blow(283, -4)
    for chord, t in ((('D3', 'F3', 'A3', 'D4'), 283), (('Bb2', 'F3', 'Bb3', 'D4'), 301), (('G2', 'Bb3', 'D4', 'G4'), 319), (('A2', 'C#4', 'E4', 'A4'), 337)):
        p.strings(chord, t, 18, -5, .12, .3, 1.2)
        p.horns(chord[0], t, 16, -5)
    p.solo([('A4', 283, 18), ('Bb4', 301, 18), ('D5', 319, 18), ('E5', 337, 16)], -4, bright=1.3)
    p.blow(356, 2)
    p.drone(['D2', 'Eb2'], 358, 60, -3, .4, .5)
    for t in range(362, 384, 9): p.drum(t, -9, 0, 1.2)
    p.choir(['A4', 'D5'], 382, 34, -5, 'oo', .5, .8)
    for k, n in enumerate(('A4', 'D5', 'E5', 'A5')): p.bell(n, 384 + 5 * k, -11, (-.5, .5)[k % 2])
    p.rise(418, 44, -4, 'D2')
    p.choir(['D3', 'Ab3', 'D4'], 418, 42, -3, 'ah', .4, .2, 1.4)
    for t in range(418, 460, 7): p.drum(t, -5, (-.4, .4)[t // 7 % 2])
    p.blow(462, -2)
    p.bell('D4', 482, -8)
    p.drone('D2', 470, 30, -8, .5, 1)
    return p


def arrival():
    """Falls until 104, raises the ground at 157, silence at 216, the planets give at 262, he is there at 366 and whole at 424."""
    p = Piece(583)
    p.strings(['D5', 'A5'], 0, 100, -11, .3, .2, 1.3, glide='D4')
    p.choir(['D4', 'A4'], 0, 96, -7, 'oo', .4, .4)
    p.pulse(['D3', 'A2', 'D3', 'F3'], 30, 102, 4, -10, 5)
    p.rise(56, 48, -6, 'D2')
    p.blow(104, -2)
    p.drone('D2', 108, 48, -5, .5, .5)
    p.solo([('A3', 112, 12), ('Bb3', 124, 12), ('D4', 136, 20)], -5)
    p.rise(128, 29, -7, 'D3')
    p.blow(157, -3)
    for chord, t, d in ((('Bb2', 'F3', 'D4', 'Bb4'), 157, 20), (('F2', 'C4', 'F4', 'A4'), 177, 20), (('C3', 'G3', 'E4', 'C5'), 197, 19)):
        p.strings(chord, t, d, -4, .1, .4)
        p.horns(chord[:2], t, d, -4)
    ours(p, 157, 12, -5, 4, False)
    for t in range(157, 214, 10): p.drum(t, -5, (-.3, .3)[t // 10 % 2])
    p.drum(214, 0, 0, 1.3)
    p.bell('D5', 222, -9, .3)
    p.solo([('D4', 226, 20), ('C4', 246, 14), ('A3', 260, 26)], -7)
    p.drone(['D2'], 220, 100, -7, 2, .3)
    for k, n in enumerate(('D5', 'A5', 'Eb5', 'Ab5', 'D6', 'A5', 'Eb6', 'Ab5', 'D6', 'Ab6', 'Eb6', 'A6')): p.bell(n, 262 + 6 * k, -14 + k * .4, (-.7, .7)[k % 2], 1.6)
    p.choir(['D4', 'Eb4'], 289, 74, -8, 'oo', 2.2, .05, 2)
    p.choir(['Ab4', 'D5'], 320, 43, -8, 'ah', 1.6, .05, 2)
    p.rise(296, 69, -1, 'D2')
    for k, t in enumerate(range(336, 364, 7)): p.drum(t, -10 + 2 * k, 0, 1.2)
    p.blow(366, 4)
    p.choir(['D3', 'Ab3', 'D4', 'Eb4', 'Ab4'], 370, 52, -4, 'ah', .3, .8, 1.2)
    for k in range(7): p.drum(384 + 6 * k, -6 + .5 * k, (-.4, .4)[k % 2])
    p.blow(424, 1)
    his(p, 424, 15, -1)
    his(p, 424, 15, -4, 1)
    p.choir(['D4', 'F4', 'A4', 'D5'], 424, 15, -4, 'ah', .15, .3)
    p.choir(['Eb4', 'G4', 'Bb4', 'Eb5'], 439, 15, -4, 'ah', .15, .3)
    p.choir(['Ab3', 'D4', 'Ab4', 'D5'], 454, 15, -4, 'ah', .15, .3)
    p.choir(['G3', 'Bb3', 'D4', 'G4'], 469, 32, -4, 'ah', .15, 1.2)
    for t in (424, 432, 439, 447, 454, 458, 462, 469): p.drum(t, -2, (-.3, .3)[t % 2])
    p.drone(['D2', 'Ab2'], 498, 60, -4, .8, 1.5)
    p.strings(['D5', 'Eb5'], 500, 46, -14, 1.2, .3, 1.6)
    for t in range(500, 546, 11): p.drum(t, -10, 0, 1.3)
    p.blow(546, -5)
    p.bell('Ab3', 566, -10)
    return p


def fall():
    """The planet, until the hands are up: torn out at 127, given at 189, thrown at 239, seen at 384, home at 453, ready at 546,
    both worlds from afar at 561, contact at 674."""
    p = Piece(702, 1.2)
    p.drone(['D2', 'Eb3'], 0, 112, -5, 1.2, .4)
    his(p, 14, 17, -6)
    p.choir(['D3', 'Ab3'], 44, 68, -8, 'oh', 1, .4)
    p.rise(88, 39, -5, 'D2')
    p.blow(127, 0)
    p.pulse(['D2', 'D2', 'Eb2', 'D2', 'Ab2', 'D2', 'Eb2', 'D2'], 139, 236, 4, -6, 4)
    for t in range(139, 236, 16): p.drum(t, -5, (-.3, .3)[t // 16 % 2])
    for chord, t, d in ((('D3', 'A3', 'D4'), 162, 14), (('Eb3', 'Bb3', 'Eb4'), 176, 13), (('Ab3', 'D4', 'Ab4', 'C5'), 189, 24), (('G3', 'Eb4', 'G4', 'B4'), 213, 25)):
        p.choir(chord, t, d, -4, 'ah', .2, .3, 1.3)
        p.horns(chord[0].replace('3', '2'), t, d, -4)
    p.rise(205, 34, -4, 'D3')
    p.blow(239, 3)
    p.drone(['D2', 'Ab2'], 244, 62, -5, .5, .6)
    p.choir(['D3', 'Eb3'], 252, 50, -7, 'oh', .6, .3)
    p.blow(304, -6)
    # the world comes down: slow, and larger than everything so far
    for note, t in (('D', 315), ('Eb', 336), ('Ab', 407), ('G', 430)):
        p.horns([note + '1', note + '2', note + '3'], t, 20, -1, .25, .6, .9)
        p.drum(t, 0, 0, 1.4)
    p.choir(['D4', 'Eb4', 'A4'], 315, 40, -6, 'ah', .8, .5)
    for t in range(360, 406, 11):
        p.drum(t, -9, 0, 1.2, .3)
        p.drum(t + 3.2, -13, 0, 1.1, .3)
    p.strings(['D6', 'Eb6'], 362, 44, -17, 1.6, .15, 2)
    p.strings(['D4', 'Ab4', 'Eb5'], 384, 22, -10, .8, .1, 1.6)
    p.choir(['D4', 'Ab4', 'D5', 'Eb5'], 407, 44, -5, 'ah', .3, .8)
    p.pulse(['D3', 'Eb3'], 407, 450, 2, -11, 3, 8, .1)
    # their own world behind them
    p.strings(['Bb2', 'F3', 'D4'], 453, 23, -9, .5, .5)
    p.strings(['F2', 'C4', 'A4'], 475, 22, -8, .4, .6)
    ours(p, 455, 10, -4)
    for k, n in enumerate(('F4', 'Bb4', 'D5', 'F5', 'C5', 'A4', 'F4')): p.pluck(n, 455 + 6 * k, -9, (-.4, .4)[k % 2])
    # and what they do about it
    p.pulse(['D2', 'A2', 'D3', 'A2', 'D3', 'F3', 'D3', 'A2'], 497, 545, 3, -8, 6)
    for chord, t in ((('D3', 'A3', 'F4'), 497), (('Bb2', 'F3', 'D4', 'F4'), 509), (('C3', 'G3', 'E4', 'G4'), 521), (('D3', 'A3', 'D4', 'A4'), 533)):
        p.strings(chord, t, 12, -5, .15, .3, 1.2)
        p.horns(chord[0], t, 11, -5)
    for t in (497, 509, 521, 527, 533, 536, 539, 542): p.drum(t, -5, (-.3, .3)[t % 2])
    p.rise(512, 33, -4, 'D3')
    p.blow(546, 1)
    p.choir(['D4', 'A4', 'D5', 'F5'], 546, 14, -4, 'ah', .1, .4)
    # from so far away that both worlds fit: almost nothing moves, and it is about to
    p.drone(['D1', 'D2', 'A2'], 561, 46, -2, .3, .8)
    p.strings(['D5', 'A5', 'Eb6'], 563, 40, -13, 1.2, .2, 1.8)
    p.choir(['D3', 'A3', 'Eb4'], 565, 38, -6, 'oh', .9, .5)
    for t in (561, 577, 593): p.drum(t, -1, 0, 1.5)
    p.rise(585, 20, -5, 'D3')
    # and all the way down to the one between them
    p.pulse(['D2', 'D2', 'D3', 'D2', 'F2', 'D2', 'G2', 'Ab2'], 601, 672, 3, -4, 4)
    for t in range(601, 672, 6): p.drum(t, -5 + (t - 601) / 30, (-.35, .35)[t // 6 % 2])
    for chord, t, d in ((('D3', 'F4', 'A4', 'D5'), 601, 26), (('Bb2', 'F4', 'Bb4', 'D5'), 627, 13), (('G2', 'G4', 'Bb4', 'D5'), 640, 17), (('A2', 'E4', 'A4', 'C#5'), 657, 16)):
        p.choir(chord[1:], t, d, -3, 'ah', .15, .3, 1.2)
        p.horns([chord[0], chord[0][:-1] + str(int(chord[0][-1]) + 1)], t, d, -3)
    p.blow(674, 2)
    p.strings(['D5', 'Eb5'], 676, 17, -10, .3, .05, 2)
    p.blow(693, 5)
    p.drone(['D2', 'A2'], 695, 14, -4, .2, 1)
    return p


def hold():
    """While it is held: thirty seconds that come back to their beginning, half of the player's theme over and over."""
    ticks = 576
    p = Piece(ticks * 2, 0)
    for lap in range(2):
        for bar in range(12):
            t = lap * ticks + bar * 48
            root = ('D', 'D', 'Bb', 'Bb', 'G', 'G', 'A', 'A', 'D', 'Bb', 'G', 'A')[bar]
            o = 2 if root in 'DG' else 1
            p.pulse([root + str(o), root + str(o), root + str(o + 1), root + str(o)] * 2, t, t + 48, 3, -7, 0, 8)
            p.drum(t, -3, 0, 1.3)
            p.drum(t + 24, -7, .3)
            p.drum(t + 30, -9, -.3)
            if bar % 2: [p.drum(t + 36 + 3 * k, -10 + k, .4) for k in range(4)]
            chord = dict(D=('D3', 'A3', 'F4'), Bb=('Bb2', 'F3', 'D4'), G=('G3', 'D4', 'Bb4'), A=('A2', 'E4', 'C#4'))[root]
            p.strings(chord, t, 48, -7, .5, .5)
            p.choir([n[:-1] + str(int(n[-1]) + 1) for n in chord[1:]], t, 46, -9, 'ah', 1, .6)
        for bar, line in ((0, (('A4', 0, 24), ('Bb4', 24, 24), ('D5', 48, 40))), (4, (('A4', 0, 24), ('Bb4', 24, 24), ('E5', 48, 40))), (8, (('D5', 0, 36), ('C5', 36, 12), ('Bb4', 48, 48), ('A4', 96, 40), ('C#5', 144, 44)))):
            p.solo([(n, lap * ticks + bar * 48 + t, d) for n, t, d in line], -4, bright=1.35)
    whole = p.mix()
    n = int(ticks / 20 * RATE)
    # the second lap already carries the echo of the first: it closes on itself
    return whole[n:2 * n]


def saved():
    """Given back: here 0 is 726 of the planet's scene, and the hands open at 7."""
    p = Piece(80, 2.5)
    p.rise(0, 12, -4, 'D3')
    p.blow(12, 4, 'F1')
    for chord, t, d in ((('F2', 'C3', 'A3', 'F4'), 12, 16), (('Bb2', 'F3', 'D4', 'Bb4'), 28, 14), (('F2', 'C4', 'A4', 'C5'), 42, 34)):
        p.strings(chord, t, d, -2, .08, .9)
        p.horns(chord[:3], t, d, -3, .08, .8)
        p.choir([n[:-1] + str(int(n[-1]) + 1) for n in chord[1:]], t, d, -5, 'ah', .15, 1.2)
    ours(p, 12, 8, -1, 4, False)
    for t in (12, 20, 28, 35, 42): p.drum(t, -1, (-.3, .3)[t % 2])
    return p


def ending():
    """The scene after it: healed at 112, five worlds from 144, the book at 247, the last voice at 326, dark at 422.
    And after the dark, him: seen from 448, awake at 512, gone at 534."""
    p, z = Piece(560, 1), 0
    p.drone(['F2', 'C3'], 0, 80, -8, 1, 1)
    # on the knees, and up again
    p.solo([('F4', z + 8, 18), ('E4', z + 26, 12), ('D4', z + 38, 12), ('C4', z + 50, 22)], -7)
    # the planet heals until 112
    for k in range(18): p.pluck(('C5', 'E5', 'G5', 'A5', 'C6', 'A5')[k % 6], z + 62 + 3 * k, -13 + .35 * k, (-.5, .5)[k % 2], 1.2)
    p.strings(['F2', 'C3', 'A3', 'E4'], z + 62, 52, -7, 1.8, .6, 1.4)
    p.rise(z + 88, 24, -10, 'C4', False)
    p.choir(['C4', 'G4', 'E5'], z + 112, 34, -6, 'ah', .3, 1.4)
    p.bell('C5', z + 112, -6)
    # five worlds, one chime each (they sound C, D, E, G and A)
    for k, (chord, t) in enumerate(((('C3', 'G3', 'E4'), 144), (('D3', 'A3', 'F4'), 160), (('E3', 'G3', 'C4', 'E4'), 176), (('G2', 'D4', 'B3', 'G4'), 192), (('A2', 'E4', 'C4', 'A4'), 208))):
        p.strings(chord, z + t, 16, -8 + k, .2, .5, 1.1)
        if k > 1: p.choir(chord[1:], z + t, 16, -10 + k, 'oo', .3, .6)
        p.pluck(chord[0], z + t, -7, 0, 2)
    p.strings(['F2', 'C3', 'A3', 'F4', 'C5'], z + 224, 24, -4, .15, 1.4)
    p.choir(['F4', 'A4', 'C5'], z + 224, 20, -7, 'ah', .2, 1.5)
    p.drum(z + 224, -6, 0, 1.3)
    # the book, and the player's theme for one piano
    for n, t in (('A4', 247), ('Bb4', 258), ('D5', 269), ('F5', 280), ('F3', 247), ('Bb2', 269), ('C5', 296), ('C3', 296)): p.pluck(n, z + t, -5, 0, 2.4)
    p.strings(['F3', 'C4'], z + 250, 60, -13, 1.5, 1)
    # it was not him who spoke
    p.drone(['D2', 'Eb2'], z + 320, 92, -5, 1.4, 1.4)
    p.choir(['D3', 'Ab3'], z + 328, 80, -9, 'oo', 1.6, 1.4)
    for k, n in enumerate(('D4', 'Eb4', 'Ab4', 'G4')): p.bell(n, z + 332 + 16 * k, -9, (-.4, .4)[k % 2])
    # his four notes, one short
    p.drone(['D2', 'A2'], 446, 62, -7, 1.6, .2)
    p.solo([('D3', 454, 15), ('Eb3', 469, 15), ('Ab3', 484, 26)], -5)
    p.rise(484, 28, -6, 'D2')
    p.blow(512, 1)
    p.choir(['D3', 'Eb3', 'Ab3', 'D4'], 512, 22, -3, 'ah', .1, .06, 1.3)
    p.drum(534, 0, 0, 1.4, .9)
    return p


def cut():
    """With the veteran: two worlds until 66, the push at 97, the veteran seen at 131, the mana from 187, the blade at 257,
    the first cut at 268, five more until 358, silence until it bursts at 416, and the ground again at 461."""
    p = Piece(512, 1.5)
    p.drone(['D1', 'D2', 'Ab2'], 0, 64, -3, .2, .5)
    p.choir(['D3', 'Ab3', 'Eb4'], 4, 56, -6, 'oh', 1, .3)
    for t in (0, 16, 32, 48): p.drum(t, -1, 0, 1.5)
    p.rise(62, 35, -3, 'D2')
    p.pulse(['D2', 'D2', 'Eb2', 'D2'], 66, 97, 3, -6, 5)
    p.blow(97, 4)
    # it is going badly
    p.drone(['D2'], 101, 86, -6, .4, .4)
    for t in (104, 116, 128, 140, 152, 164, 176): p.drum(t, -9, 0, 1.2, .3); p.drum(t + 3.2, -13, 0, 1.1, .3)
    p.strings(['D5', 'Eb5'], 102, 28, -14, .4, .3, 2)
    # hands behind the back, in no hurry
    p.solo([('A3', 133, 13), ('Bb3', 146, 13), ('D4', 161, 24)], -3)
    # and now all of it, into one hand
    p.strings(['D3', 'A3', 'D4'], 187, 26, -7, .4, .3)
    p.strings(['Bb2', 'F3', 'D4', 'F4'], 212, 20, -5, .3, .3, 1.2)
    p.strings(['D5', 'A5'], 214, 36, -11, 1.2, .02, 2)
    p.pulse(['D2', 'A2', 'D3', 'A2'], 190, 238, 3, -9, 6)
    for t in range(190, 238, 12): p.drum(t, -9 + (t - 190) / 10, (-.3, .3)[t // 12 % 2])
    p.rise(214, 36, -3, 'D3')
    # nothing at all while the blade is up
    p.blow(257, -3)
    p.blow(268, 6, 'Bb0')
    p.choir(['D4', 'F4', 'Bb4', 'D5'], 268, 22, -3, 'ah', .03, .8)
    p.horns(['Bb1', 'Bb2', 'F3'], 268, 22, -2, .05, .6)
    p.pulse(['Bb2', 'Bb2', 'D3', 'F3'], 280, 306, 2, -7, 5)
    # five more, each one sooner than the last
    for chord, t, d in ((('C3', 'G3', 'E4', 'G4'), 306, 16), (('D3', 'A3', 'F4', 'A4'), 322, 14), (('E3', 'B3', 'G4', 'B4'), 336, 12), (('F3', 'C4', 'A4', 'C5'), 348, 10), (('G3', 'D4', 'B4', 'D5'), 358, 9)):
        p.blow(t, -1)
        p.strings(chord, t, d, -3, .04, .1)
        p.horns(chord[:2], t, d, -3, .04, .1)
        p.choir([n[:-1] + str(int(n[-1]) + 1) for n in chord[2:]], t, d, -5, 'ah', .05, .1)
        for k in range(3, d - 2, 3): p.drum(t + k, -7, (-.35, .35)[k % 2])
    # the pieces hang there, and nobody breathes
    p.strings(['D6', 'A6'], 372, 40, -17, 1, .02, 2)
    p.bell('D4', 393, -10)
    p.blow(416, 7, 'F0')
    for chord, t, d in ((('F2', 'C3', 'A3', 'F4'), 416, 16), (('Bb2', 'F3', 'D4', 'Bb4'), 432, 14), (('C3', 'G3', 'E4', 'C5'), 446, 15), (('F2', 'C4', 'A4', 'C5'), 461, 34)):
        p.strings(chord, t, d, -3, .08, .9)
        p.horns(chord[:3], t, d, -3, .08, .8)
        p.choir([n[:-1] + str(int(n[-1]) + 1) for n in chord[1:]], t, d, -5, 'ah', .15, 1.2)
        p.drum(t, -1, (-.3, .3)[t % 2])
    return p


def lost():
    """The shield goes out until 58, the arena at 80, the player's own world at 128, and then his voice at 180."""
    p = Piece(282)
    p.blow(18, -2)
    p.strings(['D5', 'Ab5'], 0, 20, -9, .1, .3)
    p.solo([('F4', 24, 12), ('D4', 36, 10), ('Bb3', 46, 9), ('A3', 55, 20)], -4)
    p.drone(['D2'], 22, 58, -6, .6, .2)
    p.rise(58, 22, -3, 'D2')
    p.blow(80, 3)
    p.choir(['D3', 'Ab3', 'Eb4'], 97, 30, -6, 'oh', .8, .05, 1.8)
    for t in (100, 109, 118): p.drum(t, -7, 0, 1.4)
    p.blow(128, 6)
    his(p, 176, 18, -6)
    p.drone(['D2', 'Ab2'], 170, 90, -7, 1.5, 1.4)
    p.bell('D3', 180, -6)
    return p


LOUD = dict(call=-17, arrival=-16.5, fall=-16.5, hold=-19, saved=-14, ending=-19, cut=-16, lost=-17)
PIECES = dict(call=call, arrival=arrival, fall=fall, hold=hold, saved=saved, ending=ending, cut=cut, lost=lost)


def write(name):
    global rng
    rng = np.random.default_rng(len(name) * 101 + ord(name[0]))
    p = PIECES[name]()
    x = p if isinstance(p, np.ndarray) else p.mix()
    if name != 'hold': x[-int(.4 * RATE):] *= np.linspace(1, 0, int(.4 * RATE))[:, None]
    x = x / np.sqrt((x ** 2).mean())
    os.makedirs(OUT, exist_ok=True)
    # to the loudness, with the peaks rounded off instead of cut
    gain = 10 ** (LOUD[name] / 20) * 1.1
    for _ in range(3):
        y = gain * x
        over = abs(y) > .6
        y[over] = np.sign(y[over]) * (.6 + .36 * np.tanh((abs(y[over]) - .6) / .36))
        said = subprocess.run(['ffmpeg', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-af', 'ebur128', '-f', 'null', '-'], input=y.astype('<f4').tobytes(), capture_output=True).stderr.decode()
        loud = float(said.rsplit('I:', 1)[1].split('LUFS')[0])
        gain *= 10 ** ((LOUD[name] - loud) / 20)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-c:a', 'libvorbis', '-q:a', '2', '-map_metadata', '-1', os.path.join(OUT, name + '.ogg')], input=y.astype('<f4').tobytes(), check=True)
    print(name, '%.1f s' % (len(y) / RATE), '%.1f LUFS' % loud, 'peak %.2f' % abs(y).max(), os.path.getsize(os.path.join(OUT, name + '.ogg')) // 1024, 'KB', flush=True)


if __name__ == '__main__':
    for name in sys.argv[1:] or PIECES: write(name)

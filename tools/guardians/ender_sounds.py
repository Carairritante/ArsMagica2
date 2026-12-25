#!/usr/bin/env python3
"""Builds the Ender Guardian's sounds out of recordings: beasts, thunder, blasts, cloth, stone and ice, slowed, turned
backwards and laid over each other. The recordings come from earshot (https://github.com/Leonxlnx/earshot, MIT), which
renders them from public domain (CC0) recordings and lets what it renders be used freely; sources in ender_sounds.md.

What is heard on a phone or a laptop is above 250 Hz, so the bass of every sound also gets overtones up there (weight).

usage: ender_sounds.py [name ...]   (writes assets/arsmagica2/sounds/guardian/ender and mob/enderguardian, mono so that they have a place in the world)
needs: ffmpeg, pip install "earshot @ git+https://github.com/Leonxlnx/earshot@613c867"
"""
import os
import subprocess
import sys
import numpy as np
from scipy.signal import butter, sosfilt, sosfiltfilt
from earshot import recipe
from earshot.synth import master

RATE = 48000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds')


def S(sound, pitch=0, gain=0, at=0, **more):
    """A recording: semitones lower or higher, dB against the others, when it starts in seconds. Of `more`, cut is the part
    used, in the recording's own seconds (played backwards or not), and ends says when it ends instead of when it starts."""
    return dict(sound=sound, pitch=pitch, gain=gain, at=at, **more)


def laid(layer, seed):
    """What earshot understands: it cuts after it has changed the pitch and turned the recording round."""
    layer = dict(layer)
    ends, slower = layer.pop('ends', None), 2 ** (-layer.get('pitch', 0) / 12)
    if 'cut' in layer:
        a, b = layer['cut']
        if layer.get('reverse'):
            whole = len(recipe._take(layer['sound'], seed + layer.get('seed', 0), {})[0]) / RATE
            a, b = whole - b, whole - a
        layer['cut'] = [max(0, a * slower), b * slower]
        if ends is not None: layer['at'] = max(0, ends - (b - a) * slower)
    return layer


def sub(hz, to, dur, gain=0, at=0, decay=None):
    return dict(source='sine', hz=hz, to=to, dur=dur, gain=gain, at=at, decay=decay or dur * .8)


def air(dur, low, high, gain=0, at=0, **more):
    return dict(source='noise', dur=dur, highpass=low, lowpass=high, gain=gain, at=at, **more)


def band(x, low, high):
    return sosfiltfilt(butter(2, [low, high], 'band', fs=RATE, output='sos'), x)


def weight(x, amount):
    """Overtones of the bass, where small speakers can play them."""
    low = band(x, 32, 170)
    over = band(np.tanh(low / (np.abs(low).max() + 1e-9) * 5) + .5 * np.abs(low) / (np.abs(low).max() + 1e-9), 180, 1100)
    return x + amount * np.abs(x).max() * over / (np.abs(over).max() + 1e-9)


def measured(x):
    """LUFS of its loudest 400 ms."""
    return master.loudness(np.stack([x, x], 1) / np.sqrt(2))


def clear(x, under=4.0, most=10.0):
    """What small speakers can play, brought up to `under` dB below the whole."""
    split = butter(2, 250, 'high', fs=RATE, output='sos')
    for _ in range(4):
        high = sosfiltfilt(split, x)
        lacks = measured(x) - under - measured(high)
        if lacks < .3 or most <= 0: break
        step = min(lacks, most, 4)
        most -= step
        x = x + high * (10 ** (step / 20) - 1)
    return x


def loud(x, lufs, peak=.93):
    """Up to the loudness, the tops rounded instead of cut."""
    for _ in range(6):
        x = x * 10 ** ((lufs - measured(x)) / 20)
        top = np.abs(x) > .6 * peak
        x[top] = np.sign(x[top]) * (.6 * peak + .4 * peak * np.tanh((np.abs(x[top]) - .6 * peak) / (.4 * peak)))
    return x


def build(name, layers, lufs, seconds, space='room', over=.35, seed=0):
    y, meta = recipe.render(dict(name=name.replace('/', '_'), layers=[laid(l, seed) for l in layers], space=space), seed=seed)
    x = np.asarray(y, float)
    x = x.mean(axis=1) if x.ndim > 1 else x
    x = x[:int(seconds * RATE)].copy()
    x = sosfilt(butter(2, 30, 'high', fs=RATE, output='sos'), x)
    x = loud(clear(weight(x, over)), lufs)
    fade = min(len(x) // 3, int(.35 * RATE)) if len(x) >= int(seconds * RATE) else int(.02 * RATE)
    x[-fade:] *= np.linspace(1, 0, fade) ** 2
    x[:48] *= np.linspace(0, 1, 48)
    path = os.path.join(OUT, name + '.ogg')
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-ar', '44100', '-c:a', 'libvorbis', '-q:a', '1', path], input=x.astype('<f4').tobytes(), check=True)
    print(name, '%.2f s' % (len(x) / RATE), *meta['checks']['warnings'])


G, M = 'guardian/ender/', 'mob/enderguardian/'
SOUNDS = {}


def sound(name, *takes, **how):
    """One sound; more than one take of it are played at random by the game."""
    for i, layers in enumerate(takes): SOUNDS[name + (str(i + 1) if len(takes) > 1 else '')] = (layers, dict(how, seed=i))


# ---------------------------------------------------------------- his voice: a lion, an elephant and a scream in one throat. The game plays it slower still.

sound(M + 'roar', *[[
    S('lion/roar', -3, 0, .05, seed=s, cut=[.08, 1.6]), S('lion/roar', -8, -3, seed=s + 1, cut=[.08, 1.5]), S('elephant/trumpet', -9, -5, .10, seed=s), S('scream/person', -12, -10, .12, cut=[.1, .85], fade_out=.8, lowpass=3800),
    S('bear/growl', -4, -6, .2, cut=[2.9, 4.1], fade_out=.4), S('fire/whoosh', -3, -9, .1), S('thunder/roll', 0, -10, .1, cut=[.1, 2.6], fade_out=1)] for s in (1, 2)],
    lufs=-6.5, seconds=3.1, space='hall', over=.25)
sound(M + 'idle',
      [S('bear/growl', -7, 0, 0, cut=[2.8, 3.8], fade_in=.15, fade_out=.4), S('horse/neigh', -15, -7, .2, cut=[.3, .9], fade_in=.2, fade_out=.3, lowpass=3000), S('cat/purr', -7, -7, 0, cut=[0, 1.2], fade_out=.5)],
      [S('lion/roar', -10, 0, 0, seed=2, cut=[.45, 1.3], fade_in=.2, fade_out=.3), S('cat/hiss', -9, -10, .1), S('cat/purr', -5, -8, 0, cut=[.6, 1.9], fade_out=.5)],
      [S('elephant/trumpet', -17, 0, 0, seed=2, cut=[.05, .75], fade_in=.25, fade_out=.4, lowpass=2600), S('bear/growl', -9, -4, .1, cut=[3.5, 4.4], fade_in=.2, fade_out=.3)],
      lufs=-12, seconds=2.2, space='hall')
sound(M + 'attack', [S('lion/roar', -2, 0, 0, seed=1, cut=[.08, .6], fade_out=.2), S('elephant/trumpet', -6, -6, .02, cut=[.05, .5], fade_out=.2), S('whoosh/heavy', -3, -5, 0, cut=[.2, .7]), S('bear/growl', -3, -5, 0, cut=[3.0, 3.6], fade_out=.2)],
      lufs=-8, seconds=1.1)
sound(M + 'hit', *[[
    S('punch/body', -4, 0, 0, seed=s), S('lion/roar', 2 - s, -3, .02, seed=s, cut=[.1 + .3 * (s - 1), .4 + .3 * (s - 1)], fade_out=.12), S('ice/crack', -3, -9, 0, cut=[0, .35], fade_out=.1)] for s in (1, 2, 3)],
    lufs=-11, seconds=.7)
sound(M + 'death', [
    S('lion/roar', -4, 0, 0, seed=2, glide=-13), S('elephant/trumpet', -8, -4, .1, seed=2, glide=-18), S('scream/person', -10, -8, .15, glide=-20, lowpass=3500),
    S('gong/hit', -7, -8, .1, cut=[0, 2.8], fade_out=2), S('thunder/crack', -4, -5, 0, seed=2, cut=[.1, 3], fade_out=2)],
      lufs=-7.5, seconds=4.4, space='cathedral')
sound(M + 'flap', *[[
    S('cloth/flag', -7, 0, 0, seed=s, cut=[.1, .75], fade_out=.2), S('whoosh_big/cape', -3, 0, 0, cut=[.1, 1]), S('wings/flap', -12, -7, .1, seed=s, cut=[0, .3], fade_out=.2)] for s in (0, 1)],
    lufs=-12, seconds=1.2)

# ---------------------------------------------------------------- his moves

sound(G + 'step', *[[
    S('suck/in', 0, -3, cut=[.15, .55], ends=.3), S('whoosh_big/reverse', 2, -2, cut=[.5, .88], ends=.32), S('horse/neigh', -14, -6, .15, cut=[.65, .98], fade_in=.15, fade_out=.25, lowpass=3200),
    S('explosion/far', -3, -2, .28, seed=1, cut=[0, .6], fade_out=.3), sub(95, 38, .5, -4, .28), S('whoosh/airy', -7, -5, .28, seed=s)] for s in (1, 2)],
    lufs=-10, seconds=1.2)
sound(G + 'claw', *[[
    S('sword/swing', -4, -1, 0, seed=s), S('sword/swing', -7, -2, .035, seed=s + 1), S('sword/swing', -2, -4, .07, seed=s + 2), S('velcro/rip', -3 - s, -7, .02, cut=[.15, .5], fade_out=.1),
    S('cloth/tear', -1 - s, -5, .05, cut=[.68, .95], fade_out=.1), S('break/rock', -5, 0, .08, seed=s), S('punch/body', -7, -2, .07, seed=s), sub(120, 45, .35, -3, .07)] for s in (1, 2, 3)],
    lufs=-8.5, seconds=1.1)
sound(G + 'pearl', *[[
    S('note/wine_glass', -5, -3, 0, cut=[0, .6], fade_out=.4, bend=[[0, 7], [.35, -7], [.8, -12]]), S('whoosh_fast/whip', -3, 0, 0), S('fire/whoosh', 3, -5, 0, cut=[.08, .8], fade_out=.3),
    S('elephant/trumpet', -4, -11, .02, seed=s, cut=[.1, .4], fade_out=.2), sub(110, 50, .25, -6)] for s in (1, 2)],
    lufs=-11, seconds=1.0)
sound(G + 'tear', [
    S('cloth/tear', -8, 0, 0, cut=[.36, 1.0]), S('velcro/rip', -11, -4, .02, cut=[.05, .58]), S('thunder/crack', 1, 0, 0, seed=1, cut=[.12, 3], fade_out=1.2), S('explosion/near', -5, -3, .08),
    S('elephant/trumpet', -15, -10, .2, seed=2, cut=[.05, .75], fade_in=.2, fade_out=1.2, lowpass=2500), sub(90, 30, 1.1, -3, .08), S('gong/hit', -5, -12, 0, cut=[.1, 2], fade_out=1.5)],
      lufs=-7, seconds=3.0, space='hall')
sound(G + 'dash', [
    S('whoosh_big/jet', -2, 0, 0, cut=[.28, 1.0]), S('pass/flyby', 3, -4, 0, cut=[1.0, 2.8], fade_out=.6), S('lion/roar', -6, -5, .05, seed=1, cut=[.1, .8], fade_out=.4), S('cloth/flag', -6, -7, 0, seed=1, cut=[.15, .8]),
    S('explosion/near', -7, -2, .28), sub(110, 34, .7, -3, .28)],
      lufs=-7.5, seconds=2.0)
sound(G + 'blast', [
    S('explosion/huge', -2, 0, 0), S('explosion/far', -2, -3, 0, cut=[0, 3], fade_out=1.8), S('thunder/crack', -3, -2, 0, seed=2, cut=[.15, 3.2], fade_out=1.5), S('break/rock', -8, -4, .05), S('break/rock', -5, -7, .22, seed=2, events=dict(count=5, gap=.17, softer=-2, loose=.6)),
    S('gong/hit', -9, -10, 0, cut=[.1, 2.3], fade_out=2), sub(75, 28, 1.6, -2)],
      lufs=-6, seconds=3.8, space='hall', over=.45)
sound(G + 'shatter', [
    S('glass/break', -7, 0, 0), S('ice/crack', -5, -2, 0, seed=1, cut=[.45, 1.05]), S('break/rock', -2, -2, .02), S('glass/break', -1, -9, .12, seed=1), S('explosion/near', -3, -3, 0),
    S('gong/hit', 2, -11, 0, cut=[.1, 1.8], fade_out=1.2), sub(130, 40, .5, -5)],
      lufs=-7.5, seconds=2.1, space='hall')
# opens after 1.2 s and pulls until 5.7 s
sound(G + 'hole', [
    S('cymbal/reverse', -5, -5, cut=[.62, 1.5], ends=1.2), S('rise/breath', 0, -3, cut=[.3, 1.5], ends=1.2), S('explosion/huge', -7, -2, 1.2, cut=[0, 1.8], fade_out=1.5), sub(80, 30, 1.6, -3, 1.2),
    S('rocket/launch', -5, -2, 1.2, cut=[.6, 3.95], fade_in=.4, fade_out=.25, spin=dict(rate=[1.4, 3.4], depth=.6, shape='smooth')),
    S('wolf/howl', -14, -7, 1.3, cut=[.45, 2.4], fade_in=.5, fade_out=.3, lowpass=2400), S('elephant/trumpet', -20, -8, 3.2, seed=2, cut=[.1, .88], fade_in=.4, fade_out=.2, lowpass=2000),
    S('swell/gong', -7, -7, 1.3, cut=[1.5, 4.4], fade_in=.5, fade_out=.2), air(4.4, 300, [900, 4200], -13, 1.3, fade_in=.4, fade_out=.2)],
      lufs=-9, seconds=6.6, space='hall')
# one pull of the last hole: a breath drawn in, and the beat it ends on at 1.5 s
sound(G + 'pull', [
    S('thunder/crack', -2, -2, reverse=True, cut=[.2, 1.4], fade_in=.6, ends=1.5), S('cymbal/reverse', -4, -7, cut=[.4, 1.5], ends=1.5), S('bass_drum/orchestral', -3, 0, 1.5, cut=[0, .9], fade_out=.5),
    S('explosion/far', -4, -2, 1.5, seed=1, cut=[0, .8], fade_out=.5), sub(70, 32, .7, -2, 1.5)],
      lufs=-7.5, seconds=2.6, space='hall', over=.45)
sound(G + 'hands', [
    S('knuckles/crack', -4, -2, .05, scatter=dict(rate=9, dur=1.4, pitch=4, gain=9)), S('break/rock', -9, -3, 0, events=dict(count=4, gap=.38, loose=.5)), S('wolf/howl', -10, -4, 0, cut=[.5, 1.4], fade_in=.4, fade_out=.4, lowpass=2800),
    S('scream/person', -17, -7, .1, cut=[.15, .75], fade_in=.5, fade_out=.3, lowpass=2200), S('rumble/quake', -2, -4, 0, dur=1.8, fade_in=.3, fade_out=.4)],
      lufs=-10, seconds=2.3, space='hall')
# a lid that opens on something that already looks: it climbs for 1.7 s and stops when the look comes
sound(G + 'eye', [
    S('bass_drum/orchestral', -5, -2, 0, cut=[0, .9], fade_out=.6), S('heart/beat', -3, -2, .3, cut=[0, .32], events=dict(count=4, gap=.5, faster=.75, softer=1)), S('cymbal/reverse', -3, -4, cut=[.35, 1.5], ends=1.7),
    S('scream/person', -14, -6, reverse=True, cut=[.2, .8], fade_in=.6, lowpass=3000, ends=1.7), S('note/wine_glass', -9, -12, reverse=True, cut=[0, .85], fade_in=.6, ends=1.7)],
      lufs=-9.5, seconds=1.8)
sound(G + 'gaze', [
    S('thunder/crack', 2, 0, 0, seed=2, cut=[.15, 2.6], fade_out=1.2), S('explosion/near', -2, -2, 0), S('laser/beam', -7, -9, 0, fade_out=.8), S('glass/break', -4, -5, 0), S('scream/person', -7, -9, .03, cut=[.25, 1.0], fade_out=.8),
    sub(120, 32, .9, -3)],
      lufs=-7.5, seconds=2.6, space='hall')
# the aurem falls in on itself until 1.6 s, the pool opens, and he climbs, one pull after another, until 4.4 s
sound(G + 'rise', [
    S('cymbal/reverse', -3, -5, cut=[.3, 1.5], ends=1.6), S('rise/breath', 0, -4, cut=[.1, 1.5], ends=1.6), S('explosion/huge', -6, -1, 1.6, cut=[0, 2], fade_out=1.6), sub(80, 28, 1.7, -3, 1.6),
    S('break/rock', -8, -2, 2.35, events=dict(count=3, gap=.5, softer=1.5)), S('bass_drum/orchestral', -4, -3, 2.35, cut=[0, .7], fade_out=.4, events=dict(count=3, gap=.5, softer=1.5)),
    S('bear/growl', -9, -3, 2.0, cut=[2.3, 3.75], fade_in=.8, fade_out=.1), S('rumble/quake', -3, -8, 1.6, dur=2.0, fade_in=.6), S('thunder/crack', -3, -5, reverse=True, cut=[.2, 1.2], fade_in=.6, ends=4.42)],
      lufs=-8, seconds=5.4, space='hall')

if __name__ == '__main__':
    for name, (layers, how) in SOUNDS.items():
        if len(sys.argv) < 2 or any(w in name for w in sys.argv[1:]): build(name, layers, **how)

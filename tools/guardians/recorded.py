"""What the *_sounds.py scripts of the guardians share: recordings of beasts, weather, stone, fire, water and instruments, slowed,
turned backwards and laid over each other. The recordings come from earshot (https://github.com/Leonxlnx/earshot, MIT), which
renders them from public domain (CC0) recordings and lets what it renders be used freely; sources in recorded.md.

What is heard on a phone or a laptop is above 250 Hz, so the bass of every sound also gets overtones up there (weight).

usage: <guardian>_sounds.py [name ...]   (writes assets/arsmagica2/sounds, mono so that they have a place in the world,
                                          but for what is `wide`)
then:  recorded.py                       (names the takes in sounds.json)
needs: ffmpeg, pip install "earshot @ git+https://github.com/Leonxlnx/earshot@613c867"
"""
import os
import re
import subprocess
import sys
import numpy as np
from scipy.signal import butter, sosfilt, sosfiltfilt
from earshot import recipe
from earshot.synth import master
sys.path.append(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from pack_ogg import packed

RATE = 48000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/arsmagica2/sounds')
# name, quality, rate of the sounds that were measured to lose nothing one would hear in less; the others stay at 1 and 44100
COMPACT = {l[0]: l[1:] for l in map(str.split, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'compact.txt')))}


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
        # what does not fit before `ends` is left out at its beginning, or it would end late
        if ends is not None: a = max(a, b - ends / slower)
        layer['cut'] = [max(0, a * slower), b * slower]
        if ends is not None: layer['at'] = max(0, ends - (b - a) * slower)
    return layer


def chord(sound, steps, gain=0, at=0, each=0, **more):
    """Several notes of one instrument, `each` seconds apart; most instruments of earshot play a C at pitch 0."""
    return [S(sound, p, gain, at + i * each, **more) for i, p in enumerate(steps)]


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


def rounded(x, peak=.93):
    """The tops rounded instead of cut."""
    top = np.abs(x) > .6 * peak
    x[top] = np.sign(x[top]) * (.6 * peak + .4 * peak * np.tanh((np.abs(x[top]) - .6 * peak) / (.4 * peak)))
    return x


def loud(x, lufs):
    """Up to the loudness."""
    for _ in range(6): x = rounded(x * 10 ** ((lufs - measured(x)) / 20))
    return x


def encode(x, path):
    quality, rate = COMPACT.get(os.path.relpath(path, OUT)[:-4].replace(os.sep, '/'), ('1', '44100'))
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', str(x.shape[1]), '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    '-ar', rate, '-c:a', 'libvorbis', '-q:a', quality, path], input=x.astype('<f4').tobytes(), check=True)


def around(x, loop):
    """What comes after the end, laid over the beginning, so that the end runs into it."""
    n = int(loop * RATE)
    up = np.sin(np.linspace(0, np.pi / 2, n))[:, None] ** 2
    x[:n] = x[:n] * np.sqrt(up) + x[-n:] * np.sqrt(1 - up)
    return x[:-n]


def build(name, layers, lufs, seconds, space='room', over=.35, seed=0, fade=.35, wide=False, loop=0):
    """`fade` is how the sound ends when it is cut at `seconds`: short for what swells and stops. `wide` keeps left and right, for
    what is heard everywhere and has no place in the world. `loop` is over how many seconds the end runs into the beginning."""
    y, meta = recipe.render(dict(name=name.replace('/', '_'), layers=[laid(l, seed) for l in layers], space=space), seed=seed)
    y = np.asarray(y, float)
    y = np.stack([y, y], 1) if y.ndim == 1 else y
    y = y[:int((seconds + loop) * RATE)]
    x = y.mean(axis=1)
    side = sosfilt(butter(2, 150, 'high', fs=RATE, output='sos'), y[:, 0] - x)
    was = np.sqrt((x ** 2).mean())
    x = sosfilt(butter(2, 30, 'high', fs=RATE, output='sos'), x)
    x = loud(clear(weight(x, over)), lufs)
    if wide:
        side = side * min(1.4 * np.sqrt((x ** 2).mean()) / was, .6 * np.sqrt((x ** 2).mean()) / (np.sqrt((side ** 2).mean()) + 1e-9))
        x = rounded(np.stack([x + side, x - side], 1))
    else: x = x[:, None]
    if loop: x = around(x, loop)
    else:
        fade = min(len(x) // 3, int(fade * RATE)) if len(x) >= int(seconds * RATE) else int(.02 * RATE)
        x[-fade:] *= np.linspace(1, 0, fade)[:, None] ** 2
        x[:48] *= np.linspace(0, 1, 48)[:, None]
    path = os.path.join(OUT, name + '.ogg')
    encode(x, path)
    # the tops can come out of the ogg higher than they went in, most of all with two channels, and the game would cut those
    for _ in range(4):
        top = np.abs(np.frombuffer(subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', path, '-f', 'f32le', '-'], capture_output=True, check=True).stdout, '<f4')).max()
        if top <= .99: break
        x = x * .95 / top
        encode(x, path)
    small = packed(open(path, 'rb').read())
    open(path, 'wb').write(small)
    print(name, '%.2f s' % (len(x) / RATE), *meta['checks']['warnings'])


SOUNDS = {}


def sound(name, *takes, **how):
    """One sound; more than one take of it are played at random by the game."""
    for i, layers in enumerate(takes): SOUNDS[name + (str(i + 1) if len(takes) > 1 else '')] = (layers, dict(how, seed=i))


def main():
    """Builds the sounds of the script that calls it: all of them, or those whose name holds one of the words given."""
    for name, (layers, how) in SOUNDS.items():
        if len(sys.argv) > 1 and not any(w in name for w in sys.argv[1:]): continue
        build(name, layers, **how)
        single = os.path.join(OUT, name[:-1] + '.ogg')
        if name[-1].isdigit() and os.path.exists(single): os.remove(single) # the one file its takes replace


def name_takes():
    """Points sounds.json at the files there are: name1, name2... where a sound has several takes."""
    path = os.path.join(OUT, '../sounds.json')
    text = open(path, encoding='utf-8', newline='').read()

    def files(found):
        indent, name = found.group(1), found.group(2)
        base = name.rstrip('0123456789')
        takes = [base + str(i) for i in range(1, 9) if os.path.exists(os.path.join(OUT, base + str(i) + '.ogg'))]
        return (',\r\n').join(indent + '"%s"' % t for t in takes or [name])

    # a list is one take or all of them: the first names the sound, the others are written again
    whole = re.compile(r'([ \t]*)"((?:guardian|orathion|mob/\w+guardian)/[\w/]+?)"(?:,\r?\n[ \t]*"(?:guardian|orathion|mob/\w+guardian)/[\w/]+")*(?=\r?\n[ \t]*\])')
    open(path, 'w', encoding='utf-8', newline='').write(whole.sub(files, text))


if __name__ == '__main__': name_takes()

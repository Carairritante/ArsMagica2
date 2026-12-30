"""Make new pictures, Blockbench models and sounds lighter, with a loss too small to notice.
Needs pngquant, oxipng (cargo install pngquant oxipng), ffmpeg, numpy and Pillow.

Usage: python tools/shrink_assets.py [--check]      (--check only lists what would change)

Pictures go to 256 colours when the result stays close to the original, on dark and light ground and also after the
card's smoothing. What is already in a palette is left alone, so running it again does nothing.
Left out on purpose: bodies and effects of the bosses (some are added to the screen as they are, so the colours under
alpha 0 show), wings, shield, the cut, the arsenal and the Passagem Arcana.
Models lose spaces and random ids; Blockbench still opens them. Sounds go to Vorbis quality 2.
The sounds of the guardians are not touched here: tools/guardians/*_sounds.py writes them at their final quality.
After a new sound run tools/pack_ogg.py as well: it takes some 8% more off with no loss.
"""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import base64, io, json, re, subprocess, sys
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/arsmagica2'
KEEP = ('textures/mobs/', 'textures/guardian/', 'textures/phase/', 'textures/slash/', 'textures/misc/arsenal/',
        'textures/misc/vfx/asas/', 'textures/items/spells/components/ManaShield', 'models/wings/',
        'sounds/guardian/', 'sounds/orathion/score/', 'sounds/flight/', 'sounds/spell/special/mana_shield')
CLOSE = 34          # dB
WORTH = 1024        # bytes, and a tenth of the file
UUID = re.compile(r'[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}')


def views(data):
    """What the screen gets: the picture and its half-pixel smoothing, over black and over white."""
    im = np.asarray(Image.open(io.BytesIO(data)).convert('RGBA'), np.float32)
    row = im + np.roll(im, 1, 0)
    for v in (im, (row + np.roll(row, 1, 1)) / 4):
        a = v[..., 3:] / 255
        yield v[..., :3] * a
        yield v[..., :3] * a + 255 * (1 - a)


def distance(a, b):
    worst = max(((x - y) ** 2).mean() for x, y in zip(views(a), views(b)))
    return 99 if worst == 0 else 10 * np.log10(255 ** 2 / worst)


def fewer_colours(data):
    if data[25] == 3: return data
    small = subprocess.run(['pngquant', '--speed', '1', '--strip', '256', '-'], input=data, stdout=subprocess.PIPE, check=True).stdout
    small = subprocess.run(['oxipng', '-q', '-o', '4', '--ng', '--strip', 'safe', '--stdout', '-'], input=small, stdout=subprocess.PIPE, check=True).stdout
    gain = len(data) - len(small)
    return small if gain >= WORTH and gain * 10 >= len(data) and distance(data, small) >= CLOSE else data


def model(data):
    ids = {}
    text = UUID.sub(lambda m: ids.setdefault(m[0], '00000000-0000-4000-8000-%012d' % len(ids)), data.decode('utf-8'))
    tree = json.loads(text)
    for texture in tree.get('textures', []):
        head, _, body = texture.get('source', '').partition(',')
        if head == 'data:image/png;base64':
            texture['source'] = head + ',' + base64.b64encode(fewer_colours(base64.b64decode(body))).decode()
    return json.dumps(tree, separators=(',', ':'), ensure_ascii=False).encode('utf-8')


def sound(path, data):
    # The nominal bitrate of the header: 96 kbit/s in stereo is quality 2.
    channels, nominal = data[39], int.from_bytes(data[48:52], 'little', signed=True)
    if nominal <= 48000 * channels: return data
    small = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-map', '0:a', '-map_metadata', '-1', '-fflags', '+bitexact',
                            '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '2', '-f', 'ogg', '-'], stdout=subprocess.PIPE, check=True).stdout
    return small if len(small) < len(data) * .9 else data


def work(path):
    old = path.read_bytes()
    new = fewer_colours(old) if path.suffix == '.png' else model(old) if path.suffix == '.bbmodel' else sound(path, old)
    return path, old, new


if __name__ == '__main__':
    files = [p for p in sorted(ROOT.rglob('*')) if p.suffix in ('.png', '.bbmodel', '.ogg') and not p.relative_to(ROOT).as_posix().startswith(KEEP)]
    total = {}
    with ThreadPoolExecutor(8) as pool:
        for path, old, new in pool.map(work, files):
            t = total.setdefault(path.suffix, [0, 0, 0])
            t[0] += old != new; t[1] += len(old); t[2] += len(new)
            if old != new and '--check' not in sys.argv: path.write_bytes(new)
    for kind, (count, before, after) in total.items(): print(f'{kind}: {count} files, {before / 1e6:.2f} MB -> {after / 1e6:.2f} MB')

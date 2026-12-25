"""Recompress every PNG of the mod without changing a pixel. Needs oxipng (cargo install oxipng).

Usage: python tools/optimize_images.py
--ng matters: Java reads a greyscale PNG with other tones than the same picture in RGB.
Never clear the colours under alpha 0 (--alpha): additive effects show them.
"""
from pathlib import Path
import subprocess

RESOURCES = Path(__file__).resolve().parents[1] / 'src/main/resources'


def size():
    return sum(p.stat().st_size for p in RESOURCES.rglob('*.png'))


if __name__ == '__main__':
    before = size()
    subprocess.run(['oxipng', '-q', '-o', '4', '--ng', '--strip', 'safe', '-r', str(RESOURCES)], check=True)
    print(f'{before / 1e6:.1f} MB -> {size() / 1e6:.1f} MB')

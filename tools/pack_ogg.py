#!/usr/bin/env python3
"""Packs .ogg files tighter without touching the sound: `pack_ogg.py [file or folder ...]`, all the sounds of the mod by default.

Every sound is coded with tables made for it alone instead of the ones the encoder has for everybody; the samples that come out are the
same. That part is OptiVorbis, which has to be 0.3.0:

    cargo install --git https://github.com/OptiVorbis/OptiVorbis --tag v0.3.0 optivorbis_cli

From 0.3.1 on it also takes away the tables left empty, and JOrbis, which is what Minecraft 1.7.10 plays sounds with, throws an
exception on those: the file plays everywhere but in the game. Here the pages of the file are also kept as they were, because it is by
them that JOrbis knows where a sound ends, and a loop with 20 ms too many clicks.
"""
import os, struct, subprocess, sys, tempfile

SOUNDS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/arsmagica2/sounds')
KEEP = ('orathion/score', 'flight', 'mana_shield')  # left as they are at Nicolas' request

TABLE = []
for i in range(256):
    r = i << 24
    for _ in range(8): r = (r << 1) ^ 0x04c11db7 if r & 0x80000000 else r << 1
    TABLE.append(r & 0xffffffff)


def crc(data):
    c = 0
    for b in data: c = ((c << 8) & 0xffffffff) ^ TABLE[(c >> 24) ^ b]
    return c


def pages(data):
    """The pages: flags, position, serial, and the packets that end in each. No packet here is so big that it spans two pages."""
    found, at = [], 0
    while at < len(data):
        if data[at:at + 4] != b'OggS': raise ValueError('not an ogg page')
        flags, position, serial, _, _, n = struct.unpack('<BqIIIB', data[at + 5:at + 27])
        lacing, body, packets, size = data[at + 27:at + 27 + n], at + 27 + n, [], 0
        for l in lacing:
            size += l
            if l < 255: packets.append(data[body:body + size]); body += size; size = 0
        if size or flags & 1: raise ValueError('packet over two pages')
        found.append((flags, position, serial, packets))
        at = body
    return found


def packed(data):
    """The same sound in fewer bytes, or as it was if that cannot be done."""
    try: old = pages(data)
    except ValueError: return data
    with tempfile.TemporaryDirectory() as d:
        a, b = os.path.join(d, 'a.ogg'), os.path.join(d, 'b.ogg')
        open(a, 'wb').write(data)
        subprocess.run(['optivorbis', '-q', '--vendor_string_action', 'empty', a, b], check=True)
        new = packets(open(b, 'rb').read())
    if len(new) != sum(len(p[3]) for p in old): return data
    out, k = b'', 0
    for number, (flags, position, serial, held) in enumerate(old):
        held = new[k:k + len(held)]
        k += len(held)
        lacing = b''.join(b'\xff' * (len(p) // 255) + bytes([len(p) % 255]) for p in held)
        page = b'OggS\0' + struct.pack('<BqIII', flags, position, serial, number, 0) + bytes([len(lacing)]) + lacing + b''.join(held)
        out += page[:22] + struct.pack('<I', crc(page)) + page[26:]
    return out if len(out) < len(data) else data


def packets(data):
    """All the packets, also those over several pages."""
    found, at, rest = [], 0, b''
    while at < len(data):
        n = data[at + 26]
        body = at + 27 + n
        for l in data[at + 27:at + 27 + n]:
            rest += data[body:body + l]
            body += l
            if l < 255: found.append(rest); rest = b''
        at = body
    return found


def main():
    was = now = 0
    for start in sys.argv[1:] or [SOUNDS]:
        files = [start] if os.path.isfile(start) else [os.path.join(d, f) for d, _, fs in os.walk(start) for f in fs if f.endswith('.ogg')]
        for f in sorted(files):
            if any(k in f.replace(os.sep, '/') for k in KEEP): continue
            data = open(f, 'rb').read()
            new = packed(data)
            was += len(data); now += len(new)
            if new != data: open(f, 'wb').write(new)
    print('%d -> %d bytes' % (was, now))


if __name__ == '__main__': main()

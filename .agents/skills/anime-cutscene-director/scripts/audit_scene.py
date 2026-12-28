"""Triagem das trilhas de cenas AMCinematics. Não substitui o parser Java."""
import json
import sys
from pathlib import Path


def audit(scene):
    for name in ('pose', 'second', 'camera'):
        prev = {}
        for item in scene.get(name, []):
            cur = dict(prev, **item)
            t = item['t']
            if prev and t <= prev['t']:
                raise ValueError(f'{name} t={t} fora de ordem')
            if prev and not item.get('cut', False):
                changes = {k for k in item if k not in ('t', 'ease', 'cut', 'bezier', 'delay', 'inertia') and cur[k] != prev.get(k)}
                default = 'linear' if name == 'camera' else 'inOut'
                if changes and item.get('ease', default) == 'linear':
                    yield f'{name} t={t} chegada linear'
                if name != 'camera':
                    if changes & {'right', 'left', 'head', 'headYaw'} and not changes & {
                            'rightLeg', 'leftLeg', 'waist', 'move', 'turn', 'lean', 'roll', 'lift',
                            'rightFoot', 'leftFoot', 'rootDrop', 'hipYaw', 'chestYaw', 'chestRoll'}:
                        yield f'{name} t={t} conferir compensação da base'
                    if t - prev['t'] > 8 and not changes and not cur.get('tremor') and not cur.get('hidden'):
                        yield f"{name} t={prev['t']}–{t} conferir sustentação"
            prev = cur
        if name != 'camera' and prev and scene['duration'] - prev['t'] > 8:
            if not prev.get('tremor') and not prev.get('hidden'):
                yield f"{name} após t={prev['t']} conferir fim estático"


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit('Uso: audit_scene.py cena.json [...]')
    for filename in sys.argv[1:]:
        data = json.loads(Path(filename).read_text(encoding='utf-8-sig'))
        for notice in audit(data):
            print(f'{Path(filename).name} {notice}')

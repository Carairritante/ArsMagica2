#!/usr/bin/env python3
"""Mantém os artefatos do Actions abaixo do armazenamento incluído na conta (0,5 GB).

Regras, por execução (o JAR e o SHA256SUMS da mesma execução ficam ou saem juntos):
- branch padrão (`correcoes`): ficam as 2 execuções mais novas, sempre;
- branch com PR aberto: fica a mais nova;
- branch sem PR aberto: fica a mais nova, por 2 dias;
- se ainda passar do teto, saem as mais antigas que não são da branch padrão.

Uso: clean_artifacts.py [--delete]. Sem --delete, só mostra o que faria.
Precisa do `gh` autenticado e de GITHUB_REPOSITORY (dono/repositório).
"""
import datetime
import json
import os
import subprocess
import sys

KEEP_DEFAULT = 2
ORPHAN_DAYS = 2
LIMIT_BYTES = 400 * 1000 * 1000


def plan(artifacts, open_heads, default_head, now):
    """Separa as execuções em (ficam, saem). Um "head" é (id do repositório, branch)."""
    runs = {}
    for artifact in artifacts:
        if artifact['expired']:
            continue
        source = artifact['workflow_run']
        run = runs.setdefault(source['id'], {
            'id': source['id'],
            'head': (source['head_repository_id'], source['head_branch']),
            'created': '', 'size': 0, 'artifacts': []})
        run['created'] = max(run['created'], artifact['created_at'])
        run['size'] += artifact['size_in_bytes']
        run['artifacts'].append(artifact['id'])

    cutoff = (now - datetime.timedelta(days=ORPHAN_DAYS)).strftime('%Y-%m-%dT%H:%M:%SZ')
    keep, drop, seen = [], [], {}
    for run in sorted(runs.values(), key=lambda r: (r['created'], r['id']), reverse=True):
        head = run['head']
        position = seen[head] = seen.get(head, 0) + 1
        if head == default_head:
            stays = position <= KEEP_DEFAULT
        else:
            stays = position == 1 and (head in open_heads or run['created'] >= cutoff)
        (keep if stays else drop).append(run)

    total = sum(run['size'] for run in keep)
    for run in reversed(list(keep)):
        if total <= LIMIT_BYTES:
            break
        if run['head'] != default_head:
            keep.remove(run)
            drop.append(run)
            total -= run['size']
    return keep, drop


def api(path):
    return json.loads(subprocess.check_output(['gh', 'api', path]))


def pages(path, key=None):
    items, page = [], 1
    while True:
        answer = api('%s%sper_page=100&page=%d' % (path, '&' if '?' in path else '?', page))
        batch = answer[key] if key else answer
        items += batch
        if len(batch) < 100:
            return items
        page += 1


def main():
    delete = '--delete' in sys.argv[1:]
    name = 'repos/' + os.environ['GITHUB_REPOSITORY']
    repository = api(name)
    default_head = (repository['id'], repository['default_branch'])
    open_heads = {(pull['head']['repo']['id'], pull['head']['ref'])
                  for pull in pages(name + '/pulls?state=open') if pull['head']['repo']}
    artifacts = pages(name + '/actions/artifacts', 'artifacts')
    keep, drop = plan(artifacts, open_heads, default_head,
                      datetime.datetime.now(datetime.timezone.utc))

    failed = 0
    for title, runs in (('Ficam', keep), ('Saem' if delete else 'Sairiam', drop)):
        print('%s: %d execuções, %.0f MB' % (title, len(runs), sum(r['size'] for r in runs) / 1e6))
        for run in runs:
            print('  %s  %s  %.0f MB  execução %d' % (
                run['created'], run['head'][1], run['size'] / 1e6, run['id']))
    if delete:
        for artifact in (a for run in drop for a in run['artifacts']):
            result = subprocess.run(['gh', 'api', '-X', 'DELETE',
                                     '%s/actions/artifacts/%d' % (name, artifact)],
                                    capture_output=True, text=True)
            # 404: já tinha vencido ou sido apagado.
            if result.returncode and 'HTTP 404' not in result.stderr:
                failed += 1
                print('Não apagou %d: %s' % (artifact, result.stderr.strip()))
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())

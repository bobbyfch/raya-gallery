#!/usr/bin/env python3
"""Detect drift between exact resolved runtime evidence and shipped notices.
This verifies packaging/provenance, never legal approval of the graph.
"""
import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BUNDLE = ROOT / 'app/src/main/assets/licenses/runtime'

def identity(report):
    rows = {}
    for a in report['artifacts']:
        key = (a['coordinate'], a['artifact_name'], a['artifact_sha256'])
        if key in rows:
            raise ValueError('Duplicate runtime artifact identity')
        rows[key] = (a.get('pom'), a.get('pom_error'),
                     sorted((x['entry'], x['sha256'], x['bytes']) for x in a['notices']))
    if not rows:
        raise ValueError('Empty runtime evidence')
    return rows

def verify(actual, bundle=BUNDLE):
    shipped=json.loads((bundle/'inventory.json').read_text())
    if actual.get('variant') != 'release' or shipped.get('variant') != 'release':
        raise ValueError('Evidence is not release runtime')
    a, b=identity(actual), identity(shipped)
    if a != b:
        missing=set(a)-set(b)
        stale=set(b)-set(a)
        changed={key for key in a.keys() & b.keys() if a[key]!=b[key]}
        raise ValueError(f'Runtime notice drift: {len(missing)} new {sorted(k[0] for k in missing)}, {len(stale)} stale {sorted(k[0] for k in stale)}, {len(changed)} changed {sorted(k[0] for k in changed)}. Refresh reviewed evidence.')
    hashes={sha for value in b.values() for _,sha,_ in value[2]}
    for sha in hashes:
        p=bundle/'texts'/f'{sha}.txt'
        if not p.is_file() or hashlib.sha256(p.read_bytes()).hexdigest()!=sha:
            raise ValueError(f'Missing or changed original notice {sha}')
    print(f'PASS: {len(b)} exact runtime artifacts and {len(hashes)} deduplicated notice texts match bundled evidence (not a legal approval).')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('actual',type=Path)
    try:
        verify(json.loads(parser.parse_args().actual.read_text()))
    except ValueError as e:
        print(f'::error::{e}')
        raise SystemExit(1)

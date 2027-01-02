#!/usr/bin/env python3
"""Audit crash tersembunyi: drawable hilang, key Lazy dobel literal."""
import re, pathlib, sys
root = pathlib.Path('app/src/main/java')
draw = {f.stem for d in pathlib.Path('app/src/main/res').glob('drawable*') for f in d.iterdir()}
errors = []
for f in root.rglob('*.kt'):
    s = f.read_text(errors='ignore')
    for m in re.finditer(r'R\.drawable\.(\w+)', s):
        if m.group(1) not in draw:
            errors.append(f'{f}: drawable hilang {m.group(1)}')
    keys = re.findall(r'item\(key\s*=\s*"([^"]+)"', s)
    for k in set(keys):
        if keys.count(k) > 1:
            errors.append(f'{f}: key Lazy dobel "{k}"')
if errors:
    print('FAIL audit crash:'); [print('-', e) for e in errors]; sys.exit(1)
print('PASS: audit crash bersih')

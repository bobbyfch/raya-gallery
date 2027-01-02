#!/usr/bin/env python3
"""Audit crash tersembunyi.

Kelas yang dijaga (semua pernah jadi temuan nyata):
- drawable yang dirujuk kode tapi tidak ada di res (crash inflate).
- key Lazy literal dobel dalam satu berkas (crash komposisi).
- flow DataStore yang hanya menangkap IOException lalu melempar
  sisanya: tipe kunci berubah sesudah update/restore melempar
  ClassCastException dan jadi crash loop tiap buka aplikasi.
  catch wajib sesudah map dan menangkap semua kecuali
  CancellationException.
- entries[readInt] / entries[readByte] tanpa batas: ordinal dari
  berkas lama/korup di luar rentang enum crash saat dibaca.
- return subList: AbstractList$SubList tidak Serializable; bila
  hasilnya masuk rememberSaveable, crash saat onSaveInstanceState
  (buka foto -> tekan Home). Bungkus ArrayList(...).
- getStringSet mentah di luar SafePrefs: nilai restore bertipe salah
  melempar ClassCastException; layar yang membacanya di komposisi
  crash tiap dibuka. Pakai safeStringSet.
- parse metadata Info tanpa isolasi tahap: readMediaInfo wajib lewat
  parseStage agar header rusak tidak meng-crash sheet Info.
"""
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
    if re.search(r'if \(error is IOException\)[^\n]*\n\s*else throw', s) or \
       re.search(r'if \(it is IOException\)[^\n]*else throw', s) or \
       re.search(r'if \(error is IOException\)[^\n]*else throw', s):
        errors.append(f'{f}: flow hanya menangkap IOException, sisanya dilempar (crash loop update/restore)')
    for m in re.finditer(r'\.entries\[input\.read(Int|Byte|Short)\(\)', s):
        errors.append(f'{f}: entries[read{m.group(1)}] tanpa cek batas ordinal')
    if re.search(r'return (?![^\n]*ArrayList\()[^\n]*\.subList\(', s):
        errors.append(f'{f}: return subList tidak Serializable (crash saveable state)')
    if f.name != 'SafePrefs.kt' and '.getStringSet(' in s:
        errors.append(f'{f}: getStringSet mentah, pakai safeStringSet (crash tipe restore)')
    if f.name == 'ExifTrace.kt':
        for stage in ('detectAiSource(header)', 'scanHeader(header',
                      'describeAiProvenance(', 'mediaSoftwareAttribution('):
            for m in re.finditer(re.escape(stage), s):
                window = s[max(0, m.start() - 200):m.start()]
                if 'parseStage' not in window and 'fun ' not in window[-40:]:
                    errors.append(f'{f}: {stage} tanpa parseStage (crash Info header rusak)')
if errors:
    print('FAIL audit crash:'); [print('-', e) for e in errors]; sys.exit(1)
print('PASS: audit crash bersih')

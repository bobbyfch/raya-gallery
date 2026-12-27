#!/usr/bin/env python3
"""Build static Android faces for Kala body/accent type from pinned OFL VFs.

Sources (google/fonts, OFL 1.1), matching kala.limaraya.com/tipografi:
  Cal Sans Text UI  = isi/UI   (wght 400-700)
  Newsreader italic = prosa/aksen
Usage: python scripts/derive-kala-text-fonts.py CalSansTextUI[wght].ttf Newsreader-Italic[opsz,wght].ttf
Requires fonttools (offline); does not download anything.
"""
from pathlib import Path
import hashlib
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset

if len(sys.argv) != 3:
    raise SystemExit(__doc__)
expected = {
    "0d08e281e7980581dd95c6b28985f8aeb78700a1c9ae9d0768b6ef087e6932c7",
    "796668611f80b64d5adf182fde3b6f29ed83b4e7cbec7b96937e84ac01364792",
}
sources = {}
for arg in sys.argv[1:]:
    src = Path(arg)
    digest = hashlib.sha256(src.read_bytes()).hexdigest()
    if digest not in expected:
        raise SystemExit(f"Unexpected source font SHA-256: {src}")
    sources[digest] = src
text_ui = sources["0d08e281e7980581dd95c6b28985f8aeb78700a1c9ae9d0768b6ef087e6932c7"]
newsreader = sources["796668611f80b64d5adf182fde3b6f29ed83b4e7cbec7b96937e84ac01364792"]
target = Path(__file__).resolve().parents[1] / "app/src/main/res/font"
UNICODES = (list(range(0x20, 0x250)) + list(range(0x2000, 0x2070)) +
            list(range(0x20A0, 0x20D0)) +
            [0x2192, 0x2190, 0x2212, 0x2713, 0x25CF, 0x25CB, 0xFEFF])

for src, filename, axes, family, style in [
    (text_ui, "cal_sans_text_ui_regular", {"wght": 400}, "Raya Cal Text UI", "Regular"),
    (text_ui, "cal_sans_text_ui_medium", {"wght": 500}, "Raya Cal Text UI", "Medium"),
    (text_ui, "cal_sans_text_ui_semibold", {"wght": 600}, "Raya Cal Text UI", "Semibold"),
    (text_ui, "cal_sans_text_ui_bold", {"wght": 700}, "Raya Cal Text UI", "Bold"),
    (newsreader, "newsreader_italic_medium", {"wght": 500, "opsz": 18},
     "Raya Newsreader", "Medium Italic"),
]:
    font = TTFont(src, recalcTimestamp=False)
    font.flavor = None
    face = instantiateVariableFont(font, axes, inplace=True, updateFontNames=False)
    names = {1: family, 2: style, 4: family + " " + style,
             6: family.replace(" ", "") + "-" + style.replace(" ", ""),
             16: family, 17: style}
    for record in face["name"].names:
        if record.nameID in names:
            record.string = names[record.nameID].encode(record.getEncoding(), errors="replace")
    opts = subset.Options()
    opts.name_IDs = ["*"]
    opts.name_legacy = True
    opts.name_languages = ["*"]
    opts.layout_features = ["*"]
    pruner = subset.Subsetter(options=opts)
    pruner.populate(unicodes=UNICODES)
    pruner.subset(face)
    out = target / (filename + ".ttf")
    face.save(out)
    print(out.name, out.stat().st_size, hashlib.sha256(out.read_bytes()).hexdigest())

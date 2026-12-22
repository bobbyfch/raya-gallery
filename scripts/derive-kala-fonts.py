#!/usr/bin/env python3
"""Build the two small static Android faces from Kala's pinned Cal Sans VF.

Requires fonttools with brotli WOFF2 support (offline); does not download anything.
Usage: python scripts/derive-kala-fonts.py path/to/CalSansVF.woff2
"""
from pathlib import Path
import hashlib
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset

if len(sys.argv) != 2:
    raise SystemExit(__doc__)
src = Path(sys.argv[1])
expected = "08e9cd5d737b346da1b82683e01f8d3646bbf9d9e2a739d7b40264838f8113ee"
if hashlib.sha256(src.read_bytes()).hexdigest() != expected:
    raise SystemExit("Unexpected Kala source font SHA-256")
target = Path(__file__).resolve().parents[1] / "app/src/main/res/font"
for filename, weight, geom, optical, label, style in [
    ("cal_sans_display", 700, 100, 32, "Display", "Bold"),
    ("cal_sans_heading", 600, 50, 20, "Heading", "Semibold"),
]:
    font = TTFont(src, recalcTimestamp=False)
    font.flavor = None
    face = instantiateVariableFont(
        font, {"wght": weight, "GEOM": geom, "opsz": optical,
               "YTAS": 720, "SHRP": 0, "ital": 0},
        inplace=True, updateFontNames=False,
    )
    family = "Raya Cal " + label
    names = {1: family, 2: style, 4: family + " " + style,
             6: "RayaCal-" + label + style, 16: family, 17: style}
    for record in face["name"].names:
        if record.nameID in names:
            record.string = names[record.nameID].encode(record.getEncoding(), errors="replace")
    opts = subset.Options()
    opts.name_IDs = ["*"]
    opts.name_legacy = True
    opts.name_languages = ["*"]
    opts.layout_features = ["*"]
    pruner = subset.Subsetter(options=opts)
    pruner.populate(unicodes=list(range(0x20, 0x250)) +
                    list(range(0x2000, 0x2070)) + list(range(0x20A0, 0x20D0)) +
                    [0x2192, 0x2190, 0x2212, 0x2713, 0x25CF, 0x25CB, 0xFEFF])
    pruner.subset(face)
    out = target / (filename + ".ttf")
    face.save(out)
    print(out.name, out.stat().st_size, hashlib.sha256(out.read_bytes()).hexdigest())

#!/usr/bin/env python3
"""Every user-offered settings field must survive save/load.

A field written via updateSettings{copy(field=...)} or offered in
SettingsScreen but pinned to default in RayaSettings.fromMap silently
resets on reload (slideshowStyle bug, 28 Dec 2026). Fail loudly.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
prefs = (ROOT / "app/src/main/java/com/limaraya/raya/data/Prefs.kt").read_text()
pinned = set(re.findall(r"^\s+(\w+) = d\.\1,", prefs, re.M))

offered = set()
for kt in (ROOT / "app/src/main/java").rglob("*.kt"):
    text = kt.read_text()
    offered |= set(re.findall(r"updateSettings \{ it\.copy\((\w+) =", text))
    if kt.name == "SettingsScreen.kt":
        offered |= set(re.findall(r"copy\((\w+) =", text)) - {"alpha"}

bad = sorted(offered & pinned)
if bad:
    print("FAIL offered but pinned to default:", ", ".join(bad))
    sys.exit(1)
print(f"settings persistence OK ({len(offered)} offered fields)")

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

# Functional consumer: offered field must be read outside Prefs/Settings,
# or inside Prefs logic beyond serialization (e.g. saveSearchHistory gate).
consumers = {}
for kt in (ROOT / "app/src/main/java").rglob("*.kt"):
    if kt.name == "SettingsScreen.kt":
        continue
    text = kt.read_text()
    for field in offered:
        if f".{field}" in text and not (kt.name == "Prefs.kt" and text.count(f".{field}") <= 1):
            consumers.setdefault(field, []).append(kt.name)
no_consumer = sorted(f for f in offered if f not in consumers)

bad = sorted(offered & pinned)
if bad:
    print("FAIL offered but pinned to default:", ", ".join(bad))
    sys.exit(1)
if no_consumer:
    print("FAIL offered but no functional consumer:", ", ".join(no_consumer))
    sys.exit(1)
print(f"settings persistence+function OK ({len(offered)} offered fields)")

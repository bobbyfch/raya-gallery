#!/usr/bin/env python3
"""Anti-kambuh routing intent: wallpaper tidak boleh lewat intent generik.

ACTION_ATTACH_DATA adalah intent "lampirkan ke..." yang didaftarkan aplikasi
chat untuk foto profil/kontak; memakainya untuk wallpaper membuat pemilih
salah routing (kasus WhatsApp, 25 Des 2026). Jalur resmi adalah
WallpaperManager.getCropAndSetWallpaperIntent, fallback pasang langsung
setStream dengan izin SET_WALLPAPER.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main"

failures = []

for path in SRC.rglob("*.kt"):
    text = path.read_text(encoding="utf-8")
    code = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    code = re.sub(r"//[^\n]*", "", code)
    # Satu-satunya pengecualian: launchContactPhoto, karena foto kontak
    # memang intent resminya. Di luar fungsi itu tetap dilarang.
    code_without_contact = re.sub(
        r"fun launchContactPhoto.*?(?=\nfun |\Z)", "", code, flags=re.S)
    if "ACTION_ATTACH_DATA" in code_without_contact:
        failures.append(f"{path.relative_to(ROOT)}: ACTION_ATTACH_DATA generik dilarang")
    if "Intent.createChooser" in code and path.name != "Actions.kt":
        failures.append(
            f"{path.relative_to(ROOT)}: chooser harus lewat chooserWithGrant "
            "(grant di chooser luar + exclude diri sendiri)"
        )

actions = (SRC / "java/com/limaraya/raya/ui/components/Actions.kt").read_text(encoding="utf-8")
if "getCropAndSetWallpaperIntent" not in actions:
    failures.append("Actions.kt: jalur resmi getCropAndSetWallpaperIntent hilang")
if "setStream" not in actions:
    failures.append("Actions.kt: fallback pasang langsung setStream hilang")

manifest = (SRC / "AndroidManifest.xml").read_text(encoding="utf-8")
if "android.permission.SET_WALLPAPER" not in manifest:
    failures.append("AndroidManifest.xml: izin SET_WALLPAPER untuk fallback langsung hilang")
if 'android:mimeType="*/*"' in manifest:
    failures.append("AndroidManifest.xml: filter mime */* membuat Raya muncul untuk semua berkas")

if failures:
    print("check-intent-routing GAGAL:")
    for failure in failures:
        print(" -", failure)
    sys.exit(1)
print("check-intent-routing OK")

#!/usr/bin/env python3
"""Anti-kambuh kelas crash audit 25 Des 2026 (tanpa log perangkat).

Menjaga perbaikan yang tidak terlihat lint:
- DataStore utama/organize wajib .catch IOException (file korup
  tidak boleh jadi crash loop startup).
- Handle crop tidak boleh coerceIn rentang yang bisa kosong pada
  crop lebih tipis dari ukuran minimum.
- configChanges tidak boleh menelan locale (bahasa per-aplikasi
  dua arah berosilasi + prefs ditulis ulang tiap cold start).
- Verifikasi PIN gerbang tidak boleh langsung di onClick main thread.
- Route tidak boleh di-push tanpa dedupe key.
"""
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parent.parent
failed = []


def read(rel):
    return (root / rel).read_text(encoding="utf-8")


prefs = read("app/src/main/java/com/limaraya/raya/data/Prefs.kt")
if ".catch" not in prefs or "IOException" not in prefs:
    failed.append("Prefs.kt: flow DataStore tanpa .catch IOException")

organize = read("app/src/main/java/com/limaraya/raya/data/Organize.kt")
if organize.count(".catch") < 2:
    failed.append("Organize.kt: meta/smartAlbums tanpa .catch IOException")

crop = read("app/src/main/java/com/limaraya/raya/feature/editor/EditorCropFrame.kt")
for bad in ("coerceIn(0f, right - min)", "coerceIn(left + min, 1f)",
            "coerceIn(0f, bottom - min)", "coerceIn(top + min, 1f)"):
    if bad in crop:
        failed.append(f"EditorCropFrame.kt: rentang coerce bisa kosong: {bad}")

manifest = read("app/src/main/AndroidManifest.xml")
if "locale" in manifest.split("configChanges")[1].split('"')[1] if "configChanges" in manifest else False:
    failed.append("AndroidManifest: locale di configChanges menelan recreate bahasa")

main = read("app/src/main/java/com/limaraya/raya/MainActivity.kt")
if "AppLock.verifyPin(context, pin" in main:
    failed.append("MainActivity: verifyPin langsung dari state pin (main thread?)")
if "backStack.add(" in main:
    failed.append("MainActivity: backStack.add tanpa dedupe pushRoute")

editor = read("app/src/main/java/com/limaraya/raya/feature/editor/EditorScreen.kt")
if "isLenient = false" not in editor:
    failed.append("EditorScreen: parse DATE_TAKEN harus strict")

if failed:
    print("\n".join(failed))
    sys.exit(1)
print("crash guards ok")

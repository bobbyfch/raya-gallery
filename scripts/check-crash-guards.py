#!/usr/bin/env python3
"""Anti-kambuh kelas crash audit 25 Des 2026 (tanpa log perangkat).

Menjaga perbaikan yang tidak terlihat lint:
- DataStore utama/organize wajib .catch sesudah map yang menangkap
  semua kecuali CancellationException (file korup / tipe kunci
  berubah sesudah update tidak boleh jadi crash loop startup;
  .catch di depan map tidak menangkap error dari dalam map).
- Handle crop tidak boleh coerceIn rentang yang bisa kosong pada
  crop lebih tipis dari ukuran minimum.
- configChanges tidak boleh menelan locale (bahasa per-aplikasi
  dua arah berosilasi + prefs ditulis ulang tiap cold start).
- Verifikasi PIN gerbang tidak boleh langsung di onClick main thread.
- Route tidak boleh di-push tanpa dedupe key.
"""
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parent.parent
failed = []


def read(rel):
    return (root / rel).read_text(encoding="utf-8")


prefs = read("app/src/main/java/com/limaraya/raya/data/Prefs.kt")
if "CancellationException) throw error" not in prefs or "emit(RayaPrefs())" not in prefs:
    failed.append("Prefs.kt: flow DataStore tanpa catch-all sesudah map")
if prefs.find("val prefs: Flow<RayaPrefs>") > prefs.find("}.catch { error ->"):
    failed.append("Prefs.kt: .catch harus sesudah .map")

organize = read("app/src/main/java/com/limaraya/raya/data/Organize.kt")
if organize.count("CancellationException) throw error") < 2:
    failed.append("Organize.kt: meta/smartAlbums tanpa catch-all sesudah map")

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

# Shared alert/dialog wrappers already own vertical scrolling. A plain body
# Column with its own verticalScroll is measured with infinite max height
# (actual 320dp emulator crash). Forbid this shape across both wrappers,
# including the common text = if (...) ... { { Column(...) } } variant.
# Bounded lazy lists remain intentional, but direct static bodies never nest.
source_root = root / "app/src/main/java/com/limaraya/raya"
dialog_body = re.compile(
    r"(?:text|message)\s*=\s*(?:if\s*\([^\n]*\)\s*null\s*else\s*)?\{\s*(?:\{\s*)?"
    r"Column\(\s*(?:modifier\s*=\s*)?Modifier[^\n,{}]*\.verticalScroll\(",
)
for path in source_root.rglob("*.kt"):
    candidate = path.read_text(encoding="utf-8")
    for match in dialog_body.finditer(candidate):
        previous = candidate[:match.start()]
        owner = max(previous.rfind("RayaAlertDialog("), previous.rfind("RayaDialog("))
        if owner >= 0 and len(previous) - owner < 1600:
            failed.append(f"{path.name}: dialog body nests verticalScroll at line {candidate.count(chr(10), 0, match.start())+1}")

if failed:
    print("\n".join(failed))
    sys.exit(1)
print("crash guards ok")

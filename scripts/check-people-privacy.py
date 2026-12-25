#!/usr/bin/env python3
"""Guard: face people stays opt-in, on-device, encrypted, deletable."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sheet = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/PeopleSheet.kt").read_text()
store = (ROOT / "app/src/main/java/com/limaraya/raya/data/PeopleFaces.kt").read_text()
build = (ROOT / "app/build.gradle.kts").read_text()
manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
collections = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/CollectionsScreen.kt").read_text()
checks = {
    "model hash pinned": "PEOPLE_MODEL_SHA256" in sheet and "sha256(bytes) != PEOPLE_MODEL_SHA256" in sheet,
    "only model download network": sheet.count("URL(") == 1 and "PEOPLE_MODEL_URL" in sheet,
    "encrypted no-backup store": "noBackupFilesDir" in store and "AES/GCM/NoPadding" in store and "AndroidKeyStore" in store,
    "delete face data": "fun clear()" in store and "Delete face data" in sheet,
    "opt-in copy": "optedIn" in store and "Download model and scan" in sheet,
    "no bundled mlkit": "play-services-mlkit-face-detection" in (ROOT / "gradle/libs.versions.toml").read_text(),
    # Pemangkasan transitif runtime wajah 25 Des 2026 mematahkan pemindaian
    # di perangkat; dependensi compile artefak Play services tidak dibuang.
    "face runtime transitives kept": all(
        token not in build for token in (
            'exclude(group = "com.google.guava")',
            'play-services-litert-compatibility")',
            'module = "ai-delivery")',
            'exclude(group = "androidx.work")',
            'exclude(group = "androidx.room")',
            'exclude(group = "androidx.fragment")',
        )
    ) and "implementation(libs.play.services.litert)" in build,
    "mlkit face module declared": 'com.google.mlkit.vision.DEPENDENCIES' in manifest
        and 'android:value="face"' in manifest,
    "no raw scan error in ui": "Pemindaian wajah berhenti: ${" not in sheet
        and "peopleScanErrorKind" in sheet,
    "ai grouping entry labeled": 'openedUtility = "ai"' in collections
        and 't("AI sources", "Sumber AI")' in collections
        and 'openedUtility = "people"' in collections,
}
failed = [k for k, v in checks.items() if not v]
if failed:
    raise SystemExit("People privacy guard failed: " + ", ".join(failed))
print("PASS: people face privacy guards")

#!/usr/bin/env python3
"""Guard: face people stays opt-in, on-device, encrypted, deletable."""
import hashlib
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sheet = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/PeopleSheet.kt").read_text()
store = (ROOT / "app/src/main/java/com/limaraya/raya/data/PeopleFaces.kt").read_text()
build = (ROOT / "app/build.gradle.kts").read_text()
manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
collections = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/CollectionsScreen.kt").read_text()
checks = {
    "bundled model hash pinned": "PEOPLE_MODEL_SHA256" in sheet and hashlib.sha256(
        (ROOT / "app/src/main/assets/models/mobile_facenet.tflite").read_bytes()
    ).hexdigest() == "2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651",
    "no model download network": "URL(" not in sheet and "HttpURLConnection" not in sheet,
    "encrypted no-backup store": "noBackupFilesDir" in store and "AES/GCM/NoPadding" in store and "AndroidKeyStore" in store,
    "delete face data": "fun clear()" in store and "Delete face data" in sheet,
    "opt-in copy": "optedIn" in store and "Start scanning" in sheet,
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
        and 'android:value="face,barcode_ui"' in manifest,
    # Scan gagal generik 25 Des 2026 malam: installModules() selesai saat
    # permintaan dimulai, modul LiteRT tidak pernah diminta. Prasyarat
    # wajib ditunggu sampai STATE_COMPLETED + dicek ulang sebelum scan.
    "modules awaited before scan": (
        "awaitPeopleModulesReady" in sheet
        and "STATE_COMPLETED" in sheet
        and "getCompiledModelClient" in sheet
        and "areModulesAvailable" in sheet
    ),
    "scan diagnostic copyable": (
        "formatPeopleScanDiagnostic" in sheet
        and "people-scan-diagnostic.txt" in sheet
        and "Salin diagnostik" in sheet
    ),
    "per-photo failure isolation": "peopleScanFailureIsSystemic" in sheet,
    "no raw scan error in ui": "Pemindaian wajah berhenti: ${" not in sheet
        and "peopleScanErrorKind" in sheet,
    "ai grouping entry labeled": 'openedUtility = "ai"' in collections
        and 't("AI sources", "Sumber AI")' in collections
        and 'openedUtility = "people"' in collections,
    # Crash startup 41a98a3: R8 membuang konstruktor WorkDatabase_Impl/
    # InputMerger (refleksi) dan WorkManager auto-init meledak sebelum
    # Activity. Jalur buka galeri wajib bebas inisialisasi wajah.
    "startup free of face init": (
        'android:name="com.google.mlkit.common.internal.MlKitInitProvider"' in manifest
        and 'android:name="androidx.work.WorkManagerInitializer"' in manifest
        and manifest.count('tools:node="remove"') >= 2
        and "MlKit.initialize" in sheet
        and "Configuration.Provider" in (
            ROOT / "app/src/main/java/com/limaraya/raya/RayaApplication.kt"
        ).read_text()
    ),
    # Audit 25 Des 2026 malam: hash model diverifikasi sebelum dipakai,
    # simpan/hapus antre mutex, pindai kosong tidak membangunkan ML Kit.
    "model hash verified at runtime": "MessageDigest" in sheet
        and "modelHash == PEOPLE_MODEL_SHA256" in sheet,
    "people saves serialized": "saveMutex" in sheet and "saveNow" in sheet,
    "empty scan stays lazy": "photos.none { it.key !in working0.scannedKeys }" in sheet,
    "r8 keeps reflected constructors": all(
        token in (ROOT / "app/proguard-rules.pro").read_text() for token in (
            "-keep class * extends androidx.room.RoomDatabase { <init>(); }",
            "-keep class * extends androidx.work.InputMerger { <init>(); }",
        )
    ),
}
failed = [k for k, v in checks.items() if not v]
if failed:
    raise SystemExit("People privacy guard failed: " + ", ".join(failed))
print("PASS: people face privacy guards")

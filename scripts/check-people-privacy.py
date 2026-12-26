#!/usr/bin/env python3
"""Guard: face people stays opt-in, on-device, encrypted, deletable."""
import hashlib
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sheet = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/PeopleSheet.kt").read_text()
# Mesin pemindaian pindah ke worker latar 26 Des 2026; sheet hanya UI.
worker = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/AutoCollections.kt").read_text()
engine = sheet + worker
store = (ROOT / "app/src/main/java/com/limaraya/raya/data/PeopleFaces.kt").read_text()
build = (ROOT / "app/build.gradle.kts").read_text()
manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
collections = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/CollectionsScreen.kt").read_text()
tiles = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/AutoCollectionTiles.kt").read_text()
checks = {
    "bundled model hash pinned": "PEOPLE_MODEL_SHA256" in sheet and hashlib.sha256(
        (ROOT / "app/src/main/assets/models/mobile_facenet.tflite").read_bytes()
    ).hexdigest() == "2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651",
    "no model download network": "URL(" not in engine and "HttpURLConnection" not in engine,
    "encrypted no-backup store": "noBackupFilesDir" in store and "AES/GCM/NoPadding" in store and "AndroidKeyStore" in store,
    "delete face data": "fun clear()" in store and "Delete face data" in sheet,
    "opt-in copy": "optedIn" in store and "Aktifkan pengelompokan otomatis" in sheet,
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
        "awaitPeopleModulesReady" in worker
        and "STATE_COMPLETED" in worker
        and "getCompiledModelClient" in worker
        and "areModulesAvailable" in worker
    ),
    "scan diagnostic copyable": (
        "formatPeopleScanDiagnostic" in worker
        and "people-scan-diagnostic.txt" in worker
        and "Salin diagnostik" in sheet
    ),
    "per-photo failure isolation": "peopleScanFailureIsSystemic" in worker,
    "no raw scan error in ui": "Pemindaian wajah berhenti: ${" not in engine
        and "peopleScanErrorKind" in worker,
    "ai grouping entry labeled": 'openedUtility = "ai"' in collections
        and 't("AI sources", "Sumber AI")' in tiles
        and 't("People", "Orang")' in tiles
        and 'openedUtility = "people"' in collections,
    # Crash startup 41a98a3: R8 membuang konstruktor WorkDatabase_Impl/
    # InputMerger (refleksi) dan WorkManager auto-init meledak sebelum
    # Activity. Jalur buka galeri wajib bebas inisialisasi wajah.
    "startup free of face init": (
        'android:name="com.google.mlkit.common.internal.MlKitInitProvider"' in manifest
        and 'android:name="androidx.work.WorkManagerInitializer"' in manifest
        and manifest.count('tools:node="remove"') >= 2
        and "MlKit.initialize" in worker
        and "Configuration.Provider" in (
            ROOT / "app/src/main/java/com/limaraya/raya/RayaApplication.kt"
        ).read_text()
    ),
    # Audit 25 Des 2026 malam: hash model diverifikasi sebelum dipakai,
    # simpan/hapus antre mutex, pindai kosong tidak membangunkan ML Kit.
    "model hash verified at runtime": "MessageDigest" in worker
        and "modelHash == PEOPLE_MODEL_SHA256" in worker,
    "people saves serialized": "saveMutex" in sheet and "savePeople" in worker,
    "empty scan stays lazy": "pending.isEmpty()" in worker and "if (!working.optedIn) return false" in worker,
    # Akar NPE 26 Des 2026: registrar ML Kit ditemukan lewat nama kelas
    # di manifest; R8 wajib mempertahankannya utuh.
    "r8 keeps mlkit registrars": all(
        token in (ROOT / "app/proguard-rules.pro").read_text() for token in (
            "-keep class * implements com.google.firebase.components.ComponentRegistrar",
            "MlKitComponentDiscoveryService",
            "-keep class * extends androidx.work.ListenableWorker",
        )
    ),
    # Pengelompokan otomatis di belakang layar + progres notifikasi.
    "automatic background grouping": (
        "AutoCollectionsWorker" in worker
        and "setForeground" in worker
        and "FOREGROUND_SERVICE_TYPE_DATA_SYNC" in worker
        and "enqueueThrottled" in worker
        and "PeriodicWorkRequestBuilder" in worker
        and 'android:foregroundServiceType="dataSync"' in manifest
        and "POST_NOTIFICATIONS" in manifest
    ),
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

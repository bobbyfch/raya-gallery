#!/usr/bin/env python3
"""Guard: face people stays opt-in, on-device, encrypted, deletable."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sheet = (ROOT / "app/src/main/java/com/limaraya/raya/feature/collections/PeopleSheet.kt").read_text()
store = (ROOT / "app/src/main/java/com/limaraya/raya/data/PeopleFaces.kt").read_text()
checks = {
    "model hash pinned": "PEOPLE_MODEL_SHA256" in sheet and "sha256(bytes) != PEOPLE_MODEL_SHA256" in sheet,
    "only model download network": sheet.count("URL(") == 1 and "PEOPLE_MODEL_URL" in sheet,
    "encrypted no-backup store": "noBackupFilesDir" in store and "AES/GCM/NoPadding" in store and "AndroidKeyStore" in store,
    "delete face data": "fun clear()" in store and "Delete face data" in sheet,
    "opt-in copy": "optedIn" in store and "Download model and scan" in sheet,
    "no bundled mlkit": "play-services-mlkit-face-detection" in (ROOT / "gradle/libs.versions.toml").read_text(),
}
failed = [k for k, v in checks.items() if not v]
if failed:
    raise SystemExit("People privacy guard failed: " + ", ".join(failed))
print("PASS: people face privacy guards")

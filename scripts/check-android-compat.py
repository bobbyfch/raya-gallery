#!/usr/bin/env python3
"""Anti-kambuh kompatibilitas Android 11-17 (API 30-37).

Menjaga kelas bug yang ditemukan audit 25 Des 2026:
- deklarasi izin media harus berbatas versi yang benar, dan
- pembacaan GPS EXIF harus lewat URI require-original (izin
  ACCESS_MEDIA_LOCATION saja tidak membuka lokasi ter-redact).
Lint NewApi di CI menjaga pemanggilan API tanpa guard; cek ini
menjaga hal yang tidak terlihat lint (string izin/kolom, redaksi).
Matriks lengkap: docs/ANDROID-SUPPORT.md.
"""
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parent.parent
failed = []


def read(rel):
    return (root / rel).read_text(encoding="utf-8")


manifest = read("app/src/main/AndroidManifest.xml")


def permission_block(name):
    match = re.search(
        r'<uses-permission[^>]*android:name="android\.permission\.'
        + re.escape(name)
        + r'"[^>]*/>',
        manifest,
    )
    return match.group(0) if match else None


bounds = {
    "READ_EXTERNAL_STORAGE": 'android:maxSdkVersion="32"',
    "READ_MEDIA_IMAGES": 'android:minSdkVersion="33"',
    "READ_MEDIA_VIDEO": 'android:minSdkVersion="33"',
    "READ_MEDIA_VISUAL_USER_SELECTED": 'android:minSdkVersion="34"',
    "MANAGE_MEDIA": 'android:minSdkVersion="31"',
}
for name, bound in bounds.items():
    block = permission_block(name)
    if block is None:
        failed.append(f"manifest: {name} tidak dideklarasikan")
    elif bound not in block:
        failed.append(f"manifest: {name} harus berbatas {bound}: {block}")

# Izin yang tidak dipakai fitur Raya tidak boleh ikut terdeklarasi.
for name in ("POST_NOTIFICATIONS", "SCHEDULE_EXACT_ALARM", "FOREGROUND_SERVICE"):
    if f"android.permission.{name}" in manifest:
        failed.append(f"manifest: {name} terdeklarasi padahal tidak dipakai")

gps_readers = [
    "app/src/main/java/com/limaraya/raya/data/ExifTrace.kt",
    "app/src/main/java/com/limaraya/raya/data/PrivacyScan.kt",
    "app/src/main/java/com/limaraya/raya/data/ShareAmanPlus.kt",
]
helper = "app/src/main/java/com/limaraya/raya/data/MediaOriginal.kt"
if "MediaStore.setRequireOriginal" not in read(helper):
    failed.append(f"{helper}: setRequireOriginal hilang")
for rel in gps_readers:
    if "originalMediaUri(" not in read(rel):
        failed.append(f"{rel}: baca GPS harus lewat originalMediaUri")

if failed:
    print("check-android-compat FAILED")
    for line in failed:
        print(" -", line)
    sys.exit(1)
print("check-android-compat OK")

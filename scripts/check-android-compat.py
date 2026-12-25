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
for name in ("SCHEDULE_EXACT_ALARM",):
    if f"android.permission.{name}" in manifest:
        failed.append(f"manifest: {name} terdeklarasi padahal tidak dipakai")

# Pengelompokan otomatis (26 Des 2026) memakai foreground worker +
# notifikasi progres: izinnya wajib ada dengan batas versi yang benar
# dan tipe foreground service wajib dinyatakan (target Android 14+).
for name in ("FOREGROUND_SERVICE", "FOREGROUND_SERVICE_DATA_SYNC", "WAKE_LOCK"):
    if f"android.permission.{name}" not in manifest:
        failed.append(f"manifest: {name} hilang, worker koleksi otomatis butuh izin ini")
notif_block = permission_block("POST_NOTIFICATIONS")
if notif_block is None or 'android:minSdkVersion="33"' not in notif_block:
    failed.append("manifest: POST_NOTIFICATIONS harus ada dengan minSdkVersion 33")
if 'android:foregroundServiceType="dataSync"' not in manifest:
    failed.append("manifest: SystemForegroundService wajib foregroundServiceType dataSync")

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

# Predictive back: opt-in eksplisit agar animasi sistem jalan di
# Android 13-15 juga, bukan hanya default target 36 di Android 16+.
if 'android:enableOnBackInvokedCallback="true"' not in manifest:
    failed.append("manifest: enableOnBackInvokedCallback harus true (predictive back 13-15)")

# Bahasa per-aplikasi Android 13+: Raya harus muncul di pengaturan
# sistem dengan daftar bahasa yang sama dengan pilihan di aplikasi.
if 'android:localeConfig="@xml/locales_config"' not in manifest:
    failed.append("manifest: localeConfig hilang (bahasa per-aplikasi Android 13+)")
else:
    locales = read("app/src/main/res/xml/locales_config.xml")
    for tag in ('android:name="en"', 'android:name="id"'):
        if tag not in locales:
            failed.append(f"locales_config: {tag} hilang")
i18n = read("app/src/main/java/com/limaraya/raya/data/I18n.kt")
if "syncPerAppLanguage" not in i18n or "SDK_INT < 33" not in i18n:
    failed.append("I18n: sinkron bahasa per-aplikasi (API 33+) hilang/tanpa guard")

# Preview share sheet: EXTRA_TITLE generik, tanpa nama berkas.
share = read("app/src/main/java/com/limaraya/raya/ui/components/ShareSheet.kt")
if "Intent.EXTRA_TITLE" not in share or "sharePreviewTitle" not in share:
    failed.append("ShareSheet: EXTRA_TITLE preview share sheet hilang")

# Ordered selection picker multi: urutan pilihan pengguna dijaga di
# picker yang mendukung, diabaikan picker lama.
picker = read("app/src/main/java/com/limaraya/raya/ui/components/RayaDocumentPickerHost.kt")
if "setOrderedSelection(true)" not in picker:
    failed.append("RayaDocumentPickerHost: ordered selection picker multi hilang")

if failed:
    print("check-android-compat FAILED")
    for line in failed:
        print(" -", line)
    sys.exit(1)
print("check-android-compat OK")

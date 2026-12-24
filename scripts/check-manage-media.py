#!/usr/bin/env python3
"""Anti-kambuh akses kelola media (MANAGE_MEDIA).

Dialog consent Android hilang hanya bila manifest mendeklarasikan
MANAGE_MEDIA dan pengguna memberi aksesnya; jalur consent broker yang ada
tidak boleh dilewati. Cek ini menjaga deklarasi + helper + entri
pengaturan tetap ada.
"""
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parent.parent
checks = [
    ("app/src/main/AndroidManifest.xml", "android.permission.MANAGE_MEDIA"),
    ("app/src/main/AndroidManifest.xml", "android.permission.ACCESS_MEDIA_LOCATION"),
    ("app/src/main/java/com/limaraya/raya/data/MediaManagement.kt", "MediaStore.canManageMedia"),
    ("app/src/main/java/com/limaraya/raya/data/MediaManagement.kt", "ACTION_REQUEST_MANAGE_MEDIA"),
    ("app/src/main/java/com/limaraya/raya/feature/settings/SettingsScreen.kt", "izin-kelola-media"),
]

failed = []
for rel, needle in checks:
    text = (root / rel).read_text(encoding="utf-8")
    if needle not in text:
        failed.append(f"{rel}: missing {needle!r}")

if failed:
    print("check-manage-media FAILED")
    for line in failed:
        print(" -", line)
    sys.exit(1)
print("check-manage-media OK")

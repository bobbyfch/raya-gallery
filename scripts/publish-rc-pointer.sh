#!/usr/bin/env bash
set -euo pipefail
# Penunjuk kanal RC: tag tetap "rc" hanya memuat update.json yang
# menunjuk APK di rilis RC bernomor terbaru (atau Release sesudahnya,
# agar pengguna RC naik ke Stable). APK tidak diduplikat ke sini,
# jadi tidak ada salinan kedua yang bisa menyimpang; aplikasi tetap
# memverifikasi ukuran, SHA-256, package, versionCode, dan signer.
# Panggil hanya SESUDAH rilis yang ditunjuk terbit publik.
MANIFEST="${1:-update.json}"
[[ -f "$MANIFEST" ]]
TITLE="Raya Gallery RC"
NOTES="Penunjuk pembaruan kanal kandidat rilis. Berkas update.json di sini selalu menunjuk APK RC atau Release terbaru; unduh APK dari rilis bernomor yang ditunjuk, bukan dari sini."
if gh release view rc >/dev/null 2>&1; then
  gh release upload rc "$MANIFEST" --clobber
  gh release edit rc --title "$TITLE" --notes "$NOTES" --prerelease --latest=false
else
  # Tag "rc" hanya namespace unduhan tetap; tag otoritatif ada di
  # field tag update.json, jadi tag ini tidak perlu digeser sesudahnya.
  gh release create rc --target "$BUILD_SHA" --prerelease --latest=false \
    --title "$TITLE" --notes "$NOTES" "$MANIFEST"
fi

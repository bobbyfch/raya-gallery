#!/usr/bin/env bash
set -euo pipefail

apk="${1:?Pass the signed universal APK}"
# Keputusan Bobby 25 Des 2026: batas APK 25 MB, kisaran 15 MB masih oke;
# sekecil mungkin yang masuk akal, pertumbuhan harus terjustifikasi.
warn_limit=22000000
hard_limit=25000000
preferred=$((8 * 1024 * 1024))
bytes="$(stat -c '%s' "$apk")"
if (( bytes > 0 )); then
  python3 "$(dirname "${BASH_SOURCE[0]}")/apk-size-report.py" "$apk"
fi
if (( bytes == 0 )); then
  echo "::error::Universal APK is empty." >&2
  exit 1
fi
if (( bytes > hard_limit )); then
  echo "::error::Universal APK is ${bytes} bytes, above Bobby's ${hard_limit}-byte limit." >&2
  exit 1
fi
if (( bytes > warn_limit )); then
  echo "::warning::Universal APK is ${bytes} bytes, approaching the ${hard_limit}-byte limit; growth must be justified in the size report."
fi
if (( bytes > preferred )); then
  echo "::warning::APK above lightweight 8 MiB target; check the size report for meaningful growth."
fi
printf 'Universal APK: %s bytes (limit: %s)\n' "$bytes" "$hard_limit"

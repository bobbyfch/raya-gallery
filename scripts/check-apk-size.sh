#!/usr/bin/env bash
set -euo pipefail

apk="${1:?Pass the signed universal APK}"
limit=12000000
preferred=$((8 * 1024 * 1024))
bytes="$(stat -c '%s' "$apk")"
if (( bytes > 0 )); then
  python3 "$(dirname "${BASH_SOURCE[0]}")/apk-size-report.py" "$apk"
fi
if (( bytes == 0 || bytes > limit )); then
  echo "::error::Universal APK is ${bytes} bytes; limit is ${limit} bytes (12 MB)." >&2
  exit 1
fi
if (( bytes > preferred )); then
  echo "::warning::APK above lightweight 8 MiB target; check the size report for meaningful growth."
fi
printf 'Universal APK: %s bytes (budget: %s)\n' "$bytes" "$limit"

#!/usr/bin/env bash
# Uses only a disposable connected QA device; does not modify the media library.
set -euo pipefail
[[ "${RAYA_QA_DEVICE:-}" == disposable ]] || { echo 'Set RAYA_QA_DEVICE=disposable only on an isolated test device.' >&2; exit 2; }
[[ -n "${ANDROID_SERIAL:-}" ]] || { echo 'Set ANDROID_SERIAL to the explicit QA device.' >&2; exit 2; }
count="${1:?Expected synthetic PNG count (100, 1000, 5000, 10000, 25000, 50000 or 100000)}"
out="${2:?New output directory}"
[[ "$count" =~ ^(100|1000|5000|10000|25000|50000|100000)$ ]] || exit 2
pkg=com.limaraya.raya
# Keep current five-trial smoke workflow quick; use 20–50 for a device study.
cold_trials="${RAYA_QA_COLD_TRIALS:-5}"
hot_trials="${RAYA_QA_HOT_TRIALS:-0}"
[[ "$cold_trials" =~ ^([5-9]|[1-4][0-9]|50)$ ]] || { echo 'RAYA_QA_COLD_TRIALS must be 5–50.' >&2; exit 2; }
[[ "$hot_trials" =~ ^([0-9]|[1-4][0-9]|50)$ ]] || { echo 'RAYA_QA_HOT_TRIALS must be 0–50.' >&2; exit 2; }
script_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
mkdir "$out"
adb get-state >/dev/null
adb shell pm path "$pkg" | grep -q 'package:'
adb shell getprop ro.product.model > "$out/model.txt"
adb shell getprop ro.build.version.sdk > "$out/api.txt"
adb shell wm size > "$out/display.txt"
adb shell dumpsys display > "$out/display-details.txt"
adb shell dumpsys package "$pkg" | grep -E 'version(Name|Code)=' > "$out/version.txt"
# Verify the test corpus is indexed; filesystem count alone is insufficient.
adb shell "content query --uri content://media/external/images/media --projection _id --where \"relative_path LIKE 'Pictures/RayaSynthetic/%'\"" > "$out/indexed.txt"
actual="$(grep -c '^Row:' "$out/indexed.txt" || true)"
if [[ "$actual" != "$count" ]]; then
  echo "Indexed $actual but expected $count; wait for MediaStore or fix corpus before measuring." >&2
  exit 1
fi
activity="$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER "$pkg" | tail -1 | tr -d '\r')"
[[ "$activity" == "$pkg/"* ]] || { echo "Can't resolve the launcher activity." >&2; exit 1; }
automation="${RAYA_QA_AUTOMATION:-manual}"
if [[ "$automation" == manual ]]; then
  echo 'Complete permissions/onboarding, close any modal and leave Raya on Moments. Press Enter to begin cold launch trials.'
  read -r
elif [[ "$automation" != emulator || ! "$ANDROID_SERIAL" =~ ^emulator-[0-9]+$ ]]; then
  echo 'Automation is restricted to an explicit emulator serial.' >&2
  exit 2
fi
for attempt in $(seq 1 "$cold_trials"); do
  # Process-cold only: no data clearing, no cache deletion, no ART changes.
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$activity" > "$out/cold-$attempt.txt"
  sleep 3
done
# Optional hot startup observations: Home retains the activity if Android
# permits it. The summary accepts only explicit LaunchState HOT and keeps a
# wrong/missing state as rejected evidence rather than relabeling it.
if (( hot_trials > 0 )); then
  for attempt in $(seq 1 "$hot_trials"); do
    adb shell input keyevent KEYCODE_HOME
    sleep 1
    adb shell am start -W -n "$activity" > "$out/hot-$attempt.txt"
    sleep 1
  done
fi
if [[ "$automation" == manual ]]; then
  echo 'Confirm Moments has loaded and thumbnails are visible. Press Enter to reset frame counters.'
  read -r
else
  # Verify the actual Raya UI, not just the provider count. The compact
  # Moments heading displays the same exact count with a shorter label.
  matches_moments_count() {
    python3 -c '
import sys
import xml.etree.ElementTree as ET
count = f"{int(sys.argv[1]):,}"
labels = {f"{count} moments", count.replace(",", ".") + " momen"}
try:
    root = ET.parse(sys.argv[2])
except (ET.ParseError, OSError):
    sys.exit(1)
sys.exit(0 if any(n.get("package") == "com.limaraya.raya" and
                  (n.get("text") in labels or n.get("content-desc") in labels)
                  for n in root.iter("node")) else 1)
' "$count" "$out/ui-before.xml"
  }
  loaded=0
  for attempt in $(seq 1 12); do
    if timeout 20 adb shell uiautomator dump /sdcard/raya-qa.xml >/dev/null 2>&1 &&
       adb pull /sdcard/raya-qa.xml "$out/ui-before.xml" >/dev/null &&
       matches_moments_count; then
      loaded=1
      break
    fi
    sleep 5
  done
  [[ "$loaded" == 1 ]] || { echo 'Moments did not expose the expected count; benchmark invalid.' >&2; exit 1; }
  adb exec-out screencap -p > "$out/before.png"
fi
adb shell dumpsys gfxinfo "$pkg" reset > "$out/gfx-reset.txt"
adb shell dumpsys meminfo "$pkg" > "$out/memory-before.txt"
if [[ "$automation" == manual ]]; then
  echo 'Fast scroll both directions, pinch grid, open/swipe/back through five photos, then press Enter.'
  read -r
else
  size="$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+' | tail -1)"
  width="${size%x*}"; height="${size#*x}"
  [[ "$width" =~ ^[0-9]+$ && "$height" =~ ^[0-9]+$ ]]
  x=$((width / 2)); top=$((height * 30 / 100)); bottom=$((height * 75 / 100))
  for attempt in $(seq 1 10); do
    adb shell input swipe "$x" "$bottom" "$x" "$top" 220
    sleep .25
  done
  adb exec-out screencap -p > "$out/scrolled.png"
  if cmp -s "$out/before.png" "$out/scrolled.png"; then
    echo 'Scroll screen did not change; benchmark invalid.' >&2
    exit 1
  fi
  for attempt in $(seq 1 10); do
    adb shell input swipe "$x" "$top" "$x" "$bottom" 220
    sleep .25
  done
fi
adb shell dumpsys gfxinfo "$pkg" > "$out/gfx-after.txt"
adb shell dumpsys gfxinfo "$pkg" framestats > "$out/framestats.txt"
adb shell dumpsys meminfo "$pkg" > "$out/memory-after.txt"
python3 "$script_dir/summarize-gallery-benchmark.py" "$out" > "$out/summary.json"
printf '%s\n' 'Done. Raw observations and summary.json; TotalTime is not time-to-full-display, gfxinfo is not a substitute for Macrobenchmark or Perfetto.'

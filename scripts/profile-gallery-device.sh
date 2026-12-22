#!/usr/bin/env bash
# Read-only measurement of an installed test build. No media is added/deleted.
# Run on a dedicated QA device/library, after selecting 10k/100k synthetic media.
set -euo pipefail
package=com.limaraya.raya
out="${1:-$(mktemp -d -t raya-gallery-profile.XXXXXX)}"
mkdir -p "$out"
adb get-state >/dev/null
adb shell pm path "$package" | grep -q 'package:' || { echo 'Install Raya on the QA device first.' >&2; exit 1; }
# No force-stop, profile reset, or settings modification on a personal device.
adb shell getprop ro.product.model > "$out/model.txt"
adb shell getprop ro.build.version.sdk > "$out/api.txt"
adb shell wm size > "$out/display.txt"
adb shell dumpsys gfxinfo "$package" > "$out/gfx-before.txt"
adb shell dumpsys meminfo "$package" > "$out/memory-before.txt"
printf '%s\n' 'On the QA device: open Moments, scroll fast 20s both directions, pinch grid, open/swipe/back, compare four photos and browse a preset. Then press Enter.'
read -r
adb shell dumpsys gfxinfo "$package" > "$out/gfx-after.txt"
adb shell dumpsys gfxinfo "$package" framestats > "$out/framestats.txt"
adb shell dumpsys meminfo "$package" > "$out/memory-after.txt"
printf 'Saved raw observations to %s. Compare the same build, library and refresh rate; this is not a Macrobenchmark or battery measurement.\n' "$out"

#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
platform=android-37.2
build_tools=36.1.0
if [[ -f "$ANDROID_HOME/platforms/$platform/android.jar" && -x "$ANDROID_HOME/build-tools/$build_tools/aapt2" ]]; then
  exit 0
fi

# sdkmanager exits once it has consumed enough replies; yes may receive SIGPIPE.
set +o pipefail
yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null
set -o pipefail
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;$platform" "build-tools;$build_tools"

# Stability candidate audit — 3 January 2027

Baseline: main `4e99e6e289ba279f68f1f4eeaa6fadce40b7cb6b`, v1.3.6, application ID
`com.limaraya.raya`, minSdk 30, targetSdk 37, compileSdk 37.2. AGP 9.5.3,
Kotlin 2.5.0, Compose BOM 2026.12.00. No dependency, signing, version, theme,
or distribution changes. CI baseline succeeded; actual device behavior was not established.

## Root causes and scope

- A legacy album cover length of 2147483647 overflows an Int sum before substring.
  Subtraction-based bounds checks prevent overflow in both reference and owner parsing.
- External VIEW sessions cannot safely restore URI grants following process death.
  Clear stale saved windows synchronously and retire invalid restored routes. Only
  materialize the bounded local window instead of a full-library key list.
- Info parsing/AI sources conflated failed reads with no AI evidence. Keep a failed
  observation unknown, propagate cancellation, and do not erase a positive
  observation of the exact same revision with a different partial read.
- A provider may stream more data than its declared size. Refuse excess before
  writing, and check cancellation before publishing the pending output.
- Restored consent journal counts could exceed the requested total; the writer
  could exceed the reader's 1 MiB cap. Reject both.
- Scrub preview's scaled decoder bypassed an existing coded-size guard; reuse
  the frame capture size/time contract. Unsupported sources retain timestamp scrubbing.
- AI/cleanup large cache snapshots were constructed on the caller's UI thread.
  Move those operations off the main dispatcher; surface synchronous scheduling
  and cache-write failure without treating cancellation as failure.
- The ADB smoke harness could miss an unexpected process relaunch. Check PID
  before/after UI dump and interactions; repeat Info, require crash and event logs.

## Evidence available in execution environment

- Baseline: 25 CI source/asset/host checks passed. Candidate: 25 passed;
  final repeat 25/25 passed. No Android SDK, adb or /dev/kvm
  initially available. Gradle distribution obtained and SHA-256 verified;
  SDK package manifests failed; Android plugin 9.5.3 could not resolve in VM
  so Gradle test/lint/assemble could not reach Android tasks.
- Kotlin compiler 2.4.21, JDK 21: isolated extracted production Kotlin methods
  reproduced StringIndexOutOfBoundsException on baseline for legacy cover length
  2147483647, and candidate passed 16 boundary checks. This is **not** full Gradle,
  instrumentation, or device testing. Regression tests also added in the app suite.
- Actual Android runtime, release APK/R8 installation, device screenshots, 100–100k
  mixed-media live tests, startup percentiles, memory/CPU/GPU, battery, codec
  compatibility, Android migration and OEM behavior are **Not Tested** locally.
- No crash-free production claim; no stable release or signing change.

## Residual risks / next gates

1. Full candidate CI: unit, lint, compile instrumentation, minified assembly,
   license and screenshot gate; then release-equivalent synthetic emulator workflow.
2. Test real permission revocation, dynamic process death, external grant, corrupted
   MediaStore data, notification denial, Doze and Xiaomi/POCO battery restrictions.
3. WorkManager async enqueue/backoff remains a residual risk; test deferral/review
   promotion and cancellation on real WorkManager. Cleanup thumbnail provider
   cancellation signal and precise per-phase queue ownership warrant targeted tests.
4. Collections stale ID can leave a loading surface. Avoid clearing newly created
   IDs before DataStore emission; verify state transitions with instrumented test
   before changing behavior. Direct Info rename/move identity revalidation is
   another residual storage risk. No claim of full interaction coverage.
5. The existing manual screen/benchmark matrix covers synthetic photos, not all
   mixed media formats; measure larger corpora and physically test POCO F6.

## Upstream references

- Android: https://developer.android.com/kotlin/coroutines/coroutines-best-practices (main-safe dispatchers and cancellation)
- Android: https://developer.android.com/develop/ui/compose/state-saving (minimal saved-instance state)
- Android: https://developer.android.com/reference/android/media/MediaMetadataRetriever (scaled video frames)
- Android: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work (unique work ownership)

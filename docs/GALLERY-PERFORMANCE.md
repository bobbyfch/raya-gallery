# Gallery performance QA

Measure the same signed or release-equivalent APK, device, Android version,
refresh rate, display size and library contents on every run. Use an isolated
emulator or spare test device, never a personal photo library. No performance
metrics have been measured by this repository change.

## Corpus and repeatable journey

1. Create an empty test gallery with:

   `python3 scripts/generate-gallery-corpus.py /tmp/RayaSynthetic --count 10000`

   Repeat in separate empty libraries with 1,000, 5,000, 10,000, 25,000, 50,000 and 100,000 items. The 100-item corpus is for smoke tests
   only. Fixtures are distinct 96×96 PNGs split across folders of 1,000:
   they exercise enumeration, grouping, and scrolling at scale but are
   intentionally not representative of real camera decode cost or duplicate scanning.
2. Copy the fixture directory into `/sdcard/Pictures/RayaSynthetic` on a dedicated
   device (e.g. `adb -s SERIAL push /tmp/RayaSynthetic /sdcard/Pictures/`).
   Wait for the system media scanner to index the files, or restart the **test**
   emulator if needed. Do not use synthetic counts as evidence until indexed.
   For decode pressure, repeat the manual journey with a separate comparable
   library of high-resolution photos, HEIC/RAW and videos.
3. Install the matching APK and finish onboarding; select the same grid size,
   sorting, grouping, and theme. Use a fresh output directory for every run:

   `ANDROID_SERIAL=SERIAL RAYA_QA_DEVICE=disposable bash scripts/benchmark-gallery-device.sh 10000 /tmp/raya-10k-run1`

   The script verifies the indexed PNG count and captures five process-cold
   launch trials by default, frame counters, recent frame timings, and memory. On a
   disposable hardware QA device, set `RAYA_QA_COLD_TRIALS=20` and optionally
   `RAYA_QA_HOT_TRIALS=20` to collect a larger sample. Hot trials are accepted
   only when Android explicitly reports `HOT`; warm launch is not automatically
   inferred from process state. It resets
   only per-app frame counters, not files or app data.
4. Repeat at least three times for each corpus and device; include a small
   phone, large phone, tablet, and actual Poco F6 where available. Compare
   median and range of launch times, janky-frame ratio from gfxinfo, and memory
   changes. `summary.json` reports nearest-rank p50/p95/p99 of valid ADB
   `TotalTime` observations and recent unflagged frame wall times
   (`FrameCompleted - IntendedVsync`), plus OS-reported jank and sampled PSS.
   For a previous run, regenerate the JSON with
   `python3 scripts/summarize-gallery-benchmark.py /tmp/raya-10k-run1`.
   The sample and rejection counts make small-sample tails and missing evidence
   explicit; a five-trial p99 is only the sample maximum. This is not measured
   Macrobenchmark frameOverrunMs, display presentation, or memory peak.
   Use a controlled StartupMode.WARM Macrobenchmark for warm launch.
   Record dropped frames/blank tiles/errors observed in the journey.
   Keep the raw files. Do not report a zero or improvement when a metric is
   unavailable. Treat PSS snapshots as sampled memory, not peak memory.

## Baseline profiles

Raya already depends on ProfileInstaller. That alone is **not** evidence of
an app-specific Baseline Profile or improved startup. Profile generation needs
a real device trace from critical journeys in the current source revision.

Use Android Studio's Baseline Profile module template (separate test module,
no new production APK dependency) on a dedicated Android 13+ device. Collect
startup, Moments scroll, album open, media viewer and preset browsing. Use
the template's non-minified profile generation variant so rules refer to
original symbols; do not check in obfuscated runtime class names or invented
rules. Keep normal release builds independent of device availability. Verify
generated rules against the exact commit, then integrate via the Android
Gradle Plugin and verify the final APK contains the compiled profile.
Benchmark with a release-equivalent minified variant and compare
CompilationMode.None versus Partial with required Baseline Profile on real
hardware; repeat on the same corpus and device. Do not use emulator timing
to claim real handset speed. Do not claim a profile exists simply because
a library ships its own profile.

References: [Create Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile),
[Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview),
[gfxinfo and dumpsys](https://developer.android.com/tools/dumpsys).

### Hosted emulator (optional)

The `Gallery benchmark and visual smoke` workflow is manual-only. Run it only on an explicit request; routine source pushes do not launch it. Visual mode runs four independent fresh emulator jobs (phone and wide navigation; phone and wide editor), using the supported software rendering mode. All jobs must pass before claiming visual QA success. ANR events and stack diagnostics are retained; software emulator frame times are not physical-device results.
Dispatch it on main from Actions, choosing 100 items first to validate
setup. It installs a release-equivalent APK with an ephemeral QA-only
signature, grants media access on a disposable emulator, generates the
selected corpus, requires exact MediaStore count and the actual Moments
count in the UI hierarchy, then executes five process-cold startups by default and deterministic
vertical scrolls. The optional visual smoke and extended editor suite add gesture, viewer and editor checks; these still do not establish battery usage or actual hardware performance. See the artifact
for screenshots, indexed count, logs, raw frame/memory metrics. On a
nonzero run, inspect the recorded diagnostics; no metrics are implied.
Use this workflow as an emulator smoke test, not proof of Poco F6 performance.

The current source includes `app/src/main/baseline-prof.txt`, a manually
authored startup-rule seed. Its rules are not a measured profile. Do not
treat the file alone as proof of runtime optimization.


## Cold-open loading fix (25 Dec 2026, code-verified only)

Root causes found in code, in startup order: the MediaStore query only
started from a `LaunchedEffect` after first composition and after an
artificial `delay(100)`; every hot resume with unchanged full access ran
another full scan; lock settings were collected through a second
`PrefsStore` chain in composition while the screen stayed blank; the
updater network check competed with first content; and the grid waited
for the entire library cursor before painting anything but a spinner.

Changes: the query starts in `MainActivity.onCreate` before
`setContent` (direct external opens keep their deferral); resume ticks
use the pure `startupLoadAction` decision (review limited scope, reload
on access change, skip unchanged full access — the ContentObserver owns
change detection while the process lives); one DataStore chain feeds
theme and lock settings; the branded splash is held only until lock
settings are known, capped at 1.2s; the updater check waits 1.5s; the
first 360 rows of the same cursor publish early on a cold load with
interactions/count gated by `libraryComplete` until the authoritative
library lands; and grid loading states render a motion-aware skeleton
instead of a spinner. No animation, feature, or privacy boundary was
removed: chunk rows are never composed before unlock, trashed rows are
not published early, and limited-access scope review is unchanged.

Provenance: Android Developers, "Best practices for app optimization"
(defer non-critical initialization until after the first frame;
conditional composition) and "Use a baseline profile" (Compose ships a
library profile; an app-specific generated profile still needs a real
device trace, so the manual seed remains unmeasured). Skill:
jetpack-compose-performance (phase deferral for the skeleton pulse via
`graphicsLayer`, lazy-layout key/contentType already present).

Not measured: POCO F6 cold/warm startup time, frame times, and whether
the provider sort or cursor read dominates on a real library. The
chunk threshold and splash cap are code-level bounds, not device data.

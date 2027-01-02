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

## Runtime follow-up — candidate 1857cc7

- CI #364 passed (unit, lint, minified assembly, screenshot gate). Manual emulator
  [QA #35](https://github.com/bobbyfch/raya-gallery/actions/runs/53335175071)
  found a material main-thread crash, not a successful runtime gate.
- nav-phone and editor-wide crash buffers show `IllegalArgumentException:
  layouts are not part of the same hierarchy` in identical R8 frames. The editor
  failure screenshot shows the launcher after opening Info, and nav-phone later
  displays the system quick-settings shade instead of Moments. Missing labels
  after a crash are not independent evidence of a broken layout.
- Upstream liquidglass-android 2.0.0 source (published sources JAR,
  `GlassRegion.kt`) calls `root.localPositionOf(coordinates, Offset.Zero)`
  in GlassLayer placement. Info uses a separate ModalBottomSheet window with
  ChromeCircleButton -> rayaGlass, inheriting the activity capture region.
  The fix is a single Android View ownership check at the glass adapter:
  same-view controls retain real glass; separate-window controls use the
  existing translucent fallback with unchanged geometry. No global disabling
  of glass, exception swallowing or dependency upgrade.
- Added a real separate-window Compose regression case, and retained repeated
  Info runtime coverage. Root diagnosis is source-correlated, not yet confirmed
  with R8 retrace or red-to-green device execution. Follow-up QA must pass.
- The nav-phone five cold-start am-start samples were p50 3150 ms, p95/p99
  4366 ms; no valid frame/after-memory samples. This failed emulator run is
  not a clean performance benchmark, nor a POCO measurement.
- Prior QA #33 editor-wide artifact had no crash entries, but did not reach
  Info on landscape; it does not establish a passing baseline. The new QA
  archives exact-build R8 mapping for future stack retrace.

## Runtime follow-up — candidate 0d53bad

- CI [53339320447](https://github.com/bobbyfch/raya-gallery/actions/runs/53339320447)
  passed all required job steps. QA
  [#36](https://github.com/bobbyfch/raya-gallery/actions/runs/53342562688)
  used API 35 x86_64 release-equivalent APK, 100 disposable PNGs.
- All three executed suites produced empty crash buffers and no app am_crash/am_anr
  events; the previous hierarchy exception was not reproduced. Info and file options
  were captured in all six editor layouts. Editor-phone completed 320dp, 390dp,
  and dark 320dp journeys; editor-wide completed 1280dp tablet. The 200% font
  Info repeat Back still left the sheet visible; landscape drawer failed to expose
  Settings. nav-phone failed opening Appearance at 320dp. nav-wide did not run:
  sdkmanager's system-image ZIP was invalid. No assertion of complete runtime QA.
- Actual #35 and #36 screenshots show Home header and shelf drawn in front of
  native modal drawer/Settings. Published liquidglass-android 2.0.0 source
  GlassOverlay paints all registered controls above the root content; it does not
  apply the Native drawer's z-order or NavDisplay's route stacking. The next
  candidate restricts the shared overlay to the active, unobscured route.
  The drawer checks actual measured width and offset as well as closed/target
  state, preserving partial-drag behavior, with derived boolean state. Obscured
  controls use the existing in-place material; real glass remains in unobscured
  controls. Modal Info's cross-window guard remains intact.
- The harness now waits for confirmed popup/sheet dismissal before the next Back,
  checks every repeated close, and tests explicit Close separately. This addresses
  possible animation/input timing without labeling a still-open sheet as passing.
  A dedicated non-verbal semantics ID identifies the actual drawer viewport even
  when a full-width drawer has no scrim; capture drawer before selecting an action.
  If any wait fails, preserve evidence rather than retrying clicks blindly.
- #36 failed nav phone benchmark: five cold am-start samples p50 2447 ms,
  p95/p99 5317 ms, 71/74 gfxinfo frames marked janky in software emulator.
  No real-device, clean before/after performance or battery claim.

## Runtime follow-up — candidate 939ca29

- [CI #366](https://github.com/bobbyfch/raya-gallery/actions/runs/53346678723)
  passed. [QA #37](https://github.com/bobbyfch/raya-gallery/actions/runs/53348632191)
  ran all four suites with 100 synthetic images on Android 15/API 35. Both
  editor suites passed, including normal/large-font Info, repeated Back and
  tablet/landscape. All four crash buffers were empty. Phone 320dp and
  landscape drawer screenshots show the previous Home-overlay layering defect
  no longer visible (artifacts 18485968883 and 18487203022).
- Navigation suites were **not** green. One phone UI ANR while entering the
  second local picker sequence: actual OS report, PID 7180, 20:04:58 UTC, after
  successful Memories, native date picker, Tools and Favorites screenshots.
  Main is in Dialog.dismiss -> HardwareRenderer.destroy -> RenderProxy::destroy
  waiting for RenderThread; RenderThread is blocked in BufferQueueProducer
  dequeueBuffer -> emulator EGL swapBuffers. Emulator log records invalid
  ColorBuffer errors and ANGLE/SwiftShader + lavapipe software rendering.
  This is a graphics-path ANR, not evidence of app main-thread media I/O.
  Classification: **suspected emulator renderer issue, not proven**, remain
  blocked until controlled retry. No app design or exception masking change.
  Android ANR guidance recognizes GPU hangs as an input-dispatch ANR cause:
  https://developer.android.com/topic/performance/anrs/diagnose-and-fix-anrs
- Landscape missing Memories: exact screenshots/XML show the root shortcut
  grid scrolled 166px net (Shortcuts y354→188; Favorites y474→308), but never
  reached the third row. Drawer action already completed. The harness's five
  forward small swipes then reverse were insufficient. Extend only this
  target's bounded reveal budget; retain direct grid journey and strict target,
  not substitute the drawer. Host mock test fails with original hard-coded
  threshold and passes with the bounded budget; runtime remains unverified.
- Retry just both navigation suites (same app source), with explicit
  `swiftshader` backend as a controlled renderer alternative, not Android UI
  changes. Default remains `software`; record selected backend, raw logs and
  all existing crash/ANR gates. No performance comparisons between backends:
  https://developer.android.com/studio/run/emulator-acceleration
- If the ANR repeats on the alternate backend, isolate picker/window lifecycle
  on a fresh emulator/device with the exact trace before another app patch.
  Neither an empty Java crash log nor an alternate-backend pass establishes
  zero ANR on physical phones or on the original renderer.

## Runtime follow-up — candidate 8868220 and picker window ownership

- [CI #367](https://github.com/bobbyfch/raya-gallery/actions/runs/53352627289)
  passed. [QA #38](https://github.com/bobbyfch/raya-gallery/actions/runs/53352711394)
  used explicit SwiftShader. Both emulators became unavailable (phone ADB
  connection closed during benchmark; wide ADB offline after Year screenshot).
  Artifacts 18486824006 and 18487494197 have **unavailable** crash/events/ANR
  diagnostics, not valid zero-crash evidence. Invalid color buffer in emulator
  log. No confirmation of #37 ANR cause, neither navigation gate passed.
- Narrowed #37 sequence: ANR after Favorites and before first local-picker
  screenshot. Exact dialog involved cannot be recovered from the native
  teardown stack. Source inspection exposed a concrete avoidable window
  lifecycle defect common to every local picker: `PickerLoading` created a
  native ModalBottomSheet and immediately destroyed it when the async index
  became ready; then RayaPhotoPicker created a second one.
- Centralize the picker window in `RayaPickerSheet` and switch only its
  content. Keep selection/query/tab and permission reconciliation, existing
  grid and off-main index behavior. Loading now occupies the same sheet
  geometry rather than tearing down a renderer mid-focus. This is a
  source-proven defect; whether it caused the ANR is **not yet verified**.
- Source regression guard: two ModalBottomSheet owners on old source; one
  on new source; ready-state branch inside shared host. Added device Compose
  test for actual LocalView identity across loading -> ready -> loading.
  This test must not be called runtime-pass before it runs.
- Add a standalone `nav-picker` smoke on a fresh original-software emulator
  with phase breadcrumbs, selection-specific visible result and dismissal
  checks, plus Settings, without unrelated navigation/benchmark history.
  `all-with-picker` adds this independent check to full original four suites;
  default workflow remains four. The earlier ANR remains recorded even if
  the next attempt passes. If it recurs, isolate further with real device
  traces instead of replacing production glass/theme or swallowing exceptions.

## Runtime follow-up — candidate a2e3099

- [CI #368](https://github.com/bobbyfch/raya-gallery/actions/runs/53353972035)
  passed all build, unit, lint, snapshot and license gates. [QA #39](https://github.com/bobbyfch/raya-gallery/actions/runs/53355877510)
  used original `software` rendering, 100 synthetic images, all five suites.
  All five diagnostic collections succeeded, all five crash buffers empty
  and no Raya `am_crash`/`am_anr` event. Full nav-phone, isolated nav-picker
  and editor-wide passed. Both phone picker suites completed real two-photo
  Collage / Long screenshot, confirmed selection counts, Back and Settings.
  This is credible non-recurrence evidence for the previous ANR scenario,
  not proof of the native renderer root cause or universal stability.
- Three incomplete checks remain: wide Tools Collage below viewport in
  landscape screenshot; tablet screenshot is visibly at Settings/Device &
  about after drawer navigation, while last hierarchy still reports drawer;
  dark chrome probe sent reverse while first scroll had only moved ~74 px
  and header was still visible, then ended in photo viewer. These are
  incomplete user journeys, not new Java crashes. Keep their gates strict.
  Fix test navigation to reveal Tools target, remove stale on-device XML
  before each dump, jointly wait for destination and drawer absence in the
  same fresh hierarchy, and require actual header hide before reverse
  gesture. Do not treat this as verified gesture/semantics fix yet.
- Actual Collage selection screenshot (nav-picker artifact 18488579187,
  `15-collage-selected.png`) reveals near-invisible Layout/Style/Photo text:
  shared RayaSegmented registered an empty track as global glass behind
  foreground siblings, then sampled and painted those siblings over
  themselves. Use a local tonal track with the same dimensions/indicator/
  semantics and retain genuine floating glass elsewhere. Source regression
  guard and existing screenshot test; actual visual comparison must run.
  Add a real Style -> Layout interaction and captures in the original
  two-photo picker journey. Material segmented controls use clear selection:
  https://developer.android.com/develop/ui/compose/components/segmented-button
- Explicitly remove closed/off-route drawer content from accessibility
  semantics, using the same measured drawer visibility as chrome. This
  prevents inactive content identification while preserving open, including
  partially dragged, drawer. Root screenshot and hierarchy must both confirm
  the next navigation. https://developer.android.com/develop/ui/compose/accessibility/merging-clearing
- Upload screenshot comparison artifacts even when the snapshot gate fails;
  review the intentional track change before replacing any golden reference.
  Do not weaken visual comparator to make CI green.
- #39 nav-phone measured five cold am-start samples p50 2506 ms p95/p99
  3917 ms, 89/90 frames marked janky, sampled PSS 52633→110868 KiB.
  Software emulator is not POCO; no TTFD, battery, thermal, clean baseline
  comparison or physical-device performance claim. Retain raw evidence.

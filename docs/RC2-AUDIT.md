# RC2 acceptance review — 23 December 2026

**Status: RC2 published (prerelease, not Stable).** Baseline main 7e112312109a309167dddccb01e156d2b657866b; 914 tracked blobs matched the audited snapshot. Exact baseline CI 51287208775 passed unit tests, lint, debug assembly and integrity checks. Signed Nightly 51288197295 published 9,053,477 bytes (12 MB cap), with uploaded SHA-256 d04b8ee2ffb5e2bbabd95a3943fb05d3912da86b458d1e78a7f1218d053d4492. This is not the new candidate or physical-device evidence.

## Round-one result

Commit a5bad369d4b3fdf8ebb69136ab37a875af1f930d: Android unit tests, lint and debug assembly passed in CI 51296096019. Gradle inventory resolved 121 artifacts; the new collector failed because duplicate coordinate/name observations were treated as ambiguous. The second candidate keys review evidence by coordinate, name and actual archive SHA; truly identical observations deduplicate, conflicting evidence fails, and distinct bytes remain independently reviewed. Synthetic APK license checks and the release-equivalent APK build passed in emulator workflow 51296095917; visual navigation failed in landscape because the harness waited for an offscreen date instead of scrolling the app form. Exact failure screenshot/XML showed the form is scrollable; the harness now scrolls within the verified viewport and retains all target bounds checks. Runtime rerun remains required.

## Round-two result

Commit 01cad2e9a750a60cf34175a8772396581b2cb15f: CI 51298022957 passed Android unit tests, lint, debug assembly, and resolved runtime license evidence. Signed Nightly 51299199897 published 9,088,720 bytes and SHA-256 7a8216acae5b94801e683623cb56c1df74340dfced83320fb2fad6d05985e019. Exact graph review: 120 artifacts, 118 Apache-2.0, one BSD-3-Clause, one MIT; no declared GPL/LGPL. Exact embedded notice bytes and sanitized inventory now staged for distribution. 47 artifact archives lack embedded notices and shaded protobuf version remains unconfirmed.

## Round-three baseline and UI candidate

Exact 4d089495df5ef9f5714031da13a79e6f2742c76e passed CI 51300712239, signed Nightly 51301868933 (9,112,173 bytes), and executed visual smoke 51300712220 attempt 2. Forty-eight screenshots were inspected across five display configurations. Reported limitations: 200% labels, landscape system inset overlap, portrait/landscape date presentation, and picker interaction gaps. New candidate unifies local ordered pickers for collage/long screenshot, scroll-to-top, date/header controls, memories/capsule/slideshow, empty collection and popup layout, and adaptive chrome. It also adds scoped document result handling for Settings backup and Collection package/backup; this is not a blanket fix for every external picker. New source revision checks run before media export publication. Exact candidate CI and visual verification pending; physical device remains unverified.

### Candidate 4dd2ef9

CI 51307113302 passed unit tests, lint, APK assembly and runtime evidence. Visual run 51307113458 failed in the new Collage selection assertion: actual screenshot/XML show synthetic photo grid correctly present, with name on nonclickable child of clickable tile. Harness now resolves the actionable ancestor using the established exact-label helper, and verifies two selections across tabs before opening the respective editor. Portrait screenshots up to that point were reviewed; the new picker has no clipping. Remaining viewport configurations and actual picker flows still need the rerun.

### Published RC2

Exact tag v0.5.0-rc.2 points to d616b79b79b112d03c4d79e2928286356b77b414. CI 51309132972, visual smoke 51309132920, and signed Nightly 51310090259 succeeded. Artifact 17653242605 (SHA-256 88e224db48a373229ed31b5b68d2878a68f593a522d24312d1623e737d5dd012) contains 56 screenshots: 320dp portrait, 320dp landscape, 1280dp tablet, dark and 200% font. The two local pickers successfully selected across photo/album tabs and opened their editors. All screenshots reviewed; at 200% the Moments bottom navigation label still ellipsizes, but tab remains accessible. No actual media export or physical device claim.

RC workflow 51313157029 passed exact commit visual gate, signed APK, version and signing continuity comparisons, and creation of the draft. The job stopped on its immediate metadata check; subsequent API verification confirmed the uploaded draft digest matched the build log exactly. The same verified draft was published, not rebuilt or replaced. Git tag, non-draft prerelease and APK digest independently verified: 9,177,760 bytes; SHA-256 45329bdb3c3be862b61f132cf088b9f5da84ab971c5eff9a212023ace4b4af36. Recovery visibility maintenance retains prior RC records as drafts rather than deleting tags or assets.

## Findings and required gates

| Area | Evidence and status |
| --- | --- |
| UI icons | 146 mapped resources; 123 official Iconoir, six derived, 17 specialized; 80 source blobs verified. Static references all resolved. |
| Data and permissions | Collection trash review now invalidates stale revisions and permission changes, with chunk reauthorization and regression cases. Existing permanent-deletion confirmations remain. Candidate changes require exact-commit CI and device validation. |
| Updates | Required retry now rechecks the channel before retrying a hidden APK; temporary network failure retains a trusted requirement. Regression cases require CI. |
| App lock + external system pickers | **Closed P1 (code, 2026-12-25 wave 5):** every visual/SAF/consent registration lives in the above-gate broker host; the only other registrations are MainActivity permission + maker audio (above the gate) and the separate FLAG_SECURE PhotoWidgetStudioActivity permission launcher. Grep shows zero registrations below the gate, and `scripts/check-picker-broker.py --self-test` in CI fails on any registration outside that exact allowlist or `cancelOwner` from `onDispose`. Drafts/receipts (Redact, collection package, batch rename/date, organize, selection transfer, album removal) survive an immediate lock in opaque owner+origin-bound in-memory session slots and their dialogs reopen below auth with the receipt; approve-loop operations are never resumed/replayed automatically. Process-death orphan callbacks and consent/Vault journals reconcile to explicit notices below auth. Physical immediate-lock/consent/process-death verification on POCO F6/HyperOS, TalkBack, FPS and androidTest execution remain unverified. Do not bypass app lock or compose private contents behind a nonsecure overlay. |
| Licensing | GitHub recognizes Apache-2.0 for Raya code. Fonts, Iconoir, platform marks and Film Lab tables retain their own notices. Direct license supplements and APK byte checks added; resolved runtime artifacts and NOTICE coverage must be reviewed. |
| UI QA | API 35 synthetic smoke expanded to 320dp portrait, 568×320 landscape, 1280dp tablet, dark and 200% font. Tools/Favorites navigation and existing header/date/collection flows. Exact-commit actual executed smoke required for numbered RC. |
| Physical behavior | Pending: Poco/HyperOS launcher, predictive-back cancellation, pinch/drag selection, scroll timing, local video export/audio, RAW/HDR, permission revocation, signed upgrade and Vault restore. |
| 100k scale | Previous dedicated API35 synthetic run 51269703912 indexed 100,000 images; software-emulator frame timing does not establish real-device UX or performance of this candidate. |

## App-lock regression contract (before RC2)

1. Enable gallery lock and immediate timeout; authenticate.
2. Open Video Maker, choose local audio through Android document picker, and return. Authenticate again. Preserve the authorized draft and audio result, or explicitly cancel with a clear explanation if the grant expired. No source preview before authentication.
3. Repeat for media selection, settings backup/restore, viewer subtitles/voice, collection package/backup, editor LUT and recipe import/export, and Vault import/export. Cancel, rotate, allow partial access, revoke a source, and kill/relaunch process while the picker is open. Never repeat external consent or destructive transfers automatically.
4. Keep UI uncomposed while locked. A general fix should register an Activity-scoped result broker above the lock gate; retain only opaque pending operation metadata/in-memory draft, bind result to an operation ID, expire stale transfers, and revalidate permission, revisions and route after authentication. Process death must reconcile OS-approved operations, not replay them.

The exact RC2 candidate passed the required CI and emulator gate. This does not close every physical-device case listed above. No Stable or zero-bug claim.

## 24 December — Settings and POCO feedback (candidate, not yet verified)

- Baseline da5638c passed CI, full synthetic visual QA (183 screenshots/185 XML), JPEG export and signed Nightly. Physical POCO F6 feedback supersedes the emulator's two-item hold/drag evidence.
- One white launcher-icon carousel; selection uses fixed Light alias intentionally, old aliases remain functional until an explicit new selection. System themed icons may override color. Settings sections ordered by task; only the duplicate Reduce motion row is removed. Appearance reset no longer resets accessibility.
- Recommendations preserve taste and existing motion preferences; retain conservative privacy/deletion, accessibility, battery and storage guidance. Album base density does not duplicate tablet adaptation; cache capacity 64/128/256 MB by constraint. No performance numbers claimed for these heuristic thresholds.
- Grid owns long-press timeout and continuous pointer, stable ancestor swipe modifier, ordinary scroll/tap preserved. Two separate marking strokes and tap toggle tested by planned synthetic harness. Physical hardware still requires feedback.
- Main media underlays actual safe status inset with restrained blur; permission UI and solid fallback remain protected.
- CI and visual benchmark run concurrently on main, Nightly waits for exact applicable visual success and publishes once; numbered RC gate unchanged. Local YAML, conditional fixture, launcher and smoke self-tests passed. Android compilation, device screenshot review, and signed release verification pending.


### Nightly policy (24 Dec, 09:42 WIB)

Bobby requested emulator execution only on explicit request. Routine Nightly uses exact-current-main CI (unit tests, lint, APK build and integrity), signed release checks, signer/version continuity and upload digest. Benchmark and screenshot QA are manual-only; numbered RC still separately requires executed visual QA for the exact commit. The current accessibility/gesture/status-bar changes have passed CI, but new emulator and POCO feedback are not verified. The prior exact visual run failed on Maven Central HTTP 429 before boot; no device result is implied.

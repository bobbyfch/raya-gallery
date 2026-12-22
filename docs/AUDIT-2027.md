# Raya Gallery — audit 23 December 2026

Baseline: main `74a69d1`, Android 11+, Compose, local-first. This is a bounded repair pass, not a claim that every runtime state has been exercised.

## Areas and acceptance

| Surface | Code audit / regression goal |
| --- | --- |
| Library, timeline, albums, You, search | Stable keys, visible scope, no unbounded thumbnail effects, deterministic grouping, selection and collection references remain non-destructive. Rapid favorite, archive, pin and hide changes become atomic DataStore transforms rather than stale snapshot writes. |
| Viewer | Video starts only with explicit opt-in or Play; off-screen pages must not start playback. Still GIF mode and revision-sensitive image cache; keep thumbnail and viewer caches distinct. |
| Editor and Tools | Stay on the existing renderer/LUT pipeline. Bound compression decode by the heap, not merely output bytes; reject incomplete copies; isolate batch failures; inspect output video tracks before publishing a muted copy; stop obsolete long-screenshot analyses. |
| Adaptive chrome | Use available window width and safe horizontal insets. Tablet rail preserves tab reordering and semantics; selection actions avoid truncated labels and do not cover the rail. |
| Privacy and updates | Vault, partial media grants, URI authorization, original media, permanent-delete confirmation, package ID, signing, and required-update flow are preserved. No cloud media or telemetry dependencies added. |
| Settings | See [current settings audit](SETTINGS-AUDIT.md). Recommended defaults emphasize battery, responsiveness, touch targets and privacy; no recommendation may silently weaken a lock. |

## Regression matrix (device execution required)

- 320×568, 360/390dp portrait, 840×390dp landscape with cutout/three-button navigation; 600dp split window and 840/1200dp tablet/Chromebook. Resize during selection/reorder, use keyboard and TalkBack, check 100%, 140%, 200% fonts; Light/Dark/AMOLED and custom accent.
- Favorite A then B rapidly, archive and restore multiple items rapidly, toggle pin/hide two albums; reopen and verify all updates persist.
- Video autoplay off/on, page away mid-play, background, rotate, enter viewer from an external granted URI. GIF still/animated modes remain separate and changed source bytes refresh the cached image.
- On low-memory API 30 and newer phones, compress transparent PNG, very large JPEG, invalid/permission-revoked file; cancel mid-encode. Check no empty or partial file appears, originals untouched. Verify mute/trim track structure with a real player, codec failure and cancellation.
- Vault PIN/biometric, partial permission, device and external storage, trashed/restored media, backup/restore, Android consent, updater signature, and original media safety follow the existing [device QA](QA.md).

## Evidence and limits

- Baseline source paths synchronized against GitHub; static icon, About, fast browsing, release publication and retention checks run locally. Added focused JVM regression tests; use remote CI for the Android build and unit/lint results.
- No emulator, Android SDK or attached physical Android device in the cloud executor. Layout-width assertions are not screenshots; device FPS, startup, battery, TalkBack, codec/HDR/RAW and OEM behavior remain unverified.
- Maintainability debt: SettingsScreen, EditorScreen, VaultScreen, ViewerScreen and MainActivity combine multiple responsibilities (roughly 1.5–2.9k lines each). Do not split mechanically; extract pure policies and test state transitions before moving lifecycle/permission-sensitive code. MediaStore fallback failures can still resemble an empty library; a future explicit error-state change must preserve fail-closed limited-permission behavior. A recorded/generated startup profile and comparative 10k/100k-item benchmark are still needed.

Reference: [Compose performance](https://developer.android.com/develop/ui/compose/performance), [adaptive apps](https://developer.android.com/develop/adaptive-apps/guides/support-different-display-sizes), [atomic DataStore updates](https://developer.android.com/topic/libraries/architecture/datastore).

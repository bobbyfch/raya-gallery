# Raya Fluid Motion — release acceptance

Scope follows the latest source, Kala identity, Android 11+, and the existing 8 MiB release guard. No network rendering, analytics, cloud media, giant animation engines, or media ownership migration. Full motion favors interruptible native spatial transitions; Reduced uses shorter state feedback, Off snaps automatic state changes. Direct manipulation continues following the user's finger.

## Device verification (not a build-only check)

Use a dedicated synthetic media library rather than personal files. Compare the same device, refresh rate and data set to Nightly `a317727`:

| Journey | Success / guardrail |
| --- | --- |
| Open Moments; pinch grid; fast scroll 10k and 100k mixed items | Preserve selected/visible anchor, no stale or blank thumbnails; measure frame timing and peak memory, not subjective 120 Hz claims. |
| Long-press, drag to select, move to edge, then scroll | Autoscroll speed independent of 60/120 Hz, no accidental deletion, back deselects. |
| Thumbnail → viewer → swipe → back; close while zoomed | Correct return target or simple fade when hidden; no zoom/pager gesture conflict. |
| Tabs and rail | Indicator follows scrub, cancel keeps current tab; order persists only on Apply; test RTL. |
| Theme/motion | Full, Reduced, Off; light/dark/AMOLED/dynamic & Sky, system Animator duration scale zero, 200% text and TalkBack. |
| Compare, edit, collage and playback | 2–4 actual static photos, synchronized zoom, resume draft, rendered preview consistent with export; playback seek/subtitle and audio focus; 4K/HDR only on capable hardware. |
| Shortcuts / widget | Open only ordinary tabs through app lock and permissions; no thumbnail or Vault exposure. No silent edit discard. |
| Gallery data | Limited permission revoked during selection/dialog, missing URI, duplicate filenames, Cancel, unmounted SD, process recreation; originals untouched unless authorized by Android. |
| About | Offline release notes and full notices; all documentation content stays in app. Only legitimate social, website and attribution destinations may open externally. |

For a lightweight local device observation, run `scripts/profile-gallery-device.sh` with the installed test build and an attached, purpose-provisioned QA device. It captures `gfxinfo`, frame stats and memory before/after the manually performed journey. It does not reset device state or mutate the library. Compare the same synthetic corpus and refresh settings. For repeatable startup/scroll distributions, use Android Macrobenchmark FrameTimingMetric with a dedicated test harness on hardware; don't report performance/thermal/battery or OEM launcher compatibility from source or emulation alone.

Sources: [Compose native gestures](https://developer.android.com/develop/ui/compose/animation/advanced), [shared transitions and navigation](https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation), [MotionScheme](https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme), [macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics).

# Raya Gallery — Next-generation engineering (30 December 2026)

**Baseline:** `361710dbc7b997ea875c385305da6fb4bebf118c`, signed stable `v1.0.4` (12,313,656 bytes; downloaded SHA-256 verified against SHA256SUMS; signing cert SHA-256 `bd23b40d82b5cf0add6284d13d9fca3d8810b18e2b67d26e3ab5a89152ff93d9`). Android 11+ (minSdk 30), targetSdk 37, compile SDK 37.2, application ID `com.limaraya.raya`. Candidate minor version 1.1.0 reflects user-facing features; **not a published release**. No signing changes and no stable tag creation.

## Product discovery & choices

The existing source already has incremental MediaStore reconciliation, smart/saved collections, burst and manual stacks, duplicates/similar/blurry cleanup, offline metadata filters, RAW preview, selection, copy/move/rename, Vault and Trash, non-destructive editor/recipes/LUTs, collage/photo strip/zine, privacy redaction, slideshow and memory-film tools, widgets, Android sharesheet/picker, wallpaper, native playback with tracks/subtitles, and palette-aware glass. The practical route is improve gaps inside existing surfaces, not add ten new menus or rewrite the storage pipeline. Kala canonical identity (`#2948B8`, current Simpul 7b66a78) and active styling remain unchanged.

Research references checked 30 Dec (primary sources; principles, not copied code/assets):

| Reference | Adopted/retained principle |
| --- | --- |
| [Apple Photos](https://support.apple.com/guide/iphone/browse-your-photo-collections-iph4f36c4148/27/ios/27) | Discoverable typed collections; distinguish saved/recently viewed from existing media dates. |
| [Google Photos](https://support.google.com/photos/answer/14169846) | Groups are reversible organization, not duplication/deletion. Raya already has stacks and local filters. |
| [Xiaomi Gallery](https://www.mi.com/global/support/faq/details/KA-507831/) | Hidden albums stay out of ordinary browse/search; metadata facets must respect privacy eligibility. |
| [Samsung Gallery](https://www.samsung.com/us/support/answer/ANS10002535/) | Group similar photos without silently deleting; preserve user control and quick actions. |
| [Aves](https://github.com/deckerst/aves) | Metadata-based search and format discovery; local filter paths without cloud dependence. |
| [Fossify](https://github.com/FossifyOrg/Gallery) | Local-only browsing, privacy, removable metadata and reversible management; no ads/tracking. |
| [Lightroom mobile](https://helpx.adobe.com/lightroom/mobile/work-with-presets/create-update-delete-presets.html) | Reuse preferences/presets in the existing export/editor context. |
| [Snapseed](https://support.google.com/snapseed/answer/6155543) | Preserve original and editable history; save separate final copies. |
| [Photomator](https://www.pixelmator.com/photomator/) | Useful repeatable batch edits and LUT workflows, no copying proprietary looks. |
| [VSCO](https://support.vsco.co/en/articles/12698501-using-recipes-history) | Reusable recipes, separate edit history; existing Raya preset tools remain. |
| [Pinterest](https://help.pinterest.com/en/article/create-a-board-section) | Organized visual collections; existing mosaic and collection flows retained, not a new social feed. |

## Candidate improvements

- Library: RAW (all recognized raw formats), screen recordings, bilingual search, one-edit typo tolerance bounded to long terms; existing exact DNG saved rules preserved. Smart metadata loading occurs only when requested, not simply on opening Search. One eligibility pass; camera/filter suggestions use only visible eligible media. Existing generation/revision-aware incremental MediaStore and storage grant handling retained.
- Creative tools: same Convert & Compress sheet accepts up to 24 photos, sequential processing, individual outcomes, cancel without overwriting originals. Editor Save a copy offers three built-in export profiles (full, share, small) and one private persistent custom profile. Existing default quality and original-preservation behavior retained. Collage and Zine already cover contact-sheet use cases and no duplicate tile was created. Wallpaper uses a source-revision-bound current preview, Home/Lock/Both, direct native setter with matching crop; no staged JPEG/redecode, explicit failure state. OEMs may adjust crop.
- Background/notifications: serial WorkManager scan slices use existing checkpoint/resume; passive scans stay silent and do not start foreground service. Explicit work may show privacy-redacted progress after a delay; quick tasks stay in-app, stale interrupted in-memory notices removed at startup. Copy/conversion has explicit outcomes and cancellation; in-memory transient grants are **not** silently replayed after process death. Retained manifest/service declarations pending full device review. Thermal moderate defers passive work; severe defers all scans; explicit review slows under moderate heat. No wake lock, permanent service or new permission.
- System/viewer: PiP hides gallery chrome and is blocked when lock/screenshot protection is active. Auto-PiP candidate cleared when overlays hide video; unsupported devices do not falsely activate. Brightness/keep-screen-on restored with viewer lifecycle; preview scrub and motion images stop when inappropriate. Reconciliation scopes lookup allocations to small snapshot windows; test includes 100,000 library entries (functional corpus, **not timing**).
- Resource controls: OS thermal listening while gallery component is composed adapts existing preview/prefetch budget; no polling. Device & about → Storage → Clear preview cache uses only Coil's memory/disk cache APIs; no recursive app-cache/file deletion, original media/edits/presets/collections kept. Disk preview cache size shown on demand; memory usage not presented as device storage. Startup cleanup rejects a symlink cache root before parsing paths. No global permissions or dependency changes.
- Privacy: cloud OS backup excludes private profile avatar/temporary copies; Android 12+ device transfer can include the committed avatar; older Android backup excludes avatar. Existing Vault exclusions retained; see PRIVACY.md.
- Engineering: performance harness now supports 100, 1k, 5k, 10k, 25k, 50k and 100k synthetic media, records cold/hot/warm evidence and percentile summaries without fabricating absent metrics. Actual device data, high-resolution RAW/HDR/4K decode corpus and measurement of before/after remain necessary. Existing stable-only tag workflow remains unchanged; main push triggers CI but cannot publish a release.

## Requirements disposition / verification boundary

| Area | Implementation state |
| --- | --- |
| Smart Library and organizing (03) | Existing retained + new typed search and bounded typo tolerance. Recent viewed/shared timestamps, metadata editing redesign, USB OTG-specific UX are not newly implemented. |
| Performance and scalability (04–05) | Source-path work, 100k functional test and benchmark tooling; actual startup/search/FPS/jank/energy figures require a device. No invented p50/p95/p99. |
| Lifecycle/notifications (06–07) | Bounded thermal-aware scan, local notices and cancellation; copy jobs deliberately not resumed after unknown write/grant state. OEM/process death testing remains. |
| Display/personalization/integration (08–10) | Preserved system bars, theme, existing intent/picker/widgets; PiP/privacy, wallpaper improvements. No new OEM workaround; actual device/gesture/rotation/partial access tests remain. |
| Viewer/editor (11–12) | Targeted performance/lifecycle and reusable export profile/batch tools; existing Media3 and editing pipeline retained. HDR, RAW, preview-vs-export and thermal tests require real media/device. |
| Storage/battery/settings/security (13–17) | Thermal budget, scoped cache control, avatar backup exclusion and root symlink protection. Device-only battery and memory measurements remain. |
| Android/accessibility (18–20) | Focused source/regression and unit tests plus Android instrumentation compilation where available; tap/gesture/TalkBack/actual screen QA requires authorized device/emulator. Do not represent visual harness self-tests as screenshots. |
| Architecture/release (19, 21–24) | Reuse existing stack, no new production dependency, no unstable workflow restoration, docs and candidate version. Final release is blocked unless quality gates and explicit publication approval are met. |

Technical references: [Android thermal signals](https://developer.android.com/reference/android/os/PowerManager), [background task options](https://developer.android.com/develop/background-work/background-tasks/data-transfer-options), [WorkManager long running](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running), [notifications](https://developer.android.com/develop/ui/compose/notifications/create-notification), [Picture-in-picture](https://developer.android.com/develop/ui/views/picture-in-picture), [Media3 playback](https://developer.android.com/media/implement/playback-app), [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager), [Coil image loaders](https://coil-kt.github.io/coil/image_loaders/), [Android Auto Backup](https://developer.android.com/identity/data/autobackup), [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview), [Baseline Profile measurement](https://developer.android.com/topic/performance/baselineprofiles/measure-baselineprofile).

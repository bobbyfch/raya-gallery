# Raya Gallery

## Unreleased — stability candidate

- 🛡️ Safer recovery after opening shared media and malformed album-cover data.
- 🔎 AI media labels keep valid evidence when another metadata read fails.
- ⚡ Library indexing does less work on the UI thread; failed retries report failure.
- 📼 Oversized video scrub previews use timestamps instead of risky decoding.
- 🧪 Release-equivalent QA detects unexpected process restarts and missing diagnostics.


## v1.3.6 — Info tidak crash, audit stabilitas penuh

- 🛡️ Opening Info can no longer crash on a damaged or crafted file: every metadata parse stage (AI source, privacy traces, provenance, software attribution) is isolated, so a bad header reads as "unknown source" instead of killing the sheet. One corrupt EXIF field no longer blanks the rest.
- 🛡️ Photo-version history is bounded and wrong-typed restored data reads as empty, so Info stays fast and safe after years of edits or a restore.
- 🛡️ Restored settings with wrong-typed values no longer crash Memories, Tools, Raya Days, or the inbox; each reads as its default.
- 🛡️ A corrupt album-cover reference can no longer crash album surfaces, resuming automatic grouping cannot crash on a WorkManager hiccup, and restored navigation never duplicates Home.
- 🛡️ Crash reports redact file URIs, mount paths, URL queries and secrets, and stay size-bounded; profile and consent-journal reads are capped.
- 🧪 First executed-interaction tests (dialog confirm/dismiss, rapid clicks) plus seeded fuzz regression for metadata parsing and process-death route restore. Interaction coverage is tracked honestly in docs/INTERACTION-COVERAGE.md, including what is still Not Tested on a real device.

## v1.3.5 — Ikon malam utuh, audit crash total

- 🌼 Night-mode launcher flower no longer crops: the dark variants now sit inside the adaptive-icon safe zone like the light ones, and the icon gate checks all 101 launcher foregrounds, not just six.
- 🛡️ Opening a photo then pressing Home no longer risks a save-state crash; viewer restore keys are stored in a serializable list.
- 🛡️ Corrupt or restored settings can no longer crash-loop the app on open: settings flows fall back to defaults, a corrupt settings file self-repairs, and the cold-start update check and background grouping can never take the app down.
- 🛡️ If no launcher icon alias is enabled after an update, Raya re-enables its default icon instead of vanishing from the launcher.
- 🛡️ Oversized backup files, SVG files and print jobs are bounded before they can exhaust memory; a failed media query no longer wipes the current session as if the library were empty.
- 🛡️ Vault re-add verifies the encrypted copy before the original may be deleted.

## v1.3.4 — Audit crash

- 🛡️ CI now audits hidden-crash classes: missing drawables and duplicate lazy-list keys fail the build.

## v1.3.3 — Panel Sumber AI

- ✨ AI sources header is now one summary panel: big count, thin progress, one-word status. No more disclaimer paragraphs and stat chips.

## v1.3.2 — Ikon utuh, update langsung, long shot aman

- 🌼 Launcher flower now sits inside the adaptive-icon safe zone, so HyperOS and other masks no longer crop it.
- 🔔 Update check runs on every cold start; the dialog appears right away when a new version exists.
- 🧵 Long screenshot stitching caps its memory and reports errors instead of crashing on huge inputs.

## v1.3.1 — Ikon lembut, kaca di mana-mana yang pantas

- 🌼 Launcher icons are now generated soft-depth raster artwork from the kalav2 flower master, not hand-drawn vectors.
- 🫧 Liquid glass spreads to the functional layer: title bar, chrome buttons, segmented and shelf tracks, search pill, secondary buttons.
- 🗄️ The profile drawer now sits above the dock; the dock steps aside while it is open.

## v1.3.0 — Bunga baru, kaca asli

- 🌼 The fat kalav2 flower with its centre hole and red logo dot replaces the old five-petal mark everywhere: launcher, splash, notification, loading and in-app motifs.
- 🫧 Real refractive liquid glass (shayann07/liquidglass) on the floating dock, replacing blur-only glass.
- 🎨 Material You dynamic color joins the six kalav2 theme colors.

## v1.2.2 — Room to breathe

- 🧸 Avatar picker circles now size to the dialog, so the five plush friends no longer crowd or clip.
- 🏷️ You shelf labels get width from their own text, so Collections reads in full.

## v1.2.1 — Plush mascots, living glass

- 🧸 Five soft plush Limaraya mascot avatars from the Kala master, in a tidier picker with a big preview stage.
- 🫧 Clearer liquid glass on the floating dock and chrome, with a spring indicator that glides between menus.
- ✨ Menu, shelf and segmented changes now move with a light spring; reduced-motion modes stay calm.
- 🎨 Rounder, bolder Kala icons across the app.

## v1.2.0 — Kala redesign

- 🌼 A calmer Kala look: floating glass navigation, left-aligned titles and pill shelves.
- 🫧 Five Limaraya mascot avatars drawn as vectors, with a steadier picker and a smaller app.
- 🎨 Six Kala theme colors and matching launcher icons; navy dark mode, AMOLED stays black.
- 👤 Your photo, name, collections and settings stay put when you install over the official build.

## v1.1.1 — Avatar refresh

- 🌼 New illustrated Limaraya avatars, matching pets and the original Raya flower.
- 👤 A clearer avatar picker; keep your chosen portrait, name and theme independent.

## v1.1.0 — A smarter gallery

- 🔎 Find RAW photos and screen recordings; search handles small typos.
- 🖼️ Convert or compress photos in batches, reuse export settings, and set Home or Lock screen wallpapers.
- 🔋 Background scans pause when your phone gets hot, with quieter progress notifications.
- 🎞️ Keep watching in picture-in-picture; brightness resets when you leave the viewer.
- 🧹 Clear preview cache without removing photos, edits, collections or presets.
- 🌼 Easier-to-read collection tabs, scrollable dialogs and more room for photo details.

Install over your existing official version to keep your settings and collections.

## v1.0.4 — Glass navigation

- 🌙 Liquid glass is back with a darker, readable night appearance.
- 🌼 Selection and high-contrast controls stay solid; scan progress improvements remain.

## v1.0.3 — Scan progress & navigation

- 🌼 Opening AI sources keeps the existing scan instead of restarting it.
- 🏷️ Progress shows the actual checked file count, including saved results.
- 🌙 Bottom navigation stays solid and follows the light or dark theme.

## v1.0.2 — Smoother browsing

- 🌼 AI and Cleanup take turns and resume their saved progress.
- ⚡ Background indexing steps aside while you browse or edit; the open review screen can scan at a gentler pace.
- 🔋 Automatic work respects low battery, power saver and low storage, with fewer progress updates.
- 🏷️ Cached AI results feed thumbnail badges directly; unchanged media libraries are reused and repeated metadata scans are reduced.

## v1.0.1 — Scanning & Cleanup

- 🌼 AI sources and Cleanup can run independently, remember progress and resume without starting from zero.
- 🧹 Faster similar-photo grouping, accurate duplicate counts, clearer incomplete and unreadable-file results.
- 🔔 Notification and background-access settings show Android's actual status. Scanning does not require notification permission.
- 📲 Local device pairing requests the Android 17 network permission when needed.

Install over your existing official version to keep your library, settings and collections.

## v1.0.0 — Raya Gallery 1.0

**Raya Gallery’s first stable release** brings your camera roll, collections and photo editor together on Android 11 and later. You can browse and edit offline without an account.

> **Upgrading from a preview?** Download the APK above and install it over your current official build. Keep Raya installed so your collections, favorites and settings stay in place.

### A day in Moments

Find a day on the timeline, then hold and drag to select a group of shots. Add them to a collection without moving files between folders. Open a favorite, try a film preset and adjust the curves. Save the edit as a copy, or bring several photos together in a collage.

### What changed for 1.0

- **On wider screens**, navigation moves to the side and search gets a dedicated field.
- **With TalkBack**, you can hear which items are selected and how long each video runs.
- **When an update arrives**, you can dismiss it and keep browsing offline.

### Fixes

- A drag selection stops if a library refresh replaces the starting photo.
- Subtitles stay with the video that opened the picker.
- The editor guards against duplicate saves and discards incomplete copies if metadata writing fails.
- Paired transfers show file counts and sizes before you accept.

### Compatibility

One APK covers ARM and x86 devices, both 32-bit and 64-bit. Video codecs, RAW decoding and HDR display depend on your device. AI labels reflect metadata and do not verify Content Credentials.

## Catatan pembaruan

- Momen, Cari, Album, Kamu dan Alat bisa diakses dari navigasi utama. Koleksi ada di Kamu.
- Pilihan tahan-geser berhenti saat foto awal berubah. TalkBack menyebut status pilihan dan durasi video.
- Subtitle mengikuti video yang membuka pemilih. Editor mencegah penyimpanan ganda.
- Pembaruan boleh ditunda. Untuk beralih dari versi uji, pasang APK resmi di atas aplikasi lama tanpa menghapusnya.

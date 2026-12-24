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

## Follow-up — 23 December, baseline aa60b3a

- Tools: all ten ToolEntry IDs still dispatch to a real workflow; Paste Tone appears only when a tone exists. Tool tiles explain their job, not a marketing promise. Privacy scan separates processed/readable/unreadable headers (128 KiB preflight, never certification of absent metadata); compression only promises smaller when input size is known, with explicit Convert fallback; organizer scan and batch/export failure paths now offer feedback and retry.
- Editor: an incomplete or failed draft read prevents writes to that session; known invalid/expired/stale payload handling remains. Subtitle preflight counts actual bytes independently of provider metadata (not a guarantee about later provider changes). Shared dropdowns keep native scrolling and show a position indicator only when there is overflow.
- Permission scope: invalidate stale viewer/editor, slideshow, collage and album-import snapshots; retire denied routes and clear only transient gallery state. Explicitly granted incoming media retains its independent grant. Physical permission/regrant, process death, and provider failure still require device testing.
- APK baseline (signed Nightly, SHA-256 ec5fef8adf2c827bf0f7eceaeeb2103a0dea7bbfb91f11add95e912657aaab3f): **8,100,084 bytes (7.725 MiB)**. ZIP measurement: DEX 6,701,480 B (82.73%, stored), res 545,582 B, resources.arsc 452,616 B, assets 119,583 B, native libraries 65,680 B; remaining entries and signing/alignment overhead 215,143 B. R8 minify + resource shrink already enabled, no broad custom keep rules. Deflating DEX experimentally saves ~3.21 MB in download size but may grow installed footprint and affect startup; retain Android's uncompressed DEX policy for minSdk 30. No features, ABIs, formats, icon aliases, preset library, or font variants removed. Compiled duplicate resources upper bound only ~85 KB, not a verified safely removable set.
- Size reporting: `scripts/apk-size-report.py APK [--baseline OLD.apk] [--json]` measures exact ZIP entries and size budget, runs on every signed build. Size reduction is only claimed after a verified same-profile signed artifact comparison; no device startup claim from ZIP sizes.

References: [APK Analyzer](https://developer.android.com/studio/debug/apk-analyzer), [R8 app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization), [Android app size](https://developer.android.com/topic/performance/reduce-apk-size).

### 23 December — thumbnail and album response follow-up

- Source finding: album/timeline projections discarded replay after 5 seconds without a subscriber; opening an album then filtered every library row again. Flat grids also allocated a Cell per photo before first render. Keep the two projections current in the ViewModel on Default, reuse the stamped album list, and represent flat cells on demand. Inaccessible/changed sources remain rejected.
- Grid and album previews now opt into the Android MediaStore thumbnail provider for bounded, non-animated ordinary local media, with cancellable limited parallelism and Coil fallback for unsupported OEM responses or thumbnails too small for the tile. Visible and prefetch requests share the same builder, key and revision. RAW, animated, original-size, external URI and full viewer/export paths are unchanged.
- Source assertions plus JVM policy tests; exact-commit CI and signed Nightly are separate gates. No claim of measured speedup, battery or scroll FPS until a physical device or Android emulator can run the existing profile script with a representative library.


### Adaptive browsing and library sync — 23 December
- Full-authorized single-volume MediaStore observer refreshes use a minimal deletion-aware inventory and query only changed rows in bounded batches, conditional on stable provider version/generation and exact changed-row validation. Partial grants, manual refresh, ambiguous providers, and volume changes use full queries. No persistent library index.
- Grouped grids retain a compact header index and create rows on demand. Returning from a viewer locates the item off Main.
- Automatic preview mode uses a lightweight initial size during movement and upgrades after settling without downgrading already loaded cells. Battery Saver limits size and prefetch; High Quality keeps full grid size. System saver/low battery defer optional work. Viewer and export unaffected.
- Badge metadata cache is revision-aware; similarity scanning pauses between interactions and saves power. Explicit tools run on demand.
- Manual baseline rule now points to the current suspend loadLibrary signature. No claim of captured ART profile or measured FPS. See [gallery performance QA](GALLERY-PERFORMANCE.md) for opt-in synthetic corpus benchmark.

### 24 Des — motion dan ukuran APK

- Baseline Nightly `b474f62`: 9.737.907 byte (9,29 MiB), SHA-256 `17ed25211a1015e5c4deec5a3f7be3321cc8eccf1189d2b8bd7c0c1c4d661645`. DEX 8.144.512 byte (83,6%, stored); dibanding Nightly `af96b3c` bertambah 28.112 byte (+0,29%). Semua dependensi langsung masih digunakan atau diperlukan oleh runtime/profile. 22 ikon sumber usang dihapus; resource shrinker sudah membuangnya dari APK. Tidak memaksa kompresi DEX karena berpotensi memperburuk startup/instalasi.
- Motion: satu kurva dan 200 ms untuk batas foto/poster/canvas, tanpa fade tertunda. Predictive back tetap opaque dan mengikuti progress linear; video surface menunggu transisi selesai. Show/hide toolbar mengubah fit rectangle foto dengan 140 ms yang sama, bukan ukuran pager; warna stage ikut transisi. Return index hanya hint yang divalidasi terhadap key, dengan lookup off-main bila proyeksi berbeda. Bila thumbnail tidak siap, HDR/RAW/zoom atau gerak lain menghalangi match, pakai fallback, bukan memaksakan morph.
- Badge lokasi thumbnail dan pemindaian GPS grid dihapus; AI yang sudah dikenali tetap dicache, migrasi cache lama mempertahankan observasi AI; lokasi asli masih tersedia di detail dan privasi.
- Acuan: [Xiaomi HyperOS 3](https://www.mi.com/global/hyperos), [Samsung Gallery](https://www.samsung.com/us/support/answer/ANS10002535/), [Google Photos](https://support.google.com/photos/answer/6220402?co=GENIE.Platform%3DAndroid), [Android predictive back](https://developer.android.com/design/ui/mobile/guides/patterns/predictive-back), [Navigation 3 shared elements](https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation), [Material motion](https://m3.material.io/styles/motion/easing-and-duration), [Apple Photos](https://support.apple.com/photos). Audit sumber bukan pengukuran FPS atau validasi gesture di perangkat.
- POCO/Xiaomi: pertahankan Android SDK 30–36, predictive back bawaan AndroidX, status/navigation insets platform dan refresh rate adaptif sistem. Jangan paksa 120 Hz, jangan gunakan API privat vendor. HyperOS 3/POCO F6 belum diuji fisik; benchmark perbandingan hanya bisa ditetapkan setelah uji perangkat.

### 24 Des — koreksi spatial back setelah screenshot POCO F6

- Baseline 57a5dc2 memperkecil seluruh viewer saat predictive back dan menonaktifkan shared image. Selain itu Scene.key adalah content key, bukan Route. Metadata route eksplisit dipakai tanpa mengganti contentKey/state decorator. Route viewer/album memakai canvas stasioner; fallback fade saat tidak ada target, bukan scale/slide halaman.
- Sumber hanya berasal dari klik MediaGrid yang valid dan sinkron. Scope Momen/Album/Koleksi/Favorit/Arsip/Pencarian/Sampah mempertahankan key gambar; sheet yang ditutup, pemutar eksternal dan kenangan tidak mengarang tile tujuan. Gesture preview dapat mempersiapkan anchor yang sudah dicek key tanpa mengonsumsi return commit; target tidak tersedia tetap fallback.
- Shared bounds hanya pada image node, bukan kartu/badge atau viewport letterbox. Fitted aspect dari metadata lalu decoder; pan, double tap dan pinch memakai batas piksel yang sama. Video poster compose bergerak sendiri, native surface tidak diikutkan; swipe tengah atas/bawah tidak mengambil gesture volume/kecerahan tepi.
- Rujukan [Navigation 3 shared elements](https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation) dan [NavEntry metadata](https://developer.android.com/reference/kotlin/androidx/navigation3/runtime/NavEntry). Screenshot Bobby menunjukkan baseline; patch masih memerlukan pengujian motion aktual pada POCO.

### 24 Des malam — targetSdk 37 (Android 17)

- Perubahan: `targetSdk` 36 → 37 (`app/build.gradle.kts`); compile tetap 37.2, minSdk tetap 30. Catatan POCO di atas yang menyebut SDK 30–36 adalah state sebelum gelombang ini; rentang aktif kini 30–37. Dokumen bertanggal lama (mis. scope QA-2027 22 Des) tidak ditulis ulang.
- Behavior changes target Android 17 yang diaudit terhadap kode ([dokumentasi resmi](https://developer.android.com/about/versions/17/behavior-changes-17)): batas memori bitmap RemoteViews widget, opt-out orientasi/resize layar besar yang dihapus, izin jaringan lokal, Certificate Transparency/ECH sebagai default TLS, background audio, `FLAG_SECURE` Vault, reflection `MessageQueue`/static-final, dan mode background activity lama.
- Bukti kode: widget foto merender satu bitmap per update dengan sisi maksimum `PHOTO_WIDGET_MAX_EDGE=384` (`photoWidgetRenderSize` membatasi semua gaya, termasuk collage yang dikomposisi ke satu bitmap), jauh di bawah cap RemoteViews; semua jalur `updateAppWidget` sudah terlindung — `publish`/`clear` membungkus `runCatching`, refresh provider dan aksi Next berjalan lewat `async()` yang juga `runCatching` — jadi tidak ada jalur crash `IllegalArgumentException` yang perlu ditambal. Tidak ada `screenOrientation`/`resizeableActivity`/opt-out large-screen di manifest. Tidak ada akses LAN/`ServerSocket`/`NsdManager`; updater hanya HTTPS ke GitHub (`api.github.com` dan unduhan rilis), jadi `ACCESS_LOCAL_NETWORK` tidak ditambahkan dan default CT/ECH target 37 tidak butuh konfigurasi tambahan. Vault sudah memakai `FLAG_SECURE`. Tidak ada reflection `MessageQueue`/static-final dan tidak ada `MODE_BACKGROUND_ACTIVITY` lama.
- Background audio: pemutar viewer jeda saat `ON_PAUSE` (kecuali PiP) dan release saat `ON_STOP`; motion photo berhenti saat `ON_STOP` dan release saat dispose; editor video, slideshow, voice story, ekstrak audio, dan pembuat video kenangan semuanya jeda saat pause/stop dan release saat dispose. Tidak ada pemutaran latar yang disengaja, jadi pengetatan background audio target 37 tidak mengubah perilaku.
- Belum teruji di perangkat: perilaku nyata di Android 17 dan POCO F6/HyperOS (widget di launcher, PiP, updater TLS, predictive back), frame time, baterai, dan startup. CI/Nightly membuktikan build, test, lint, dan APK signed; bukan bukti device-tested atau stable.

### 24 Des malam — poles kritis: semantics, hot-path kecil, CI androidTest

- Audit dokumen lama diverifikasi ke kode sekarang: item BUG-AUDIT 40 (trash/delete daftar kosong), 41 (eval album pintar di komposisi), dan 49 (opsi sisi Void >4096) ternyata sudah beres; dokumen tidak dipercaya buta.
- Aksesibilitas: 10 `Modifier.clickable` kustom tidak membawa semantics role, jadi TalkBack membaca teksnya tanpa mengumumkan aksi tombol (daftar sumber AI, inbox, kartu widget, grup picker, aksi viewer, kategori pengaturan, palet warna, foto timeline, motion photo). Semua kini `role = Role.Button`; state terpilih diekspos lewat semantics `selected` di sumber AI, inbox, dan palet warna. Regresi dijaga `scripts/check-clickable-roles.py` di CI. Verifikasi TalkBack fisik tetap belum jalan.
- Hot-path: urutan album pintar pinned-first kini di-`remember` per perubahan daftar (sebelumnya sort ulang tiap rekomposisi grid Koleksi), dan grid widget memakai `itemsIndexed` menggantikan `records.indexOf(record)` per item. Tanpa klaim FPS; pengukuran perangkat tetap pending.
- CI: CI #158 gagal cepat (42 detik) pada gelombang androidTest; task diganti `assembleDebugAndroidTest` yang sekaligus membuktikan packaging test APK, dan penyebab persisnya dibaca dari log run berikutnya bila masih merah. Rule Compose test memakai paket v2 (v1 deprecated di BOM sekarang).
- Belum diperbaiki gelombang ini: duplikat Vault (item 46, butuh pemetaan sumber + migrasi metadata), snapshot viewer sesudah trash dari layar lain (44), posisi sesudah process death (45), lockout PIN jam dinding (48), dan P1 app-lock + picker eksternal RC2. Semuanya butuh desain/uji perangkat, bukan tambalan semalam.

### 24 Des malam — duplikat Vault (46) + lockout PIN (48)

- Vault: metadata terenkripsi kini menyimpan kunci URI sumber (`src`, hanya di metadata terenkripsi). `add()` mengembalikan salinan yang sudah ada tanpa membuat duplikat; salinan album melewati yang sudah di vault dan melaporkan jumlah `skipped`; picker menandai item "Di Vault" dan tidak bisa dipilih lagi. Item lama/impor tanpa `src` tetap terbaca (migrasi aditif, versi metadata tetap 1).
- PIN: jeda lockout memakai jam monotonik + boot count (`PinLockoutLogic`), jadi mengubah jam dinding tidak memotong jeda dalam boot yang sama; sesudah reboot sisa dicap durasi awal. Unit test `PinLockoutLogicTest` menutup ubah-jam, reboot, dan state lama.
- Belum teruji di perangkat: picker Vault dan gerbang PIN fisik di POCO F6.

### 24 Des malam — snapshot viewer (44) + posisi process death (45)

- Viewer: snapshot di-reconcile ke library hidup (`ViewerReconcile`): urutan dipertahankan, item yang di-trash dari layar lain atau hilang keluar dari pager, viewer dari Sampah tetap menampilkan sampahnya, item eksternal tidak disentuh. Pager re-anchor ke item yang sama sesudah daftar menyusut.
- Process death: back stack + jendela kunci snapshot viewer (±250) + kunci posisi disimpan di saved state (bukan disk); route transient (Editor/Slideshow/Collage/Vault) dibuang saat restore, vault terkunci lagi. Restore viewer jalan sesudah gerbang kunci dan library selesai dimuat; item yang sudah hilang membuat route Viewer ditutup rapi. Slideshow/kolase belum dipulihkan posisinya.
- Unit test `ViewerReconcileTest` + `RouteRestoreTest`. Belum teruji di perangkat: process death nyata dan gesture pager sesudah daftar menyusut di POCO F6.

### 24 Des malam — app-lock picker broker (P1 RC2, sebagian) + layout adaptif

- Broker di atas gerbang kunci (`RayaDocumentPickerHost`) diperluas ke picker visual (gambar/video) dan audio: owner compress-photo, compress-video, extract-audio, viewer-subtitle, voice-story kini consume lewat broker dengan ikatan owner/origin/otorisasi dan kedaluwarsa hasil 120 detik. Editor LUT/recipe, Vault impor/ekspor, Redact multi-pick, dan dialog consent IntentSender masih launcher di bawah gerbang (retry eksplisit, tidak pernah diulang otomatis). Regresi immediate-lock di perangkat tetap belum teruji.
- Layout (sumber: Android window size classes + M3 canonical layouts/navigation rail/search app bar; observasi Google Photos/Samsung floating pill sengaja tidak disalin karena Raya butuh 4 tab berlabel + morph seleksi): kolom grid dari target tile (pref 2-6 → 192/128/96/80/64dp), bukan tangga breakpoint; tile pref-3 kini 105-138dp dari 320-1600dp tanpa tebing -40% di 600/840dp, kolom monoton (unit test geometri). Rail navigasi mulai medium 600dp (tinggi jendela >=480dp, dari maxHeight bukan tinggi layar). Search pill 48dp radius 24dp di header Momen >=600dp (font besar kembali ke ikon), field pencarian radius 24dp cap 720dp. Album list-detail di konten >=840dp: pane daftar 36% dicap 300-380dp, detail >=440dp (unit test), route AlbumDetail lama tetap untuk <840dp.
- CI: #167 hijau (9m7s). #168/#169/#170 gagal compile (deklarasi ganda `libraryLoading`, `when` tak exhaustif, receiver `maxWidth`) dan diperbaiki berurutan; #171 hijau 5m23s di `b0921bf`.
- Belum teruji di perangkat: rail medium, search pill, list-detail, dan picker+immediate-lock di POCO F6/tablet; TalkBack fisik, FPS/baterai/startup, eksekusi androidTest.
- Gelombang Collection (P1 app-lock+picker, sebagian): broker kini punya slot draft opaque in-memory terikat owner+token; dialog cadangan/paket koleksi tidak lagi cancel-on-dispose (cancel hanya dismiss eksplisit), payload ekspor disimpan di slot saat launch dan diambil saat hasil kembali dengan validasi stillCurrent/canProcess yang sama, draft hilang/stale memberi status eksplisit tanpa menulis file kosong diam-diam. Kedaluwarsa hasil picker/SAF dan audio Maker 120→300 detik. P1 keseluruhan belum beres: consent IntentSender, reopen otomatis dialog paket sesudah unlock (kini masuk ulang manual dalam jendela 300 detik), dan uji immediate-lock di perangkat masih terbuka.

# Interaction coverage matrix

Status jujur per 2 Jan 2027 (audit stabilitas v1.3.6). Basis inventaris:
320 file Kotlin main, ±898 call-site `onClick`, 72 definisi
dialog/sheet/menu/picker, 14 route, 5 tab Home. Angka call-site bukan
elemen runtime (loop melipatgandakan elemen nyata).

Kolom status:

- **Pass (logic)** — perilaku logika diuji unit JVM, wiring UI belum dieksekusi test.
- **Pass (interaction)** — elemen benar-benar diklik/dijalankan test (Robolectric JVM).
- **Not Tested** — belum ada eksekusi test; hanya audit statis / vonis device Bobby.
- Tidak ada baris **Fail** terbuka saat dokumen ini ditulis; crash yang
  ditemukan audit sudah diperbaiki + regression test (lihat CHANGELOG v1.3.6).

| Area | Elemen interaktif | Entry point | Expected | Normal | Edge | Test | Status |
|---|---|---|---|---|---|---|---|
| Root/navigasi | 14 route, back, pop-to, restore process-death | MainActivity, GalleryNavigation | Home root sekali, transient dibuang, Viewer teratas | RouteRestoreTest | seeded random 2.000 stack korup | `RouteRestoreTest` | Pass (logic) |
| Welcome/izin/app-lock | izin media penuh/terbatas/tolak, PIN/biometrik | first launch, Settings | tanpa izin tidak crash, lockout PIN | WelcomeGate/MediaAccess/PinLockout tests | prefs tipe salah (verifyPin guarded) | data tests | Pass (logic); dialog izin sistem Not Tested |
| Dock/tab/drawer/rail | 5 tab, drawer 7 tujuan, swipe tab, selection bar 19 aksi | Home | tab morph ke seleksi, maks 4 aksi primer + overflow | ChromeLogic/GestureLogic tests | rapid tap tab | ui/components tests | Pass (logic); klik nyata Not Tested |
| Grid media | tap, long-press, drag-select, pinch kolom, fast-scroll | Momen/Album/Search | buka viewer, seleksi, kolom berubah | GridHold/FluidGesture tests | library kosong/besar | ui/components tests | Pass (logic); gesture sentuh Not Tested |
| Timeline/Momen | filter, sort/group, jump-to-date, stack | tab Momen | grup tanggal benar | TimelineGrouping/MomentDateIndex | tanggal ekstrem | data tests | Pass (logic) |
| Search | query, filter chip, riwayat, simpan album pintar | tab Cari | hasil + riwayat | SearchQueryTest (19) | query kosong/aneh | data tests | Pass (logic); text input Not Tested |
| Albums | buat/semat/sembunyi/sort/sampul/hapus, cover choice | tab Album | sampul pilihan hanya anggota valid | AlbumCoverTest + regresi length-prefix negatif | refKey korup `-5:x` | data tests | Pass (logic) |
| Collections/Kamu | rak, buat/gabung/hapus, batch tag, backup terenkripsi, pairing | tab Kamu | koleksi referensi, backup utuh | Collection* tests | backup rusak/tamper | data tests | Pass (logic); pairing 2 HP Not Tested |
| Tools | kompres, redact, long-screenshot, batch rename/tone, reorganize | tab Alat | hasil berkas benar, gagal jujur | Batch*/LongScreenshot tests | input raksasa (cap memori) | data tests | Pass (logic); crash Tools v1.3.3 root belum terbukti, butuh stack trace device |
| Viewer | pager, pinch, double-tap, video seek/PiP, overflow | grid, VIEW intent | chrome toggle, video jalan | GestureLogic/ViewerReconcile | file hilang/0 byte | feature tests | Pass (logic); gesture/PiP device Not Tested |
| **Info sheet** | Info (5 entry), menu file, rename/pindah/arsip/sampah, story edit, related, versions, voice story, widget/wallpaper | viewer | metadata tampil, gagal baca = "tidak terbaca", bukan crash | MediaInfoUiTest | header adversarial, EXIF Infinity/NaN, prefs versi foto tipe salah, history raksasa | `InfoCrashRegressionTest` (fuzz seeded + korpus) | Pass (logic); render sheet penuh Not Tested |
| Editor | 5 tab, slider, kurva, crop, undo/redo, LUT, export | viewer, quick destination | save copy, sumber utuh | 82 feature tests | crop tepi tipis (regresi lama) | feature tests | Pass (logic); drag sentuh Not Tested |
| Memories/Slideshow/Collage | periode, sembunyi grup, slideshow, kolase, maker | drawer, seleksi | grup benar, slideshow jalan | 35 feature tests; prefs tipe salah kini safe* | hidden_groups tipe salah | feature/data tests | Pass (logic) |
| Cleanup | 4 tab, indeks pause/resume, threshold | drawer/tools | duplikat/buram terdeteksi | CleanupTrashBatch/SmartInsights | indeks di tengah jalan | data tests | Pass (logic) |
| Vault | PIN/biometrik, tambah/keluar, ekspor/impor `.rayavault` | drawer | terkunci sesudah restore, PIN salah lockout | Vault*/PinLockout tests | prefs PIN tipe salah | data tests | Pass (logic); biometrik device Not Tested |
| Settings | tema/ikon/font/bahasa/privasi/updater/about/crash report | drawer | tersimpan, ikon tidak membunuh proses | Appearance/Updater tests; CrashReportTest redaksi | restore tipe salah | data tests | Pass (logic); ganti ikon launcher device = vonis Bobby |
| Share/consent/picker | share aman vs asli, trash/delete consent, document/photo picker | seleksi, viewer | consent terima/tolak/batal aman | ConsentFlow/PickerQueue tests | picker batal | ui tests | Pass (logic); IntentSender sistem Not Tested |
| Widget/shortcut/notifikasi | widget foto, quick widget, notifikasi Stop/Lanjutkan | launcher, notifikasi | buka tujuan benar, resume tidak crash | PhotoWidgetRules/QuickDestination; resume WorkManager kini guarded | WorkManager init gagal | data tests | Pass (logic); launcher nyata Not Tested |
| Dialog/sheet generik | confirm/dismiss, rapid click | semua layar | wiring benar, tutup sekali | InteractionSmokeTest (Robolectric performClick) | 20 klik cepat | ui test | **Pass (interaction)** |
| Deep link/intent masuk | VIEW/SEND/SEND_MULTIPLE, OPEN_TAB | app lain, widget | buka viewer/editor tanpa akses luas | IncomingMediaPolicyTest | URI tanpa izin | data tests | Pass (logic); intent nyata Not Tested |
| Release runtime smoke | install + launch APK release (R8) | CI/release | proses hidup, tanpa FATAL | — | — | gallery-benchmark (manual, emulator) | **Not Tested** per rilis; CI hanya assemble + unit + lint + Roborazzi |
| Device fisik (POCO F6) | semua journey kritis | tangan Bobby | rasa, frame, glass, ikon | — | — | — | **Not Tested** oleh agent; vonis Bobby |

## Aturan memelihara matriks ini

1. Elemen interaktif baru wajib masuk baris area-nya di gelombang yang sama.
2. Status hanya naik bila test benar-benar dijalankan; build hijau bukan bukti interaksi.
3. Crash yang pernah terjadi tetap punya regression test dan disebut di baris areanya.
4. Baris Not Tested tidak boleh dihapus untuk terlihat hijau; ia turun hanya oleh bukti.


## Stability candidate — 3 Jan 2027 (baseline 4e99e6e)

| Boundary | New regression checks | Evidence |
|---|---|---|
| Album cover | Int.MAX_VALUE length prefix in legacy key and folder owner | JVM isolated production method: baseline throws, candidate passes; Android/JUnit pending |
| Viewer restoration | empty window, external grant, missing key, 501-item window | Isolated Kotlin boundary assertions pass; process-death device journey Not Tested |
| Info / AI | failed parse distinct from negative; positive evidence retained on same revision | Isolated merge assertions pass; parser regression JUnit pending |
| Incoming copy | refuse oversized chunk before writing; cancellation before publishing | Isolated Kotlin arithmetic assertions pass; MediaStore device Not Tested |
| Consent journal | invalid counts rejected; bound write to reader cap | Unit regression added; Not Tested |
| Scrub preview | reject oversized/unknown coded dimensions; clamp timestamp | Isolated Kotlin helper assertions pass; player device Not Tested |
| AI / cleanup | move cache snapshots off UI thread; explicit retry failures | Unit regression added; WorkManager runtime and performance Not Tested |
| ADB visual/editor harness | main PID continuity; repeated Info; fail on absent crash/event logs | Host self-tests pass; actual screen/device Not Tested |

Do not treat a successful host test or compile as production validation. Run the
manual release-equivalent benchmark/visual workflow on the exact candidate,
then capture actual device evidence for POCO/HyperOS, permission and process
death, high-resolution media, power and thermal behavior. Stable publish stays
separate from CI. No new feature or UI redesign is introduced by this candidate.

### Picker window ownership — 3 Jan 2027

| Boundary | Regression check | Evidence |
|---|---|---|
| Collage / Long screenshot / shared picker | Loading -> ready -> loading must retain one Android window; actual two-photo apply and dismissal | Source guard red/green; Compose LocalView identity test added, runtime pending. QA #37 ANR during picker journey; #38 renderer disconnected, not passed. |
- QA #39: picker apply/dismiss and Settings verified twice on 100 synthetic
  images; no crash/ANR in five suites. Collage segmented label contrast,
  drawer accessibility navigation and dark scroll reversal still under
  refinement; no device/OEM claim.

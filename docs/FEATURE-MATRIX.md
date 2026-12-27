# Raya Gallery feature map

## Current product audit · 23 Dec 2026

**Raya stays a local gallery: viewer, editor, presets, grids, and organization.** No automatic media upload, account requirement, or bundled AI model. The GitHub update check uses the network. Default navigation is **Moments → Search → Albums → You → Tools**. You is one library surface with All / Albums / Collections / Smart / AI underline shelves; the avatar opens a profile drawer with Favorites, Vault, Archive, Trash, Memories, Backup, and Settings.

| Priority | Gap | Acceptance |
| --- | --- | --- |
| 1 | Physical-device performance and gesture evidence. The synthetic emulator benchmark indexed 100,000 media; hardware frame timing and gestures still need device validation. | Measure cold open, fast fling, hold + sweep, fold/rotation and return from the viewer on one low/mid-tier device plus a tablet. Use generated fixtures and report frame timings and peak memory. |
| 2 | Portable organization. Vault export/restore and portable collection backup/package now exist; cross-device relink, partial access, and bad-file recovery need device validation. | Export/preview/restore collection structure locally. Show missing media and do not duplicate or erase photos on import. |
| 3 | Recoverable batch operations. Transfers report completed/skipped/failed, with local receipts and retry for eligible failures. Physical move undo crosses Android approval and is not guaranteed. | A receipt with source and target plus retry failed only. An undo must ask through the same Android permission flow and never overwrite a file. |
| Later | Verify Content Credentials without bloating the gallery. | Compare a maintained verifier against the 25 MB release cap (measured Nightly 18.3 MB), source coverage and physical-device latency. Keep labels visibly unverified until a signature and file binding have actually been checked. |

**Not next:** social downloaders, cloud library, auto-upload verification, or more filter count for its own sake.

## Review 27 Des 2026 — Material Expressive + anatomi X

Keputusan Bobby: techstack terbaru, Material terbaru penuh, UI/UX
diadaptasi dari Twitter/X, bottom bar **tidak melayang**, glass memakai
library terupdate terbaik yang tetap enteng, dan seluruh fitur ditinjau
untuk ide merge.

**Stack (sudah terbaru sebelum gelombang ini, diverifikasi):** Kotlin
2.5.0, Compose BOM 2026.12.00 (material3 1.5.0 stabil 18 Nov 2026,
Expressive penuh), Navigation 3 1.2.2, Coil 3.7.0, Media3 1.11.2,
target/compile SDK 37. Yang belum dipakai kemarin adalah Expressive-nya
sendiri: tema masih `MaterialTheme` standar dan dock masih kapsul
melayang ala Apple/Telegram.

**Gelombang 1 (mendarat):** `MaterialExpressiveTheme` +
`MotionScheme.expressive()` saat gerak Penuh (standard saat
Ringan/Mati/reduce-motion), bar bawah rata tepi full-width 60dp
(68dp target besar) dengan garis rambut, ikon terisi + label semibold
+ titik aksen untuk tab aktif (tanpa pill bergeser), glass Haze 2.3.0
(core + glass saja, tanpa artifact material3; warna dari MaterialTheme)
mode Performance hanya di strip bar di atas konten tab utama, retention
ClearWhenUnavailable agar piksel foto tidak tertahan saat pindah
rute/kunci, kontras tinggi opak tanpa glass. Scrub tahan-geser,
morph seleksi, dot Alat sibuk, urutan tab kustom, dan label tab tetap.
Rute tanpa sumber glass terdaftar memakai tint permukaan yang sama,
geometri identik. Tambahan AAR Haze ±1,28 MB sebelum R8; dampak APK
final dibaca dari Nightly, bukan ditebak.

**Peta merge gelombang 2 (dikerjakan 27 Des 2026):**

| Tumpang tindih sebelumnya | Merge yang mendarat | Alasan X |
|---|---|---|
| Album perangkat, Koleksi manual, Album pintar, Sumber AI (dua tab) | Satu permukaan Koleksi dengan tab garis bawah: Semua / Album / Koleksi / Pintar / AI | Tab underline For You/Following; satu daftar, filter yang berpindah |
| Cari bersembunyi di Momen | Tab bawah kelima: Momen, Cari, Album, Kamu, Alat | Lima ikon X; cari adalah pekerjaan utama galeri |
| Avatar + Brankas/Arsip/Sampah/Cadangan/Pengaturan tersebar | Avatar kiri atas membuka drawer: profil, Brankas, Arsip, Sampah, Cadangan, Pengaturan | Drawer profil X; tab Kamu fokus koleksi |
| Alat: Rapikan + Bersih-bersih + SmartReorganize | Satu grup Rapikan: Rapikan file + Rapikan album (SmartReorganize di dalamnya) | Tiga pintu untuk satu pekerjaan bersih-bersih |
| Alat: Buat + Kenangan maker + Story hub | Grup Buat jadi Studio dan memuat Kenangan di samping Kolase/Cerita | Kolase/story/zine adalah satu keluarga karya |
| Alat: Privasi + Brankas + Bagikan aman | Grup Privasi memuat Cek privasi, Sensor foto, dan Brankas; drawer juga membuka Brankas | Privasi adalah identitas, bukan alat sesekali |
| Chip cari + aturan album pintar | Simpan pencarian jadi album pintar dari layar Cari | Mesin query-nya sudah satu; UI-nya yang digabung |
| Favorit + Koleksi manual | Favorit sebagai koleksi bawaan tersemat | Bookmark X = simpanan, bukan tab sendiri |

**Ide X lain yang layak:** ketuk dua kali tab aktif untuk kembali ke
atas/refresh MediaStore, tarik-untuk-refresh di Momen (observer tetap
jalan; tarikan hanya pemicu manual), FAB menu Expressive `+` (album /
kolase / story) hanya di Album dan Kamu, tab garis bawah untuk filter
Momen (Semua/Foto/Video/Favorit) menggantikan chip. **Ditolak:** bar
melayang liquid-glass X versi terbaru (kata Bobby: tidak melayang),
feed sosial, Grok/chat AI, badge notifikasi sosial, iklan/premium.

## Tesis Raya (kenapa bisa menang)

Gallery lain terbelah tiga kubu, masing-masing mengorbankan sesuatu:

| Kubu | Contoh | Menang di | Kalah di |
|---|---|---|---|
| Cloud/AI | Google Photos, Immich, Ente | Search semantik, wajah, backup, memories | Akun/server, privasi, ukuran, ketergantungan jaringan |
| Lokal lengkap | ReFra, Aves | Vault, editor, metadata dalam, kategori AI lokal | ReFra ±110 MB; Aves UI utilitarian, tanpa vault |
| Lokal ringan | Fossify, Iris, Gallery by Google | Kecil, offline, sederhana | Fitur & motion seadanya, editor minim, search nama file |

**Jalan tengah Raya:** rasa Google Photos (motion, gesture, search yang pintar),
privasi Fossify (pemrosesan lokal, tanpa akun), kelengkapan ReFra/Aves
(editor, vault, metadata), dengan cap APK universal 25 MB (APK Nightly terukur 18,3 MB (dex, native lib, lisensi runtime ±0,95 MB); batas 25 MB), dengan
identitas visual Raya (bunga lima kelopak dan aksen biru). Bar navigasi memakai permukaan berlapis ringan tanpa sampling foto.
AI dan sync adalah **paket opsional terpisah**, bukan beban APK inti.

Prinsip penapis setiap fitur:
1. Sering dipakai harian? Masuk inti.
2. Bisa lokal tanpa jaringan? Masuk inti. Butuh jaringan/server? Paket opsional.
3. Menambah >1 MB? Harus membuktikan nilainya, atau jadi paket opsional.
4. Duplikat fungsi app lain di HP? Cukup intent/share, jangan bangun ulang.

## Riset pembanding (dicek 19 Des 2026)

Adaptasi orisinal saja — tidak menyalin kode/aset siapa pun.

| App | Versi dicek | Kuat di | Adopsi / tolak untuk Raya |
|---|---|---|---|
| Aves | 1.15.14 (5–11 Des 2026) | Metadata/C2PA dalam, navigasi koleksi/tag | Adopsi: kedalaman metadata & detail berkelompok. Tolak: UI utilitarian padat |
| Fossify Gallery | 1.14.3 (21 Nov 2026, commit 15 Des) | Editor bawaan, privasi nol internet, UI sederhana | Adopsi: tesis privasi + kesederhanaan. Tolak: motion seadanya |
| Ente Photos | 1.3.71 (7 Des 2026) | E2E/cloud, timeline bersih | Adopsi: rasa timeline bersih. Tolak: cloud/akun |
| Immich | v3.4.2 (18 Nov 2026) | Self-host, detail/search rapi | Adopsi: pola detail & search. Tolak: server wajib |
| Iris Gallery | 0.9.9 (17–23 Nov 2026) | Compose offline, editor+EXIF+vault, 8,2 MB | Adopsi: bukti Compose offline ringkas bisa lengkap. Target ukuran Raya tetap di bawahnya |
| ReFra | 5.2.2 (4 Okt 2026) | Compose modern, kategori AI/panorama | Adopsi: keberanian kategori. Catatan: paling lama tidak update di antara kandidat; tolak ukuran ±110 MB |

Pola platform yang diadopsi: Google Photos (selection mode
menggantikan chrome bawah, detail sheet geser naik, motion
shared-element) dan navigasi berlabel dengan indikator aktif yang bergeser. Garis besar Raya: 4 menu jelas, selection
morph satu bar, detail berkelompok, editor non-destruktif, motion
spring halus. Ditolak tetap: cloud/server dan akun; jaringan hanya dipakai updater GitHub dan daftar hari besar Indonesia opsional Raya Day (tahun + kode negara saja, bisa dimatikan, cache perangkat, fallback bawaan).

## Arsip keputusan pengembangan 0.4.0

Catatan: bar blur pada gelombang lama di bawah sudah diganti bar solid pada Nightly 20 Des 2026.

Keputusan 19 Des 2026: basis versi naik ke **0.4.0 / versionCode
400** mulai gelombang 1; rencana lama "v0.4 Pintar (AI opsional)"
geser ke sesudah milestone ini. Nightly tetap rolling prerelease;
v0.4.0 hanya ditag sesudah tes perangkat.

- **Gelombang 1 — navigasi, bar, motion, font, glitch back**
  (dikerjakan 19 Des 2026): menu jadi Timeline/Album/Tools/Cari,
  Album murni album, non-album pindah hub Tools berkelompok
  (Kelola/Bersih-bersih/Privasi/Buat & lihat), Favorit & Arsip jadi
  halaman penuh. Bottom bar ramping ±62dp (dari ±84dp),
  navigasi solid mengikuti tema,
  pill indikator spring, selection morph satu wadah di semua
  permukaan seleksi, motion tekan/chip/kartu/pengaturan menghormati
  reduce-motion. Font Raya: Manrope display, DM Sans
  body/UI, Fraunces italic aksen kecil — OFL 1.1, subset latin
  ±350 KB total, lisensi di `docs/licenses/` + aset app. Glitch back
  viewer diperbaiki di akar (target kembali sesudah swipe, poster
  video menggantikan surface, zoom tidak ikut morph, transisi rute
  fade untuk viewer, system bar kembali di awal transisi keluar).
- **Gelombang 2 — selesai 19 Des 2026** (Nightly 9340506): settings
  split kategori→submenu + preview panel minimize 1:1, dwibahasa
  EN/ID (English default, ikut sistem opsional), About + cek update
  via browser, badge AI pill nama sumber (OpenAI/ChatGPT/DALL-E/Sora,
  Gemini/Imagen/Google AI, Midjourney, Firefly, Stable
  Diffusion/ComfyUI, xAI/Grok, Meta AI, generik "AI") + badge GPS
  kecil (badge lokasi thumbnail kini dihapus; lokasi tetap di detail/privasi dan pill thumbnail AI kini generik), detail foto berkelompok + aksi cepat. Editor foto ikut
  mendarat di gelombang ini (crop/rotate/flip/straighten, 11
  adjustment, 12 filter plesetan Fujiyama/Leika/Kodok/Senja/Hujan/
  Arsip, simpan salinan Pictures/Raya, provenance AI jujur).
- **Gelombang 3 — selesai 19 Des 2026** (Nightly 0de32e2): preload
  tetangga viewer, cap decode viewer 2560px (zoom tetap crisp,
  memori aman), audit regresi + docs. Optimasi grid/cache/refresh
  inkremental dari gelombang sebelumnya dipertahankan.

## Seluruh fitur gallery lain, per kategori

Status: ✅ sudah ada v0.1.0 · 🟢 ambil (inti) · 🟡 paket opsional/nanti ·
🔴 tolak sadar (bloat/bertentangan tesis)

### 1. Browse & timeline
- ✅ Timeline grup tanggal (Hari ini/Kemarin/tanggal)
- 🟢 Grup bulan/tahun saat pinch-out terjauh (zoom timeline ala Google Photos)
- 🟢 Fast-scroll scrubber tanggal di tepi kanan + label bulan melayang
- 🟢 Layout mosaic/justified selain grid seragam (ReFra)
- 🟢 Pinch ubah kolom teranimasi (sudah ada, motion diperbaiki v0.2)
- 🟢 Filter cepat: Semua / Foto / Video / Favorit / Screenshot
- 🟢 Sortir: tanggal diambil, tanggal ditambah, nama, ukuran
- 🟢 Sembunyikan album dari timeline (ignore albums — ReFra/Fossify)
- 🟢 Album pintar bawaan: Kamera, Screenshot, Unduhan, WhatsApp, Video, GIF, RAW
- 🟢 Grup RAW+JPG sepasang jadi satu item, burst & salinan edit dilipat (ReFra)
- 🟡 Memories "Hari ini tahun lalu" lokal (Google/Immich/Ente) — tanpa cloud bisa
- 🟡 Widget memories & album di home screen
- 🔴 Stories/highlight otomatis ala media sosial

### 2. Viewer (layar paling penting)
- ✅ Swipe antar media, pinch zoom, double-tap, tap chrome, video + seek
- 🟢 Shared-element transition grid→viewer, predictive back
- 🟢 Swipe-down tutup viewer (foto mengecil, background memudar)
- 🟢 Swipe-up / panel info: EXIF lengkap, peta mini koordinat, album asal
- 🟢 Filmstrip thumbnail di bawah viewer
- 🟢 Zoom pan dengan fling, double-tap zoom ke titik sentuh
- 🟢 Motion photo / live photo diputar saat ditekan (Aves/Immich)
- 🟢 Panorama 360° & video 360° (ReFra/Aves)
- 🟢 GIF animasi diputar inline
- 🟢 HDR gain-map ditampilkan benar di layar HDR
- 🟢 Set wallpaper, print, buka dengan app lain (intent VIEW/EDIT)
- 🟢 Slideshow dengan transisi + musik lokal
- 🟡 OCR: salin teks dari foto, deteksi QR (ML Kit on-device, paket opsional)
- 🟡 Cast ke TV (butuh jaringan — paket opsional, bukan izin inti)
- 🔴 Komentar/like sosial

### 3. Gesture & seleksi
- 🟢 Long-press multi-select + drag-select menyapu grid
- 🟢 Batch: share, hapus, favorit, pindah/salin album, rename massal
- 🟢 Haptic halus: long-press, seleksi, mentok zoom, trash
- 🟢 Gesture video: atas/bawah volume & brightness, double-tap seek ±langkah setting, scrub slider, PiP saat keluar (geser horizontal seek sengaja tidak: berebut swipe antar-media)
- 🟢 Pull-down di album untuk kembali, edge swipe predictive back di semua layar

### 4. Organisasi
- ✅ Albums/folder, favorit, trash sistem, search nama file
- 🟢 Buat/rename/hapus album, pin album, cover album pilihan, sembunyikan album
- 🟢 Pindah & salin antar album/folder, buat folder baru dari picker
- 🟢 Tags & rating bintang, caption/catatan per foto (Aves/F-Stop)
- 🟢 Smart album dari query tersimpan (mis. "video >50 MB", "screenshot minggu ini")
- 🟢 Arsip (sembunyi dari timeline, bukan hapus — Google Photos)
- 🟢 Trash viewer: lihat, restore, hapus permanen, sisa hari
- 🟢 Rename file, edit tanggal/waktu, edit lokasi (Aves)
- 🟡 Koleksi album (album di dalam grup — ReFra collections)
- 🟡 Peta foto: cluster koordinat; tile peta butuh jaringan → versi inti
  daftar tempat per koordinat, peta penuh paket opsional

### 5. Search
- ✅ Nama file
- 🟢 Fuzzy search + riwayat pencarian (ReFra)
- 🟢 Bahasa alami lokal tanpa AI: "video minggu lalu", "lebih besar 50mb",
  "screenshot kemarin" — parser query, bukan model (pola Focus Go/Aves)
- 🟢 Filter gabungan: tipe, album, tanggal, ukuran, kamera, resolusi, ada lokasi
- 🟡 Search isi foto semantik (CLIP/SigLIP on-device — ReFra/Ente):
  model ratusan MB → unduhan opsional terpisah, tidak di APK
- 🟡 Grup wajah/orang (ReFra/Ente on-device): paket opsional yang sama
- 🟡 Kategori otomatis (alam, dokumen, selfie, makanan): paket opsional
- 🔴 Search cloud/akun

### 6. Editor foto
- 🟢 Crop bebas + rasio, rotate, flip, straighten/perspektif
- 🟢 Adjust: exposure, kontras, highlight/shadow, saturasi, warmth, tint, sharpness, vignette
- 🟢 Filter preset secukupnya (kurasi Raya, bukan 100 filter sampah)
- 🟢 Markup: coret, teks, stiker bunga, mosaic/blur area, blur wajah sekali tap
- 🟢 Resize & kompres, konversi format (JPG/PNG/WebP/HEIC→JPG)
- 🟢 Simpan sebagai salinan / timpa, riwayat undo selama sesi
- 🟢 Kolase grid sederhana
- 🟡 Object eraser / magic editor generatif — berat & cloud; tolak di inti,
  pertimbangkan model lokal kecil bila matang
- 🔴 Filter wajah/beauty ala kamera sosial

### 7. Editor video
- 🟢 Trim, potong tengah, speed, rotate, ekstrak frame jadi foto
- 🟢 GIF maker dari klip
- 🟢 Kompres video sebelum share (preset ukuran)
- 🟡 Grade/filter video, teks overlay — setelah trim terbukti enak

### 8. Privasi & keamanan
- ✅ Nol izin internet, tanpa akun, tanpa tracker
- 🟢 Vault terenkripsi AES-256 + biometrik/PIN, import/export vault portable (ReFra)
- 🟢 Kunci app biometrik, blokir screenshot di vault, auto-lock
- 🟢 Share aman: strip EXIF/lokasi + resize dalam satu tap sebelum kirim
- 🟢 Hapus metadata permanen dari file (Aves/Fossify)
- 🟢 Album tersembunyi terpisah dari vault (ringan, tanpa enkripsi)
- 🔴 Akun, login, sinkronisasi wajib

### 9. Kebersihan & storage (pembeda yang jarang dimiliki gallery lokal)
- 🟢 Deteksi duplikat persis + mirip (Iris punya; hash lokal tanpa AI berat)
- 🟢 Foto blur/gelap/screenshot lama: antrean tinjau "bersihkan" sekali swipe
- 🟢 File terbesar, video terpanjang — peta pemakaian storage per album
- 🟢 Burst berlebih: pilih terbaik, sisanya ke trash

### 10. Metadata & format
- ✅ Info EXIF dasar
- 🟢 EXIF/XMP/IPTC lengkap ala Aves: kamera, lensa, ISO, aperture, shutter, focal
- 🟢 C2PA content credentials: tampilkan & validasi (Aves 1.15.9+) — masa depan
- 🟢 Format luas: HEIC, AVIF, WebP animasi, GIF, DNG/RAW preview, TIFF, SVG
- 🟢 Video: MKV/AVI lama sebatas decoder platform + Media3

### 11. Sistem & integrasi
- 🟢 Intent: jadi penampil & editor default (VIEW/EDIT), photo picker
- 🟢 App shortcuts: Kamera, Favorit, Vault, Cari
- 🟢 Adaptive: tablet/foldable dua panel, landscape viewer benar
- 🟢 Aksesibilitas: TalkBack, target sentuh ≥48dp, reduced motion dihormati
- 🟢 Tema: light/dark/AMOLED, enam warna tema (Nila, Lembayung, Kencana, Arunika, Tirta, Rimba), corak ASEAN halus
- 🟡 Backup/sync opsional: WebDAV/SMB/Immich/Nextcloud (ReFra) — flavor/paket
  terpisah agar izin internet tidak masuk APK inti
- 🟡 Enkripsi backup ujung-ke-ujung (Ente) bila sync dibangun
- 🔴 Iklan, langganan, upsell storage

## Arah resmi: privacy & local-first 

Raya adalah gallery **privacy-first dan local-first**. Semua pemrosesan foto di
perangkat, tanpa akun dan tanpa tracker. Jaringan dibatasi pada updater
GitHub dan daftar hari besar Indonesia opsional Raya Day; permintaan hari
besar hanya berisi tahun dan kode negara, hasilnya di-cache di perangkat,
data bawaan menjadi fallback offline, dan muat otomatis bisa dimatikan.
Fitur pintar/cloud tidak boleh menggerus arah ini; bila dibangun, bentuknya
paket atau flavor opsional yang terpisah jelas.

### Share Aman — satu pintu

Tombol Share membuka sheet Raya dulu, bukan langsung chooser sistem.
Satu tempat untuk membersihkan jejak sebelum file keluar dari HP,
menggabungkan pembersihan jejak ke dalam gallery:

- **Deteksi sebelum kirim** (lokal, instan): lokasi GPS, EXIF perangkat &
  serial, XMP/IPTC, label AI & C2PA/Content Credentials, watermark AI yang
  dikenal (mis. sparkle Gemini), nama file yang membocorkan info.
  Yang terdeteksi ditandai merah.
- **Tiga mode sekali tap:**
  1. *Asli* — file apa adanya.
  2. *Aman* (default) — strip GPS, EXIF/XMP/IPTC, label AI/C2PA; nama file
     dinetralkan; orientasi & kualitas gambar dipertahankan.
  3. *Aman+* — semua di Aman, plus resize/kompres preset dan konversi
     format bila perlu (mis. HEIC→JPG untuk penerima).
- **Verifikasi jujur:** sesudah dibersihkan, salinan dipindai ulang.
  Status hanya "Sudah bersih" bila pindaian ulang benar-benar bersih;
  bila masih ada sisa, tampil "Label tersisa"; bila gagal verifikasi,
  tampil apa adanya. Tidak ada klaim bersih palsu.
- **Original tidak disentuh:** yang dikirim salinan sementara hasil
  pembersihan; file asli di library tetap utuh. Berlaku juga untuk
  multi-select/batch share.
- **Watermark terlihat:** penghapusan watermark AI tertentu (reverse alpha
  blending lokal) sebagai opsi di sheet yang sama, dengan
  batas jujur — tidak mengklaim bisa menghapus semua watermark.
- **Privacy dashboard:** ringkasan library — berapa foto ber-GPS, berapa
  berlabel AI/C2PA, album mana paling banyak jejaknya — plus antrean
  tinjau untuk membersihkan massal. Semua dihitung lokal.
- **Default bisa dikunci di Settings:** mode share bawaan, strip selalu,
  peringatan bila file ber-GPS akan dikirim sebagai Asli.

Share Aman masuk **v0.3** bersama vault, tetapi deteksi jejak (badge
GPS/AI di viewer & info) mulai di **v0.2** agar arah privasinya terasa
sejak gelombang Rasa. **Update 19 Des 2026:** mode Aman untuk foto
(strip + nama netral + verifikasi pindai ulang) ternyata sudah sekalian
masuk v0.2.0; yang tersisa untuk v0.3 adalah Aman+ (resize/kompres/
konversi), strip video, penghapusan watermark visual, dan privacy
dashboard.

## Gelombang pengerjaan

- **v0.2 — Rasa** ✅ **selesai 19 Des 2026** (APK `raya-gallery-0.2.0.apk`,
  4.678.308 byte ±4,46 MiB, nol izin internet; belum tes fisik di perangkat uji):
  Material 3 Expressive, Navigation 3, Coil 3, Media3, ikon vector subset
  + ikon app manual, shared-element, predictive back, swipe-down dismiss,
  multi-select+drag, filter/sortir, trash viewer, settings, fast-scroll
  scrubber, toolbar solid. Bonus di luar rencana awal: Share Aman mode Aman untuk foto
  (strip metadata + nama netral + pindai ulang) dan badge jejak GPS/AI
  sudah masuk v0.2. Belum: grup bulan/tahun pinch-out terjauh.
  Catatan: v0.1.0 harus di-uninstall sekali sebelum memasang v0.2.0
  (kunci signing berubah); rilis sesudahnya update in-place.
- **v0.3 — Lengkap** ✅ **sebagian besar selesai 19 Des 2026** (APK
  `raya-gallery-0.3.0.apk`, 5.088.108 byte ±4,85 MiB, nol izin internet,
  update in-place dari v0.2.0; build
  debug+release+lint hijau; belum tes fisik di perangkat uji): pengaturan dalam
  & kustomisasi penuh (pencarian pengaturan, reset per bagian,
  ekspor/impor JSON), vault AES-256-GCM Keystore+PIN/biometrik+
  ekspor/impor portable, Share Aman+ resize/kompres/konversi + strip
  granular + dashboard privasi, tags/rating/caption, smart album
  query, arsip, rename/pindah/salin/buat folder album, bersih-bersih
  duplikat persis+mirip dHash+screenshot lama+terbesar, memories
  lokal, slideshow, kolase, grup bulan pinch-out, intent VIEW.
  **Belum**: editor foto penuh dan trim video/GIF/kompres video
  (bagian itu tidak selesai di gelombang ini), strip video,
  penghapusan watermark visual, edit lokasi bebas.
- **v0.3.1 — Audit & optimasi** ✅ **selesai 19 Des 2026** (APK
  `raya-gallery-0.3.1.apk`, ±4,95 MiB, nol izin internet, update in-place; assembleDebug+Release+lint hijau,
  17 unit test hijau manual): pratinjau pengaturan real-time + audit
  58 setting (`docs/SETTINGS-AUDIT.md`), performa load/refresh media
  (decode sebesar sel, diff inkremental, pull-to-refresh), 39 bug
  diperbaiki dari 51 temuan (`docs/BUG-AUDIT.md`). Belum tes fisik di perangkat uji; editor foto & trim/GIF tetap belum.
- **Gesture & seleksi di Nightly** (19 Des 2026, basis 0.3.2,
  belum milestone Release): tap seleksi satu-satu
  diperbaiki di akar (overlay drag-select full-screen menutupi sel),
  drag-select menambah/mengurangi dari pilihan sebelumnya +
  long-press-langsung-sapu, pinch daftar album 1–5 kolom, double-tap
  viewer bisa zoom out lagi (pan lama meng-consume tap), pinch zoom ke
  centroid + snap-back, fast-scroll mengikuti posisi. Berikutnya:
  dwibahasa EN/ID + rombak Pengaturan/menu + About.
- **v0.4.0 — Navigasi & rasa** (tiga gelombang, lihat bagian
  "Gelombang 0.4.0" di atas; basis 0.4.0/versionCode 400).
- **Pintar (opsional, sesudah 0.4.0)**: paket AI unduhan terpisah
  (search semantik, wajah, kategori, OCR/QR), peta penuh, cast.
- **v0.5 — Terhubung (opsional)**: sync WebDAV/SMB/Immich sebagai flavor
  terpisah; APK inti tetap nol izin internet selamanya.

## Yang sengaja tidak dikejar

Akun & cloud wajib, feed sosial, magic editor generatif cloud, filter beauty,
stories, iklan/langganan, model AI dibundel di APK. Itu yang bikin gallery
lain gembrot atau mengikat pengguna; Raya menang justru karena menolaknya.

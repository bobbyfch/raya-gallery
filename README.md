# Raya Gallery

Gallery Android kecil, lokal, dan tanpa izin internet. Ditulis dari nol
dengan Kotlin + Jetpack Compose + Material 3 Expressive, single module.
Rencana fitur lengkap ada di `docs/FEATURE-MATRIX.md`.

- Package: `com.limaraya.raya`
- Versi: 0.3.1 (audit, perbaikan & optimasi)
- minSdk 30 (Android 11), targetSdk 36, compileSdk 37.1
- Stack: Kotlin 2.4.21, AGP 9.5.3, Gradle 9.9.4, JDK 21,
  Compose BOM 2026.12.00 (Compose 1.13.1, Material 3 1.5.0 Expressive),
  Navigation 3 1.2.2, Coil 3.7.0 (tanpa network), Media3 1.11.1,
  DataStore Preferences, AndroidX ExifInterface, profileinstaller.
- Ikon: subset Material Symbols sebagai vector drawable lokal
  (tanpa material-icons), ikon app bunga lima kelopak Limaraya
  (adaptive + monochrome + splash screen API).

## Signing

v0.3.0 memakai keystore persisten yang sama dengan v0.2.0
(`signing/raya.keystore`, sertifikat `bd23b40d…` terverifikasi sama
persis dengan APK v0.2.0), jadi **update in-place di atas v0.2.0 bisa
langsung** — favorit, pengaturan, dan data lain tetap.

## ⚠️ Signing berubah dari v0.1.0 — uninstall sekali (historis)

Keystore debug v0.1.0 hilang bersama `~/.android` saat environment
restart, jadi sertifikat v0.1.0 (`8c054e93…`) tidak bisa direproduksi.
v0.2.0 ditandatangani keystore persisten baru di `signing/raya.keystore`
(sertifikat `bd23b40d…`, CN=Raya Gallery). **v0.1.0 harus di-uninstall
dulu** sebelum memasang v0.2.0 (favorit v0.1 ikut hilang). Sesudah itu
update in-place selalu bisa selama `signing/raya.keystore` tidak hilang —
jangan hapus folder itu, dan cadangkan bila proyek dipindah.

## v0.3.1 — audit, perbaikan & optimasi

Gelombang sesudah laporan Bobby di POCO F6 (pratinjau pengaturan tidak
bergerak, minta load media super cepat + bug hunt):

- **Pratinjau pengaturan hidup real-time** untuk semua setting visual
  (tema, aksen/kustom, kolom, radius, jarak, mosaic, badge, font,
  corak, label bilah, kepala tanggal); state optimistis, slider
  menggerakkan pratinjau saat digeser. Akar masalah + audit 58 setting
  satu-satu di `docs/SETTINGS-AUDIT.md` (51 terhubung, 7 temuan
  lintas-file kemudian disambungkan koordinator: badge GPS/AI grid
  lazy+cache, intensitas haptic, konfirmasi hapus permanen, motion
  Ringan≠Mati, snapshot viewer; 0 dicabut). 17 unit test JVM hijau
  (dijalankan manual JUnitCore — test executor Gradle mati di sandbox).
- **Performa**: thumbnail decode tepat sebesar sel (sebelumnya
  prefetch resolusi asli), kunci cache per ukuran, query MediaStore
  satu lintasan partisi library+sampah, diff inkremental refresh
  (scroll tidak lompat), pull-to-refresh, kerja berat di
  Default/IO, sel grid bisa di-skip recompose (@Immutable).
- **39 bug diperbaiki** dari 51 temuan (`docs/BUG-AUDIT.md`), termasuk
  duplikat palsu berkas 64–192 KB, OOM Share Aman, vault auto-lock
  saat background + rollback yatim + anti zip-bomb, pindai jejak
  share batch >24 item, viewer zoom/player/PiP.

## Fitur baru v0.3.0

- **Pengaturan dalam & kustomisasi** (DataStore, langsung berpengaruh,
  ada pencarian pengaturan, reset per bagian, ekspor/impor JSON lokal):
  tampilan (tema Sistem/Terang/Gelap/AMOLED satu baris, aksen Material
  You/biru Limaraya/preset/kustom, kolom timeline & album terpisah,
  radius & jarak thumbnail, gaya header tanggal, grid/mosaic, badge
  durasi/GPS/AI/favorit/format, label bottom bar, motif corak, skala
  font), gerak & rasa (animasi penuh/reduced/mati, haptic+intensitas,
  sensitivitas swipe-down, double-tap zoom/favorit, kecepatan
  slideshow), viewer & video (filmstrip, panel info awal, zoom maks,
  autoplay, loop, mute awal, PiP otomatis, langkah seek 5/10/15/30,
  gesture volume/kecerahan terpisah, layar tetap menyala), privasi &
  berbagi (mode default Asli/Aman/Aman+, toggle strip granular,
  preset Aman+, peringatan Asli ber-GPS, kunci app PIN + auto-lock,
  blokir screenshot vault/app, sembunyikan album tersembunyi dari
  cari), organisasi (album pintar, sisa hari sampah, konfirmasi hapus
  permanen, grup bulan pinch-out), pencarian (riwayat, fuzzy),
  penyimpanan (ukuran & batas cache thumbnail, statistik library),
  aksesibilitas (reduced motion, kontras tinggi), tentang (versi,
  changelog, lisensi).
- **Vault terenkripsi** AES-256-GCM (kunci Android Keystore, IV per
  file, metadata terenkripsi), PIN (PBKDF2+salt) + biometrik platform,
  blokir screenshot saat vault terbuka, pindah masuk (asli dihapus dari
  MediaStore setelah terenkripsi & terverifikasi, dengan konfirmasi) /
  keluar, ekspor/impor `.rayavault` portable terenkripsi kata sandi.
- **Share Aman+**: mode ketiga resize/kompres/konversi (JPEG/PNG/WebP)
  + strip granular mengikuti pengaturan; dashboard privasi lokal
  (hitung foto ber-GPS, berlabel AI/C2PA, per album) di tab Album.
  Video tetap belum bisa di-strip lokal — peringatan jujur di sheet.
- **Organisasi**: tags + rating bintang + caption lokal per item
  (panel info), smart album query tersimpan (mis. `tag:keluarga`,
  `rating:4`, `video minggu lalu`), arsip sembunyi dari timeline,
  rename file, tanggal = hari ini, pindah/salin antar album + buat
  folder album baru dari panel info.
- **Bersih-bersih**: duplikat persis (hash bertahap), foto mirip
  (dHash lokal + ambang geser), screenshot lama, file terbesar, video
  terpanjang; multi-select → sampah, progres + bisa dibatalkan,
  dirancang aman untuk ribuan media.
- **Memories** "hari ini tahun lalu" lokal + **slideshow**
  crossfade/Ken Burns + **kolase** grid 2–9 foto simpan ke
  Pictures/Raya. Grup bulan saat pinch-out terjauh (sisa v0.2) masuk.
- Raya bisa jadi penampil foto/video dari aplikasi lain (intent VIEW).
- Izin baru hanya `USE_BIOMETRIC` (normal, untuk vault/kunci app);
  tetap nol izin INTERNET.

## Fitur v0.2.0 (tetap ada)

- Timeline: filter Semua/Foto/Video/Favorit/Screenshot, sortir
  (terbaru/terlama/nama/ukuran), grup tanggal, pinch kolom 2–6
  teranimasi, fast-scroll scrubber + label bulan, reload otomatis
  (ContentObserver), thumbnail Coil (crossfade/cache/prefetch).
- Multi-select: long-press + drag-select menyapu grid, batch
  bagikan/hapus/favorit, bar seleksi liquid glass, pilih semua.
- Album: pin, sembunyikan dari timeline, cover item terbaru;
  Sampah: lihat item trash MediaStore, pulihkan, hapus permanen,
  kosongkan, sisa hari.
- Viewer: shared-element grid→viewer, predictive back (Navigation 3),
  swipe-down tutup (skala+alpha), swipe-up info, filmstrip, zoom
  pan+fling, double-tap zoom ke titik, chrome tap, edge-to-edge.
- Info & jejak privasi: EXIF lengkap (kamera/lensa/ISO/aperture/
  shutter/focal), badge merah ala Sirna untuk GPS terdeteksi dan
  label AI/C2PA/XMP/IPTC dari header file (deteksi lokal sederhana,
  bukan validasi C2PA penuh; watermark visual tidak terdeteksi).
- Share Aman satu pintu: sheet deteksi jejak → mode Asli/Aman.
  Aman = salinan foto decode+encode ulang tanpa GPS/EXIF/XMP/IPTC/
  C2PA, nama file netral, orientasi dipertahankan, dipindai ulang
  dan dilaporkan apa adanya; file asli tidak disentuh. Batas:
  sisi terpanjang ≤4096px, video belum bisa dibersihkan lokal
  (dikirim apa adanya dengan peringatan). Aman+ menyusul v0.3.
- Video Media3/ExoPlayer: autoplay halaman aktif, seek, double-tap
  ±10 detik, geser vertikal volume/kecerahan, PiP (tombol + otomatis
  saat keluar app).
- Cari: fuzzy nama/album + riwayat + query alami lokal
  ("video minggu lalu", "screenshot kemarin", ">50mb", "foto 2024").
- Pengaturan: tema sistem/terang/gelap/AMOLED, aksen Material You
  atau biru Limaraya, kolom grid, mode bagikan bawaan.
  Favorit & preferensi di DataStore (migrasi dari SharedPreferences
  v0.1 bila datanya masih ada).
- Identitas: motif bunga lima kelopak + anyaman geometris halus,
  UI Bahasa Indonesia, haptic halus, reduced motion dihormati,
  contentDescription + target sentuh ≥48dp.
- Nol izin INTERNET (juga ACCESS_NETWORK_STATE/WAKE_LOCK dari
  Media3 dicabut), tanpa akun/tracker/ads. Baseline Profile manual
  (aturan startup, bukan Macrobenchmark) + profileinstaller.

## Ukuran terukur

- v0.3.1 release: **5.186.412 byte (±4.95 MiB)**. SHA-256 `29529b678a2e8c7d52d684b548c4346d9cb9bfef06da3b63d6d9db604a1fb07a`.
- v0.3.0 release (R8 full + shrink resources): **5.088.108 byte
  (±4,85 MiB)**, di bawah target ≤6 MiB. SHA-256
  `845e12b1c71e28c3b6e50dd225eb1bdd53b677d1fd8afdab4c64aa87b244b316`.
- v0.2.0 release: 4.678.308 byte (±4,46 MiB).
- Debug ±45 MB (tanpa shrink; bukan untuk dibagikan).
- v0.1.0 release ±2,1 MB (tetap disimpan, tidak dihapus).

## Build

Butuh JDK 21 dan Android SDK (platform 37.1, build-tools 36.1).

```bash
./gradlew assembleDebug
./gradlew assembleRelease   # signing dari signing/raya.keystore
```

Di sandbox Sarah, Java tidak bisa networking: build offline melawan
mirror Maven lokal (`~/workspace/.m2mirror`) lewat
`~/workspace/.tools/build-raya.sh`, dan dependensi baru dimirror
dengan `~/workspace/.tools/mirror.py` + `build-loop.py`.

## Belum / keterbatasan jujur

- **Belum tes fisik** v0.3.1 di POCO F6 (v0.2.0 sudah terpasang &
  jalan, 4.808 media): pengaturan baru, vault/biometrik, Aman+,
  bersih-bersih, memories/slideshow/kolase perlu dicoba Bobby.
- **Editor foto & alat video (trim/GIF) belum masuk v0.3.0** —
  bagian itu tidak selesai di gelombang ini dan tidak diklaim ada;
  kandidat gelombang berikutnya. Kolase sederhana sudah ada.
- Strip video belum feasible lokal tanpa transcoder berat; video
  dibagikan apa adanya dengan peringatan. Watermark visual AI
  (mis. sparkle Gemini) belum dihapus — hanya metadata/label.
- Edit lokasi/tanggal bebas terbatas API MediaStore: yang tersedia
  rename, pindah/salin album, dan "tanggal = hari ini".
- Backdrop-blur sejati belum ada sebagai API bawaan Compose; bar
  liquid glass memakai permukaan translusen + tepi terang.

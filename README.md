<p align="center">
  <img src="docs/assets/social-preview.png" alt="Raya Gallery — Your photos stay with you." width="860">
</p>

# Raya Gallery

Galeri, pemutar media, dan editor fotografi native Android dari [Limaraya](https://limaraya.com). Kelola ribuan momen, beri sentuhan warna, dan simpan koleksi pribadi tanpa akun, iklan, atau cloud wajib.

**Android 11+ · Local-first · Signed Nightly · APK rilis di bawah 8 MiB**

[**Unduh Nightly**](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) · [Catatan rilis](docs/CHANGELOG.md) · [Panduan editor](docs/EDITOR.md) · [Laporkan masalah](https://github.com/bobbyfch/raya-gallery/issues)

## Pengalaman Raya

### Momen & Album

- Grid dan mosaic, kelompok hari/bulan/tahun atau tanpa kelompok, pinch untuk mengatur kepadatan, fast scroll, marking dengan tahan dan geser, serta badge media yang ringkas.
- Pencarian lokal berdasarkan nama, folder, tanggal, tag, rating, format, ukuran dan jenis media; simpan kriteria sebagai koleksi otomatis.
- Album perangkat dengan cover, pin, urutan fleksibel, filter, pembuatan folder dan pemilih tujuan berbasis galeri. Multi-select untuk salin/pindah, koleksi dan favorit.
- Thumbnail statis dan langsung setelah decode, cache sesuai revisi file, prefetch terbatas saat idle, dan pemrosesan latar yang dapat dibatalkan.

### Kamu & organisasi

- Favorit, Arsip, Sampah, Inbox dengan Quick Review dan Undo, smart albums serta Collections dalam satu tempat.
- Collections adalah workspace: gabungkan referensi banyak album dan media individual, tanpa menggandakan file. Pilih tampilan terpisah atau seluruh foto; hapus referensi tanpa harus menghapus isinya.
- Saran pengelompokan dan penggabungan folder berdasarkan nama, tanggal dan jenis media. Review tujuan, bentrok nama, dan hasil operasi sebelum mengubah berkas.
- Batch tag lokal, salinan bernomor dengan verifikasi, penyesuaian tanggal indeks MediaStore dengan persetujuan Android, serta pelacakan versi hasil ekspor.

### Viewer foto & video

- Fullscreen, zoom/pinch, swipe antarmedia, filmstrip, slideshow, perbandingan 2–4 foto dengan zoom tersinkronisasi, dan detail metadata.
- Playback lokal melalui Media3, seek, kontrol kecepatan, track audio dan subtitle eksternal (.srt, .vtt, .ass/.ssa, .ttml); dukungan 4K/HDR mengikuti kemampuan perangkat.
- JPEG, PNG, GIF, WebP, HEIC/HEIF, AVIF dan video yang dapat didekode perangkat. DNG dan RAW kamera tertentu dapat menampilkan preview bawaan tanpa menjanjikan seluruh RAW dapat diedit.
- **Open with** langsung dari aplikasi lain melalui URI yang diberi izin; tidak perlu akses seluruh galeri. Format atau codec yang tidak didukung memiliki jalur buka di aplikasi lain.

### Editor foto & Camera Lab

- Camera Lab dengan lebih dari 100 resep aktif: film analog, kamera digicam dan ponsel, Film Lab, city grades dan sinema. Preset independen yang mengisi kontrol editor, bukan profil kamera resmi.
- Auto Enhance serta rekomendasi **For This Photo** berbasis sampel warna lokal, intensitas dapat diubah, favorit preset, pencarian, resep sendiri, undo/redo dan before/after.
- Exposure, brightness, highlight/shadow, white balance, HSL, RGB curves, color grading, fade, detail, grain, vignette, halation, glow, light leaks, border dan date stamp.
- Crop, rotasi, flip, perspektif; simpan draf, ekspor JPEG/WebP sebagai salinan, serta impor/ekspor 3D LUT `.cube` sRGB. Efek spasial dan grain tidak ikut dalam LUT warna.
- Video editor sederhana: trim, mute dan ambil frame. Hasil ekspor tidak menimpa file asli.

### Tools

- **Collage:** berbagai rasio dan layout, penempatan foto, tone per foto serta resep layout tersimpan.
- **Compress:** atur ukuran dan kualitas salinan foto.
- **Paste tone:** terapkan penyesuaian warna ke beberapa foto.
- **Clean up:** temukan duplikat, foto mirip, screenshot lama, file besar dan video panjang; tetap review sebelum menghapus.
- **Organize library:** rekomendasi koleksi, merge dan pengaturan folder.
- **Privacy scan:** cek metadata, lokasi, dan penanda asal media.
- Grid dua kolom dengan pin dan pengurutan alat yang bisa disesuaikan.

### Privasi & Vault

- Vault lokal menggunakan AES-256-GCM dan Android Keystore, untuk foto, video, dan album. Dukungan PIN/biometrik sesuai pengaturan, batch restore serta backup portabel terenkripsi.
- App lock terpisah; akses media mengikuti Android termasuk izin sebagian pada versi yang mendukungnya.
- **Void sharing** menyiapkan dan memeriksa salinan foto sebelum dibagikan; nama netral dan metadata yang didukung dibersihkan. Video/GIF tidak termasuk, dan informasi yang tampak di dalam piksel tetap ada.
- Penanda AI dan aplikasi asal berdasarkan metadata yang tersedia, bukan deteksi visual atau autentikasi C2PA. Tidak ada upload untuk klasifikasi.
- Sampah dapat dipulihkan sesuai konfigurasi; opsi tanpa konfirmasi hanya berlaku untuk tindakan yang bisa dipulihkan. Permanent delete tetap dikonfirmasi.

### Tampilan

- [Kala](https://kala.limaraya.com/) Artistic Blue, 13 ikon Bloom pilihan, palet signature/multicolor, mode System/Light/Dark/AMOLED, Material You (Android 12+) dan aksen manual.
- Typography aplikasi atau sistem, pilihan kepadatan grid, navigasi Momen/Album/Kamu/Alat yang dapat diurutkan, layout adaptif ponsel/tablet/landscape, Full/Reduced/Off motion dan haptic.
- Shortcut dan widget opsional membuka tab tanpa menampilkan media pribadi. Pergantian artwork terang/gelap ikon mengikuti dukungan launcher.

[**Lihat varian ikon Bloom ↗**](docs/BRANDING.md) · [Panduan organisasi ↗](docs/ORGANIZE.md) · [Batas format / Open with ↗](docs/EXTERNAL-MEDIA-QA.md)

## Tech stack

| Bagian | Teknologi |
| --- | --- |
| Native UI | Kotlin **2.4.21**, Jetpack Compose BOM **2026.12.00**, Material 3, Navigation 3 **1.2.2** |
| State & storage | AndroidX Lifecycle/ViewModel **2.11.1**, DataStore **1.3.0**, Kotlin Coroutines **1.11.0** |
| Media | MediaStore, Storage Access Framework, Coil **3.7.0**, Media3 **1.11.1** (ExoPlayer, UI, Transformer) |
| Editing | Native Bitmap/Canvas dan transformasi warna lokal (kurva, HSL, LUT 3D), ExifInterface **1.4.2** |
| Security | Android Keystore, AES-GCM, BiometricPrompt, scoped storage & URI grants |
| Build & QA | AGP **9.5.3**, Gradle **9.9.4**, JDK 21 untuk build / JVM 17 bytecode, JUnit 4, Android lint, R8 & resource shrinking |
| Platform | min API 30, target API 36, compile SDK 37.1 |
| Delivery | GitHub Actions, signed rolling Nightly, checksum dan verifikasi signer/versionCode |

Versi dependency bersumber dari [version catalog](gradle/libs.versions.toml), bukan versi terbaru di luar proyek.

## Instalasi & pembaruan

1. Buka [Nightly](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly), unduh file `.apk` di bagian **Assets** (bukan Source code).
2. Pasang APK dan pilih akses foto/video yang diinginkan.
3. Perbarui lewat **Pengaturan → Tentang → Cek pembaruan**. APK resmi memakai tanda tangan yang sama untuk update in-place.

Nightly adalah prarilis. Belum ada Stable. Aplikasi tidak membutuhkan internet untuk membuka atau mengedit media; jaringan dipakai untuk pembaruan aplikasi.

## Build dari source

Gunakan JDK 21 dan Android SDK sesuai [konfigurasi proyek](app/build.gradle.kts).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

APK debug berada di `app/build/outputs/apk/debug/`. Debug build tidak dapat menggantikan APK Nightly bertanda tangan resmi jika signing key berbeda. Semua pengembangan berjalan dari branch `main`.

## Quality & compatibility

CI menjalankan unit tests, lint, pemeriksaan aset/launcher, integritas dokumen dan build. Nightly memakai batas 8 MiB, verifikasi identitas paket, signature dan checksum sebelum publikasi.

Uji fisik lintas OEM, codec/RAW/HDR, frame timing, thermal, baterai dan aksi penyimpanan masih dicatat terpisah. Tidak ada klaim bahwa setiap perangkat mempunyai decoder atau launcher yang sama.

[QA perangkat](docs/QA.md) · [QA Fast Browse & Motion](docs/FLUID-MOTION-QA.md) · [QA Open with](docs/EXTERNAL-MEDIA-QA.md) · [Aturan interaksi](docs/BEHAVIOUR.md)

---

**Raya Gallery** · [Limaraya](https://limaraya.com) · Bobby Fajar Christian

[Apache 2.0](LICENSE) · [Pemberitahuan lisensi aset Film Lab](app/src/main/assets/film-stock/NOTICE.md) · [Lisensi font dan ikon](app/src/main/assets/licenses) · [Kontribusi](CONTRIBUTING.md)

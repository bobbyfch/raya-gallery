<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/tag/nightly">
    <img src="docs/assets/social-preview.png" alt="Raya Gallery — Your photos stay with you." width="860">
  </a>
</p>

<p align="center">
  <strong>Album, foto, video, dan editor. Semua di HP-mu.</strong><br>
  Android 11 ke atas · Gratis · Tanpa akun, iklan, atau upload foto
</p>

<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/tag/nightly"><strong>↓ Unduh Nightly</strong></a>
  · <a href="#fitur">Fitur</a>
  · <a href="#tampilan">Tampilan</a>
  · <a href="#tech-stack">Tech stack</a>
  · <a href="docs/CHANGELOG.md">Changelog</a>
</p>

## Fitur

### Temukan foto lebih cepat
Lihat berdasarkan hari, bulan, tahun, atau seluruh foto. Perbesar grid dengan dua jari, cari foto, pilih banyak sekaligus, dan sematkan album favorit.

### Edit foto sesukamu
Pilih dari 100+ gaya warna, seperti kamera analog, digicam, dan film. Perbaiki warna otomatis atau atur sendiri. Foto asli tidak ditimpa.

### Putar foto dan video
Zoom, lihat slideshow, bandingkan foto, putar video dengan subtitle, potong video, dan simpan cuplikannya sebagai foto.

### Rapikan kenangan
Buat koleksi berisi beberapa album dan foto sekaligus. Temukan foto duplikat, pindahkan berkas, atau buat folder baru. Tidak perlu menggandakan koleksi.

### Buat dan bagikan
Bikin kolase, kecilkan ukuran foto, terapkan warna yang sama ke banyak foto, dan cek informasi tersembunyi sebelum berbagi.

### Simpan yang pribadi
Kunci galeri dengan PIN atau sidik jari, sembunyikan foto dan album di Vault, dan pulihkan foto dari Sampah sesuai pengaturan.

<details>
<summary><strong>Jelajahi seluruh fitur</strong></summary>

| Area | Yang tersedia |
| --- | --- |
| Galeri | Grouping hari/bulan/tahun/tanpa kelompok, ukuran grid, foto/video/GIF, sorting, badge, seleksi batch |
| Pencarian | Nama, folder, tag, rating, tanggal, jenis, ukuran, format, sumber folder, saved automatic collections |
| Koleksi | Multi-album + foto individual, mode terpisah/Photos, penambahan dan penghapusan referensi |
| Organisasi | Saran pengelompokan/merge, pemilih album, salin/pindah, batch tag, salinan bernomor dan koreksi tanggal MediaStore melalui izin sistem |
| Editing | RGB curves, HSL, white balance, exposure/contrast, highlight/shadow, color grading, crop/perspektif, rotasi/flip |
| Film effects | Grain, fade, glow, halation, light leaks, vignette, date stamp, border; intensitas dan resep sendiri |
| Workflow | Favorit preset, draf, undo/redo, before/after, impor/ekspor .cube, salinan JPEG/WebP, pelacakan versi |
| Video | Speed, audio track, seek, SRT/VTT/ASS/SSA/TTML, trim, mute, JPEG frame; 4K/HDR bila perangkat mendukung |
| Tools | Kolase per foto dengan tone, kompres, salin tone batch, deteksi duplikat/foto mirip dan review cleanup |
| Vault | AES-256-GCM, Android Keystore, impor album/media, batch restore, backup portabel terenkripsi |
| Privasi | Void foto dengan preview sebelum berbagi, label AI dari metadata, Sampah dan konfirmasi hapus permanen |
| Kustomisasi | Reorder navigasi, tema, aksen, typography, density, mode motion, haptic, shortcut/widget tanpa menampilkan media pribadi |

[Editor](docs/EDITOR.md) · [Camera Lab](docs/CAMERA-LAB-CATALOG.md) · [City & Cinema](docs/STUDIO-PRESETS.md) · [Organisasi](docs/ORGANIZE.md) · [AI labels](docs/AI-LABELS.md)

</details>

## Tampilan

[![13 pilihan Raya Bloom dengan pasangan light dan dark](docs/assets/raya-icon-catalog.webp)](docs/BRANDING.md)

Pilih dari 13 ikon, ubah warna aplikasi, ukuran tulisan, tampilan terang/gelap, dan urutan menu. Raya mengikuti tampilan HP jika didukung. [Identitas Raya Bloom](docs/BRANDING.md) · [Kala](https://kala.limaraya.com/)

## Pasang Raya

[**Unduh APK Nightly**](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) → pilih file berakhiran `.apk` di Assets → pasang. Ini versi uji coba terbaru, belum Stable.

## Tech stack

Dibuat khusus untuk Android, dengan pemrosesan foto lokal dan ukuran APK rilis di bawah 8 MiB.

<details>
<summary><strong>Versi, arsitektur & toolchain</strong></summary>

| Lapisan | Implementasi |
| --- | --- |
| Bahasa & UI | Kotlin 2.4.21, Compose BOM 2026.12.00, Material 3, Navigation 3 1.2.2 |
| State | Lifecycle/ViewModel 2.11.1, DataStore 1.3.0, Coroutines 1.11.0 |
| Media | Coil 3.7.0, Media3 1.11.1 (ExoPlayer/UI/Transformer), MediaStore, Storage Access Framework |
| Editor | Bitmap/Canvas, transformasi warna dan 3D LUT lokal, ExifInterface 1.4.2 |
| Keamanan | Android Keystore, AES-GCM, BiometricPrompt, scoped storage, URI grants |
| Android | min API 30 · target 36 · compile 37.1 |
| Build | AGP 9.5.3 · Gradle 9.9.4 · JDK 21 / JVM target 17 · JUnit 4 · lint · R8 |
| Rilis | GitHub Actions, signed rolling Nightly, checksum, verifikasi signer/versionCode, batas APK 8 MiB |

Sumber versi: [version catalog](gradle/libs.versions.toml) dan [build configuration](app/build.gradle.kts).

</details>

<details>
<summary><strong>Instalasi dan build untuk developer</strong></summary>

1. [Unduh APK Nightly](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) dari **Assets**, bukan Source code.
2. Pasang dan pilih izin media yang diinginkan.
3. Pembaruan lewat **Pengaturan → Tentang → Cek pembaruan**.

Build lokal dengan JDK 21 dan Android SDK:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

APK debug: `app/build/outputs/apk/debug/`. Jangan menimpa APK resmi dengan build debug yang memakai tanda tangan berbeda. Development di branch `main`.

</details>

<details>
<summary><strong>Kompatibilitas, privasi & status rilis</strong></summary>

- Android 11+; dukungan decoder, RAW, HDR, subtitle dan launcher bergantung perangkat. RAW preview tidak menjamin RAW bisa diedit.
- Open with memakai URI yang diberi izin, bukan akses seluruh galeri. Ada fallback ketika decoder tidak mendukung.
- Void hanya untuk foto, bukan video/GIF; teks atau watermark di piksel tidak dihapus. Label AI berbasis metadata, bukan autentikasi C2PA.
- Nightly adalah prarilis, belum Stable. CI menguji source, build, lint dan integritas rilis; pengukuran frame timing dan uji lintas OEM membutuhkan perangkat fisik.

[QA perangkat](docs/QA.md) · [Fast Browse](docs/FLUID-MOTION-QA.md) · [Kompatibilitas Open with](docs/EXTERNAL-MEDIA-QA.md) · [Updater](docs/UPDATER.md)

</details>

---

**Raya Gallery** · [Limaraya](https://limaraya.com) · Bobby Fajar Christian

[Lisensi](LICENSE) · [Notice Film Lab](app/src/main/assets/film-stock/NOTICE.md) · [Lisensi aset](app/src/main/assets/licenses) · [Kontribusi](CONTRIBUTING.md) · [Issues](https://github.com/bobbyfch/raya-gallery/issues)

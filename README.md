<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/tag/v0.5.0-rc.1">
    <img src="docs/assets/social-preview.png" alt="Raya Gallery — Your photos stay with you." width="860">
  </a>
</p>

<p align="center">
  <strong>Album, foto, video, dan editor. Semua di HP-mu.</strong><br>
  Android 11 ke atas · Gratis · Tanpa akun, iklan, atau upload foto
</p>

<p align="center">
  <a href="https://github.com/bobbyfch/raya-gallery/releases/tag/v0.5.0-rc.1"><strong>↓ Unduh RC 1</strong></a>
  · <a href="#fitur">Fitur</a>
  · <a href="#tampilan">Tampilan</a>
  · <a href="#tech-stack">Tech stack</a>
  · <a href="docs/CHANGELOG.md">Changelog</a>
</p>

## Fitur

### 🖼️ Temukan foto lebih cepat
Lihat berdasarkan hari, bulan, tahun, atau seluruh foto. Perbesar grid dengan dua jari, cari foto, pilih banyak sekaligus, dan sematkan album favorit.

### 🎨 Edit foto sesukamu
Pilih dari 100+ gaya warna, seperti kamera analog, digicam, dan film. Perbaiki warna otomatis atau atur sendiri. Foto asli tidak ditimpa.

### 🎬 Putar foto dan video
Zoom, lihat slideshow, bandingkan foto, putar video dengan subtitle, potong video, dan simpan cuplikannya sebagai foto.

### 📚 Rapikan kenangan
Buat koleksi berisi beberapa album dan foto sekaligus. Tumpuk jepretan mirip, temukan duplikat, ganti nama banyak berkas, pindahkan berkas, atau buat folder baru. Tidak perlu menggandakan koleksi.

### 🧩 Buat dan bagikan
Bikin kolase, sambungkan screenshot panjang, konversi media atau ambil suara dari video. Tutup informasi pribadi sebelum berbagi.

### 🔒 Simpan yang pribadi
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
| Tools | Kolase, screenshot panjang, sensor foto, ekstrak audio, konversi/kompres media, salin tone batch, ganti nama massal, deteksi duplikat/foto mirip |
| Vault | AES-256-GCM, Android Keystore, impor album/media, batch restore, backup portabel terenkripsi |
| Privasi | Void foto dengan preview sebelum berbagi, label AI dari metadata, Sampah dan konfirmasi hapus permanen |
| Kustomisasi | Reorder navigasi, tema, aksen, typography, density, mode motion, haptic, shortcut/widget tanpa menampilkan media pribadi |

[Editor](docs/EDITOR.md) · [Camera Lab](docs/CAMERA-LAB-CATALOG.md) · [City & Cinema](docs/STUDIO-PRESETS.md) · [Organisasi](docs/ORGANIZE.md) · [AI labels](docs/AI-LABELS.md)

</details>

## Tampilan

[![13 pilihan Raya Bloom dengan pasangan light dan dark](docs/assets/raya-icon-catalog.webp)](docs/BRANDING.md)

Pilih dari 13 ikon, ubah warna aplikasi, ukuran tulisan, tampilan terang/gelap, dan urutan menu. Ikon bisa mengikuti tampilan HP atau dikunci Terang/Gelap jika launcher tidak mendukung. [Identitas Raya Bloom](docs/BRANDING.md) · [Kala](https://kala.limaraya.com/)

## Pasang Raya

[**Unduh RC 1**](https://github.com/bobbyfch/raya-gallery/releases/tag/v0.5.0-rc.1) → pilih file `.apk` → pasang.

🌼 **RC**: kandidat rilis, cocok untuk mencoba versi yang sedang disiapkan.
🌙 [Nightly](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly): perubahan terbaru untuk penguji.
✅ **Stable**: versi final (belum tersedia).

## Tech stack

[![Kotlin 2.4.21](https://img.shields.io/badge/Kotlin-2.4.21-2948B8?style=flat-square&logo=kotlin&logoColor=white)](gradle/libs.versions.toml)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-2026.12.00-2948B8?style=flat-square&logo=jetpackcompose&logoColor=white)](gradle/libs.versions.toml)
[![Material 3](https://img.shields.io/badge/Material-3-2948B8?style=flat-square)](gradle/libs.versions.toml)
[![Media3 1.11.1](https://img.shields.io/badge/Media3-1.11.1-2948B8?style=flat-square)](gradle/libs.versions.toml)
[![Coil 3.7.0](https://img.shields.io/badge/Coil-3.7.0-2948B8?style=flat-square)](gradle/libs.versions.toml)
[![Gradle 9.9.4](https://img.shields.io/badge/Gradle-9.9.4-2948B8?style=flat-square&logo=gradle&logoColor=white)](gradle/wrapper/gradle-wrapper.properties)

Dibuat khusus untuk Android. APK rilis di bawah 8 MiB.

[Detail stack untuk developer](docs/DEVELOPMENT.md)


<details>
<summary><strong>Instalasi dan build untuk developer</strong></summary>

1. [Unduh RC 1](https://github.com/bobbyfch/raya-gallery/releases/tag/v0.5.0-rc.1) dari **Assets**, bukan Source code.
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
- Nightly dan RC adalah prarilis, belum Stable. CI menguji source, build, lint dan integritas rilis; pengukuran frame timing dan uji lintas OEM membutuhkan perangkat fisik.

[QA perangkat](docs/QA.md) · [Fast Browse](docs/FLUID-MOTION-QA.md) · [Kompatibilitas Open with](docs/EXTERNAL-MEDIA-QA.md) · [Updater](docs/UPDATER.md)

</details>

---

**Raya Gallery** · [Limaraya](https://limaraya.com) · Bobby Fajar Christian

[Apache License 2.0](LICENSE) · [Notices](docs/ABOUT-CONTENT.md) · [Kontribusi](CONTRIBUTING.md)

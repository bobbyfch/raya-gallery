# Persiapan rilis Raya Gallery 1.0.0

Status 27 Desember 2026 malam: semua siap kecuali vonis perangkat.

## Sudah siap

- Versi dasar `1.0.0` di `gradle.properties`, `raya.nightlyRunBase=279`
  (run Nightly terakhir basis 0.5.0) agar versionCode tetap naik.
- Changelog gelombang terakhir di `docs/CHANGELOG.md` bagian
  "Belum dirilis"; pindahkan ke `## v1.0.0` saat tag dibuat.
- Lisensi: Apache 2.0 app, OFL 1.1 font (Cal Sans, Cal Sans Text UI,
  DM Sans kartu pos, Newsreader), MIT Iconoir; atribusi di
  `app/src/main/assets/licenses/` dan dicek CI.
- APK Nightly terakhir ±12,35 MB, jauh di bawah batas 25 MB.
- CI: unit test, lint, debug APK, instrumented APK, bukti lisensi
  runtime. Nightly: APK rilis bertanda tangan + `update.json`.

## Menunggu vonis Bobby (POCO F6)

1. Pasang Nightly basis 1.0.0 terbaru, cek dialog Avatar baru,
   bar seleksi opak, judul berbunga, ikon stroke 2,0, huruf Cal.
2. Jelajahi lima tab + viewer + seleksi + Pengaturan, kirim
   screenshot yang masih berantakan bila ada.
3. Kata "gas rilis" dari Bobby = izin tag.

## Langkah tag (sesudah vonis)

1. Pindahkan changelog "Belum dirilis" ke `## v1.0.0 — <tanggal>`.
2. Tag `v1.0.0` di commit Nightly yang divonis, buat GitHub Release
   dengan APK persis dari Nightly itu (jangan build ulang beda isi).
3. Perbarui README: tautan rilis 1.0.0 menggantikan kandidat rc.
4. Verifikasi unduhan publik: nama berkas, ukuran, versionName
   `1.0.0`, tanda tangan sama dengan Nightly (upgrade tanpa uninstall).

# Audit besar fitur, intent, dan kompatibilitas — 25 Desember 2026

Audit statis kode + lint + CI. Perilaku fisik per perangkat/versi belum
teruji; POCO F6/HyperOS tetap ground truth. Baseline audit `a56617f`
(286 file Kotlin), perbaikan dalam gelombang di bawah.

## Bug utama: wallpaper salah routing ke WhatsApp

Akar: menu viewer memakai `ACTION_ATTACH_DATA` + chooser generik
`image/*`. Itu intent "lampirkan ke…" yang didaftarkan aplikasi chat
untuk foto profil/kontak; judul chooser hanya label, bukan filter, dan
pemilih wallpaper sistem tidak mendaftarkan action itu. Foto asli plus
grant baca diserahkan ke handler generik.

Perbaikan (`6ca4e53`, `584df2b`):

- Satu helper resmi `WallpaperManager.getCropAndSetWallpaperIntent(uri)`
  + ClipData + grant baca, diluncurkan langsung tanpa chooser generik,
  dipakai menu viewer, sheet Info, dan saran wallpaper.
- Fallback deterministik bila pemilih sistem absen: pasang langsung
  `setStream` dengan pilihan layar utama/kunci/keduanya (izin normal
  `SET_WALLPAPER`), bukan intent generik.
- Menu wallpaper digerbang foto gambar tidak ter-trash.
- `scripts/check-intent-routing.py` di CI melarang `ACTION_ATTACH_DATA`
  dan chooser di luar helper bersama.

Sumber primer: Android Developers, `WallpaperManager`
(https://developer.android.com/reference/kotlin/android/app/WallpaperManager)
dan tabel Common App Intents (`ATTACH_DATA` di bawah Contacts).

## Routing intent lain yang diperbaiki

- Semua chooser (share, buka dengan, audio ekstrak, redact, screenshot
  panjang, salinan tersimpan) lewat `chooserWithGrant`: grant + ClipData
  di chooser luar dan Raya dikeluarkan dari daftar tujuannya sendiri.
- Mime share kosong diturunkan dari provider, bukan `*/*`.
- Filter masuk `SEND_MULTIPLE */*` dipersempit ke media; Raya tidak
  muncul untuk PDF/teks/zip.
- URI peta `geo:` di-encode benar.
- Kegagalan membuka pengaturan/tautan rilis tidak lagi senyap.

Vault/hidden tetap tidak terekspos intent keluar; FileProvider hanya
`cache/share/` + `cache/updates/`. Picker/consent tetap lewat broker di
atas app-lock (`check-picker-broker.py` hijau).

## Crop bebas tidak bisa ditarik

Akar: handle sudut/sisi memang tidak pernah ada. Pratinjau crop hanya
pan satu jari + pinch seragam (rasio selalu dipertahankan, termasuk
mode Bebas), dan dari crop penuh satu jari tidak mengubah apa pun.

Perbaikan (`b0ebcd5`): delapan handle sudut+sisi digambar dan bisa
ditarik (zona sentuh minimal 44dp), bebas mengubah tiap sisi sendiri,
preset menjaga rasio dengan jangkar sudut lawan, geser bagian dalam
memindah crop, pinch tetap zoom. Geometri murni di
`EditorCropFrame.kt` (`editorCropHandleAt`, `dragEditorCrop`) dengan
unit test bebas/preset/rotasi/flip/clamp. Deskripsi TalkBack pratinjau
menjelaskan gesturnya. Perspektif/muat-foto-utuh yang menghentikan
pegangan crop kini dinyatakan di panel, bukan diam-diam.

## Inventaris fitur

55 fitur/area dicek (timeline, album, viewer foto/video, subtitle,
info/GPS, voice story, editor/Camera Lab, LUT/recipe, batch tone,
kolase, slideshow, kenangan/kalender/kapsul, Story/Video Maker,
search, koleksi manual/pintar/AI, inbox, favorit, arsip, sampah,
Vault, app-lock, cleanup, rapikan, cek privasi, redact, screenshot
panjang, kompres, ekstrak audio, rename/edit massal, bersihkan
metadata, share Aman, wallpaper, Widget Studio, backup/paket koleksi,
ekspor/impor Vault, updater, pengaturan ±79 baris, seleksi, intent
masuk, bandingkan, tumpukan, tag/rating/catatan). Tidak ditemukan
tombol mati, menu tanpa handler, atau fitur tak terjangkau.

Temuan yang diperbaiki gelombang ini:

- Sel grid Vault dan MediaGrid: `combinedClickable` tanpa role
  TalkBack; script CI kini memindai `combinedClickable` juga.
- Kegagalan query MediaStore menyamar jadi library kosong: kini ada
  state error jujur + coba lagi, dan isi yang sudah tampil tidak
  dihapus oleh query yang gagal.
- Copy toggle blokir tangkapan layar menjelaskan Kunci Raya selalu
  memblokir; label kanal update "RC", bukan nama enum.
- Ekspor editor "simpan tanggal kamera" kini juga mengisi
  `DATE_TAKEN`, urutan galeri mengikuti waktu foto.

Sisa rendah yang dicatat, bukan diubah: field legacy tanpa UI
(`updateAutoCheck`, `stripXmpIptc`, `stripAiLabel`,
`confirmPermanentDelete`, kunci kompatibilitas backup), dead code
tanpa dampak pengguna, share video saja dengan mode Aman tetap harus
pindah manual ke Asli (copy sudah memperingatkan).

## Kompatibilitas per sistem

Matriks Android 11–17 ada di `docs/ANDROID-SUPPORT.md`. Tambahan
gelombang ini:

- Bahasa per-aplikasi Android 13+ kini dua arah: pilihan eksplisit di
  Pengaturan sistem diadopsi Raya, bukan diabaikan.
- Updater: intent install membawa ClipData, authority FileProvider
  dari package, izin install punya fallback pengaturan aplikasi.
  Pemblokir OEM (Auto Blocker Samsung, Advanced Protection, security
  scan HyperOS) belum terdeteksi sebagai status; migrasi
  `PackageInstaller` session dicatat sebagai pekerjaan lanjutan.
- Photo picker backport dideklarasikan untuk Android Go/non-GMS.
- Biometrik app-lock tanpa tap konfirmasi ekstra; wajah Class 2
  Samsung/Xiaomi memang tidak muncul untuk `BIOMETRIC_STRONG`
  (keputusan keamanan, copy perlu jujur di perangkat).
- Widget foto punya `onRestored`: arsip ID lama dipindah ke ID baru.
- Auto-PiP meng-clamp rasio sama seperti PiP manual.
- `configChanges` mencakup uiMode/fontScale/density/locale agar
  ganti mode gelap/font/bahasa tidak me-recreate dan mengunci ulang.

Hanya bisa dibuktikan perangkat: HyperOS POCO F6 (pin/rotasi widget,
crop wallpaper, PiP, security scan updater, halaman MANAGE_MEDIA),
One UI (Auto Blocker, wajah weak, App languages), Pixel (themed icon,
wajah strong, Advanced Protection), Android 11/12 fisik (picker
fallback, splash, izin lama), SD card, restore antar-perangkat.

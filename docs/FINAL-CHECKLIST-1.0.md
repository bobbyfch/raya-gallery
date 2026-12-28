# Daftar terakhir pra-rilis stable 1.0.0

Basis: Nightly #301 `24b9f1c`, CI #296 hijau, APK 12.289.280 byte.
Status: **[V]** terverifikasi kode/CI · **[D]** vonis perangkat POCO F6 ·
**[S]** sisa diketahui, bukan blocker kecuali Bobby memutuskan lain.

## Fungsi & fitur
- [V] Lima tab Momen/Cari/Album/Kamu/Alat, rak Kamu Semua/Album/Koleksi/Pintar/AI
- [V] Grid, tanggal, filter Semua/Foto/Video/Screenshot, pull-to-refresh
- [V] Viewer foto/video, zoom, filmstrip, favorit, share aman, info & jejak privasi
- [V] Wallpaper pratinjau geser/zoom, target utama/kunci/keduanya, decode terbatas, EXIF
- [D] Wallpaper layar kunci HyperOS tidak ditimpa carousel; tidak crash
- [V] Foto kontak, cetak, kompres, buka dengan aplikasi lain, cover album/koleksi
- [V] SVG tampil vektor di grid/viewer, tanpa script/sumber eksternal
- [D] Ketajaman SVG di POCO F6
- [V] Album perangkat, koleksi, album pintar, Sumber AI otomatis per sumber
- [V] Kenangan, Raya Day exact-date, kalender hari besar, countdown mendatang
- [V] Sampah, arsip, brankas, favorit, widget layar utama
- [V] Editor, kolase, cerita, alat 14 entri berjalur nyata
- [V] Cadangan `.rayabak` AES-256-GCM PBKDF2 600k, impor gabung tanpa menimpa
- [V] Pairing QR dua HP di kode · [D] uji dua perangkat fisik
- [V] Settings 41 baris/5 seksi, semua ber-konsumen, pencarian pengaturan
- [V] Avatar Orang/Pet/foto sendiri, grid 3 sambung, migrasi mode lama aman
- [D] Ganti avatar berulang tanpa crash

## Tampilan, UI, UX
- [V] Header avatar kiri, judul tengah persis, aksi kanan, target 48dp
- [V] Bottom bar flat glass Haze Regular tint standar, tanpa border putih, label 12sp
- [D] Rasa liquid glass di atas foto terang/gelap
- [V] Drawer baris 52dp, toggle tema dipin kiri bawah, deep-link cadangan
- [V] Dialog/dropdown/sheet satu chrome, scrollbar 2dp alpha 0,32
- [V] Ikon token 24/20dp, stroke 2.0, font Cal Sans/Kala, warna publik enam
- [V] Dark/light/AMOLED/kontras tinggi, gerak penuh/ringan/mati
- [V] Sheet ModalBottomSheet standar, dialog satu chrome RayaAlertDialog
- [V] Favorit video ada di bar bawah sama seperti foto
- [V] ShareSheet gagal kini tombol coba tinjau lagi dengan sesi baru
- [V] Pill Cari Momen affordance pencarian cepat, tab Cari tetap pencarian penuh

## Backend & data
- [V] Lokal-first, MediaStore, tanpa cloud, tanpa akun
- [V] Jaringan hanya pembaruan + daftar hari besar (tahun+kode negara)
- [V] Cache hari besar 30 hari, fallback bundel 2026–2027
- [V] Updater Nightly/Release, versionCode kontinu basis 1.0.0
- [V] CI unit test, lint, debug+instrumented APK, bukti lisensi runtime
- [V] 11/12 checker sumber lolos; lisensi APK ditutup CI
- [V] Nol TODO/FIXME/klik kosong di sumber utama

## Security & privasi
- [V] Orang/wajah dihapus total, tidak ada data wajah
- [V] Share grant URI benar, Raya dikeluarkan dari tujuan dirinya
- [V] Guard sampah/hapus id eksternal, guard draft info, consent tidak auto-lanjut
- [V] Brankas, kunci aplikasi, retention glass ClearWhenUnavailable
- [V] Lisensi Apache 2.0, OFL font, MIT Iconoir, AndroidSVG Apache-2.0
- [V] Signing kontinu, APK jauh di bawah batas 25 MB

## Gerbang rilis
- [D] Vonis Bobby build final di POCO F6: dialog Avatar, bottom bar dark/glass,
  wallpaper kunci, SVG, ganti avatar, lima tab
- [ ] Bobby bilang gas rilis
- [ ] Changelog "Belum dirilis" menjadi v1.0.0 bertanggal
- [ ] Tag v1.0.0 di commit Nightly yang disetujui, APK yang sama persis
- [ ] README tautan rilis, verifikasi unduhan publik nama/ukuran/versi/signing

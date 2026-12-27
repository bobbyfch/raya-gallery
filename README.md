<p align="center">
  <img src="docs/assets/social-preview.png" alt="Raya Gallery" width="860">
</p>

# Raya Gallery

Galeri Android pribadi dari Limaraya. Foto dan video tetap di perangkat:
tanpa akun, tanpa iklan, tanpa unggahan ke cloud. Raya menggabungkan galeri,
editor foto bergaya film, kenangan, koleksi, dan alat privasi dalam satu
aplikasi local-first.

[![Android 11+](https://img.shields.io/badge/Android-11%2B-555555?style=flat&logo=android&logoColor=white)](https://github.com/bobbyfch/raya-gallery/releases)
[![Lisensi Apache 2.0](https://img.shields.io/badge/Lisensi-Apache_2.0-555555)](LICENSE)
[![Status build](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml/badge.svg)](https://github.com/bobbyfch/raya-gallery/actions/workflows/ci.yml)

## Unduh

- [Kandidat rilis](https://github.com/bobbyfch/raya-gallery/releases/tag/v0.5.0-rc.2) untuk versi uji yang lebih stabil.
- [Nightly](https://github.com/bobbyfch/raya-gallery/releases/tag/nightly) untuk fitur terbaru.

Butuh Android 11 atau lebih baru. Unduh berkas `.apk` dari bagian Assets,
pasang, lalu ikuti layar sambutan dua langkah (avatar + warna tema, lalu izin): akses foto dan video wajib agar galeri
bisa tampil (boleh semua atau hanya pilihan di Android 14+), sedangkan
lokasi foto dan notifikasi opsional dan bisa dilewati. Raya masih dalam
tahap uji coba, bukan rilis final.

## Sorotan

- **Local-first.** Tidak ada akun dan tidak ada server Raya. Deteksi
  sumber AI berjalan di perangkat. Jaringan hanya untuk cek pembaruan
  dan daftar hari besar Raya Day yang bisa dimatikan; foto dan data
  pengguna tidak dikirim.
- **Foto adalah hero.** Material 3 Expressive penuh, token warna Raya,
  bar bawah rata tepi full-width ala X dengan glass sungguhan (Haze)
  yang mengalah pada foto, mengikuti bahasa pola galeri modern tanpa
  menyalin aset platform lain. Loading memakai bunga Raya warna tema
  aktif.
- **Serba enam.** Tepat enam warna tema dan ikon aplikasi — Nila,
  Lembayung, Kencana, Arunika, Tirta, dan Rimba — serta avatar lima
  member yang dipilih terpisah. Latar avatar mengikuti warna tema aktif;
  foto sendiri juga bisa dipakai.
- **Pengaturan yang masuk akal.** 41 baris dalam lima bagian. Yang benar-benar
  berbeda antar-orang jadi pilihan; sisanya default baik yang diputuskan
  desain, bukan dilempar ke pengguna.

## Fitur

### Momen, album, dan pencarian

- Lima tab tetap: Momen, Cari, Album, Kamu, dan Alat. Bar bawah rata
  tepi full-width ala X dengan glass Haze, tidak melayang.
- Grid kotak, mozaik editorial (foto besar berpindah posisi dan ukuran
  mengikuti aspek foto, diselingi baris tenang), dan rata tepi aspek utuh;
  cubit untuk mengubah kolom,
  tahan-sapu untuk menandai banyak berkas, geser antar-tab, dan kembali
  ke atas dari satu pintasan.
- Kepala tanggal lengkap atau ringkas, pengelompokan foto mirip dan
  burst, sembunyikan screenshot/unduhan dari Momen tanpa menghapus berkas.
- Badge durasi video, favorit, dan sumber AI. Hierarkinya diputuskan
  desain, bukan pengaturan.
- Album perangkat: buat, sematkan, sembunyikan, urutkan, salin atau
  pindahkan isi, kelola folder sesuai izin Android. Album folder,
  koleksi manual, dan album tertaut bisa memakai sampul pilihan dari
  isinya sendiri; bila foto sampul hilang atau bukan anggota lagi,
  sampul kembali otomatis. Album pintar dan Sumber AI selalu sampul
  otomatis perwakilan isi.
- Detail album, koleksi, album pintar, dan sumber AI punya hero kartu
  inset mozaik potongan momen: sampul pilihan jadi potongan utama besar
  ditemani potongan isi lain beda ukuran, judul dan meta di atas scrim
  di dalam kartu, parallax tipis saat scroll, lalu judul besar menyusut
  jadi pil kaca di bar atas. Ketuk potongan membuka foto
  itu; ketuk label sumber AI masuk detailnya dulu, bukan langsung ke
  viewer.
- Pencarian dengan chip cepat pill, filter media, favorit, lokasi, dan
  riwayat dalam kartu grup yang bisa dimatikan atau dihapus. Album pintar
  memakai aturan otomatis dan tag.

### Kamu: koleksi dan sumber AI

- Profil lokal: avatar dan nama tampilan hanya di perangkat ini. Avatar
  kiri atas di Momen, Cari, dan Kamu membuka drawer profil berisi
  Favorit, Brankas, Arsip, Sampah, Kenangan, Cadangan, dan Pengaturan.
  Kartu Avatar tetap di paling atas Pengaturan dan bukan baris
  pengaturan; jumlah baris tetap 41.
- Avatar dan warna tema pilihan terpisah. Lima member Limaraya + Kamu
  untuk foto sendiri; tiap member punya mode Orang, Pet, Tumbuhan (bunga tanpa pot),
  dan Instrumen (alat musik humanified lucu)
  dengan gaya figurine chibi yang sama. Dialog Avatar dan welcome satu
  grid semua tanpa tab: Orang, Pet, Tumbuhan, Instrumen, lalu Kamu; ikon gambar kiri atas untuk foto sendiri. Enam warna tema (Nila, Lembayung, Kencana,
  Arunika, Tirta, Rimba) dipilih sendiri; ikon aplikasi dan bunga loading
  mengikuti warna tema. Ganti ikon diantrekan dan diterapkan saat Raya
  ditinggalkan, supaya aplikasi tidak terlempar keluar. Di welcome warna mengikuti saran avatar sampai
  kamu memilih warna sendiri; di Pengaturan ada aksi "Samakan warna
  dengan avatar" bila mau koheren. Mengganti avatar tidak mengubah
  warna, mengganti warna tidak mengubah avatar.
- Tab Kamu satu permukaan perpustakaan dengan rak garis bawah ala X:
  Semua, Album, Koleksi, Pintar, dan AI. Rak Semua mencampur Sumber AI, koleksi manual, dan album pintar
  tanpa sekat; rak Koleksi menaruh Favorit sebagai koleksi bawaan
  tersemat di depan;
  rak Album memakai daftar album perangkat yang sama dengan tab Album,
  rak AI menampilkan Sumber AI inline. Kartu Sumber AI setinggi kartu
  koleksi lain, dengan lingkaran contoh berkas melayang di kanan.
- Koleksi manual menggabungkan foto pilihan dan tautan album utuh, dengan
  sampul pilihan sendiri, kategori, sematan, deskripsi, dan kurasi.
- Album pintar berisi hasil aturan yang selalu segar mengikuti galeri.
- **Sumber AI:** media berlabel AI dari metadata dan petunjuk nama berkas
  dikelompokkan otomatis. Label adalah indikasi metadata, bukan bukti
  keaslian.
- Pengelompokan otomatis berjalan di belakang layar, bisa dijeda secara
  persisten, dan bisa dimatikan dari pengaturan tanpa menghapus hasil
  yang sudah ada. Satu antrean yang sama mengindeks Sumber AI, warna
  dominan, duplikat, foto mirip, kemungkinan buram, dan detail EXIF
  (kamera, ada/tidak lokasi, HDR) dari thumbnail kecil dan header berkas.
  Koordinat lokasi tidak disimpan; album tersembunyi, arsip, sampah, dan
  brankas dikecualikan.
- **Bersih-bersih:** duplikat persis, foto mirip, mungkin buram,
  screenshot, dan berkas besar ditinjau berkelompok dengan pilihan yang
  disimpan dan perkiraan ruang salinan ekstra. Tidak ada hapus otomatis;
  penghapusan selalu konfirmasi lalu pindah ke Sampah. Hasil bisa disimpan
  sebagai koleksi.
- **Cari warna & album pintar:** chip warna dominan di pencarian, plus
  aturan yang bisa digabung seperti `color:blue`, `camera:Pixel`,
  `location:yes`, `time:night`, `orientation:portrait`, `ratio:pano`,
  `hdr:yes`, `duration:long`, dan `quality:blurry`. Aturan yang sama bisa
  disimpan sebagai album pintar.

### Kenangan dan karya

- Kenangan berkartu mosaik dengan judul, tanggal, dan jumlah di atas
  gradasi foto plus tombol putar melayang; kalender visual, kapsul waktu,
  rangkuman, dan jurnal.
- **Raya Day:** hari besar Indonesia tampil di Kenangan pada tanggalnya
  bersama foto hari itu dan tahun-tahun sebelumnya. Daftar tahun berjalan
  dan berikutnya dimuat otomatis dari Nager.Date tanpa kunci API, disimpan
  di perangkat, dan tetap tersedia offline dari data bawaan 2026–2027.
  Permintaan hanya berisi tahun dan kode negara `ID`; foto dan data
  pengguna tidak dikirim. Muat otomatis bisa dimatikan, dan tanggal khusus
  bisa ditambah sendiri. Cuti bersama tidak termasuk daftar otomatis.
- Slideshow, kolase, photostrip, kartu foto, zine, paket kenangan ZIP,
  dan Story/Reels 15, 30, atau 60 detik dari satu pilihan media.
- Widget foto dengan beberapa bentuk, pilihan banyak foto atau album,
  slideshow, dan pintasan alat.

### Editor foto

- Camera Lab: lebih dari 100 gaya film, kamera digital retro, flagship,
  kota, dan cinema, dengan saran warna mengikuti foto.
- Auto Enhance, exposure, highlight, shadow, kontras, white balance,
  HSL, kurva RGB, dan split tone.
- Crop rasio dan bebas dengan pegangan sudut/sisi, rotate, flip,
  perspektif, dan fit.
- Grain, halation, glow, light leak, vignette, fade, sharpening,
  bingkai, dan cap tanggal.
- Impor/ekspor LUT 3D `.cube`, resep tersimpan, salin-tempel warna ke
  banyak foto lewat antrean yang bisa dipantau dan dihentikan.
- Before/after, undo/redo, draft, dan versi edit. Hasil disimpan sebagai
  salinan; foto asli tidak ditimpa. RAW dibuka sejauh decoder perangkat
  mendukungnya.

### Video dan media bergerak

- Pemutar layar penuh dengan gestur volume/kecerahan, seek berpratinjau,
  kecepatan, mute, loop, dan picture-in-picture.
- Subtitle dari trek atau berkas yang didukung perangkat.
- Trim, mute, simpan frame sebagai foto, ekspor MP4, dan ekstrak audio.
- GIF/WebP animasi, HDR, dan video resolusi tinggi mengikuti dukungan HP.

### Alat

- Rapikan, Studio, Privasi, dan Ubah file dalam satu tab Alat. Studio
  memuat Kolase, Cerita, dan Kenangan; Privasi memuat Cek privasi,
  Sensor foto, dan Brankas.
- Kompres dan konversi foto/video, ubah ukuran, ganti nama massal dengan
  pratinjau, sambung screenshot panjang, dan sensor foto dengan hitam,
  blur, atau mozaik.
- Temukan duplikat, foto serupa, berkas besar, dan tumpukan foto;
  saran penggabungan folder.
- Saran wallpaper layar utama dan layar kunci dengan pratinjau crop dan
  pemilih wallpaper bawaan Android.

### Privasi dan berkas

- Brankas dan kunci galeri dengan PIN atau biometrik; screenshot Brankas
  selalu diblokir, blokir seluruh aplikasi bisa dipilih.
- Sampah dan Arsip: pulihkan atau hapus permanen dengan konfirmasi.
  Izin kelola media opsional agar Android tidak bertanya berulang kali.
- Cek privasi untuk lokasi GPS, identitas kamera, metadata, dan jejak
  aplikasi. Bersihkan metadata menghasilkan salinan JPEG, PNG, atau WebP
  yang diperiksa sebelum disimpan.
- Bagikan aman (Void) membersihkan GPS, EXIF perangkat, XMP/IPTC, label
  AI, dan nama berkas sebagai satu paket, tidak pernah setengah aman.
  Mode asli tetap tersedia dengan peringatan GPS.
- Buka dan terima berbagi dari aplikasi lain; akses media penuh atau
  hanya foto terpilih sama-sama dihormati.
- Cadangan lokal terenkripsi kata sandi (`.rayabak`) untuk koleksi, album
  pintar dan profil, dengan pratinjau saat impor.
  Berkas foto tidak ikut dan tidak ada cloud.
- Pasangkan HP: transfer foto antar-HP lewat QR dan jaringan lokal
  terenkripsi, penerima menyetujui daftar berkas, hasil masuk album
  Raya Masuk.

## Pengaturan, izin, dan notifikasi

Pengaturan berisi 41 baris: Tampilan; Viewer & gerak; Privasi & berbagi;
Koleksi & hapus; Perangkat & tentang. Di antaranya bahasa Indonesia/
Inggris, tema terang/gelap/AMOLED/sistem, enam warna dan ikon, jenis
huruf Raya atau sistem, gerak antarmuka, ketuk dua kali, filmstrip,
GIF di grid, mode grid dan kolom di sheet Tampilan Momen, blokir screenshot, Kenangan, riwayat pencarian, serta cek
dan notifikasi pembaruan. Cadangan `.rayabak` menutup kebutuhan pindah
perangkat.

Izin diminta dengan penjelasan sebelum dialog sistem. Foto dan video
wajib; lokasi foto membaca GPS yang tersimpan di dalam foto, bukan lokasi
sekarang; notifikasi untuk progres dan kabar pembaruan. Keduanya opsional.

Notifikasi senyap dan terpisah per kategori, bisa diatur di pengaturan
sistem: progres pengelompokan otomatis dengan tombol Jeda/Lanjutkan,
operasi salin/pindah yang lama dengan progres dan tombol Berhenti
(operasi kecil dan cepat tidak memunculkan apa-apa), dan pembaruan
tersedia sekali per versi.

Pembaruan mengikuti kanal build yang terpasang: Nightly menerima Nightly,
kandidat rilis menerima kandidat rilis lalu Release sesudahnya, Release
menerima Release. Cek otomatis saat membuka aplikasi bisa dimatikan; cek
manual selalu tersedia.

Cek pembaruan tidak memakai GitHub API dan tidak membawa token: aplikasi
mengunduh berkas tetap `update.json` dari aset rilis kanalmu
(`releases/download/nightly/update.json` untuk Nightly,
`releases/latest/download/update.json` untuk Release). Untuk kandidat
rilis, tag tetap `rc` hanya berisi `update.json` penunjuk ke APK di rilis
RC bernomor terbaru, atau ke Release sesudahnya; APK tidak diduplikat di
sana dan tidak perlu diunduh manual dari tag `rc`. Manifest memuat tag,
judul, catatan ringkas, nama dan URL APK, ukuran, SHA-256, waktu unggah,
dan kanal. Sebelum memasang, Raya memverifikasi URL repo ini, ukuran,
SHA-256, package, versionCode yang lebih baru, dan sertifikat penandatangan
yang sama. Rilis lama yang belum punya `update.json` dilaporkan apa adanya
sebagai info pembaruan belum tersedia; buka GitHub Releases untuk cek manual.

## Bangun dari sumber

Butuh JDK 21 dan Android SDK sesuai [panduan pengembang](docs/DEVELOPMENT.md).

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Kotlin dan Jetpack Compose dengan Material 3 Expressive, Haze untuk
glass bar bawah, Media3 untuk video, Coil
untuk thumbnail, dan DataStore untuk pengaturan. CI menjalankan test,
lint, dan build; Nightly
ditandatangani dan diterbitkan lewat GitHub Actions.

## Batasan jujur

- Raya masih kandidat rilis. Perilaku di banyak merek dan versi Android
  belum teruji perangkat satu per satu; matriks kompatibilitas ada di
  [docs/ANDROID-SUPPORT.md](docs/ANDROID-SUPPORT.md).
- Tidak ada sinkronisasi cloud, akun, peta di dalam aplikasi, atau
  pencarian teks di dalam foto (OCR).
- RAW, HDR, subtitle, dan ikon launcher mengikuti kemampuan perangkat.
- Label sumber AI berasal dari metadata dan nama berkas; bukan bukti
  sebuah foto dibuat AI atau asli.
- Transfer pasangan dua HP dan sebagian alur ekspor/impor masih menunggu
  vonis perangkat nyata yang lebih luas.

## Dokumen dan lisensi

[Yang baru](docs/CHANGELOG.md) · [Panduan editor](docs/EDITOR.md) ·
[Pengaturan](docs/SETTINGS-AUDIT.md) · [Kompatibilitas](docs/QA.md) ·
[Kontribusi](CONTRIBUTING.md)

Kode Raya berlisensi [Apache-2.0](LICENSE). Aset dan komponen pihak
ketiga memakai [lisensi masing-masing](docs/ABOUT-CONTENT.md).

**Raya Gallery** · [Bobby Fajar Christian](https://github.com/bobbyfch) ·
[Limaraya](https://limaraya.com)

# Changelog

Catatan perubahan tiap versi, ditulis buat pengguna. Deskripsi rilis di
GitHub diambil otomatis dari bagian versi yang bersangkutan di file ini.

## v0.3.1 — lebih cepat, lebih rapi

- Pratinjau pengaturan langsung: setiap pengaturan tampilan sekarang
  kelihatan hasilnya saat itu juga selagi kamu mengubahnya, termasuk
  slider.
- Galeri lebih ngebut: thumbnail dimuat seukuran kotaknya, refresh
  tidak lagi bikin posisi scroll loncat, dan ada tarik-untuk-refresh.
- 39 bug diperbaiki dari audit menyeluruh, termasuk foto kecil yang
  salah terdeteksi duplikat, jalur Share Aman yang bisa kehabisan
  memori, dan beberapa kasus tepi di brankas.
- Ukuran aplikasi tetap kecil: di bawah 5 MB.

## v0.3.0 — pengaturan lengkap, brankas, Share Aman+

- Pengaturan naik kelas: berkelompok, bisa dicari, bisa direset per
  bagian, dan bisa diekspor/diimpor sebagai file JSON lokal.
- Brankas terenkripsi dengan PIN dan sidik jari, layar tidak bisa
  di-screenshot, dan bisa diekspor/diimpor sebagai file `.rayavault`.
- Share Aman+: mode resize / kompres ulang / konversi format sebelum
  berbagi, plus dasbor privasi lokal.
- Tag, rating bintang, caption, album pintar, arsip, ganti nama,
  pindah/salin antaralbum.
- Alat bersih-bersih: duplikat persis, foto mirip, screenshot lama,
  file terbesar. Kenangan, slideshow, dan kolase.
- Bisa membuka foto/video dari aplikasi lain.

## v0.2.0 — dibangun ulang jadi modern

- Tampilan Material 3 Expressive yang segar, navigasi modern, dan
  dukungan Android 16.
- Penampil foto dengan transisi halus, gestur kembali prediktif,
  geser turun untuk menutup, dan seleksi banyak foto yang enak.
- Share Aman: deteksi jejak tersembunyi di foto (lokasi GPS, data
  EXIF/XMP/IPTC, label AI) secara lokal, mode Asli/Aman, dan hasil
  bersihnya diverifikasi ulang sebelum dibagikan.
- Pencarian lokal pakai bahasa sehari-hari, tema termasuk AMOLED,
  ikon bunga Limaraya.
- Tanpa izin internet sama sekali, terverifikasi di APK-nya.

## v0.1.0 — rilis pertama

- Linimasa, album, penampil foto cubit-zoom, video, berbagi, favorit,
  sampah, info EXIF, pencarian nama file. Ditulis dari nol, bukan fork.
- Catatan: v0.1.0 ditandatangani kunci debug yang sudah tidak ada,
  jadi harus di-uninstall sekali sebelum memasang v0.2.0 atau lebih
  baru. Semua rilis sejak v0.2.0 memakai satu kunci yang sama dan
  bisa update langsung menimpa versi sebelumnya.

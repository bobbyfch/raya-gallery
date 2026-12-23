# Raya — Merayakan hidup

Raya adalah galeri lokal. **Lihat, kenang, berkarya, rayakan.** Empat tab (Momen, Album, Kamu, Alat) tetap dapat diurutkan. Tidak ada akun, iklan, unggah media, atau model AI besar.

## Pengalaman terpadu
- **Momen:** grid cepat, pengelompokan dan tumpukan, akses tanggal, Momen terkait, filter, posisi dan gesture konsisten.
- **Kenangan:** satu halaman; kilas balik, hari istimewa, perjalanan, recap, kalender hidup, ruang tenang dan kapsul waktu. Pintasan Momen bisa dimatikan.
- **Koleksi:** folder plus media sebagai referensi, cerita, kategori, sampul, kurasi, inspirasi, orang tersayang, kotak nanti; penyimpanan metadata tanpa memindahkan file.
- **Studio:** editor dan LUT, variasi/resep, kolase, kartu, zine, buku perjalanan, film singkat dan recap. Pakai renderer yang sudah ada, bukan editor kedua.
- **Hadir & berbagi:** tayangan pribadi, mode keluarga, widget pilihan, paket cerita, ekspor/restore portabel.
- **Alat:** hanya manipulasi, kreasi, organisasi dan privasi yang benar-benar berguna; tidak menduplikasi halaman Kamu.

## Quality gates
- Selesaikan gesture dan anchor dulu. Android Back harus tetap native, batal tidak mengubah state, swipe tab tidak mengambil alih edge Android/marking/scroll/pinch/karusel.
- Pertahankan izin parsial, Vault, Archive, Trash, dan hidden scope. Kenangan memakai tanggal sebenarnya; perkiraan, tanggal impor, dan lokasi manual harus ditandai. Tidak ada GPS palsu.
- Hindari pengambilan metadata massal saat startup. Pemrosesan latar harus dapat dibatalkan, terbatas, serta mengutamakan scrolling.
- 8 MiB target ringan, 12 MB batas signed universal APK. Pertumbuhan harus memiliki alasan; report size per komponen dan benchmark skala. Tidak ada dependency baru tanpa manfaat terbukti.
- Uji fungsi, keamanan data dan UI pada HP kecil, tablet, landscape, font besar, light/dark/AMOLED, reduced motion. Pengujian emulator tidak menggantikan perangkat nyata.
- Kembangkan fungsi dalam vertical slice, bukan menu placeholder. Changelog menggambarkan fungsi yang telah tersedia; bagian roadmap bukan klaim shipping.

## Urutan
P0 gesture, performa dan state; P1 Kenangan & lompat tanggal; P2 konteks, koleksi dan metadata; P3 karya dan ekspor; P4 pengalaman opsional (widget, kapsul waktu, ulangi momen, kartu/photobook, audio, QR/cetak jika terbukti layak). Prioritas tetap pengalaman inti, bukan banyaknya fitur.

## Batch integrasi 23 Desember
Kandidat pertama meliputi perbaikan predictive back/anchor, swipe tab, kalender visual dan tumpukan manual, Kenangan 1/3 bulan/perjalanan berlabel/recap, filter nostalgia, koleksi bercerita/backup, Momen terkait/metadata manual, resep portabel, slideshow video, film foto, kartu foto, kapsul waktu lokal dan resume video opt-in. Fungsi baru harus melalui CI sebelum Nightly. Pengujian perangkat nyata (termasuk gesture cancel, video playback/export dan 100k media) tetap wajib sebelum Stable.

Batch kedua: rangkuman tahunan, ulang tahun/tanggal istimewa lokal tanpa alarm, Photo Walk, studio karya terpadu (kartu, jurnal JPEG ZIP, film satu foto per hari), variasi edit virtual, audio impor lokal, widget foto statis opt-in, wallpaper melalui Android, paket koleksi dengan mode privasi. Semua perlu lulus CI dan QA perangkat.

Batch ketiga: kurasi foto keep/skip, undo, nama koleksi, tanpa memindahkan atau menghapus berkas.

Batch berikutnya: Video Maker vertikal dengan pemilihan dan durasi otomatis, audio lokal opsional dan pratinjau MP4 aktual. Beat-sync belum tervalidasi.

Masih terbuka: peta offline dengan lokasi terverifikasi; widget rotasi otomatis; rekaman audio langsung; buku cetak profesional; klip video harian; QR recipe; kamera dengan overlay pengambilan ulang. Tidak ada placeholder atau klaim sudah tersedia.

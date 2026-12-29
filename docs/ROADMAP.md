# Raya — Merayakan hidup

Raya adalah galeri lokal. **Lihat, kenang, berkarya, rayakan.** Lima tab
(Momen, Cari, Album, Kamu, Alat). Koleksi berada di Kamu. Tidak ada akun, iklan, unggah
media, atau model AI besar.

Dokumen ini arah, bukan janji rilis. Fungsi yang sudah tersedia dicatat di
[CHANGELOG.md](CHANGELOG.md); yang tertulis di sini bisa berubah, tertunda,
atau tidak jadi dibangun.

## Arah pengalaman

- **Momen:** grid cepat, pengelompokan dan tumpukan, akses tanggal, filter,
  serta posisi dan gesture yang konsisten.
- **Kenangan:** kilas balik, hari istimewa, perjalanan, rangkuman, kalender
  visual, dan kapsul waktu dalam satu halaman yang tenang.
- **Koleksi:** folder dan media sebagai referensi, cerita, kategori, sampul,
  dan kurasi, tanpa memindahkan berkas.
- **Studio:** editor dan LUT, variasi dan resep, kolase, kartu, zine, dan
  film singkat, memakai renderer yang sudah ada.
- **Hadir & berbagi:** tayangan pribadi, widget pilihan, paket cerita, dan
  ekspor/restore portabel.
- **Alat:** hanya manipulasi, kreasi, organisasi, dan privasi yang
  benar-benar berguna; tidak menduplikasi halaman Kamu.

## Prinsip kualitas

- Gesture dan anchor diselesaikan dulu. Android Back tetap native, batal
  tidak mengubah state, dan swipe tab tidak mengambil alih edge Android,
  marking, scroll, pinch, atau karusel.
- Izin parsial, Vault, Archive, Trash, dan ruang tersembunyi dihormati.
  Kenangan memakai tanggal sebenarnya; perkiraan dan lokasi manual ditandai.
  Tidak ada GPS palsu.
- Tidak ada pengambilan metadata massal saat startup. Pemrosesan latar bisa
  dibatalkan, terbatas, dan mengutamakan scrolling.
- Aplikasi dijaga ringan; pertumbuhan ukuran harus punya alasan, dan
  dependency baru harus terbukti manfaatnya.
- Fungsi, keamanan data, dan UI diuji di HP kecil, tablet, landscape, font
  besar, light/dark/AMOLED, dan reduced motion. Pengujian emulator tidak
  menggantikan perangkat nyata.
- Fungsi dikembangkan sebagai irisan vertikal yang utuh, bukan menu
  placeholder.

## Area eksplorasi

- Kurasi foto keep/skip dan cerita koleksi yang lebih kaya.
- Rangkuman tahunan dan hari istimewa lokal tanpa alarm.
- Karya cetak dan paket cerita yang siap dibagikan.
- Peta offline dengan lokasi terverifikasi, widget yang berganti otomatis,
  dan rekaman audio langsung, bila terbukti layak dan tetap lokal.

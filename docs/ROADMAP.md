# Raya — Merayakan hidup

Raya adalah galeri lokal. **Lihat, kenang, berkarya, rayakan.** Empat tab (Momen, Album, Kamu, Alat) urutannya tetap; tahan-geser untuk berpindah tab. Tidak ada akun, iklan, unggah media, atau model AI besar.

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
- Batas signed universal APK 25 MB (APK Nightly terukur 18,3 MB (dex ±9,1 MB, model wajah terbundel ±4,0 MB, native lib, lisensi runtime ±0,95 MB); batas 25 MB). Pertumbuhan harus memiliki alasan; report size per komponen dan benchmark skala. Tidak ada dependency baru tanpa manfaat terbukti.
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


## Next visual batch — 23 December, 16:25 WIB

Execution after the current RC2 audit fixes are verified. Do not claim these as shipped.

- Screenshot stitching: replace the initial blank sheet/external-first flow with an in-app media picker prefiltered to screenshots; photo and album tabs, sticky selection preview and order, explicit optional file browser for externally granted inputs only. Reuse the same selection component for Collage (still photos, minimum two, cap nine).
- Moments: add a discreet scroll-to-top icon only after substantial downward scrolling; cancel on interaction and honor reduced/off motion. Preserve grid anchors, selection and header behavior.
- Memories: simplify yearly recap copy and title/count hierarchy, visually distinct Raya Day and Time Capsule icons, compact meaningful actions, consistent capsule form (labels, date, media picker, primary save, dismissal), no duplicated filler.
- Moments options: intentional compact sort/group controls with distinct selected state and consistent iconography; maintain all toggles, responsive wrapping and accessible scroll.
- Slideshow: single obvious primary play/pause affordance; remove redundant “paused, tap to continue” copy and avoid exposing long filename as main story title. Preserve accessibility semantics, progress, previous/next and settings.
- You: collection empty state is not an active card; use a neutral section-level visual and existing clear add action.
- Popup audit: align row icons, checkmarks and text, readable wrap/insets; explicit unchecked icon or status where meaningful; consistent empty, loading/error, disabled states. Do not add icons without a semantic function.
- Verify all screenshots and flows with synthetic media, 320/390dp, landscape and tablet, ID/EN, light/dark/OLED, large font, reduced motion, TalkBack and selection/permissions. No personal media in test artifacts.

<!-- Sapuan konsistensi docs: 26 Des 2026 (cap APK, urutan tab). -->

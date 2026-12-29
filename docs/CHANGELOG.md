# Yang baru di Raya Gallery

## Belum dirilis

- Pilihan tahan-geser berhenti jika foto awal berubah saat galeri diperbarui. TalkBack menyebut status pilihan dan durasi video.
- Subtitle mengikuti video yang membuka pemilih. Tombol jeda tetap tersedia saat video menunggu data.
- Editor menghindari penyimpanan ganda dan membatalkan salinan jika penulisan metadata gagal. Berbagi Aman membersihkan salinan yang gagal dan menjaga berkas bernama sama.
- Pasangkan HP menampilkan daftar berkas dan ukuran sebelum diterima. Pembatalan menutup koneksi. Hasil baru dihitung setelah Android menerbitkan berkas.
- Detail foto menunjukkan dasar label AI. Tanda tangan Content Credentials belum diverifikasi. Gambar algoritmik biasa tidak lagi otomatis diberi label AI.

- 🛡️ Sisir total lanjutan: guard sampah/hapus eksternal, guard draft info, ikon viewer satu token, scrollbar sheet satu anatomi.
- 🔍 Audit menyeluruh semua halaman dan flyout: toggle tema drawer nempel kiri bawah, ikon satu token, label bar 12sp, copy privasi akurat, wallpaper/cetak menghormati orientasi EXIF.
- ✨ Liquid glass bar bawah memakai nilai standar Haze Regular dengan tint rendah, tanpa border putih.
- 🖼️ Pratinjau wallpaper bisa digeser dan di-zoom sebelum pasang; pemasangan decode terbatas agar tidak crash di OEM. Scrollbar popup/dropdown lebih halus dan konsisten, dialog Avatar muat tanpa scroll.
- 🌑 Bar bawah mode gelap kini sepekat top bar, tidak lagi abu terang tembus foto.
- 👤 Dialog Avatar: grid 3 per baris disambung tanpa label kategori; foto sendiri jadi sel lingkaran di dalam grid.
- 🧩 Berkas SVG kini tampil sebagai gambar vektor tajam di grid dan viewer (AndroidSVG, tanpa script/resource eksternal), bukan tile ekstensi.
- 🖨️ Menu foto dilengkapi standar galeri: Jadikan foto kontak dan Cetak, di samping wallpaper bertujuan eksplisit.
- 🖼️ Wallpaper kini bertanya tujuan: Layar utama, Layar kunci, Layar utama dan kunci (dipasang langsung lewat flag resmi WallpaperManager agar pilihan ditepati di semua skin termasuk HyperOS), atau Potong di pemilih sistem. Saran wallpaper di Alat menghormati tujuan terpilih yang sama.
- 🌸 Dialog Avatar disederhanakan: grid Orang + Pet saja berlima + Kamu tanpa tab, ikon gambar kiri atas untuk foto sendiri, pratinjau aktif tidak lagi kepotong, mode lama Tumbuhan/Instrumen dimigrasikan aman ke Orang, dan jalur simpan/batal avatar diperkeras anti-crash.
- 📅 Raya Day diperbaiki logikanya: hari besar yang belum terjadi tidak lagi dikategorikan punya foto (sebelumnya foto tanggal sama tahun lalu ikut terhitung), daftar dipisah Hari besar terakhir (foto tanggal persis) dan Akan datang (hitung mundur, tanpa aksi), hari besar dimuat untuk semua tahun foto sampai tahun depan, dan ada kalender bulan dengan penanda hari besar + foto.
- ⚙️ Audit total Pengaturan: Cadangan dan pairing di drawer kini langsung membuka seksi Perangkat & tentang (bukan akar Pengaturan), kiri bawah drawer ada tombol Terang/Gelap ala X, Pengaturan punya pencarian baris, field mati updateChannel dibuang (kanal diturunkan dari versi), dan padding liar dirapikan ke skala.
- 🌿 Dialog Avatar didesain ulang anatomi picker kekinian: pratinjau besar di tengah, chip koleksi Orang/Pet/Tumbuhan menukar satu grid lima member sebaris (tidak lagi gulir 3+2 menggantung), baris Kamu + Pakai foto saya sejajar, dan Samakan warna jadi baris switch berkonteks. Basis versi naik ke 1.0.0 untuk persiapan rilis stable; checklist di docs/RELEASE-1.0.md.
- 🌸 Karakter Raya diperkuat: bunga lima kelopak menemani judul tengah semua halaman dan kepala tanggal, pesan keadaan kosong memakai Newsreader italic, dan pill tab aktif memakai biru Kala (primaryContainer) bukan abu generik.
- 🧹 Teks ga penting dibuang (subjudul Avatar X, Profil lokal, catatan perangkat di dialog avatar), pilihan huruf di Pengaturan bernama Cal Sans, dan bar aksi seleksi kini opak: sebelumnya glass tanpa sumber blur di rute detail jadi transparan total dan label aksi hilang di atas foto.
- 🎨 Token disamakan ke Kala (kala.limaraya.com): huruf isi kini Cal Sans Text UI 400-700 dan aksen italic Newsreader menggantikan font sistem/Fraunces, judul tetap Cal Sans; netral mengikuti ramp Kertas tinta persis; ikon digemukkan stroke 1,5 ke 2,0 dan ukuran baku 22 ke 24dp; skala spacing dikunci kelipatan 4 (margin 16, antar-blok 8, antar-section 24).
- 🧭 IA digabung ala X: Cari jadi tab bawah kelima (Momen, Cari, Album, Kamu, Alat; urutan kustom lama menyisipkan Cari sesudah Momen), tab Kamu jadi satu permukaan perpustakaan dengan rak garis bawah Semua / Album / Koleksi / Pintar / AI, Favorit tampil sebagai koleksi bawaan tersemat, dan avatar kiri atas membuka drawer profil berisi Favorit, Brankas, Arsip, Sampah, Kenangan, Cadangan, dan Pengaturan. Alat dirapikan jadi Rapikan, Studio (termasuk Kenangan), Privasi (termasuk Brankas), dan Ubah file. Pencarian bisa disimpan langsung jadi album pintar.
- 🧭 Bahasa visual pindah dari dock kapsul melayang ala Apple/Telegram ke Material 3 Expressive penuh dengan anatomi X: bar bawah rata tepi full-width (tidak melayang), garis rambut di atasnya, indikator pill 56x32 + ikon terisi untuk tab aktif, judul halaman persis di tengah dengan avatar kiri dan aksi kanan, dan glass sungguhan dari Haze 2.3.0 mode Performance di atas konten tab utama. Scrub tahan-geser antar-tab, morph seleksi satu bar, label tab, dan target sentuh besar tetap. Kontras tinggi memakai permukaan opak tanpa glass. MotionScheme expressive hanya saat gerak Penuh; Ringan/Mati dan reduce-motion sistem memakai standard.
- 🌿 Dialog Avatar dirapikan jadi satu halaman tanpa tab: pratinjau hidup, seksi Orang, Pet, Tumbuhan, dan Punyamu sendiri (Kamu + unggah foto) dalam satu alur, lalu nama dan Samakan warna; Simpan/Batal berlaku untuk semua perubahan. Welcome memakai bahasa yang sama. Avatar Tumbuhan dibuat ulang sebagai karakter tanaman pot asli berwajah lucu (mawar, bunga matahari, peony, hydrangea, sukulen) dengan ciri dan warna tiap member, bukan manusia berdaun.
- 🖼️ Hero detail kini kartu inset berbingkai radius besar dengan judul, chip jenis, dan meta di atas scrim di dalam kartu, jelas berbeda dari grid rapat tepi di bawahnya. Pil Pilih/Selesai teksnya tengah persis.

- 🎉 **Raya Day** kini memuat hari besar Indonesia otomatis untuk tahun berjalan dan berikutnya dari Nager.Date tanpa kunci API. Hasilnya disimpan di perangkat, data bawaan 2026–2027 menjadi cadangan offline, muat otomatis bisa dimatikan, dan tanggal khusus tetap bisa ditambah sendiri. Permintaan hanya berisi tahun dan kode negara; foto dan data pengguna tidak dikirim. Hari besar tampil di Kenangan pada tanggalnya bersama foto hari itu dan tahun sebelumnya. Cuti bersama tidak termasuk daftar otomatis.
- 🧭 Poles menyeluruh dari tangkapan layar Nightly: bar atas Album, Kamu, Alat, dan Kenangan memakai bahasa yang sama; menu konteks ikonnya di kiri dengan makna yang benar; segmented, chip, pencarian, tombol utama/sekunder, header sheet, keadaan kosong, kartu pintasan/alat, dan caption kartu kini satu komponen bersama dengan radius kapsul setengah tinggi dan target sentuh minimal 48dp. Pemilih kolase, wallpaper, Konversi, Ekstrak audio, Bagikan, Pengaturan, dan kolase memakai bahasa kontrol yang sama; kartu Sumber AI tidak lagi mengulang angka dan ikon sparkle.

## v0.5.0-rc.2 — Kandidat rilis kedua

- 🖼️ Hero detail album, koleksi, album pintar, dan sumber AI kini mozaik potongan momen: sampul pilihan jadi potongan utama besar dengan 2–4 potongan isi lain beda ukuran, parallax beda kecepatan yang tipis, aksen permukaan mengikuti sampul, dan judul besar menyusut jadi pil kaca saat hero lewat. Ketuk potongan membuka foto itu. Ken Burns sangat halus hanya di potongan utama saat gerak penuh dan diam.

- ✨ Fitur smart tanpa model besar: satu indeks otomatis di perangkat untuk warna dominan, duplikat persis, foto mirip, kemungkinan buram, dan detail EXIF. Bersih-bersih meninjau berkelompok tanpa hapus otomatis dan hasilnya bisa jadi koleksi; pencarian punya chip warna; album pintar bisa memakai aturan warna/kamera/lokasi/malam/orientasi/rasio/HDR/video panjang/buram yang digabung bebas. Jeda persisten dan saklar Pengelompokan otomatis berlaku untuk semuanya.

- 🧹 Pengelompokan wajah (Orang) dihapus seluruhnya: tidak bisa dimulai dengan andal di perangkat nyata, jadi kartu, sheet, model, dan runtime-nya dibuang, data wajah lama dibersihkan, dan cadangan lama tetap bisa diimpor. Sumber AI tetap otomatis. Hero detail album/koleksi kini lebih ramping dengan judul dan meta yang bernapas.

- 🍎 Bahasa visual diselaraskan ke pola galeri Apple Photos tanpa menyalin asetnya: chrome translusen di atas konten, dock bawah kapsul melayang, filter Momen dan mode avatar segmented pill, kolom pencarian pill terisi, tanda seleksi lingkaran di pojok kanan bawah foto, radius kartu satu keluarga. Identitas Raya tetap: bunga, enam warna tema, avatar figurine, tab dan istilah Indonesia; Android tetap Android.

- 🍎 Pola interaksi menyusul bahasa visualnya: chip pencarian cepat pill terisi dan riwayat dalam kartu grup, keadaan kosong satu gaya di semua permukaan, tab editor pill (bukan garis bawah) dengan tombol Ekspor terisi, kartu Kenangan mosaik bergradasi dengan judul di atas foto dan tombol putar melayang, sheet info berkepala tanggal besar dengan EXIF tiga kolom, detail album ber-overlay melayang (kembali, Pilih, menu) dengan judul hanya di hero, seleksi massal ber-X lingkaran dan sheet aksi kartu grup dengan Batal terpisah, sheet utama satu permukaan dan radius, konfirmasi hapus permanen jadi action sheet, dan semua menu overflow kini titik tiga horizontal.
- 🎨 Mengganti ikon aplikasi kini diantrekan dan baru diterapkan saat kamu meninggalkan Raya, jadi aplikasi tidak lagi terlempar keluar di tengah pemakaian; pilihan terakhir yang menang dan tampilan Pengaturan langsung menunjukkan pilihanmu. Enam warna tema bernama Nila, Lembayung, Kencana, Arunika, Tirta, dan Rimba.

- 🌸 Avatar kini figurine chibi satu gaya untuk semua: lima member Limaraya dalam mode Orang, Pet, dan Tumbuhan (tanaman pot setema tiap member), bust se-dada dengan framing konsisten di lingkaran. Lingkaran Kamu bunga Raya lima kelopak versi figurine 3D sekeluarga avatar.
- 🎨 Avatar dan warna tema dipisah: mengganti avatar tidak mengubah warna/ikon, mengganti warna tidak mengubah avatar. Di welcome warna mengikuti saran avatar sampai kamu memilih warna sendiri; di Pengaturan ada "Samakan warna dengan avatar". Ikon dan bunga loading mengikuti warna tema.

- ▦ Tampilan Momen lebih ringkas dan kini rumahnya mode grid: Grid kotak, Mozaik, atau Rata tepi (aspek utuh) dengan pratinjau mini, plus kolom 2–6, di samping urutan, pengelompokan, dan Lompat ke tanggal. Pinch di grid mengubah kolom yang sama. Baris Kolom Momen dan Layout grid di Pengaturan dihapus karena dobel; pengaturan jadi 41 baris. Nilai lama tetap terbaca.

- 🧩 Mozaik editorial tidak lagi sekadar membesarkan foto pertama tiap blok: foto besar berpindah posisi, ukurannya mengikuti aspek foto (lebar, tinggi, atau kotak), diselingi baris tenang, dan tiap hari membuka ritme yang berbeda. Urutan kronologis tetap, grup kecil tidak dipaksa punya foto besar.
- 👥 Koleksi kini satu section utuh di tab Kamu: Orang, Sumber AI, koleksi manual (termasuk album tertaut), dan album pintar bercampur tanpa sekat. Album pintar cukup badge di kartunya, bukan bagian sendiri.
- 🫧 Kartu Orang dan Sumber AI setinggi kartu koleksi lain: lingkaran-lingkaran melayang tumpang tindih di kanan (wajah orang teratas / contoh berkas berlabel AI), angka dan meta jujur di kiri, termasuk keadaan belum aktif, memindai, dan dijeda.
- 🖼️ Ketuk orang atau label Sumber AI kini masuk detail koleksi dengan hero dan grid, sama seperti album. Viewer hanya terbuka dari foto di grid atau sampul. Nama, gabung, dan sembunyikan orang tetap ada di menu detail.
- 👤 Profil pindah ke Pengaturan: header avatar besar di tab Kamu dihapus, kanan atas Kamu kini avatar kecil berlencana gerigi sebagai pintu Pengaturan. Kartu Avatar ada di paling atas Pengaturan. Kartu itu bukan baris pengaturan; jumlah baris tetap 41.
- 🎭 Welcome jadi dua langkah: avatar + warna tema dulu seperti memilih karakter (semua terbuka, mode Orang/Pet/Tumbuhan, pratinjau hidup, bunga mekar sekali, getaran ringan), lalu ledger izin. Default avatar bawaan + warna Nila. Pengguna lama tidak disambut ulang dan avatar/warnanya dipertahankan apa adanya.

- ⚙️ Pengaturan jauh lebih sederhana: lima bagian, 41 baris. Default baik dipilihkan; yang benar-benar berbeda antar-orang jadi pilihan (gerak antarmuka, ketuk dua kali, filmstrip, GIF di grid, blokir screenshot, Kenangan, riwayat pencarian, cek pembaruan otomatis), sisanya diputuskan desain, bukan dilempar ke kamu. Pencarian pengaturan, rekomendasi, ekspor/impor pengaturan, dan urutan tab kustom dihapus.
- 🎨 Warna tema dan ikon aplikasi kini tepat enam: Nila, Lembayung, Kencana, Arunika, Tirta, Rimba. Pilihan lama dimigrasi ke yang terdekat; ikon lama yang terpasang tetap sampai kamu memilih yang baru.
- 🌸 Avatar bawaan lima member, atau foto sendiri. Avatar lama yang sudah tidak ditawarkan berubah jadi Sarah dengan mode yang sama; warna tema tidak berubah. Latar avatar mengikuti warna tema aktif.
- 🔔 Progres pengelompokan otomatis kini benar-benar muncul di bilah notifikasi: izin diminta saat sheet Orang dibuka dan kanal notifikasi tidak lagi masuk seksi senyap.
- ⏸️ Pengelompokan otomatis bisa dijeda beneran: jeda tersimpan dan tidak hidup lagi oleh pemicu berikutnya sampai kamu menekan Lanjutkan (di notifikasi atau sheet). Ada juga saklar Pengelompokan otomatis di Pengaturan → Koleksi & hapus; mematikannya tidak menghapus grup yang sudah ada.
- 🌼 Layar sambutan baru untuk pemasangan pertama: dua langkah, avatar + warna lalu daftar izin yang diterangkan satu-satu. Foto & video wajib (tanpa itu Raya tidak lanjut, boleh hanya pilihan), lokasi foto dan notifikasi opsional dan bisa dilewati. Pengguna lama tidak disambut ulang.
- 🔔 Notifikasi kini per kategori dan bisa diatur di pengaturan sistem: pengelompokan otomatis, pembaruan tersedia (sekali per versi, senyap, ada saklarnya), dan operasi berkas lama. Salin/pindah yang lama menampilkan progres + tombol Berhenti di bilah notifikasi; operasi kecil dan cepat tidak memunculkan apa-apa.
- 🌸 Loading kini bunga Raya warna tema aktif yang bernapas pelan di dalam cincin tipis, bukan spinner generik. Mode gerak Ringan/Mati dan reduce-motion sistem tetap dihormati; skeleton grid memakai campuran warna tema.
- 🖼️ Detail album dan koleksi kini punya hero: sampul foto nyata selebar layar, judul, jumlah, dan rentang tanggal di bawahnya, ikut scroll bersama grid. Ketuk sampul membuka fotonya; album/koleksi kosong memakai bunga tema.
- 🧭 Arah desain: Material 3 standar + token warna Raya + prinsip Apple (clarity, deference, depth seperlunya), bukan Material Expressive, bukan klon iOS. Foto adalah hero.

- 👥 Orang + Sumber AI kini dikelompokkan otomatis di belakang layar: aktifkan Orang sekali, sesudah itu foto baru terkelompok sendiri, sheet boleh ditutup dan progresnya muncul di bilah notifikasi dengan tombol jeda.
- 🛠️ Pemindaian wajah yang berhenti dengan galat null diperbaiki di akarnya: registrar ML Kit yang ditemukan lewat nama kelas di manifest kini dipertahankan dari pemangkasan build rilis.
- 👥 Pemindaian Orang menunggu modul Play services benar-benar terpasang sebelum mulai; satu foto rusak tidak lagi menghentikan seluruh pemindaian, dan kegagalan kini bisa disalin diagnostiknya untuk diperiksa.
- 🧭 Tab Kamu fokus koleksi saja: cadangan lokal + pasangkan HP pindah ke Pengaturan → Perangkat & tentang; kepala profil tinggal avatar + nama.
- 🌸 Tab Kamu lebih sederhana: enam avatar bawaan ilustrasi atau foto sendiri, bagian Temukan untuk Orang + Sumber AI, Album pintar dan Koleksi saya tidak lagi sama-sama bernama Otomatis, menu titik tiga yang tersembunyi dihapus.

- 📱 Pasangkan HP: transfer foto antar-HP lewat QR dan jaringan lokal terenkripsi, penerima menyetujui daftar berkas, masuk ke album Raya Masuk.
- 💾 Cadangan lokal terenkripsi kata sandi (.rayabak): koleksi, album pintar, profil, opsional nama/data wajah; tanpa berkas foto, tanpa cloud, impor dengan pratinjau.
- 👤 Tab Kamu jadi profil lokal: avatar dan nama tampilan hanya di perangkat ini, statistik foto/video/album/koleksi, kartu Koleksi otomatis Orang + Sumber AI, bagian Perangkat & cadangan.
- 👥 Sheet Orang dan Koleksi Sumber AI dipoles: penjelasan manfaat dan privasi yang ringkas, tombol utama selebar sheet, progres dan keadaan kosong yang jelas, sampul orang kini wajahnya, aksi nama/gabung/sembunyikan lewat menu.
- 🛠️ Perbaikan crash saat membuka aplikasi sesudah pembaruan Koleksi Orang; galeri kini membuka tanpa inisialisasi wajah sama sekali.
- 👥 Pemindaian Orang diperbaiki: modul wajah Play services kini dinyatakan dan dependensi runtime-nya tidak lagi dipangkas; kegagalan tampil sebagai pesan yang jelas, bukan galat mentah. Entri Orang dan Sumber AI kini berlabel teks berdampingan di Koleksi.
- 👥 Koleksi Orang baru: foto dikelompokkan menurut wajah sepenuhnya di perangkat, sesudah kamu setuju; model wajahnya sudah ada di dalam Raya, tanpa unduhan. Nama bisa diubah, orang bisa digabung/disembunyikan, data wajah bisa dihapus total.

- 🌼 Ikon aplikasi sekarang semuanya berlatar warna, tidak ada lagi yang berlatar putih; bawaan tetap biru.

- 🛠️ Perbaikan crash: crop panorama tipis, pengaturan rusak, dan PIN di gerbang kunci tidak lagi membuat aplikasi tertutup.
- 🧾 Laporan crash lokal di Pengaturan → Tentang: tersimpan hanya di perangkat ini, bisa disalin, dibagikan, atau dihapus sendiri.

- 🖼️ Jadikan wallpaper sekarang membuka pemilih wallpaper yang benar, bukan aplikasi lain.
- ✂️ Crop foto sekarang punya pegangan sudut dan sisi yang bisa ditarik, termasuk crop bebas.
- 🖼️ Pilih foto untuk kolase dan screenshot panjang langsung dari galeri atau album.
- 🌼 Kenangan, kalender, kapsul waktu, dan slideshow lebih ringkas.
- ⬆️ Kembali ke atas Momen dari satu pintasan.
- 📱 Menu, koleksi kosong, dan navigasi lebih rapi di layar kecil dan lebar.
- 🔒 Cadangan pengaturan lebih aman saat galeri terkunci.
- 🗑️ Izin kelola media opsional di Pengaturan → Hapus & Sampah: aktifkan sekali agar Android tidak lagi bertanya tiap kali menghapus atau memindah foto.
- 🔒 Pilihan foto dan folder untuk tempel tone, sensor foto, resep, LUT, pola kolase, dan album perangkat tetap aman bila galeri terkunci di tengah jalan.
- 🔒 Ekspor, impor, dan hapus file asli Vault tetap aman bila galeri terkunci di tengah jalan; label file asli diperiksa ulang otomatis.
- 🔒 Konfirmasi Android untuk hapus, pulihkan, pindah, dan ganti nama tetap aman bila galeri terkunci di tengah jalan, dengan ringkasan hasil sebagian yang jelas.
- 🔒 Draft sensor foto dan dialog paket/ganti nama/rapikan folder terbuka lagi dengan hasil yang sama sesudah galeri dibuka kuncinya.
- ⚡ Galeri dibuka lebih sat set: foto terbaru tampil duluan sambil sisanya dimuat, tanpa layar loading yang menahan.
- 📱 Gestur kembali Android 13–15 kini sehalus Android 16, bahasa Raya muncul di pengaturan bahasa per-aplikasi Android 13+, dan pratinjau bagikan lebih jelas.
- 🔢 Memilih banyak foto kini menjaga urutan pilihan di pemilih foto yang mendukungnya.
- 📍 Deteksi lokasi GPS di detail foto dan pindai privasi kini benar-benar membaca lokasi asli sesudah izin lokasi media diberikan, di semua Android yang didukung.

Kandidat pengujian, bukan rilis final.

## v0.5.0-rc.1 — 22 Desember 2026

**Raya makin nyaman dipakai setiap hari.** Ini kandidat rilis pertama, belum versi final.

- 🖼️ Galeri lebih cepat dibuka dan digulir, terutama saat banyak foto.
- 🌼 Tampilan lebih rapi, dengan 13 pilihan ikon, tema terang, gelap, dan hitam.
- 🎨 Edit warna, crop, dan kolase dengan pilihan gaya kamera dan film. Foto asli tetap aman.
- 🎬 Tonton video dengan subtitle, atur kecepatan, potong, atau simpan satu cuplikan sebagai foto.
- 📚 Rapikan album dan koleksi, cari foto serupa, dan tandai foto favorit.
- 🔒 Simpan foto pribadi di Vault, cek informasi tersembunyi sebelum berbagi, dan pulihkan dari Sampah.
- 📱 Buka foto dan video langsung dari aplikasi lain, sesuai kemampuan HP.
- ✨ Pilih sendiri tampilan, ukuran grid, urutan menu, dan kanal pembaruan.

Android 11 ke atas. Dukungan beberapa format, HDR, dan ikon bergantung pada HP. Kami masih menguji Raya sebelum rilis final.

## Nightly — uji coba terbaru

- 📱 Di layar lebar, grid foto kini ukurannya stabil tanpa lompatan, navigasi pindah ke samping, dan pencarian tampil sebagai kolom pencarian yang jelas.
- 🔒 Pilihan foto, video, audio, dan subtitle dari pemilih sistem tidak hilang kalau kunci aplikasi aktif di tengah jalan.
- 🔒 Ekspor cadangan dan paket koleksi tidak hilang kalau kunci aplikasi aktif saat memilih lokasi simpan.
- 🖼️ Foto yang sudah masuk Sampah tidak lagi muncul di penampil lama, dan posisi foto kembali sesudah aplikasi dimulai ulang sistem.
- 🔒 Foto yang sudah di Vault kini ditandai dan tidak disalin dua kali; jeda sesudah PIN salah tidak bisa dipotong dengan mengubah jam.
- ♿ Tombol dan pilihan kini lebih jelas terbaca pembaca layar, termasuk mana yang sedang dipilih.
- 📱 Raya kini mengikuti standar Android 17 terbaru, tetap untuk Android 11 ke atas.
- 🖼️ Saat membuka atau kembali, hanya gambar yang bergerak menuju thumbnail yang cocok; bilah kontrol tetap di tempat. Jika thumbnail tidak tersedia, layar memudar tanpa menyusut.
- 👆 Zoom lebih presisi untuk foto panorama dan potret. Usap tengah video ke bawah untuk kembali, ke atas untuk info; tepi tetap untuk volume dan kecerahan.

- 👆 Transisi foto, video, album dan navigasi memakai ritme yang sama; efek kembali tidak lagi menunda fade di akhir. Foto dan bilah kontrol memakai ritme show/hide yang sama.
- 🤖 Thumbnail lebih bersih: badge lokasi dihapus, badge AI tetap tampil. Informasi lokasi tetap tersedia di detail.

- ⚡ Bilah navigasi solid mengikuti tema; efek kaca dan pengaturan terkait telah dihapus.
- 🗂️ Alat lebih teratur, pilih media dari foto maupun album, dan akses Buat cerita dari satu tempat.
- 🎨 Tempel tone berjalan di antrean salinan; lihat hasil atau hentikan sisa pekerjaan sambil menjelajah.
- 👆 Seleksi sapuan lebih konsisten, pinch lebih stabil, kembali dari album lebih tenang, dan badge menyesuaikan ukuran grid.
- ❤️ Urungkan perubahan favorit massal tanpa mengubah file asli.

- ⚡ Buka foto biasa tanpa decode HDR ganda; pemutar tidak memperbarui kontrol tersembunyi. Pilihan foto di koleksi dan alat lebih ringan.

- ⚡ Thumbnail tidak dimuat dua kali saat scroll berhenti. Cache badge dibaca ulang tanpa menyimpan foto atau metadata asli; pemindaian hanya untuk media yang terlihat saat galeri diam.
- Kembali dari album, foto, dan video mengikuti konteks; pratinjau video tidak memindahkan surface pemutar.

- ⚡ Badge AI yang sudah diketahui tampil langsung, hasil pindai dipakai ulang, dan pencarian metadata menunggu saat galeri tidak sedang digulir untuk menghemat baterai.

- ⚡ Pratinjau aspek asli memuat foto dengan ukuran decode yang lebih terjaga, termasuk panorama. Cache dan prefetch mengikuti mode tampilan; gambar yang batal dimuat tidak ditahan.
- 🛠️ Pemutakhiran komponen stabil, pengamanan unduhan Gradle, serta pembaruan panduan fitur Raya.

- 📚 **Koleksi:** tampilan kosong yang tepat, sematkan dan pilih banyak koleksi, gabungkan tautan manual, simpan pilihan otomatis sebagai koleksi manual. Grid foto, video, badge dan marking mengikuti Momen/Album. Hapus tautan atau file asli secara terpisah.

- 🤖 **Sumber AI:** badge AI ringkas untuk semua tingkat keyakinan; merek, model yang terbaca, dan aplikasi pembuat/edit/ekspor hanya di detail.
- 🖼️ Mozaik editorial punya foto besar dan kecil yang saling mengisi. Mode Aspek asli menampilkan proporsi media tanpa memotongnya.
- 🎬 Durasi video tetap utuh hingga 24 jam lebih; badge AI, favorit, format dan resolusi punya tinggi, warna dan gaya konsisten di setiap ukuran grid.

- 📚 **Album:** pindah atau hapus isi dengan konfirmasi, hapus folder kosong bila izin Android memungkinkan; ikon aplikasi pada direktori yang terverifikasi.
- 🎬 **Video:** penanda HD, FHD, 4K, dan 8K sesuai resolusi.
- 🌸 **Widget Studio:** tujuh bentuk, pilih banyak foto atau album, slideshow, kolase, dan pintasan alat. Atur dari launcher yang mendukung.
- 🎀 **Kolase:** pola Bunga dengan lima palet, washi, renda, kertas, photostrip, dan pola dari gambar sendiri.
- 💌 **Kartu kenangan & zine:** enam warna kertas, tiga tata letak, pratinjau sebelum simpan.
- 🛡️ **Sensor foto:** hitam, blur, mozaik, kuas, pemilihan banyak foto, dan simpan salinan tanpa mengubah asli. Untuk rahasia gunakan sensor hitam.
- 🛡️ **Bersihkan metadata:** salinan JPEG, PNG dan WebP diperiksa sebelum disimpan; alasan kegagalan lebih jelas.
- 📱 **Bilah atas:** status bar dan topbar menyatu, layar alat penuh ikut tema Raya.
- 📷 **Info foto:** cerita ringkas, edit saat dibutuhkan.

- 🌼 **Kenangan:** kilas balik, kalender, kapsul waktu, rangkuman dan film kenangan.
- 🎞️ **Berkarya:** video Story/Reels 15/30/60 detik, slideshow, kartu, jurnal, paket koleksi.
- 👆 **Galeri:** tahan-sapu untuk menandai, cubit kembali ke grid, geser antar tab, tambah atau lepas favorit.
- 📱 **Tampilan:** lebih lega di HP kecil, tablet, dan landscape.
- 🎨 **Editor:** pratinjau lebih luas, kontrol warna lebih jelas, simpan variasi edit dan pilih foto lewat album.
- 📚 **Koleksi:** cerita, kategori, sampul, kurasi, tumpukan foto, cadangan dan pulihkan.
- 🧰 **Alat:** sensor foto, screenshot panjang, ganti nama massal, kompresi, konversi dan ekstrak audio.
- ⚙️ **Pengaturan:** satu baris untuk ikon berlatar putih, pilihan performa dan bahasa lebih sederhana.
- 🔒 **Privasi:** pemeriksaan ulang akses, cadangan terlindungi, file asli tetap aman saat membuat salinan.
- ⚡ **Performa:** pemuatan foto dan album lebih ringan, navigasi, video dan gestur lebih responsif.

Versi uji coba, belum rilis final.

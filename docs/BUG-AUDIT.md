# Audit Bug Fitur Raya Gallery v0.3.1 — Tugas C

Audit baca-kode + perbaikan langsung pada file kepemilikan Tugas C
(viewer, vault, share aman, exif/privasi, organize, media ops, search,
cleanup, memories/slideshow/kolase, komponen share/selection/common).
Gradle tidak dijalankan oleh auditor; build oleh koordinator.
Status **Diperbaiki** = kode benar-benar diubah. **Dicatat** = butuh
perangkat/keputusan/file milik agent lain.

Keparahan: **Kritis** (kehilangan data/privasi/crash), **Tinggi**
(fungsi salah/nyangkut), **Sedang** (UX/jujur-kejujuran/perf),
**Rendah** (kosmetik/edge sempit).

## Kritis & Tinggi — diperbaiki

| # | Bug | Lokasi | Keparahan | Status |
|---|-----|--------|-----------|--------|
| 1 | Hash sampel duplikat: berkas 64–192 KB hanya dibaca 64 KB pertama lalu dinyatakan "duplikat persis" tanpa hash penuh — berkas berbeda sesudah byte 65536 bisa ikut terhapus. Sekarang berkas ≤192 KB di-hash seluruhnya, posisi sampel memakai `statSize` aktual (ukuran MediaStore bisa basi), baca tak utuh = gagal hash | `CleanupScreen.sampleHash` | Kritis | Diperbaiki |
| 2 | Decode Share Aman/Aman+ bisa mendekode hampir 2× target (foto 8000×8000 = 256 MB untuk target 4096) → OOM crash (Error, tidak tertangkap runCatching). Sampel sekarang menjamin hasil ≤ target; Aman+ dicap 4096 (8192² = 256 MB) | `ShareAman`, `ShareAmanPlus` | Kritis | Diperbaiki |
| 3 | Vault `delete()` menghapus berkas dulu baru metadata: `saveMeta` gagal = item terdaftar tapi berkas hilang selamanya. Urutan dibalik (metadata dulu) | `Vault.delete` | Kritis | Diperbaiki |
| 4 | Vault `add()`/`importFrom()`: `saveMeta` gagal sesudah rename meninggalkan berkas yatim tak terdaftar. Sekarang rollback hapus berkas | `Vault.add`, `Vault.importFrom` | Tinggi | Diperbaiki |
| 5 | Impor vault: id duplikat di dalam metadata menimpa + mendaftar dua kali; zip-bomb staging tanpa cap mengisi disk. Sekarang duplikat dilewati, total staging dicap ruang bebas−64 MB, entri maks 10.000 | `Vault.importFrom` | Tinggi | Diperbaiki |
| 6 | Satu entri metadata vault rusak membuat seluruh metadata tak terbaca (`getString` melempar). Sekarang entri invalid/non-UUID dilewati | `Vault.metaFromJsonBytes` | Tinggi | Diperbaiki |
| 7 | `decryptToTemp` nama tetap per item: thumbnail grid + viewer item sama saling menghapus temp yang sedang dibaca. Nama unik per panggilan + semaphore 3 dekripsi thumbnail bersamaan | `Vault.decryptToTemp/thumbnail` | Tinggi | Diperbaiki |
| 8 | Vault tidak auto-lock: ke background lalu kembali tetap terbuka. Sekarang `ON_STOP` mengunci + buang thumbnail/temp, kecuali dialog sistem (hapus asli/SAF) yang sedang ditunggu | `VaultScreen` | Tinggi (privasi) | Diperbaiki |
| 9 | ShareSheet hanya memindai jejak 24 item pertama; item ke-25 ber-GPS lolos peringatan GPS mode Asli. Sekarang semua item dipindai paralel (semaphore 6), tombol menunggu hasil pindai | `ShareSheet` | Tinggi (privasi) | Diperbaiki |
| 10 | ShareSheet: pesan "n gagal/masih berjejak" langsung tertutup chooser + dismiss sebelum terbaca. Sekarang salinan ditahan, pengguna menekan "Tetap bagikan" | `ShareSheet` | Tinggi (kejujuran) | Diperbaiki |
| 11 | Nama salinan Share Aman bisa tabrakan dalam batch (nama asli sama dari album beda / acak 6 digit) → salinan saling menimpa, yang terkirim salah/duplikat. Sufiks unik selalu | `ShareAman`, `ShareAmanPlus` | Tinggi | Diperbaiki |
| 12 | `copyToFolder`: `return@withContext` di dalam try melewati catch → berkas pending yatim di MediaStore. Sekarang melempar, catch membersihkan; `IS_PENDING` update dicek (juga di restore vault + simpan kolase) | `MediaOps`, `Vault.restore`, `CollageScreen` | Tinggi | Diperbaiki |
| 13 | Viewer: `zoomed` bisa nyangkut true sesudah pindah halaman via filmstrip → pager tidak bisa digeser. Reset tiap ganti halaman | `ViewerScreen` | Tinggi | Diperbaiki |
| 14 | Viewer video: 3 ExoPlayer prepare bersamaan (halaman tetangga pager). Player sekarang dibuat malas saat halaman jadi current; error player ditampilkan (dulu layar hitam diam) | `ViewerScreen.VideoPage` | Tinggi | Diperbaiki |
| 15 | Gesture kecerahan video mengubah brightness window permanen sesudah keluar viewer. Nilai asli dipulihkan saat dispose | `ViewerScreen.VideoPage` | Tinggi | Diperbaiki |
| 16 | `CancellationException` ditelan `runCatching` di Share Aman/Aman+/MediaOps/kolase/hash penuh → pembatalan berubah jadi "gagal" dan batch lanjut setengah jalan. Sekarang diteruskan | beberapa file | Tinggi | Diperbaiki |
| 17 | Album pintar: kecocokan caption/tag mengabaikan constraint jenis/waktu/ukuran query; `rating:abc` diam-diam diabaikan membuat album lebih luas. Keduanya diperbaiki (rating invalid = tidak cocok apa pun) | `Organize.evalSmartAlbum` | Tinggi | Diperbaiki |
| 18 | Heuristik GPS header ("exif"+"gps" di mana pun dalam 512 KB) false-positive dari byte acak piksel terkompresi → salinan bersih dilaporkan masih ber-GPS. Hanya penanda GPS tekstual spesifik; GPS biner lewat EXIF terstruktur | `ExifTrace.scanHeader` | Tinggi (kejujuran) | Diperbaiki |

## Sedang — diperbaiki

| # | Bug | Lokasi | Status |
|---|-----|--------|--------|
| 19 | Ekspor vault gagal meninggalkan berkas parsial menyerupai ekspor utuh → sekarang dihapus via DocumentsContract; ekspor vault kosong ditolak dengan pesan; kata sandi hilang karena proses restart dilaporkan jujur | `VaultScreen` | Diperbaiki |
| 20 | PIN: iterasi PBKDF2 dari prefs ≤0 meng-crash gerbang; setPin/verifyPin exception membuat `checking` nyangkut; ganti PIN saat lockout dilaporkan "PIN lama salah" | `Vault.AppLock`, `VaultScreen.PinGate/ChangePinDialog` | Diperbaiki |
| 21 | Prompt biometrik tidak bisa dibatalkan saat meninggalkan gerbang (bisa muncul di atas layar lain) → CancellationSignal di-cancel saat dispose; keypad PIN tanpa label aksesibilitas + tidak bisa scroll di layar pendek/landscape | `VaultScreen.PinGate` | Diperbaiki |
| 22 | Thumbnail vault rusak didekripsi ulang tiap sel tampil (negative cache ditambah); cache penuh di-clear semua → thrash (sekarang evict tertua) | `VaultScreen.VaultCell` | Diperbaiki |
| 23 | `clearTemp` terpanggil tiap perubahan kunci DisposableEffect FLAG_SECURE, bisa menghapus temp video yang sedang diputar | `VaultScreen` | Diperbaiki |
| 24 | Video vault: tanpa listener error (hitam diam), tidak pause saat background, VideoView tidak di-stop saat release | `VaultScreen.VaultViewer` | Diperbaiki |
| 25 | Viewer: nama/path basi sesudah rename/pindah/ubah tanggal (sekarang mengikuti data live VM); foto gagal dibuka = hitam diam (sekarang pesan); sensitivitas swipe-down 0 = tidak bisa tutup; filmstrip melawan scroll pengguna; gesture pinch mencampur velocity tracker dua jari; keputusan vertikal memakai delta sesaat bukan total (geser horizontal bisa memicu dismiss/info); coroutine snap per event menumpuk (job tunggal); pointerInput menangkap setting basi | `ViewerScreen` | Diperbaiki |
| 26 | Video viewer: ON_PAUSE menjeda juga saat masuk PiP; tidak resume sesudah background; rasio PiP ekstrem gagal diam (dicap 0,42–2,38); gesture volume hampir tidak pernah bergerak (akumulasi sisa); slider posisi bisa >1; perubahan setting loop tidak berlaku; PlayerView tidak melepas player saat release | `ViewerScreen.VideoPage` | Diperbaiki |
| 27 | Info sheet: mengetuk rating me-reset teks tag/caption yang belum disimpan; status basi antar item; dialog pindah/salin hanya 8 album dan tidak bisa scroll | `ViewerScreen.OrganizeSection` | Diperbaiki |
| 28 | ShareSheet: menutup sheet di tengah pembuatan salinan bisa memunculkan chooser setengah jadi (dismiss dikunci saat busy + cek aktif); konfirmasi GPS tidak reset saat ganti mode; grant URI SEND_MULTIPLE tidak lengkap (ClipData ditambah); mime kosong | `ShareSheet` | Diperbaiki |
| 29 | Search: fuzzy 4.808 item di main thread per keystroke → debounce 120 ms + Dispatchers.Default; hitungan seleksi mencakup item di luar hasil; query hilang saat proses mati (rememberSaveable); riwayat kosong tersimpan | `SearchScreen` | Diperbaiki |
| 30 | Query: "minggu/bulan/tahun lalu" sama persis dengan "ini" → periode sebelumnya; tahun eksplisit menimpa frasa tanggal; batas akhir tumpang tindih tengah malam; term berpunctuation tidak cocok; term 1–2 huruf subsequence cocok hampir semua nama; Regex di-compile per keystroke | `SearchQuery` | Diperbaiki |
| 31 | Cleanup: tidak ada tombol pindai ulang saat grup duplikat ada (hasil basi); seleksi lintas tab bisa memasukkan keeper ke sampah tanpa peringatan (dialog kini memperingatkan); groupId sort+join per recompose | `CleanupScreen` | Diperbaiki |
| 32 | Memories: Calendar baru per item × 3 pass di main thread → satu pass satu Calendar; "minggu sama" pecah di pergantian tahun & geser kabisat → ordinal sirkular | `MemoriesScreen` | Diperbaiki |
| 33 | Slideshow: dua efek timer balapan snap vs animate; lompat halaman terakhir→pertama animasi mundur melewati semua; timer jalan saat pager ditahan; `items[page]` bisa OOB saat daftar menyusut; zoom key per halaman bukan per item | `SlideshowScreen` | Diperbaiki |
| 34 | Kolase: panorama ekstrem ter-decode utuh; map foto dibangun ulang tiap ketuk pilihan; `IS_PENDING` tidak dicek | `CollageScreen` | Diperbaiki |
| 35 | MediaOps: nama album ".." = path traversal; relativePath tujuan tidak disanitasi; rename nama titik saja; tanggal di luar jangkauan; ukuran cache rekursif bisa stack-overflow | `MediaOps` | Diperbaiki |
| 36 | Organize: decode JSON meta/album di main thread tiap emisi DataStore → Default + distinctUntilChanged; tag/caption tanpa cap membengkakkan DataStore; id album pintar duplikat | `Organize` | Diperbaiki |
| 37 | Restore vault: nama dari metadata impor bisa mengandung pemisah path; mime kosong; saveMeta gagal melempar ke pemanggil sesudah salinan publik terbit | `Vault.restore` | Diperbaiki |
| 38 | PNG transparan → JPEG jadi latar hitam (diratakan ke putih); bitmap perantara orientasi/skala tidak di-recycle; compress gagal tidak dicek di ShareAman | `ShareAman(Plus)` | Diperbaiki |
| 39 | Actions: mime kosong membuat chooser gagal diam; wallpaper untuk video; openAppSettings tanpa runCatching. SelectionBar teks terpotong di layar sempit | `Actions`, `SelectionBar` | Diperbaiki |

## Optimasi

| Area | Sebelum | Sesudah |
|------|---------|---------|
| Dashboard privasi | Baca 256 KB/item (±1,2 GB untuk 4.808), String Latin-1 + lowercase copy per berkas, copyOf buffer | 128 KB/item, pencarian byte ASCII langsung di buffer tanpa alokasi string, tanpa copyOf, progres monoton |
| Info/jejak satu item | Stream dibuka 2× (header + EXIF) | 1×, header dipakai ulang untuk EXIF |
| Duplikat persis | Hash sampel + penuh sekuensial | Paralel semaphore 4, progres atomik, tetap bisa batal |
| Foto mirip | loadThumbnail sekuensial per foto | Paralel semaphore 6 |
| Pencarian | Main thread, lowercase nama/album per term | Default dispatcher + debounce, lowercase sekali per item, Regex konstan |
| Memories | 3 pass + Calendar per item | 1 pass, 1 Calendar |
| Viewer video | 3 ExoPlayer prepare | 1 player malas |
| Thumbnail vault | Dekripsi penuh tak terbatas bersamaan | Semaphore 3 + negative cache + evict tertua |
| Organize | Decode JSON main thread tiap emisi | Default + distinctUntilChanged |

Catatan: pengelompokan foto mirip O(n²) atas Long dipertahankan —
4.808 foto ≈ 11,5 jt bitCount di Dispatchers.Default, jauh lebih
murah daripada kompleksitas banding; yang mahal adalah
loadThumbnail (sudah diparalelkan).

## Dicatat — butuh perangkat / keputusan / file agent lain

| # | Temuan | Lokasi | Keparahan | Status |
|---|--------|--------|-----------|--------|
| 40 | `trashRequest`/`deleteRequest` dengan daftar kosong melempar IllegalArgument dari MediaStore; semua pemanggil saat ini menjaga non-kosong, tetapi signature tidak aman. Batch sangat besar (ribuan URI) juga berisiko batas binder IntentSender — perlu tes perangkat | `Actions.kt` (pemanggil di Timeline/Albums milik agent lain) | Sedang | Dicatat-butuh-perangkat |
| 41 | Album pintar dievaluasi di komposisi (main thread) per album: `remember { evalSmartAlbum(...) }` untuk hitungan + hasil; dengan banyak album pintar × 4.808 item bisa jank. Pindahkan ke produceState/Default | `AlbumsScreen.kt:219,371` (agent lain) | Sedang | Dicatat |
| 42 | Dashboard privasi: LaunchedEffect(items) tanpa tombol batal eksplisit; menutup dialog membatalkan (sudah benar), tetapi ganti daftar item me-restart pindai dari nol | `AlbumsScreen.kt:443` (agent lain) | Rendah | Dicatat |
| 43 | Cache Coil key hanya URI (`thumb-`/`full-`): berkas yang isinya diganti di URI sama (edit eksternal) bisa menampilkan gambar basi; perlu verifikasi perilaku size-key Coil 3 di perangkat | `Thumb.kt` (agent lain), `ViewerScreen` | Sedang | Dicatat-butuh-perangkat |
| 44 | Viewer snapshot daftar tidak menyusut sesudah trash dari layar lain; item yang sudah di-trash tetap bisa dibuka dari snapshot sampai keluar viewer (chrome kini live, urutan halaman snapshot) | `ViewerScreen` + `RayaViewModel` (agent lain) | Rendah | Dicatat |
| 45 | Proses mati: `viewerItems`/slideshow/kolase hanya di ViewModel → kembali ke layar sebelumnya dengan aman, tetapi posisi tidak dipulihkan. Vault terkunci lagi (benar secara keamanan) | `RayaViewModel` (agent lain) | Rendah | Dicatat |
| 46 | Menambah media yang sama ke vault dua kali membuat dua salinan (tidak ada pemetaan URI sumber di metadata); picker tidak menandai yang sudah di vault | `VaultScreen`/`Vault` | Rendah | Dicatat |
| 47 | Batch tambah vault: metadata ditulis ulang per item (aman dari crash, O(n²) kecil untuk meta ratusan KB). Meninggalkan layar di tengah batch: item terenkripsi tetap di vault, asli belum diminta hapus, ditandai "asli masih ada" (jujur) | `VaultScreen` | Rendah | Dicatat |
| 48 | Lockout PIN memakai jam dinding; mengubah jam perangkat bisa memotong jeda. PIN adalah gerbang aplikasi, bukan kunci enkripsi (sudah didokumentasikan di Vault.kt) | `Vault.AppLock` | Rendah | Dicatat |
| 49 | Setting Aman+ maxSide di UI mungkin menawarkan >4096; sekarang dicap diam-diam 4096 demi OOM — label setting sebaiknya disesuaikan | `SettingsScreen/Prefs` (agent lain) | Rendah | Dicatat |
| 50 | Izin sebagian (partial access): item yang izinnya dicabut di tengah operasi ditangani per item (gagal dilaporkan, batch lanjut) di share/vault/cleanup/dashboard; perilaku dialog sistem trash untuk item tak terizin perlu tes perangkat POCO F6 | lintas fitur | Sedang | Dicatat-butuh-perangkat |
| 51 | HEIC/AVIF/RAW yang tidak bisa di-decode BitmapFactory: Share Aman gagal per item dan dilaporkan (tidak mengirim asli diam-diam) — benar, tetapi tidak ada jalur alternatif | `ShareAman(Plus)` | Rendah | Dicatat |

## Belum terverifikasi

Semua perbaikan di atas hasil audit baca-kode; belum di-build
(koordinator) dan belum dites di POCO F6. Prioritas tes perangkat:
duplikat 64–192 KB, auto-lock vault vs dialog hapus asli/SAF,
share batch >24 item ber-GPS, PiP video, slideshow 1 item,
impor .rayavault rusak/zip besar, dashboard privasi 4.808 item.

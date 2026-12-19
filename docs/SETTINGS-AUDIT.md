# Audit Pengaturan Raya — v0.3.1 (gelombang settings)

Pemicu: laporan bahwa pratinjau pengaturan tidak berubah saat nilai diubah.
Seluruh setting dicek satu per satu sampai terbukti bekerja.

## Ringkasan hitungan

- **58 setting diaudit**: 54 field `RayaSettings` + 4 preferensi tingkat atas
  yang tampil di Pengaturan (tema, aksen, kolom timeline, mode bagikan).
- **51 terhubung nyata** (dikonsumsi kode di luar `Prefs.kt`/`SettingsScreen.kt`),
  termasuk yang diperbaiki di gelombang ini.
- **7 sebagian/palsu** — konsumsinya ada di file milik agent lain, jadi tidak
  dicabut sepihak dan tidak diedit dari sini; dicatat sebagai temuan
  koordinator di bawah, dan deskripsi di UI dibuat jujur untuk yang bisa.
  **Update koordinator v0.3.1:** temuan lintas-file disambungkan —
  badge GPS/AI kini digambar di grid (pindai header lazy per sel
  terlihat + cache LRU 512), intensitas haptic memetakan tipe haptic
  grid/viewer, konfirmasi hapus permanen dihormati kosongkan sampah +
  vault, motion Ringan (tween 90ms) ≠ Mati (snap) di animasi seleksi
  grid, snapshot viewer (info/loop/mute/autoplay) mengikuti perubahan
  setting. Sisa jujur: toggle strip XMP/IPTC & label AI tidak
  berpengaruh sendiri (encode ulang selalu membuangnya; deskripsi UI
  menyatakan itu apa adanya).
- **0 dicabut.**
- Bukti: grep konsumsi per field di seluruh `app/src/main/java`, baca fungsi
  konsumennya, unit test JVM (`app/src/test`, 17 test hijau dijalankan manual
  dengan kotlinc + JUnit 4.13.2 dari mirror; Gradle dijalankan koordinator).

## Akar masalah pratinjau (persis)

1. `GridPreview(cornerDp, spacingDp)` membaca `s.thumbCornerDp/thumbSpacingDp`
   dari `prefs.settings` — yaitu hanya dari DataStore.
2. `SliderRow` menyimpan nilai geseran di state lokal dan **hanya** menulis
   saat jari dilepas (`onValueChangeFinished = onCommit`). Selama digeser,
   tidak ada yang berubah di luar angka slider itu sendiri; pratinjau diam.
3. Sesudah dilepas pun pratinjau menunggu round-trip penuh:
   `viewModelScope.launch` → `PrefsStore.updateSettings` (baca `prefs.first()`
   lalu tulis string utuh) → DataStore → Flow → `stateIn` → recompose.
4. Pratinjau lama hanya menggambar sudut + jarak pada grid 3 kolom tetap.
   Mengubah kolom, layout mosaic, badge, kepala tanggal, label bilah bawah,
   motif, tema/aksen, atau ukuran huruf tidak mengubah pratinjau sama sekali —
   terbaca sebagai "pratinjau ga work".
5. Bonus bug terkait: `updateSettings` lama baca-ubah-tulis tidak atomik
   (dua ubahan cepat bisa saling menimpa), baris pengaturan tanpa `key`
   (state slider menempel posisi saat pencarian menyaring), dan slider hue
   `remember(customArgb)` me-reset hue di tengah geseran begitu warna berubah.

### Perbaikan

- **State optimistis** di `SettingsScreen`: setiap ubahan (switch, pilihan,
  slider, hue, tema, aksen, kolom, mode bagikan) langsung masuk state lokal;
  kontrol + pratinjau bergerak saat itu juga. Simpan menyusul: langsung untuk
  switch/pilihan, ter-debounce 400 ms selama geseran + final saat dilepas.
  Override dibersihkan begitu nilai tersimpan menyusul sama persis.
- **Pratinjau hidup menempel** (`stickyHeader`, bisa disembunyikan) di atas
  daftar, dibungkus `RayaTheme` dengan tema/aksen/ukuran huruf/kontras
  efektif. Menampilkan: tema, aksen (+kustom), kolom timeline, kolom album,
  radius, jarak, mosaic, badge durasi/GPS/AI/favorit/format, skala font,
  corak bunga, label bilah bawah, kepala tanggal.
- `PrefsStore.updateSettings` dan `addSearchHistory` jadi satu edit DataStore
  atomik (transform diterapkan ke nilai tersimpan terakhir).
- Baris pengaturan diberi `key(row.id)`; pencarian juga mencocokkan deskripsi.

## Tabel per setting

Status: **works** = terhubung nyata · **diperbaiki** = terhubung + bug
diperbaiki gelombang ini · **sebagian** = temuan lintas-file (lihat bawah).

### Tingkat atas (di luar RayaSettings)

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `themeMode` | `MainActivity` → `RayaTheme`/`isDarkTheme` (Theme.kt) | grep + unit test mapping | diperbaiki (optimistis + pratinjau) |
| `accentMode` | `RayaTheme` → `accentSeedArgb` (Prefs.kt) | grep + unit test mapping | diperbaiki (swatch selaras seed tema) |
| `columns` | `TimelineScreen` → `MediaGrid(columns)`, pinch `onColumnsChange` | grep | diperbaiki (optimistis + pratinjau) |
| `shareMode` | `ShareSheet(defaultMode)` dari Timeline/Albums/Viewer/Search | grep | works |

`sortMode` tidak tampil di Pengaturan (di Timeline); dikonsumsi
`RayaViewModel.timelineItems` + `TimelineScreen`. Di luar cakupan tabel.

### Tampilan

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `albumColumns` | `AlbumsScreen` `GridCells.Fixed(albumColumns)` | grep | diperbaiki (pratinjau) |
| `thumbCornerDp` | `MediaGrid` clip + `MediaThumb(cornerRadius)` | grep | diperbaiki (slider hidup) |
| `thumbSpacingDp` | `MediaGrid` arrangement grid | grep | diperbaiki (slider hidup) |
| `dateHeader` | `MediaGrid` header Lengkap/Ringkas/Sembunyi | grep | diperbaiki (pratinjau) |
| `gridLayout` | `MediaGrid` aspectRatio mosaic | grep | diperbaiki (pratinjau, `mosaicAspectRatio`) |
| `badgeDuration` | `MediaGrid` → `MediaThumb(showDurationBadge)` | grep | works |
| `badgeGps` | **tidak ada** di grid/thumbnail | grep nol di luar Prefs/Settings | **sebagian** |
| `badgeAi` | **tidak ada** di grid/thumbnail | grep nol di luar Prefs/Settings | **sebagian** |
| `badgeFavorite` | `MediaGrid` ikon hati | grep | works |
| `badgeFormat` | `MediaGrid` → `MediaThumb(showFormatBadge)` | grep | works |
| `bottomBarLabels` | `MainActivity` bilah bawah | grep | diperbaiki (pratinjau) |
| `showMotif` | `TimelineScreen` header/kosong + header Pengaturan | grep | works |
| `fontScale` | `RayaTheme` tipografi | grep + pratinjau | diperbaiki (15 gaya, dulu 10; slider hidup) |
| `customAccentArgb` | `RayaTheme` seed Kustom | grep + unit test | diperbaiki (hue hidup; alpha dipaksa opaque) |
| `highContrast` | `RayaTheme` skema warna | grep | works |
| `largeTouchTargets` | baris Pengaturan + bilah bawah `MainActivity` | grep | diperbaiki (dulu hanya Pengaturan; deskripsi dijujurkan) |

### Gerak & rasa

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `motion` | `RayaTheme` `MotionScheme` expressive/standard | grep | **sebagian** (Ringan = Mati) |
| `haptics` | `MediaGrid`, `ViewerScreen` `performHapticFeedback` | grep | works |
| `hapticIntensity` | **tidak ada** (tipe haptic tetap) | grep nol | **sebagian** |
| `swipeDownSensitivity` | `ViewerScreen` ambang dismiss | grep | works |
| `doubleTapAction` | `ViewerScreen` → `PhotoPage(doubleTapFavorite)` | grep | works |
| `slideshowSeconds` | `MainActivity` → `SlideshowScreen(secondsPerPhoto)` | grep | works |

### Viewer & video

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `showFilmstrip` | `ViewerScreen` `Filmstrip` | grep | works |
| `infoPanelDefault` | `ViewerScreen` nilai awal `showInfo` | grep | works* (snapshot, lihat temuan) |
| `maxZoom` | `ViewerScreen` → `PhotoPage(maxZoom)` | grep | works |
| `autoplayVideo` | `ViewerScreen` `VideoPage` `LaunchedEffect(isCurrent)` | grep | works* (key effect, lihat temuan) |
| `loopVideo` | `VideoPage` `repeatMode` saat player dibuat | grep | works* (snapshot player) |
| `muteVideoStart` | `VideoPage` `volume` saat player dibuat | grep | works* (snapshot player) |
| `autoPip` | `MainActivity.onUserLeaveHint` | grep | works |
| `seekStepSeconds` | `ViewerScreen` double-tap + tombol seek | grep | works |
| `gestureVolume` | `ViewerScreen` geser vertikal kanan | grep | works |
| `gestureBrightness` | `ViewerScreen` geser vertikal kiri | grep | works |
| `keepScreenOnVideo` | `ViewerScreen` `FLAG_KEEP_SCREEN_ON` | grep | works |

### Privasi & berbagi

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `stripGps` | `ShareAmanPlus` tulis-balik GPS bila mati | grep + baca fungsi | works |
| `stripDeviceExif` | `ShareAmanPlus` tulis-balik EXIF perangkat bila mati | grep + baca fungsi | works |
| `stripXmpIptc` | hanya gerbang `anyStripOn` di `ShareAmanPlus` | baca fungsi | **sebagian** |
| `stripAiLabel` | hanya gerbang `anyStripOn` di `ShareAmanPlus` | baca fungsi | **sebagian** |
| `stripFileName` | `ShareAmanPlus.shareFileName` | grep | works |
| `amanPlusMaxSide` | `ShareAmanPlus` resize Aman+ | grep | works |
| `amanPlusQuality` | `ShareAmanPlus` kualitas kompres | grep | works |
| `amanPlusFormat` | `ShareAmanPlus` format keluaran Aman+ | grep | works |
| `warnShareOriginalGps` | `ShareSheet` peringatan mode Asli | grep | works |
| `appLock` | `MainActivity` layar kunci (butuh PIN Vault) | grep | diperbaiki (observer stale, lihat bawah) |
| `autoLockMinutes` | `MainActivity` observer resume | grep | diperbaiki (observer stale) |
| `blockScreenshotVault` | `MainActivity` → `VaultScreen(blockScreenshot)` | grep | works |
| `blockScreenshotApp` | `MainActivity` `FLAG_SECURE` | grep | works |
| `hideHiddenFromSearch` | `SearchScreen` filter pool | grep | works |

### Organisasi & pencarian

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `showSmartAlbums` | `AlbumsScreen` bagian album pintar | grep | works |
| `trashShowDaysLeft` | `AlbumsScreen` sisa hari sampah | grep | works |
| `confirmPermanentDelete` | **tidak ada** (dialog selalu tampil) | grep nol | **sebagian** |
| `groupByMonthPinchOut` | `MediaGrid` label bulan saat kolom ≤ 2 | grep | works (interaksi: menimpa Lengkap di kolom ≤ 2) |
| `saveSearchHistory` | `PrefsStore.addSearchHistory` | grep | works (mematikan tidak menghapus riwayat lama; deskripsi dijujurkan) |
| `fuzzySearch` | `SearchScreen` → `searchMedia(fuzzy)` | grep | works |

### Penyimpanan

| Setting | Dikonsumsi di | Bukti | Status |
|---|---|---|---|
| `thumbCacheLimitMb` | cermin SharedPreferences → `RayaApplication` DiskCache Coil (berlaku penuh sesudah buka ulang, sesuai deskripsi) | grep | works |

## Ekspor / impor / reset / pencarian pengaturan

- **Ekspor** sekarang lengkap: 54 field + tema/aksen/kolom/mode bagikan
  (kunci `_themeMode` dst). File lama tanpa kunci itu tetap bisa diimpor,
  nilai tingkat atas di perangkat dipertahankan.
- **Impor** divalidasi: JSON sembarang tanpa penanda Raya/field dikenal
  ditolak (dulu `{}` lolos dan mengosongkan semua ke bawaan). Nilai
  angka/boolean non-string diterima. Kunci app tidak diubah dari file.
  Field yang tidak ada di file kembali ke bawaan (sesuai deskripsi).
- JSON ditulis/dibaca parser datar murni Kotlin (`FlatJson` di Prefs.kt),
  tanpa org.json — org.json di unit test JVM adalah stub Android.
- **Reset per bagian**: 54 field tercakup tepat satu `SettingsSection`
  (unit test). Reset Tampilan juga tema/aksen/kolom; reset Privasi juga mode
  bagikan ke Aman dan `appLock` ke mati (disebut di catatan dialog). Reset
  Aksesibilitas ikut mengembalikan `motion` (kelompok Gerak) — disengaja,
  disebut di catatan dialognya.
- **Pencarian pengaturan**: semua token harus cocok (AND) di judul bagian +
  subjudul + judul baris + kata kunci + deskripsi (deskripsi baru ikut
  dicari gelombang ini). Baris ber-`key` supaya state tidak berpindah baris.

## Temuan lintas-file untuk koordinator (tidak diedit dari sini)

1. **`badgeGps` / `badgeAi` palsu di grid.** `MediaGrid`/`MediaThumb` tidak
   menggambar badge GPS/AI dan `MediaItem` tidak membawa flag GPS/AI per item
   (deteksi ada di `ExifTrace`/`PrivacyScan`, per file saat dibuka/dipindai).
   Perlu cache hasil pindai per item atau flag di repository, lalu badge di
   `MediaGrid` seperti `badgeFavorite`. Pratinjau sudah menampilkannya.
2. **`hapticIntensity` palsu.** `MediaGrid`/`ViewerScreen` memakai
   `HapticFeedbackType` tetap. Petakan 1/2/3 ke tipe berbeda
   (mis. TextHandleMove / LongPress / …) di kedua file itu.
3. **`confirmPermanentDelete` palsu.** Dialog hapus permanen di
   `AlbumsScreen` (sampah) dan `VaultScreen` selalu tampil. Bila mati,
   lewati dialog (tetap lewat request sistem Android bila ada).
4. **`motion` Ringan = Mati.** Hanya `MotionScheme` di `RayaTheme` yang
   berubah; animasi layar (`AnimatedVisibility`, shared element, dll) tidak
   digerbang. Deskripsi UI sudah dijujurkan sementara.
5. **`stripXmpIptc` / `stripAiLabel` tidak berpengaruh sendiri.** Salinan
   Aman/Aman+ hasil encode ulang selalu tanpa XMP/IPTC/label AI; toggle
   hanya ikut gerbang `anyStripOn` untuk tulis-balik GPS/EXIF. Mematikan
   toggle tidak mengembalikan XMP/label AI. Deskripsi UI sudah dijujurkan;
   keputusan koordinator: cabut toggle atau tulis-balik sungguhan.
6. **Snapshot viewer.** `infoPanelDefault` dibaca sekali `remember {}` —
   bila prefs belum termuat saat viewer dibuka, nilai bawaan yang menang.
   `loopVideo`/`muteVideoStart` dibaca saat player dibuat
   (`remember(item.key)`), `autoplayVideo` di `LaunchedEffect(isCurrent)`
   tanpa key setting. Ubahan dari Pengaturan bisa tidak terasa sampai
   item/viewer dibuat ulang.
7. `MainActivity` observer kunci otomatis menangkap `prefs` komposisi
   pertama (sudah diperbaiki di gelombang ini dengan
   `rememberUpdatedState`, dicatat di sini sebagai akar `appLock` terasa
   tidak bekerja bila diaktifkan sesudah app jalan).

## Unit test

`app/src/test/java/com/limaraya/raya/data/`:

- `RayaSettingsTest` (11): round-trip encode/decode semua field, nilai rusak
  → bawaan, jepit rentang + NaN/Infinity + alpha aksen, ekspor/impor JSON
  round-trip + tingkat atas, file lama, nilai non-string, penolakan JSON
  sembarang, reset per bagian, cakupan bagian tepat satu, mapping
  tema/aksen/mosaic/mode bagikan.
- `SearchQueryTest` (6): jenis media, frasa tanggal (akhir inklusif),
  tahun eksplisit, ukuran+operator, stopword, skor fuzzy.
- `testImplementation("junit:junit:4.13.2")` ditambah di
  `app/build.gradle.kts` (tersedia di mirror; tanpa library berat lain).
- Dijalankan manual tanpa Gradle: kompilasi kotlinc embeddable 2.4.21 +
  JUnitCore → **OK (17 tests)**. `searchMedia` tidak dites karena butuh
  `MediaItem`/`android.net.Uri`; parser + fuzzy murni yang dites.

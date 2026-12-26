# Dukungan Android Raya Gallery — API 30–37

Audit 25 Desember 2026, disapu ulang 26 Desember 2026. `minSdk 30` (Android 11), `targetSdk 37`
(Android 17), `compileSdk 37.2`. Matriks ini bukti level kode, lint,
dan CI; tidak ada emulator/perangkat multi-versi di lingkungan build,
jadi perilaku fisik tiap versi tetap belum teruji kecuali POCO F6
milik Bobby. Sumber perilaku: dokumentasi Android Developers
(tautan di bawah).

## Matriks per versi

| API | Izin media | Consent hapus/trash/ubah | Catatan perilaku yang menyentuh Raya |
| --- | --- | --- | --- |
| 30 · Android 11 | `READ_EXTERNAL_STORAGE` (`maxSdkVersion 32`) + `ACCESS_MEDIA_LOCATION` | Dialog sistem `createTrash/Delete/WriteRequest`; `MANAGE_MEDIA` belum ada | Kolom `IS_TRASHED`, `GENERATION_*`, `VOLUME_NAME`, `DATE_EXPIRES` mulai API 30, aman di proyeksi. Photo picker: fallback `ACTION_OPEN_DOCUMENT`/backport lewat kontrak AndroidX. Splash lewat core-splashscreen. Dynamic color belum ada, aksen manual. Biometrik kuat + kredensial perangkat mulai API 30. Atribut widget `targetCell*`/`previewLayout` diabaikan sistem. |
| 31 · Android 12 | sama seperti 30 | `MANAGE_MEDIA` opsional mulai API 31: aktif sekali di Pengaturan → Hapus & Sampah, dialog hilang; tanpa itu consent sistem seperti biasa | Splash sistem + core-splashscreen. Dynamic color (Material You) dijaga `SDK >= S`. Komponen exported eksplisit. Sejak 26 Des 2026 Raya memakai foreground service `dataSync` (WorkManager) + notifikasi progres untuk pengelompokan otomatis Orang/Sumber AI; tidak ada exact alarm. |
| 32 · Android 12L | sama seperti 31 | sama seperti 31 | Layar besar: rail medium + album list-detail 600–840dp. |
| 33 · Android 13 | `READ_MEDIA_IMAGES`/`READ_MEDIA_VIDEO` (`minSdkVersion 33`); `READ_EXTERNAL_STORAGE` tidak lagi diminta | sama seperti 31 | Photo picker sistem. `POST_NOTIFICATIONS` (minSdk 33) diminta runtime saat pengguna mengaktifkan Orang; tanpa izin itu worker tetap jalan, progres hanya tampil di dalam aplikasi. Ikon launcher punya layer monochrome (themed icon). Bahasa per-aplikasi: `localeConfig` (en/id) terdaftar, Raya muncul di pengaturan sistem dan pilihan bahasa di dalam Raya disinkronkan ke sistem. Predictive back opt-in eksplisit (`enableOnBackInvokedCallback`). |
| 34 · Android 14 | + `READ_MEDIA_VISUAL_USER_SELECTED` (`minSdkVersion 34`): akses sebagian foto terpilih, reselection dari dalam aplikasi | sama seperti 31 | Ultra HDR gainmap dijaga `SDK >= UPSIDE_DOWN_CAKE`, fallback SDR. `dataExtractionRules` untuk backup. Exact alarm/FGS type tidak dipakai. Ordered selection picker multi diminta; picker yang mendukung menampilkan nomor urut. Share sheet membaca judul preview generik (`EXTRA_TITLE`). |
| 35 · Android 15 | sama seperti 34 | sama seperti 31 | Edge-to-edge dipaksakan untuk target 35: Raya `enableEdgeToEdge` + insets `safeDrawing` di semua activity. Halaman 16 KB: dua native lib bawaan dependensi (`libandroidx.graphics.path`, `libdatastore_shared_counter`) terverifikasi segmen LOAD align `0x4000` dan tersimpan align 16 KB di APK Nightly `124759a`. Audio focus hanya saat aplikasi di depan (pemutar jeda saat pause). TLS lama dibatasi sistem; updater HTTPS modern. Animasi predictive back sistem tampil karena opt-in eksplisit, tanpa opsi pengembang. |
| 36 · Android 16 | sama seperti 34; foto milik aplikasi ter-preselect saat pengguna membatasi akses | sama seperti 31 | Predictive back default untuk target 36: semua back lewat `BackHandler`/dispatcher AndroidX, tidak ada `onBackPressed`. Opt-out edge-to-edge hilang, Raya tidak memakainya. Batasan orientasi/resize diabaikan di layar ≥600dp; Raya tidak mengunci orientasi dan layout-nya adaptif. |
| 37 · Android 17 | sama seperti 34 | sama seperti 31 | Diaudit saat target dinaikkan (lihat AUDIT-2027): bitmap widget dibatasi 384px di bawah cap RemoteViews, `ACCESS_LOCAL_NETWORK` dinyatakan untuk pairing antar-HP di jaringan lokal, Certificate Transparency default untuk updater HTTPS, Vault `FLAG_SECURE`, tidak ada pemutaran audio latar. |

## Yang berlaku di semua versi

- **Lokasi EXIF**: scoped storage menyembunyikan GPS secara default.
  Izin `ACCESS_MEDIA_LOCATION` saja tidak cukup; URI MediaStore harus
  ditandai `MediaStore.setRequireOriginal` agar byte asli terbaca.
  Jalur detail foto, pindai privasi, dan salinan berbagi yang
  mempertahankan GPS memakai `originalMediaUri`
  (`data/MediaOriginal.kt`); tanpa izin, pembacaan jatuh ke metadata
  ter-redact. Thumbnail/grid tidak membaca lokasi.
- **Akses sebagian**: `resolveMediaAccess` membedakan penuh/sebagian/
  tidak ada per API dan diuji unit; snapshot lama diinvalidasi saat
  cakupan izin berubah.
- **Picker eksternal** selalu lewat broker di atas gerbang app-lock
  (nol registrasi di bawah gate, dijaga `check-picker-broker.py`),
  termasuk fallback photo picker di API 30.
- **Dependensi**: manifest merger di CI membuktikan tidak ada library
  yang menaikkan minSdk efektif di atas 30. Core library desugaring
  tidak diperlukan (`java.time` dan kawan-kawan tersedia sejak
  API 26, minSdk 30). Lint `NewApi` bersih di CI menjaga pemanggilan
  API tanpa guard; `scripts/check-android-compat.py` menjaga batas
  versi izin dan jalur GPS yang tidak terlihat lint.
- **UI**: status/navigation bar transparan + insets, gesture dan
  tiga tombol, tema terang/gelap/AMOLED, font scaling `sp`, RTL
  didukung. Animasi tidak dikurangi per versi; reduced motion
  dihormati di semua versi.

## Riset experience kedua (25 Des 2026)

Perbedaan experience lain yang disisir terhadap fitur Raya yang
benar-benar ada, di luar audit izin/consent pertama:

- **Predictive back (diterapkan)**: tanpa opt-in eksplisit, animasi
  back-to-home/cross-activity sistem hanya tampil di Android 16+
  (default target 36); Android 13–15 diam-diam lebih kasar walau
  semua back sudah lewat `BackHandler`. Manifest kini
  `enableOnBackInvokedCallback="true"`.
- **Bahasa per-aplikasi (diterapkan)**: Android 13+ punya halaman
  bahasa per-aplikasi, tetapi Raya tidak terdaftar di sana dan
  pilihan bahasa di dalam Raya tidak terlihat sistem. Kini
  `localeConfig` en/id terdaftar dan pilihan di pengaturan Raya
  disinkronkan via `LocaleManager` (API 33+); mode Sistem mengikuti
  bahasa per-aplikasi/sistem. Di bawah 13 tidak berubah.
- **Preview share sheet (diterapkan)**: share sheet membaca
  `EXTRA_TITLE` sejak Android 10 dan menampilkannya menonjol di
  Android 14+; Raya belum memberinya. Kini judul generik hitungan
  berkas, tanpa nama berkas/lokasi. Custom action Android 14+
  dilewati: aksi Raya (Share Aman) sudah terjadi sebelum chooser,
  menambah ikon di chooser hanya menduplikasi.
- **Ordered selection picker (diterapkan)**: picker multi kini
  meminta urutan pilihan pengguna; picker yang mendukung
  (Android 14+ via SDK extension, bawaan lebih baru) menampilkan
  nomor urut dan mengembalikan urutan itu, picker lama
  mengabaikannya. Embedded photo picker dilewati: butuh Android 14+
  SDK Extensions 15 dan mengubah pola broker app-lock yang baru
  tertutup, manfaatnya kecil untuk pemilih sesekali (kolase/batch).
- **Format gambar (sudah sehat)**: AVIF decode mulai Android 12,
  HEIF/HEIC sejak Android 9/10; di Android 11 AVIF jatuh ke
  thumbnail provider di grid dan pesan format tidak didukung yang
  jujur di viewer. Ultra HDR gainmap Android 14+ dengan fallback
  SDR sudah ada di viewer/editor/share.
- **Dilewati dengan alasan**: deteksi screenshot Android 14+
  (Vault dan app-lock sudah `FLAG_SECURE` di semua versi; memberi
  tahu pengguna bahwa ia mengambil screenshot galerinya sendiri
  tidak menambah privasi), drag-and-drop antar aplikasi dan
  clipboard rich content (Raya tidak membaca clipboard; tidak ada
  permukaan tempel gambar), app shortcuts (bukan perbedaan versi),
  activity embedding (list-detail adaptif sudah menutup layar
  besar), notifikasi/FGS dataSync untuk koleksi otomatis (dijaga
  source-check agar tidak terdeklarasi diam-diam).

## Belum teruji perangkat

Perilaku fisik Android 11, 12/12L, 13, 14, 15, 16, dan 17 (izin,
consent, picker fallback, splash, widget launcher, biometrik,
edge-to-edge, predictive back) belum dijalankan di perangkat atau
emulator versi tersebut. Klaim dukungan di atas adalah kesesuaian
kode + lint + CI, bukan device-tested. Vonis POCO F6/HyperOS Bobby
tetap ground truth untuk perangkatnya.

## Sumber

- Izin media granular Android 13: https://developer.android.com/about/versions/13/behavior-changes-13
- Akses sebagian Android 14: https://developer.android.com/about/versions/14/changes/partial-photo-video-access
- Lokasi foto + `setRequireOriginal`: https://developer.android.com/training/data-storage/shared/media#location-info-photos
- Consent kelompok media Android 11+: https://developer.android.com/training/data-storage/use-cases#opt-out-scoped-storage
- Photo picker fallback: https://developer.android.com/reference/kotlin/androidx/activity/result/contract/ActivityResultContracts.PickVisualMedia
- Splash + perubahan Android 12: https://developer.android.com/about/versions/12/behavior-changes-all
- Edge-to-edge Android 15: https://developer.android.com/develop/ui/compose/system/insets
- Predictive back + layar besar Android 16: https://developer.android.com/about/versions/16/behavior-changes-16
- Android 17: https://developer.android.com/about/versions/17/behavior-changes-17
- Predictive back: https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture
- Bahasa per-aplikasi: https://developer.android.com/guide/topics/resources/app-languages
- Share sheet preview + custom actions: https://developer.android.com/training/sharing/send
- Photo picker + ordered selection: https://developer.android.com/training/data-storage/shared/photo-picker
- AVIF Android 12: https://developer.android.com/about/versions/12/summary

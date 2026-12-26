# Koleksi orang dari wajah — riset dan keputusan (25 Des 2026)

Pertanyaan awal: koleksi otomatis dari pengenalan wajah, harus unduh model
atau ada yang tetap enteng?

## Jawaban singkat

Bisa enteng. Keputusan awal unduhan model sekali sesudah opt-in **diganti
25 Des 2026** sesudah batas APK ditetapkan 25 MB (kisaran 15 MB masih
oke) dan pemindaian pertama di perangkat uji POCO F6 gagal: model embedding kini
**dibundel di assets**, kelas kegagalan unduhan/jaringan/SHA di perangkat
hilang. Opt-in privasi sebelum pemindaian pertama tetap wajib.

| Bagian | Pilihan | Tambahan APK | Unduhan sekali |
| --- | --- | ---: | ---: |
| Deteksi wajah | ML Kit Face Detection **unbundled** (Play services) | ±800 KB | model via Play services |
| Runtime embedding | LiteRT in Google Play services (`play-services-litert:17.0.0`) | klien kecil, runtime tidak dibundel (±8 MB lebih kecil dari runtime bundel) | — |
| Embedding wajah | MobileFaceNet float32, 112×112 → 128-d, Qualcomm AI Hub | model 3.988.392 byte di assets | — |

Bandingkan jalur bundel penuh, diukur dari artefak Maven sebenarnya
25 Des 2026: ML Kit bundled AAR 17,7 MB (native arm64 8,5 MB + model
±3,9 MB), runtime LiteRT bundel native arm64 5,6 MB, model embedding
4,0 MB — total mentah ±22 MB di atas APK dasar, tidak masuk akal untuk
satu fitur dan menembus batas 25 MB. Karena itu deteksi + runtime tetap
dari Play services, yang dibundel hanya model embedding. Kegagalan NPE
pertama ditutup dengan mengembalikan transitif compile yang sempat
dipangkas (Guava/ai-delivery/litert-compatibility/WorkManager/Room/
fragment) dan menyatakan modul wajah ML Kit di manifest.

## Sumber

- ML Kit bundled vs unbundled, ukuran ±800 KB vs ±6,9 MB:
  https://developers.google.com/ml-kit/vision/face-detection/android
- LiteRT in Google Play services, runtime tidak masuk APK:
  https://developers.google.com/edge/litert/android/compiled_model_java
- MobileFaceNet Qualcomm AI Hub: 112×112, embedding 128-d, LFW 99,48%,
  model float 4 MB: https://huggingface.co/qualcomm/MobileFaceNet
- Arsip model yang dipakai:
  `https://qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/mobile_facenet/releases/v0.62.2/mobile_facenet-tflite-float.zip`
  SHA-256 `mobile_facenet.tflite`:
  `2254b01065c1f69ff501e9501042441b85323710e3d5a7b6be04a5084b647651`
  (diverifikasi di perangkat sebelum dipakai; lisensi Apache-2.0 menurut
  catatan distribusi model Qualcomm).
- Alternatif yang ditolak: MediaPipe BlazeFace short-range 230 KB Apache-2.0
  hanya deteksi (tetap butuh runtime + embedding); InsightFace
  buffalo_l/antelopev2 seperti Immich akurat tapi bobotnya tidak bebas
  redistribusi/komersial dan jauh lebih berat; FaceNet/ArcFace-R100
  puluhan MB.

## Arsitektur (pembanding Immich/Ente, bukan copy)

Deteksi → crop wajah → embedding → clustering centroid inkremental
(keluarga DBSCAN, ambang cosine 0,55, minimal 2 wajah per orang) →
koleksi orang yang bisa dinamai, digabung, disembunyikan. Orang lama
dikenali lagi lewat centroid tersimpan agar nama stabil.

## Privasi

- Opt-in eksplisit sebelum pemindaian pertama; model sudah di dalam APK,
  tidak ada unduhan model.
- Wajah dan embedding tidak pernah meninggalkan perangkat. Fitur ini
  tidak membuka jaringan sendiri; modul deteksi/runtime datang dari
  Google Play services.
- Embedding tersimpan terenkripsi AES-GCM (kunci AndroidKeyStore) di
  penyimpanan privat tanpa backup; bisa dihapus total dari UI.
- Hanya foto yang sedang terlihat di galeri yang dipindai: Vault, arsip,
  album tersembunyi, dan sampah tidak ikut; akses media sebagian dihormati
  karena sumbernya daftar foto yang memang terlihat.
- Pemindaian bertahap dengan progres, bisa dibatalkan, tidak memblokir
  buka galeri.

## Batas jujur

- Butuh Google Play services (deteksi + runtime). Perangkat tanpa Play
  services tidak bisa memakai fitur ini; galeri lain tidak terpengaruh.
  Foto dan embedding tidak meninggalkan perangkat, tetapi ML Kit dapat
  mengirim metrik penggunaan API ke Google sesuai ketentuannya — jadi
  klaimnya bukan "tanpa Google sama sekali".
- Bundel penuh deteksi+runtime+model ±22 MB mentah (diukur di atas),
  menembus batas 25 MB; karena itu hanya model embedding yang dibundel.
- Akurasi pengelompokan di foto nyata POCO F6 belum teruji perangkat;
  ambang 0,55 adalah titik awal dari praktik MobileFaceNet, bukan hasil
  pengukuran library di perangkat uji.

## Ukuran APK

Keputusan 25 Des 2026: batas APK 25 MB, kisaran 15 MB masih oke,
sekecil mungkin yang masuk akal untuk fiturnya. Pemangkasan transitif
runtime wajah dibatalkan karena mematahkan pemindaian di perangkat;
yang dipertahankan hanya exclude native x86/x86_64 LiteRT (emulator).
Gate ukuran di CI: peringatan di atas 22 MB, gagal di atas 25 MB.

## Akar NPE 26 Des 2026 + pengelompokan otomatis

Diagnostik perangkat uji POCO (build 9fccacf, tahap berlabel ModelHash, NPE
`getClass()` on null, 0 dari 0 foto) ternyata bukan hash dan bukan modul
belum terpasang: hash lolos, lalu `FaceDetection.getClient()` meledak.
ML Kit menemukan component registrar-nya (FaceRegistrar,
VisionCommonRegistrar, CommonComponentRegistrar) lewat **nama kelas di
meta-data manifest** `MlKitComponentDiscoveryService`, bukan rujukan
kode, jadi R8 membuang/mengganti namanya di build minified dan
`MlKit.initialize` tidak mendaftarkan apa pun. Perbaikan: aturan keep
registrar + discovery service di `proguard-rules.pro`, tahap diagnostik
MlKitInit/DetectorCreate dipisah dari ModelHash, dan kegagalan
inisialisasi tidak lagi ditelan `runCatching`. Guard:
`scripts/check-people-privacy.py`.

Sejak 26 Des 2026 pengelompokan Orang + Sumber AI **otomatis di belakang
layar** (`AutoCollectionsWorker`, WorkManager foreground `dataSync`,
progres + jeda di bilah notifikasi). Opt-in wajah tetap sekali di awal;
sesudah itu pemicu aplikasi dibuka (sesudah gerbang kunci, ditunda),
tab Kamu dibuka, dan berkala 12 jam (baterai tidak rendah) menjalankan
satu antrean unik. File gagal baca/foto rusak diingat per revisi agar
otomatisnya berhenti, foto yang diedit dipindai ulang lewat token
revisi, data foto terhapus dibersihkan hanya saat akses media penuh,
dan hapus data wajah menaikkan generasi agar checkpoint worker lama
tidak membangkitkannya. Jeda bersifat persisten (tersimpan, pemicu pasif
tidak menghidupkan lagi; aksi Jeda/Lanjutkan notifikasi lewat
`AutoCollectionsActionReceiver` tidak diekspor) dan ada saklar
`autoCollectionsEnabled` di Pengaturan → Koleksi & hapus; worker
menghormati keduanya lewat gerbang `autoCollectionsShouldRun`.

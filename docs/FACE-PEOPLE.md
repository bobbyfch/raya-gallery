# Koleksi orang dari wajah — riset dan keputusan (25 Des 2026)

Pertanyaan Bobby: koleksi otomatis by pengenalan wajah, harus download model
atau ada yang tetap enteng?

## Jawaban singkat

Bisa enteng, dengan unduhan model sekali sesudah opt-in:

| Bagian | Pilihan | Tambahan APK | Unduhan sekali |
| --- | --- | ---: | ---: |
| Deteksi wajah | ML Kit Face Detection **unbundled** (Play services) | ±800 KB | model via Play services |
| Runtime embedding | LiteRT in Google Play services (`play-services-litert:17.0.0`) | klien kecil, runtime tidak dibundel (±8 MB lebih kecil dari runtime bundel) | — |
| Embedding wajah | MobileFaceNet float32, 112×112 → 128-d, Qualcomm AI Hub | 0 | zip 3,72 MB, model 3.988.392 byte |

Bandingkan jalur bundel penuh: ML Kit bundled +6,9 MB, runtime LiteRT bundel
beberapa MB per ABI, model 4 MB — APK Raya (9,9 MB) akan melewati disiplin
12 MB. Jalur terpilih menjaga APK di kisaran ±10,8 MB (diukur dari Nightly
sebenarnya, bukan estimasi).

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

- Opt-in eksplisit sebelum unduhan dan pemindaian pertama; ukuran unduhan
  dinyatakan di UI.
- Wajah dan embedding tidak pernah meninggalkan perangkat. Satu-satunya
  jaringan fitur ini adalah unduhan model dari URL tetap di atas.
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
- Bundel penuh (BlazeFace full-range 1,08 MB + MobileFaceNet 3,99 MB +
  runtime) diperkirakan membawa APK ke ±15,6 MB, melewati disiplin 12 MB;
  karena itu model embedding diunduh saat opt-in, bukan dibundel.
- Akurasi pengelompokan di foto nyata POCO F6 belum teruji perangkat;
  ambang 0,55 adalah titik awal dari praktik MobileFaceNet, bukan hasil
  pengukuran library Bobby.

## Ukuran APK

Keputusan Bobby 25 Des 2026: batas 12 MB bukan gerbang keras, yang
penting APK sekecil mungkin yang masuk akal untuk fiturnya. Pemangkasan
yang aman tetap dipertahankan (transitif WorkManager/Room/aset Play,
native x86/armeabi runtime wajah, modul kompatibilitas TFLite lama);
kebenaran fitur dan lisensi tidak dikorbankan demi angka. Gate ukuran
di CI menjadi peringatan di atas 12 MB, bukan kegagalan.

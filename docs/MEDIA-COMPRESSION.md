# Konversi & kompres media

Dari Alat → Konversi & kompres, pilih Foto atau Video. Raya memakai pemilih media Android; tidak memerlukan upload atau akses penuh galeri.

- Foto: JPG / PNG / WebP, pilihan sisi maksimum, kualitas untuk format lossy dan target ukuran opsional. PNG memakai pengodean lossless. Mesin membatasi hasil maksimal 8MP untuk menjaga penggunaan memori. Jika target tidak tercapai, salinan tidak disimpan; pengguna dapat menyesuaikan pilihan.
- Video: MP4 dengan H.264 atau H.265 apabila encoder tersedia di perangkat. Resolusi sisi pendek maksimum 480 / 720 / 1080, tanpa upscaling, sisi panjang dibatasi sekitar 1920 px. Audio tidak dimatikan; dukungan decoding, encoding dan HDR bergantung pada perangkat. Raya menampilkan codec dan ukuran hasil aktual.
- Mode "Lebih kecil" tidak menyimpan jika ukuran asli diketahui dan salinan sama besar atau lebih besar. Mode "Ubah format" mengizinkan hasil yang lebih besar. Target video adalah perkiraan dari bitrate, durasi, dan overhead; bukan ukuran yang dijamin.
- Salinan foto disimpan ke Pictures/Raya, video ke Movies/Raya. File asli tidak diubah. Pemrosesan menggunakan berkas sementara dan MediaStore pending; pembatalan atau kegagalan prapublikasi menghapus hasil sementara.

## Verifikasi perangkat yang masih diperlukan

Uji Android 11 dan Android 13+, perangkat dengan/tanpa encoder HEVC, video portrait/landscape/kecil/HDR/tanpa audio, gambar transparan PNG dan JPG/WebP, target terjangkau/tidak terjangkau, pilih URI dengan izin parsial, batalkan saat proses, ruang hampir penuh, serta keyboard/font besar. Pastikan ukuran dan codec hasil sesuai pembacaan actual, salinan dapat dibuka, dan file asli tidak berubah. Jangan mengklaim dukungan codec di perangkat hanya karena encoder terdaftar.

Rujukan: [Media3 Transformer supported formats](https://developer.android.com/media/media3/transformer/supported-formats), [Media3 transformations](https://developer.android.com/media/media3/transformer/transformations), [DefaultEncoderFactory](https://developer.android.com/reference/androidx/media3/transformer/DefaultEncoderFactory.Builder), [Presentation](https://developer.android.com/reference/androidx/media3/effect/Presentation).

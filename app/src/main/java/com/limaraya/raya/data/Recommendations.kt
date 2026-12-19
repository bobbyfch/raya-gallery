package com.limaraya.raya.data

/**
 * Nilai rekomendasi per setting. Bawaan RayaSettings adalah
 * rekomendasi desain Limaraya; yang menyesuaikan perangkat hanya
 * performa/kualitas, dengan aturan tertulis di sini dan diuji unit.
 */
data class DeviceProfile(
    val ramGb: Double,
    val refreshHz: Float,
    val densityDpi: Int,
    val freeStorageGb: Double,
)

fun recommendedSettings(
    current: RayaSettings,
    device: DeviceProfile,
): RayaSettings {
    val defaults = RayaSettings(language = current.language)
    val cacheMb = when {
        device.ramGb < 4.0 -> 128
        device.ramGb < 6.0 -> 256
        device.ramGb < 10.0 -> 384
        else -> 512
    }
    return defaults.copy(
        // Kepadatan tinggi = layar tajam, 3 kolom album tetap terbaca;
        // kepadatan rendah 2 kolom agar cover tidak kekecilan.
        albumColumns = if (device.densityDpi >= 400) 3 else 2,
        // GIF animasi di grid mahal di RAM kecil.
        gifAutoplay = device.ramGb >= 4.0,
        // Refresh rendah: gerak penuh terasa patah, kurangi.
        motion = if (device.refreshHz in 1f..70f) {
            MotionMode.Ringan
        } else {
            MotionMode.Penuh
        },
        thumbCacheLimitMb = cacheMb,
        // Salinan Share Aman+: sisi panjang mengikuti RAM decode.
        amanPlusMaxSide = if (device.ramGb < 4.0) 1600 else 2048,
        amanPlusQuality = 85,
        maxZoom = 6f,
    )
}

/** Alasan singkat rekomendasi yang menyesuaikan perangkat. */
fun recommendationReasons(device: DeviceProfile): List<Pair<String, String>> =
    listOf(
        "Thumbnail cache follows your RAM (${device.ramGb.toInt()} GB)." to
            "Cache thumbnail mengikuti RAM kamu (${device.ramGb.toInt()} GB).",
        "Album columns follow screen density (${device.densityDpi} dpi)." to
            "Kolom album mengikuti kepadatan layar (${device.densityDpi} dpi).",
        "Motion and GIF autoplay follow refresh rate and RAM." to
            "Gerak dan autoplay GIF mengikuti refresh rate dan RAM.",
        "Everything else is the Limaraya design default." to
            "Sisanya bawaan desain Limaraya.",
    )

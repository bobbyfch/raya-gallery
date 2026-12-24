package com.limaraya.raya.data

enum class GalleryPerformanceMode {
    Automatic, BatterySaver, HighQuality;

    val label: String get() = when (this) {
        Automatic -> t("Automatic", "Otomatis")
        BatterySaver -> t("Battery saver", "Hemat baterai")
        HighQuality -> t("High quality", "Kualitas tinggi")
    }
}

/** Only the grid preview changes. Viewer, export and original files stay independent. */
internal data class GalleryPreviewPolicy(
    val movingSize: Int,
    val settledSize: Int,
    val prefetch: Boolean,
) {
    companion object {
        fun resolve(mode: GalleryPerformanceMode, powerSave: Boolean, cellSize: Int): GalleryPreviewPolicy {
            val full = cellSize.coerceIn(128, 1024)
            fun fraction(numerator: Int, denominator: Int): Int =
                ((full * numerator / denominator / 64) * 64).coerceIn(128, full)
            val conserving = mode == GalleryPerformanceMode.BatterySaver ||
                (mode == GalleryPerformanceMode.Automatic && powerSave)
            return when {
                conserving -> fraction(3, 4).let { GalleryPreviewPolicy(it, it, false) }
                mode == GalleryPerformanceMode.HighQuality -> GalleryPreviewPolicy(full, full, !powerSave)
                // One stable, provider-friendly decode tier per tile. Avoid
                // restarting every visible request when the fling settles.
                else -> minOf(full, 768).let { GalleryPreviewPolicy(it, it, true) }
            }
        }
    }
}

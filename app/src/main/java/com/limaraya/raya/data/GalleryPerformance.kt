package com.limaraya.raya.data

enum class GalleryPerformanceMode {
    Automatic, BatterySaver, HighQuality;

    val label: String get() = when (this) {
        Automatic -> t("Automatic", "Otomatis")
        BatterySaver -> t("Battery saver", "Hemat baterai")
        HighQuality -> t("High quality", "Kualitas tinggi")
    }
}

/** Android thermal levels are stable platform constants: MODERATE = 2.
 * Optional gallery work yields to heat, Battery Saver or a genuinely low battery.
 * Unknown battery/thermal signals never masquerade as low battery. */
internal fun galleryShouldConserve(
    powerSave: Boolean, batteryLevel: Int, batteryScale: Int, charging: Boolean, thermalStatus: Int,
): Boolean = powerSave || thermalStatus >= 2 ||
    (!charging && batteryLevel >= 0 && batteryScale > 0 &&
        batteryLevel * 100L <= batteryScale * 15L)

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

/** What a resume/permission tick must do about the library query. */
internal enum class StartupLoadAction { ReviewScope, Reload, Skip }

/**
 * A hot resume with unchanged full access needs no new MediaStore scan:
 * the ContentObserver already reloads on provider changes while the
 * process lives, and a cold process starts with [previous] == null.
 * Limited access always reviews, because the selected set can change
 * without the access enum changing.
 */
internal fun startupLoadAction(
    previous: MediaAccess?,
    current: MediaAccess,
    reviewingScope: Boolean,
): StartupLoadAction = when {
    reviewingScope -> StartupLoadAction.ReviewScope
    previous == null || previous != current -> StartupLoadAction.Reload
    else -> StartupLoadAction.Skip
}

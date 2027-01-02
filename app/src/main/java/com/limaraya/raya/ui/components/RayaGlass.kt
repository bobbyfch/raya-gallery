package com.limaraya.raya.ui.components

import android.os.Build
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect

/**
 * The capture region is owned by one Compose Android view. Dialogs, modal
 * sheets and popups may inherit composition locals but have separate roots.
 * The glass library maps coordinates relative to its capture root; crossing
 * that boundary throws even when both coordinates are attached.
 */
internal val LocalRayaGlassHost = staticCompositionLocalOf<View?> { null }

// The library paints registered glass after the entire content tree. Keep
// foregrounds out of that global overlay whenever another surface obscures them.
internal val LocalRayaGlassUnoccluded = staticCompositionLocalOf { true }

internal fun drawerOccludesGlass(
    widthPx: Int,
    offsetPx: Float,
    closed: Boolean,
    targetClosed: Boolean,
): Boolean = !closed || !targetClosed ||
    (widthPx > 0 && offsetPx.isFinite() && offsetPx > -widthPx + 0.5f)


@Composable
internal fun rayaGlassCaptureAvailable(): Boolean {
    val host = LocalRayaGlassHost.current
    return Build.VERSION.SDK_INT >= 33 && host != null && host === LocalView.current &&
        LocalRouteActive.current && LocalRayaGlassUnoccluded.current
}

/**
 * Liquid glass asli (shayann07/liquidglass 2.0.0, Apache-2.0):
 * refraksi shader iOS 26/27. Sesuai HIG: hanya lapisan fungsional
 * yang melayang di atas konten — dock, bar judul, tombol chrome,
 * segmented/rak, search pill, tombol sekunder, sheet/drawer.
 * Konten (grid, kartu, daftar) tidak pernah glass.
 *
 * LiquidGlassTheme di RayaTheme merekam latar sekali per frame dan
 * menurunkan resolusi sendiri saat frame telat. Di bawah Android 13
 * library menggambar permukaan polos; kontras tinggi memakai
 * permukaan solid geometri sama di pemanggil.
 */
@Composable
internal fun Modifier.rayaGlass(
    shape: Shape,
    clarity: Float = 0.35f,
    interactive: Boolean = false,
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    // No cross-window or obscured-route sampling: use in-place translucent
    // material. Native drawing order then correctly clips the background.
    if (!rayaGlassCaptureAvailable()) {
        return this.background(surface.copy(alpha = 0.92f), shape)
    }
    // Di dark mode refraksi mencerahkan latar sampai bar terlihat
    // seperti pita terang asing; tint lebih pekat + clarity turun
    // menjaga glass tetap sekeluarga permukaan gelapnya.
    val dark = surface.luminance() < 0.5f
    val glass = Glass.Regular.clarity(if (dark) clarity * 0.45f else clarity)
        .tint(surface.copy(alpha = if (dark) 0.62f else 0.32f))
    return this.glassEffect(
        if (interactive) glass.interactive() else glass,
        shape,
    )
}

@Composable
internal fun Modifier.rayaBarGlass(enabled: Boolean): Modifier {
    if (!enabled) return this
    return this.rayaGlass(RoundedCornerShape(percent = 50))
}

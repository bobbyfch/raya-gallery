package com.limaraya.raya.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect

/**
 * Liquid glass asli (shayann07/liquidglass 2.0.0, Apache-2.0):
 * refraksi shader iOS 26/27, bukan blur biasa. Hanya pill navigasi
 * melayang yang memakai glass; grid foto tidak pernah jadi permukaan
 * glass. LiquidGlassTheme di RayaTheme merekam latar sekali per
 * frame dan menurunkan resolusi sendiri saat frame telat.
 *
 * Di bawah Android 13 library menggambar permukaan polos; kontras
 * tinggi/seleksi memakai permukaan solid geometri sama di pemanggil.
 */
@Composable
internal fun Modifier.rayaBarGlass(enabled: Boolean): Modifier {
    if (!enabled) return this
    val surface = MaterialTheme.colorScheme.surface
    return this.glassEffect(
        Glass.Regular.clarity(0.35f).tint(surface.copy(alpha = 0.32f)),
        RoundedCornerShape(percent = 50),
    )
}

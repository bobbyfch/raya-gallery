package com.limaraya.raya.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** Only for full-screen dialogs whose opaque Surface fills the window and
 * whose children consume safeDrawing insets. Regular dialogs retain their scrim. */
@Composable
internal fun RayaFullscreenDialogBars(background: Color) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val light = background.luminance() > .5f
    DisposableEffect(window, light) {
        WindowCompat.enableEdgeToEdge(window)
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        onDispose { }
    }
}

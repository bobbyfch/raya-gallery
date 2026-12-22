package com.limaraya.raya.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

// Predictive back can compose the previous entry before it becomes current.
// Its selection/dialog BackHandlers must not take ownership of the live gesture.
internal val LocalRouteActive = staticCompositionLocalOf { true }

@Composable
internal fun ActiveRouteBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled = LocalRouteActive.current && enabled, onBack = onBack)
}

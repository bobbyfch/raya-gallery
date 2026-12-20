package com.limaraya.raya.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Rhythm shared by the gallery chrome; screen-specific density stays opt-in. */
internal object Bloom {
    val gutter = 16.dp
    val compactGutter = 12.dp
    val area = 24.dp
    val step = 8.dp
    val fine = 4.dp
    val target = 48.dp
    val icon = 22.dp
    val smallIcon = 18.dp
    val toolRadius = 10.dp
    val panelRadius = 16.dp
    val sheetRadius = 24.dp
    val mediaDark = Color(0xFF161616)
    val mediaLight = Color(0xFFFAFAFA)
    val paper = Color(0xFFFAFAFE) // median of the source Bloom tile backing
    val ink = Color(0xFF191C24)
}

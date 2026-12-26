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
    // Apple Photos language, Raya tokens: translucent chrome over content,
    // pill controls, one card radius family. Alpha only, never blur in grid.
    const val chromeAlpha = 0.86f
    const val chromeAlphaDark = 0.82f
    val cardRadius = 16.dp
    val capsuleRadius = 28.dp
    // Gallery chrome uses Kala's production palette; media stages retain neutral,
    // hue-free backgrounds to avoid changing the perception of photographs.
    val artisticBlue = Color(0xFF2948B8)
    val deepBlue = Color(0xFF111B42)
    val flowerBlue = Color(0xFF8195E7)
    val paleBlue = Color(0xFFBAC7F4)
    val mist = Color(0xFFE8EDFC)
    val paper = Color.White
    val ink = Color(0xFF111318)
    val dark = Color(0xFF18191B)
    val mediaDark = Color(0xFF161616)
    val mediaLight = Color.White
    const val motionFeedback = 120
    const val motionStandard = 200
}

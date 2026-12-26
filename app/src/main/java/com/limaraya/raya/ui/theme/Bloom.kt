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
    // Shared control geometry. Capsules always use PillShape (radius is
    // exactly half the visual height); touch bounds stay at least 48dp
    // even when the painted pill is shorter.
    val controlHeight = 48.dp
    val segmentedTrackHeight = 44.dp
    val segmentedActiveHeight = 36.dp
    val choiceChipHeight = 36.dp
    val searchHeight = 48.dp
    val compactTileHeight = 56.dp
    // 22 icon + 2 + 20 title + 2 + 36 two-line subtitle + 22 padding.
    val toolTileHeight = 104.dp
    // 6 top + 20 title + 1 + 18 subtitle + 2 bottom.
    val captionHeight = 47.dp
    val utilityRowHeight = 64.dp
    // Apple Photos language, Raya tokens: translucent chrome over content,
    // pill controls, one card radius family. Alpha only, never blur in grid.
    const val chromeAlpha = 0.86f
    const val chromeAlphaDark = 0.82f
    val cardRadius = 16.dp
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

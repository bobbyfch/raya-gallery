package com.limaraya.raya.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Rhythm shared by the gallery chrome; screen-specific density stays opt-in.
 * Skala spacing terkunci kelipatan 4 (2 hanya celah grid foto):
 * fine 4 · step 8 · compactGutter 12 · gutter 16 · area 24 · section 32.
 * Margin konten selalu gutter 16, jarak antar-blok step 8, antar-section
 * area 24. Nilai di luar skala (6/10/14/18/20) untuk padding = slop.
 */
internal object Bloom {
    val gutter = 16.dp
    val compactGutter = 12.dp
    val area = 24.dp
    val section = 32.dp
    val step = 8.dp
    val fine = 4.dp
    val target = 48.dp
    // Ikon 24dp stroke 2,0 (generator Iconoir diskala 4/3 dari 1,5):
    // bobot setara ikon X/Material, tidak tipis di atas foto.
    val icon = 24.dp
    val smallIcon = 20.dp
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
    // 6 top + 20 title + 1 + 18 subtitle + 2 bottom.
    val captionHeight = 47.dp
    val utilityRowHeight = 64.dp
    // X anatomy, Raya tokens: flat edge-to-edge chrome, pill controls,
    // one card radius family. Alpha chrome everywhere except the bottom
    // bar, whose glass blur is confined to its own strip (RayaGlass).
    const val chromeAlpha = 0.92f
    const val chromeAlphaDark = 0.90f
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
    // Ramp netral Kala "Kertas tinta": tinta, abu teks, abu garis, awan abu.
    val inkSoft = Color(0xFF404750)
    val inkLine = Color(0xFFA7AFBC)
    val inkMist = Color(0xFFE2E5E9)
    val dark = Color(0xFF111318)
    val mediaDark = Color(0xFF161616)
    val mediaLight = Color.White
    const val motionFeedback = 120
    const val motionStandard = 200
}

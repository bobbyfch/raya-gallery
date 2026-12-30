package com.limaraya.raya.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassDefaults
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource

/**
 * Satu-satunya permukaan glass Raya: bar bawah rata tepi.
 *
 * Haze 2.3 (Chris Banes) dipilih karena modular (core + glass saja,
 * tanpa artifact material3 tambahan), Glass-nya sudah stabil sejak
 * 2.1, dan mode Performance memang dibuat untuk konten yang bergerak
 * cepat di belakangnya — persis grid foto yang di-fling. Grid tidak
 * pernah diblur; yang diblur hanya strip bar di bawahnya.
 *
 * Privasi: retention ClearWhenUnavailable, jadi saat sumbernya hilang
 * (pindah rute, kunci aplikasi) bar tidak menahan piksel foto terakhir.
 */
internal val LocalRayaHazeState = staticCompositionLocalOf<HazeState?> { null }

/** Tandai konten utama sebagai sumber glass bar bawah. */
@Composable
internal fun Modifier.rayaGlassSource(): Modifier {
    val state = LocalRayaHazeState.current ?: return this
    return this.hazeSource(state)
}

/**
 * Glass rata tepi untuk bar bawah. Tanpa sumber terdaftar (rute tanpa
 * konten terdaftar, kontras tinggi) pemanggil memakai permukaan solid
 * dengan geometri yang sama, jadi tidak ada lompatan layout.
 */
@Composable
internal fun Modifier.rayaBarGlass(enabled: Boolean): Modifier {
    val state = LocalRayaHazeState.current
    if (!enabled || state == null) return this
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val style = remember(surface, dark) {
        GlassStyle.regular.then {
            // Bar rata tepi ala X: sudut nol, tepi keras, tanpa outline
            // melayang. Garis rambut di atas bar digambar terpisah.
            shape(RoundedCornerShape(0.dp))
            // Retain refraction/blur and tune the light/dark palette. Dark
            // grading must follow Raya's palette even when system appearance
            // is light; don't let bright media or the ambient lift wash it out.
            edgeSoftness(0.dp)
            edgeOutline(Color.Transparent, 0.dp)
            rimHighlight(0f, 0.dp, 0f)
            backgroundColor(surface)
            fallbackColor(surface)
            if (dark) {
                contrast(-0.31f)
                whitePoint(-0.23f)
                chromaMultiplier(1.25f)
                ambientResponse(0f)
                specularIntensity(0.12f)
            } else {
                contrast(GlassDefaults.contrast)
                whitePoint(GlassDefaults.whitePoint)
                chromaMultiplier(GlassDefaults.chromaMultiplier)
                ambientResponse(GlassDefaults.ambientResponse)
                specularIntensity(GlassDefaults.specularIntensity)
            }
            tint(surface.copy(alpha = if (dark) 0.84f else 0.74f))
        }
    }
    return this.hazeGlass(
        input = HazeInput.Sources(
            state = state,
            retention = HazeSourceRetention.ClearWhenUnavailable,
        ),
        style = style,
        performanceMode = HazePerformanceMode.Performance,
    )
}

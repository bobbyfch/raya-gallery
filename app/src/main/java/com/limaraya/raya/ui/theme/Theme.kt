package com.limaraya.raya.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import com.limaraya.raya.R
import com.limaraya.raya.data.AccentMode
import com.limaraya.raya.data.FontMode
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.ThemeMode
import com.limaraya.raya.data.accentSeedArgb
import com.limaraya.raya.data.isDarkTheme
import androidx.compose.ui.graphics.lerp

/** Mode gerak efektif untuk komponen yang menganimasikan sendiri. */
val LocalMotionMode = staticCompositionLocalOf { MotionMode.Penuh }

// Biru lembut Limaraya sebagai aksen bawaan alternatif Material You.
private val LimarayaBlue = Color(0xFF8FBCE8)
private val LimarayaPink = Color(0xFFE8B4C8)

private fun limarayaLight(): ColorScheme = lightColorScheme(
    primary = Color(0xFF3D6FB4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6F8),
    onPrimaryContainer = Color(0xFF12365E),
    secondary = Color(0xFF8A5A72),
    secondaryContainer = Color(0xFFF6DFE9),
    onSecondaryContainer = Color(0xFF3D1F2C),
    tertiary = Color(0xFF4E7A6B),
    background = Color(0xFFF7F9FC),
    surface = Color(0xFFF7F9FC),
    surfaceVariant = Color(0xFFE1E8F2),
    onSurfaceVariant = Color(0xFF46536A),
)

private fun limarayaDark(amoled: Boolean): ColorScheme = darkColorScheme(
    primary = LimarayaBlue,
    onPrimary = Color(0xFF0B2A4A),
    primaryContainer = Color(0xFF24466E),
    onPrimaryContainer = Color(0xFFD6E6F8),
    secondary = LimarayaPink,
    secondaryContainer = Color(0xFF5A3547),
    onSecondaryContainer = Color(0xFFF6DFE9),
    tertiary = Color(0xFF9CC9B8),
    background = if (amoled) Color.Black else Color(0xFF10141C),
    surface = if (amoled) Color.Black else Color(0xFF10141C),
    surfaceVariant = if (amoled) Color(0xFF14181F) else Color(0xFF232B38),
    onSurfaceVariant = Color(0xFFB9C4D6),
)

private val RayaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

/**
 * Font guidelines Limaraya (Ruang 1.0 Final), dibundel lokal OFL 1.1
 * (lisensi di docs/licenses + assets/licenses), subset latin agar APK
 * tetap kecil — total ±350 KB untuk tujuh berkas:
 * - Manrope: display & judul.
 * - DM Sans: body & UI.
 * - Fraunces italic: HANYA aksen kecil (tagline), bukan body.
 */
val ManropeFamily = FontFamily(
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

val DmSansFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

/** Aksen italic kecil saja (mis. tagline About/Tools), jangan body. */
val FrauncesAccentFamily = FontFamily(
    Font(
        R.font.fraunces_italic_medium,
        FontWeight.Medium,
        FontStyle.Italic,
    ),
)

private fun displayStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Bold,
) = TextStyle(
    fontFamily = ManropeFamily,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = (-0.2).sp,
)

private fun bodyStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = DmSansFamily,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
)

private val RayaTypography = Typography(
    displayLarge = displayStyle(56, 62, FontWeight.ExtraBold),
    displayMedium = displayStyle(44, 50, FontWeight.ExtraBold),
    displaySmall = displayStyle(36, 42, FontWeight.ExtraBold),
    headlineLarge = displayStyle(32, 38),
    headlineMedium = displayStyle(28, 34),
    headlineSmall = displayStyle(24, 30),
    titleLarge = displayStyle(21, 27),
    titleMedium = displayStyle(16, 22, FontWeight.SemiBold),
    titleSmall = bodyStyle(14, 20, FontWeight.Bold),
    bodyLarge = bodyStyle(16, 24),
    bodyMedium = bodyStyle(14, 20),
    bodySmall = bodyStyle(12, 17),
    labelLarge = bodyStyle(14, 20, FontWeight.Medium),
    labelMedium = bodyStyle(12, 16, FontWeight.Medium),
    labelSmall = bodyStyle(11, 15, FontWeight.Medium),
)

/** Reduced motion sistem: skala animasi 0 di Pengaturan pengembang/aksesibilitas. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

private fun accentScheme(seed: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val base = if (dark) limarayaDark(amoled) else limarayaLight()
    // Semua token turunan aksen diturunkan dari seed yang sama. Versi
    // lama hanya mengganti primary: secondaryContainer tetap pink,
    // surfaceVariant tetap biru-abu, jadi switch/chip/bar terlihat
    // tidak konsisten saat aksen diganti (laporan Bobby).
    // Primary disesuaikan luminansinya agar kontras di kedua tema:
    // di gelap dicerahkan, di terang digelapkan secukupnya.
    val primary = if (dark) {
        lerp(seed, Color.White, 0.35f)
    } else {
        lerp(seed, Color.Black, 0.12f)
    }
    val onContainer = if (dark) {
        lerp(seed, Color.White, 0.72f)
    } else {
        lerp(seed, Color.Black, 0.38f)
    }
    return base.copy(
        primary = primary,
        onPrimary = if (dark) Color(0xFF10141C) else Color.White,
        primaryContainer = lerp(base.background, seed, if (dark) 0.42f else 0.22f),
        onPrimaryContainer = onContainer,
        secondary = lerp(primary, base.onSurface, 0.30f),
        onSecondary = if (dark) Color(0xFF10141C) else Color.White,
        secondaryContainer = lerp(base.background, seed, if (dark) 0.30f else 0.14f),
        onSecondaryContainer = onContainer,
        tertiary = lerp(primary, base.background, 0.35f),
        onTertiary = if (dark) Color(0xFF10141C) else Color.White,
        tertiaryContainer = lerp(base.background, seed, if (dark) 0.24f else 0.10f),
        onTertiaryContainer = onContainer,
        surfaceVariant = lerp(base.surfaceVariant, seed, if (dark) 0.16f else 0.10f),
        outline = lerp(base.outline, seed, 0.35f),
        outlineVariant = lerp(base.outlineVariant, seed, 0.22f),
        inversePrimary = lerp(seed, Color.White, if (dark) 0.15f else 0.45f),
        surfaceTint = primary,
    )
}

/** Neutral UI palette; theme still controls light, dark and pure OLED black. */
private fun monochromeScheme(dark: Boolean, amoled: Boolean): ColorScheme {
    val base = if (dark) limarayaDark(amoled) else limarayaLight()
    fun gray(light: Int, night: Int): Color {
        val v = if (dark) night else light
        return Color(v, v, v)
    }
    val surface = if (amoled) Color.Black else gray(250, 18)
    val onSurface = gray(28, 237)
    val primary = gray(47, 229)
    val onPrimary = gray(255, 25)
    val container = gray(229, 65)
    val onContainer = gray(28, 246)
    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = container, onPrimaryContainer = onContainer,
        secondary = gray(65, 217), onSecondary = onPrimary,
        secondaryContainer = container, onSecondaryContainer = onContainer,
        tertiary = gray(79, 204), onTertiary = onPrimary,
        tertiaryContainer = container, onTertiaryContainer = onContainer,
        background = surface, onBackground = onSurface,
        surface = surface, onSurface = onSurface,
        surfaceVariant = gray(233, 44), onSurfaceVariant = gray(68, 202),
        surfaceDim = gray(218, 17), surfaceBright = gray(250, 55),
        surfaceContainerLowest = gray(255, 10), surfaceContainerLow = gray(245, 22),
        surfaceContainer = gray(239, 31), surfaceContainerHigh = gray(233, 41),
        surfaceContainerHighest = gray(226, 53),
        outline = gray(115, 157), outlineVariant = gray(187, 82),
        inverseSurface = gray(45, 235), inverseOnSurface = gray(245, 26),
        inversePrimary = gray(224, 45), surfaceTint = primary,
    )
}

private fun presetSeed(mode: AccentMode, customArgb: Long): Color? =
    accentSeedArgb(mode, customArgb)?.let { Color(it) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RayaTheme(
    themeMode: ThemeMode = ThemeMode.Sistem,
    accentMode: AccentMode = AccentMode.MaterialYou,
    settings: RayaSettings = RayaSettings(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = isDarkTheme(themeMode, systemDark)
    val amoled = themeMode == ThemeMode.Amoled
    val colors = when {
        accentMode == AccentMode.Monokrom -> monochromeScheme(dark, amoled)
        accentMode == AccentMode.MaterialYou &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynamic = if (dark) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
            if (amoled) {
                dynamic.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceVariant = Color(0xFF14181F),
                )
            } else {
                dynamic
            }
        }
        presetSeed(accentMode, settings.customAccentArgb) != null ->
            accentScheme(presetSeed(accentMode, settings.customAccentArgb)!!, dark, amoled)
        dark -> limarayaDark(amoled)
        else -> limarayaLight()
    }
    val finalColors = if (settings.highContrast) {
        colors.copy(
            onBackground = if (dark) Color.White else Color.Black,
            onSurface = if (dark) Color.White else Color.Black,
            onSurfaceVariant = if (dark) Color(0xFFE8E8E8) else Color(0xFF222222),
            outline = if (dark) Color(0xFFBBBBBB) else Color(0xFF444444),
        )
    } else {
        colors
    }
    val family = when (settings.fontMode) {
        FontMode.Limaraya -> null
        FontMode.DmSans -> DmSansFamily
        FontMode.System -> FontFamily.Default
    }
    val scaledTypography = if (settings.fontScale == 1f && family == null) {
        RayaTypography
    } else {
        // Semua 15 gaya diskalakan; versi lama melewatkan displayMedium/
        // Small, headlineLarge/Small, dan titleSmall sehingga teks bergaya
        // itu tidak ikut berubah saat ukuran huruf digeser.
        Typography(
            displayLarge = RayaTypography.displayLarge.scaled(settings.fontScale, family),
            displayMedium = RayaTypography.displayMedium.scaled(settings.fontScale, family),
            displaySmall = RayaTypography.displaySmall.scaled(settings.fontScale, family),
            headlineLarge = RayaTypography.headlineLarge.scaled(settings.fontScale, family),
            headlineMedium = RayaTypography.headlineMedium.scaled(settings.fontScale, family),
            headlineSmall = RayaTypography.headlineSmall.scaled(settings.fontScale, family),
            titleLarge = RayaTypography.titleLarge.scaled(settings.fontScale, family),
            titleMedium = RayaTypography.titleMedium.scaled(settings.fontScale, family),
            titleSmall = RayaTypography.titleSmall.scaled(settings.fontScale, family),
            bodyLarge = RayaTypography.bodyLarge.scaled(settings.fontScale, family),
            bodyMedium = RayaTypography.bodyMedium.scaled(settings.fontScale, family),
            bodySmall = RayaTypography.bodySmall.scaled(settings.fontScale, family),
            labelLarge = RayaTypography.labelLarge.scaled(settings.fontScale, family),
            labelMedium = RayaTypography.labelMedium.scaled(settings.fontScale, family),
            labelSmall = RayaTypography.labelSmall.scaled(settings.fontScale, family),
        )
    }
    val reducedMotion = rememberReducedMotion()
    MaterialExpressiveTheme(
        colorScheme = finalColors,
        motionScheme = if (reducedMotion || settings.motion != MotionMode.Penuh) {
            MotionScheme.standard()
        } else {
            MotionScheme.expressive()
        },
        shapes = RayaShapes,
        typography = scaledTypography,
    ) {
        CompositionLocalProvider(
            LocalMotionMode provides
                if (reducedMotion) MotionMode.Mati else settings.motion,
            content = content,
        )
    }
}

private fun TextStyle.scaled(factor: Float, family: FontFamily?): TextStyle = copy(
    fontFamily = family ?: fontFamily,
    fontSize = if (fontSize.isSp) (fontSize.value * factor).sp else fontSize,
    lineHeight = if (lineHeight.isSp) (lineHeight.value * factor).sp else lineHeight,
)

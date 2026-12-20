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
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.graphics.luminance

/** Mode gerak efektif untuk komponen yang menganimasikan sendiri. */
val LocalMotionMode = staticCompositionLocalOf { MotionMode.Penuh }

private fun limarayaLight(): ColorScheme = lightColorScheme(
    background = Color(0xFFF7F9FC), onBackground = Color(0xFF182230),
    surface = Color(0xFFF7F9FC), onSurface = Color(0xFF182230),
    surfaceVariant = Color(0xFFE1E8F2), onSurfaceVariant = Color(0xFF46536A),
    surfaceDim = Color(0xFFDFE5EF), surfaceBright = Color(0xFFF7F9FC),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF2F5FA),
    surfaceContainer = Color(0xFFECF0F7), surfaceContainerHigh = Color(0xFFE6EBF4),
    surfaceContainerHighest = Color(0xFFE1E8F2),
    outline = Color(0xFF636F82), outlineVariant = Color(0xFFB6C2D3),
    inverseSurface = Color(0xFF303A49), inverseOnSurface = Color(0xFFF0F4FA),
    error = Color(0xFF9E2934), onError = Color.White,
    errorContainer = Color(0xFFFBDADD), onErrorContainer = Color(0xFF5E111C),
)

private fun limarayaDark(amoled: Boolean): ColorScheme = darkColorScheme(
    background = if (amoled) Color.Black else Color(0xFF10141C),
    onBackground = Color(0xFFE7EEFA),
    surface = if (amoled) Color.Black else Color(0xFF10141C), onSurface = Color(0xFFE7EEFA),
    surfaceVariant = if (amoled) Color(0xFF14181F) else Color(0xFF232B38),
    onSurfaceVariant = Color(0xFFB9C4D6),
    surfaceDim = if (amoled) Color.Black else Color(0xFF10141C),
    surfaceBright = Color(0xFF374253),
    surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF0B1018),
    surfaceContainerLow = Color(0xFF151C27), surfaceContainer = Color(0xFF1A2330),
    surfaceContainerHigh = Color(0xFF232D3B), surfaceContainerHighest = Color(0xFF2C3747),
    outline = Color(0xFF9DABBF), outlineVariant = Color(0xFF49556A),
    inverseSurface = Color(0xFFE1E8F2), inverseOnSurface = Color(0xFF273342),
    error = Color(0xFFFFB3BA), onError = Color(0xFF5C1020),
    errorContainer = Color(0xFF781B2A), onErrorContainer = Color(0xFFFFDADD),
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

private fun blend(from: Color, toward: Color, amount: Float): Color = Color(
    from.red + (toward.red - from.red) * amount,
    from.green + (toward.green - from.green) * amount,
    from.blue + (toward.blue - from.blue) * amount,
)

internal fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

private fun ensureContrast(color: Color, against: Color, toward: Color, minimum: Float): Color {
    if (contrastRatio(color, against) >= minimum) return color
    // Mix in sRGB (opaque), so luminance moves monotonically toward black/white.
    var low = 0f
    var high = 1f
    repeat(12) {
        val middle = (low + high) / 2
        if (contrastRatio(blend(color, toward, middle), against) >= minimum) high = middle
        else low = middle
    }
    return blend(color, toward, high)
}

private fun accentScheme(seed: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val base = if (dark) limarayaDark(amoled) else limarayaLight()
    val toward = if (dark) Color.White else Color.Black
    val onAccent = if (dark) Color.Black else Color.White
    // The brightest dark surface / dimmest light surface is the toughest
    // background for accent-colored text. It also guarantees the fill/on-fill pair.
    val toughest = if (dark) base.surfaceBright else base.surfaceDim
    fun accent(color: Color) = ensureContrast(color, toughest, toward, 4.5f)
    val primary = accent(seed)
    val secondary = accent(blend(seed, base.onSurface, 0.25f))
    val tertiary = accent(blend(seed, base.onSurfaceVariant, 0.44f))
    fun container(weight: Float) = blend(base.surface, seed, weight)
    fun containerInk(color: Color) = ensureContrast(blend(seed, toward, 0.50f), color, toward, 4.5f)
    val primaryContainer = container(if (dark) 0.32f else 0.17f)
    val secondaryContainer = container(if (dark) 0.23f else 0.11f)
    val tertiaryContainer = container(if (dark) 0.16f else 0.07f)
    return base.copy(
        primary = primary, onPrimary = onAccent,
        primaryContainer = primaryContainer, onPrimaryContainer = containerInk(primaryContainer),
        secondary = secondary, onSecondary = onAccent,
        secondaryContainer = secondaryContainer, onSecondaryContainer = containerInk(secondaryContainer),
        tertiary = tertiary, onTertiary = onAccent,
        tertiaryContainer = tertiaryContainer, onTertiaryContainer = containerInk(tertiaryContainer),
        inversePrimary = ensureContrast(seed, base.inverseSurface, onAccent, 4.5f),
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
        surfaceDim = if (amoled) Color.Black else gray(218, 17), surfaceBright = gray(250, 55),
        surfaceContainerLowest = if (amoled) Color.Black else gray(255, 10), surfaceContainerLow = gray(245, 22),
        surfaceContainer = gray(239, 31), surfaceContainerHigh = gray(233, 41),
        surfaceContainerHighest = gray(226, 53),
        outline = gray(115, 157), outlineVariant = gray(187, 82),
        inverseSurface = gray(45, 235), inverseOnSurface = gray(245, 26),
        inversePrimary = gray(224, 45), surfaceTint = primary,
    )
}

internal fun rayaPresetColors(
    accentMode: AccentMode, customArgb: Long, dark: Boolean, amoled: Boolean,
): ColorScheme = if (accentMode == AccentMode.Monokrom) {
    monochromeScheme(dark, amoled)
} else {
    val seed = accentSeedArgb(accentMode, customArgb) ?: requireNotNull(accentSeedArgb(AccentMode.Samudra, 0L))
    accentScheme(Color(seed), dark, amoled)
}

@Composable
internal fun rememberRayaColorScheme(
    themeMode: ThemeMode,
    accentMode: AccentMode,
    customArgb: Long,
    highContrast: Boolean,
): ColorScheme {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = isDarkTheme(themeMode, systemDark)
    val amoled = themeMode == ThemeMode.Amoled
    val configuration = LocalConfiguration.current
    return remember(context, configuration, dark, amoled, accentMode, customArgb, highContrast) {
        val colors = if (accentMode == AccentMode.MaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynamic = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (amoled) dynamic.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceDim = Color.Black,
                surfaceContainerLowest = Color.Black,
            )
            else dynamic
        } else {
            rayaPresetColors(accentMode, customArgb, dark, amoled)
        }
        if (highContrast) colors.copy(
            onBackground = if (dark) Color.White else Color.Black,
            onSurface = if (dark) Color.White else Color.Black,
            onSurfaceVariant = if (dark) Color(0xFFE8E8E8) else Color(0xFF222222),
            outline = if (dark) Color(0xFFBBBBBB) else Color(0xFF444444),
        ) else colors
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RayaTheme(
    themeMode: ThemeMode = ThemeMode.Sistem,
    accentMode: AccentMode = AccentMode.MaterialYou,
    settings: RayaSettings = RayaSettings(),
    content: @Composable () -> Unit,
) {
    val finalColors = rememberRayaColorScheme(themeMode, accentMode, settings.customAccentArgb, settings.highContrast)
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

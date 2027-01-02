package com.limaraya.raya.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import android.os.Build
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.limaraya.raya.ui.components.LocalRayaGlassHost

/** Mode gerak efektif untuk komponen yang menganimasikan sendiri. */
val LocalMotionMode = staticCompositionLocalOf { MotionMode.Penuh }
internal val LocalBloomMotif = staticCompositionLocalOf { true }

private fun limarayaLight(): ColorScheme = lightColorScheme(
    background = Bloom.paper, onBackground = Bloom.ink,
    surface = Bloom.paper, onSurface = Bloom.ink,
    // Netral persis ramp Kala "Kertas tinta" (#111318/#404750/#A7AFBC/
    // #E2E5E9/#FFFFFF); container adalah interpolasi ramp itu, bukan
    // abu kebiruan karangan.
    surfaceVariant = Bloom.inkMist, onSurfaceVariant = Bloom.inkSoft,
    surfaceDim = Bloom.inkMist, surfaceBright = Bloom.paper,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Bloom.offWhite,
    surfaceContainer = Color(0xFFF0F2FA), surfaceContainerHigh = Bloom.inkMist,
    surfaceContainerHighest = Color(0xFFE2E6F5),
    outline = Bloom.inkLine, outlineVariant = Color(0xFFE4E7F2),
    inverseSurface = Bloom.deepBlue, inverseOnSurface = Color(0xFFF2F4FF),
    error = Color(0xFF9E2934), onError = Color.White,
    errorContainer = Color(0xFFFBDADD), onErrorContainer = Color(0xFF5E111C),
)

private fun limarayaDark(amoled: Boolean): ColorScheme = darkColorScheme(
    // Dark kalav2: latar navy #0B1026, kartu #161D42, raised #1E2757,
    // teks #F2F4FF, muted #A6AED6. AMOLED tetap hitam murni.
    background = if (amoled) Color.Black else Bloom.dark,
    onBackground = Color(0xFFF2F4FF),
    surface = if (amoled) Color.Black else Bloom.darkCard, onSurface = Color(0xFFF2F4FF),
    surfaceVariant = if (amoled) Color(0xFF12141F) else Bloom.darkRaised,
    onSurfaceVariant = Color(0xFFA6AED6),
    surfaceDim = if (amoled) Color.Black else Bloom.dark,
    surfaceBright = Color(0xFF2A3468),
    surfaceContainerLowest = if (amoled) Color.Black else Bloom.dark,
    surfaceContainerLow = if (amoled) Color(0xFF0D0F16) else Color(0xFF121836),
    surfaceContainer = if (amoled) Color(0xFF14161F) else Bloom.darkCard,
    surfaceContainerHigh = if (amoled) Color(0xFF1B1E29) else Bloom.darkRaised,
    surfaceContainerHighest = if (amoled) Color(0xFF232633) else Color(0xFF273064),
    outline = Color(0xFF8E97BE), outlineVariant = Color(0xFF2E3763),
    inverseSurface = Color(0xFFF2F4FF), inverseOnSurface = Bloom.ink,
    error = Color(0xFFFFB3BA), onError = Color(0xFF5C1020),
    errorContainer = Color(0xFF781B2A), onErrorContainer = Color(0xFFFFDADD),
)

private val RayaShapes = Shapes(
    extraSmall = RoundedCornerShape(Bloom.fine),
    small = RoundedCornerShape(Bloom.toolRadius),
    medium = RoundedCornerShape(Bloom.panelRadius),
    large = RoundedCornerShape(Bloom.sheetRadius),
    extraLarge = RoundedCornerShape(Bloom.sheetRadius),
)

/**
 * Keluarga huruf persis kala.limaraya.com/tipografi: Cal Sans untuk
 * judul, Cal Sans Text UI untuk isi/UI, Newsreader italic untuk aksen
 * prosa. DM Sans bukan lagi pilihan pengguna (pengguna lama dimigrasi
 * ke Limaraya); berkasnya tinggal untuk kartu pos Kenangan.
 */
private val KalaDisplayFamily = FontFamily(
    Font(R.font.cal_sans_display, FontWeight.Bold),
)
private val KalaHeadingFamily = FontFamily(
    Font(R.font.cal_sans_heading, FontWeight.SemiBold),
)

val DmSansFamily = FontFamily(
    Font(R.font.dm_sans_regular, FontWeight.Normal),
    Font(R.font.dm_sans_medium, FontWeight.Medium),
    Font(R.font.dm_sans_bold, FontWeight.Bold),
)

val KalaTextFamily = FontFamily(
    Font(R.font.cal_sans_text_ui_regular, FontWeight.Normal),
    Font(R.font.cal_sans_text_ui_medium, FontWeight.Medium),
    Font(R.font.cal_sans_text_ui_semibold, FontWeight.SemiBold),
    Font(R.font.cal_sans_text_ui_bold, FontWeight.Bold),
)

/** Aksen italic kecil saja (prosa Kala = Newsreader), jangan body. */
val NewsreaderAccentFamily = FontFamily(
    Font(
        R.font.newsreader_italic_medium,
        FontWeight.Medium,
        FontStyle.Italic,
    ),
)

private fun displayStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Bold,
) = TextStyle(
    fontFamily = if (size >= 32) KalaDisplayFamily else KalaHeadingFamily,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = (if (size >= 26) -0.55 else -0.20).sp,
)

private fun bodyStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = KalaTextFamily,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
)

private val RayaTypography = Typography(
    displayLarge = displayStyle(40, 46),
    displayMedium = displayStyle(36, 42),
    displaySmall = displayStyle(32, 38),
    headlineLarge = displayStyle(28, 34, FontWeight.SemiBold),
    headlineMedium = displayStyle(24, 30, FontWeight.SemiBold),
    headlineSmall = displayStyle(22, 28, FontWeight.SemiBold),
    titleLarge = displayStyle(20, 26, FontWeight.SemiBold),
    titleMedium = displayStyle(16, 22, FontWeight.SemiBold),
    titleSmall = bodyStyle(14, 20, FontWeight.Medium),
    bodyLarge = bodyStyle(16, 24),
    bodyMedium = bodyStyle(14, 20),
    bodySmall = bodyStyle(12, 18),
    labelLarge = bodyStyle(14, 20, FontWeight.Medium),
    labelMedium = bodyStyle(12, 16, FontWeight.Medium),
    labelSmall = bodyStyle(11, 15, FontWeight.Medium),
)

/** Reduced motion sistem: skala animasi 0 di Pengaturan pengembang/aksesibilitas. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun readSetting() = runCatching {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
    var reduced by remember(resolver) { mutableStateOf(readSetting()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = readSetting() }
        }
        val registered = runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false, observer,
            )
        }.isSuccess
        // Read again after registration to close the initial snapshot race.
        reduced = readSetting()
        onDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    return reduced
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
    // Use the official light-on-dark ramp for the signature brand while
    // still adapting arbitrary user-selected accents to the WCAG contrast gate.
    val brand = seed == Bloom.artisticBlue
    val primary = accent(if (brand && dark) Bloom.paleBlue else seed)
    val secondary = accent(blend(seed, base.onSurface, 0.25f))
    val tertiary = accent(blend(seed, base.onSurfaceVariant, 0.44f))
    fun container(weight: Float) = blend(base.surface, seed, weight)
    fun containerInk(color: Color) = ensureContrast(blend(seed, toward, 0.50f), color, toward, 4.5f)
    val primaryContainer = if (brand) {
        if (dark) Bloom.deepBlue else Bloom.mist
    } else container(if (dark) 0.32f else 0.17f)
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
    val systemDark = isSystemInDarkTheme()
    val dark = isDarkTheme(themeMode, systemDark)
    val amoled = themeMode == ThemeMode.Amoled
    val context = LocalContext.current
    val dynamic = if (accentMode == AccentMode.MaterialYou &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    return remember(dark, amoled, accentMode, customArgb, highContrast, dynamic) {
        // Material You: skema dinamis wallpaper (Android 12+); di bawah
        // itu jatuh ke Nila kalav2. AMOLED memaksa permukaan hitam.
        val colors = when {
            dynamic != null && amoled -> dynamic.copy(
                background = Color.Black, surface = Color.Black,
                surfaceDim = Color.Black, surfaceContainerLowest = Color.Black,
            )
            dynamic != null -> dynamic
            else -> rayaPresetColors(accentMode, customArgb, dark, amoled)
        }
        if (highContrast) colors.copy(
            onBackground = if (dark) Color.White else Color.Black,
            onSurface = if (dark) Color.White else Color.Black,
            onSurfaceVariant = if (dark) Color(0xFFE8E8E8) else Color(0xFF222222),
            outline = if (dark) Color(0xFFBBBBBB) else Color(0xFF444444),
        ) else colors
    }
}

@Composable
fun RayaTheme(
    themeMode: ThemeMode = ThemeMode.Sistem,
    accentMode: AccentMode = AccentMode.Samudra,
    settings: RayaSettings = RayaSettings(),
    content: @Composable () -> Unit,
) {
    // Nested themes inherit the original capture region (library 2.0.0).
    val glassHost = LocalRayaGlassHost.current ?: LocalView.current
    val finalColors = rememberRayaColorScheme(themeMode, accentMode, settings.customAccentArgb, settings.highContrast)
    val family = when (settings.fontMode) {
        FontMode.Limaraya -> null
        FontMode.DmSans -> null // DM Sans keluar dari pilihan; pengguna lama dimigrasi ke Limaraya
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
    val effectiveMotion = if (reducedMotion) MotionMode.Mati else settings.motion
    // Material 3 Expressive penuh (material3 1.5.0 stabil, BOM
    // 2026.12.00) dengan token Kala dan anatomi chrome rata tepi ala X:
    // bukan klon iOS, bukan kapsul melayang. Foto adalah hero; chrome
    // mengalah. MotionScheme expressive hanya saat gerak Penuh; Ringan
    // dan Mati (termasuk reduce-motion sistem) memakai standard agar
    // komponen Material bawaan ikut tenang.
    MaterialExpressiveTheme(
        colorScheme = finalColors,
        shapes = RayaShapes,
        typography = scaledTypography,
        motionScheme = if (effectiveMotion == MotionMode.Penuh) {
            MotionScheme.expressive()
        } else {
            MotionScheme.standard()
        },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides finalColors.onBackground,
            LocalMotionMode provides effectiveMotion,
            LocalBloomMotif provides settings.showMotif,
            LocalRayaGlassHost provides glassHost,
            content = {
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    com.wexpa.liquidglass.LiquidGlassTheme(
                        dark = finalColors.background.luminance() < 0.5f,
                        background = finalColors.background,
                        clarity = 0.35f,
                        reduceTransparency = if (settings.highContrast) 1f else 0f,
                        increaseContrast = if (settings.highContrast) 1f else 0f,
                        content = content,
                    )
                } else {
                    content()
                }
            },
        )
    }
}

private fun TextStyle.scaled(factor: Float, family: FontFamily?): TextStyle = copy(
    fontFamily = family ?: fontFamily,
    fontSize = if (fontSize.isSp) (fontSize.value * factor).sp else fontSize,
    lineHeight = if (lineHeight.isSp) (lineHeight.value * factor).sp else lineHeight,
    letterSpacing = if (letterSpacing.isSp) (letterSpacing.value * factor).sp else letterSpacing,
)

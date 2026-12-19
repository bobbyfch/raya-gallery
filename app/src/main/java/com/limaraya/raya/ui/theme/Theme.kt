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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import com.limaraya.raya.data.AccentMode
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

private val RayaTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
    ),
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
    // Container dicampur (lerp) ke latar, bukan seed transparan: warna
    // transparan berubah tergantung permukaan di belakangnya dan teks
    // onPrimaryContainer jadi tidak bisa diprediksi kontrasnya.
    return base.copy(
        primary = seed,
        onPrimary = if (dark) Color.Black else Color.White,
        primaryContainer = lerp(base.background, seed, if (dark) 0.38f else 0.20f),
        onPrimaryContainer = if (dark) Color.White else lerp(seed, Color.Black, 0.25f),
        secondary = lerp(seed, base.background, 0.25f),
        tertiary = lerp(seed, base.background, 0.45f),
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
    val scaledTypography = if (settings.fontScale == 1f) {
        RayaTypography
    } else {
        // Semua 15 gaya diskalakan; versi lama melewatkan displayMedium/
        // Small, headlineLarge/Small, dan titleSmall sehingga teks bergaya
        // itu tidak ikut berubah saat ukuran huruf digeser.
        Typography(
            displayLarge = RayaTypography.displayLarge.scaled(settings.fontScale),
            displayMedium = RayaTypography.displayMedium.scaled(settings.fontScale),
            displaySmall = RayaTypography.displaySmall.scaled(settings.fontScale),
            headlineLarge = RayaTypography.headlineLarge.scaled(settings.fontScale),
            headlineMedium = RayaTypography.headlineMedium.scaled(settings.fontScale),
            headlineSmall = RayaTypography.headlineSmall.scaled(settings.fontScale),
            titleLarge = RayaTypography.titleLarge.scaled(settings.fontScale),
            titleMedium = RayaTypography.titleMedium.scaled(settings.fontScale),
            titleSmall = RayaTypography.titleSmall.scaled(settings.fontScale),
            bodyLarge = RayaTypography.bodyLarge.scaled(settings.fontScale),
            bodyMedium = RayaTypography.bodyMedium.scaled(settings.fontScale),
            bodySmall = RayaTypography.bodySmall.scaled(settings.fontScale),
            labelLarge = RayaTypography.labelLarge.scaled(settings.fontScale),
            labelMedium = RayaTypography.labelMedium.scaled(settings.fontScale),
            labelSmall = RayaTypography.labelSmall.scaled(settings.fontScale),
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

private fun TextStyle.scaled(factor: Float): TextStyle = copy(
    fontSize = if (fontSize.isSp) (fontSize.value * factor).sp else fontSize,
    lineHeight = if (lineHeight.isSp) (lineHeight.value * factor).sp else lineHeight,
)

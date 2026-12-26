package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import kotlin.math.cos
import kotlin.math.sin

/** Bentuk pill bersama: radius mengikuti sisi terpendek komponen. */
internal val PillShape: Shape = RoundedCornerShape(percent = 50)

/**
 * Potong ripple/pressed ke bentuk komponen. Wajib dipasang SEBELUM
 * clickable/selectable/toggleable: clip sesudahnya (atau clip internal
 * Surface di dalam modifier luar) tidak memotong indication, sehingga
 * efek klik tampil kotak di komponen kapsul/pill/segmented/chip.
 * Bounds clickable harus sama dengan bounds visual pill-nya; padding
 * pemisah antar-pill ditaruh di luar modifier ini.
 */
internal fun Modifier.rippleClip(shape: Shape = PillShape): Modifier = clip(shape)

/** Local vector drawables (Iconoir and purpose-specific marks, no runtime icon library). */
@Composable
fun RayaIcon(
    @DrawableRes res: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(res),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

/** Spesifikasi gerak mengikuti mode gerak pengguna + reduce-motion sistem
 *  (LocalMotionMode sudah menggabungkan keduanya di tema). */
fun <T> motionSpec(mode: MotionMode): FiniteAnimationSpec<T> = when (mode) {
    MotionMode.Mati -> snap()
    MotionMode.Ringan -> snap()
    MotionMode.Penuh -> spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessMedium,
    )
}

/** Effects aren't spatial; use a bounded tween (never a bouncing alpha/color). */
internal fun <T> motionEffectsSpec(mode: MotionMode): FiniteAnimationSpec<T> = when (mode) {
    MotionMode.Mati -> snap()
    MotionMode.Ringan, MotionMode.Penuh -> GalleryMotion.chrome(mode)
}

/**
 * Efek tekan halus: mengecil sedikit saat ditekan, spring balik saat
 * lepas. Pasangkan dengan clickable(interactionSource = sumber yang
 * sama, indication = ripple()) agar ripple + scale jalan bersama.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.93f,
): Modifier {
    val mode = LocalMotionMode.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && mode == MotionMode.Penuh) pressedScale else 1f,
        animationSpec = motionSpec(mode),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Reuse the exact five-petal launcher silhouette (negative centre).
 * The 108dp adaptive asset includes mask-safe padding; compensate only for
 * that transparent space and keep the in-app mark theme tinted. */
@Composable
fun FlowerMotif(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 1f,
) {
    Icon(
        painter = painterResource(com.limaraya.raya.R.drawable.ic_launcher_monochrome),
        contentDescription = null,
        modifier = modifier.graphicsLayer { scaleX = 1.75f; scaleY = 1.75f },
        tint = color.copy(alpha = color.alpha * alpha.coerceIn(0f, 1f)),
    )
}

/**
 * Corak anyaman geometris halus (inspirasi tenun ASEAN): deretan belah
 * ketupat garis tipis. Orisinal, alpha rendah, untuk aksen header/empty.
 */
@Composable
fun WovenPattern(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 0.16f,
) {
    Canvas(modifier) {
        val step = size.height.coerceAtLeast(1f)
        val half = step / 2f
        var x = 0f
        while (x < size.width + step) {
            val diamond = Path().apply {
                moveTo(x + half, 0f)
                lineTo(x + step, half)
                lineTo(x + half, step)
                lineTo(x, half)
                close()
            }
            drawPath(diamond, color.copy(alpha = alpha), style = Stroke(width = 1.4f))
            drawCircle(
                color.copy(alpha = alpha),
                radius = 1.8f,
                center = Offset(x + half, half),
            )
            x += step
        }
    }
}

/** Asterisk lima lengan kecil (tanda Limaraya) untuk aksen teks/header. */
@Composable
fun AsteriskMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        for (i in 0 until 5) {
            val rad = Math.toRadians(-90.0 + i * 72.0)
            val end = Offset(
                center.x + (r * cos(rad)).toFloat(),
                center.y + (r * sin(rad)).toFloat(),
            )
            drawLine(
                color = color,
                start = center,
                end = end,
                strokeWidth = r * 0.42f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}

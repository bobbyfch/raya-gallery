package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.theme.Bloom
import kotlin.math.cos
import kotlin.math.sin

/** Ikon Material Symbols subset (vector drawable lokal, tanpa library ikon). */
@Composable
fun RayaIcon(
    @DrawableRes res: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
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
    MotionMode.Ringan -> tween(durationMillis = Bloom.motionFeedback)
    MotionMode.Penuh -> spring(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )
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
        targetValue = if (pressed && mode != MotionMode.Mati) pressedScale else 1f,
        animationSpec = motionSpec(mode),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** A quiet, theme-tinted version of the five-petal launcher silhouette. */
@Composable
fun FlowerMotif(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    centerColor: Color = MaterialTheme.colorScheme.secondary,
    alpha: Float = 1f,
) {
    Canvas(modifier) {
        val f = size.minDimension / 66f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val opacity = alpha.coerceIn(0f, 1f)
        fun x(offset: Float) = cx + offset * f
        fun y(offset: Float) = cy + offset * f
        val petal = Path().apply {
            moveTo(x(0f), y(-3f))
            cubicTo(x(-7f), y(-8f), x(-12f), y(-14f), x(-11f), y(-21f))
            cubicTo(x(-11f), y(-26.8f), x(-6f), y(-30.5f), x(0f), y(-30.5f))
            cubicTo(x(6f), y(-30.5f), x(11f), y(-26.8f), x(11f), y(-21f))
            cubicTo(x(12f), y(-14f), x(7f), y(-8f), x(0f), y(-3f))
            close()
        }
        repeat(5) { index ->
            rotate(index * 72f, pivot = Offset(cx, cy)) {
                drawPath(petal, color.copy(alpha = color.alpha * opacity))
            }
        }
        drawCircle(centerColor.copy(alpha = centerColor.alpha * opacity), radius = 4.8f * f, center = Offset(cx, cy))
    }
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

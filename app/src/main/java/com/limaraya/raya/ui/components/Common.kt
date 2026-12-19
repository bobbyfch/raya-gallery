package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

/**
 * Permukaan "liquid glass": tembus cahaya + tepi terang + bayangan lembut.
 * Backdrop-blur sejati belum tersedia sebagai API bawaan Compose, jadi ini
 * pendekatan translusen yang jujur tanpa library tambahan.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    content: @Composable () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier
            .shadow(12.dp, shape, clip = false)
            .clip(shape)
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.78f else 0.82f),
            )
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.14f)
                else Color.White.copy(alpha = 0.65f),
                shape,
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        content()
    }
}

private fun Color.luminance(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * Motif bunga lima kelopak Limaraya, digambar orisinal dengan Canvas:
 * lima kelopak elips mengelilingi titik tengah. Dipakai halus di header
 * dan empty state, bukan dekorasi norak.
 */
@Composable
fun FlowerMotif(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    centerColor: Color = MaterialTheme.colorScheme.secondary,
    alpha: Float = 1f,
) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0 until 5) {
            val angle = -90f + i * 72f
            rotate(angle, pivot = Offset(cx, cy)) {
                val petal = Path().apply {
                    moveTo(cx, cy)
                    cubicTo(
                        cx - r * 0.34f, cy - r * 0.38f,
                        cx - r * 0.30f, cy - r * 0.92f,
                        cx, cy - r,
                    )
                    cubicTo(
                        cx + r * 0.30f, cy - r * 0.92f,
                        cx + r * 0.34f, cy - r * 0.38f,
                        cx, cy,
                    )
                    close()
                }
                drawPath(petal, color.copy(alpha = (alpha * 0.85f).coerceIn(0f, 1f)))
            }
        }
        drawCircle(centerColor.copy(alpha = alpha.coerceIn(0f, 1f)), radius = r * 0.16f, center = Offset(cx, cy))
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

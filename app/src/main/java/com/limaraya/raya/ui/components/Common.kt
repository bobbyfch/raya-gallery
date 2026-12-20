package com.limaraya.raya.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.theme.LocalMotionMode
import kotlin.math.cos
import kotlin.math.roundToInt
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
 * State backdrop-blur untuk bar melayang (liquid glass / frosted acrylic).
 *
 * Cara kerja jujur tanpa library: konten di belakang bar direkam ke
 * [GraphicsLayer] HANYA pada strip sebesar bar (sepertiga resolusi),
 * lalu bar menggambar layer itu dengan RenderEffect blur (API 31+)
 * di bawah tint translusen. Rekaman strip + resolusi rendah menjaga
 * scroll grid 4.800 item tetap ringan: yang diraster hanya area bar,
 * bukan seluruh layar, dan blur hanya di bar, bukan per sel.
 * Di bawah API 31 tidak ada RenderEffect: fallback tint translusen
 * lebih pekat (minSdk 30).
 */
class BackdropState internal constructor(val layer: GraphicsLayer) {
    /** Posisi sumber (konten) di jendela, px. */
    var sourcePos: Offset = Offset.Zero

    /** Posisi + ukuran bar di jendela, px. */
    var barPos: Offset = Offset.Zero
    var barSize: IntSize = IntSize.Zero

    /** Naik tiap konten sumber digambar ulang; bar membaca ini di fase
     *  draw agar ikut menggambar ulang saat grid scroll di belakangnya. */
    var frame by mutableIntStateOf(0)
        internal set

    val blurSupported: Boolean get() = Build.VERSION.SDK_INT >= 31
}

@Composable
fun rememberBackdropState(): BackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { BackdropState(layer) }
}

/** Tandai konten yang jadi sumber blur bar di atasnya. */
fun Modifier.backdropSource(state: BackdropState): Modifier = this
    .onGloballyPositioned { state.sourcePos = it.positionInWindow() }
    .drawWithContent {
        if (state.blurSupported && state.barSize.width > 0) {
            val rel = state.barPos - state.sourcePos
            val scale = 1f / 3f
            val w = (state.barSize.width * scale).roundToInt().coerceAtLeast(1)
            val h = (state.barSize.height * scale).roundToInt().coerceAtLeast(1)
            state.layer.record(IntSize(w, h)) {
                withTransform({
                    scale(scale, scale, pivot = Offset.Zero)
                    translate(-rel.x, -rel.y)
                }) {
                    this@drawWithContent.drawContent()
                }
            }
            state.frame++
        }
        drawContent()
    }

/** Laporkan geometri bar ke [BackdropState] (dipakai GlassSurface). */
private fun Modifier.backdropBar(state: BackdropState): Modifier =
    onGloballyPositioned {
        state.barPos = it.positionInWindow()
        state.barSize = it.size
    }

/**
 * Material navigasi Android; backdrop
 * blur bila [backdrop] diberikan dan API mendukung, tint
 * translusen, highlight tepi atas tipis, border terang, bayangan
 * lembut. Tanpa backdrop: translucency rapi seperti sebelumnya.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    backdrop: BackdropState? = null,
    contentPadding: Dp = 6.dp,
    materialColor: Color? = null,
    solid: Boolean = false,
    elevation: Dp = 14.dp,
    softEdge: Boolean = false,
    showOutline: Boolean = !softEdge,
    content: @Composable () -> Unit,
) {
    val surface = materialColor ?: MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    val shape = RoundedCornerShape(cornerRadius)
    val useBlur = !solid && backdrop != null && backdrop.blurSupported
    Box(
        modifier
            .then(if (backdrop != null) Modifier.backdropBar(backdrop) else Modifier)
            .shadow(elevation, shape, clip = false)
            .clip(shape)
            .then(
                if (useBlur) {
                    Modifier.drawBehind {
                        // Only the material fades, never the icons or text.
                        val canvas = drawContext.canvas
                        if (softEdge) canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                        // Baca frame di fase draw: bar menggambar ulang
                        // mengikuti konten yang scroll di belakangnya.
                        @Suppress("UNUSED_EXPRESSION")
                        backdrop.frame
                        val layer = backdrop.layer
                        if (layer.size.width > 0) {
                            layer.renderEffect = BlurEffect(
                                radiusX = 28f, radiusY = 28f,
                                edgeTreatment = TileMode.Clamp,
                            )
                            withTransform({
                                scale(3f, 3f, pivot = Offset.Zero)
                            }) {
                                drawLayer(layer)
                            }
                        }
                        drawRect(
                            surface.copy(alpha = if (dark) 0.52f else 0.58f),
                        )
                        // Highlight tepi atas: gradasi putih tipis.
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(
                                        alpha = if (dark) 0.10f else 0.35f,
                                    ),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = size.height * 0.45f,
                            ),
                            size = Size(size.width, size.height * 0.45f),
                        )
                        if (softEdge) {
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.White, .86f to Color.White, 1f to Color.Transparent,
                                    endY = size.height,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                            canvas.restore()
                        }
                    }
                } else if (softEdge && !solid) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0f to surface, .85f to surface.copy(alpha = .96f), 1f to Color.Transparent,
                        ),
                    )
                } else {
                    Modifier.background(
                        Brush.verticalGradient(listOf(
                            surface.copy(alpha = if (solid) 1f else .96f),
                            surface.copy(alpha = if (solid) 1f else .84f),
                        )),
                    )
                },
            )
            .then(if (!showOutline) Modifier else Modifier.border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.16f)
                else Color.White.copy(alpha = 0.70f),
                shape,
            ))
            .padding(contentPadding)
            .padding(bottom = if (softEdge && !solid) 8.dp else 0.dp),
    ) {
        content()
    }
}

/** Spesifikasi gerak mengikuti mode gerak pengguna + reduce-motion sistem
 *  (LocalMotionMode sudah menggabungkan keduanya di tema). */
fun <T> motionSpec(mode: MotionMode): FiniteAnimationSpec<T> = when (mode) {
    MotionMode.Mati -> snap()
    MotionMode.Ringan -> tween(durationMillis = 110)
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

private fun Color.luminance(): Float =
    0.2126f * red + 0.7152f * green + 0.0722f * blue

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

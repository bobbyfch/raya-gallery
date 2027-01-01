package com.limaraya.raya.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.limaraya.raya.data.RayaPersona
import kotlin.math.cos
import kotlin.math.sin

/**
 * Avatar maskot Limaraya kalav2, digambar vektor di Canvas: nol berkas
 * raster, tajam di ukuran berapa pun, dan tidak menambah ukuran APK.
 *
 * Template terkunci satu anatomi untuk berlima (wajah lingkaran cream,
 * pipi coretan merah, kaos merah berbunga putih, outline navy flat);
 * yang berubah hanya bentuk kepala shapes v6 dan ekspresi:
 * Sarah bunga biru, Kirana matahari merah, Aluna bulan navy,
 * Naya pusaran biru lembut, Keira tetes coral. Warna persis token
 * kalav2 (shape-*.svg + tint latar member), bukan karangan baru.
 * Geometri dinormalkan ke kanvas 100x100 lalu diskala ke [size],
 * jadi proporsi tidak pernah drift antar-ukuran.
 */
private val MascotNavy = Color(0xFF131A3A)
private val MascotCream = Color(0xFFFFF6E8)
private val MascotRed = Color(0xFFE63A2E)
private val MascotCheek = Color(0xFFF46058)

internal fun mascotShapeColor(persona: RayaPersona): Color = when (persona) {
    RayaPersona.Sarah -> Color(0xFF5B7FE8) // kelopak biru lembut maskot
    RayaPersona.Kirana -> Color(0xFFE63A2E)
    RayaPersona.Aluna -> Color(0xFF131A3A)
    RayaPersona.Naya -> Color(0xFF8195E7)
    RayaPersona.Keira -> Color(0xFFFF7A66)
    RayaPersona.You -> Color(0xFF2948B8)
}

internal fun mascotTintColor(persona: RayaPersona): Color = when (persona) {
    RayaPersona.Sarah -> Color(0xFFE8F2FA)
    RayaPersona.Kirana -> Color(0xFFFDECEA)
    RayaPersona.Aluna -> Color(0xFFE9EDF6)
    RayaPersona.Naya -> Color(0xFFEAF4FB)
    RayaPersona.Keira -> Color(0xFFFFF0EA)
    RayaPersona.You -> Color(0xFFE8EDFC)
}

@Composable
internal fun MascotAvatar(persona: RayaPersona, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).clip(CircleShape)) {
        val u = this.size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        val outline = Stroke(width = 2.1f * u)
        val shape = mascotShapeColor(persona)
        val tint = mascotTintColor(persona)
        drawRect(tint)

        // --- Bentuk kepala shapes v6 ---
        when (persona) {
            RayaPersona.Sarah, RayaPersona.You -> {
                for (i in 0 until 5) {
                    val a = Math.toRadians(-90.0 + i * 72.0)
                    val c = o(50f + 24f * cos(a).toFloat(), 46f + 24f * sin(a).toFloat())
                    drawCircle(shape, radius = 19.5f * u, center = c)
                    drawCircle(MascotNavy, radius = 19.5f * u, center = c, style = outline)
                }
            }
            RayaPersona.Kirana -> {
                // Kubah matahari v6 persis (shape-kirana.svg).
                val dome = Path().apply {
                    moveTo(16f * u, 78f * u)
                    quadraticBezierTo(10f * u, 78f * u, 11f * u, 68f * u)
                    quadraticBezierTo(14f * u, 30f * u, 50f * u, 26f * u)
                    quadraticBezierTo(86f * u, 30f * u, 89f * u, 68f * u)
                    quadraticBezierTo(90f * u, 78f * u, 84f * u, 78f * u)
                    close()
                }
                drawPath(dome, shape)
                drawPath(dome, MascotNavy, style = outline)
            }
            RayaPersona.Aluna -> {
                drawCircle(shape, radius = 38f * u, center = o(44f, 46f))
                drawCircle(MascotNavy, radius = 38f * u, center = o(44f, 46f), style = outline)
                // Potong jadi sabit dengan warna tint latar.
                drawCircle(tint, radius = 33f * u, center = o(63f, 38f))
            }
            RayaPersona.Naya -> {
                val spiral = Path()
                val steps = 90
                for (i in 0..steps) {
                    val t = i / steps.toFloat()
                    val a = Math.toRadians(-90.0) + t * Math.PI * 3.3
                    val r = 6f + t * 28f
                    val p = o(50f + r * cos(a).toFloat(), 47f + r * sin(a).toFloat())
                    if (i == 0) spiral.moveTo(p.x, p.y) else spiral.lineTo(p.x, p.y)
                }
                drawPath(
                    spiral, shape,
                    style = Stroke(width = 8.5f * u, cap = StrokeCap.Round),
                )
            }
            RayaPersona.Keira -> {
                // Tetes/api lembut v6 persis (shape-keira.svg), miring
                // halus ke kanan, bukan segitiga runcing.
                val drop = Path().apply {
                    moveTo(63f * u, 9f * u)
                    cubicTo(71f * u, 9f * u, 76f * u, 15f * u, 75f * u, 24f * u)
                    cubicTo(74f * u, 32f * u, 76f * u, 38f * u, 79f * u, 47f * u)
                    cubicTo(84f * u, 62f * u, 81f * u, 78f * u, 69f * u, 86f * u)
                    cubicTo(56f * u, 94f * u, 39f * u, 92f * u, 29f * u, 82f * u)
                    cubicTo(19f * u, 72f * u, 17f * u, 56f * u, 24f * u, 42f * u)
                    cubicTo(32f * u, 26f * u, 48f * u, 10f * u, 63f * u, 9f * u)
                    close()
                }
                drawPath(drop, shape)
                drawPath(drop, MascotNavy, style = outline)
            }
        }

        // --- Kaos merah: torso membulat, bunga putih kecil di dada ---
        val torsoCx = 50f
        drawRoundRect(
            color = MascotRed,
            topLeft = o(torsoCx - 25f, 69f),
            size = Size(50f * u, 40f * u),
            cornerRadius = CornerRadius(15f * u, 15f * u),
        )
        drawRoundRect(
            color = MascotNavy,
            topLeft = o(torsoCx - 25f, 69f),
            size = Size(50f * u, 40f * u),
            cornerRadius = CornerRadius(15f * u, 15f * u),
            style = outline,
        )
        for (i in 0 until 5) {
            val a = Math.toRadians(-90.0 + i * 72.0)
            drawCircle(
                Color.White, radius = 2.9f * u,
                center = o(torsoCx + 3.9f * cos(a).toFloat(), 86f + 3.9f * sin(a).toFloat()),
            )
        }
        drawCircle(Color(0xFF2948B8), radius = 1.8f * u, center = o(torsoCx, 86f))

        // --- Wajah lingkaran cream + ekspresi per member ---
        val faceCx = torsoCx
        val faceCy = when (persona) {
            RayaPersona.Kirana -> 56f
            RayaPersona.Keira -> 58f
            else -> 48f
        }
        val faceR = 21.5f
        drawCircle(MascotCream, radius = faceR * u, center = o(faceCx, faceCy))
        drawCircle(MascotNavy, radius = faceR * u, center = o(faceCx, faceCy), style = outline)
        drawMascotFace(persona, faceCx, faceCy, faceR, u)
    }
}

private fun DrawScope.drawMascotFace(
    persona: RayaPersona,
    cx: Float,
    cy: Float,
    r: Float,
    u: Float,
) {
    fun o(x: Float, y: Float) = Offset(x * u, y * u)
    val happy = persona == RayaPersona.Kirana || persona == RayaPersona.Keira
    for (s in listOf(-1f, 1f)) {
        val ex = cx + s * r * 0.36f
        val ey = cy - r * 0.10f
        when {
            happy -> drawArc(
                color = MascotNavy,
                startAngle = 200f, sweepAngle = 140f, useCenter = false,
                topLeft = o(ex - r * 0.17f, ey - r * 0.15f),
                size = Size(r * 0.34f * u, r * 0.34f * u),
                style = Stroke(width = 2f * u, cap = StrokeCap.Round),
            )
            persona == RayaPersona.Aluna && s > 0 -> drawLine(
                MascotNavy, o(ex - r * 0.16f, ey), o(ex + r * 0.16f, ey),
                strokeWidth = 2f * u, cap = StrokeCap.Round,
            )
            else -> {
                drawOval(
                    MascotNavy,
                    topLeft = o(ex - r * 0.11f, ey - r * 0.17f),
                    size = Size(r * 0.22f * u, r * 0.34f * u),
                )
                drawCircle(Color.White, radius = r * 0.05f * u, center = o(ex + r * 0.03f, ey - r * 0.07f))
            }
        }
        // Pipi coretan merah: tiga garis miring, tanda maskot kalav2.
        val chx = cx + s * r * 0.60f
        val chy = cy + r * 0.32f
        for (i in 0 until 3) {
            drawLine(
                MascotCheek,
                o(chx - 2.6f + i * 2.6f, chy + 1.8f),
                o(chx - 0.6f + i * 2.6f, chy - 1.8f),
                strokeWidth = 1.5f * u, cap = StrokeCap.Round,
            )
        }
    }
    when (persona) {
        RayaPersona.Sarah, RayaPersona.Keira, RayaPersona.You -> {
            // Mulut terbuka kecil.
            drawArc(
                color = Color(0xFF7A2026),
                startAngle = 0f, sweepAngle = 180f, useCenter = true,
                topLeft = o(cx - r * 0.22f, cy + r * 0.14f),
                size = Size(r * 0.44f * u, r * 0.44f * u),
            )
            drawArc(
                color = MascotNavy,
                startAngle = 0f, sweepAngle = 180f, useCenter = false,
                topLeft = o(cx - r * 0.22f, cy + r * 0.14f),
                size = Size(r * 0.44f * u, r * 0.44f * u),
                style = Stroke(width = 1.7f * u, cap = StrokeCap.Round),
            )
        }
        RayaPersona.Aluna -> {
            // Mulut kucing ω.
            for (s in listOf(-1f, 1f)) {
                drawArc(
                    color = MascotNavy,
                    startAngle = 20f, sweepAngle = 140f, useCenter = false,
                    topLeft = o(cx + s * r * 0.11f - r * 0.11f, cy + r * 0.14f),
                    size = Size(r * 0.22f * u, r * 0.26f * u),
                    style = Stroke(width = 1.7f * u, cap = StrokeCap.Round),
                )
            }
        }
        else -> drawArc(
            color = MascotNavy,
            startAngle = 25f, sweepAngle = 130f, useCenter = false,
            topLeft = o(cx - r * 0.24f, cy + r * 0.08f),
            size = Size(r * 0.48f * u, r * 0.44f * u),
            style = Stroke(width = 1.9f * u, cap = StrokeCap.Round),
        )
    }
}

package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limaraya.raya.data.AiSource

/**
 * Mark software AI di detail foto: monogram orisinal berwarna khas
 * brand + nama di sebelahnya. Bukan aset logo trademark unduhan.
 */
@Composable
fun AiBrandMark(source: AiSource?, modifier: Modifier = Modifier) {
    val (letters, bg) = when (source) {
        AiSource.OpenAI -> "OA" to Color(0xFF10A37F)
        AiSource.Google -> "G" to Color(0xFF4285F4)
        AiSource.Veo -> "V" to Color(0xFF7B61FF)
        AiSource.Midjourney -> "MJ" to Color(0xFF1B1B1F)
        AiSource.AdobeFirefly -> "Ff" to Color(0xFFEB1000)
        AiSource.StableDiffusion -> "SD" to Color(0xFF6C4BD8)
        AiSource.ComfyUI -> "C" to Color(0xFF2E7D6B)
        AiSource.xAI -> "X" to Color(0xFF000000)
        AiSource.MetaAI -> "M" to Color(0xFF0082FB)
        AiSource.Seedream -> "S" to Color(0xFF3157D5)
        AiSource.Flux -> "FL" to Color(0xFF3A3A3A)
        AiSource.Ideogram -> "I" to Color(0xFF6D28D9)
        AiSource.Leonardo -> "L" to Color(0xFFB7791F)
        AiSource.Recraft -> "R" to Color(0xFF111827)
        AiSource.Runway -> "RW" to Color(0xFF101828)
        AiSource.Kling -> "K" to Color(0xFF00A3A3)
        AiSource.Pika -> "P" to Color(0xFFFF6B9D)
        AiSource.Luma -> "Lu" to Color(0xFF22223B)
        AiSource.Hailuo -> "H" to Color(0xFF2563EB)
        AiSource.Wan -> "W" to Color(0xFF7C3AED)
        AiSource.Hunyuan -> "Hy" to Color(0xFF0052D9)
        AiSource.Qwen -> "Q" to Color(0xFF615CED)
        AiSource.Generic, null -> "AI" to Color(0xFF5B5BD6)
    }
    Box(
        modifier
            .size(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letters,
            color = Color.White,
            fontSize = if (letters.length > 1) 13.sp else 17.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

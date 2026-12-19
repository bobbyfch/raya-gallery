package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R

/** Neutral provenance icon. The provider name is stated beside it, not implied by a mark. */
@Composable
fun AiBrandMark(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        RayaIcon(R.drawable.ic_raya_ai_source, null, Modifier.size(21.dp), tint = colors.primary)
    }
}

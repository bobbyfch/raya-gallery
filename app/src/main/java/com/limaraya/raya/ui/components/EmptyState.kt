package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_photo,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val frame = RoundedCornerShape(16.dp)
            Box(
                Modifier.padding(bottom = 5.dp).size(52.dp)
                    .background(colors.primaryContainer, frame)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), frame),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(icon, null, Modifier.size(24.dp), tint = colors.onPrimaryContainer)
            }
            Text(title, modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

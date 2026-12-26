package com.limaraya.raya.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalBloomMotif

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_photo,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier.fillMaxSize().padding(horizontal = Bloom.gutter, vertical = Bloom.step),
        contentAlignment = Alignment.Center,
    ) {
        // Empty states also appear inside scrollable tool sheets. Only add an
        // inner scroll area when this surface actually has a bounded viewport.
        val overflowScroll = if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(
            Modifier.widthIn(max = 360.dp).then(overflowScroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Bloom.step),
        ) {
            if (icon == R.drawable.ic_photo && LocalBloomMotif.current) {
                FlowerMotif(Modifier.size(40.dp), alpha = .90f)
            } else RayaIcon(icon, null, Modifier.size(40.dp), tint = colors.primary)
            Text(title, modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center)
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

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

/**
 * Compact shared empty state. One icon, one title, at most one short
 * supporting line and one optional action; no explanatory paragraph and
 * no giant pill competing with the content around it.
 */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_photo,
    compact: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier.fillMaxSize().padding(horizontal = Bloom.gutter, vertical = Bloom.step),
        contentAlignment = Alignment.Center,
    ) {
        val overflowScroll = if (constraints.hasBoundedHeight) {
            Modifier.verticalScroll(rememberScrollState())
        } else Modifier
        Column(
            Modifier.widthIn(max = 360.dp).then(overflowScroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) Bloom.fine else Bloom.step),
        ) {
            val iconSize = if (compact) 28.dp else 36.dp
            if (icon == R.drawable.ic_photo && LocalBloomMotif.current && !compact) {
                // Maskot bekerja di empty state: menyambut, bukan dekorasi.
                MascotAvatar(com.limaraya.raya.data.RayaPersona.Sarah, 76.dp)
            } else if (icon == R.drawable.ic_photo && LocalBloomMotif.current) {
                FlowerMotif(Modifier.size(iconSize), alpha = .90f)
            } else {
                RayaIcon(icon, null, Modifier.size(iconSize), tint = colors.primary)
            }
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = if (compact) MaterialTheme.typography.titleMedium
                else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            if (message.isNotBlank()) {
                Text(
                    message,
                    // Suara prosa Kala: Newsreader italic, bukan label UI.
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = com.limaraya.raya.ui.theme.NewsreaderAccentFamily,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    ),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
            if (action != null) {
                androidx.compose.foundation.layout.Box(Modifier.padding(top = Bloom.fine)) { action() }
            }
        }
    }
}

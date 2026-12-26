package com.limaraya.raya.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import java.text.DateFormat
import java.util.Date

/**
 * Hero detail album/koleksi: sampul foto nyata selebar layar, judul dan
 * meta di permukaan tema di bawahnya (kontras tidak bergantung foto).
 * Kosong memakai bunga tema, bukan foto karangan. Dipakai sebagai header
 * item di dalam grid agar ikut scroll dan kolaps alami.
 */
@Composable
internal fun DetailHero(
    title: String,
    kindLabel: String,
    items: List<MediaItem>,
    cover: MediaItem?,
    description: String = "",
    onCoverClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val meta = remember(items, kindLabel) {
        val count = if (items.size == 1) t("1 item", "1 berkas")
            else t("${items.size} items", "${items.size} item")
        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        for (item in items) {
            if (item.sortTimeMs in 1 until min) min = item.sortTimeMs
            if (item.sortTimeMs > max) max = item.sortTimeMs
        }
        val range = if (max == Long.MIN_VALUE) null else {
            val format = DateFormat.getDateInstance(DateFormat.MEDIUM, I18n.locale)
            val end = format.format(Date(max))
            if (min == max) end else "${format.format(Date(min))} – $end"
        }
        listOfNotNull(kindLabel, count, range).joinToString(" · ")
    }
    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Sampul tidak menelan layar: ±42% lebar (164dp di 390dp),
            // judul/meta dapat ruang napas dan grid tetap terlihat.
            val heroHeight = (maxWidth * 0.42f).coerceIn(150.dp, 220.dp)
            val coverModifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
                .then(
                    if (cover != null && onCoverClick != null) Modifier
                        .clickable(
                            role = Role.Button,
                            onClickLabel = t("Open cover photo", "Buka foto sampul"),
                            onClick = onCoverClick,
                        )
                    else Modifier
                )
            if (cover != null) {
                MediaThumb(
                    cover,
                    modifier = coverModifier,
                    contentDescription = null,
                    cornerRadius = 0,
                    sizePx = 1024,
                )
            } else {
                Box(
                    coverModifier.background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FlowerMotif(Modifier.size(64.dp))
                }
            }
        }
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                meta,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (description.isNotEmpty()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

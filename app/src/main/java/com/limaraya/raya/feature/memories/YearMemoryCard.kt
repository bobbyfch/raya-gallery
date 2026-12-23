package com.limaraya.raya.feature.memories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.YearMemoryRecap
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import com.limaraya.raya.ui.components.RayaIcon
import java.time.Month
import java.time.format.TextStyle

internal data class YearMemoryUi(
    val recap: YearMemoryRecap,
    val items: List<MediaItem>,
    val picks: Map<Int, MediaItem>,
)

/** A single selected year, at most twelve still previews. No inferred rankings. */
@Composable
internal fun YearMemoryCard(
    years: List<YearMemoryUi>,
    todayYear: Int,
    onOpen: (List<MediaItem>, MediaItem) -> Unit,
    onPlay: (List<MediaItem>) -> Unit,
    onCreate: ((List<MediaItem>) -> Unit)?,
) {
    if (years.isEmpty()) return
    var preferredYear by rememberSaveable { mutableStateOf(years.first().recap.year) }
    val selected = years.firstOrNull { it.recap.year == preferredYear } ?: years.first()
    val recap = selected.recap
    var choosing by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Year in photos", "Setahun dalam foto"), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() })
                    Text(if (recap.year == todayYear) t("Year so far", "Tahun berjalan") else t("Year recap", "Rangkuman tahun"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    TextButton(onClick = { choosing = true }) { Text(recap.year.toString()) }
                    RayaDropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                        years.forEach { entry ->
                            RayaDropdownMenuItem(text = { Text(entry.recap.year.toString()) },
                                onClick = { preferredYear = entry.recap.year; choosing = false })
                        }
                    }
                }
                IconButton(onClick = { onPlay(selected.items) }) {
                    RayaIcon(R.drawable.ic_play_arrow, t("Play this year", "Putar tahun ini"))
                }
            }
            Text(t("${recap.photoCount} photos · ${recap.videoCount} videos · ${recap.captureDays} capture days",
                "${recap.photoCount} foto · ${recap.videoCount} video · ${recap.captureDays} hari pengambilan"),
                style = MaterialTheme.typography.bodyMedium)
            Text(t("${recap.monthPicks.size}/12 months · one captured item per month, not a ranking",
                "${recap.monthPicks.size}/12 bulan · satu item berdasarkan tanggal pengambilan per bulan, bukan peringkat"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (1..12).chunked(4).forEach { months ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    months.forEach { month ->
                        val photo = selected.picks[month]
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .then(if (photo != null) Modifier.clickable(role = Role.Button) {
                                    onOpen(selected.items, photo)
                                } else Modifier), contentAlignment = Alignment.Center) {
                                if (photo != null) MediaThumb(photo, Modifier.fillMaxSize(), cornerRadius = 8, animateGif = false)
                                else Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Month.of(month).getDisplayName(TextStyle.SHORT, I18n.locale),
                                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { selected.items.firstOrNull()?.let { onOpen(selected.items, it) } }) {
                    Text(t("View full year", "Lihat setahun"))
                }
                onCreate?.takeIf { canCreateStory(selected.items) }?.let { create ->
                    TextButton(onClick = { create(selected.items) }) { Text(t("Create", "Buat")) }
                }
            }
        }
    }
}

package com.limaraya.raya.feature.memories

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.layout.Spacer

import com.limaraya.raya.ui.components.rippleClip

import com.limaraya.raya.ui.components.PillShape

import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalDensity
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
                    Text(if (recap.year == todayYear) t("This year in photos", "Tahun ini dalam foto") else t("Year in photos", "Setahun dalam foto"), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() })
                    Text(t("${recap.photoCount} photos · ${recap.videoCount} videos", "${recap.photoCount} foto · ${recap.videoCount} video"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    TextButton(onClick = { choosing = true }) {
                        Text(recap.year.toString())
                        RayaIcon(R.drawable.ic_raya_caret_down_light, null, Modifier.size(16.dp).padding(start = 2.dp))
                    }
                    RayaDropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                        years.forEach { entry ->
                            RayaDropdownMenuItem(text = { Text(entry.recap.year.toString()) },
                                trailingIcon = if (entry.recap.year == recap.year) ({ RayaIcon(R.drawable.ic_raya_check_regular, null) }) else null,
                                onClick = { preferredYear = entry.recap.year; choosing = false })
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = yearRecapColumns(maxWidth.value, LocalDensity.current.fontScale)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..12).chunked(columns).forEach { months ->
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
                }
            }
            Text(t("${recap.monthPicks.size} months captured · ${recap.captureDays} days",
                "${recap.monthPicks.size} bulan terabadikan · ${recap.captureDays} hari"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                YearRecapAction(R.drawable.ic_raya_images_light, t("View", "Lihat"),
                    { selected.items.firstOrNull()?.let { onOpen(selected.items, it) } }, Modifier.weight(1f))
                YearRecapAction(R.drawable.ic_raya_play_regular, t("Play", "Putar"),
                    { onPlay(selected.items) }, Modifier.weight(1f))
                onCreate?.takeIf { canCreateStory(selected.items) }?.let { create ->
                    YearRecapAction(R.drawable.ic_raya_sparkle_regular, t("Create", "Buat"),
                        { create(selected.items) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun YearRecapAction(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 48.dp)
            .rippleClip(PillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .background(colors.surfaceContainerHigh, PillShape)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RayaIcon(icon, null, Modifier.size(18.dp), tint = colors.primary)
        Spacer(Modifier.size(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

// Every month stays visible; tablet uses a compact contact sheet, while
// large text on a narrow phone has enough room for localized month labels.
internal fun yearRecapColumns(widthDp: Float, fontScale: Float): Int = when {
    widthDp >= 540f * fontScale.coerceAtLeast(1f) -> 6
    widthDp >= 220f * fontScale.coerceAtLeast(1f) -> 4
    else -> 3
}

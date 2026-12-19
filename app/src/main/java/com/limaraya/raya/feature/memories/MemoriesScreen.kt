package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.t

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.fullDateLabel
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import java.util.Calendar
import kotlin.random.Random

private data class MemoryGroup(
    val title: String,
    val subtitle: String,
    val items: List<MediaItem>,
)

/**
 * Kenangan "hari ini tahun lalu": item dengan bulan+tanggal sama di
 * tahun-tahun sebelumnya, dikelompokkan per tahun.
 *
 * Bila tidak ada yang tepat hari ini, cadangan jujur berlabel:
 * sorotan minggu yang sama tahun-tahun lalu, lalu bulan yang sama.
 * Tidak ada yang dikarang seolah-olah dari hari ini.
 */
@Composable
fun MemoriesScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
) {
    val now = remember { Calendar.getInstance() }
    val groups = remember(items) { buildMemoryGroups(items, now) }
    val isExact = groups.firstOrNull()?.title?.endsWith("tahun lalu") == true &&
        groups.none { it.subtitle.startsWith("Sorotan cadangan") }
    val allItems = remember(groups) { groups.flatMap { it.items } }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                RayaIcon(R.drawable.ic_arrow_back, contentDescription = "Kembali")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Kenangan",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    fullDateLabel(now.timeInMillis).substringBefore(","),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (allItems.isNotEmpty()) {
                Button(onClick = { onSlideshow(allItems) }) {
                    RayaIcon(
                        R.drawable.ic_play_arrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(t("Play all", "Putar semua"))
                }
            }
        }

        if (groups.isEmpty()) {
            EmptyState(
                title = "Belum ada kenangan",
                message = "Tidak ada foto atau video dari tanggal ini, minggu ini, " +
                    "atau bulan ini di tahun-tahun lalu. Kenangan akan muncul " +
                    "sendirinya seiring galerimu bertambah.",
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        if (!isExact) {
            Text(
                "Belum ada kenangan tepat hari ini — ini sorotan cadangan dari " +
                    "waktu yang berdekatan di tahun-tahun lalu.",
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(groups, key = { it.title }) { group ->
                MemoryGroupSection(
                    group = group,
                    onOpenViewer = onOpenViewer,
                    onSlideshow = onSlideshow,
                )
            }
        }
    }
}

@Composable
private fun MemoryGroupSection(
    group: MemoryGroup,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    group.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { onSlideshow(group.items) },
                modifier = Modifier.size(48.dp),
            ) {
                RayaIcon(
                    R.drawable.ic_play_arrow,
                    contentDescription = "Putar slideshow ${group.title}",
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        // Grid manual per baris supaya tidak ada lazy bersarang searah.
        val shown = group.items.take(MAX_SHOWN_PER_GROUP)
        shown.chunked(3).forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowItems.forEach { item ->
                    MediaThumb(
                        item = item,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenViewer(group.items, item) },
                        cornerRadius = 10,
                    )
                }
                repeat(3 - rowItems.size) {
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (group.items.size > shown.size) {
            Text(
                "+${group.items.size - shown.size} lainnya — ketuk foto mana pun " +
                    "lalu geser untuk melihat semuanya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val MAX_SHOWN_PER_GROUP = 30

private data class ItemDate(
    val item: MediaItem,
    val year: Int,
    val month: Int,
    val day: Int,
)

/** Ordinal hari dalam tahun non-kabisat (Feb 29 = 60, sesudah Feb 28). */
private fun dayOrdinal(month: Int, day: Int): Int {
    val cumulative = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    return cumulative[month] + day
}

private fun buildMemoryGroups(items: List<MediaItem>, now: Calendar): List<MemoryGroup> {
    val currentYear = now.get(Calendar.YEAR)
    val nowMonth = now.get(Calendar.MONTH)
    val nowDay = now.get(Calendar.DAY_OF_MONTH)
    val nowIsMar1NonLeap = nowMonth == Calendar.MARCH && nowDay == 1 &&
        now.getActualMaximum(Calendar.DAY_OF_YEAR) == 365

    // Satu pass, satu Calendar dipakai ulang (dulu Calendar baru per
    // item di tiga pass terpisah di main thread).
    val cal = Calendar.getInstance()
    val dated = ArrayList<ItemDate>(items.size)
    for (item in items) {
        if (item.sortTimeMs <= 0) continue
        cal.timeInMillis = item.sortTimeMs
        val year = cal.get(Calendar.YEAR)
        if (year >= currentYear) continue
        dated += ItemDate(
            item, year, cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    val exact = dated.filter { d ->
        (d.month == nowMonth && d.day == nowDay) ||
            // 29 Februari tahun kabisat lalu tampil 1 Maret tahun
            // non-kabisat supaya tidak hilang tiga dari empat tahun.
            (nowIsMar1NonLeap && d.month == Calendar.FEBRUARY && d.day == 29)
    }
    if (exact.isNotEmpty()) {
        return exact
            .groupBy { it.year }
            .entries
            .sortedByDescending { it.key }
            .map { (year, group) ->
                val yearsAgo = currentYear - year
                MemoryGroup(
                    title = if (yearsAgo == 1) "1 tahun lalu" else "$yearsAgo tahun lalu",
                    subtitle = "$year · ${group.size} item",
                    items = group.map { it.item }.sortedBy { it.sortTimeMs },
                )
            }
    }

    // Cadangan 1: ±3 hari dari tanggal ini, sirkular melewati tahun
    // baru (30 Des dekat 1 Jan) dan stabil terhadap tahun kabisat.
    val nowOrdinal = dayOrdinal(nowMonth, nowDay)
    val sameWeek = dated.filter { d ->
        val diff = kotlin.math.abs(dayOrdinal(d.month, d.day) - nowOrdinal)
        minOf(diff, 365 - diff) <= 3
    }.map { it.item }
    if (sameWeek.isNotEmpty()) {
        return listOf(
            MemoryGroup(
                title = "Minggu ini, tahun-tahun lalu",
                subtitle = "Sorotan cadangan · ${sameWeek.size} item",
                items = stableShuffle(sameWeek, now).take(48),
            ),
        )
    }

    // Cadangan 2: bulan yang sama tahun lalu+.
    val sameMonth = dated.filter { it.month == nowMonth }.map { it.item }
    if (sameMonth.isNotEmpty()) {
        return listOf(
            MemoryGroup(
                title = "Bulan ini, tahun-tahun lalu",
                subtitle = "Sorotan cadangan · ${sameMonth.size} item",
                items = stableShuffle(sameMonth, now).take(48),
            ),
        )
    }

    return emptyList()
}

/** Acak yang stabil dalam satu hari, berganti besok. */
private fun stableShuffle(items: List<MediaItem>, now: Calendar): List<MediaItem> {
    val seed = now.get(Calendar.YEAR) * 1000L + now.get(Calendar.DAY_OF_YEAR)
    return items.shuffled(Random(seed))
}

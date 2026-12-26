package com.limaraya.raya.feature.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MosaicShape
import com.limaraya.raya.data.planEditorialMosaic
import com.limaraya.raya.ui.components.EditorialMosaicLayout
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields
import java.time.DayOfWeek
import kotlin.coroutines.coroutineContext

private class DateSourceKey(val source: List<MediaItem>) {
    override fun equals(other: Any?): Boolean = other is DateSourceKey && other.source === source
    override fun hashCode(): Int = System.identityHashCode(source)
}

private data class DateSheetSnapshot(
    val source: List<MediaItem>, val zone: ZoneId, val index: MomentDateIndex,
)

/**
 * Date browsing works with the caller's current filtered scope only. No MediaStore
 * reads or image loads. Caller revalidates the key against the current presentation
 * before scrolling (including a collapsed stack if applicable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JumpToDateSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onJump: (String) -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val prepared by produceState<DateSheetSnapshot?>(null, DateSourceKey(items), zone) {
        value = null
        val index = withContext(Dispatchers.Default) {
            val context = coroutineContext
            MomentDateIndex.build(items.size, zone,
                timestampAt = { items[it].sortTimeMs },
                hasCaptureDateAt = { items[it].dateTakenMs > 0 },
                keyAt = { items[it].key },
                checkCancelled = { context.ensureActive() },
                previewScoreAt = { i -> items[i].let { item ->
                    when {
                        item.isScreenshot || item.needsExternalDecoder -> 0
                        item.isVideo || item.isAnimated -> 1
                        item.width <= 0 || item.height <= 0 -> 2
                        item.relativePath.startsWith("DCIM/", ignoreCase = true) -> 4
                        else -> 3
                    }
                } },
            )
        }
        value = DateSheetSnapshot(items, zone, index)
    }
    val index = prepared?.takeIf { it.source === items && it.zone == zone }?.index
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val shortWindow = screenHeight < 440
    val maxHeight = (screenHeight * if (shortWindow) 0.88f else 0.78f).dp
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                val calendar = useMomentCalendarGrid(maxWidth.value, LocalDensity.current.fontScale, screenHeight.toFloat())
                when {
                    index == null -> Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Text(t("Finding dates…", "Mencari tanggal…"), style = MaterialTheme.typography.bodyMedium)
                    }
                    index.months.isEmpty() -> Column(
                        Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(t("Jump to date", "Lompat ke tanggal"), style = MaterialTheme.typography.titleLarge)
                        Text(t("No dated items in this view.", "Tidak ada item bertanggal di tampilan ini."))
                    }
                    else -> DateSheetContent(index, items, calendar, maxHeight = maxHeight.value, onJump = onJump)
                }
            }
        }
    }
}

@Composable
private fun DateSheetContent(index: MomentDateIndex, source: List<MediaItem>, calendar: Boolean, maxHeight: Float, onJump: (String) -> Unit) {
    var month by remember(index) { mutableStateOf(index.months.first()) }
    var chooseYear by remember(index) { mutableStateOf(false) }
    var yearOverview by remember(index) { mutableStateOf(false) }
    var overviewYear by remember(index) { mutableStateOf(month.year) }
    val months = index.months
    val monthPosition = months.indexOf(month)
    val locale = I18n.locale
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val dayFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val shortDayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    val numberFormat = remember(locale) { java.text.NumberFormat.getIntegerInstance(locale) }
    val firstDay = remember(locale) { WeekFields.of(locale).firstDayOfWeek.value }
    val weeks = remember(month, firstDay) { monthCalendarDays(month, firstDay) }
    val years = remember(index) { months.map { it.year }.distinct() }
    val activeDays = remember(index, month) {
        (1..month.lengthOfMonth()).map { month.atDay(it) }.filter { index[it] != null }
    }
    val yearPosition = years.indexOf(overviewYear)
    val yearRows = remember(index, overviewYear, firstDay, calendar, yearOverview) {
        if (yearOverview) momentYearRows(index, overviewYear, firstDay, calendar) else emptyList()
    }
    val onDay = { day: LocalDate -> index[day]?.key?.let(onJump); Unit }
    val highlightPicks = remember(index, month, overviewYear, yearOverview) {
        if (yearOverview) index.highlights(overviewYear) else index.highlights(month.year, month)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(month, chooseYear, yearOverview, overviewYear) { listState.scrollToItem(0) }
    LazyColumn(
        Modifier.fillMaxWidth().heightIn(max = maxHeight.dp),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (yearOverview) t("Year in pictures", "Setahun dalam foto") else t("Jump to date", "Lompat ke tanggal"),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = {
                    if (!yearOverview) overviewYear = month.year
                    else if (overviewYear != month.year) month = months.first { it.year == overviewYear }
                    yearOverview = !yearOverview
                    chooseYear = false
                }) {
                    Text(if (yearOverview) t("Month", "Bulan") else t("Year", "Tahun"))
                }
            }
        }
        if (yearOverview) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { overviewYear = years[yearPosition + 1] }, enabled = yearPosition + 1 < years.size) {
                        RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Earlier year", "Tahun sebelumnya"),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (yearPosition + 1 < years.size) 1f else 0.38f))
                    }
                    Text(overviewYear.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = { overviewYear = years[yearPosition - 1] }, enabled = yearPosition > 0) {
                        RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Later year", "Tahun berikutnya"),
                            Modifier.rotate(180f), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (yearPosition > 0) 1f else 0.38f))
                    }
                }
            }
            if (highlightPicks.isNotEmpty()) item(key = "year-highlights") {
                MomentHighlightStrip(highlightPicks.mapNotNull { source.getOrNull(it) }, onJump)
            }
            items(yearRows, key = { row ->
                when (row) {
                    is MomentYearRow.Month -> "year-month-${row.month}"
                    is MomentYearRow.Week -> "year-week-${row.days.firstNotNullOf { it }}"
                    is MomentYearRow.Day -> "year-day-${row.date}"
                }
            }) { row ->
                when (row) {
                    is MomentYearRow.Month -> Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    month = row.month
                                    yearOverview = false
                                }.padding(top = if (maxHeight < 400f) 2.dp else 12.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(row.month.format(monthFormatter), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Column(horizontalAlignment = Alignment.End) {
                                Text(numberFormat.format(row.count), style = MaterialTheme.typography.labelLarge)
                                if (row.approximateCount > 0) Text(t("Includes added dates", "Termasuk tanggal ditambahkan"),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (calendar) Row(Modifier.fillMaxWidth()) {
                            for (i in 0..6) {
                                val weekday = DayOfWeek.of((firstDay - 1 + i) % 7 + 1)
                                Text(weekday.getDisplayName(java.time.format.TextStyle.SHORT, locale),
                                    Modifier.weight(1f), textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    is MomentYearRow.Week -> Row(Modifier.fillMaxWidth()) {
                        row.days.forEach { day ->
                            Box(Modifier.weight(1f).heightIn(min = 70.dp), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    val entry = index[day]
                                    if (entry != null) YearPhotoDay(day, entry, source, dayFormatter, true, onDay)
                                    else Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    is MomentYearRow.Day -> index[row.date]?.let { entry ->
                        YearPhotoDay(row.date, entry, source, dayFormatter, false, onDay)
                    }
                }
            }
        } else item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { month = months[monthPosition + 1]; chooseYear = false },
                    enabled = monthPosition + 1 < months.size,
                ) {
                    RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Earlier month with media", "Bulan sebelumnya yang berisi media"),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (monthPosition + 1 < months.size) 1f else 0.38f))
                }
                TextButton(onClick = { chooseYear = !chooseYear }, modifier = Modifier.weight(1f)) {
                    Text(month.format(monthFormatter), style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center)
                    RayaIcon(R.drawable.ic_raya_caret_down_regular,
                        t("Choose year and month", "Pilih tahun dan bulan"), Modifier.size(16.dp).padding(start = 2.dp))
                }
                IconButton(
                    onClick = { month = months[monthPosition - 1]; chooseYear = false },
                    enabled = monthPosition > 0,
                ) {
                    RayaIcon(R.drawable.ic_raya_arrow_left_regular,
                        t("Later month with media", "Bulan berikutnya yang berisi media"), Modifier.rotate(180f),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (monthPosition > 0) 1f else 0.38f))
                }
            }
        }
        if (!yearOverview && !chooseYear && highlightPicks.isNotEmpty()) item(key = "month-highlights") {
            MomentHighlightStrip(highlightPicks.mapNotNull { source.getOrNull(it) }, onJump)
        }
        if (!yearOverview && chooseYear) {
            item {
                Text(t("Choose a month", "Pilih bulan"), style = MaterialTheme.typography.labelLarge)
            }
            items(years, key = { "year-$it" }) { year ->
                Column(Modifier.fillMaxWidth()) {
                    Text(year.toString(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    months.filter { it.year == year }.forEach { candidate ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { month = candidate; chooseYear = false }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(candidate.format(monthFormatter), color = if (candidate == month)
                                MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        } else if (!yearOverview && calendar) {
            item {
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0..6) {
                        val dayOfWeek = DayOfWeek.of((firstDay - 1 + i) % 7 + 1)
                        Text(dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale),
                            Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
            items(weeks) { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val entry = day?.let { index[it] }
                        Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                            if (day != null) Column(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(if (entry != null) Modifier
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                        .clickable(role = Role.Button) { onDay(day) }
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = day.format(dayFormatter) + ", " +
                                                I18n.count(entry.count, "item", "items", "item") +
                                                if (entry.approximateCount > 0) ", " + t("includes approximate dates", "termasuk perkiraan tanggal") else ""
                                        } else Modifier.clearAndSetSemantics {})
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(day.dayOfMonth.toString(),
                                    color = if (entry != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelLarge)
                                if (entry != null) Text(
                                    if (entry.count >= 1000) "999+" else entry.count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        } else if (!yearOverview) {
            items(activeDays, key = { it.toEpochDay() }) { day ->
                val entry = index[day] ?: return@items
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onDay(day) }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(day.format(shortDayFormatter), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(numberFormat.format(entry.count), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                        if (entry.approximateCount > 0) Text(t("Approx.", "Perkiraan"),
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        if (!chooseYear) item {
            Text(
                t("Some dates use the date added when a capture date is unavailable.", "Jika tanggal pengambilan tidak tersedia, tanggal ditambahkan digunakan."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )
            if (index.undatedCount > 0) Text(
                t("${numberFormat.format(index.undatedCount)} items have no usable date.", "${numberFormat.format(index.undatedCount)} item tidak memiliki tanggal yang valid."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}


@Composable
private fun YearPhotoDay(
    day: LocalDate,
    entry: MomentDay,
    source: List<MediaItem>,
    formatter: DateTimeFormatter,
    calendar: Boolean,
    onDay: (LocalDate) -> Unit,
) {
    // Positional index belongs to this exact source snapshot. No map/list of
    // per-media thumbnails, no eager decode and no full-resolution requests.
    val cover = source.getOrNull(entry.coverIndex)?.takeIf { it.key == entry.key }
    val sizePx = with(LocalDensity.current) { 72.dp.roundToPx().coerceIn(64, 192) }
    val caption = when {
        entry.approximateCount == entry.count -> t("Added date", "Tanggal ditambahkan")
        entry.approximateCount > 0 -> t("Includes added dates", "Termasuk tanggal ditambahkan")
        else -> t("Capture date", "Tanggal pengambilan")
    }
    val description = day.format(formatter) + ", " + I18n.count(entry.count, "item", "items", "item") + ", " + caption
    val action = Modifier.clip(RoundedCornerShape(10.dp))
        .clickable(role = Role.Button) { onDay(day) }
        .semantics(mergeDescendants = true) { contentDescription = description }
    if (calendar) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 70.dp).then(action),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f)
                    .padding(2.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) MediaThumb(cover, Modifier.fillMaxWidth().aspectRatio(1f),
                    contentDescription = null, cornerRadius = 8, showDurationBadge = false, sizePx = sizePx)
            }
            Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall)
            if (entry.approximateCount > 0) Text("≈", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).then(action).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) {
                if (cover != null) MediaThumb(cover, Modifier.size(52.dp),
                    contentDescription = null, cornerRadius = 8, showDurationBadge = false, sizePx = sizePx)
            }
            Column(Modifier.weight(1f)) {
                Text(day.format(formatter), style = MaterialTheme.typography.bodyMedium)
                Text(caption, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.count.toString(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Real media previews only. A tap uses the existing guarded scroll-to-key path. */
@Composable
private fun MomentHighlightStrip(picks: List<MediaItem>, onJump: (String) -> Unit) {
    if (picks.isEmpty()) return
    val radius = 12
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(t("Highlights", "Sorotan"), style = MaterialTheme.typography.titleSmall)
        val hero = picks.first()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val heroSize = with(LocalDensity.current) { maxWidth.roundToPx().coerceIn(160, 640) }
            if (picks.size == 3 && maxWidth >= 220.dp) {
                val block = remember(picks) { planEditorialMosaic(0, 3, 2, { MosaicShape.Standard }).single() }
                EditorialMosaicLayout(block, 5, Modifier.fillMaxWidth()) { tile ->
                    val item = picks[tile.offset]
                    MediaThumb(item, Modifier.fillMaxSize().clip(RoundedCornerShape(radius.dp))
                        .clickable(role = Role.Button) { onJump(item.key) }, contentDescription = item.name,
                        cornerRadius = radius, sizePx = if (tile.columns > 1) heroSize else (heroSize / 3).coerceAtLeast(96),
                        animateGif = false)
                }
            } else if (picks.size == 2 && maxWidth >= 220.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    picks.forEach { item ->
                        MediaThumb(item, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(radius.dp))
                            .clickable(role = Role.Button) { onJump(item.key) }, contentDescription = item.name,
                            cornerRadius = radius, sizePx = (heroSize / 2).coerceAtLeast(96), animateGif = false)
                    }
                }
            } else MediaThumb(hero, Modifier.fillMaxWidth().aspectRatio(1.8f).clip(RoundedCornerShape(radius.dp))
                .clickable(role = Role.Button) { onJump(hero.key) }, contentDescription = hero.name,
                cornerRadius = radius, sizePx = heroSize, animateGif = false)
        }
    }
}

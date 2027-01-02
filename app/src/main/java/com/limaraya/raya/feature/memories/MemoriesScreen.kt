package com.limaraya.raya.feature.memories

import com.limaraya.raya.data.safeBoolean

import com.limaraya.raya.data.safeStringSet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.TextButton
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.MaterialTheme
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.forMedia
import com.limaraya.raya.data.memoryExclusions
import com.limaraya.raya.data.memoryLabelKey
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MemoryGroupSpec
import com.limaraya.raya.data.MemoryInput
import com.limaraya.raya.data.MemoryKind
import com.limaraya.raya.data.MemoryMatch
import com.limaraya.raya.data.buildMemoryTimeline
import com.limaraya.raya.data.memoryPlaybackKeys
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.GalleryBarTitle
import com.limaraya.raya.ui.components.ChromeCircleButton
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import java.time.Duration
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private data class MemoryGroup(val spec: MemoryGroupSpec, val items: List<MediaItem>)
private data class PendingMemoryExclusion(val key: String, val description: String)
private data class MemoryPresentation(
    val revision: Any,
    val groups: List<MemoryGroup>,
    val playback: List<MediaItem>,
    val yearly: List<YearMemoryUi>,
    val captureDays: Map<MonthDay, List<MediaItem>>,
)

@Composable
private fun rememberLocalToday(): LocalDate {
    val zone = ZoneId.systemDefault()
    val today by produceState(LocalDate.now(zone), zone) {
        while (true) {
            val now = ZonedDateTime.now(zone)
            value = now.toLocalDate()
            val next = value.plusDays(1).atStartOfDay(zone)
            delay(Duration.between(now, next).toMillis().coerceAtLeast(1_000L))
        }
    }
    return today
}

/**
 * Visible MediaStore library only (scope supplied by the caller).
 * Date grouping never decodes images, infers a location, or uploads data.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoriesScreen(
    items: List<MediaItem>,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSlideshow: (List<MediaItem>) -> Unit,
    onSaveCollection: ((String, List<MediaItem>) -> Unit)? = null,
    itemMeta: Map<String, ItemMeta> = emptyMap(),
    onCreateFilm: ((String, List<MediaItem>) -> Unit)? = null,
    onCreatePostcard: ((List<MediaItem>) -> Unit)? = null,
    onCreateStory: ((List<MediaItem>) -> Unit)? = null,
    onPresent: ((List<MediaItem>) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    // Small local preference only: group kind + date, not files or locations.
    val privacyPrefs = remember(context) { context.getSharedPreferences("raya_memories", 0) }
    var hiddenGroups by remember(privacyPrefs) {
        mutableStateOf(privacyPrefs.safeStringSet("hidden_groups"))
    }
    var exclusionKeys by remember(privacyPrefs) {
        mutableStateOf(privacyPrefs.safeStringSet("memory_exclusions"))
    }
    var pendingExclusion by remember { mutableStateOf<PendingMemoryExclusion?>(null) }
    fun setExclusions(keys: Set<String>) {
        exclusionKeys = keys
        privacyPrefs.edit().putStringSet("memory_exclusions", keys).apply()
    }
    var includeScreenshots by remember(privacyPrefs) {
        mutableStateOf(privacyPrefs.safeBoolean("include_screenshots", false))
    }
    fun setHidden(groups: Set<String>) {
        hiddenGroups = groups
        privacyPrefs.edit().putStringSet("hidden_groups", groups).apply()
    }
    var menu by remember { mutableStateOf(false) }
    val today = rememberLocalToday()
    val zone = ZoneId.systemDefault()
    val reviewing = LocalMediaScopeReview.current
    val revision = remember(items, today, zone, reviewing, hiddenGroups, exclusionKeys, includeScreenshots, itemMeta) { Any() }
    val latestRevision by rememberUpdatedState(revision)
    val result by produceState<MemoryPresentation?>(null, revision) {
        value = if (reviewing) null else withContext(Dispatchers.Default) {
            val index = HashMap<String, MediaItem>()
            val inputs = ArrayList<MemoryInput>()
            items.forEachIndexed { i, item ->
                if (i % 256 == 0) coroutineContext.ensureActive()
                if (!item.trashed && item.id >= 0 && (includeScreenshots || !item.isScreenshot) &&
                    index.putIfAbsent(item.key, item) == null) {
                    // A recycled MediaStore ID must not resurrect an old
                    // place annotation on a different photo.
                    val meta = itemMeta[item.key]?.forMedia(item)
                    inputs += MemoryInput(item.key, item.dateTakenMs, item.dateAddedSec,
                        placeLabel = meta?.placeLabel.orEmpty(), tags = meta?.tags.orEmpty(), isVideo = item.isVideo)
                }
            }
            val job = coroutineContext
            val timeline = buildMemoryTimeline(inputs, today, zone, memoryExclusions(exclusionKeys)) { job.ensureActive() }
            val specs = timeline.groups.filterNot { it.visibilityKey in hiddenGroups }
            val groups = specs.map { spec ->
                MemoryGroup(spec, spec.members.mapNotNull { index[it.key] })
            }.filter { it.items.isNotEmpty() }
            val yearly = timeline.yearly.map { recap ->
                job.ensureActive()
                YearMemoryUi(recap, recap.members.mapNotNull { index[it.key] },
                    recap.monthPicks.mapNotNull { (month, entry) -> index[entry.key]?.let { month to it } }.toMap())
            }.filter { it.items.isNotEmpty() }
            val days = timeline.captureDays.mapValues { (_, rows) ->
                job.ensureActive()
                rows.sortedByDescending { it.timestamp }.mapNotNull { index[it.key] }
            }
            MemoryPresentation(revision, groups, memoryPlaybackKeys(specs).mapNotNull(index::get), yearly, days)
        }
    }
    val current = result?.takeIf { it.revision === revision }
    val groups = current?.groups.orEmpty()

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        CenteredGalleryBar(
            start = {
                ChromeCircleButton(
                    icon = R.drawable.ic_raya_arrow_left_regular,
                    contentDescription = t("Back", "Kembali"),
                    onClick = onBack,
                )
            },
            end = {
                Box {
                    ChromeCircleButton(
                        icon = R.drawable.ic_raya_dots_three_light,
                        contentDescription = t("Memories options", "Opsi kenangan"),
                        onClick = { menu = true },
                    )
                    RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (current?.playback?.isNotEmpty() == true) RayaDropdownMenuItem(
                            text = { Text(t("Play all memories", "Putar semua kenangan")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_raya_play_regular, null) },
                            onClick = { menu = false; if (latestRevision === current.revision) onSlideshow(current.playback) },
                        )
                        RayaDropdownMenuItem(
                            text = { Text(t("Include screenshots", "Sertakan tangkapan layar")) },
                            modifier = Modifier.semantics {
                                stateDescription = if (includeScreenshots) t("Included", "Disertakan") else t("Excluded", "Tidak disertakan")
                            },
                            leadingIcon = { RayaIcon(R.drawable.ic_screenshot_monitor, null) },
                            trailingIcon = if (includeScreenshots) ({ RayaIcon(R.drawable.ic_raya_check_regular, null) }) else null,
                            onClick = {
                                includeScreenshots = !includeScreenshots
                                privacyPrefs.edit().putBoolean("include_screenshots", includeScreenshots).apply()
                                menu = false
                            },
                        )
                        if (hiddenGroups.isNotEmpty() || exclusionKeys.isNotEmpty()) RayaDropdownMenuItem(
                            text = { Text(t("Restore hidden memories", "Pulihkan kenangan tersembunyi")) },
                            leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_counter_clockwise_regular, null) },
                            onClick = { menu = false; setHidden(emptySet()); setExclusions(emptySet()) },
                        )
                    }
                }
            },
        ) {
            GalleryBarTitle(t("Memories", "Kenangan"))
        }
        when {
            current == null -> GalleryLoading(Modifier.weight(1f).fillMaxWidth(),
                t("Finding memories", "Mencari kenangan"))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = Bloom.gutter, end = Bloom.gutter, top = Bloom.step, bottom = Bloom.area),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "memory-utilities", span = { GridItemSpan(maxLineSpan) }) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val sideBySide = maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.3f
                        // Weighted children avoid a one-pixel overflow wrapping the second
                        // shortcut to another row on otherwise wide displays.
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            maxItemsInEachRow = if (sideBySide) 2 else 1) {
                            RayaDaysSection(today, current.captureDays,
                                onOpen = { rows, item -> if (latestRevision === current.revision) onOpenViewer(rows, item) },
                                onPlay = { rows -> if (latestRevision === current.revision) onSlideshow(rows) },
                                modifier = Modifier.weight(1f))
                            TimeCapsulesSection(items = items, onOpenViewer = onOpenViewer, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (current.yearly.isNotEmpty()) item(key = "year-recap", span = { GridItemSpan(maxLineSpan) }) {
                    YearMemoryCard(current.yearly, today.year,
                        onOpen = { rows, item -> if (latestRevision === current.revision) onOpenViewer(rows, item) },
                        onPlay = { rows -> if (latestRevision === current.revision) onSlideshow(rows) },
                        onCreate = onCreateStory?.let { callback ->
                            { rows -> if (latestRevision === current.revision) callback(rows) }
                        },
                    )
                }
                if (groups.isEmpty() && current.yearly.isEmpty()) item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        title = t("No memories yet", "Belum ada kenangan"),
                        message = if (hiddenGroups.isNotEmpty() || exclusionKeys.isNotEmpty())
                            t("Hidden memories can be restored from the options menu.", "Kenangan tersembunyi bisa ditampilkan kembali lewat menu opsi.")
                        else t("Memories appear when media has a date.", "Kenangan muncul dari foto atau video bertanggal."),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                        icon = R.drawable.ic_memories,
                    )
                }
                items(groups, key = { it.spec.key }) { group ->
                    MemoryCard(
                        group = group,
                        today = today,
                        onOpen = { item ->
                            if (latestRevision === current.revision) onOpenViewer(group.items, item)
                        },
                        onPlay = {
                            if (latestRevision === current.revision) onSlideshow(group.items)
                        },
                        onHide = {
                            if (latestRevision === current.revision) setHidden(hiddenGroups + group.spec.visibilityKey)
                        },
                        onSave = onSaveCollection?.let { callback ->
                            { if (latestRevision === current.revision) callback(group.spec.title(today), group.items) }
                        },
                        onPostcard = onCreatePostcard?.takeIf { onCreateStory == null && canCreateMemoryPostcard(group.items) }?.let { callback ->
                            { if (latestRevision === current.revision) callback(group.items) }
                        },
                        onFilm = onCreateFilm?.takeIf { onCreateStory == null && canCreateMemoryFilm(group.items) }?.let { callback ->
                            { if (latestRevision === current.revision) callback(group.spec.title(today), group.items) }
                        },
                        onCreate = onCreateStory?.takeIf { canCreateStory(group.items) }?.let { callback ->
                            { if (latestRevision === current.revision) callback(group.items) }
                        },
                        onPresent = onPresent?.let { callback ->
                            { if (latestRevision === current.revision) callback(group.items) }
                        },
                        onExcludeDates = {
                            if (latestRevision === current.revision) pendingExclusion = PendingMemoryExclusion(
                                "date:${group.spec.firstDate}/${group.spec.lastDate}", group.spec.dateLabel())
                        },
                        onExcludePlace = group.spec.placeLabel?.let { place ->
                            { if (latestRevision === current.revision) pendingExclusion = PendingMemoryExclusion(
                                "place:${memoryLabelKey(place)}", place) }
                        },
                        onExcludeTag = { tag ->
                            if (latestRevision === current.revision) pendingExclusion = PendingMemoryExclusion(
                                "tag:${memoryLabelKey(tag)}", tag)
                        },
                    )
                }
            }
        }
    }
    pendingExclusion?.let { exclusion ->
        RayaAlertDialog(
            onDismissRequest = { pendingExclusion = null },
            title = { Text(t("Hide from automatic memories?", "Sembunyikan dari kenangan otomatis?")) },
            text = { Text(t(
                "Hide ${exclusion.description} from automatic memories?",
                "Sembunyikan ${exclusion.description} dari kenangan otomatis?",
            )) },
            confirmButton = {
                RayaPrimaryButton(t("Hide", "Sembunyikan"), onClick = {
                    setExclusions(exclusionKeys + exclusion.key)
                    pendingExclusion = null
                })
            },
            dismissButton = {
                RayaSecondaryButton(t("Cancel", "Batal"), onClick = { pendingExclusion = null })
            },
        )
    }
}

private fun MemoryGroupSpec.title(today: LocalDate): String {
    val period = when (kind) {
        MemoryKind.YearAgo -> {
            val years = today.year - anchor.year
            if (years == 1) t("1 year ago", "1 tahun lalu") else t("$years years ago", "$years tahun lalu")
        }
        MemoryKind.MonthAgo -> t("1 month ago", "1 bulan lalu")
        MemoryKind.ThreeMonthsAgo -> t("3 months ago", "3 bulan lalu")
        MemoryKind.ThisMonth -> {
            val month = anchor.format(DateTimeFormatter.ofPattern("MMMM", I18n.locale))
            t("$month so far", "$month sejauh ini")
        }
        MemoryKind.LastMonth -> {
            val month = anchor.format(DateTimeFormatter.ofPattern("MMMM", I18n.locale))
            t("$month recap", "Rangkuman $month")
        }
        MemoryKind.DateStory -> t("Captured this week", "Jepretan minggu ini")
        MemoryKind.Place -> placeLabel ?: t("Place", "Tempat")
    }
    if (kind == MemoryKind.Place) return if (capturedCount == 0)
        t("Added · $period", "Ditambahkan · $period") else period
    if (kind == MemoryKind.DateStory) return t("Week of ${anchor.format(DateTimeFormatter.ofPattern("d MMM", I18n.locale))}",
        "Minggu ${anchor.format(DateTimeFormatter.ofPattern("d MMM", I18n.locale))}")
    if (match == MemoryMatch.Recap) return period
    val matched = when (match) {
        MemoryMatch.Nearby -> t("Around $period", "Sekitar $period")
        MemoryMatch.Month -> t("That month · ${anchor.year}", "Bulan itu · ${anchor.year}")
        else -> period
    }
    return if (capturedCount == 0) t("Added · $matched", "Ditambahkan · $matched") else matched
}

private fun MemoryGroupSpec.dateLabel(): String {
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(I18n.locale)
    return if (firstDate == lastDate) firstDate.format(fmt)
    else "${firstDate.format(fmt)} – ${lastDate.format(fmt)}"
}

private fun MemoryGroupSpec.countLabel(): String {
    val total = I18n.count(members.size, "item", "items", "item")
    return when {
        addedCount == 0 -> total
        capturedCount == 0 -> total + " · " + t("Date added only", "Hanya tanggal ditambahkan")
        else -> total + " · " + t("$addedCount by date added", "$addedCount berdasar tanggal ditambahkan")
    }
}

/** Three still previews are enough to recognize a story. The viewer and
 * slideshow keep the entire chronological group, including videos. */
@Composable
private fun MemoryCard(
    group: MemoryGroup,
    today: LocalDate,
    onOpen: (MediaItem) -> Unit,
    onPlay: () -> Unit,
    onHide: () -> Unit,
    onSave: (() -> Unit)?,
    onFilm: (() -> Unit)?,
    onPostcard: (() -> Unit)?,
    onCreate: (() -> Unit)?,
    onPresent: (() -> Unit)?,
    onExcludeDates: () -> Unit,
    onExcludePlace: (() -> Unit)?,
    onExcludeTag: (String) -> Unit,
) {
    val spec = group.spec
    val title = spec.title(today)
    val previews = remember(group.items) {
        val members = group.items
        if (members.size <= 3) members
        else listOf(members.first(), members[members.lastIndex / 2], members.last())
    }
    var menu by remember(spec.visibilityKey) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) {
        when (previews.size) {
            1 -> MemoryPreview(previews[0], Modifier.fillMaxWidth().aspectRatio(1.65f), onOpen)
            2 -> Row(Modifier.fillMaxWidth().aspectRatio(1.65f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                previews.forEach { item -> MemoryPreview(item, Modifier.weight(1f).fillMaxSize(), onOpen) }
            }
            else -> Row(Modifier.fillMaxWidth().aspectRatio(1.65f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MemoryPreview(previews[0], Modifier.weight(2f).fillMaxSize(), onOpen)
                Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MemoryPreview(previews[1], Modifier.weight(1f).fillMaxWidth(), onOpen)
                    MemoryPreview(previews[2], Modifier.weight(1f).fillMaxWidth(), onOpen)
                }
            }
        }
        // Overlay teks di atas gradasi bawah; tinggi mengikuti isi agar
        // fontScale besar membungkus, bukan kepotong.
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .72f))))
                .padding(start = 16.dp, end = 8.dp, top = 32.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f).padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() })
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        spec.dateLabel() + " · " + spec.countLabel(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = .85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (group.items.size > previews.size) {
                        Box(
                            Modifier.heightIn(min = 48.dp)
                                .clip(com.limaraya.raya.ui.components.PillShape)
                                .clickable(role = Role.Button) { onOpen(group.items.first()) }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                t("View all", "Lihat semua"),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            ChromeCircleButton(
                icon = R.drawable.ic_play_arrow,
                contentDescription = t("Play $title", "Putar $title"),
                onClick = onPlay,
            )
        }
        Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            ChromeCircleButton(
                icon = R.drawable.ic_raya_dots_three_light,
                contentDescription = t("Memory options", "Opsi kenangan"),
                onClick = { menu = true },
            )
                RayaDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    onSave?.let { save -> RayaDropdownMenuItem(
                        text = { Text(t("Save as collection", "Simpan sebagai koleksi")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                        onClick = { menu = false; save() },
                    ) }
                    onCreate?.let { create -> RayaDropdownMenuItem(
                        text = { Text(t("Create", "Buat")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_sparkle_regular, null) },
                        onClick = { menu = false; create() },
                    ) }
                    onPresent?.let { present -> RayaDropdownMenuItem(
                        text = { Text(t("Present", "Presentasikan")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_player_fullscreen, null) },
                        onClick = { menu = false; present() },
                    ) }
                    onPostcard?.let { create -> RayaDropdownMenuItem(
                        text = { Text(t("Create postcard", "Buat kartu kenangan")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                        onClick = { menu = false; create() },
                    ) }
                    onFilm?.let { create -> RayaDropdownMenuItem(
                        text = { Text(t("Create memory film", "Buat film kenangan")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_movie, null) },
                        onClick = { menu = false; create() },
                    ) }
                    RayaDropdownMenuItem(
                        text = { Text(t("Hide these dates from memories", "Sembunyikan tanggal ini dari kenangan")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_calendar_blank_regular, null) },
                        onClick = { menu = false; onExcludeDates() },
                    )
                    onExcludePlace?.let { exclude -> RayaDropdownMenuItem(
                        text = { Text(t("Hide this place from memories", "Sembunyikan tempat ini dari kenangan")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_location_on, null) },
                        onClick = { menu = false; exclude() },
                    ) }
                    spec.commonTags.sorted().take(4).forEach { tag -> RayaDropdownMenuItem(
                        text = { Text(t("Hide tag: $tag", "Sembunyikan tag: $tag")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_raya_funnel_simple_light, null) },
                        onClick = { menu = false; onExcludeTag(tag) },
                    ) }
                    RayaDropdownMenuItem(
                        text = { Text(t("Hide this memory group", "Sembunyikan grup kenangan ini")) },
                        leadingIcon = { RayaIcon(R.drawable.ic_visibility_off, null) },
                        onClick = { menu = false; onHide() },
                    )
                }
        }
    }
}

@Composable
private fun MemoryPreview(item: MediaItem, modifier: Modifier, onOpen: (MediaItem) -> Unit) {
    Box(modifier.clickable(role = Role.Button) { onOpen(item) }) {
        MediaThumb(item, Modifier.fillMaxSize(), cornerRadius = 0, animateGif = false)
    }
}


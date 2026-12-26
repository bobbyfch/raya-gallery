package com.limaraya.raya.feature.memories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CapsulePanel { List, Draft, Picker, Open }
private class CapsuleSource(val items: List<MediaItem>) {
    override fun equals(other: Any?): Boolean = other is CapsuleSource && other.items === items
    override fun hashCode(): Int = System.identityHashCode(items)
}
private data class CapsuleResolved(val source: List<MediaItem>, val media: List<MediaItem>)

private suspend fun resolveCapsule(refs: List<CapsuleMediaRef>, items: List<MediaItem>): List<MediaItem> =
    withContext(Dispatchers.Default) {
        val context = coroutineContext
        resolveCapsuleMedia(refs, items, MediaItem::key, MediaItem::capsuleRef) { context.ensureActive() }
    }

/**
 * Place once in Kenangan, before its loading/empty branch. The caller supplies
 * ONLY the current, permission-checked visible gallery (never vault/trash).
 * The capsule is a local reminder, not a security lock or a copy/backup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeCapsulesSection(
    items: List<MediaItem>,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current.applicationContext
    val store = remember(ctx) { TimeCapsuleStore(ctx) }
    val scope = rememberCoroutineScope()
    val latestItems by rememberUpdatedState(items)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var today by remember { mutableStateOf(LocalDate.now()) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var capsules by remember { mutableStateOf<List<TimeCapsule>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        capsules = withContext(Dispatchers.IO) { store.load() }
        loaded = true
    }
    var panel by remember { mutableStateOf<CapsulePanel?>(null) }
    var active by remember { mutableStateOf<TimeCapsule?>(null) }
    var delete by remember { mutableStateOf<TimeCapsule?>(null) }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today.plusDays(1)) }
    var refs by remember { mutableStateOf<List<CapsuleMediaRef>>(emptyList()) }
    var showDate by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val locale = I18n.locale
    val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val dueCount = capsules.orEmpty().count { it.isDue(today) }
    fun startDraft() {
        title = ""; message = ""; date = LocalDate.now().plusDays(1); refs = emptyList()
        problem = null; panel = CapsulePanel.Draft
    }
    fun close() {
        if (!busy) { panel = null; active = null; refs = emptyList(); title = ""; message = ""; problem = null }
    }

    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button) { panel = CapsulePanel.List; problem = null }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RayaIcon(R.drawable.ic_raya_notebook_light, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(t("Time capsules", "Kapsul waktu"), style = MaterialTheme.typography.titleSmall)
            Text(
                when {
                    dueCount > 0 -> I18n.count(dueCount,"capsule ready","capsules ready","kapsul siap dibuka")
                    capsules.orEmpty().isNotEmpty() -> I18n.count(capsules!!.size,"saved capsule","saved capsules","kapsul tersimpan")
                    else -> t("Revisit photos later", "Kenang kembali nanti")
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RayaIcon(R.drawable.ic_native_chevron_right, null, Modifier.size(20.dp))
    }

    if (panel != null) {
        val configuration = LocalConfiguration.current
        val compactHeight = configuration.screenHeightDp < 480
        val wideLayout = configuration.screenWidthDp >= 540
        val busyNow by rememberUpdatedState(busy)
        ModalBottomSheet(
            onDismissRequest = ::close,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
                confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden || !busyNow }),
            sheetGesturesEnabled = !busy,
            // Keep the familiar drag handle in list mode; creation/picking
            // have explicit close/back controls and need the vertical space.
            dragHandle = if (panel == CapsulePanel.List && !compactHeight) ({ androidx.compose.material3.BottomSheetDefaults.DragHandle() }) else null,
            sheetMaxWidth = if (wideLayout) 760.dp else 560.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().then(
                    if (panel != CapsulePanel.List || compactHeight) Modifier.fillMaxHeight()
                    else Modifier.heightIn(max = (configuration.screenHeightDp * .85f).dp),
                ).navigationBarsPadding().imePadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (panel) {
                    CapsulePanel.List -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Time capsules", "Kapsul waktu"), Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge)
                            // One primary action in the empty state, not an
                            // identical action in both the heading and body.
                            if (capsules.orEmpty().isNotEmpty()) IconButton(onClick = ::startDraft,
                                enabled = loaded && capsules != null &&
                                    capsules.orEmpty().size < MAX_CAPSULES && items.isNotEmpty() && !busy) {
                                RayaIcon(R.drawable.ic_raya_plus_regular, t("Create time capsule", "Buat kapsul waktu"))
                            }
                            IconButton(onClick = ::close, enabled = !busy) {
                                RayaIcon(R.drawable.ic_raya_x_regular, t("Close", "Tutup"))
                            }
                        }
                        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).clipToBounds(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!loaded) item { CircularProgressIndicator(Modifier.size(28.dp)) }
                            else if (capsules == null) item {
                                Text(t("Saved capsules could not be read. Existing data was not changed.",
                                    "Kapsul tersimpan tidak bisa dibaca. Data lama tidak diubah."), color = MaterialTheme.colorScheme.error)
                            } else if (capsules.orEmpty().isEmpty()) item {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(t("Choose photos and a date to revisit them.", "Pilih foto dan tanggal untuk melihatnya lagi."),
                                        style = MaterialTheme.typography.bodyMedium)
                                    Button(onClick = ::startDraft, enabled = items.isNotEmpty() && !busy) {
                                        Text(t("Create capsule", "Buat kapsul"))
                                    }
                                }
                            }
                            items(capsules.orEmpty(), key = { it.id }) { capsule ->
                                val due = capsule.isDue(today)
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(enabled = due && !busy, role = Role.Button) {
                                            active = capsule; panel = CapsulePanel.Open; problem = null
                                        }.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(capsule.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            (if (due) t("Ready · ", "Siap · ") else t("Opens · ", "Dibuka · ")) + capsule.openDate.format(dateFormatter),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { delete = capsule }, enabled = !busy) {
                                        RayaIcon(R.drawable.ic_raya_trash_regular, t("Remove capsule", "Hapus kapsul"))
                                    }
                                }
                            }
                            item {
                                Text(t("Photos stay where they are. A capsule is a reminder, not a locked vault.",
                                    "Foto tetap di tempatnya. Kapsul adalah pengingat, bukan vault terkunci."),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 8.dp))
                            }
                        }
                    }
                    CapsulePanel.Draft -> Column(
                        Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Create capsule", "Buat kapsul waktu"), Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleLarge)
                            IconButton(onClick = {
                                panel = CapsulePanel.List; refs = emptyList(); title = ""; message = ""; problem = null
                            }, enabled = !busy) { RayaIcon(R.drawable.ic_raya_x_regular, t("Cancel draft", "Batalkan draf")) }
                        }
                        val preview by produceState<CapsuleResolved?>(null, refs, CapsuleSource(items)) {
                            value = null
                            if (refs.isNotEmpty()) value = CapsuleResolved(items, resolveCapsule(refs.take(3), items))
                        }
                        val selectedPreviews = preview?.takeIf { it.source === items }?.media.orEmpty()
                        val titleField: @Composable () -> Unit = {
                            CapsuleTextField(title, { if (it.length <= MAX_CAPSULE_TITLE) title = it },
                                t("Title", "Judul"), Modifier.fillMaxWidth(), enabled = !busy)
                        }
                        val messageField: @Composable () -> Unit = {
                            CapsuleTextField(message, { if (it.length <= MAX_CAPSULE_MESSAGE) message = it },
                                t("Message (optional)", "Pesan (opsional)"), Modifier.fillMaxWidth(),
                                enabled = !busy, singleLine = false, minLines = 1, maxLines = 4)
                        }
                        val requiredChoices: @Composable () -> Unit = {
                            CapsuleChoiceRow(R.drawable.ic_raya_calendar_blank_regular, t("Opens on", "Dibuka pada"),
                                date.format(dateFormatter), enabled = !busy, onClick = { showDate = true })
                            CapsuleChoiceRow(R.drawable.ic_raya_images_light, t("Photos & videos", "Foto & video"),
                                if (refs.isEmpty()) t("Choose media", "Pilih media")
                                else I18n.count(refs.size, "item selected", "items selected", "item dipilih"),
                                enabled = !busy, onClick = { panel = CapsulePanel.Picker })
                            if (selectedPreviews.isNotEmpty()) Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                selectedPreviews.forEach { media ->
                                    MediaThumb(media, Modifier.size(48.dp), cornerRadius = 8, sizePx = 128, animateGif = false)
                                }
                            }
                        }
                        Column(Modifier.fillMaxWidth().weight(1f).clipToBounds().verticalScroll(rememberScrollState())
                            .padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                if (maxWidth >= 500.dp && LocalDensity.current.fontScale <= 1.5f) {
                                    // Short landscape & tablet: both required choices next to
                                    // the title rather than below a full-height optional field.
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            titleField(); messageField()
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            requiredChoices()
                                        }
                                    }
                                } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    titleField(); requiredChoices(); messageField()
                                }
                            }
                            // This is a local reference reminder, not a vault.
                            Text(t("Original files remain unchanged.", "Foto dan video asli tetap utuh."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                        Button(
                            onClick = {
                                val draft = newTimeCapsule(title, message, date, refs, LocalDate.now()) ?: return@Button
                                val snapshot = latestItems
                                busy = true; problem = null
                                scope.launch {
                                    try {
                                        val verified = resolveCapsule(draft.refs, snapshot)
                                        if (latestItems !== snapshot || verified.size != draft.refs.size) {
                                            problem = t("Media access changed. Choose again.", "Akses media berubah. Pilih ulang.")
                                            return@launch
                                        }
                                        val result = withContext(Dispatchers.IO) { store.add(draft, LocalDate.now()) }
                                        if (result == null) problem = t("Could not save capsule.", "Kapsul tidak bisa disimpan.")
                                        else { capsules = result; panel = CapsulePanel.List; refs = emptyList(); title = ""; message = "" }
                                    } finally { busy = false }
                                }
                            },
                            enabled = !busy && title.isNotBlank() && refs.isNotEmpty() && date.isAfter(today),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(t("Save capsule", "Simpan kapsul")) }
                    }
                    CapsulePanel.Picker -> {
                        val selectedKeys = remember(refs) { refs.mapTo(HashSet()) { it.key } }
                        val sizePx = with(LocalDensity.current) { 96.dp.roundToPx().coerceIn(64, 256) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t("Choose media", "Pilih media"), style = MaterialTheme.typography.titleMedium)
                                Text("${refs.size}/$MAX_CAPSULE_REFS", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { panel = CapsulePanel.Draft }) { Text(t("Done", "Selesai")) }
                        }
                        LazyVerticalGrid(GridCells.Adaptive(minSize = 84.dp),
                            Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            // Reference validity is evaluated only for composed tiles.
                            items(items, key = { it.key }) { item ->
                                val ref = item.capsuleRef()
                                val selected = item.key in selectedKeys
                                val enabled = ref != null && (selected || refs.size < MAX_CAPSULE_REFS)
                                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                    .selectable(selected = selected, enabled = enabled, role = Role.Checkbox) {
                                        if (latestItems !== items || ref == null) return@selectable
                                        refs = if (selected) refs.filterNot { it.key == item.key } else refs + ref
                                    }) {
                                    if (ref != null) MediaThumb(item, Modifier.fillMaxWidth().aspectRatio(1f),
                                        cornerRadius = 10, sizePx = sizePx)
                                    if (selected) Box(
                                        Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) { RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary) }
                                }
                            }
                        }
                    }
                    CapsulePanel.Open -> {
                        val capsule = active
                        if (capsule != null && capsule.isDue(today)) {
                            val result by produceState<CapsuleResolved?>(null, capsule, CapsuleSource(items)) {
                                value = null
                                value = CapsuleResolved(items, resolveCapsule(capsule.refs, items))
                            }
                            val verified = result?.takeIf { it.source === items }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(capsule.title, Modifier.weight(1f).semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = { panel = CapsulePanel.List; active = null }) { Text(t("Back", "Kembali")) }
                            }
                            if (verified == null) CircularProgressIndicator(Modifier.size(28.dp))
                            else LazyColumn(Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (capsule.message.isNotBlank()) item { Text(capsule.message) }
                                if (verified.media.size < capsule.refs.size) item {
                                    val absent = capsule.refs.size - verified.media.size
                                    Text(I18n.count(absent, "item unavailable", "items unavailable", "item tidak tersedia"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                items(verified.media, key = { it.key }) { item ->
                                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) {
                                            if (latestItems === verified.source && capsule.isDue(LocalDate.now())) {
                                                close(); onOpenViewer(verified.media, item)
                                            }
                                        }.padding(4.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        MediaThumb(item, Modifier.size(56.dp), sizePx = 128, cornerRadius = 8)
                                        Text(item.name, Modifier.weight(1f), maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                    null -> Unit
                }
                if (panel != CapsulePanel.Draft) problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (showDate && (LocalConfiguration.current.screenWidthDp < 400 || LocalConfiguration.current.screenHeightDp < 560 ||
        LocalDensity.current.fontScale > 1.2f)) {
        CompactCapsuleDateDialog(date, today, onDismiss = { showDate = false }, onChoose = { selected ->
            date = selected
            showDate = false
        })
    } else if (showDate) {
        val utcDay = today.toEpochDay()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * 86_400_000L,
            yearRange = today.year..maxOf(today.year, 2100),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    Math.floorDiv(utcTimeMillis, 86_400_000L) > utcDay
                override fun isSelectableYear(year: Int): Boolean = year >= today.year
            },
        )
        DatePickerDialog(onDismissRequest = { showDate = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L)) }
                showDate = false
            }, enabled = state.selectedDateMillis != null) { Text(t("Choose", "Pilih")) }
        }, dismissButton = { TextButton(onClick = { showDate = false }) { Text(t("Cancel", "Batal")) } }) {
            DatePicker(state)
        }
    }
    delete?.let { capsule ->
        RayaAlertDialog(onDismissRequest = { if (!busy) delete = null },
            title = { Text(t("Remove capsule?", "Hapus kapsul?")) },
            text = { Text(t("Only the capsule and its message will be removed. Your photos and videos will stay.",
                "Hanya kapsul dan pesannya yang dihapus. Foto dan video tetap ada.")) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true; problem = null
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) { store.remove(capsule.id) }
                            if (result == null) problem = t("Could not remove capsule.", "Kapsul tidak bisa dihapus.")
                            else capsules = result
                            delete = null
                        } finally { busy = false }
                    }
                }) { Text(t("Remove", "Hapus"), color = MaterialTheme.colorScheme.error) }
            }, dismissButton = { TextButton(enabled = !busy, onClick = { delete = null }) { Text(t("Cancel", "Batal")) } })
    }
}

@Composable
private fun CapsuleChoiceRow(
    icon: Int, label: String, value: String, enabled: Boolean, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
        .background(colors.surfaceContainerHigh)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RayaIcon(icon, null, Modifier.size(24.dp), tint = colors.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        RayaIcon(R.drawable.ic_native_chevron_right, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

package com.limaraya.raya.feature.search

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.searchMedia
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.RegisterSelection
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberMediaRequestLauncher
import com.limaraya.raya.ui.components.trashRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class SearchVisibility(
    val archived: Set<String>,
    val hiddenBuckets: Set<Long>,
    val hideHidden: Boolean,
)

private data class SearchResult(
    val visibility: SearchVisibility,
    val items: List<MediaItem>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: RayaViewModel,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val items by vm.items.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val selected by vm.selected.collectAsState()
    var query by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf("")
    }
    var queryRevision by remember { mutableLongStateOf(0L) }
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    fun changeQuery(value: String) {
        if (value == query) return
        query = value
        queryRevision++
        shareItems = null
        vm.clearSelection()
    }
    // Keep the last query visible during debounce, but not across a privacy scope change.
    var snapshot by remember { mutableStateOf<PresentationSnapshot<SearchResult>?>(null) }
    val visibility = SearchVisibility(prefs.archived, prefs.hiddenBuckets, prefs.settings.hideHiddenFromSearch)
    val fuzzy = prefs.settings.fuzzySearch
    val requestQuery = query
    val requestItems = items
    val requestRevision = queryRevision
    val generation = remember(requestItems, requestQuery, requestRevision, visibility, fuzzy) { Any() }
    val latestGeneration by rememberUpdatedState(generation)
    val results = snapshot?.value?.takeIf { it.visibility == visibility }?.items.orEmpty()
    val ready = snapshot?.currentFor(generation) != null && requestQuery.isNotBlank()

    fun currentResults(): List<MediaItem>? {
        // Old selection callbacks can outlive a recomposition. Read the actual query
        // and flows as well, so edits and scope changes invalidate the old action immediately.
        val livePrefs = vm.prefs.value
        if (generation !== latestGeneration || queryRevision != requestRevision ||
            vm.items.value !== requestItems ||
            livePrefs.archived != visibility.archived || livePrefs.hiddenBuckets != visibility.hiddenBuckets ||
            livePrefs.settings.hideHiddenFromSearch != visibility.hideHidden ||
            livePrefs.settings.fuzzySearch != fuzzy
        ) return null
        return snapshot?.currentFor(generation)?.items
    }

    LaunchedEffect(generation) {
        if (requestQuery.isBlank()) {
            snapshot = null
            return@LaunchedEffect
        }
        delay(120)
        val matches = withContext(Dispatchers.Default) {
            val pool = requestItems.filter { item ->
                item.key !in visibility.archived &&
                    (!visibility.hideHidden || item.bucketId !in visibility.hiddenBuckets)
            }
            searchMedia(pool, requestQuery, fuzzy = fuzzy)
        }
        snapshot = PresentationSnapshot(generation, SearchResult(visibility, matches))
    }
    // IME back is handled by the platform. Inside the page, clear marking
    // first; the next Back leaves Search without resetting the home tab.
    fun handleBack() {
        if (selected.isNotEmpty()) vm.clearSelection() else onBack()
    }
    BackHandler(enabled = selected.isNotEmpty()) { handleBack() }
    val selectedInResults = remember(ready, results, selected) {
        if (ready && selected.isNotEmpty()) results.filter { it.key in selected } else emptyList()
    }
    val launchRequest = rememberMediaRequestLauncher { ok ->
        if (ok) {
            vm.clearSelection()
            vm.reload()
        }
    }

    // Seleksi hasil cari bermorph di bar bawah tunggal Home.
    val latestOnSlideshow by rememberUpdatedState(onSlideshow)
    val latestOnCollage by rememberUpdatedState(onCollage)
    val selectionActions = remember(vm, context, launchRequest, generation) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_share, t("Share", "Bagikan"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    shareItems = PresentationSnapshot(generation, it)
                }
            },
            SelectionAction(
                SelectionActionId.Favorit, R.drawable.ic_favorite, t("Favorites", "Favorit"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setFavoritesFor(it, favorite = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Arsip, R.drawable.ic_archive, t("Archive", "Arsip"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setArchivedFor(it, archived = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Hapus, R.drawable.ic_delete, t("Delete", "Hapus"),
                destructive = true,
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    launchRequest(trashRequest(context, it, trash = true))
                }
            },
            SelectionAction(
                SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                t("Select all", "Pilih semua"),
            ) { currentResults()?.let(vm::selectAll) },
            SelectionAction(
                SelectionActionId.Slideshow, R.drawable.ic_slideshow,
                t("Slideshow", "Slideshow"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    latestOnSlideshow(it)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Kolase, R.drawable.ic_dashboard, t("Collage", "Kolase"),
            ) {
                currentResults()?.let(vm::selectedItems)?.filterNot { it.isVideo }
                    ?.takeIf { it.isNotEmpty() }?.let {
                        latestOnCollage(it)
                        vm.clearSelection()
                    }
            },
        )
    }
    val stableOnClose = remember(vm) { { vm.clearSelection() } }
    val currentSelection = remember(vm, generation) {
        { currentResults()?.let(vm::selectedItems).orEmpty() }
    }
    RegisterSelection(
        state = if (selectedInResults.isEmpty()) {
            null
        } else {
            SelectionBarState(
                count = selectedInResults.size,
                onClose = stableOnClose,
                actions = selectionActions,
                currentItems = currentSelection,
            )
        },
        onSelectionChange = onSelectionChange,
    )

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NativeIconAction(
                R.drawable.ic_arrow_back, t("Back", "Kembali"),
                onClick = ::handleBack,
            )
            Text(
                t("Search", "Cari"),
                Modifier.padding(start = 6.dp),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = ::changeQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text(t("Try: video last week, >50mb, screenshot yesterday", "Coba: video minggu lalu, >50mb, screenshot kemarin")) },
            leadingIcon = {
                RayaIcon(R.drawable.ic_search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { changeQuery("") }) {
                        RayaIcon(R.drawable.ic_close, contentDescription = t("Clear", "Bersihkan"))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) vm.addSearchHistory(query.trim())
                },
            ),
        )
        Spacer(Modifier.size(10.dp))

        Box(Modifier.weight(1f)) {
            when {
                query.isBlank() -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                ) {
                    if (prefs.searchHistory.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RayaIcon(
                                R.drawable.ic_history,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                t("Recent searches", "Terakhir dicari"),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            NativeIconAction(
                                R.drawable.ic_delete, t("Clear search history", "Hapus riwayat pencarian"),
                                onClick = vm::clearSearchHistory,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            prefs.searchHistory.forEach { past ->
                                val chipInteraction = remember(past) {
                                    androidx.compose.foundation.interaction
                                        .MutableInteractionSource()
                                }
                                AssistChip(
                                    onClick = { changeQuery(past) },
                                    label = { Text(past) },
                                    interactionSource = chipInteraction,
                                    modifier = Modifier.pressScale(chipInteraction),
                                )
                            }
                        }
                        Spacer(Modifier.size(22.dp))
                    }
                    Text(
                        t("Smart local search", "Pencarian pintar lokal"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "Gabungkan jenis, waktu, dan ukuran: \"video minggu lalu\", " +
                            "\"screenshot kemarin\", \"foto >50mb\", \"2024\". " +
                            t("File and album names are searched fuzzily. All on-device, ", "Nama file dan album dicari fuzzy. Semua di perangkat, ") +
                            t("no cloud AI.", "tanpa AI cloud."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.size(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "video minggu lalu",
                            "screenshot kemarin",
                            ">50mb",
                            "foto bulan ini",
                        ).forEach { example ->
                            val chipInteraction = remember(example) {
                                androidx.compose.foundation.interaction
                                    .MutableInteractionSource()
                            }
                            AssistChip(
                                onClick = { changeQuery(example) },
                                label = { Text(example) },
                                interactionSource = chipInteraction,
                                modifier = Modifier.pressScale(chipInteraction),
                            )
                        }
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        Text(
                            if (ready) t("${results.size} results", "${results.size} hasil")
                            else t("Searching…", "Mencari…"),
                            Modifier.padding(start = 18.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            if (!ready && results.isEmpty()) GalleryLoading(Modifier.fillMaxSize(), t("Searching", "Mencari"))
                            else MediaGrid(
                                items = results,
                                columns = prefs.columns,
                                grouped = false,
                                onColumnsChange = vm::setColumns,
                                favorites = prefs.favorites,
                                settings = prefs.settings,
                                selected = if (ready) selected else emptySet(),
                                selectionMode = selectedInResults.isNotEmpty(),
                                interactionEnabled = ready,
                                interactionScope = generation,
                                onOpen = { item ->
                                    currentResults()?.let {
                                        vm.addSearchHistory(requestQuery)
                                        onOpenViewer(it, item)
                                    }
                                },
                                onToggleSelect = { if (currentResults() != null) vm.toggleSelect(it) },
                                onStartSelection = { if (currentResults() != null) vm.startSelection(it) },
                                onDragSelect = { anchor, current, isStart, forceAdd ->
                                    currentResults()?.let { vm.dragSelect(it, anchor, current, isStart, forceAdd) }
                                },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                returnKey = vm.pendingReturnKey,
                                onReturnConsumed = { vm.pendingReturnKey = null },
                                contentPadding = PaddingValues(
                                    start = 2.dp, end = 2.dp, top = 2.dp,
                                    bottom = if (selectedInResults.isEmpty()) 28.dp else 104.dp,
                                ),
                                emptyContent = {
                                    if (ready) EmptyState(
                                        title = t("No results", "Tidak ada hasil"),
                                        message = t("No media matches ", "Tidak ada media yang cocok ") +
                                            "dengan \"$query\".",
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    shareItems?.currentFor(generation)?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
}

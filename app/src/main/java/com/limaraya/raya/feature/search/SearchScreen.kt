package com.limaraya.raya.feature.search

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalConfiguration
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.style.TextOverflow
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.GalleryBarTitle
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Surface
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
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.SearchMediaSource
import com.limaraya.raya.data.searchMediaSource
import com.limaraya.raya.data.toggleSearchFacet
import com.limaraya.raya.data.toggleSearchMonth
import com.limaraya.raya.data.clearSearchFilters
import com.limaraya.raya.data.hasSearchFilters
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import com.limaraya.raya.data.searchMedia
import com.limaraya.raya.data.SearchFilterChoice
import com.limaraya.raya.data.matchesSearchFilters
import com.limaraya.raya.data.PhotoColor
import com.limaraya.raya.data.SmartInsight
import com.limaraya.raya.data.SmartInsightsCache
import com.limaraya.raya.feature.collections.AutoCollections
import com.limaraya.raya.feature.collections.ProfileDrawerButton
import com.limaraya.raya.ui.components.galleryBottomInset
import com.limaraya.raya.feature.collections.AutoCollectionsState
import com.limaraya.raya.data.parseQuery
import com.limaraya.raya.data.requiresSmartInsights
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.NativeIconAction
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.components.SourcePresentationSnapshot
import com.limaraya.raya.ui.theme.Bloom
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import com.limaraya.raya.ui.components.PillShape
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.ui.components.favoriteSelectionActions
import com.limaraya.raya.ui.components.RegisterSelection
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class SearchVisibility(
    val archived: Set<String>,
    val hiddenBuckets: Set<Long>,
    val hideHidden: Boolean,
) {
    fun includes(item: MediaItem): Boolean = !item.trashed && item.key !in archived &&
        (!hideHidden || item.bucketId !in hiddenBuckets)
}

private data class SearchSource(
    val visibility: SearchVisibility,
    val items: List<MediaItem>,
    val meta: Map<String, ItemMeta>,
)

private data class FacetOptions(
    val sources: List<SearchMediaSource>, val formats: List<String>, val tags: List<String>, val months: List<String>,
    val cameras: List<String> = emptyList(),
)

internal fun photoColorSwatch(color: PhotoColor): Color = when (color) {
    PhotoColor.Red -> Color(0xFFC62828); PhotoColor.Orange -> Color(0xFFEF7D1A)
    PhotoColor.Yellow -> Color(0xFFF2C230); PhotoColor.Green -> Color(0xFF3E9B4F)
    PhotoColor.Teal -> Color(0xFF159A9C); PhotoColor.Blue -> Color(0xFF3565C8)
    PhotoColor.Purple -> Color(0xFF7B4FA6); PhotoColor.Pink -> Color(0xFFE56AA1)
    PhotoColor.Brown -> Color(0xFF7A4A2B); PhotoColor.Gray -> Color(0xFF8A8F98)
    PhotoColor.Black -> Color(0xFF17181C); PhotoColor.White -> Color(0xFFF7F7F7)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    vm: RayaViewModel,
    onBack: () -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onCollage: (List<MediaItem>) -> Unit = {},
    limitedAccess: Boolean = false,
    onManageAccess: () -> Unit = {},
    embedded: Boolean = false,
    onOpenProfileDrawer: () -> Unit = {},
    bottomDockVisible: Boolean = false,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val context = LocalContext.current
    val items by vm.items.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val selected by vm.selected.collectAsState()
    val itemMeta by vm.itemMeta.collectAsState()
    val smartVersion by AutoCollectionsState.smartVersion.collectAsState()
    var query by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf("")
    }
    var showFilters by remember { mutableStateOf(false) }
    var filterDraft by remember { mutableStateOf("") }
    var saveQuery by remember { mutableStateOf<String?>(null) }
    var collectionName by remember { mutableStateOf("") }
    var savedLabel by remember { mutableStateOf(false) }
    val parsedQuery = remember(query) { parseQuery(query) }
    val needsInsights = parsedQuery.valid && parsedQuery.requiresSmartInsights
    val prepareInsights = showFilters || needsInsights
    val insightRevision = remember(items, smartVersion) { Any() }
    val preparedInsights by produceState<PresentationSnapshot<Map<String, SmartInsight>>?>(null, insightRevision, prepareInsights) {
        if (!prepareInsights) {
            if (value?.currentFor(insightRevision) == null) value = null
            return@produceState
        }
        if (value?.currentFor(insightRevision) != null) return@produceState
        // Passing the original library preserves the revision cache's identity.
        // The cache itself filters trash; ordinary searches never touch it.
        value = PresentationSnapshot(insightRevision, SmartInsightsCache.snapshot(context, items))
    }
    val currentInsights = preparedInsights?.currentFor(insightRevision)
    val insights = currentInsights.orEmpty()
    val insightsReady = !needsInsights || currentInsights != null
    val resultInsights = if (needsInsights) insights else emptyMap()
    val templates = listOf(
        t("Recently added", "Baru disimpan") to t("recently added", "baru disimpan"),
        t("Recently changed", "Baru diubah") to t("recently changed", "baru diubah"),
        t("Downloads", "Unduhan") to t("downloads", "unduhan"),
        t("Recent screenshots", "Screenshot terbaru") to t("screenshot last 7 days", "screenshot 7 hari terakhir"),
        t("Screen recordings", "Rekaman layar") to t("screen recordings", "rekaman layar"),
        "RAW" to "RAW",
        t("Large videos", "Video besar") to t("video over 50 MB", "video di atas 50 MB"),
        t("4K videos", "Video 4K") to t("4K video", "video 4K"),
        "GIF" to "gif",
    )
    val templateRevision = remember(items, prefs.archived, prefs.hiddenBuckets, prefs.settings.language) { Any() }
    val preparedTemplates by produceState<PresentationSnapshot<List<Pair<String, String>>>?>(null, templateRevision) {
        // One cancellable traversal, no full visibility copy and no repeated
        // scans for suggestions already found. Keep suggestions private even
        // when explicit searches are configured to show hidden items.
        val visibleTemplates = withContext(Dispatchers.Default) {
            val pending = templates.map { (_, expression) -> parseQuery(expression) }
            val matches = BooleanArray(templates.size)
            var remaining = pending.size
            val worker = coroutineContext
            for ((index, item) in items.withIndex()) {
                if (index % 256 == 0) worker.ensureActive()
                if (item.trashed || item.key in prefs.archived || item.bucketId in prefs.hiddenBuckets) continue
                for (i in pending.indices) if (!matches[i] && matchesSearchFilters(item, pending[i])) {
                    matches[i] = true
                    remaining--
                }
                if (remaining == 0) break
            }
            templates.filterIndexed { index, _ -> matches[index] }
        }
        value = PresentationSnapshot(templateRevision, visibleTemplates)
    }
    val visibleTemplates = preparedTemplates?.currentFor(templateRevision).orEmpty()
    var queryRevision by remember { mutableLongStateOf(0L) }
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    fun changeQuery(value: String) {
        if (value == query) return
        query = value
        savedLabel = false
        queryRevision++
        shareItems = null
        vm.clearSelection()
    }
    // Keep the last query visible during debounce, but not across a privacy scope change.
    var snapshot by remember { mutableStateOf<SourcePresentationSnapshot<SearchSource, List<MediaItem>>?>(null) }
    val visibility = SearchVisibility(prefs.archived, prefs.hiddenBuckets, prefs.settings.hideHiddenFromSearch)
    val fuzzy = prefs.settings.fuzzySearch
    val requestQuery = query
    val requestItems = items
    val requestMeta = itemMeta
    val requestRevision = queryRevision
    val requestSmartVersion = smartVersion
    val queryInsightRevision = if (needsInsights) insightRevision else null
    val generation = remember(requestItems, requestMeta, requestQuery, requestRevision, visibility, fuzzy, queryInsightRevision, insightsReady) { Any() }
    val latestGeneration by rememberUpdatedState(generation)
    val facetRevision = remember(requestItems, requestMeta, visibility, insights) { Any() }
    val preparedFacets by produceState<PresentationSnapshot<FacetOptions>?>(null, facetRevision, showFilters) {
        // The menu is the only consumer. Don't scan 100k rows just to open Search.
        // A completed result stays valid until the source/privacy revision changes.
        if (!showFilters || value?.currentFor(facetRevision) != null) return@produceState
        value = withContext(Dispatchers.Default) {
            val zone = ZoneId.systemDefault()
            val formats = linkedSetOf<String>()
            val tags = linkedSetOf<String>()
            val sources = linkedSetOf<SearchMediaSource>()
            val months = linkedSetOf<String>()
            val cameras = linkedSetOf<String>()
            val formatPattern = Regex("[A-Z0-9]{2,8}")
            val worker = coroutineContext
            val sourceByFolder = HashMap<Pair<String, String>, SearchMediaSource>()
            for ((index, item) in requestItems.withIndex()) {
                if (index % 256 == 0) worker.ensureActive()
                if (!visibility.includes(item)) continue
                // Do not reveal a hidden/archived item's private camera label
                // in the facet menu. Only labels belonging to current scope.
                insights[item.key]?.camera?.takeIf { it.isNotBlank() && '"' !in it && it.none(Char::isISOControl) }
                    ?.let(cameras::add)
                item.formatExt.takeIf { it.matches(formatPattern) }?.let(formats::add)
                requestMeta[item.key]?.tags?.filter { it.none { c -> c == '"' || c.isISOControl() } }?.let(tags::addAll)
                // Screenshot can be filename-derived, so only cache non-screenshot rows by folder.
                sources.add(if (item.isScreenshot) SearchMediaSource.Screenshot else
                    sourceByFolder.getOrPut(item.relativePath to item.bucketName) { searchMediaSource(item) })
                if (item.sortTimeMs > 0 && months.size < 12) {
                    months.add(YearMonth.from(Instant.ofEpochMilli(item.sortTimeMs).atZone(zone)).toString())
                }
            }
            PresentationSnapshot(facetRevision, FacetOptions(sources.sortedBy { it.ordinal }, formats.sorted().take(12),
                tags.distinctBy { it.lowercase() }.sortedWith(String.CASE_INSENSITIVE_ORDER).take(20), months.sortedDescending(),
                cameras.sortedWith(String.CASE_INSENSITIVE_ORDER).take(20)))
        }
    }
    val facets = preparedFacets?.currentFor(facetRevision)
    val activeFilters = remember(query) { hasSearchFilters(query) }
    val source = remember(visibility, requestItems, requestMeta) { SearchSource(visibility, requestItems, requestMeta) }
    val results = snapshot?.visibleFor(source).orEmpty()
    val ready = insightsReady && snapshot?.currentFor(source, generation) != null && requestQuery.isNotBlank()

    fun currentResults(): List<MediaItem>? {
        // Old selection callbacks can outlive a recomposition. Read the actual query
        // and flows as well, so edits and scope changes invalidate the old action immediately.
        val livePrefs = vm.prefs.value
        if (generation !== latestGeneration || queryRevision != requestRevision ||
            vm.items.value !== requestItems || vm.itemMeta.value !== requestMeta ||
            livePrefs.archived != visibility.archived || livePrefs.hiddenBuckets != visibility.hiddenBuckets ||
            livePrefs.settings.hideHiddenFromSearch != visibility.hideHidden ||
            livePrefs.settings.fuzzySearch != fuzzy ||
            (needsInsights && AutoCollectionsState.smartVersion.value != requestSmartVersion)
        ) return null
        return if (insightsReady) snapshot?.currentFor(source, generation) else null
    }

    LaunchedEffect(generation) {
        if (requestQuery.isBlank()) {
            snapshot = null
            return@LaunchedEffect
        }
        // Don't publish an empty "final" result while the required metadata
        // snapshot is still loading. Keep any old result non-actionable.
        if (!insightsReady) return@LaunchedEffect
        delay(120)
        val matches = withContext(Dispatchers.Default) {
            val worker = coroutineContext
            searchMedia(requestItems, requestQuery, fuzzy = fuzzy,
                checkCancelled = { worker.ensureActive() }, meta = requestMeta,
                insights = resultInsights, include = visibility::includes)
        }
        snapshot = SourcePresentationSnapshot(source, generation, matches)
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
    val deleteItems = rememberGalleryDeletion("gallery-delete-search", prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })

    // Seleksi hasil cari bermorph di bar bawah tunggal Home.
    val latestOnSlideshow by rememberUpdatedState(onSlideshow)
    val latestOnCollage by rememberUpdatedState(onCollage)
    val favoriteMembership = remember(selectedInResults, prefs.favorites) {
        selectionMembership(selectedInResults.mapTo(HashSet(), MediaItem::key), prefs.favorites)
    }
    val selectionActions = remember(vm, context, deleteItems, generation, selectedInResults, favoriteMembership) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular, t("Share", "Bagikan"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    shareItems = PresentationSnapshot(generation, it)
                }
            },
        ) + favoriteSelectionActions(favoriteMembership) { favorite ->
            val current = currentResults()?.let(vm::selectedItems).orEmpty()
            if (current.isNotEmpty() && current.mapTo(HashSet(), MediaItem::key) ==
                selectedInResults.mapTo(HashSet(), MediaItem::key)) {
                vm.setFavoritesFor(current, favorite)
                vm.clearSelection()
            }
        } + listOf(
            SelectionAction(
                SelectionActionId.Arsip, R.drawable.ic_archive, t("Archive", "Arsipkan"),
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setArchivedFor(it, archived = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular, t("Delete", "Hapus"),
                destructive = true,
            ) {
                currentResults()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    deleteItems(it)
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
        ).filter { it.id != SelectionActionId.Kolase || selectedInResults.any { item -> !item.isVideo } }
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

    LaunchedEffect(needsInsights) { if (needsInsights) AutoCollections.enqueueThrottled(context) }
    val keyboard = LocalSoftwareKeyboardController.current
    if (showFilters) SearchFilterPanel(
        draft = filterDraft,
        onDraftChange = { filterDraft = it },
        facets = facets,
        onDismiss = { showFilters = false },
        onApply = {
            showFilters = false
            changeQuery(filterDraft)
        },
    )
    Column(Modifier.fillMaxSize().imePadding()) {
        CenteredGalleryBar(
            highContrast = prefs.settings.highContrast,
            start = {
                if (embedded) ProfileDrawerButton(onOpenProfileDrawer)
                else NativeIconAction(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali"), onClick = ::handleBack)
            },
            end = {
                NativeIconAction(
                    R.drawable.ic_raya_sliders_horizontal_regular,
                    if (activeFilters) t("Filters active", "Filter aktif") else t("Filters", "Filter"),
                    onClick = {
                        keyboard?.hide()
                        filterDraft = query
                        showFilters = true
                    },
                    tonal = activeFilters,
                )
            },
        ) {
            GalleryBarTitle(t("Search", "Cari"))
        }
        // Apple Photos search field: filled pill, no outline, placeholder
        // carries the scope. Filter panel keeps its outlined fields.
        TextField(
            value = query,
            onValueChange = ::changeQuery,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text(t("Search photos, albums, or tags", "Cari foto, album, atau tag"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                RayaIcon(R.drawable.ic_search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { changeQuery("") }) {
                        RayaIcon(R.drawable.ic_raya_x_regular, contentDescription = t("Clear", "Bersihkan"))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (query.isNotBlank()) {
                        vm.addSearchHistory(query.trim())
                        keyboard?.hide()
                    }
                },
            ),
        )
        Spacer(Modifier.size(10.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val parsedColors = parsedQuery.colors
            PhotoColor.entries.forEach { color ->
                RayaChoiceChip(
                    label = color.label,
                    selected = color in parsedColors,
                    onClick = { changeQuery(toggleSearchFacet(query, "color", color.token)); keyboard?.hide() },
                    leading = {
                        Box(
                            Modifier.size(16.dp)
                                .background(photoColorSwatch(color), PillShape)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, PillShape),
                        )
                    },
                )
            }
        }
        Spacer(Modifier.size(6.dp))

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            when {
                query.isBlank() -> Column(
                    Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 18.dp, end = 18.dp, top = 8.dp,
                            bottom = if (embedded) galleryBottomInset(
                                bottomDockVisible, prefs.settings.largeTouchTargets,
                                prefs.settings.bottomBarLabels,
                            ) else 8.dp,
                        ),
                ) {
                    if (visibleTemplates.isNotEmpty()) {
                        Text(
                            t("Quick searches", "Pencarian cepat"), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.size(7.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleTemplates.forEach { (label, expression) ->
                                key(expression) {
                                    AssistChip(
                                        onClick = { changeQuery(expression); keyboard?.hide() },
                                        label = { Text(label) },
                                        shape = RoundedCornerShape(50),
                                        border = null,
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    if (prefs.searchHistory.isNotEmpty()) {
                        if (visibleTemplates.isNotEmpty()) Spacer(Modifier.size(18.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                t("Recent searches", "Terakhir dicari"),
                                Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            NativeIconAction(
                                R.drawable.ic_raya_trash_regular, t("Clear search history", "Hapus riwayat pencarian"),
                                onClick = vm::clearSearchHistory,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                prefs.searchHistory.forEachIndexed { index, past ->
                                    key(past) {
                                        if (index > 0) HorizontalDivider(
                                            Modifier.padding(start = 46.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f),
                                        )
                                        Row(
                                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                .clickable(role = Role.Button, onClick = { changeQuery(past); keyboard?.hide() })
                                                .padding(horizontal = 16.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RayaIcon(R.drawable.ic_history, null, Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(past, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2,
                                                overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    } else if (visibleTemplates.isEmpty()) {
                        Text(t("Find a moment", "Temukan momen"),
                            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(6.dp))
                        Text(t("Try a file name, album, media type, or date.", "Coba nama file, album, jenis media, atau tanggal."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (limitedAccess) {
                        Spacer(Modifier.size(Bloom.step))
                        Text(t("Raya can only search the media you allow.", "Raya hanya bisa mencari media yang kamu izinkan."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = onManageAccess) { Text(t("Manage access", "Kelola akses")) }
                    }
                }
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (ready) t("${results.size} results", "${results.size} hasil") else t("Searching…", "Mencari…"),
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (ready && results.isNotEmpty() && selectedInResults.isEmpty()) {
                                TextButton(enabled = !savedLabel, onClick = {
                                    if (currentResults() != null) { saveQuery = requestQuery.trim(); collectionName = requestQuery.trim().take(50) }
                                }) { Text(if (savedLabel) t("Saved", "Tersimpan") else t("Save as smart album", "Simpan jadi album pintar")) }
                            }
                        }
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
                                    bottom = if (embedded) galleryBottomInset(
                                        bottomDockVisible, prefs.settings.largeTouchTargets,
                                        prefs.settings.bottomBarLabels || selectedInResults.isNotEmpty(),
                                    ) else if (selectedInResults.isEmpty()) 28.dp else 104.dp,
                                ),
                                emptyContent = {
                                    if (ready) Column(
                                        Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        EmptyState(
                                            title = t("Nothing matched", "Belum ketemu"),
                                            message = t("Try a shorter name or remove a filter.", "Coba nama yang lebih pendek atau lepas satu filter."),
                                        )
                                        TextButton(onClick = { changeQuery("") }) { Text(t("Clear search", "Bersihkan pencarian")) }
                                        if (limitedAccess) TextButton(onClick = onManageAccess) {
                                            Text(t("Manage photo access", "Kelola akses foto"))
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    saveQuery?.let { rule ->
        RayaAlertDialog(
            onDismissRequest = { saveQuery = null },
            title = { Text(t("Save as an automatic collection", "Simpan sebagai koleksi otomatis")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                    OutlinedTextField(
                        value = collectionName, onValueChange = { collectionName = it.take(60) },
                        label = { Text(t("Collection name", "Nama koleksi")) }, singleLine = true,
                    )
                    Text(t("Matches update automatically. Hidden albums and Archive stay excluded.",
                        "Hasil diperbarui otomatis. Album tersembunyi dan Arsip tetap dikecualikan."),
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(enabled = collectionName.isNotBlank(), onClick = {
                    if (rule == requestQuery.trim() && currentResults() != null) {
                        vm.saveSmartAlbum(SmartAlbum(java.util.UUID.randomUUID().toString(), collectionName.trim(), if (!fuzzy && !parseQuery(rule).exactMatch) "$rule match:exact" else rule))
                        savedLabel = true
                    }
                    saveQuery = null
                }) { Text(t("Save", "Simpan")) }
            },
            dismissButton = { TextButton(onClick = { saveQuery = null }) { Text(t("Cancel", "Batal")) } },
        )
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

/** Facets are edited as a single draft, then applied once. The main query and
 * result selection are not mutated if the user dismisses the panel. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchFilterPanel(
    draft: String,
    onDraftChange: (String) -> Unit,
    facets: FacetOptions?,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    val parsed = remember(draft) { parseQuery(draft) }
    val active = remember(draft) { hasSearchFilters(draft) }
    val sheetHeight = (LocalConfiguration.current.screenHeightDp - 76).coerceAtLeast(120).dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = sheetHeight)
                .padding(horizontal = Bloom.gutter),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Filters", "Filter"), Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
                NativeIconAction(R.drawable.ic_raya_x_regular, t("Close filters", "Tutup filter"), onClick = onDismiss)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SearchFilterGroup(t("Media type", "Jenis media")) {
                    listOf(
                        Triple(SearchFilterChoice.Photos, t("Photos", "Foto"), t("photo", "foto")),
                        Triple(SearchFilterChoice.Videos, t("Videos", "Video"), "video"),
                        Triple(SearchFilterChoice.Screenshots, t("Screenshots", "Tangkapan layar"), "screenshot"),
                        Triple(SearchFilterChoice.ScreenRecordings, t("Screen recordings", "Rekaman layar"), t("screen recordings", "rekaman layar")),
                        Triple(SearchFilterChoice.Raw, "RAW", "RAW"),
                    ).forEach { (filter, label, term) ->
                        SearchFacetChip(label, filter.activeIn(draft)) { onDraftChange(filter.toggle(draft, term)) }
                    }
                }
                SearchFilterGroup(t("Date", "Tanggal")) {
                    SearchFacetChip(t("Last 7 days", "7 hari terakhir"), SearchFilterChoice.Recent.activeIn(draft)) {
                        onDraftChange(SearchFilterChoice.Recent.toggle(draft, t("last 7 days", "7 hari terakhir")))
                    }
                    facets?.months.orEmpty().forEach { month ->
                        val display = runCatching {
                            YearMonth.parse(month).format(java.time.format.DateTimeFormatter.ofPattern(
                                "MMMM yyyy", com.limaraya.raya.data.I18n.locale))
                        }.getOrDefault(month)
                        val range = remember(month) { parseQuery("date:$month") }
                        val chosen = parsed.fromMs == range.fromMs && parsed.toMs == range.toMs
                        SearchFacetChip(display, chosen) { onDraftChange(toggleSearchMonth(draft, month)) }
                    }
                }
                SearchFilterGroup(t("Size & quality", "Ukuran & kualitas")) {
                    SearchFacetChip(t("At least 50 MB", "Minimal 50 MB"), SearchFilterChoice.Large.activeIn(draft)) {
                        onDraftChange(SearchFilterChoice.Large.toggle(draft, t("over 50 MB", "di atas 50 MB")))
                    }
                    SearchFacetChip(t("4K video", "Video 4K"), SearchFilterChoice.FourK.activeIn(draft)) {
                        onDraftChange(SearchFilterChoice.FourK.toggle(draft, "4K"))
                    }
                }
                if (facets == null) {
                    Text(t("Loading library filters…", "Memuat filter galeri…"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    SearchFilterGroup(t("Dominant color", "Warna dominan")) {
                        PhotoColor.entries.forEach { color ->
                            SearchFacetChip(color.label, color in parsed.colors) {
                                onDraftChange(toggleSearchFacet(draft, "color", color.token))
                            }
                        }
                    }
                    if (facets.cameras.isNotEmpty()) SearchFilterGroup(t("Camera", "Kamera")) {
                        facets.cameras.forEach { camera ->
                            SearchFacetChip(camera, parsed.camera.equals(camera, true)) {
                                onDraftChange(toggleSearchFacet(draft, "camera", camera))
                            }
                        }
                    }
                    SearchFilterGroup(t("Photo details", "Detail foto")) {
                        SearchFacetChip(t("Has location", "Ada lokasi"), parsed.hasLocation == true) {
                            onDraftChange(toggleSearchFacet(draft, "location", "yes"))
                        }
                        SearchFacetChip(t("No location", "Tanpa lokasi"), parsed.hasLocation == false) {
                            onDraftChange(toggleSearchFacet(draft, "location", "no"))
                        }
                        SearchFacetChip(t("Night", "Malam"), parsed.night == true) {
                            onDraftChange(toggleSearchFacet(draft, "time", "night"))
                        }
                        SearchFacetChip(t("Portrait", "Potret"), parsed.orientation == "portrait") {
                            onDraftChange(toggleSearchFacet(draft, "orientation", "portrait"))
                        }
                        SearchFacetChip(t("Landscape", "Mendatar"), parsed.orientation == "landscape") {
                            onDraftChange(toggleSearchFacet(draft, "orientation", "landscape"))
                        }
                        SearchFacetChip(t("Panorama", "Panorama"), parsed.ratio == "pano") {
                            onDraftChange(toggleSearchFacet(draft, "ratio", "pano"))
                        }
                        SearchFacetChip(t("HDR", "HDR"), parsed.hdr == true) {
                            onDraftChange(toggleSearchFacet(draft, "hdr", "yes"))
                        }
                        SearchFacetChip(t("Possibly blurry", "Mungkin buram"), parsed.blurry) {
                            onDraftChange(toggleSearchFacet(draft, "quality", "blurry"))
                        }
                        SearchFacetChip(t("Long videos", "Video panjang"), parsed.longVideo) {
                            onDraftChange(toggleSearchFacet(draft, "duration", "long"))
                        }
                    }
                    if (facets.sources.isNotEmpty()) SearchFilterGroup(t("Folder source", "Asal folder")) {
                        facets.sources.forEach { origin ->
                            val title = when (origin) {
                                SearchMediaSource.Camera -> t("Camera folder", "Folder kamera")
                                SearchMediaSource.Screenshot -> t("Screenshots", "Tangkapan layar")
                                SearchMediaSource.Download -> t("Downloads", "Unduhan")
                                SearchMediaSource.Received -> t("Received", "Diterima")
                                SearchMediaSource.Other -> t("Other folders", "Folder lain")
                            }
                            SearchFacetChip(title, parsed.source == origin) { onDraftChange(toggleSearchFacet(draft, "source", origin.token)) }
                        }
                    }
                    if (facets.formats.isNotEmpty()) SearchFilterGroup(t("File format", "Format file")) {
                        facets.formats.forEach { format ->
                            SearchFacetChip(format, format.lowercase() in parsed.extensions) {
                                onDraftChange(toggleSearchFacet(draft, "format", format.lowercase()))
                            }
                        }
                    }
                    if (facets.tags.isNotEmpty()) SearchFilterGroup(t("Your tags", "Tag kamu")) {
                        facets.tags.forEach { tag ->
                            SearchFacetChip(tag, tag.lowercase() in parsed.requiredTags) {
                                onDraftChange(toggleSearchFacet(draft, "tag", tag))
                            }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(vertical = Bloom.fine),
                horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onDraftChange(clearSearchFilters(draft)) }, enabled = active,
                    modifier = Modifier.weight(1f)) {
                    Text(t("Reset filters", "Reset filter"))
                }
                Button(onClick = onApply, modifier = Modifier.weight(1f)) {
                    Text(t("Apply", "Terapkan"))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchFilterGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Bloom.fine),
            verticalArrangement = Arrangement.spacedBy(0.dp)) { content() }
    }
}

@Composable
private fun SearchFacetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    RayaChoiceChip(label = label, selected = selected, onClick = onClick)
}

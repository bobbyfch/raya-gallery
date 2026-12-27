package com.limaraya.raya.feature.timeline

import androidx.compose.ui.text.style.TextOverflow
import com.limaraya.raya.ui.components.PillShape
import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.rippleClip
import com.limaraya.raya.feature.collections.ProfileDrawerButton
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.galleryChrome
import com.limaraya.raya.data.I18n
import java.text.NumberFormat
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
import com.limaraya.raya.ui.components.GalleryScrollLayout
import com.limaraya.raya.ui.components.rememberHeaderScrollState
import com.limaraya.raya.data.t

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.components.galleryBottomInset
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.TimelineScope
import com.limaraya.raya.data.ManualPhotoStackState
import com.limaraya.raya.data.ManualPhotoStackStore
import com.limaraya.raya.data.ProjectedPhotoStack
import com.limaraya.raya.data.StackPhotoSelection
import com.limaraya.raya.data.manualStackIdentity
import com.limaraya.raya.data.createManualPhotoStack
import com.limaraya.raya.data.changeManualPhotoStackCover
import com.limaraya.raya.data.unstackPhotos
import com.limaraya.raya.data.projectPhotoStacks
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.limaraya.raya.data.BurstFrame
import com.limaraya.raya.data.findBurstStacks
import com.limaraya.raya.data.findSimilarPhotoStacks
import com.limaraya.raya.data.similarStackCandidates
import com.limaraya.raya.data.cachedStackSignature
import com.limaraya.raya.data.PhotoSignature
import com.limaraya.raya.data.STACK_SCAN_LIMIT
import com.limaraya.raya.data.MediaFilter
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.galleryDateGrouping
import com.limaraya.raya.data.DateHeaderStyle
import com.limaraya.raya.data.GridLayoutMode
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.FlowerMotif
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.pressScale
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.ui.components.favoriteSelectionActions
import com.limaraya.raya.ui.components.RegisterSelection
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import java.time.ZoneId
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import com.limaraya.raya.data.GalleryPerformanceMode
import com.limaraya.raya.ui.components.rememberGalleryPowerSave
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private data class TimelineStackPlan(
    val epoch: Any,
    val frames: List<BurstFrame>,
    val bursts: List<IntRange>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    vm: RayaViewModel,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onSlideshow: (List<MediaItem>) -> Unit = {},
    onPresent: ((List<MediaItem>) -> Unit)? = null,
    onCollage: (List<MediaItem>) -> Unit = {},
    onJumpToKey: (String) -> Unit = {},
    onOpenMemories: (() -> Unit)? = null,
    onOpenProfileDrawer: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    bottomDockVisible: Boolean = true,
    statusUnderlay: Boolean = false,
) {
    val snapshot by vm.timelineSnapshot.collectAsStateWithLifecycle()
    val sourceItems by vm.items.collectAsStateWithLifecycle()
    val libraryComplete by vm.libraryComplete.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val scope = TimelineScope.from(prefs, filter)
    val prepared = snapshot
    val sourceReady = prepared != null && prepared.source === sourceItems && prepared.scope == scope
    val items = prepared?.takeIf {
        it.source === sourceItems && it.scope.sameVisibility(scope)
    }?.items.orEmpty()
    val countLocale = I18n.locale
    val momentCount = remember(items.size, sourceReady, libraryComplete, countLocale) {
        if (!sourceReady || !libraryComplete || items.isEmpty()) null else {
            val count = NumberFormat.getIntegerInstance(countLocale).format(items.size)
            t(if (items.size == 1) "$count moment" else "$count moments", "$count momen")
        }
    }
    val selected by vm.selected.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val loadError by vm.loadError.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var jumpDate by remember(prepared, scope) { mutableStateOf(false) }
    var openStack by remember { mutableStateOf<PresentationSnapshot<String>?>(null) }
    var timelineScrolling by remember { mutableStateOf(false) }
    val dateSorted = prefs.sortMode == SortMode.TanggalBaru || prefs.sortMode == SortMode.TanggalLama
    val effectiveGroup = galleryDateGrouping(dateSorted, prefs.timelineGrouping, prefs.settings.dateHeader,
        prefs.columns, prefs.settings.groupByMonthPinchOut)
    androidx.compose.runtime.LaunchedEffect(filter) {
        if (filter == MediaFilter.Favorit) vm.setFilter(MediaFilter.Semua)
    }
    val stackingAvailable = dateSorted && filter in listOf(MediaFilter.Semua, MediaFilter.Foto)
    val burstEnabled = prefs.settings.stackBursts && stackingAvailable
    val similarEnabled = prefs.settings.stackSimilarPhotos && stackingAvailable
    val context = LocalContext.current.applicationContext
    val manualStore = remember(context) { ManualPhotoStackStore(context) }
    val manualScope = rememberCoroutineScope()
    var manualState by remember(manualStore) { mutableStateOf<ManualPhotoStackState?>(null) }
    var writingStack by remember(manualStore) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(manualStore) { manualState = manualStore.read() }
    val coverPrefs = remember(context, burstEnabled, similarEnabled) {
        if (burstEnabled || similarEnabled) context.getSharedPreferences("raya_stack_covers", 0) else null
    }
    var coverOverrides by remember(coverPrefs) {
        mutableStateOf(coverPrefs?.all.orEmpty().mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())
    }
    fun setCover(stack: List<MediaItem>, frame: MediaItem) {
        val id = stack.minOf { it.key }
        if (stack.none { it.key == frame.key }) return
        val next = (coverOverrides.filterKeys { it != id }.toList().takeLast(127) + (id to frame.key)).toMap()
        val editor = coverPrefs?.edit()?.clear() ?: return
        next.forEach { (k, v) -> editor.putString(k, v) }
        editor.apply()
        coverOverrides = next
    }

    val zone = ZoneId.systemDefault()
    // Even in ungrouped mode, new manual stacks stay within one day so
    // switching date headers does not unexpectedly hide another day's photo.
    fun manualBucket(item: MediaItem): Long =
        (if (effectiveGroup == TimelineGrouping.None) TimelineGrouping.Day else effectiveGroup)
            .bucket(item.sortTimeMs, zone)
    fun manualSelection(chosen: List<MediaItem>): List<StackPhotoSelection>? =
        chosen.mapNotNull { item -> item.manualStackIdentity()?.let { StackPhotoSelection(it, manualBucket(item)) } }
            .takeIf { it.size == chosen.size }
    fun writeStack(expected: ManualPhotoStackState, next: ManualPhotoStackState?, onSaved: () -> Unit = {}) {
        if (writingStack) return
        if (next == null) {
            android.widget.Toast.makeText(context, t("Can't change this stack", "Tumpukan ini tidak bisa diubah"),
                android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        writingStack = true
        manualScope.launch {
            try {
                if (manualStore.replace(expected, next)) {
                    manualState = next
                    onSaved()
                } else {
                    manualState = manualStore.read()
                    android.widget.Toast.makeText(context, t("Stack couldn't be saved", "Tumpukan tidak tersimpan"),
                        android.widget.Toast.LENGTH_SHORT).show()
                }
            } finally { writingStack = false }
        }
    }
    val stackEpoch = remember(items, burstEnabled, similarEnabled, effectiveGroup, zone) { Any() }
    var manuallyExpanded by remember(stackEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    androidx.compose.runtime.LaunchedEffect(stackEpoch) {
        openStack = null
        if (!similarEnabled) timelineScrolling = false
    }
    val stackPlan by produceState<TimelineStackPlan?>(null, stackEpoch) {
        value = if (burstEnabled || similarEnabled) withContext(Dispatchers.Default) {
            val frames = items.mapIndexed { index, item ->
                if (index % 256 == 0) coroutineContext.ensureActive()
                BurstFrame(
                    name = item.name,
                    folder = if (item.relativePath.isNotBlank()) {
                        "${item.volumeName}:${item.bucketId}:${item.relativePath}"
                    } else if (item.bucketId != 0L) {
                        "${item.volumeName}:${item.bucketId}"
                    } else "",
                    sortTimeMs = item.sortTimeMs,
                    capturedMs = item.dateTakenMs,
                    dateBucket = if (effectiveGroup == TimelineGrouping.None) 0L
                        else effectiveGroup.bucket(item.sortTimeMs, zone),
                    width = item.width,
                    height = item.height,
                    isPhoto = !item.isVideo && !item.isScreenshot && !item.isAnimated && !item.trashed,
                )
            }
            TimelineStackPlan(stackEpoch, frames, if (burstEnabled) findBurstStacks(frames) else emptyList())
        } else TimelineStackPlan(stackEpoch, emptyList(), emptyList())
    }
    val plan = stackPlan?.takeIf { it.epoch === stackEpoch }
    // The optional thumbnail scan is deliberately separate from the normal browse path.
    // One small thumbnail at a time; no full-library decode or new dependency.
    val powerSave = rememberGalleryPowerSave() ||
        prefs.settings.galleryPerformance == GalleryPerformanceMode.BatterySaver
    val latestPowerSave by androidx.compose.runtime.rememberUpdatedState(powerSave)
    val activeRoute by androidx.compose.runtime.rememberUpdatedState(com.limaraya.raya.ui.components.LocalRouteActive.current)
    val visualSnapshot by produceState<Pair<Any, List<IntRange>>?>(null, stackEpoch, plan, sourceReady) {
        value = null
        if (!similarEnabled || !sourceReady || plan == null) return@produceState
        val candidates = withContext(Dispatchers.Default) {
            similarStackCandidates(plan.frames, plan.bursts).toList()
        }
        // Retain only completed signatures across scroll/power interruptions.
        // A new source revision cancels this whole effect and starts fresh.
        val signatures = mutableMapOf<Int, PhotoSignature>()
        var cursor = 0
        var finished = false
        snapshotFlow {
            activeRoute && !latestPowerSave && !timelineScrolling && selected.isEmpty() &&
                openStack == null && !sortMenu && shareItems == null
        }.collectLatest { allowed ->
            if (!allowed || finished) return@collectLatest
            // Let the first visible thumbnails and badges settle before optional
            // similarity analysis. Yield periodically; scroll cancels this pass.
            delay(1200)
            while (cursor < candidates.size) {
                coroutineContext.ensureActive()
                val index = candidates[cursor]
                val item = items[index]
                if (item.rawFormat == null && !item.needsExternalDecoder) {
                    cachedStackSignature(context.contentResolver, item)?.let { signatures[index] = it }
                }
                cursor++
                if (cursor % 8 == 0) delay(80)
            }
            val found = withContext(Dispatchers.Default) {
                findSimilarPhotoStacks(plan.frames, signatures)
            }
            value = stackEpoch to found
            finished = true
        }
    }
    var appliedVisual by remember(stackEpoch) { mutableStateOf<List<IntRange>>(emptyList()) }
    androidx.compose.runtime.LaunchedEffect(visualSnapshot, stackEpoch, timelineScrolling, selected.isEmpty(), openStack, sortMenu, shareItems) {
        // Defer any projection change until scrolling, dialog and selection have ended.
        if (!timelineScrolling && selected.isEmpty() && openStack == null && !sortMenu && shareItems == null) {
            visualSnapshot?.takeIf { it.first === stackEpoch }?.let { appliedVisual = it.second }
        }
    }
    val scanningSimilar = similarEnabled && sourceReady && visualSnapshot?.first !== stackEpoch
    val similarPaused = scanningSimilar && powerSave
    val autoRanges = remember(plan, appliedVisual) { plan?.bursts.orEmpty() + appliedVisual }
    val projectionNeeded = stackingAvailable && (autoRanges.isNotEmpty() || manualState?.stacks?.isNotEmpty() == true)
    val groupEpoch = remember(items, autoRanges, manualState, effectiveGroup, zone, projectionNeeded) { Any() }
    val projectedState by produceState<Pair<Any, List<ProjectedPhotoStack<MediaItem>>>?>(null, groupEpoch) {
        value = groupEpoch to if (!projectionNeeded) emptyList() else withContext(Dispatchers.Default) {
            projectPhotoStacks(items, manualState ?: ManualPhotoStackState(), autoRanges,
                MediaItem::key, MediaItem::manualStackIdentity, ::manualBucket)
        }
    }
    val projected = projectedState?.takeIf { it.first === groupEpoch }?.second.orEmpty()
    val stacks = remember(projected) { projected.map { it.members } }
    fun projectionCover(stack: ProjectedPhotoStack<MediaItem>): String {
        val preferred = stack.coverKey ?: coverOverrides[stack.members.minOf { it.key }]
        return stack.members.firstOrNull { it.key == preferred }?.key ?: stack.members.first().key
    }
    val stackLookup = remember(projected, coverOverrides) {
        projected.associate { projectionCover(it) to it.members }
    }
    val manualIdsByCover = remember(projected, coverOverrides) {
        projected.associate { projectionCover(it) to it.manualId }
    }
    val coverForHidden = remember(stackLookup) {
        buildMap {
            stackLookup.forEach { (cover, stack) ->
                stack.forEach { frame -> if (frame.key != cover) put(frame.key, cover) }
            }
        }
    }
    // Never hide a photo already marked before stacking (e.g. when a
    // MediaStore refresh adds another shot at the start of a sequence).
    val exposed = remember(selected, coverForHidden, manuallyExpanded) {
        manuallyExpanded + selected.mapNotNull(coverForHidden::get)
    }
    val collapsedStacks = remember(stackLookup, exposed) { stackLookup.filterKeys { it !in exposed } }
    val collapsedCounts = remember(collapsedStacks) { collapsedStacks.mapValues { it.value.size } }
    val visibleItems = remember(items, coverForHidden, exposed) {
        if (coverForHidden.isEmpty()) items else items.filter { item ->
            val cover = coverForHidden[item.key]
            cover == null || cover in exposed
        }
    }
    val interactionsReady = sourceReady && libraryComplete && (!burstEnabled || plan != null) &&
        (!projectionNeeded || projectedState?.first === groupEpoch)
    val presentation = remember(prepared, scope, stackEpoch, stacks, coverOverrides, exposed) { Any() }
    androidx.compose.runtime.LaunchedEffect(presentation) {
        if (openStack?.currentFor(presentation) == null) openStack = null
        if (shareItems?.currentFor(presentation) == null) shareItems = null
    }
    val returnKey = vm.pendingReturnKey?.takeIf { interactionsReady }
        ?.let { key -> coverForHidden[key]?.takeUnless { it in exposed } ?: key }

    val deleteItems = rememberGalleryDeletion("gallery-delete-timeline", prefs.settings, { complete ->
        if (complete) vm.clearSelection()
        vm.reload()
    })

    // Seleksi didaftarkan ke bar bawah tunggal di Home: bar yang sama
    // bermorph jadi selection bar, tidak ada bar kedua menumpuk.
    // Handler stabil, membaca daftar terbaru lewat rememberUpdatedState.
    val latestItems by androidx.compose.runtime.rememberUpdatedState(visibleItems)
    val latestPresentation by androidx.compose.runtime.rememberUpdatedState(
        presentation.takeIf { interactionsReady },
    )
    fun currentItems(): List<MediaItem>? =
        latestItems.takeIf {
            presentation === latestPresentation &&
                prepared?.source === vm.items.value &&
                scope == TimelineScope.from(vm.prefs.value, vm.filter.value)
        }
    val selectedMedia = remember(visibleItems, selected, interactionsReady) {
        if (!interactionsReady || selected.isEmpty()) emptyList() else visibleItems.filter { it.key in selected }
    }
    val selectedCount = selectedMedia.size
    val latestOnSlideshow by androidx.compose.runtime
        .rememberUpdatedState(onSlideshow)
    val latestOnPresent by androidx.compose.runtime.rememberUpdatedState(onPresent)
    val latestOnCollage by androidx.compose.runtime
        .rememberUpdatedState(onCollage)
    val favoriteMembership = remember(selectedMedia, prefs.favorites) {
        selectionMembership(selectedMedia.mapTo(HashSet(), MediaItem::key), prefs.favorites)
    }
    val canCreateStack = remember(manualState, stackingAvailable, selectedMedia, effectiveGroup, zone) {
        stackingAvailable && manualState?.let { state ->
            manualSelection(selectedMedia)?.let { createManualPhotoStack(state, "candidate", it) } != null
        } == true
    }
    val selectionActions = remember(vm, deleteItems, presentation, selectedMedia, favoriteMembership,
        manualState, canCreateStack, writingStack) {
        listOf(
            SelectionAction(
                SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular, t("Share", "Bagikan"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    shareItems = PresentationSnapshot(presentation, it)
                }
            },
        ) + favoriteSelectionActions(favoriteMembership) { favorite ->
            val current = currentItems()?.let(vm::selectedItems).orEmpty()
            if (current.isNotEmpty() && current.mapTo(HashSet(), MediaItem::key) ==
                selectedMedia.mapTo(HashSet(), MediaItem::key)) {
                vm.setFavoritesFor(current, favorite)
                vm.clearSelection()
            }
        } + listOf(
            SelectionAction(
                SelectionActionId.Arsip, R.drawable.ic_archive, t("Archive", "Arsipkan"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    vm.setArchivedFor(it, archived = true)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Hapus, R.drawable.ic_raya_trash_regular, t("Delete", "Hapus"),
                destructive = true,
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    deleteItems(it)
                }
            },
            SelectionAction(
                SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                if (collapsedCounts.isNotEmpty()) t("Select visible", "Pilih yang tampil") else t("Select all", "Pilih semua"),
            ) { currentItems()?.let(vm::selectAll) },
            SelectionAction(
                SelectionActionId.Slideshow, R.drawable.ic_slideshow,
                t("Slideshow", "Slideshow"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    latestOnSlideshow(it)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Tunjukkan, R.drawable.ic_slideshow, t("Show selected", "Tunjukkan pilihan"),
            ) {
                currentItems()?.let(vm::selectedItems)?.takeIf { it.isNotEmpty() }?.let {
                    latestOnPresent?.invoke(it)
                    vm.clearSelection()
                }
            },
            SelectionAction(
                SelectionActionId.Kolase, R.drawable.ic_dashboard, t("Collage", "Kolase"),
            ) {
                currentItems()?.let(vm::selectedItems)?.filterNot { it.isVideo }
                    ?.takeIf { it.isNotEmpty() }?.let {
                        latestOnCollage(it)
                        vm.clearSelection()
                    }
            },
        ).filter {
            (it.id != SelectionActionId.Kolase || selectedMedia.any { item -> !item.isVideo }) &&
                (it.id != SelectionActionId.Tunjukkan || onPresent != null)
        } + if (canCreateStack && !writingStack) listOf(
            SelectionAction(SelectionActionId.Tumpuk, R.drawable.ic_raya_stack_light, t("Stack selected", "Tumpuk pilihan")) {
                val current = currentItems()?.let(vm::selectedItems).orEmpty()
                val expectedKeys = selectedMedia.mapTo(hashSetOf(), MediaItem::key)
                if (current.mapTo(hashSetOf(), MediaItem::key) == expectedKeys) {
                    val state = manualState
                    val picks = manualSelection(current)
                    if (state != null && picks != null) {
                        writeStack(state, createManualPhotoStack(state, java.util.UUID.randomUUID().toString(), picks)) {
                            if (vm.selected.value == expectedKeys) vm.clearSelection()
                        }
                    }
                }
            }
        ) else emptyList()
    }
    val stableOnClose = remember(vm) { { vm.clearSelection() } }
    val currentSelection = remember(vm, presentation) {
        { currentItems()?.let(vm::selectedItems).orEmpty() }
    }
    RegisterSelection(
        state = if (selectedCount == 0) {
            null
        } else {
            SelectionBarState(
                count = selectedCount,
                onClose = stableOnClose,
                actions = selectionActions,
                currentItems = currentSelection,
            )
        },
        onSelectionChange = onSelectionChange,
    )

    val header = rememberHeaderScrollState()
    val bottomInset = galleryBottomInset(bottomDockVisible, prefs.settings.largeTouchTargets,
        prefs.settings.bottomBarLabels || selectedCount > 0)
    val refreshState = rememberPullToRefreshState()
    Box(Modifier.fillMaxSize().clipToBounds()) {
        GalleryScrollLayout(
            state = header,
            statusUnderlay = statusUnderlay,
            highContrast = prefs.settings.highContrast,
            forceVisible = items.isEmpty() || !sourceReady,
            header = {
                Column(
                    Modifier.fillMaxWidth().then(if (statusUnderlay) Modifier else
                        Modifier.galleryChrome(top = true, highContrast = prefs.settings.highContrast)),
                ) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = Bloom.gutter)) {
                        val largeType = LocalDensity.current.fontScale * prefs.settings.fontScale
                        val availableWidth = maxWidth.value
                        val stacked = availableWidth < 132f + 102f * largeType
                        val title: @Composable () -> Unit = {
                            // Avatar kiri atas ala X membuka drawer profil;
                            // judul tetap satu suara di semua lebar.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProfileDrawerButton(onOpenProfileDrawer)
                                Text(t("Moments", "Momen"), Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                        val count: @Composable () -> Unit = {
                            momentCount?.let { countText ->
                                Text(countText, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val actions: @Composable () -> Unit = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (prefs.settings.showMemoryShortcut && sourceReady && selected.isEmpty() &&
                                    filter == MediaFilter.Semua && items.isNotEmpty() && onOpenMemories != null) {
                                    IconButton(onClick = onOpenMemories, modifier = Modifier.size(Bloom.target)) {
                                        RayaIcon(R.drawable.ic_memories, t("Memories", "Kenangan"),
                                            modifier = Modifier.size(Bloom.icon), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                if (availableWidth >= 600f && largeType <= 1.3f) {
                                    // Search pill in dock-pill language:
                                    // 44dp tall, radius half height, width
                                    // capped at 360dp so it never stretches
                                    // across a tablet toolbar.
                                    Row(
                                        Modifier
                                            .width(
                                                if (availableWidth >= 700f) 240.dp
                                                else minOf(360f, availableWidth * 0.42f).dp
                                            )
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .clickable(role = Role.Button, onClick = onOpenSearch)
                                            .padding(horizontal = Bloom.gutter),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                                    ) {
                                        RayaIcon(R.drawable.ic_raya_magnifying_glass_light, null,
                                            modifier = Modifier.size(Bloom.icon))
                                        Text(t("Search photos, albums…", "Cari foto, album…"), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else if (availableWidth >= 600f) {
                                    // Di HP Cari sudah tab bawah; ikon dobel
                                    // hanya untuk toolbar lebar font besar.
                                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(Bloom.target)) {
                                        RayaIcon(R.drawable.ic_raya_magnifying_glass_light, t("Search", "Cari"),
                                            modifier = Modifier.size(Bloom.icon))
                                    }
                                }
                                IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(Bloom.target)) {
                                    RayaIcon(R.drawable.ic_raya_sliders_horizontal_light, t("Moments options", "Tampilan Momen"),
                                        modifier = Modifier.size(Bloom.icon))
                                }
                            }
                        }
                        // Filter track 44dp tall (36dp active pill, the
                        // segmented anatomy), exactly as wide as its
                        // chips: a full-width track left half the pill
                        // empty in landscape.
                    val filterItems: @Composable () -> Unit = {
                        MediaFilter.entries.filterNot { it == MediaFilter.Favorit }.forEach { option ->
                            val active = filter == option
                            val interaction = remember(option) { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val focused by interaction.collectIsFocusedAsState()
                            Box(
                                Modifier.widthIn(min = Bloom.target).height(40.dp)
                                    .selectable(
                                        selected = active,
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = {
                                            if (!active) {
                                                vm.clearSelection()
                                                vm.setFilter(option)
                                            }
                                        },
                                    )
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                                    .clip(PillShape)
                                    .background(
                                        when {
                                            pressed || focused ->
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                            active -> MaterialTheme.colorScheme.surface
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .padding(horizontal = Bloom.step),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(option.label, style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1)
                            }
                        }
                    }
                        val filterTrack: @Composable () -> Unit = {
                            if (largeType > 1.3f) {
                                FlowRow(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                        .selectableGroup().padding(horizontal = Bloom.fine, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(Bloom.fine),
                                ) { filterItems() }
                            } else {
                                Row(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                        .horizontalScroll(rememberScrollState()).selectableGroup()
                                        .padding(horizontal = Bloom.fine, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(Bloom.fine),
                                ) { filterItems() }
                            }
                        }
                        when {
                            // Wide toolbar (landscape/tablet): title,
                            // filter, search and sort share one 52dp
                            // row — the stacked 100dp header ate a
                            // quarter of a 390dp-tall window.
                            availableWidth >= 700f && largeType <= 1.3f -> {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                                ) {
                                    title()
                                    filterTrack()
                                    Spacer(Modifier.weight(1f))
                                    actions()
                                }
                            }
                            stacked -> {
                                Column(Modifier.fillMaxWidth().padding(top = Bloom.fine)) {
                                    title()
                                    if (availableWidth < 200f) {
                                        count()
                                        Box(Modifier.align(Alignment.End)) { actions() }
                                    } else {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.weight(1f)) { count() }
                                            actions()
                                        }
                                    }
                                }
                                Box(Modifier.padding(top = Bloom.fine)) { filterTrack() }
                            }
                            else -> {
                                Column {
                                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Row(Modifier.weight(1f),
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(Bloom.step)) {
                                            title()
                                            Box(Modifier.padding(bottom = 3.dp)) { count() }
                                        }
                                        actions()
                                    }
                                    Box(Modifier.padding(bottom = Bloom.fine)) { filterTrack() }
                                }
                            }
                        }
                    }
                }
            },
            body = { chromeInset ->
            Box(Modifier.fillMaxSize()) {
                if ((loading || !sourceReady) && items.isEmpty()) {
                    GalleryLoading(Modifier.fillMaxSize().padding(top = chromeInset, bottom = bottomInset), skeletonColumns = prefs.columns)
                } else {
                    // Tarik ke bawah = refresh manual; refresh otomatis dari
                    // ContentObserver tidak memunculkan indikator ini.
                    PullToRefreshBox(
                        isRefreshing = refreshing,
                        onRefresh = vm::refresh,
                        modifier = Modifier.fillMaxSize(),
                        state = refreshState,
                        indicator = { PullToRefreshDefaults.Indicator(refreshState, refreshing, Modifier.align(Alignment.TopCenter).padding(top = chromeInset)) },
                    ) {
                    MediaGrid(
                        items = visibleItems,
                        columns = prefs.columns,
                        grouped = dateSorted,
                        grouping = effectiveGroup,
                        onColumnsChange = vm::setColumns,
                        favorites = prefs.favorites,
                        settings = prefs.settings,
                        selected = if (interactionsReady) selected else emptySet(),
                        selectionMode = selectedCount > 0,
                        interactionEnabled = interactionsReady,
                        interactionScope = presentation,
                        onOpen = { item ->
                            currentItems()?.let {
                                if (item.key in collapsedStacks) {
                                    openStack = PresentationSnapshot(presentation, item.key)
                                } else onOpenViewer(it, item)
                            }
                        },
                        onToggleSelect = { if (currentItems() != null) vm.toggleSelect(it) },
                        onStartSelection = { if (currentItems() != null) vm.startSelection(it) },
                        onDragSelect = { anchor, current, isStart, forceAdd ->
                            currentItems()?.let { vm.dragSelect(it, anchor, current, isStart, forceAdd) }
                        },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        returnKey = returnKey,
                        onReturnConsumed = { vm.pendingReturnKey = null },
                        stackCounts = collapsedCounts,
                        onScrollingChanged = if (similarEnabled) ({ scrolling: Boolean -> timelineScrolling = scrolling }) else null,
                        showBackToTop = true,
                        onTopReached = header::reveal,
                        onLeadingDepthChanged = header::setLeadingContentDepth,
                        contentPadding = PaddingValues(
                            start = 2.dp, end = 2.dp, top = 6.dp + chromeInset, bottom = bottomInset,
                        ),
                        emptyContent = {
                            if (loadError) {
                                androidx.compose.foundation.layout.Column(
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                ) {
                                    EmptyState(
                                        modifier = Modifier.weight(1f).padding(top = chromeInset),
                                        title = t("Couldn't read your library", "Library tidak dapat dibaca"),
                                        message = t(
                                            "Android's media store did not answer. Your photos are still on this device.",
                                            "Penyimpanan media Android tidak menjawab. Fotomu tetap ada di perangkat ini.",
                                        ),
                                    )
                                    TextButton(onClick = { vm.reload() }) {
                                        Text(t("Try again", "Coba lagi"))
                                    }
                                }
                            } else EmptyState(
                                modifier = Modifier.padding(top = chromeInset, bottom = bottomInset),
                                title = when (filter) {
                                    MediaFilter.Favorit -> t("No favorites yet", "Belum ada favorit")
                                    MediaFilter.Screenshot -> t("No screenshots", "Tidak ada screenshot")
                                    MediaFilter.Video -> t("No videos", "Tidak ada video")
                                    MediaFilter.Foto -> t("No photos", "Tidak ada foto")
                                    MediaFilter.Semua -> t("No media yet", "Belum ada media")
                                },
                                message = when (filter) {
                                    MediaFilter.Favorit ->
                                        t("Mark photos with a heart when you open them, ", "Tandai foto dengan hati saat membukanya, ") +
                                            t("or through multi-select.", "atau lewat seleksi banyak item.")
                                    MediaFilter.Semua ->
                                        if (scope.hideScreenshots || scope.hideDownloads) t("Change Moments options to see hidden items.", "Ubah Tampilan Momen untuk melihat item tersembunyi.")
                                        else t("Photos and videos on this device will appear here.", "Foto dan video di perangkat ini akan muncul di sini.")
                                    else ->
                                        t("Try another filter to see more moments.", "Coba filter lain untuk melihat momen lainnya.")
                                },
                            )
                        },
                    )
                    }
                }
            }
            },
        )
        if (sortMenu) {
            TimelineOptions(
                sort = prefs.sortMode,
                group = effectiveGroup,
                stackBursts = prefs.settings.stackBursts,
                hideScreenshots = prefs.settings.hideMomentScreenshots,
                hideDownloads = prefs.settings.hideMomentDownloads,
                onHideScreenshots = { enabled -> vm.clearSelection(); vm.updateSettings { it.copy(hideMomentScreenshots = enabled) } },
                onHideDownloads = { enabled -> vm.clearSelection(); vm.updateSettings { it.copy(hideMomentDownloads = enabled) } },
                stackingAvailable = stackingAvailable,
                scanningSimilar = scanningSimilar,
                similarPaused = similarPaused,
                hasExpandedStacks = manuallyExpanded.isNotEmpty(),
                onRestoreAutomaticStacks = if (!writingStack && manualState?.suppressed?.isNotEmpty() == true) {
                    { manualState?.let { state -> writeStack(state, state.copy(suppressed = emptySet())) } }
                } else null,
                gridLayout = prefs.settings.gridLayout,
                columns = prefs.columns,
                onGridLayout = { mode -> vm.updateSettings { it.copy(gridLayout = mode) } },
                onColumns = vm::setColumns,
                canJumpDate = interactionsReady && dateSorted && items.isNotEmpty() && selected.isEmpty(),
                onJumpDate = { sortMenu = false; jumpDate = true },
                onCollapseStacks = { manuallyExpanded = emptySet() },
                onSort = vm::setSortMode,
                onGroup = { group ->
                    if (group != TimelineGrouping.None && !dateSorted) vm.setSortMode(SortMode.TanggalBaru)
                    if (group != TimelineGrouping.None && prefs.settings.dateHeader == DateHeaderStyle.Sembunyi) {
                        vm.updateSettings { it.copy(dateHeader = DateHeaderStyle.Lengkap) }
                    }
                    vm.setTimelineGrouping(group)
                },
                onStack = { enabled -> vm.updateSettings {
                    it.copy(stackBursts = enabled, stackSimilarPhotos = enabled) } },
                onDismiss = { sortMenu = false },
            )
        }
    }

    if (jumpDate && interactionsReady && dateSorted && selected.isEmpty()) {
        JumpToDateSheet(items = items, onDismiss = { jumpDate = false }, onJump = { key ->
            jumpDate = false
            if (prepared?.source === vm.items.value && scope == TimelineScope.from(vm.prefs.value, vm.filter.value)) {
                coverForHidden[key]?.let { manuallyExpanded = manuallyExpanded + it }
                onJumpToKey(key)
            }
        })
    }

    openStack?.currentFor(presentation)?.let { key ->
        val stack = collapsedStacks[key]
        if (interactionsReady && stack != null) {
            PhotoStackDialog(
                stack, coverKey = key,
                onDismiss = { openStack = null },
                onExpand = {
                    if (currentItems() != null) manuallyExpanded = manuallyExpanded + key
                    openStack = null
                },
                onCover = { frame ->
                    if (currentItems() != null) {
                        val manualId = manualIdsByCover[key]
                        val state = manualState
                        val identity = frame.manualStackIdentity()
                        if (manualId == null) {
                            setCover(stack, frame)
                            openStack = null
                        } else if (state != null && identity != null) {
                            writeStack(state, changeManualPhotoStackCover(state, manualId, identity)) { openStack = null }
                        }
                    }
                },
                onUnstack = if (manualState != null && !writingStack && stack.all { it.manualStackIdentity() != null }) {
                    {
                        if (currentItems() != null) manualState?.let { state ->
                            writeStack(state, unstackPhotos(state, manualIdsByCover[key],
                                stack.mapNotNull(MediaItem::manualStackIdentity))) { openStack = null }
                        }
                    }
                } else null,
            ) { chosen ->
                openStack = null
                if (currentItems() != null) onOpenViewer(stack, chosen)
            }
        }
    }

    if (interactionsReady) shareItems?.currentFor(presentation)?.let { chosen ->
        ShareSheet(
            items = chosen,
            defaultMode = prefs.shareMode,
            settings = prefs.settings,
            onDismiss = { shareItems = null },
            onShared = { vm.clearSelection() },
        )
    }
}

@Composable
private fun PhotoStackDialog(
    stack: List<MediaItem>,
    coverKey: String,
    onDismiss: () -> Unit,
    onExpand: () -> Unit,
    onCover: (MediaItem) -> Unit,
    onUnstack: (() -> Unit)? = null,
    onOpen: (MediaItem) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("${stack.size} photos in stack", "${stack.size} foto dalam tumpukan")) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(t("Done", "Selesai")) } },
        dismissButton = { TextButton(onClick = onExpand) { Text(t("Expand in Moments", "Buka di Momen")) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onUnstack != null) TextButton(onClick = onUnstack) {
                    Text(t("Unstack photos", "Pisahkan foto"))
                }
                Text(
                    t("Open a photo or pick the stack cover. Selection affects only visible photos.",
                        "Buka foto atau pilih sampul. Seleksi hanya berlaku pada foto yang tampil."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 290.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(stack, key = { it.key }) { frame ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            MediaThumb(
                                frame,
                                Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button, onClickLabel = t("Open photo", "Buka foto")) { onOpen(frame) },
                                contentDescription = frame.name,
                                animateGif = false,
                            )
                            Row(
                                Modifier.fillMaxWidth().selectable(
                                    selected = frame.key == coverKey,
                                    role = Role.RadioButton,
                                    onClick = { onCover(frame) },
                                ).semantics { contentDescription = t("Cover: ${frame.name}", "Sampul: ${frame.name}") }.heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = frame.key == coverKey, onClick = null)
                                Text(t("Cover", "Sampul"), style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimelineOptions(
    sort: SortMode, group: TimelineGrouping, stackBursts: Boolean,
    stackingAvailable: Boolean, scanningSimilar: Boolean, similarPaused: Boolean,
    hideScreenshots: Boolean, hideDownloads: Boolean,
    onHideScreenshots: (Boolean) -> Unit, onHideDownloads: (Boolean) -> Unit,
    hasExpandedStacks: Boolean, onCollapseStacks: () -> Unit,
    onRestoreAutomaticStacks: (() -> Unit)? = null,
    gridLayout: GridLayoutMode, columns: Int,
    onGridLayout: (GridLayoutMode) -> Unit, onColumns: (Int) -> Unit,
    canJumpDate: Boolean, onJumpDate: () -> Unit,
    onSort: (SortMode) -> Unit, onGroup: (TimelineGrouping) -> Unit,
    onStack: (Boolean) -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Moments view", "Tampilan Momen"),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                TextButton(onClick = onJumpDate, enabled = canJumpDate,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    RayaIcon(R.drawable.ic_raya_calendar_blank_regular, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t("Jump to date", "Lompat ke tanggal"), maxLines = 1)
                }
            }
            GridModePicker(gridLayout, onGridLayout)
            TimelineOptionGroup(t("Columns", "Kolom"), (2..6).toList(), columns, { it.toString() }, onColumns, columnsPerRow = 5)
            TimelineOptionGroup(t("Sort by", "Urutkan"), SortMode.entries, sort, { it.label }, onSort)
            TimelineOptionGroup(t("Group by", "Kelompokkan"), TimelineGrouping.entries, group, { option ->
                when (option) {
                    TimelineGrouping.Day -> t("Day", "Hari")
                    TimelineGrouping.Month -> t("Month", "Bulan")
                    TimelineGrouping.Year -> t("Year", "Tahun")
                    TimelineGrouping.None -> t("None", "Tanpa grup")
                }
            }, onGroup)
            Spacer(Modifier.height(4.dp))
            Text(t("Show less in Moments", "Ringkas Momen"), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Hide screenshots", "Sembunyikan screenshot"), Modifier.weight(1f))
                Switch(checked = hideScreenshots, onCheckedChange = onHideScreenshots, modifier = Modifier.semantics { contentDescription = t("Hide screenshots", "Sembunyikan screenshot") })
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Hide downloads", "Sembunyikan unduhan"), Modifier.weight(1f))
                Switch(checked = hideDownloads, onCheckedChange = onHideDownloads, modifier = Modifier.semantics { contentDescription = t("Hide downloads", "Sembunyikan unduhan") })
            }
            Text(t("Only affects Moments. Nothing is deleted.", "Hanya di Momen. Tidak ada yang dihapus."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t("Photo stacks", "Tumpukan foto"), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(t("Group similar photos", "Kelompokkan foto mirip"), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        t("Bursts and similar shots, up to $STACK_SCAN_LIMIT recent photos, on device",
                            "Foto beruntun dan mirip, hingga $STACK_SCAN_LIMIT foto terbaru, di perangkat"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = stackBursts, onCheckedChange = onStack,
                    modifier = Modifier.semantics { contentDescription = t("Group similar photos", "Kelompokkan foto mirip") })
            }
            if (stackBursts && !stackingAvailable) {
                Text(t("Stacks appear in Moments when sorted by date.", "Tumpukan tampil di Momen saat diurutkan menurut tanggal."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (scanningSimilar) {
                Text(if (similarPaused) t("Similar-shot scan paused to save power.", "Pencarian foto mirip dijeda untuk hemat daya.")
                    else t("Similar-shot scan resumes after browsing.", "Pencarian foto mirip dilanjutkan setelah menjelajah."), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onRestoreAutomaticStacks != null) TextButton(onClick = onRestoreAutomaticStacks) {
                Text(t("Allow automatic regrouping", "Izinkan pengelompokan otomatis lagi"))
            }
            if (hasExpandedStacks) TextButton(onClick = onCollapseStacks) {
                Text(t("Collapse expanded stacks", "Tutup kembali tumpukan"))
            }

        }
    }
}


/** Single-choice options without generic chip borders; selected state is also
 * conveyed by checkmark and accessibility semantics, not color alone. */
@Composable
private fun <T> TimelineOptionGroup(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    columnsPerRow: Int = 2,
) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = when {
            maxWidth < 260.dp || LocalDensity.current.fontScale > 1.25f -> 1
            else -> columnsPerRow
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { option ->
                        val active = option == selected
                        Surface(
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .rippleClip(RoundedCornerShape(12.dp))
                                .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(option) }),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(label(option), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (active) RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp))
                            }
                        }
                    }
                    if (perRow > 1 && row.size < perRow) Spacer(Modifier.weight((perRow - row.size).toFloat()))
                }
            }
        }
    }
}

/** Mode grid kontekstual: pratinjau mini bentuk ubinnya, bukan ikon abstrak.
 * Pinch di grid mengubah kolom yang sama; mode tidak mengubah urutan foto. */
@Composable
private fun GridModePicker(selected: GridLayoutMode, onSelect: (GridLayoutMode) -> Unit) {
    Text(t("Grid", "Grid"), Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GridLayoutMode.entries.forEach { mode ->
            val active = mode == selected
            Surface(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .rippleClip(RoundedCornerShape(12.dp))
                    .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(mode) }),
                shape = RoundedCornerShape(12.dp),
                color = if (active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurface,
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GridModePreview(mode)
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(mode.label, Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (active) RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(16.dp))
                    }
                    Text(
                        when (mode) {
                            GridLayoutMode.Grid -> t("Even squares", "Kotak rata")
                            GridLayoutMode.Mosaic -> t("Big and small", "Besar dan kecil")
                            GridLayoutMode.OriginalAspect -> t("Full aspect", "Aspek utuh")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun GridModePreview(mode: GridLayoutMode) {
    val colors = MaterialTheme.colorScheme
    val tiles = listOf(colors.primary, colors.secondary, colors.tertiary)
    @Composable
    fun Tile(index: Int, modifier: Modifier) {
        Box(modifier.clip(RoundedCornerShape(3.dp))
            .background(tiles[index % tiles.size].copy(alpha = 0.75f)))
    }
    when (mode) {
        GridLayoutMode.Grid -> Column(Modifier.fillMaxWidth().height(54.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(2) { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) { col -> Tile(row * 3 + col, Modifier.weight(1f).fillMaxSize()) }
                }
            }
        }
        GridLayoutMode.Mosaic -> Row(Modifier.fillMaxWidth().height(54.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Tile(0, Modifier.weight(2f).fillMaxSize())
            Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Tile(1, Modifier.weight(1f).fillMaxWidth())
                Tile(2, Modifier.weight(1f).fillMaxWidth())
            }
            Tile(1, Modifier.weight(1f).fillMaxSize())
        }
        GridLayoutMode.OriginalAspect -> Column(Modifier.fillMaxWidth().height(54.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Tile(0, Modifier.weight(2f).fillMaxSize())
                Tile(1, Modifier.weight(1f).fillMaxSize())
                Tile(2, Modifier.weight(1f).fillMaxSize())
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Tile(1, Modifier.weight(1f).fillMaxSize())
                Tile(2, Modifier.weight(2f).fillMaxSize())
            }
        }
    }
}

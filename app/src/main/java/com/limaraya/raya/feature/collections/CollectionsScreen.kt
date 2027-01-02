package com.limaraya.raya.feature.collections

import com.limaraya.raya.ui.components.GalleryLoading
import com.limaraya.raya.ui.components.PresentationSnapshot
import com.limaraya.raya.ui.components.ActiveRouteBackHandler as BackHandler
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import com.limaraya.raya.data.selectionMembership
import com.limaraya.raya.ui.components.favoriteSelectionActions
import com.limaraya.raya.ui.components.ShareSheet
import com.limaraya.raya.feature.viewer.canComparePhotos
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.geometry.Offset
import com.limaraya.raya.ui.components.GridHold
import com.limaraya.raya.ui.components.rememberGridGestureModifier
import com.limaraya.raya.ui.components.gridCellContainsTouch
import androidx.compose.ui.semantics.selected
import com.limaraya.raya.data.OrganizeStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.limaraya.raya.ui.components.CenteredGalleryBar
import com.limaraya.raya.ui.components.rayaGlass
import com.limaraya.raya.ui.components.GalleryBarTitle
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.RayaCardCaption
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaCompactTile
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaSegmented
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.evalSmartAlbum
import com.limaraya.raya.data.DeleteBehavior
import com.limaraya.raya.ui.components.CollectionDeleteDialog
import java.util.UUID
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.limaraya.raya.ui.components.RayaAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import com.limaraya.raya.ui.components.RayaDropdownMenu
import com.limaraya.raya.ui.components.RayaDropdownMenuItem
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.limaraya.raya.R
import com.limaraya.raya.data.RangeSelectionSession
import com.limaraya.raya.RayaViewModel
import com.limaraya.raya.data.CollectionFolderKey
import com.limaraya.raya.data.CollectionKind
import com.limaraya.raya.data.MAX_COLLECTION_DESCRIPTION
import com.limaraya.raya.data.normalizedCollectionDescription
import com.limaraya.raya.data.CollectionLibraryIndex
import com.limaraya.raya.feature.memories.canCreateStory
import com.limaraya.raya.data.canCurate
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.LibraryShelf
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.RayaCollection
import com.limaraya.raya.data.AlbumCoverStore
import com.limaraya.raya.data.CoverChoice
import com.limaraya.raya.data.RayaCollectionsStore
import com.limaraya.raya.data.collectionCoverResets
import com.limaraya.raya.data.coverIdentity
import com.limaraya.raya.data.folderCoverOwner
import com.limaraya.raya.data.resolveFolderCover
import com.limaraya.raya.data.resolveMediaCover
import com.limaraya.raya.feature.albums.AlbumCoverPickerSheet
import com.limaraya.raya.feature.albums.AlbumsScreen
import com.limaraya.raya.data.collectionFolderKey
import com.limaraya.raya.data.normalizedCollectionName
import com.limaraya.raya.data.CollectionSelection
import com.limaraya.raya.data.CollectionWorkspace
import com.limaraya.raya.data.collectionMediaRef
import com.limaraya.raya.data.collectionWorkspace
import com.limaraya.raya.data.t
import com.limaraya.raya.data.visibleLibrary
import com.limaraya.raya.ui.components.EmptyState
import com.limaraya.raya.ui.components.galleryBottomInset
import com.limaraya.raya.ui.components.GalleryScrollLayout
import com.limaraya.raya.ui.components.rememberHeaderScrollState
import com.limaraya.raya.ui.components.ChromeCircleButton
import com.limaraya.raya.ui.components.DetailGlassPill
import com.limaraya.raya.ui.components.DetailHero
import com.limaraya.raya.ui.components.DetailOverlayBar
import com.limaraya.raya.ui.components.rememberDetailHeroState
import com.limaraya.raya.ui.components.MediaGrid
import com.limaraya.raya.ui.components.RouteSelectionBar
import com.limaraya.raya.ui.components.SelectionBarState
import com.limaraya.raya.ui.components.SelectionAction
import com.limaraya.raya.ui.components.rememberGalleryDeletion
import com.limaraya.raya.ui.components.frameworkCanManageMedia
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.ui.components.motionEffectsSpec
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalMotionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Picker { Media, Folders }
private data class CollectionCard(val collection: RayaCollection, val count: Int, val cover: MediaItem?)
private data class RootEntry(val key: String, val card: CollectionCard? = null, val smart: SmartAlbum? = null)
private data class CollectionContents(
    val workspace: CollectionWorkspace<MediaItem>,
    val albums: List<CollectionAlbumTile>,
    val directKeys: Set<String> = workspace.direct.mapTo(HashSet()) { it.key },
    val linkedKeys: Set<String> = workspace.byAlbum.values.asSequence().flatten().map { it.key }.toSet(),
)

@Composable
fun CollectionsScreen(
    vm: RayaViewModel,
    visibleLibraryItems: List<MediaItem>,
    partialMediaAccess: Boolean,
    onOpenSlideshow: (List<MediaItem>) -> Unit,
    onPresent: ((List<MediaItem>) -> Unit)? = null,
    onCreateStory: ((List<MediaItem>) -> Unit)? = null,
    onOpenCollage: ((List<MediaItem>) -> Unit)? = null,
    onCompare: ((List<MediaItem>) -> Unit)? = null,
    onOpenProfileDrawer: () -> Unit,
    onOpenAlbum: (Long) -> Unit = {},
    onAddAlbumToVault: ((Album) -> Unit)? = null,
    onOpenVault: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenMemories: () -> Unit,
    onInboxOrganize: (List<MediaItem>) -> Unit,
    onOpenViewer: (List<MediaItem>, MediaItem) -> Unit,
    onTransfer: (List<MediaItem>, String) -> Unit = { _, _ -> },
    onMetadataCopies: (List<MediaItem>) -> Unit = {},
    onPickerVisibilityChanged: (Boolean) -> Unit = {},
    onRootVisibilityChanged: (Boolean) -> Unit = {},
    bottomDockVisible: Boolean = true,
) {
    val context = LocalContext.current
    val reviewingScope = com.limaraya.raya.ui.components.LocalMediaScopeReview.current
    val store = remember(context) { RayaCollectionsStore(context.applicationContext) }
    val collections by store.collections.collectAsStateWithLifecycle(initialValue = emptyList())
    val items by vm.items.collectAsStateWithLifecycle()
    val libraryLoading by vm.loading.collectAsStateWithLifecycle()
    var openedUtility by rememberSaveable { mutableStateOf<String?>(null) }
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val smartAlbums by vm.smartAlbums.collectAsStateWithLifecycle()
    // Pinned-first order is recomputed only when the albums themselves change,
    // not on every recomposition of the collections grid.
    val sortedSmartAlbums = remember(smartAlbums) { smartAlbums.sortedByDescending { it.pinned } }
    val itemMeta by vm.itemMeta.collectAsStateWithLifecycle()
    var smartDraft by remember { mutableStateOf<SmartAlbum?>(null) }
    var openSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    val smart = smartAlbums.firstOrNull { it.id == openSmartId }
    val deletingSmart = smartAlbums.firstOrNull { it.id == deleteSmartId }
    data class SmartResult(val revision: Any, val items: List<MediaItem>)
    val smartInsights = rememberSmartInsights(visibleLibraryItems)
    val reviewRevision = remember(deletingSmart, visibleLibraryItems, itemMeta, smartInsights) { Any() }
    val smartReview by produceState<SmartResult?>(null, reviewRevision) {
        value = deletingSmart?.let { entry ->
            withContext(Dispatchers.Default) { SmartResult(reviewRevision, evalSmartAlbum(entry.query, visibleLibraryItems, itemMeta, smartInsights)) }
        }
    }
    val reviewItems = smartReview?.takeIf { it.revision === reviewRevision }?.items
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val draft by vm.collectionSelection.collectAsStateWithLifecycle()
    fun setDraft(next: CollectionSelection) { vm.setCollectionSelection(next) }
    var discardDraft by rememberSaveable { mutableStateOf(false) }
    var merged by rememberSaveable(openId) { mutableStateOf(false) }
    var folderVolume by rememberSaveable(openId) { mutableStateOf<String?>(null) }
    var folderPath by rememberSaveable(openId) { mutableStateOf<String?>(null) }
    var editing by rememberSaveable(openId) { mutableStateOf(false) }
    var pickingCover by rememberSaveable(openId) { mutableStateOf(false) }
    val albumCoverStore = remember(context) { AlbumCoverStore(context.applicationContext) }
    val albumCovers by albumCoverStore.covers.collectAsStateWithLifecycle(initialValue = emptyMap())
    val trashedItems by vm.trashed.collectAsStateWithLifecycle()
    var detachAlbum by remember(openId) { mutableStateOf<CollectionFolderKey?>(null) }
    val openedFolder = folderVolume?.let { volume -> folderPath?.let { CollectionFolderKey(volume, it) } }
    val heroState = rememberDetailHeroState(openId to openedFolder)
    val picking = picker != null
    val pickerScroll = rememberSaveableStateHolder()
    DisposableEffect(picking) {
        onPickerVisibilityChanged(picking)
        onDispose { onPickerVisibilityChanged(false) }
    }
    var naming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var shareItems by remember { mutableStateOf<PresentationSnapshot<List<MediaItem>>?>(null) }
    var packageItems by remember { mutableStateOf<Pair<RayaCollection, List<MediaItem>>?>(null) }
    var curationItems by remember { mutableStateOf<Pair<RayaCollection, List<MediaItem>>?>(null) }
    var tagItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var fileEditItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    val pickerHost = com.limaraya.raya.ui.components.LocalRayaDocumentPicker.current
    com.limaraya.raya.ui.components.RayaReopenEffect(
        "batch-file-date-collections", fileEditItems != null) {
        pickerHost?.peekSessionDraft<BatchFileSession>("batch-file-date-collections")
            ?.let { fileEditItems = it.items }
    }
    // Collection package waiting above the gate reopens with its exact
    // collection, batch and selection restored below auth.
    val packageReopenOwner = pickerHost?.reopenWaitingOwner("collection-package:")
    androidx.compose.runtime.LaunchedEffect(packageReopenOwner, packageItems) {
        if (packageReopenOwner != null && packageItems == null) {
            pickerHost.peekSessionDraft<CollectionPackageSession>(packageReopenOwner)?.let { session ->
                openId = session.collection.id
                selected = session.selectedKeys
                packageItems = session.collection to session.items
            }
        }
    }
    var busy by remember { mutableStateOf(false) }
    var shelf by rememberSaveable { mutableStateOf(LibraryShelf.Semua) }
    var categoryFilter by rememberSaveable { mutableStateOf<CollectionKind?>(null) }
    var categoryMenu by remember { mutableStateOf(false) }
    var createMenu by remember { mutableStateOf(false) }
    val layoutStore = remember(context) { YouPersonalizationStore(context) }
    var youLayout by remember(layoutStore) { mutableStateOf(layoutStore.read()) }
    var customizeYou by rememberSaveable { mutableStateOf(false) }
    var rootSelected by remember { mutableStateOf(setOf<String>()) }
    var rootDelete by remember { mutableStateOf(false) }
    var rootMerge by remember { mutableStateOf(false) }
    var mergeTitle by remember { mutableStateOf("") }
    val organizeStore = remember(context) { OrganizeStore(context.applicationContext) }
    val manualSelected = collections.filter { "manual:${it.id}" in rootSelected }
    val smartSelected = smartAlbums.filter { "smart:${it.id}" in rootSelected && prefs.settings.showSmartAlbums }
    val rootSelectionMode = rootSelected.isNotEmpty()
    val allSelectedPinned = rootSelectionMode && manualSelected.all { it.pinned } && smartSelected.all { it.pinned }
    val rootPinEnabled = manualSelected.size + smartSelected.size == rootSelected.size
    val canMergeSelected = manualSelected.size >= 2 && smartSelected.isEmpty() &&
        manualSelected.size == rootSelected.size && manualSelected.none { it.excludedKeys.isNotEmpty() }
    fun selectRoot(key: String) { if (!busy) rootSelected = rootSelected + key }
    fun toggleRoot(key: String) {
        if (!busy) rootSelected = if (key in rootSelected) rootSelected - key else rootSelected + key
    }
    LaunchedEffect(collections, smartAlbums, prefs.settings.showSmartAlbums) {
        val available = collections.mapTo(HashSet()) { "manual:${it.id}" }
        if (prefs.settings.showSmartAlbums) smartAlbums.mapTo(available) { "smart:${it.id}" }
        rootSelected = rootSelected.intersect(available)
        if (rootSelected.isEmpty()) { rootDelete = false; rootMerge = false }
    }
    val collectionKinds = remember(collections) { collections.map { it.kind }.distinct().sortedBy { it.ordinal } }
    val activeCategory = categoryFilter?.takeIf { it in collectionKinds && collectionKinds.size > 1 }
    val rootVisible = openId == null && picker == null && openSmartId == null &&
        smartDraft == null && deleteSmartId == null && openedUtility == null &&
        !categoryMenu && !createMenu && !customizeYou && !rootDelete && !rootMerge && !rootSelectionMode && !naming && !deleting && !removing && !discardDraft && !busy &&
        shareItems == null && packageItems == null && curationItems == null && tagItems == null && fileEditItems == null
    val rootVisibilityCallback by rememberUpdatedState(onRootVisibilityChanged)
    DisposableEffect(rootVisible) {
        rootVisibilityCallback(rootVisible)
        onDispose { rootVisibilityCallback(false) }
    }
    val open = collections.firstOrNull { it.id == openId }
    val requestedItems = items
    val requestedHidden = prefs.hiddenBuckets
    val requestedArchive = prefs.archived
    val libraryRevision = remember(requestedItems, requestedHidden, requestedArchive) { Any() }
    val currentLibrary = if (requestedHidden.isEmpty() && requestedArchive.isEmpty()) requestedItems else {
        val libraryResult by produceState<Pair<Any, List<MediaItem>>?>(null, libraryRevision) {
            value = withContext(Dispatchers.Default) {
                libraryRevision to requestedItems.visibleLibrary(requestedHidden, requestedArchive)
            }
        }
        libraryResult?.takeIf { it.first === libraryRevision }?.second
    }
    val library = currentLibrary.orEmpty()
    val libraryReady = currentLibrary != null
    // Pengelompokan Sumber AI otomatis di belakang layar:
    // membuka tab Kamu cukup, tidak ada tombol pindai manual.
    androidx.compose.runtime.LaunchedEffect(libraryReady) {
        if (libraryReady) AutoCollections.enqueueThrottled(context.applicationContext)
    }
    fun liveLibraryMatches(): Boolean {
        val latestPrefs = vm.prefs.value
        return libraryReady && vm.items.value === requestedItems &&
            latestPrefs.hiddenBuckets == requestedHidden && latestPrefs.archived == requestedArchive
    }
    val cardRevision = remember(collections, libraryRevision, libraryReady, openId) { Any() }
    val preparedCards by produceState<PresentationSnapshot<List<CollectionCard>>?>(null, cardRevision) {
        if (openId == null && libraryReady) value = withContext(Dispatchers.Default) {
            val index = CollectionLibraryIndex(library)
            PresentationSnapshot(cardRevision, collections.map { CollectionCard(it, index.count(it), index.cover(it)) })
        }
    }
    val cards = preparedCards?.currentFor(cardRevision)
    val contentRevision = remember(open, libraryRevision, libraryReady, albumCovers) { Any() }
    val contents = produceState<Pair<Any, CollectionContents>?>(null, contentRevision) {
        value = if (open == null || !libraryReady) null else withContext(Dispatchers.Default) {
            val workspace = collectionWorkspace(open, library, ::collectionMediaRef)
            val albums = albumTiles(library, open.folderKeys, albumCovers)
            contentRevision to CollectionContents(workspace, albums)
        }
    }.value?.takeIf { it.first === contentRevision }?.second
    val members = contents?.workspace?.all.orEmpty()
    // Reset sampul manual hanya atas bukti definitif; absen (SD/izin/
    // brankas/terhapus) cukup jatuh ke sampul bawaan saat render.
    LaunchedEffect(collections, library, libraryReady, libraryLoading, prefs.archived, trashedItems) {
        if (!libraryReady || libraryLoading) return@LaunchedEffect
        if (collections.none { it.coverChoice != null }) return@LaunchedEffect
        val resets = withContext(Dispatchers.Default) {
            collectionCoverResets(
                collections,
                library.map { it.coverIdentity() },
                trashedItems.map { it.coverIdentity() },
                prefs.archived,
            )
        }
        if (resets.isNotEmpty()) store.clearCovers(resets)
    }
    fun feedback(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun persist(action: suspend () -> Boolean, onFailure: (() -> Unit)? = null, onSuccess: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (action()) onSuccess()
                else if (onFailure != null) onFailure() else feedback(t("No changes saved.", "Tidak ada perubahan tersimpan."))
            } catch (e: java.io.IOException) {
                feedback(t("Couldn’t save changes.", "Perubahan gagal disimpan."))
            } finally {
                busy = false
            }
        }
    }
    fun beginPick(value: Picker) {
        Picker.entries.forEach { pickerScroll.removeState(it.name) }
        selected = emptySet()
        setDraft(CollectionSelection())
        picker = value
    }
    fun goBack() {
        when {
            picker != null -> if (vm.collectionSelection.value.isNotEmpty) discardDraft = true else picker = null
            selected.isNotEmpty() -> selected = emptySet()
            openedFolder != null -> { folderVolume = null; folderPath = null }
            editing -> editing = false
            else -> openId = null
        }
    }
    BackHandler(openId != null) { if (!busy) goBack() }
    BackHandler(openId == null && rootSelectionMode) { if (!busy) rootSelected = emptySet() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            when {
                openId == null -> {
                    val noCollections = when (shelf) {
                        LibraryShelf.Semua -> collections.isEmpty() &&
                            (!prefs.settings.showSmartAlbums || smartAlbums.isEmpty())
                        LibraryShelf.Koleksi -> collections.isEmpty()
                        LibraryShelf.Pintar -> !prefs.settings.showSmartAlbums || smartAlbums.isEmpty()
                        LibraryShelf.Album, LibraryShelf.Ai -> false
                    }
                    val createControl: @Composable (Boolean) -> Unit = { showLabel ->
                        CollectionCreateAction(
                            showLabel = showLabel,
                            allowAutomatic = prefs.settings.showSmartAlbums,
                            onMenuVisibilityChanged = { createMenu = it },
                            onRegular = { naming = true },
                            onSmart = { title, query ->
                                smartDraft = SmartAlbum(UUID.randomUUID().toString(), title, query)
                            },
                        )
                    }
                    GalleryScrollLayout(
                        state = rememberHeaderScrollState(),
                        forceVisible = true,
                        header = {
                    Column(Modifier.fillMaxWidth()) {
                    CenteredGalleryBar(
                        highContrast = prefs.settings.highContrast,
                        root = false,
                        hasStart = true,
                        start = {
                            if (rootSelectionMode) IconButton(onClick = { rootSelected = emptySet() }, enabled = !busy) {
                                RayaIcon(R.drawable.ic_close, t("Cancel selection", "Batal memilih"))
                            } else {
                                // Avatar kiri atas ala X membuka drawer profil.
                                ProfileDrawerButton(onOpenProfileDrawer)
                            }
                        },
                        end = {
                            if (rootSelectionMode) {
                                IconButton(onClick = { rootDelete = true }, enabled = !busy) {
                                    RayaIcon(R.drawable.ic_raya_trash_light, t("Remove collections", "Hapus koleksi"))
                                }
                            } else if (shelf != LibraryShelf.Album && shelf != LibraryShelf.Ai) {
                                createControl(false)
                            }
                        },
                    ) {
                        GalleryBarTitle(if (rootSelectionMode) t("${rootSelected.size} selected", "${rootSelected.size} dipilih") else t("You", "Kamu"))
                    }
                    if (!rootSelectionMode) LibraryShelfTabs(shelf) { next ->
                        if (next != shelf) {
                            shelf = next
                            rootSelected = emptySet()
                            if (next == LibraryShelf.Pintar || next == LibraryShelf.Album || next == LibraryShelf.Ai) {
                                categoryFilter = null
                            }
                        }
                    }
                    }
                        },
                        body = { chromeInset ->
                    when (shelf) {
                        LibraryShelf.Album -> Box(
                            Modifier.fillMaxSize().padding(top = chromeInset),
                        ) {
                            AlbumsScreen(
                                vm = vm,
                                onOpenAlbum = onOpenAlbum,
                                onAddAlbumToVault = onAddAlbumToVault,
                                bottomDockVisible = bottomDockVisible,
                                embedded = true,
                            )
                        }
                        LibraryShelf.Ai -> AiCollectionsContent(
                            vm = vm,
                            items = library,
                            onDismiss = { shelf = LibraryShelf.Semua },
                            onOpen = { items, item -> onOpenViewer(items, item) },
                            embedded = true,
                            topInset = chromeInset,
                            bottomInset = galleryBottomInset(
                                bottomDockVisible, prefs.settings.largeTouchTargets,
                                prefs.settings.bottomBarLabels,
                            ),
                        )
                        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    BoxWithConstraints(
                        // Cap follows the 4-column feed width; the old 780dp cap
                        // left 200dp+ empty margins each side on tablets
                        // while Moments/Albums used the full width.
                        Modifier.widthIn(max = 1080.dp).fillMaxSize(),
                    ) {
                        val columns = personalizedYouColumns(
                            contentWidthDp = maxWidth.value - 2 * Bloom.gutter.value,
                            fontScale = LocalDensity.current.fontScale * prefs.settings.fontScale,
                            density = youLayout.density,
                        )
                        val gridState = rememberLazyGridState()
                        val paddingPx = with(LocalDensity.current) { Bloom.gutter.roundToPx() }
                        // Koleksi satu section utuh: Sumber AI di depan,
                        // lalu koleksi manual (termasuk folder tertaut) dan album
                        // pintar bercampur tanpa sekat; album pintar cukup badge.
                        // Filter kategori menyembunyikan yang bukan kategori itu.
                        val rootEntries = remember(cards, activeCategory, smartAlbums, prefs.settings.showSmartAlbums, youLayout.automaticFirst, shelf) {
                            val manual = if (shelf == LibraryShelf.Semua || shelf == LibraryShelf.Koleksi) {
                                cards.orEmpty()
                                    .filter { activeCategory == null || it.collection.kind == activeCategory }
                                    .sortedByDescending { it.collection.pinned }
                                    .map { RootEntry("manual:${it.collection.id}", card = it) }
                            } else emptyList()
                            val automatic = if (
                                (shelf == LibraryShelf.Semua || shelf == LibraryShelf.Pintar) &&
                                prefs.settings.showSmartAlbums && activeCategory == null
                            ) sortedSmartAlbums.map { RootEntry("smart:${it.id}", smart = it) }
                            else emptyList()
                            if (shelf == LibraryShelf.Semua && youLayout.automaticFirst) automatic + manual
                            else manual + automatic
                        }
                        val favoriteItems = remember(library, prefs.favorites) {
                            library.filter { it.key in prefs.favorites }
                        }
                        // Favorit tersemat di rak Koleksi; di Semua ia
                        // sudah ada sebagai pintasan, jangan dobel.
                        val showFavoriteTile = !rootSelectionMode && activeCategory == null &&
                            shelf == LibraryShelf.Koleksi
                        val showAiTile = !rootSelectionMode && activeCategory == null &&
                            shelf == LibraryShelf.Semua
                        val rootKeys = remember(rootEntries) { rootEntries.map { it.key } }
                        val rootHold = remember { GridHold() }
                        val rootDrag = remember(rootKeys) { RangeSelectionSession() }
                        val rootGesture = rememberGridGestureModifier(
                            columns = columns, minColumns = columns, maxColumns = columns,
                            selectionMode = rootSelectionMode, onColumnsChange = {}, onPinchStep = {},
                            onDragSelect = { anchor, current, start, _ ->
                                if (!busy && anchor in rootKeys.indices && current in rootKeys.indices) {
                                    rootSelected = rootDrag.select(rootKeys, rootSelected, anchor, current, start, true) { it }
                                }
                            },
                            flatIndexAt = { position ->
                                if (busy) null else {
                                    val info = gridState.layoutInfo
                                    val key = info.visibleItemsInfo.firstOrNull { tile ->
                                        gridCellContainsTouch(position.x, position.y, paddingPx, info.viewportStartOffset,
                                            tile.offset.x, tile.offset.y, tile.size.width, tile.size.height)
                                    }?.key?.toString()
                                    key?.let { rootKeys.indexOf(it).takeIf { i -> i >= 0 } }
                                }
                            },
                            hold = rootHold, gestureEpoch = rootKeys to busy,
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize().then(rootGesture),
                            contentPadding = PaddingValues(
                                start = Bloom.gutter, end = Bloom.gutter, top = Bloom.step + chromeInset,
                                bottom = galleryBottomInset(bottomDockVisible, prefs.settings.largeTouchTargets, prefs.settings.bottomBarLabels),
                            ),
                            verticalArrangement = Arrangement.spacedBy(Bloom.step),
                            horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                        ) {
                            for (section in youLayout.sections) when (section) {
                                YouSection.Shortcuts -> if (shelf == LibraryShelf.Semua) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "personal-header", contentType = "heading") {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(t("Shortcuts", "Pintasan"), Modifier.weight(1f).semantics { heading() },
                                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            TextButton(onClick = { customizeYou = true },
                                                modifier = Modifier.heightIn(min = Bloom.target)) {
                                                Text(t("Arrange", "Atur"))
                                            }
                                        }
                                    }
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "personal-shortcuts", contentType = "shortcut-grid") {
                                        val shortcutColumns = when {
                                            // Six shortcuts, one row, once each
                                            // tile stays >=150dp wide.
                                            maxWidth >= 980.dp -> 6
                                            maxWidth >= 700.dp -> 3
                                            maxWidth >= 340.dp && LocalDensity.current.fontScale <= 1.3f -> 2
                                            else -> 1
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                                            youLayout.shortcuts.chunked(shortcutColumns).forEach { row ->
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                                                ) {
                                                    row.forEach { shortcut ->
                                                        PersonalShortcut(
                                                            youShortcutTitle(shortcut),
                                                            youShortcutIcon(shortcut),
                                                            {
                                                                if (!rootSelectionMode) when (shortcut) {
                                                                    YouShortcut.Favorites -> onOpenFavorites()
                                                                    YouShortcut.Vault -> onOpenVault()
                                                                    YouShortcut.Archive -> onOpenArchive()
                                                                    YouShortcut.Trash -> onOpenTrash()
                                                                    YouShortcut.QuickReview -> openedUtility = "inbox"
                                                                    YouShortcut.Memories -> onOpenMemories()
                                                                }
                                                            },
                                                            Modifier.weight(1f),
                                                        )
                                                    }
                                                    repeat(shortcutColumns - row.size) {
                                                        Spacer(Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                YouSection.Collections -> {
                                    if (rootSelectionMode) item(span = { GridItemSpan(maxLineSpan) }, key = "collections-header") {
                                        Row(Modifier.fillMaxWidth().heightIn(min = Bloom.target), horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text(if (manualSelected.size >= 2 && !canMergeSelected)
                                                t("Only manual collections without exceptions can merge", "Hanya koleksi manual tanpa pengecualian dapat digabung")
                                                else t("Collection references only", "Hanya tautan koleksi"), Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall)
                                            IconButton(enabled = !busy && rootPinEnabled, onClick = {
                                                val pinned = !allSelectedPinned
                                                val manual = manualSelected.filter { it.pinned != pinned }
                                                val automatic = smartSelected.filter { it.pinned != pinned }
                                                persist(action = {
                                                    val regularOk = manual.isEmpty() || store.setPinnedSelected(manual, pinned)
                                                    val automaticOk = automatic.isEmpty() || organizeStore.setSmartPinnedSelected(automatic, pinned)
                                                    regularOk && automaticOk
                                                }, onSuccess = { rootSelected = emptySet() })
                                            }) {
                                                RayaIcon(R.drawable.ic_raya_push_pin_fill,
                                                    if (allSelectedPinned) t("Unpin collections", "Lepas sematan") else t("Pin collections", "Sematkan koleksi"),
                                                    tint = if (allSelectedPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                            }
                                            TextButton(onClick = { rootMerge = true; mergeTitle = "" }, enabled = canMergeSelected && !busy) {
                                                Text(t("Merge", "Gabungkan"))
                                            }
                                        }
                                    }
                                    if (!rootSelectionMode) item(span = { GridItemSpan(maxLineSpan) }, key = "collections-header", contentType = "heading") {
                                        Row(Modifier.fillMaxWidth().heightIn(min = Bloom.target),
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                if (shelf == LibraryShelf.Pintar) t("Smart albums", "Album pintar")
                                                else t("Collections", "Koleksi"),
                                                Modifier.weight(1f).semantics { heading() },
                                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            if (collectionKinds.size > 1 && shelf != LibraryShelf.Pintar) Box {
                                                IconButton(onClick = { categoryMenu = true }) {
                                                    RayaIcon(
                                                        R.drawable.ic_raya_funnel_simple_light,
                                                        if (activeCategory == null) t("Filter collections", "Saring koleksi")
                                                        else t("Filter: ${collectionKindLabel(activeCategory)}", "Filter: ${collectionKindLabel(activeCategory)}"),
                                                        tint = if (activeCategory != null) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                RayaDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                                                    RayaDropdownMenuItem(text = { Text(t("All collections", "Semua koleksi")) },
                                                        trailingIcon = if (activeCategory == null) ({ RayaIcon(R.drawable.ic_raya_check_regular, null) }) else null,
                                                        isSelected = activeCategory == null,
                                                        onClick = { categoryFilter = null; categoryMenu = false })
                                                    collectionKinds.forEach { kind ->
                                                        RayaDropdownMenuItem(text = { Text(collectionKindLabel(kind)) },
                                                            trailingIcon = if (activeCategory == kind) ({ RayaIcon(R.drawable.ic_raya_check_regular, null) }) else null,
                                                            isSelected = activeCategory == kind,
                                                            onClick = { categoryFilter = kind; categoryMenu = false })
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (showFavoriteTile) {
                                        item(key = "builtin-favorites", contentType = "collection") {
                                            RootCollectionTile(
                                                t("Favorites", "Favorit"),
                                                t("${favoriteItems.size} items", "${favoriteItems.size} item"),
                                                favoriteItems.firstOrNull(),
                                                selecting = false, checked = false,
                                                onSelect = {}, key = "builtin-favorites",
                                                pinned = true,
                                            ) { onOpenFavorites() }
                                        }
                                    }
                                    if (showAiTile) {
                                        item(key = "auto-ai", contentType = "collection") {
                                            AiCollectionTile(library) { shelf = LibraryShelf.Ai }
                                        }
                                    }
                                    if (activeCategory != null) item(span = { GridItemSpan(maxLineSpan) },
                                        key = "collection-filter", contentType = "heading") {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text(collectionKindLabel(activeCategory), Modifier.weight(1f),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary)
                                            TextButton(onClick = { categoryFilter = null }, enabled = !rootSelectionMode) { Text(t("Show all", "Tampilkan semua")) }
                                        }
                                    }
                                    if (noCollections) {
                                        item(
                                            span = { GridItemSpan(maxLineSpan) },
                                            key = "collections-empty",
                                            contentType = "empty",
                                        ) {
                                            EmptyState(
                                                title = if (shelf == LibraryShelf.Pintar && !prefs.settings.showSmartAlbums)
                                                    t("Smart albums are off", "Album pintar dimatikan")
                                                else if (shelf == LibraryShelf.Pintar)
                                                    t("No smart albums yet", "Belum ada album pintar")
                                                else t("No collections yet", "Belum ada koleksi"),
                                                message = "",
                                                icon = R.drawable.ic_raya_folder_light,
                                                compact = true,
                                                modifier = Modifier.fillMaxWidth().fillMaxHeight()
                                                    .heightIn(min = 150.dp),
                                                action = { createControl(true) },
                                            )
                                        }
                                    }
                                    if (cards == null && collections.isNotEmpty() && shelf != LibraryShelf.Pintar) {
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "collections-loading", contentType = "loading") {
                                            GalleryLoading(Modifier.fillMaxWidth().heightIn(min = 96.dp), t("Loading collections", "Memuat koleksi"))
                                        }
                                    }
                                    items(rootEntries, key = { it.key }, contentType = { "collection" }) { entry ->
                                        val card = entry.card
                                        val smartEntry = entry.smart
                                        if (card != null) {
                                            val count = t("${card.count} items", "${card.count} item")
                                            val linked = card.collection.folderKeys.isNotEmpty()
                                            RootCollectionTile(
                                                card.collection.name,
                                                count,
                                                card.cover?.takeIf { library.isNotEmpty() },
                                                rootSelectionMode, entry.key in rootSelected, ::selectRoot, entry.key,
                                                pinned = card.collection.pinned,
                                                badge = when {
                                                    card.collection.kind != CollectionKind.General ->
                                                        collectionKindLabel(card.collection.kind)
                                                    linked -> t("Linked album", "Album tertaut")
                                                    else -> null
                                                },
                                            ) {
                                                if (rootSelectionMode) toggleRoot(entry.key)
                                                else { selected = emptySet(); openId = card.collection.id }
                                            }
                                        } else if (smartEntry != null) {
                                            val revision = remember(smartEntry, visibleLibraryItems, itemMeta, libraryRevision, smartInsights) { Any() }
                                            val cover by produceState<PresentationSnapshot<MediaItem?>?>(null, revision) {
                                                value = withContext(Dispatchers.Default) {
                                                    PresentationSnapshot(revision, evalSmartAlbum(smartEntry.query, visibleLibraryItems, itemMeta, smartInsights).firstOrNull())
                                                }
                                            }
                                            RootCollectionTile(
                                                smartEntry.name, displaySmartRule(smartEntry.query),
                                                cover?.currentFor(revision),
                                                rootSelectionMode, entry.key in rootSelected, ::selectRoot, entry.key,
                                                pinned = smartEntry.pinned,
                                            ) {
                                                if (rootSelectionMode) toggleRoot(entry.key) else openSmartId = smartEntry.id
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                    }
                        },
                    )
                }
                open == null -> {
                    CollectionHeader(t("Collections", "Koleksi"), onBack = ::goBack)
                    GalleryLoading(Modifier.fillMaxSize(), t("Loading collection", "Memuat koleksi"))
                }
                picker != null -> {
                    CollectionHeader(t("Add to collection", "Tambah ke koleksi"), onBack = { if (!busy) goBack() })
                    CollectionPickerTabs(picker ?: Picker.Media, busy) { picker = it }
                    if (picker == Picker.Media && !libraryLoading && libraryReady && contents != null) {
                        val allAdded = remember(library, contents.directKeys) {
                            library.isNotEmpty() && contents.directKeys.size >= library.size &&
                                library.all { it.key in contents.directKeys }
                        }
                        if (allAdded || contents.linkedKeys.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = Bloom.gutter, vertical = Bloom.fine),
                                horizontalArrangement = Arrangement.spacedBy(Bloom.step),
                                verticalAlignment = Alignment.CenterVertically) {
                                RayaIcon(if (allAdded) R.drawable.ic_raya_check_regular else R.drawable.ic_raya_folder_light,
                                    null, Modifier.size(Bloom.smallIcon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (allAdded) t("All visible media is already added.", "Semua media yang tampil sudah ditambahkan.")
                                    else t("Included through an album", "Ikut melalui album"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        pickerScroll.SaveableStateProvider((picker ?: Picker.Media).name) {
                        if (contents == null || libraryLoading || !libraryReady) {
                            GalleryLoading(Modifier.fillMaxSize(), t("Loading library", "Memuat galeri"))
                        } else when (picker) {
                            Picker.Folders -> CollectionFolderPicker(
                                contents.albums, open.folderKeys, draft.albums, busy,
                            ) { album -> if (liveLibraryMatches()) setDraft(vm.collectionSelection.value.toggleAlbum(album)) }
                            else -> {
                                val alreadyAdded = contents.directKeys
                                val fromAlbum = contents.linkedKeys
                                val gridItems = library
                                val dragSession = remember(gridItems, alreadyAdded) { RangeSelectionSession() }
                                fun toggleItem(item: MediaItem) {
                                    if (!busy && liveLibraryMatches() && item.key !in alreadyAdded) setDraft(vm.collectionSelection.value.toggleMedia(item.key))
                                }
                                MediaGrid(
                                    items = gridItems,
                                    sharedOpenEnabled = false,
                                    columns = prefs.columns,
                                    grouped = false,
                                    onColumnsChange = vm::setColumns,
                                    favorites = prefs.favorites,
                                    settings = prefs.settings,
                                    selected = draft.media,
                                    selectionMode = true,
                                    collectionAdded = alreadyAdded,
                                    collectionLinked = fromAlbum,
                                    onOpen = ::toggleItem,
                                    onToggleSelect = ::toggleItem,
                                    onStartSelection = { if (it.key !in alreadyAdded && it.key !in draft.media) toggleItem(it) },
                                    onDragSelect = { anchor, current, start, forceAdd ->
                                        if (!busy && liveLibraryMatches() && anchor in gridItems.indices && current in gridItems.indices) {
                                            val draftNow = vm.collectionSelection.value
                                            setDraft(draftNow.copy(media = dragSession.select(
                                                gridItems, draftNow.media, anchor, current, start, forceAdd, alreadyAdded,
                                                keyOf = MediaItem::key,
                                            )))
                                        }
                                    },
                                    interactionEnabled = !busy,
                                    modifier = Modifier.fillMaxSize(),
                                    emptyContent = { EmptyState(
                                        t("No visible photos or videos", "Tidak ada foto atau video yang tampil"),
                                        if (partialMediaAccess) t("Only media you allow can be added.", "Hanya media yang diizinkan bisa ditambahkan.") else "",
                                        icon = R.drawable.ic_photo,
                                    ) },
                                )
                            }
                        }
                        }
                    }
                    Surface(tonalElevation = 2.dp) {
                        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(collectionSelectionCount(draft), Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                enabled = draft.isNotEmpty && contents != null && libraryReady && !libraryLoading && !reviewingScope && !busy,
                                onClick = {
                                    val selection = vm.collectionSelection.value
                                    var rejected = false
                                    persist(action = {
                                        if (!liveLibraryMatches()) {
                                            rejected = true
                                            return@persist false
                                        }
                                        val batch = withContext(Dispatchers.Default) { library.filter { it.key in selection.media } }
                                        if (!liveLibraryMatches()) {
                                            rejected = true
                                            return@persist false
                                        }
                                        val visibleAlbums = contents?.albums.orEmpty().mapTo(HashSet()) { it.key }
                                        if (batch.size != selection.media.size || !visibleAlbums.containsAll(selection.albums)) {
                                            setDraft(CollectionSelection(
                                                batch.mapTo(HashSet()) { it.key }, selection.albums.intersect(visibleAlbums),
                                            ))
                                            rejected = true
                                            return@persist false
                                        }
                                        store.addReferences(open.id, batch, selection.albums)
                                    }, onFailure = {
                                        feedback(if (rejected)
                                            t("Some selections disappeared. Review what’s left.", "Sebagian pilihan tidak tersedia. Periksa sisanya.")
                                        else t("No changes saved.", "Tidak ada perubahan tersimpan."))
                                    }) {
                                        picker = null
                                        setDraft(CollectionSelection())
                                        feedback(t("Added to collection.", "Ditambahkan ke koleksi."))
                                    }
                                },
                            ) {
                                RayaIcon(R.drawable.ic_raya_check_regular, null, Modifier.size(18.dp))
                                Text(t("Add", "Tambahkan"), Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                else -> {
                    val workspace = contents?.workspace
                    val gridItems = when {
                        openedFolder != null -> workspace?.byAlbum?.get(openedFolder).orEmpty()
                        merged -> members
                        else -> workspace?.direct.orEmpty()
                    }
                    val positionsByKey = remember(gridItems) { gridItems.withIndex().associate { (index, row) -> row.key to index } }
                    val visibleKeys = positionsByKey.keys
                    LaunchedEffect(contentRevision, visibleKeys) {
                        if (contents != null) selected = selected.intersect(visibleKeys)
                    }
                    val currentVisibleSelected = remember(selected, visibleKeys) { selected.intersect(visibleKeys) }
                    val selectedMedia = remember(gridItems, currentVisibleSelected) {
                        when {
                            currentVisibleSelected.isEmpty() -> emptyList()
                            currentVisibleSelected.size <= gridItems.size / 8 ->
                                currentVisibleSelected.mapNotNull(positionsByKey::get).sorted().map(gridItems::get)
                            else -> gridItems.filter { it.key in currentVisibleSelected }
                        }
                    }
                    fun currentSelection(): List<MediaItem> =
                        selectedMedia.takeIf {
                            !busy && liveLibraryMatches() && selected == currentVisibleSelected
                        }.orEmpty()
                    var deleteReview by remember(contentRevision, merged, openedFolder) {
                        mutableStateOf<List<MediaItem>?>(null)
                    }
                    val onDeleteResult: (Boolean) -> Unit = { complete ->
                        if (complete) selected = emptySet()
                        vm.reload()
                    }
                    val authorizeDelete: (List<MediaItem>) -> Boolean = { batch ->
                        val allowed = currentSelection().toHashSet()
                        batch.isNotEmpty() && batch.all { it in allowed }
                    }
                    val deleteItems = rememberGalleryDeletion(
                        "gallery-delete-collections",
                        prefs.settings.copy(deleteBehavior = com.limaraya.raya.data.DeleteBehavior.AndroidTrash, confirmMoveToTrash = true),
                        onDeleteResult, authorize = authorizeDelete)
                    val deleteForever = rememberGalleryDeletion("gallery-delete-collections-permanent", prefs.settings, onDeleteResult,
                        forcePermanent = true, authorize = authorizeDelete)
                    deleteReview?.let { reviewed ->
                        val matches = reviewed.isNotEmpty() && reviewed == currentSelection()
                        RayaAlertDialog(
                            onDismissRequest = { deleteReview = null },
                            title = { Text(t("Delete selected original files?", "Hapus file asli terpilih?")) },
                            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(t(
                                    "${reviewed.size} selected originals may appear in other collections and albums.",
                                    "${reviewed.size} file asli terpilih mungkin juga ada di koleksi dan album lain.",
                                ) + "\n\n" + reviewed.take(4).joinToString("\n") { it.name } +
                                    if (reviewed.size > 4) "\n…" else "")
                                TextButton(enabled = matches, onClick = {
                                    val verified = currentSelection()
                                    deleteReview = null
                                    if (verified == reviewed) deleteForever(verified)
                                }) { Text(t("Delete permanently…", "Hapus permanen…"), color = MaterialTheme.colorScheme.error) }
                            } },
                            confirmButton = { TextButton(enabled = matches, onClick = {
                                val verified = currentSelection()
                                deleteReview = null
                                if (verified == reviewed) deleteItems(verified)
                            }) { Text(t("Move to Trash", "Pindah ke Sampah")) } },
                            dismissButton = { TextButton(onClick = { deleteReview = null }) { Text(t("Cancel", "Batal")) } },
                        )
                    }
                    DetailOverlayBar(
                        onBack = ::goBack,
                        modifier = Modifier.padding(bottom = 2.dp),
                        heroState = heroState,
                    ) {
                        when {
                            currentVisibleSelected.isNotEmpty() -> {
                                var more by remember { mutableStateOf(false) }
                                Box {
                                    ChromeCircleButton(
                                        icon = R.drawable.ic_raya_dots_three_light,
                                        contentDescription = t("Selected media actions", "Aksi foto terpilih"),
                                        onClick = { more = true }, enabled = !busy,
                                    )
                                    RayaDropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                                        favoriteSelectionActions(
                                            selectionMembership(currentVisibleSelected, prefs.favorites),
                                        ) { favorite ->
                                            val batch = currentSelection()
                                            if (batch.isNotEmpty()) { vm.setFavoritesFor(batch, favorite); selected = emptySet() }
                                        }.forEach { action ->
                                            RayaDropdownMenuItem(
                                                text = { Text(action.label) },
                                                leadingIcon = { RayaIcon(action.icon, null) },
                                                onClick = { more = false; action.onClick() },
                                            )
                                        }
                                        if (selectedMedia.all(::frameworkCanManageMedia)) RayaDropdownMenuItem(
                                            text = { Text(t("Delete selected original files", "Hapus file asli terpilih")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
                                            onClick = {
                                                more = false
                                                currentSelection().takeIf { it.isNotEmpty() }?.let { deleteReview = it }
                                            },
                                        )
                                        if (selectedMedia.size == 1) {
                                            // Di dalam album tertaut, sampul yang
                                            // diganti adalah sampul folder itu
                                            // (skema album folder), bukan koleksi.
                                            val folder = openedFolder
                                            val alreadyCover = if (folder != null) {
                                                albumCovers[folderCoverOwner(folder)]?.refKey ==
                                                    collectionMediaRef(selectedMedia.single()).key
                                            } else {
                                                collectionMediaRef(selectedMedia.single()).key ==
                                                    open.preferredCoverKey
                                            }
                                            if (!alreadyCover) RayaDropdownMenuItem(
                                                text = { Text(
                                                    if (folder != null) t("Use as album cover", "Jadikan sampul album")
                                                    else t("Use as collection cover", "Jadikan sampul koleksi"),
                                                ) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                                                onClick = {
                                                    more = false
                                                    currentSelection().singleOrNull()?.let { photo ->
                                                        if (folder != null) {
                                                            persist({
                                                                albumCoverStore.setCover(
                                                                    folderCoverOwner(folder), photo, gridItems,
                                                                )
                                                            }) { selected = emptySet() }
                                                        } else {
                                                            persist({ store.setCover(open.id, photo) }) {
                                                                selected = emptySet()
                                                            }
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Share", "Bagikan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_raya_share_network_regular, null) },
                                            onClick = { more = false; currentSelection().takeIf { it.isNotEmpty() }?.let { shareItems = PresentationSnapshot(libraryRevision, it) } },
                                        )
                                        if (canCurate(selectedMedia)) RayaDropdownMenuItem(
                                            text = { Text(t("Curate a shortlist", "Kurasi pilihan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_done_all, null) },
                                            onClick = {
                                                more = false
                                                currentSelection().takeIf(::canCurate)?.let { curationItems = open to it }
                                            },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Export keepsake ZIP", "Ekspor paket kenangan ZIP")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_archive, null) },
                                            onClick = {
                                                more = false
                                                currentSelection().takeIf { it.isNotEmpty() }?.let { batch ->
                                                    packageItems = open to batch
                                                }
                                            },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Archive", "Arsipkan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_archive, null) },
                                            onClick = {
                                                more = false
                                                currentSelection().takeIf { it.isNotEmpty() }?.let {
                                                    vm.setArchivedFor(it, archived = true)
                                                    selected = emptySet()
                                                }
                                            },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Select all visible", "Pilih semua yang tampil")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_done_all, null) },
                                            onClick = { more = false; if (liveLibraryMatches()) selected = visibleKeys },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Slideshow", "Slideshow")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                                            onClick = {
                                                more = false
                                                currentSelection().takeIf { it.isNotEmpty() }?.let { selected = emptySet(); onOpenSlideshow(it) }
                                            },
                                        )
                                        if (onPresent != null) RayaDropdownMenuItem(
                                            text = { Text(t("Show selected", "Tunjukkan pilihan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                                            onClick = { more = false; currentSelection().takeIf { it.isNotEmpty() }?.let { selected = emptySet(); onPresent(it) } },
                                        )
                                        if (onCreateStory != null && canCreateStory(selectedMedia)) RayaDropdownMenuItem(
                                            text = { Text(t("Create from moments", "Berkarya dari momen")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_dashboard, null) },
                                            onClick = { more = false; currentSelection().takeIf { it.isNotEmpty() }?.let { selected = emptySet(); onCreateStory(it) } },
                                        )
                                        if (onOpenCollage != null && selectedMedia.any { !it.isVideo }) {
                                            RayaDropdownMenuItem(
                                                text = { Text(t("Collage", "Kolase")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_dashboard, null) },
                                                onClick = {
                                                    more = false
                                                    currentSelection().filterNot(MediaItem::isVideo).takeIf { it.isNotEmpty() }
                                                        ?.let { selected = emptySet(); onOpenCollage(it) }
                                                },
                                            )
                                        }
                                        if (onCompare != null && canComparePhotos(selectedMedia)) {
                                            RayaDropdownMenuItem(
                                                text = { Text(t("Compare photos", "Bandingkan foto")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                                                onClick = { more = false; currentSelection().takeIf(::canComparePhotos)?.let(onCompare) },
                                            )
                                        }
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Move or save", "Pindah atau simpan")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_native_move, null) },
                                            onClick = {
                                                more = false
                                                if (liveLibraryMatches()) gridItems.filter { it.key in currentVisibleSelected }.takeIf { it.isNotEmpty() }?.let { onTransfer(it, open.id) }
                                            },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Add tags", "Tambah tag")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_raya_pencil_simple_light, null) },
                                            onClick = {
                                                more = false
                                                if (liveLibraryMatches()) gridItems.filter { it.key in currentVisibleSelected }
                                                    .takeIf { it.isNotEmpty() }?.let { tagItems = it }
                                            },
                                        )
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Batch file edits", "Edit file sekaligus")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_native_edit, null) },
                                            onClick = {
                                                more = false
                                                if (liveLibraryMatches()) gridItems.filter { it.key in currentVisibleSelected }
                                                    .takeIf { it.isNotEmpty() }?.let { fileEditItems = it }
                                            },
                                        )
                                        if (gridItems.any { it.key in currentVisibleSelected && !it.isVideo && !it.isGif }) {
                                            RayaDropdownMenuItem(
                                                text = { Text(t("Remove metadata", "Bersihkan metadata")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_shield, null) },
                                                onClick = {
                                                    more = false
                                                    if (liveLibraryMatches()) gridItems.filter { it.key in currentVisibleSelected }.takeIf { it.isNotEmpty() }?.let(onMetadataCopies)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            openedFolder != null -> {
                                DetailGlassPill(
                                    t("Unlink album", "Lepas album"),
                                    onClick = { detachAlbum = openedFolder }, enabled = !busy,
                                )
                                var folderMenu by remember(openedFolder) { mutableStateOf(false) }
                                Box {
                                    ChromeCircleButton(
                                        icon = R.drawable.ic_raya_dots_three_light,
                                        contentDescription = t("Album options", "Opsi album"),
                                        onClick = { folderMenu = true }, enabled = !busy,
                                    )
                                    RayaDropdownMenu(
                                        expanded = folderMenu,
                                        onDismissRequest = { folderMenu = false },
                                    ) {
                                        RayaDropdownMenuItem(
                                            text = { Text(t("Choose cover…", "Pilih sampul…")) },
                                            leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                                            onClick = { folderMenu = false; pickingCover = true },
                                        )
                                        if (folderCoverOwner(openedFolder) in albumCovers) {
                                            RayaDropdownMenuItem(
                                                text = { Text(t("Automatic cover", "Sampul otomatis")) },
                                                leadingIcon = { RayaIcon(R.drawable.ic_raya_image_regular, null) },
                                                onClick = {
                                                    folderMenu = false
                                                    val owner = folderCoverOwner(openedFolder)
                                                    persist({ albumCoverStore.clearCover(owner) }) {}
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            editing -> DetailGlassPill(
                                t("Done", "Selesai"),
                                onClick = { editing = false }, enabled = !busy,
                            )
                            else -> CollectionActions(
                                onEdit = { editing = true },
                                onAddMedia = { beginPick(Picker.Media) },
                                onDetails = { naming = true },
                                onPresent = if (onPresent != null && members.isNotEmpty()) {
                                    { if (liveLibraryMatches()) onPresent(members) }
                                } else null,
                                onCreate = if (onCreateStory != null && canCreateStory(members)) {
                                    { if (liveLibraryMatches()) onCreateStory(members) }
                                } else null,
                                onPickCover = if (members.isNotEmpty()) {
                                    { pickingCover = true }
                                } else null,
                                onResetCover = if (open.coverChoice != null) {
                                    { persist({ store.setCover(open.id, null) }) {} }
                                } else null,
                                onDelete = { deleting = true },
                            )
                        }
                    }
                    if (openedFolder == null) {
                        CollectionViewTabs(merged) { merged = it; selected = emptySet() }
                        CollectionRelinkAction(collection = open, library = library, fullLibrary = items,
                            loading = libraryLoading || !libraryReady, modifier = Modifier.padding(horizontal = 16.dp))
                        if (!merged && workspace != null) {
                            LinkedAlbumShelf(workspace.byAlbum, albumCovers, editing, onUnlink = { detachAlbum = it }) { folder ->
                                selected = emptySet()
                                folderVolume = folder.volume
                                folderPath = folder.relativePath
                            }
                            if (gridItems.isNotEmpty()) CollectionSection(
                                t("Selected photos & videos", "Foto & video pilihan"), gridItems.size)
                        }
                    }
                    if (editing && gridItems.isNotEmpty()) {
                        Text(t("Tap photos or videos to select them.", "Ketuk foto atau video untuk memilih."),
                            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    val dragSession = remember(merged, openedFolder, contentRevision) { RangeSelectionSession() }
                    // Hero di-cache: tidak memindai anggota tiap frame scroll.
                    val heroCover = remember(open.coverChoice, openedFolder, gridItems, members, albumCovers) {
                        if (openedFolder != null) {
                            resolveFolderCover(openedFolder, gridItems, albumCovers)
                        } else {
                            resolveMediaCover(open.coverChoice, members)
                        }
                    }
                    if (contents == null) GalleryLoading(Modifier.weight(1f).fillMaxWidth(),
                        t("Loading photos", "Memuat foto")) else key(merged, openedFolder) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            MediaGrid(
                        items = gridItems,
                        columns = prefs.columns,
                        grouped = false,
                        onColumnsChange = vm::setColumns,
                        favorites = prefs.favorites,
                        settings = prefs.settings,
                        selected = currentVisibleSelected,
                        selectionMode = editing || currentVisibleSelected.isNotEmpty(),
                        interactionScope = contentRevision,
                        interactionEnabled = !busy && libraryReady,
                        onOpen = { if (liveLibraryMatches()) onOpenViewer(gridItems, it) },
                        onToggleSelect = { if (!busy && liveLibraryMatches()) selected = selected.toggle(it.key) },
                        onStartSelection = { if (!busy && liveLibraryMatches()) selected = selected + it.key },
                        onDragSelect = { anchor, current, start, forceAdd ->
                            if (!busy && liveLibraryMatches() && anchor in gridItems.indices && current in gridItems.indices) {
                                selected = dragSession.select(gridItems, selected, anchor, current, start, forceAdd,
                                    keyOf = MediaItem::key)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        headerContent = {
                            val heroItems = if (openedFolder != null) gridItems else members
                            // Hero = kartu daftar: koleksi manual memakai
                            // pilihannya, folder tertaut sampul foldernya.
                            val cover = heroCover
                            DetailHero(
                                title = if (openedFolder != null)
                                    openedFolder.relativePath.substringAfterLast('/') else open.name,
                                kindLabel = if (openedFolder != null) t("Album", "Album")
                                    else if (open.kind == CollectionKind.General)
                                        t("Collection", "Koleksi") else collectionKindLabel(open.kind),
                                items = heroItems,
                                cover = cover,
                                description = if (openedFolder == null) open.description else "",
                                state = heroState,
                                onItemClick = if (currentVisibleSelected.isEmpty() && !editing) {
                                    { item ->
                                        if (liveLibraryMatches()) onOpenViewer(heroItems, item)
                                    }
                                } else null,
                            )
                        },
                        onHeaderScrollPx = heroState::onScroll,
                        contentPadding = PaddingValues(start = 3.dp, end = 3.dp, bottom = 110.dp),
                        returnKey = vm.pendingReturnKey,
                        onReturnConsumed = { vm.pendingReturnKey = null },
                        emptyContent = {
                            Box(Modifier.fillMaxSize()) {
                                EmptyState(
                                    title = when {
                                        openedFolder != null -> t("No visible media in this album", "Tidak ada media yang terlihat di album ini")
                                        members.isNotEmpty() -> t("No individually added photos or videos", "Belum ada foto atau video pilihan")
                                        else -> t("Collection is empty", "Koleksi masih kosong")
                                    },
                                    message = if (members.isEmpty() && openedFolder == null)
                                        t("Use + to add photos or whole albums.", "Pakai + untuk tambah foto atau album utuh.") else "",
                                    icon = R.drawable.ic_raya_folder_light,
                                )
                            }
                        },
                            )
                            RouteSelectionBar(
                                state = if (currentVisibleSelected.isEmpty()) null else SelectionBarState(
                                    count = currentVisibleSelected.size,
                                    onClose = { selected = emptySet() },
                                    currentItems = ::currentSelection,
                                    actions = listOf(
                                        SelectionAction(SelectionActionId.Bagikan, R.drawable.ic_raya_share_network_regular,
                                            t("Share", "Bagikan")) {
                                            currentSelection().takeIf { it.isNotEmpty() }?.let {
                                                shareItems = PresentationSnapshot(libraryRevision, it)
                                            }
                                        },
                                    ) + favoriteSelectionActions(selectionMembership(currentVisibleSelected, prefs.favorites)) { favorite ->
                                        currentSelection().takeIf { it.isNotEmpty() }?.let {
                                            vm.setFavoritesFor(it, favorite)
                                            selected = emptySet()
                                        }
                                    } + listOf(
                                        SelectionAction(SelectionActionId.Hapus, R.drawable.ic_raya_x_regular,
                                            t("Remove from collection", "Keluarkan dari koleksi")) {
                                            if (currentSelection().isNotEmpty()) removing = true
                                        },
                                        SelectionAction(SelectionActionId.PilihSemua, R.drawable.ic_done_all,
                                            t("Select all", "Pilih semua")) {
                                            if (!busy && liveLibraryMatches()) selected = visibleKeys
                                        },
                                    ),
                                ),
                                hapticsEnabled = prefs.settings.haptics,
                                hapticIntensity = prefs.settings.hapticIntensity,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(snack, modifier = Modifier.align(Alignment.BottomCenter))
    }
    if (pickingCover && open != null) {
        val folder = openedFolder
        val pickerItems = if (folder != null) {
            contents?.workspace?.byAlbum?.get(folder).orEmpty()
        } else members
        if (pickerItems.isEmpty() || !liveLibraryMatches()) {
            LaunchedEffect(pickingCover, pickerItems.isEmpty()) { pickingCover = false }
        } else {
            AlbumCoverPickerSheet(
                title = folder?.relativePath?.substringAfterLast('/') ?: open.name,
                items = pickerItems,
                currentKey = if (folder != null) {
                    resolveFolderCover(folder, pickerItems, albumCovers)?.key
                } else {
                    resolveMediaCover(open.coverChoice, pickerItems)?.key
                },
                hasChoice = if (folder != null) {
                    folderCoverOwner(folder) in albumCovers
                } else open.coverChoice != null,
                onDismiss = { pickingCover = false },
                onPick = { item ->
                    pickingCover = false
                    if (liveLibraryMatches()) {
                        if (folder != null) {
                            persist({
                                albumCoverStore.setCover(folderCoverOwner(folder), item, pickerItems)
                            }) {}
                        } else {
                            persist({ store.setCover(open.id, item) }) {}
                        }
                    }
                },
                onAutomatic = {
                    pickingCover = false
                    if (folder != null) {
                        persist({ albumCoverStore.clearCover(folderCoverOwner(folder)) }) {}
                    } else {
                        persist({ store.setCover(open.id, null) }) {}
                    }
                },
            )
        }
    }
    // Sharing collection members is read-only and closes when their library
    // revision changes, rather than retaining a newly hidden/removed item.
    LaunchedEffect(libraryRevision) { shareItems = null }
    shareItems?.currentFor(libraryRevision)?.let { batch ->
        ShareSheet(items = batch, defaultMode = prefs.shareMode, settings = prefs.settings,
            onDismiss = { shareItems = null }, onShared = { selected = emptySet() })
    }
    fileEditItems?.let { batch ->
        BatchFileEditDialog(vm, batch, onDismiss = { fileEditItems = null },
            onApplied = { fileEditItems = null; selected = emptySet() },
            reopenOwner = "batch-file-date-collections")
    }
    tagItems?.let { batch ->
        BatchTagDialog(vm, batch, onDismiss = { tagItems = null }, onApplied = { tagItems = null; selected = emptySet() })
    }
    (packageItems ?: curationItems)?.let { (source, batch) ->
        // Keep the SAF launcher/request alive across ON_RESUME permission review.
        // A projection revision can change on refresh without changing any selected
        // media. Revalidate exact current MediaItem rows and collection membership.
        val scopeReady = !reviewingScope && !libraryLoading && liveLibraryMatches() &&
            (open == null || contents != null)
        val expectedKeys = remember(batch) { batch.mapTo(HashSet()) { it.key } }
        val currentRowsMatch = remember(members, batch, scopeReady) {
            if (!scopeReady) false else {
                val currentRows = members.asSequence().filter { it.key in expectedKeys }.associateBy { it.key }
                batch.all { currentRows[it.key] == it }
            }
        }
        val validSource = {
            scopeReady && liveLibraryMatches() && open == source &&
                currentRowsMatch && selected == expectedKeys
        }
        if (packageItems != null) CollectionPackageDialog(
            collection = source, selectedMedia = batch, itemMeta = itemMeta, settings = prefs.settings,
            sourceReady = scopeReady, sourceStillCurrent = validSource,
            onDismiss = { packageItems = null },
        ) else CollectionCurationDialog(
            collection = source, selectedMedia = batch, existingNames = collections.map { it.name },
            sourceReady = scopeReady, sourceStillCurrent = validSource,
            onCreated = { id ->
                curationItems = null
                selected = emptySet()
                openId = id
                folderVolume = null
                folderPath = null
                editing = false
                merged = true
            },
            onDismiss = { curationItems = null },
        )
    }

    // Cadangan + pairing bukan urusan tab Kamu (fokus koleksi):
    // rumahnya Pengaturan -> Perangkat & cadangan.
    when (openedUtility) {
        "ai" -> AiCollectionsSheet(vm, library, onDismiss = { openedUtility = null }, onOpen = { items, item ->
            openedUtility = null
            onOpenViewer(items, item)
        })
        "inbox" -> GalleryInboxSheet(library, onDismiss = { openedUtility = null }, onOpen = { items, item ->
            openedUtility = null
            onOpenViewer(items, item)
        }, onOrganize = { batch ->
            openedUtility = null
            onInboxOrganize(batch)
        })
    }

    smart?.let { entry ->
        SmartAlbumContents(vm, entry, visibleLibraryItems, itemMeta,
            onDismiss = { openSmartId = null },
            onEdit = { smartDraft = entry },
            onDelete = { deleteSmartId = entry.id },
            onOpen = { results, item -> openSmartId = null; onOpenViewer(results, item) },
            onSlideshow = { results -> openSmartId = null; onOpenSlideshow(results) },
            onCollage = onOpenCollage?.let { callback -> { results -> openSmartId = null; callback(results) } },
            onCompare = onCompare?.let { callback -> { results -> openSmartId = null; callback(results) } })
    }
    smartDraft?.let { draft ->
        key(draft.id) {
            SmartAlbumEditor(draft, smartAlbums.any { it.id == draft.id }, visibleLibraryItems, itemMeta,
                onDismiss = { smartDraft = null }, onSave = { vm.saveSmartAlbum(it); smartDraft = null })
        }
    }
    deletingSmart?.let { entry ->
        CollectionDeleteDialog(
            name = entry.name,
            items = reviewItems.orEmpty(),
            allowTrashContents = prefs.settings.deleteBehavior != DeleteBehavior.Permanent,
            accessesEntireLibrary = !partialMediaAccess && !libraryLoading && reviewItems != null,
            onDismiss = { deleteSmartId = null },
            onDeleteCollection = {
                if (openSmartId == entry.id) openSmartId = null
                deleteSmartId = null
                vm.deleteSmartAlbum(entry.id)
            },
            onMediaChanged = { vm.reload() },
        )
    }
    if (customizeYou) YouPersonalizationDialog(
        initial = youLayout,
        onDismiss = { customizeYou = false },
        onApply = { next ->
            layoutStore.write(next)
            youLayout = next
            customizeYou = false
        },
    )
    if (rootDelete) RayaAlertDialog(
        onDismissRequest = { if (!busy) rootDelete = false },
        title = { Text(t("Remove selected collections?", "Hapus koleksi terpilih?")) },
        text = { Text(t("Only collection links and automatic rules are removed. No photos, videos or folders are deleted.",
            "Hanya tautan koleksi dan aturan otomatis yang dihapus. Foto, video dan folder tetap utuh.")) },
        confirmButton = {
            TextButton(enabled = !busy && rootSelected.isNotEmpty(), onClick = {
                val manual = manualSelected
                val automatic = smartSelected
                persist(action = {
                    val regularOk = manual.isEmpty() || store.deleteSelected(manual)
                    val automaticOk = automatic.isEmpty() || organizeStore.deleteSmartAlbumsSelected(automatic)
                    if (!regularOk || !automaticOk) {
                        feedback(t("Some collections could not be removed. Review the remaining selection.",
                            "Sebagian koleksi gagal dihapus. Tinjau pilihan yang tersisa."))
                    }
                    regularOk && automaticOk
                }, onFailure = { rootDelete = false }, onSuccess = {
                    rootSelected = emptySet(); rootDelete = false
                })
            }) { Text(t("Remove", "Hapus")) }
        },
        dismissButton = { TextButton(onClick = { rootDelete = false }, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
    if (rootMerge && canMergeSelected) RayaAlertDialog(
        onDismissRequest = { if (!busy) rootMerge = false },
        title = { Text(t("Merge into new collection", "Gabung ke koleksi baru")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                Text(t("Selected collections stay as they are. Duplicate references are combined.",
                    "Koleksi asal tetap utuh. Tautan yang sama disatukan."))
                OutlinedTextField(mergeTitle, { mergeTitle = it }, singleLine = true, enabled = !busy,
                    label = { Text(t("Collection name", "Nama koleksi")) })
            }
        },
        confirmButton = {
            val title = normalizedCollectionName(mergeTitle)
            TextButton(enabled = !busy && title != null && collections.none { it.name.equals(title, true) },
                onClick = {
                    val snapshot = manualSelected
                    title?.let { name ->
                        persist({ store.mergeSelected(snapshot, name)?.let { openId = it; true } ?: false }) {
                            rootMerge = false; rootSelected = emptySet()
                        }
                    }
                }) { Text(t("Create", "Buat")) }
        },
        dismissButton = { TextButton(onClick = { rootMerge = false }, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
    if (naming) CollectionNameDialog(
        collection = open,
        otherTitles = collections.filter { it.id != open?.id }.map { it.name },
        busy = busy,
        onDismiss = { naming = false },
        onSave = { title, note, kind ->
            persist(
                action = {
                    if (open != null) store.updateDetails(open.id, title, note, kind)
                    else store.create(title, note, kind)?.let { openId = it; true } ?: false
                },
                onSuccess = {
                    naming = false
                    if (open == null) beginPick(Picker.Media)
                },
            )
        },
    )
    if (open != null && deleting) CollectionDeleteDialog(
        name = open.name,
        items = members,
        allowTrashContents = prefs.settings.deleteBehavior != DeleteBehavior.Permanent,
        accessesEntireLibrary = !partialMediaAccess && !libraryLoading && contents != null,
        onDismiss = { if (!busy) deleting = false },
        onDeleteCollection = {
            persist({ store.delete(open.id) }) {
                deleting = false
                openId = null
            }
        },
        onMediaChanged = { vm.reload() },
    )
    val removingOnlyDirect = openedFolder == null && !merged
    if (open != null && removing) RayaAlertDialog(
        onDismissRequest = { if (!busy) removing = false },
        title = { Text(t("Remove from collection?", "Keluarkan dari koleksi?")) },
        text = { Text(if (removingOnlyDirect)
            t("Removes the individual picks. Media from linked albums stays visible under Albums.",
                "Hanya pilihan satuan yang dilepas. Media dari album tertaut tetap terlihat di bagian Album.")
        else t("Selected items will be hidden in this collection even if their album is linked. The original files stay.",
            "Item terpilih disembunyikan di koleksi ini meski albumnya tertaut. File asli tetap ada.")) },
        confirmButton = { TextButton(onClick = {
            val batch = members.filter { it.key in selected }
            if (!liveLibraryMatches() || batch.isEmpty()) {
                removing = false
                feedback(t("Selection changed. Select the items again.", "Pilihan berubah. Pilih ulang itemnya."))
                return@TextButton
            }
            persist({
                if (removingOnlyDirect) store.removeDirectItems(open.id, batch) else store.removeItems(open.id, batch)
            }) {
                removing = false
                selected = emptySet()
            }
        }, enabled = !busy) { Text(t("Remove", "Keluarkan")) } },
        dismissButton = { TextButton(onClick = { removing = false }, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
    if (discardDraft) RayaAlertDialog(
        onDismissRequest = { discardDraft = false },
        title = { Text(t("Discard this selection?", "Buang pilihan ini?")) },
        confirmButton = { TextButton(onClick = {
            discardDraft = false
            setDraft(CollectionSelection())
            picker = null
        }) { Text(t("Discard", "Buang")) } },
        dismissButton = { TextButton(onClick = { discardDraft = false }) { Text(t("Keep choosing", "Lanjut pilih")) } },
    )
    val albumToUnlink = detachAlbum
    if (albumToUnlink != null && open != null) RayaAlertDialog(
        onDismissRequest = { if (!busy) detachAlbum = null },
        title = { Text(t("Unlink album?", "Lepas tautan album?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(albumToUnlink.relativePath.substringAfterLast('/'), style = MaterialTheme.typography.titleMedium)
                Text(t("The original album and any individually added media stay.", "Album asli dan foto atau video yang ditambahkan satuan tetap ada."))
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            persist({ store.removeFolders(open.id, setOf(albumToUnlink)) }) {
                detachAlbum = null
                if (openedFolder == albumToUnlink) { folderVolume = null; folderPath = null }
                selected = emptySet()
            }
        }) { Text(t("Unlink", "Lepas tautan")) } },
        dismissButton = { TextButton(enabled = !busy, onClick = { detachAlbum = null }) { Text(t("Cancel", "Batal")) } },
    )

}

private fun Set<String>.toggle(key: String): Set<String> = if (key in this) this - key else this + key

@Composable
private fun CollectionHeader(title: String, onBack: (() -> Unit)? = null, action: @Composable () -> Unit = {}) {
    // Anatomi sama dengan bar lain: back kiri, judul tengah, aksi kanan.
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Bloom.step),
    ) {
        Box(
            Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(title, modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp),
                fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
        if (onBack != null) Box(Modifier.align(Alignment.CenterStart)) {
            IconButton(onClick = onBack) { RayaIcon(R.drawable.ic_raya_arrow_left_regular, t("Back", "Kembali")) }
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) { action() }
    }
}

@Composable
private fun CollectionCreateAction(
    showLabel: Boolean = false,
    allowAutomatic: Boolean,
    onMenuVisibilityChanged: (Boolean) -> Unit,
    onRegular: () -> Unit,
    onSmart: (String, String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val visibilityCallback by rememberUpdatedState(onMenuVisibilityChanged)
    DisposableEffect(expanded) {
        visibilityCallback(expanded)
        onDispose { visibilityCallback(false) }
    }
    val create = { if (allowAutomatic) expanded = true else onRegular() }
    Box {
        if (showLabel) {
            RayaPrimaryButton(
                label = t("New collection", "Koleksi baru"),
                onClick = create,
                icon = R.drawable.ic_raya_plus_light,
            )
        } else {
            FilledTonalIconButton(onClick = create) {
                RayaIcon(R.drawable.ic_raya_plus_light, t("New collection", "Koleksi baru"))
            }
        }
        RayaDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RayaDropdownMenuItem(text = { Text(t("Regular collection", "Koleksi biasa")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_folder_light, null) },
                onClick = { expanded = false; onRegular() })
            RayaDropdownMenuItem(text = { Text(t("Smart album", "Album pintar")) },
                leadingIcon = { RayaIcon(R.drawable.raya_smart_album, null) },
                onClick = { expanded = false; onSmart("", "") })
            SmartAlbumTemplate.entries.forEach { template ->
                RayaDropdownMenuItem(text = { Text(template.title) },
                    leadingIcon = { RayaIcon(template.icon, null) },
                    onClick = { expanded = false; onSmart(template.title, template.query) })
            }
        }
    }
}

/**
 * Full labels at phone and accessibility font sizes. The strip distributes
 * spare width on large displays and scrolls only when its labels need it.
 */
@Composable
private fun LibraryShelfTabs(selected: LibraryShelf, onSelect: (LibraryShelf) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    // Rak Kamu = pill segmented kalav2, bukan underline ala media
    // sosial: track tonal, aktif pill Biru Rumah teks putih.
    Box(
        Modifier.fillMaxWidth().padding(horizontal = Bloom.compactGutter, vertical = Bloom.step)
            .clip(RoundedCornerShape(50))
            .rayaGlass(RoundedCornerShape(50), clarity = 0.2f)
            .padding(3.dp),
    ) {
        // Lebar item intrinsik dari teks terukur (tren segmented
        // kekinian): label panjang seperti "Collections" dapat ruang
        // lebih, label pendek tidak menimbun ruang. Lebar sama rata
        // kemarin memotong Collections jadi "Collecti" di POCO F6.
        // Font besar memperlebar item dan track mulai bergeser.
        val shelves = LibraryShelf.entries
        val measurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp, fontWeight = FontWeight.Bold,
        )
        val density = LocalDensity.current
        val itemWidths = shelves.map { shelf ->
            val textWidth = with(density) {
                measurer.measure(shelf.label, labelStyle).size.width.toDp()
            }
            maxOf(44.dp, textWidth + 22.dp)
        }
        Box(Modifier.horizontalScroll(scroll)) {
        // Pill aktif meluncur spring antar-rak, sama seperti dock.
        val motion = LocalMotionMode.current
        val selectedIndex = shelves.indexOf(selected).coerceAtLeast(0)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val physicalWidths = if (rtl) itemWidths.reversed() else itemWidths
        val physicalIndex = if (rtl) shelves.lastIndex - selectedIndex else selectedIndex
        val targetOffset = physicalWidths.take(physicalIndex)
            .fold(0.dp) { acc, w -> acc + w + Bloom.fine }
        val indicatorOffset by animateDpAsState(
            targetOffset,
            if (motion == MotionMode.Penuh) spring(dampingRatio = 0.84f, stiffness = 460f)
            else snap(),
            label = "shelfIndicatorOffset",
        )
        val indicatorWidth by animateDpAsState(
            itemWidths[selectedIndex],
            if (motion == MotionMode.Penuh) spring(dampingRatio = 0.84f, stiffness = 460f)
            else snap(),
            label = "shelfIndicatorWidth",
        )
        Box(
            Modifier.offset {
                    IntOffset(with(density) { indicatorOffset.roundToPx() }, 0)
                }
                .width(indicatorWidth).heightIn(min = Bloom.target)
                .clip(RoundedCornerShape(50))
                .background(colors.primary),
        )
        Row(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Bloom.fine),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        shelves.forEachIndexed { index, shelf ->
            val active = shelf == selected
            val bringIntoView = remember { BringIntoViewRequester() }
            LaunchedEffect(active) {
                if (active) bringIntoView.bringIntoView()
            }
            val shelfFg by animateColorAsState(
                if (active) colors.onPrimary else colors.onSurfaceVariant,
                motionEffectsSpec(LocalMotionMode.current), label = "shelfFg",
            )
            Box(
                Modifier.width(itemWidths[index]).heightIn(min = Bloom.target)
                    .bringIntoViewRequester(bringIntoView)
                    .clip(RoundedCornerShape(50))
                    .selectable(
                        selected = active,
                        role = Role.Tab,
                        onClick = { onSelect(shelf) },
                    )
                    .padding(horizontal = 6.dp, vertical = Bloom.step),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    shelf.label,
                    style = labelStyle,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = shelfFg,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        }
        }
    }
}

@Composable
private fun PersonalShortcut(
    title: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RayaCompactTile(title = title, icon = icon, onClick = onClick, modifier = modifier)
}

private fun youShortcutTitle(shortcut: YouShortcut): String = when (shortcut) {
    YouShortcut.Favorites -> t("Favorites", "Favorit")
    YouShortcut.Vault -> t("Vault", "Brankas")
    YouShortcut.Archive -> t("Archive", "Arsip")
    YouShortcut.Trash -> t("Trash", "Sampah")
    YouShortcut.QuickReview -> t("Quick review", "Tinjau cepat")
    YouShortcut.Memories -> t("Memories", "Kenangan")
}

private fun youShortcutIcon(shortcut: YouShortcut): Int = when (shortcut) {
    YouShortcut.Favorites -> R.drawable.ic_raya_heart_light
    YouShortcut.Vault -> R.drawable.ic_raya_lock_key_light
    YouShortcut.Archive -> R.drawable.ic_raya_folder_light
    YouShortcut.Trash -> R.drawable.ic_raya_trash_light
    YouShortcut.QuickReview -> R.drawable.ic_raya_check_square_light
    YouShortcut.Memories -> R.drawable.ic_raya_calendar_blank_regular
}

@Composable
private fun YouPersonalizationDialog(
    initial: YouPersonalization,
    onDismiss: () -> Unit,
    onApply: (YouPersonalization) -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    RayaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Customize You", "Atur tampilan Kamu")) },
        text = {
            Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Bloom.fine)) {
                Text(t("Layout", "Tata letak"), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    YouDensity.entries.forEach { value ->
                        RayaChoiceChip(
                            label = when (value) {
                                YouDensity.Large -> t("Large", "Besar")
                                YouDensity.Balanced -> t("Balanced", "Seimbang")
                                YouDensity.Compact -> t("Compact", "Ringkas")
                            },
                            selected = value == draft.density,
                            onClick = { draft = draft.copy(density = value) },
                        )
                    }
                }
                Text(t("Sizes adapt to your screen and text size.", "Ukuran menyesuaikan layar dan ukuran teks."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t("Sections", "Bagian"), Modifier.padding(top = Bloom.step), style = MaterialTheme.typography.labelLarge)
                val quick = t("Shortcuts", "Pintasan")
                val collections = t("Collections", "Koleksi")
                val manual = t("My collections first", "Koleksi saya dulu")
                val automatic = t("Smart albums first", "Album pintar dulu")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (draft.collectionsFirst) "$collections · $quick" else "$quick · $collections",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { draft = draft.copy(collectionsFirst = !draft.collectionsFirst) }) {
                        Text(t("Swap", "Tukar"))
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (draft.automaticFirst) "$automatic · $manual" else "$manual · $automatic",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { draft = draft.copy(automaticFirst = !draft.automaticFirst) }) {
                        Text(t("Swap", "Tukar"))
                    }
                }
                Text(t("Shortcut order", "Urutan pintasan"), Modifier.padding(top = Bloom.step),
                    style = MaterialTheme.typography.labelLarge)
                draft.shortcuts.forEachIndexed { index, shortcut ->
                    Row(Modifier.fillMaxWidth().heightIn(min = Bloom.target), verticalAlignment = Alignment.CenterVertically) {
                        RayaIcon(youShortcutIcon(shortcut), null, Modifier.size(Bloom.smallIcon))
                        Text(youShortcutTitle(shortcut), Modifier.weight(1f).padding(start = Bloom.step),
                            style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { draft = draft.moveShortcut(index, index - 1) }, enabled = index > 0) {
                            RayaIcon(R.drawable.ic_raya_caret_down_regular,
                                t("Move ${youShortcutTitle(shortcut)} up", "Naikkan ${youShortcutTitle(shortcut)}"),
                                Modifier.rotate(180f))
                        }
                        IconButton(onClick = { draft = draft.moveShortcut(index, index + 1) }, enabled = index < draft.shortcuts.lastIndex) {
                            RayaIcon(R.drawable.ic_raya_caret_down_regular,
                                t("Move ${youShortcutTitle(shortcut)} down", "Turunkan ${youShortcutTitle(shortcut)}"))
                        }
                    }
                }
                TextButton(onClick = { draft = YouPersonalization() }) { Text(t("Reset layout", "Reset tata letak")) }
            }
        },
        confirmButton = {
            RayaPrimaryButton(t("Apply", "Terapkan"), onClick = { onApply(draft) })
        },
        dismissButton = {
            RayaSecondaryButton(t("Cancel", "Batal"), onClick = onDismiss)
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RootCollectionTile(
    name: String, subtitle: String, cover: MediaItem?,
    selecting: Boolean, checked: Boolean, onSelect: (String) -> Unit, key: String, pinned: Boolean = false,
    badge: String? = null, onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxHeight().clip(shape).combinedClickable(
        role = Role.Button, onClick = onClick,
        onLongClickLabel = t("Select collection", "Pilih koleksi"), onLongClick = { onSelect(key) },
    ).semantics { if (selecting) selected = checked }) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.65f).clip(shape).background(colors.surfaceContainer),
            contentAlignment = Alignment.Center) {
            if (cover != null) MediaThumb(cover, modifier = Modifier.fillMaxSize(), contentDescription = null,
                cornerRadius = 0, showDurationBadge = false, animateGif = false)
            else RayaIcon(R.drawable.ic_raya_folder_light, null, Modifier.size(Bloom.icon), tint = colors.onSurfaceVariant)
            if (badge != null && !selecting) Surface(Modifier.align(Alignment.TopStart).padding(5.dp),
                shape = CircleShape, color = colors.primaryContainer) {
                Text(badge, Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onPrimaryContainer, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            if (pinned && !selecting) Surface(Modifier.align(Alignment.BottomStart).padding(5.dp),
                shape = shape, color = colors.primaryContainer) {
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    RayaIcon(R.drawable.ic_raya_push_pin_fill, t("Pinned", "Disematkan"), Modifier.size(15.dp),
                        tint = colors.onPrimaryContainer)
                }
            }
            if (selecting) {
                Surface(Modifier.align(Alignment.TopEnd).padding(5.dp), shape = shape,
                    color = colors.surface.copy(alpha = .92f)) {
                    Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(5.dp).size(20.dp))
                }
            }
        }
        RayaCardCaption(name, subtitle)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollectionTile(
    name: String,
    subtitle: String,
    cover: MediaItem?,
    onUnlink: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.clip(shape).combinedClickable(
            role = Role.Button, onClick = onClick,
            onLongClickLabel = if (onUnlink != null) t("Unlink album", "Lepas tautan album") else null,
            onLongClick = onUnlink,
        ),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.65f).clip(shape).background(colors.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) MediaThumb(
                cover, modifier = Modifier.fillMaxSize(), contentDescription = null,
                cornerRadius = 0, showDurationBadge = false, animateGif = false,
            ) else RayaIcon(R.drawable.ic_raya_folder_light, null, Modifier.size(Bloom.icon), tint = colors.onSurfaceVariant)
        }
        RayaCardCaption(name, subtitle)
    }
}

@Composable
private fun CollectionActions(
    onEdit: () -> Unit,
    onAddMedia: () -> Unit,
    onDetails: () -> Unit,
    onPresent: (() -> Unit)?,
    onCreate: (() -> Unit)?,
    onPickCover: (() -> Unit)?,
    onResetCover: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    ChromeCircleButton(
        icon = R.drawable.ic_raya_pencil_simple_light,
        contentDescription = t("Edit collection", "Edit koleksi"),
        onClick = onEdit,
    )
    var more by remember { mutableStateOf(false) }
    ChromeCircleButton(
        icon = R.drawable.raya_smart_add,
        contentDescription = t("Add to collection", "Tambah ke koleksi"),
        onClick = onAddMedia,
    )
    Box {
        ChromeCircleButton(
            icon = R.drawable.ic_raya_dots_three_light,
            contentDescription = t("Collection options", "Opsi koleksi"),
            onClick = { more = true },
        )
        RayaDropdownMenu(expanded = more, onDismissRequest = { more = false }) {
            RayaDropdownMenuItem(text = { Text(t("Collection details", "Detail koleksi")) },
                leadingIcon = { RayaIcon(R.drawable.ic_info, null) },
                onClick = { more = false; onDetails() })
            onPresent?.let { present -> RayaDropdownMenuItem(
                text = { Text(t("Show collection", "Tunjukkan koleksi")) },
                leadingIcon = { RayaIcon(R.drawable.ic_slideshow, null) },
                onClick = { more = false; present() },
            ) }
            onCreate?.let { create -> RayaDropdownMenuItem(
                text = { Text(t("Create from collection", "Berkarya dari koleksi")) },
                leadingIcon = { RayaIcon(R.drawable.ic_dashboard, null) },
                onClick = { more = false; create() },
            ) }
            onPickCover?.let { pick -> RayaDropdownMenuItem(
                text = { Text(t("Choose cover…", "Pilih sampul…")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_image_square_light, null) },
                onClick = { more = false; pick() },
            ) }
            if (onResetCover != null) RayaDropdownMenuItem(
                text = { Text(t("Automatic cover", "Sampul otomatis")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_arrow_clockwise_regular, null) },
                onClick = { more = false; onResetCover() },
            )
            RayaDropdownMenuItem(text = { Text(t("Delete collection", "Hapus koleksi")) },
                leadingIcon = { RayaIcon(R.drawable.ic_raya_trash_regular, null) },
                destructive = true,
                onClick = { more = false; onDelete() })
        }
    }
}

@Composable
private fun collectionSelectionCount(selection: CollectionSelection): String = buildList {
    if (selection.albums.isNotEmpty()) add(
        if (selection.albums.size == 1) t("1 album", "1 album") else t("${selection.albums.size} albums", "${selection.albums.size} album"),
    )
    if (selection.media.isNotEmpty()) add(
        if (selection.media.size == 1) t("1 photo or video", "1 foto atau video")
        else t("${selection.media.size} photos & videos", "${selection.media.size} foto & video"),
    )
}.joinToString(" · ").ifEmpty { t("Nothing selected", "Belum ada pilihan") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionViewTabs(merged: Boolean, onChange: (Boolean) -> Unit) {
    RayaSegmented(
        options = listOf(
            false to t("By section", "Per bagian"),
            true to t("All media", "Semua media"),
        ),
        selected = merged,
        onSelect = onChange,
        modifier = Modifier.padding(horizontal = Bloom.gutter),
    )
}

@Composable
private fun CollectionSection(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LinkedAlbumShelf(
    albums: Map<CollectionFolderKey, List<MediaItem>>,
    covers: Map<String, CoverChoice>,
    editing: Boolean,
    onUnlink: (CollectionFolderKey) -> Unit,
    onOpen: (CollectionFolderKey) -> Unit,
) {
    if (albums.isEmpty()) return
    val rows = remember(albums) { albums.entries.toList() }
    val duplicateNames = remember(rows) { rows.groupingBy { it.key.relativePath.substringAfterLast('/').lowercase() }.eachCount() }
    val shortWindow = LocalConfiguration.current.screenHeightDp < 420
    if (!shortWindow) CollectionSection(t("Albums", "Album"), rows.size)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rowItems(rows, key = { "${it.key.volume.length}:${it.key.volume}${it.key.relativePath}" }) { (folder, media) ->
            val name = folder.relativePath.substringAfterLast('/')
            if (shortWindow) {
                RayaChoiceChip(
                    label = if (editing) t("Unlink $name", "Lepas $name") else name,
                    selected = false,
                    onClick = { if (editing) onUnlink(folder) else onOpen(folder) },
                    modifier = Modifier.width(136.dp),
                    icon = R.drawable.ic_raya_folder_light,
                )
            } else Box(Modifier.width(140.dp)) {
                CollectionTile(name, when {
                    (duplicateNames[name.lowercase()] ?: 0) > 1 -> "${folder.relativePath} · ${folder.volume}"
                    media.size == 1 -> t("1 item", "1 berkas")
                    else -> t("${media.size} items", "${media.size} item")
                }, remember(folder, media, covers) {
                    resolveFolderCover(folder, media, covers)
                }, onUnlink = { onUnlink(folder) }) {
                    if (editing) onUnlink(folder) else onOpen(folder)
                }
                if (editing) Surface(
                    Modifier.align(Alignment.TopEnd).padding(4.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(t("Unlink", "Lepas"), Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectionPickerTabs(current: Picker, busy: Boolean, onPick: (Picker) -> Unit) {
    RayaSegmented(
        options = listOf(
            Picker.Media to t("Photos & video", "Foto & video"),
            Picker.Folders to t("Albums", "Album"),
        ),
        selected = current,
        onSelect = onPick,
        enabled = !busy,
        modifier = Modifier.padding(horizontal = Bloom.gutter),
    )
}

private fun albumTiles(
    library: List<MediaItem>,
    followed: Set<CollectionFolderKey>,
    albumCovers: Map<String, CoverChoice> = emptyMap(),
): List<CollectionAlbumTile> {
    val counts = HashMap<CollectionFolderKey, Int>()
    val covers = HashMap<CollectionFolderKey, MediaItem>()
    val chosen = HashMap<CollectionFolderKey, MediaItem>()
    followed.forEach { counts[it] = 0 }
    library.forEach { item ->
        collectionFolderKey(item)?.let { key ->
            counts[key] = (counts[key] ?: 0) + 1
            covers.putIfAbsent(key, item)
            val choice = albumCovers[folderCoverOwner(key)]
            if (choice != null && key !in chosen && choice.matches(item.coverIdentity())) {
                chosen[key] = item
            }
        }
    }
    return counts.map { (key, count) -> CollectionAlbumTile(key, count, chosen[key] ?: covers[key]) }
        .sortedWith(compareBy<CollectionAlbumTile>({ it.key !in followed }, { it.name.lowercase() }, { it.key.volume }, { it.key.relativePath }))
}

@Composable
private fun CollectionFolderPicker(
    folders: List<CollectionAlbumTile>,
    followed: Set<CollectionFolderKey>,
    draft: Set<CollectionFolderKey>,
    busy: Boolean,
    onToggle: (CollectionFolderKey) -> Unit,
) {
    val duplicateNames = remember(folders) {
        folders.groupingBy { it.name.lowercase() }.eachCount().filterValues { it > 1 }.keys
    }
    val thumbnailPx = with(LocalDensity.current) { 160.dp.roundToPx() }
    if (folders.isEmpty()) {
        EmptyState(t("No visible albums", "Tidak ada album yang tampil"), "", icon = R.drawable.ic_raya_folder_light)
    } else LazyVerticalGrid(
        columns = GridCells.Adaptive(132.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(if (folders.all { it.key in followed }) t("All visible albums are already linked.", "Semua album yang tampil sudah ditautkan.")
                else t("New photos in linked albums appear here too.", "Foto baru dalam album tertaut ikut muncul di sini."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(folders, key = { "${it.key.volume}:${it.key.relativePath}" }) { entry ->
            val added = entry.key in followed
            val marked = entry.key in draft
            val detail = if (entry.name.lowercase() in duplicateNames)
                "${entry.key.relativePath} · ${entry.key.volume}"
            else if (entry.count == 1) t("1 item", "1 berkas") else t("${entry.count} items", "${entry.count} item")
            TransferDestinationTile(
                name = entry.name,
                subtitle = if (added) t("Already added · $detail", "Sudah ditambahkan · $detail") else detail,
                cover = entry.cover,
                thumbnailPx = thumbnailPx,
                selected = marked,
                indicator = { Checkbox(marked || added, onCheckedChange = null, enabled = !busy && !added) },
                modifier = Modifier.toggleable(value = marked || added, enabled = !busy && !added, role = Role.Checkbox) {
                    onToggle(entry.key)
                },
            )
        }
    }
}

private data class CollectionAlbumTile(val key: CollectionFolderKey, val count: Int, val cover: MediaItem?) {
    val name: String get() = key.relativePath.substringAfterLast('/')
}

private fun collectionKindLabel(kind: CollectionKind): String = when (kind) {
    CollectionKind.General -> t("General", "Umum")
    CollectionKind.Chapter -> t("Life chapter", "Bab kehidupan")
    CollectionKind.Journey -> t("Journey", "Perjalanan")
    CollectionKind.Exhibition -> t("Exhibition", "Pameran")
    CollectionKind.Inspiration -> t("Inspiration", "Inspirasi")
    CollectionKind.People -> t("Loved ones", "Orang tersayang")
    CollectionKind.PhotoWalk -> t("Photo walk", "Jelajah foto")
}

@Composable
private fun CollectionNameDialog(
    collection: RayaCollection?,
    otherTitles: List<String>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, CollectionKind) -> Unit,
) {
    var value by rememberSaveable(collection?.id) { mutableStateOf(collection?.name.orEmpty()) }
    var description by rememberSaveable(collection?.id) { mutableStateOf(collection?.description.orEmpty()) }
    var kind by rememberSaveable(collection?.id) { mutableStateOf(collection?.kind ?: CollectionKind.General) }
    var kindMenu by remember { mutableStateOf(false) }
    val note = normalizedCollectionDescription(description)
    val title = normalizedCollectionName(value)
    val changed = collection == null || title != collection.name ||
        note != collection.description || kind != collection.kind
    val duplicate = title != null && otherTitles.any { it.equals(title, ignoreCase = true) }
    val invalid = title == null && value.isNotBlank()
    RayaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (collection == null) t("New collection", "Koleksi baru") else t("Collection details", "Detail koleksi")) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Bloom.step)) {
                OutlinedTextField(value, { if (it.length <= 64) value = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    enabled = !busy, isError = duplicate || invalid, label = { Text(t("Name", "Nama")) },
                    supportingText = when {
                        duplicate -> ({ Text(t("Name already in use", "Nama sudah dipakai")) })
                        invalid -> ({ Text(t("Name contains an unsupported character", "Nama berisi karakter yang tidak didukung")) })
                        else -> null
                    })
                OutlinedTextField(description, { if (it.length <= MAX_COLLECTION_DESCRIPTION) description = it },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4, enabled = !busy,
                    isError = note == null, label = { Text(t("Story (optional)", "Cerita (opsional)")) },
                    supportingText = if (note == null) ({ Text(t("Unsupported character", "Karakter tidak didukung")) }) else null)
                Box {
                    TextButton(onClick = { kindMenu = true }, enabled = !busy) {
                        Text(t("Category: ${collectionKindLabel(kind)}", "Kategori: ${collectionKindLabel(kind)}"))
                    }
                    RayaDropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                        CollectionKind.entries.forEach { option ->
                            RayaDropdownMenuItem(text = { Text(collectionKindLabel(option)) },
                                trailingIcon = if (kind == option) ({ RayaIcon(R.drawable.ic_raya_check_regular, null) }) else null,
                                onClick = { kind = option; kindMenu = false })
                        }
                    }
                }
                if (kind == CollectionKind.PhotoWalk && collection == null) {
                    Text(t("Pick a photo walk brief", "Pilih tema jelajah foto"), style = MaterialTheme.typography.labelLarge)
                    val briefs = listOf(
                        t("Color hunt", "Berburu warna") to t(
                            "Find five scenes with a color you love, from objects to architecture.",
                            "Temukan lima pemandangan dengan satu warna kesukaanmu, dari benda hingga arsitektur."),
                        t("Reflections", "Pantulan") to t(
                            "Explore windows, puddles and surprising reflections.",
                            "Jelajahi pantulan di jendela, genangan air dan benda sehari-hari."),
                        t("Little ordinary things", "Hal kecil sehari-hari") to t(
                            "Photograph five overlooked details close to home.",
                            "Abadikan lima detail yang sering terlewat di sekitar rumah."),
                    )
                    briefs.forEach { (brief, prompt) ->
                        TextButton(enabled = !busy, onClick = {
                            if (value.isBlank()) value = brief
                            if (description.isBlank() || briefs.any { it.second == description }) description = prompt
                        }) { Text(brief) }
                    }
                }
                Text(t("Photos stay in their original folders.", "Foto tetap di folder asal."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { if (title != null && note != null) onSave(title, note, kind) },
                enabled = !busy && !duplicate && title != null && note != null && changed) {
                Text(if (collection == null) t("Create", "Buat") else t("Save", "Simpan"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(t("Cancel", "Batal")) } },
    )
}

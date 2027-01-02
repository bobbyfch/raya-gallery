package com.limaraya.raya

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limaraya.raya.data.Album
import com.limaraya.raya.data.FavoriteChange
import com.limaraya.raya.data.MediaFilter
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.inVisibleLibrary
import com.limaraya.raya.data.filterRetainingSource
import com.limaraya.raya.data.mergeGalleryRows
import com.limaraya.raya.data.SourceGroupingCache
import com.limaraya.raya.data.MediaRepository
import com.limaraya.raya.data.PrefsStore
import com.limaraya.raya.data.RayaPrefs
import com.limaraya.raya.data.RayaSettings
import com.limaraya.raya.data.OrganizeStore
import com.limaraya.raya.data.ItemMeta
import com.limaraya.raya.data.SmartAlbum
import com.limaraya.raya.data.SortMode
import com.limaraya.raya.data.RangeSelectionSession
import com.limaraya.raya.data.TimelineGrouping
import com.limaraya.raya.data.sortedByMode
import com.limaraya.raya.data.toggleSelection
import com.limaraya.raya.data.restoreViewerItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class TimelineScope(
    val filter: MediaFilter,
    val sortMode: SortMode,
    val hiddenBuckets: Set<Long>,
    val archived: Set<String>,
    val favorites: Set<String>,
    val hideScreenshots: Boolean = false,
    val hideDownloads: Boolean = false,
) {
    fun sameVisibility(other: TimelineScope) =
        hiddenBuckets == other.hiddenBuckets && archived == other.archived &&
            hideScreenshots == other.hideScreenshots && hideDownloads == other.hideDownloads

    companion object {
        fun from(prefs: RayaPrefs, filter: MediaFilter) = TimelineScope(
            filter, prefs.sortMode, prefs.hiddenBuckets, prefs.archived,
            if (filter == MediaFilter.Favorit) prefs.favorites else emptySet(),
            prefs.settings.hideMomentScreenshots && filter != MediaFilter.Screenshot && filter != MediaFilter.Favorit,
            prefs.settings.hideMomentDownloads && filter != MediaFilter.Screenshot && filter != MediaFilter.Favorit,
        )
    }
}

internal data class AlbumSnapshot(
    val source: List<MediaItem>,
    val pinned: Set<Long>,
    val hidden: Set<Long>,
    val albums: List<Album>,
)

internal data class TimelineSnapshot(
    val source: List<MediaItem>,
    val scope: TimelineScope,
    val items: List<MediaItem>,
)

class RayaViewModel(application: Application) : AndroidViewModel(application) {

    internal val operations = com.limaraya.raya.data.SafeCopyQueue(
        viewModelScope,
        noticeFactory = com.limaraya.raya.data.copyNotificationFactory(application),
        onSaved = ::reload,
    )
    internal val copyJobsPresent = operations.jobs.map { it.isNotEmpty() }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, false)
    internal val copyJobsBusy = operations.jobs.map { jobs -> jobs.any { !it.terminal } }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Tulis prefs/meta yang gagal (storage penuh, file korup) tidak
     *  boleh membunuh proses dari toggle biasa. */
    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { /* status UI tetap nilai lama */ }
        }
    }

    private val prefsStore = PrefsStore(application)
    private val organizeStore = OrganizeStore(application)

    val itemMeta: StateFlow<Map<String, ItemMeta>> = organizeStore.meta.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyMap(),
    )
    val smartAlbums: StateFlow<List<SmartAlbum>> = organizeStore.smartAlbums.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList(),
    )

    /** Daftar untuk slideshow/kolase yang dibuka dari layar lain. */
    var slideshowItems: List<MediaItem> = emptyList()
        private set
    var collageItems: List<MediaItem> = emptyList()
        private set

    fun setSlideshowItems(list: List<MediaItem>) { slideshowItems = list }
    fun setCollageItems(list: List<MediaItem>) { collageItems = list }

    fun setItemMeta(item: MediaItem, meta: ItemMeta) {
        launchSafe { organizeStore.setMeta(item.key, meta) }
    }

    fun saveSmartAlbum(album: SmartAlbum) {
        launchSafe { organizeStore.saveSmartAlbum(album) }
    }

    fun deleteSmartAlbum(id: String) {
        launchSafe { organizeStore.deleteSmartAlbum(id) }
    }

    fun toggleArchived(item: MediaItem) {
        launchSafe {
            prefsStore.updateArchived { current ->
                if (item.key in current) current - item.key else current + item.key
            }
        }
    }

    fun setArchivedFor(items: List<MediaItem>, archived: Boolean) {
        launchSafe {
            val keys = items.mapTo(HashSet()) { it.key }
            prefsStore.updateArchived { current ->
                if (archived) current + keys else current - keys
            }
        }
    }

    /** Null until the first DataStore emission; the lock gate reads this
     *  same chain instead of opening a second PrefsStore collection in
     *  composition, so theme and lock settings arrive from one read. */
    val storedPrefs: StateFlow<RayaPrefs?> = prefsStore.prefs.stateIn(
        viewModelScope, SharingStarted.Eagerly, null,
    )
    val prefs: StateFlow<RayaPrefs> = storedPrefs
        .map { it ?: RayaPrefs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RayaPrefs())

    private val _items = MutableStateFlow<List<MediaItem>>(emptyList())
    val items: StateFlow<List<MediaItem>> = _items.asStateFlow()

    private val _trashed = MutableStateFlow<List<MediaItem>>(emptyList())
    val trashed: StateFlow<List<MediaItem>> = _trashed.asStateFlow()

    // True sejak awal: frame pertama menampilkan spinner, bukan flash
    // "Belum ada media" sebelum query pertama selesai.
    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _loadError = MutableStateFlow(false)
    val loadError: StateFlow<Boolean> = _loadError.asStateFlow()

    /** False only while a cold load has published its first chunk but not
     *  yet the authoritative library. The grid may paint and scroll, but
     *  opening/selection/counts wait for the complete list so a viewer
     *  snapshot is never a silent subset. */
    private val _libraryComplete = MutableStateFlow(true)
    val libraryComplete: StateFlow<Boolean> = _libraryComplete.asStateFlow()

    /** Hanya true untuk pull-to-refresh manual, bukan refresh observer. */
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _filter = MutableStateFlow(MediaFilter.Semua)
    val filter: StateFlow<MediaFilter> = _filter.asStateFlow()

    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()
    val selectionMode: StateFlow<Boolean> = _selected
        .map { it.isNotEmpty() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Snapshot daftar yang sedang dibuka di viewer + indeks awal. */
    var viewerItems: List<MediaItem> = emptyList()
        private set
    /** Viewer dibuka dari Sampah: item sampah memang isinya. */
    var viewerFromTrash: Boolean = false
        private set
    var editorItem: MediaItem? = null
        private set

    fun openEditor(item: MediaItem) { editorItem = item }

    /** Reset only the in-memory viewer after a permission-scope revocation. */
    internal fun clearRevokedViewer() {
        viewerItems = emptyList()
        editorItem = null
        viewerStartIndex = 0
        viewerCurrentKey = null
        viewerCurrentIndex = -1
        pendingReturnKey = null
        pipVideo = null
    }

    /** App authentication is a separate boundary from provider URI grants. */
    internal fun lockTransientWork() {
        operations.invalidateAccess()
        invalidateFavoriteSession()
    }

    /** Discard only transient gallery-session references. Persisted collections,
     * editor drafts, preferences, and the vault are intentionally untouched. */
    internal fun clearRevokedGallerySession(keepIncomingViewer: Boolean = false) {
        slideshowItems = emptyList()
        collageItems = emptyList()
        invalidateFavoriteSession()
        _collectionSelection.value = com.limaraya.raya.data.CollectionSelection()
        clearSelection()
        dragSelectionSession.reset()
        if (!keepIncomingViewer) clearRevokedViewer()
    }

    /** No gallery grant: cancel in-flight provider work and remove prior
     * authorized rows instead of restoring them if the grant is later renewed. */
    internal fun clearDeniedGallery(keepIncomingViewer: Boolean) {
        debounceJob?.cancel()
        acceptReviewedScope(MediaRepository.Library(emptyList(), emptyList()), emptySet())
        clearRevokedGallerySession(keepIncomingViewer)
    }

    /** A permission review owns the authoritative source snapshot. Cancel any
     * older in-flight query before revealing a newly restricted library. */
    internal fun acceptReviewedScope(library: MediaRepository.Library, allowedKeys: Set<String>) {
        invalidateFavoriteSession()
        // All scope reviews (including limited→limited) retire stale local
        // queue references before publishing the new provider snapshot.
        operations.invalidateLibraryAccess(allowedKeys)
        reloadGeneration++
        reloadJob?.cancel()
        reloadJob = null
        reloadQueued = false
        manualQueued = false
        fullReloadQueued = false
        previousLibrary = null
        _items.value = library.items
        _trashed.value = library.trashed
        _selected.update { it.intersect(allowedKeys) }
        _loading.value = false
        _refreshing.value = false
        _libraryComplete.value = true
    }
    var viewerStartIndex: Int = 0
        private set

    /**
     * Item yang sedang tampil di viewer (halaman settle terakhir).
     * Dipakai saat back: grid asal scroll ke thumbnail item ini dulu
     * sebelum morph, bukan kembali ke posisi scroll lama (glitch lama:
     * sesudah swipe, thumbnail target di luar viewport sehingga
     * shared-element tidak punya tujuan dan foto hilang di tengah).
     */
    var viewerCurrentKey: String? by mutableStateOf<String?>(null)
    // A verified index hint avoids scanning a large library on the return frame.
    // The destination must still check the key because its projection may differ.
    internal var viewerCurrentIndex: Int = -1
        private set

    internal fun updateViewerPosition(index: Int) {
        val item = viewerItems.getOrNull(index) ?: return
        viewerCurrentIndex = index
        viewerCurrentKey = item.key
    }

    /** Posisi dari daftar hasil reconcile, yang bisa lebih pendek dari snapshot. */
    internal fun updateViewerPositionByKey(key: String) {
        viewerCurrentKey = key
        viewerCurrentIndex = viewerItems.indexOfFirst { it.key == key }
    }

    /** Pulihkan viewer sesudah process death dari kunci tersimpan. */
    internal fun restoreViewer(keys: List<String>, currentKey: String?): Boolean {
        val restored = restoreViewerItems(keys, _items.value, _trashed.value)
        val current = restored.firstOrNull { it.key == currentKey } ?: restored.firstOrNull()
            ?: return false
        openViewer(restored, current)
        return true
    }

    /** Pending collection picks survive a configuration change, without entering the saved-instance bundle. */
    private val _collectionSelection = MutableStateFlow(com.limaraya.raya.data.CollectionSelection())
    internal val collectionSelection = _collectionSelection.asStateFlow()
    internal fun setCollectionSelection(selection: com.limaraya.raya.data.CollectionSelection) {
        _collectionSelection.value = selection
    }

    /** Kunci item yang grid asal harus tuju saat viewer ditutup. */
    var pendingReturnKey: String? by mutableStateOf<String?>(null)

    /** Untuk PiP: video yang sedang diputar di viewer (null bila tidak ada). */
    @Volatile
    var pipVideo: MediaItem? = null

    // flowOn(Default): groupBy/filter/sort ribuan item TIDAK boleh jalan di
    // main thread. Sebelumnya combine ini dieksekusi viewModelScope (Main)
    // pada tiap reload dan tiap perubahan prefs — sumber jank utama.
    // Keep the two browse projections warm for the ViewModel lifetime.
    // Clearing replay on every tab/viewer exit caused an empty screen and another
    // full regroup after just 5 seconds. Source/scope checks still reject stale rows.
    private val albumScope = prefs.map { it.pinnedBuckets to it.hiddenBuckets }.distinctUntilChanged()
    // This cache is used exclusively by the single eager albumSnapshot collector.
    // Pin/hide edits reuse member lists; a new authoritative source rebuilds them.
    private val albumGroups = SourceGroupingCache(MediaItem::bucketId)
    internal val albumSnapshot: StateFlow<AlbumSnapshot?> = combine(_items, albumScope) { items, (pinned, hidden) ->
        // _items selalu urut sortTimeMs menurun dan groupBy mempertahankan
        // urutan dalam grup, jadi isi album tidak perlu di-sort ulang.
        val context = currentCoroutineContext()
        val albums = albumGroups.groupsFor(items, context::ensureActive)
            .map { (id, list) ->
                Album(
                    bucketId = id,
                    name = list.first().bucketName,
                    items = list,
                    pinned = id in pinned,
                    hidden = id in hidden,
                )
            }
            .sortedWith(
                compareByDescending<Album> { it.pinned }
                    .thenByDescending { it.count },
            )
        AlbumSnapshot(items, pinned, hidden, albums)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Existing callers that don't need the revision stamp retain the list API.
    val albums: StateFlow<List<Album>> = albumSnapshot.map { it?.albums.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Stamp each async result so the UI never acts on rows from the previous scope. */
    private val timelineScope = combine(prefs, _filter) { prefs, filter ->
        TimelineScope.from(prefs, filter)
    }.distinctUntilChanged()
    internal val timelineSnapshot: StateFlow<TimelineSnapshot?> =
        combine(_items, timelineScope) { items, scope ->
            val filtered = filterRetainingSource(items) { item ->
                inVisibleLibrary(item.key, item.bucketId, item.trashed, scope.hiddenBuckets, scope.archived) &&
                    com.limaraya.raya.data.momentClutterVisible(item.isScreenshot, item.relativePath, item.bucketName,
                        scope.hideScreenshots, scope.hideDownloads) &&
                    when (scope.filter) {
                        MediaFilter.Semua -> true
                        MediaFilter.Foto -> !item.isVideo
                        MediaFilter.Video -> item.isVideo
                        MediaFilter.Favorit -> item.key in scope.favorites
                        MediaFilter.Screenshot -> item.isScreenshot
                    }
            }
            TimelineSnapshot(items, scope, filtered.sortedByMode(scope.sortMode))
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var debounceJob: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            // Debounce trailing: burst kamera/screenshot/unduhan memicu
            // banyak event; tunggu reda 350ms lalu satu reload. Cukup
            // singkat agar foto baru terasa muncul seketika.
            debounceJob?.cancel()
            debounceJob = viewModelScope.launch {
                delay(350)
                requestReload(manual = false, observerOnly = true)
            }
        }
    }

    init {
        launchSafe { prefsStore.migrateFromV01IfNeeded() }
        runCatching {
            application.contentResolver.registerContentObserver(
                MediaStore.Files.getContentUri("external"),
                true,
                observer,
            )
        }
    }

    override fun onCleared() {
        runCatching {
            getApplication<Application>().contentResolver
                .unregisterContentObserver(observer)
        }
    }

    // Single-flight: reload yang datang saat query berjalan tidak memulai
    // query paralel (sebelumnya startup memicu dua query bersamaan dari
    // LaunchedEffect + ON_RESUME, dan hasil lama bisa menimpa hasil baru);
    // ia ditandai untuk satu putaran susulan sesudahnya.
    private var reloadJob: Job? = null
    // Generasi reload: hasil/chunk query lama tidak boleh menimpa scope
    // yang sudah direview (izin turun di tengah query dingin).
    @Volatile private var reloadGeneration = 0
    private var reloadQueued = false
    private var manualQueued = false
    private var fullReloadQueued = false
    private var previousLibrary: MediaRepository.Library? = null

    private var initialLoadRequested = false

    /**
     * Cold-start load, requested once before first composition so the
     * MediaStore query runs in parallel with DataStore and Compose setup
     * instead of after them. Later access changes use [reload].
     */
    fun requestInitialLoad() {
        if (initialLoadRequested) return
        initialLoadRequested = true
        requestReload(manual = false)
    }

    fun reload() = requestReload(manual = false)

    /** Pull-to-refresh manual: sama seperti reload, plus indikator tarik. */
    fun refresh() = requestReload(manual = true)

    private fun requestReload(manual: Boolean, observerOnly: Boolean = false) {
        if (reloadJob?.isActive == true) {
            reloadQueued = true
            if (!observerOnly) fullReloadQueued = true
            if (manual) {
                manualQueued = true
                _refreshing.value = true
            }
            return
        }
        reloadJob = viewModelScope.launch {
            var manualRun = manual
            var observerRun = observerOnly
            do {
                reloadQueued = false
                manualQueued = false
                fullReloadQueued = false
                _loading.value = true
                if (manualRun) _refreshing.value = true
                var completed = false
                try {
                    completed = doReload(observerRun)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Query/merge gagal di luar provider: pertahankan
                    // library lama, tandai error, jangan crash proses.
                    _loadError.value = true
                } finally {
                    _loading.value = false
                    // Chunk cold-paint yang gagal diverifikasi tidak
                    // boleh dianggap library utuh.
                    if (completed) _libraryComplete.value = true
                    if (!manualQueued) _refreshing.value = false
                }
                manualRun = manualQueued
                observerRun = !fullReloadQueued
            } while (reloadQueued)
        }
    }

    private suspend fun doReload(observerOnly: Boolean): Boolean {
        val app = getApplication<Application>()
        // Cold paint: publish the newest chunk from the same cursor while
        // the full library is still reading. Only from an empty state, so
        // a warm reload never replaces shown content with a subset, and
        // trashed rows stay unpublished until the authoritative result.
        val generation = reloadGeneration
        val coldPaint = !observerOnly && previousLibrary == null &&
            _items.value.isEmpty() && _trashed.value.isEmpty()
        if (coldPaint) _libraryComplete.value = false
        val library = if (observerOnly) MediaRepository.loadIncrementalLibrary(app, previousLibrary)
            else MediaRepository.loadLibrary(app, onFirstChunk = if (coldPaint) {
                { chunk ->
                    if (generation == reloadGeneration && _items.value.isEmpty()) {
                        _items.value = chunk.filter { !it.trashed }
                    }
                }
            } else null)
        if (generation != reloadGeneration) return false
        _loadError.value = library.loadFailed
        if (library.loadFailed) {
            // Query gagal (termasuk parsial) bukan berarti library kosong:
            // pertahankan yang tampil, jangan tandai lengkap.
            return false
        }
        val previousItems = _items.value
        val previousTrashed = _trashed.value
        val (items, trashed) = withContext(Dispatchers.Default) {
            val jobContext = currentCoroutineContext()
            mergeGalleryRows(previousItems, library.items, MediaItem::key, jobContext::ensureActive) to
                mergeGalleryRows(previousTrashed, library.trashed, MediaItem::key, jobContext::ensureActive)
        }
        // Keep only the VM-owned gallery lists and latest provider checkpoint.
        // Incoming URI viewer/editor snapshots never enter this cache.
        previousLibrary = MediaRepository.Library(items, trashed).apply {
            checkpoint = library.checkpoint
        }
        if (generation != reloadGeneration) return false
        if (items === previousItems && trashed === previousTrashed) return true
        // Startup and ordinary browsing have no selection. Avoid allocating
        // a second N-key hash table on every changed reload. If there is a
        // live selection, build the complete allowed-key table off Main,
        // then prune the CURRENT selection (including taps during the work).
        val aliveKeys = if (_selected.value.isEmpty()) null else withContext(Dispatchers.Default) {
            items.mapTo(HashSet()) { it.key }.apply { trashed.mapTo(this) { it.key } }
        }
        if (items !== previousItems) _items.value = items
        if (trashed !== previousTrashed) _trashed.value = trashed
        if (aliveKeys != null) _selected.update { current ->
            if (current.all { it in aliveKeys }) current else current.intersect(aliveKeys)
        }
        return true
    }

    fun setFilter(filter: MediaFilter) {
        _filter.value = filter
    }

    fun openViewer(list: List<MediaItem>, item: MediaItem) {
        if (item.id < 0) previousLibrary = null
        // Key pager/filmstrip = URI; daftar gabungan yang memuat URI
        // sama dua kali crash duplicate-key saat komposisi.
        val unique = list.distinctBy { it.key }
        viewerItems = unique
        viewerFromTrash = unique.isNotEmpty() && unique.all { it.trashed }
        viewerStartIndex = unique.indexOfFirst { it.key == item.key }.coerceAtLeast(0)
        viewerCurrentIndex = viewerStartIndex.takeIf { unique.getOrNull(it)?.key == item.key } ?: -1
        viewerCurrentKey = item.key
        pendingReturnKey = null
    }

    // --- Seleksi ---
    fun toggleSelect(item: MediaItem) {
        _selected.value = toggleSelection(_selected.value, item.key)
    }

    fun startSelection(item: MediaItem) {
        _selected.value = setOf(item.key)
    }

    private val dragSelectionSession = RangeSelectionSession()

    fun dragSelect(
        list: List<MediaItem>,
        anchorIndex: Int,
        currentIndex: Int,
        isStart: Boolean,
        forceAdd: Boolean = false,
    ) {
        _selected.value = dragSelectionSession.select(
            list, _selected.value, anchorIndex, currentIndex, isStart, forceAdd, keyOf = MediaItem::key,
        )
    }

    fun selectAll(list: List<MediaItem>) {
        dragSelectionSession.reset()
        _selected.value = list.mapTo(HashSet()) { it.key }
    }

    fun clearSelection() {
        dragSelectionSession.reset()
        _selected.value = emptySet()
    }

    fun selectedItems(list: List<MediaItem>): List<MediaItem> =
        list.filter { it.key in _selected.value }

    // App-local favorites share a single serialized mutation/undo contract.
    internal data class FavoriteUndo(val id: Long, val change: FavoriteChange, val favorite: Boolean)
    private val favoriteMutex = Mutex()
    private var favoriteRevision = 0L
    @Volatile private var favoriteSessionEpoch = 0L
    private val _favoriteUndo = MutableStateFlow<FavoriteUndo?>(null)
    internal val favoriteUndo = _favoriteUndo.asStateFlow()

    private fun invalidateFavoriteSession() {
        favoriteSessionEpoch++
        favoriteRevision++
        _favoriteUndo.value = null
    }

    private fun changeFavorites(keys: Set<String>, favorite: Boolean?, offerUndo: Boolean) {
        if (keys.isEmpty()) return
        val session = favoriteSessionEpoch
        launchSafe {
            favoriteMutex.withLock {
                if (session != favoriteSessionEpoch) return@withLock
                _favoriteUndo.value = null
                val id = ++favoriteRevision
                var change = FavoriteChange(emptySet(), emptySet())
                prefsStore.updateFavorites { current ->
                    if (session != favoriteSessionEpoch) return@updateFavorites current
                    val next = when (favorite) {
                        true -> current + keys
                        false -> current - keys
                        null -> if (current.containsAll(keys)) current - keys else current + keys
                    }
                    if (offerUndo) change = FavoriteChange.between(current, next, keys)
                    next
                }
                if (offerUndo && change.count > 0 && favoriteRevision == id && session == favoriteSessionEpoch) {
                    _favoriteUndo.value = FavoriteUndo(id, change, favorite == true)
                }
            }
        }
    }

    fun toggleFavorite(item: MediaItem) = changeFavorites(setOf(item.key), null, offerUndo = false)

    fun setFavoritesFor(items: List<MediaItem>, favorite: Boolean) =
        changeFavorites(items.mapTo(HashSet()) { it.key }, favorite, offerUndo = true)

    internal fun dismissFavoriteUndo(id: Long) {
        if (_favoriteUndo.value?.id == id) _favoriteUndo.value = null
    }

    internal fun undoFavorites(id: Long) {
        launchSafe {
            favoriteMutex.withLock {
                val pending = _favoriteUndo.value?.takeIf { it.id == id } ?: return@withLock
                _favoriteUndo.value = null
                favoriteRevision++
                val session = favoriteSessionEpoch
                prefsStore.updateFavorites { current ->
                    if (session == favoriteSessionEpoch) pending.change.undo(current) else current
                }
            }
        }
    }

    fun togglePinAlbum(bucketId: Long) {
        launchSafe {
            prefsStore.updatePinned { current ->
                if (bucketId in current) current - bucketId else current + bucketId
            }
        }
    }

    fun toggleHideAlbum(bucketId: Long) {
        launchSafe {
            prefsStore.updateHidden { current ->
                if (bucketId in current) current - bucketId else current + bucketId
            }
        }
    }

    fun setTimelineGrouping(group: TimelineGrouping) {
        launchSafe { prefsStore.setTimelineGrouping(group) }
    }

    fun setColumns(columns: Int) {
        launchSafe { prefsStore.setColumns(columns) }
    }

    /** Pinch di daftar album: kolom album tersimpan di setting yang sama
     *  dengan pilihan kolom album di Pengaturan. */
    fun setAlbumColumns(columns: Int) {
        updateSettings { it.copy(albumColumns = columns.coerceIn(1, 5)) }
    }

    fun setSortMode(mode: SortMode) {
        launchSafe { prefsStore.setSortMode(mode) }
    }

    fun updatePrefs(block: suspend (PrefsStore) -> Unit) {
        launchSafe { block(prefsStore) }
    }

    fun updateSettings(block: (RayaSettings) -> RayaSettings) {
        launchSafe { prefsStore.updateSettings(block) }
    }

    fun addSearchHistory(query: String) {
        launchSafe { prefsStore.addSearchHistory(query) }
    }

    fun clearSearchHistory() {
        launchSafe { prefsStore.clearSearchHistory() }
    }
}

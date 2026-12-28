package com.limaraya.raya.feature.shortcuts

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.limaraya.raya.AppLockScreen
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.MediaThumb
import com.limaraya.raya.ui.components.RayaAlertDialog as AlertDialog
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.rippleClip
import com.limaraya.raya.ui.theme.RayaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Standard Android widget configuration and the in-app studio use the same
 * screen. Nothing is exported until Save/Add widget is tapped. A valid bound
 * widget ID is mandatory for the launcher configure/reconfigure path.
 */
class PhotoWidgetStudioActivity : ComponentActivity() {
    private var refreshTick by mutableIntStateOf(0)
    private var authenticated by mutableStateOf(false)
    @Volatile private var lockRequired = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fromLauncher = intent.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (fromLauncher) setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (fromLauncher && !PhotoWidgetStudioStore.isBound(this, widgetId)) { finish(); return }
        val target = widgetId.takeIf { PhotoWidgetStudioStore.isBound(this, it) }
        val initial = intent.getStringExtra(EXTRA_PHOTO)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val prefs by remember { PrefsStore(applicationContext).prefs }.collectAsState(initial = null)
            val current = prefs
            if (current == null) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@setContent
            }
            val locked = current.settings.appLock &&
                (current.settings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin || AppLock.hasPin(this))
            SideEffect {
                lockRequired = locked
                I18n.mode = current.settings.language
            }
            RayaTheme(themeMode = current.themeMode, accentMode = current.accentMode, settings = current.settings) {
                val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                    }
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (locked && !authenticated) {
                        AppLockScreen(current.settings.galleryLockMethod) { authenticated = true }
                    } else {
                        StudioScreen(
                            prefs = current, refreshTick = refreshTick, targetId = target,
                            initialIdentity = initial, finish = { finish() },
                            stillAuthorized = { !lockRequired || authenticated },
                            verifySources = { chosen -> sourcesCurrent(chosen) },
                            onSaved = { id ->
                                if (fromLauncher) {
                                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                    finish()
                                } else if (target != null) finish()
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshTick++
    }

    override fun onStop() {
        // A separate exported Activity must never inherit another Activity's unlocked state.
        if (lockRequired) authenticated = false
        super.onStop()
    }

    /** Re-read current scope and OS access, including at accepted launcher callback. */
    private fun sourcesCurrent(chosen: List<MediaItem>): Boolean = runCatching {
        runBlocking {
            val now = PrefsStore(applicationContext).prefs.first()
            val requires = now.settings.appLock &&
                (now.settings.galleryLockMethod != GalleryLockMethod.LegacyVaultPin || AppLock.hasPin(applicationContext))
            if (requires && !authenticated) return@runBlocking false
            if (chosen.isEmpty()) return@runBlocking true // already authorised independent copies
            if (!hasPhotoAccess(applicationContext) || chosen.any {
                    !it.isWidgetPhotoEligible() || !inVisibleLibrary(it.key, it.bucketId, it.trashed, now.hiddenBuckets, now.archived)
                }) return@runBlocking false
            pickerSourcesCurrent(applicationContext, chosen)
        }
    }.getOrDefault(false)

    companion object {
        private const val EXTRA_PHOTO = "raya.widget.preselected"
        internal fun open(context: Context, identity: String? = null) {
            context.startActivity(Intent(context, PhotoWidgetStudioActivity::class.java).apply {
                identity?.let { putExtra(EXTRA_PHOTO, it) }
            })
        }
        internal fun editIntent(context: Context, id: Int): Intent =
            Intent(context, PhotoWidgetStudioActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }
}

private fun hasPhotoAccess(context: Context): Boolean {
    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= 34 -> granted(Manifest.permission.READ_MEDIA_IMAGES) ||
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> granted(Manifest.permission.READ_MEDIA_IMAGES)
        else -> granted(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun studioPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

@Composable
private fun StudioScreen(
    prefs: RayaPrefs, refreshTick: Int, targetId: Int?, initialIdentity: String?,
    finish: () -> Unit, stillAuthorized: () -> Boolean, verifySources: (List<MediaItem>) -> Boolean,
    onSaved: (Int) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<StudioWidget>>(emptyList()) }
    var recordsLoading by remember { mutableStateOf(true) }
    var editor by remember { mutableStateOf<Int?>(targetId ?: initialIdentity?.let { -1 }) }
    var initial by remember { mutableStateOf(initialIdentity) }
    var selected by remember { mutableStateOf(setOf<Int>()) }
    var batchStyle by remember { mutableStateOf(PhotoWidgetStyle.Rounded) }
    var batchInterval by remember { mutableIntStateOf(0) }
    var applyShape by remember { mutableStateOf(false) }
    var applyInterval by remember { mutableStateOf(false) }
    var batchBusy by remember { mutableStateOf(false) }
    var askClear by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var permissionTick by remember { mutableIntStateOf(0) }
    val collections by remember { RayaCollectionsStore(app).collections }.collectAsState(initial = emptyList())
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissionTick++ }
    val photos = remember(refreshTick, prefs.hiddenBuckets, prefs.archived, permissionTick) { mutableStateOf<List<MediaItem>?>(null) }
    LaunchedEffect(photos) {
        photos.value = if (hasPhotoAccess(app)) try {
            withContext(Dispatchers.IO) {
                MediaRepository.loadLibrary(app).items.visibleLibrary(prefs.hiddenBuckets, prefs.archived).filter { it.isWidgetPhotoEligible() }
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
        else emptyList()
    }
    suspend fun refreshRecords() {
        val current = withContext(Dispatchers.IO) { PhotoWidgetStudioStore.records(app) }
        if (current != null) records = current
        else status = t("Couldn't read widgets. Try again.", "Widget belum terbaca. Coba lagi.")
        recordsLoading = false
    }
    LaunchedEffect(refreshTick, revision) { refreshRecords() }

    if (editor != null) {
        val id = editor!!
        key(id) {
            StudioEditor(
                id = id, initialIdentity = initial, photos = photos.value, collections = collections, favorites = prefs.favorites,
                requestPermission = { permissionRequest.launch(studioPermissions()) },
                hasPermission = hasPhotoAccess(context), stillAuthorized = stillAuthorized, verifySources = verifySources,
                onBack = { if (targetId != null) finish() else { initial = null; editor = null; revision++ } },
                onSaved = {
                    initial = null
                    if (id > 0) {
                        onSaved(id)
                        if (targetId == null) { editor = null; revision++ }
                    }
                },
            )
        }
        return
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = finish) { RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali")) }
            Text(t("Widget Studio", "Studio Widget"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { editor = -1 }) { Text(t("Add", "Tambah")) }
        }
        if (recordsLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (records.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                RayaIcon(R.drawable.ic_photo, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
                Text(t("Your home, your photos", "Foto di layar utamamu"), style = MaterialTheme.typography.titleLarge)
                Button(onClick = { editor = -1 }, modifier = Modifier.padding(top = 12.dp)) { Text(t("Create widget", "Buat widget")) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("${records.size} widgets", "${records.size} widget"), Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    selected = if (selected.size == records.size) emptySet() else records.mapTo(hashSetOf()) { it.id }
                }) { Text(if (selected.size == records.size) t("Deselect", "Batal pilih") else t("Select all", "Pilih semua")) }
            }
            LazyVerticalGrid(columns = GridCells.Adaptive(145.dp), modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(records, key = { _, record -> record.id }) { index, record ->
                    val position = index + 1
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.rippleClip(MaterialTheme.shapes.medium)
                            .clickable(enabled = !batchBusy, role = Role.Button) { editor = record.id }) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val preview by produceState<Bitmap?>(null, record, revision) {
                                val image = withContext(Dispatchers.IO) { PhotoWidgetStudioStore.preview(app, record.id) }
                                value = image
                                awaitDispose { image?.recycle() }
                            }
                            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (preview != null && !preview!!.isRecycled) Image(preview!!.asImageBitmap(), null, Modifier.fillMaxSize())
                                else RayaIcon(R.drawable.ic_photo, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t("Widget $position", "Widget $position"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Checkbox(checked = record.id in selected, enabled = !batchBusy, onCheckedChange = { checked ->
                                    selected = if (checked) selected + record.id else selected - record.id
                                })
                            }
                            Text(t("${record.count} photos", "${record.count} foto"), style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (selected.isNotEmpty()) {
            Text(t("${selected.size} selected", "${selected.size} dipilih"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RayaChoiceChip(t("Shape", "Bentuk"), selected = applyShape, enabled = !batchBusy,
                    onClick = { applyShape = !applyShape })
                RayaChoiceChip(t("Slideshow interval", "Jeda slideshow"), selected = applyInterval,
                    enabled = !batchBusy && records.any { it.id in selected && it.spec.mode == WidgetPhotoMode.Sequence },
                    onClick = { applyInterval = !applyInterval })
            }
            if (applyShape) StudioStyles(batchStyle, onStyle = { batchStyle = it })
            if (applyInterval) StudioIntervals(batchInterval, onInterval = { batchInterval = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(modifier = Modifier.weight(1f), enabled = !batchBusy, onClick = { askClear = true }) {
                    Text(t("Clear photos", "Hapus foto"))
                }
                Button(modifier = Modifier.weight(1f), enabled = !batchBusy && (applyShape || applyInterval), onClick = {
                    batchBusy = true
                    val ids = selected.toList()
                    val changeShape = applyShape
                    val changeInterval = applyInterval
                    val newStyle = batchStyle
                    val newInterval = batchInterval
                    scope.launch {
                        val success = withContext(Dispatchers.IO) {
                            ids.count { id ->
                                val copies = PhotoWidgetStudioStore.copies(app, id) ?: return@count false
                                try {
                                    val spec = copies.spec.copy(style = if (changeShape) newStyle else copies.spec.style,
                                        intervalMinutes = if (changeInterval && copies.spec.mode == WidgetPhotoMode.Sequence) newInterval else copies.spec.intervalMinutes)
                                    PhotoWidgetStudioStore.publish(app, id, copies.copy(spec = spec)) {
                                        stillAuthorized() && verifySources(emptyList())
                                    }
                                } finally { copies.photos.forEach(Bitmap::recycle) }
                            }
                        }
                        status = t("$success of ${ids.size} widgets updated", "$success dari ${ids.size} widget diperbarui")
                        batchBusy = false; revision++; selected = emptySet()
                    }
                }) { Text(t("Apply", "Terapkan")) }
            }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
    }
    if (askClear) RayaAlertDialog(
        onDismissRequest = { askClear = false },
        title = { Text(t("Clear widget photos?", "Hapus foto widget?")) },
        text = { Text(t("Originals stay in Raya. Your launcher may retain old images.",
            "Foto asli tetap di Raya. Layar utama mungkin menyimpan gambar lama.")) },
        confirmButton = { TextButton(onClick = {
            askClear = false; batchBusy = true
            val ids = selected.toList()
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    ids.count { stillAuthorized() && verifySources(emptyList()) && PhotoWidgetStudioStore.clear(app, it) }
                }
                status = t("$success of ${ids.size} widgets cleared", "$success dari ${ids.size} widget dibersihkan")
                batchBusy = false; selected = emptySet(); revision++
            }
        }) { Text(t("Clear", "Hapus")) } },
        dismissButton = { TextButton(onClick = { askClear = false }) { Text(t("Cancel", "Batal")) } },
    )
}

@Composable
private fun StudioEditor(
    id: Int, initialIdentity: String?, photos: List<MediaItem>?, collections: List<RayaCollection>,
    favorites: Set<String>, requestPermission: () -> Unit, hasPermission: Boolean,
    stillAuthorized: () -> Boolean, verifySources: (List<MediaItem>) -> Boolean,
    onBack: () -> Unit, onSaved: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    var oldCopies by remember { mutableStateOf<StudioCopies?>(null) }
    var editorReady by remember { mutableStateOf(id < 0) }
    var chosen by remember { mutableStateOf<List<MediaItem>?>(null) }
    var style by remember { mutableStateOf(PhotoWidgetStyle.Rounded) }
    var mode by remember { mutableStateOf(WidgetPhotoMode.Single) }
    var interval by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) {
        if (id > 0) {
            val copies = withContext(Dispatchers.IO) { PhotoWidgetStudioStore.copies(app, id) }
            oldCopies = copies
            copies?.spec?.let { style = it.style; mode = it.mode; interval = it.intervalMinutes }
        }
        editorReady = true
    }
    LaunchedEffect(photos, initialIdentity, editorReady) {
        if (editorReady && chosen == null && oldCopies == null && initialIdentity != null) {
            photos?.firstOrNull { it.photoPickerIdentity() == initialIdentity }?.let { chosen = listOf(it) }
        }
    }
    // Retire stale draft identities after permission or hidden/archive scope review.
    LaunchedEffect(photos) {
        val available = photos?.map { it.photoPickerIdentity() }?.toSet() ?: return@LaunchedEffect
        chosen = chosen?.filter { it.photoPickerIdentity() in available }
    }
    DisposableEffect(oldCopies) {
        val held = oldCopies
        onDispose { held?.photos?.forEach(Bitmap::recycle) }
    }
    val count = chosen?.size ?: oldCopies?.photos?.size ?: 0
    val effectiveMode = if (count == 1) WidgetPhotoMode.Single else mode
    val spec = WidgetPhotoSpec(style, effectiveMode, if (effectiveMode == WidgetPhotoMode.Sequence) interval else 0)
    val preview by produceState<Bitmap?>(null, chosen, oldCopies, spec, count, photos == null) {
        value = null
        if (!spec.validFor(count) || (chosen != null && photos == null)) return@produceState
        val image = withContext(Dispatchers.IO) {
            val fresh = chosen?.let { group ->
                (if (spec.mode == WidgetPhotoMode.Collage) group.take(4) else group.take(1)).mapNotNull { decodeWidgetPhoto(app, it) }
            }
            val source = fresh ?: oldCopies?.photos.orEmpty()
            try {
                if (source.isEmpty() || source.any { it.isRecycled }) null
                else if (spec.mode == WidgetPhotoMode.Collage && source.size == count) renderStudioPhoto(source, spec, 0, 1, 1)
                else renderWidgetPhoto(source.first(), spec.style, 1, 1)
            } finally { fresh?.forEach(Bitmap::recycle) }
        }
        value = image
        awaitDispose { image?.recycle() }
    }
    val canSave = editorReady && !busy && spec.validFor(count) &&
        (chosen == null || photos != null)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !busy) { RayaIcon(R.drawable.ic_arrow_back, t("Back", "Kembali")) }
            Text(t("Photo widget", "Widget foto"), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(Modifier.fillMaxWidth().heightIn(max = 250.dp).aspectRatio(1.25f).padding(12.dp),
                    contentAlignment = Alignment.Center) {
                    if (preview != null && !preview!!.isRecycled) Image(preview!!.asImageBitmap(), t("Widget preview", "Pratinjau widget"), Modifier.fillMaxSize())
                    else RayaIcon(R.drawable.ic_photo, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(t("$count photos", "$count foto"), style = MaterialTheme.typography.titleMedium)
                    Text(t("Only your selected photos", "Hanya foto yang kamu pilih"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(enabled = !busy, onClick = {
                    if (hasPermission) picker = true else requestPermission()
                }) { Text(if (hasPermission) t("Choose photos", "Pilih foto") else t("Allow photos", "Izinkan foto")) }
            }
            if (!hasPermission) Text(t("Allow access to choose photos, or use the existing widget copy.",
                "Izinkan akses untuk memilih foto, atau pakai salinan widget yang sudah ada."), style = MaterialTheme.typography.bodySmall)
            if (count > 1) {
                Text(t("Layout", "Tampilan"), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RayaChoiceChip(t("Slideshow", "Slideshow"),
                        selected = effectiveMode == WidgetPhotoMode.Sequence,
                        onClick = { mode = WidgetPhotoMode.Sequence })
                    RayaChoiceChip(t("Collage", "Kolase"),
                        selected = effectiveMode == WidgetPhotoMode.Collage, enabled = count <= 4,
                        onClick = { mode = WidgetPhotoMode.Collage })
                }
                if (count > 4) Text(t("Collage uses 2–4 photos.", "Kolase memakai 2–4 foto."), style = MaterialTheme.typography.bodySmall)
            }
            Text(t("Shape", "Bentuk"), style = MaterialTheme.typography.titleSmall)
            StudioStyles(style, onStyle = { style = it })
            if (effectiveMode == WidgetPhotoMode.Sequence) {
                Text(t("Change photo", "Ganti foto"), style = MaterialTheme.typography.titleSmall)
                StudioIntervals(interval, onInterval = { interval = it })
                Text(t("Automatic changes follow Android's schedule. Tap next anytime.",
                    "Pergantian otomatis mengikuti jadwal Android. Ketuk berikutnya kapan saja."), style = MaterialTheme.typography.bodySmall)
            }
            Text(t("The copies stay visible when Raya is locked or originals are deleted. New album photos aren't added automatically.",
                "Salinan tetap terlihat saat Raya terkunci atau foto asli dihapus. Foto baru di album tidak ikut otomatis."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (id < 0 && !RayaPhotoWidgetStore.canPin(context)) Text(
                t("Add Foto Raya from your home screen's widget menu to configure it there.",
                    "Tambahkan Foto Raya dari menu widget layar utama, lalu atur langsung."),
                style = MaterialTheme.typography.bodyMedium)
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Button(enabled = canSave && (id > 0 || RayaPhotoWidgetStore.canPin(context)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
                busy = true
                val source = chosen
                val previous = oldCopies
                val selectedSpec = spec
                scope.launch {
                    try {
                        if (!stillAuthorized()) return@launch
                        val newPhotos = source?.let { group ->
                            withContext(Dispatchers.IO) {
                                if (!verifySources(group)) emptyList()
                                else group.mapNotNull { decodeWidgetPhoto(app, it) }
                            }
                        }
                        val used = newPhotos ?: previous?.photos.orEmpty()
                        if (used.size != count || !selectedSpec.validFor(used.size)) {
                            newPhotos?.forEach(Bitmap::recycle)
                            status = t("Some photos are no longer available. Choose again.", "Beberapa foto tidak tersedia. Pilih lagi.")
                            return@launch
                        }
                        val copies = StudioCopies(selectedSpec, used)
                        val validation: () -> Boolean = { stillAuthorized() && verifySources(source.orEmpty()) }
                        if (id > 0) {
                            val saved = try { withContext(Dispatchers.IO) { PhotoWidgetStudioStore.publish(app, id, copies, validation) } }
                                finally { newPhotos?.forEach(Bitmap::recycle) }
                            if (saved) onSaved() else status = t("Couldn't update the widget.", "Widget belum terbarui.")
                        } else {
                            // Request itself runs from the visible Activity; acceptance happens on receiver worker.
                            val ready = withContext(Dispatchers.IO) { validation() }
                            val requested = ready && PhotoWidgetStudioStore.requestPin(context, copies, validation)
                            if (requested) status = t("Finish adding the widget on your home screen. If it appears empty, open it to configure.",
                                "Selesaikan pemasangan di layar utama. Jika kosong, ketuk widget untuk mengaturnya.")
                            else {
                                newPhotos?.forEach(Bitmap::recycle)
                                status = t("Try the home screen's widget menu.", "Coba menu widget layar utama.")
                            }
                        }
                    } finally { busy = false }
                }
            }) { Text(if (busy) t("Saving…", "Menyimpan…") else if (id > 0) t("Save widget", "Simpan widget") else t("Add widget", "Tambah widget")) }
    }
    if (picker && photos != null) StudioPhotoPicker(photos, collections, favorites,
        chosen.orEmpty().map { it.photoPickerIdentity() }, onDismiss = { picker = false }) {
        chosen = it
        if (it.size > 1 && (mode == WidgetPhotoMode.Single || mode == WidgetPhotoMode.Collage && it.size > 4)) mode = WidgetPhotoMode.Sequence
        picker = false
    }
    LaunchedEffect(photos) { if (photos == null) picker = false }
}

@Composable
private fun StudioStyles(selected: PhotoWidgetStyle, onStyle: (PhotoWidgetStyle) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(PhotoWidgetStyle.entries, key = { it.storageKey }) { style ->
            RayaChoiceChip(
                label = when (style) {
                    PhotoWidgetStyle.Rounded -> t("Classic", "Klasik")
                    PhotoWidgetStyle.Bloom -> t("Flower", "Bunga")
                    PhotoWidgetStyle.Circle -> t("Circle", "Lingkaran")
                    PhotoWidgetStyle.Print -> t("Print", "Cetak")
                    PhotoWidgetStyle.Star -> t("Star", "Bintang")
                    PhotoWidgetStyle.Heart -> t("Heart", "Hati")
                    PhotoWidgetStyle.Oval -> t("Capsule", "Kapsul")
                },
                selected = selected == style,
                onClick = { onStyle(style) },
            )
        }
    }
}

@Composable
private fun StudioIntervals(selected: Int, onInterval: (Int) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(listOf(0, 30, 60, 1440)) { interval ->
            RayaChoiceChip(
                label = when (interval) {
                    0 -> t("Manual", "Manual")
                    30 -> t("30 min", "30 menit")
                    60 -> t("1 hour", "1 jam")
                    else -> t("Daily", "Harian")
                },
                selected = selected == interval,
                onClick = { onInterval(interval) },
            )
        }
    }
}

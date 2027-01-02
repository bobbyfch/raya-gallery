"""Guard the deliberate no-animation defaults on the hot browsing path."""
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app/src/main/java/com/limaraya/raya"
tools = (root / "feature/tools/ToolsScreen.kt").read_text()
grid = (root / "ui/components/MediaGrid.kt").read_text()
you = (root / "feature/collections/CollectionsScreen.kt").read_text()
thumb = (root / "ui/components/Thumb.kt").read_text()
prefs = (root / "data/Prefs.kt").read_text()
main = (root / "MainActivity.kt").read_text()
nav = (root / "GalleryNavigation.kt").read_text()

assert "LazyColumn(" in tools and "toolListColumns(maxWidth.value, fontScale)" in tools
assert "RayaUtilityRow(" in tools and "RayaCompactTile" not in tools
assert "Modifier.fillMaxWidth().height(IntrinsicSize.Min)" in tools
assert "Modifier.weight(1f).fillMaxHeight()" in tools
assert "repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }" in tools
assert "minLines =" not in tools
assert "val fontScale = LocalDensity.current.fontScale" in tools
assert 'contentType = { "tool-row" }' in tools
assert 'key = "group:pinned", contentType = "heading"' in tools
# Personal shortcuts use the same lazy grid, never a full-width last row.
assert "columns = GridCells.Fixed(columns)" in you
assert 'key = "personal-shortcuts", contentType = "shortcut-grid"' in you
assert "youLayout.shortcuts.chunked(shortcutColumns).forEach { row ->" in you
assert "repeat(shortcutColumns - row.size)" in you
personal_layout = (root / "feature/collections/YouPersonalization.kt").read_text()
assert "enum class YouShortcut { Favorites, Vault, Archive, Trash, QuickReview, Memories }" in personal_layout
assert "val shortcuts: List<YouShortcut> = YouShortcut.entries.toList()" in personal_layout
assert "YouShortcut.QuickReview ->" in you and "YouShortcut.Memories ->" in you
assert 'R.drawable.ic_raya_check_square_light' in you
assert "RayaPrimaryButton(" in you and 'label = t("New collection", "Koleksi baru")' in you
# No hidden overflow menu on You, and You is collections-only: backup and
# pairing live in Settings > Device & backup, never as cards on You.
assert 'collectionOptionsMenu' not in you
assert 'openedUtility = "encbackup"' not in you and 'openedUtility = "pairing"' not in you
assert 'key = "device-backup"' not in you
settings = (root / "feature/settings/SettingsScreen.kt").read_text()
assert 'id = "perangkat-cadangan"' in settings
assert 'deviceUtility = "encbackup"' in settings and 'deviceUtility = "pairing"' in settings
pairing = (root / "feature/collections/PairingSheet.kt").read_text()
assert "ic_raya_sparkle_light" not in pairing
backup_dialog = (root / "feature/collections/EncryptedBackupDialog.kt").read_text()
assert "showAdvanced" in backup_dialog
# Koleksi satu section: no smart/manual subheads, no repeated smart/linked
# badges (subtitle speaks), AI tile present, profile header gone from You.
assert 'key = "manual-collections"' not in you and 'key = "automatic-collections"' not in you
assert 'badge = t("Smart album", "Album pintar")' not in you
assert "PeopleCollectionTile" not in you and "AiCollectionTile(library)" in you
assert "ProfileHeader()" not in you and "ProfileDrawerButton(onOpenProfileDrawer)" in you
assert "LibraryShelfTabs(shelf)" in you and "AiCollectionsContent(" in you
profile = (root / "feature/collections/ProfileAvatar.kt").read_text()
assert "AvatarPickerSections" in profile and "BuiltinAvatarPicker" not in profile and "AvatarModeSegmented" not in profile
persona_ui = (root / "ui/components/PersonaUi.kt").read_text()
assert "MascotAvatar" in persona_ui and "AvatarPickerSections" in persona_ui and "avatar_sarah" not in persona_ui
assert "ProfileSettingsCard" in settings
assert not (root / "feature/collections/PeopleSheet.kt").exists()
assert not (root / "data/PeopleFaces.kt").exists()
ai_sheet = (root / "feature/collections/AiCollectionsSheet.kt").read_text()
assert "AutoCollectionDetail(" in ai_sheet
persona = (root / "data/Persona.kt").read_text()
assert "enum class RayaPersona" in persona and "deriveAvatarIdentity" in persona
assert "welcomeSuggestedAccent" in persona and "enum class AvatarMode" in persona
welcome = (root / "ui/components/RayaWelcomeScreen.kt").read_text()
assert "WelcomeStepIndicator" in welcome and "AvatarPickerSections(" in welcome and "AvatarModeSegmented" not in welcome
assert ".animateItem(" not in tools and ".animateItem(" not in grid and ".animateItem(" not in you
# Only the current origin photo may register shared bounds; never every tile.
motion = (root / "ui/components/GalleryMotion.kt").read_text()
assert "SharedTransitionLayout {" in main and motion.count(".sharedBounds(") == 1
assert ".sharedBounds(" not in grid and grid.count(".galleryMediaMorph(") == 1
assert "boundsTransform = { _, _ -> GalleryMotion.media(predictive) }" in motion
assert "enter = fadeIn(GalleryMotion.media(predictive))" in motion and "exit = fadeOut(GalleryMotion.media(predictive))" in motion
assert "entry.item.key == morphKey && !selectionMode" in grid
assert "route == viewerOrigin" in main and "LocalGalleryMorphKey provides morphKeyFor(route)" in nav
assert ".crossfade(false)" in thumb
assert "val gifGridAutoplay: Boolean = false" in prefs
assert "settings.gifGridAutoplay" in grid and "gridState.isScrollInProgress" in grid
assert "buildMediaThumbRequest(context, item, policy.settledSize, false, fit = fit)" in grid and "is GridEntry.Cell -> sequenceOf(Triple(entry.item, previewPolicy, false))" in grid and "thumbnailRevisionKey()" in thumb
rename = (root / "feature/tools/BatchRenameDialog.kt").read_text()
assert "ModalBottomSheet(" in rename and "RayaPhotoPicker(" in rename
assert "RayaAlertDialog(" not in rename and "stillVisible(request)" in rename
assert "StartIntentSenderForResult" not in rename and 'rememberBrokerConsent("batch-rename")' in rename
assert "applyBatchRename(context, request)" in rename
picker = (root / "ui/components/RayaPhotoPicker.kt").read_text()
# Picker stays a lazy grid; columns are deterministic from width (bounded
# 3..8 in RayaControlGeometry) so tiles never reflow while scrolling, and
# the hold-drag gesture locks to the same column count.
# Index readiness must change only content, never replace a dialog.
assert picker.count("ModalBottomSheet(") == 1
picker_body = picker.split("internal fun RayaPhotoPicker(", 1)[1].split("internal fun RayaToolMediaPicker(", 1)[0]
assert picker_body.count("RayaPickerSheet(onDismiss)") == 1
assert picker_body.index("RayaPickerSheet(onDismiss)") < picker_body.index("if (index == null)")
assert "return@RayaPickerSheet" in picker_body
assert "LazyVerticalGrid(" in picker and "columns = GridCells.Fixed(pickerColumns)" in picker
assert "val pickerColumns = RayaControlGeometry.pickerColumns(" in picker
controls = (root / "ui/components/RayaControls.kt").read_text()
# QA #39: a root-overlay glass track samples foreground sibling labels.
segmented = controls.split("fun <T> RayaSegmented(", 1)[1].split("@Composable", 1)[0]
assert ".rayaGlass(" not in segmented
assert ".background(colors.surfaceContainer, PillShape)" in segmented
assert "if (atHome && drawerObscuresHome) Modifier" in main
assert "else Modifier.clearAndSetSemantics {}" in main
assert "fun pickerColumns(widthDp: Float): Int" in controls and "coerceIn(3, 8)" in controls
assert "columns = pickerColumns, minColumns = pickerColumns, maxColumns = pickerColumns" in picker
assert "withContext(Dispatchers.Default)" in picker and "rememberGridGestureModifier(" in picker
assert "ContactSheet" not in tools and not (root / "feature/tools/ContactSheetDialog.kt").exists()
# Predictive preview keeps destination canvases opaque and clipped.
assert "OpaqueRouteDecorator : NavEntryDecorator<Route>" in nav
opaque = nav.split("internal class OpaqueRouteDecorator", 1)[1].split("internal fun activeRouteProvider", 1)[0]
assert "Modifier.fillMaxSize().clipToBounds()" in opaque and "MaterialTheme.colorScheme.background" in opaque and "entry.Content()" in opaque
assert "remember { OpaqueRouteDecorator() }" in main
predictive = nav.split("internal fun predictiveRouteTransition", 1)[1]
assert "slideOutHorizontally" in predictive and "BackEventCompat.EDGE_RIGHT" in predictive
# Gallery routes never shrink their chrome. Shared media owns spatial motion
# for normal and predictive back; unmatched destinations only fade in place.
assert "scaleOut(" not in nav and "scaleIn(" not in nav
assert "galleryUsesStationaryCanvas(leaving, destination)" in predictive
assert "gallerySceneTransition(popping = true, predictive = true)" in predictive
assert "fadeOut(GalleryMotion.media(predictive))" in nav
assert "morphSuppressedEpoch" not in main
assert "LocalGalleryPredictiveMotion provides viewerPredictivePreview" in main
assert "gridOpenIntent.mediaKey == item.key" in main
assert "intent.dispatch(item.key)" in grid
assert "sharedOpenEnabled = false" in (root / "feature/collections/SmartCollections.kt").read_text()
assert "imageModifier = morphModifier" in grid
assert "modifier = imageModifier.fillMaxSize()" in thumb
assert "delayMillis" not in nav
assert "LinearEasing else settleEasing" in motion
viewer = (root / "feature/viewer/ViewerScreen.kt").read_text()
assert "showNativeSurface = !predictiveBackPreview && routeActive && !routeMoving" in viewer
assert "autoplayEligible = isCurrent && isSettled && routeActive && !routeMoving" in viewer
assert "it.first == hdrSource && it.second == hdrRevision" in viewer
assert ".sharedBounds(" not in viewer and viewer.count(".galleryMediaMorph(") == 1
assert "if (!routeMoving) shareLatched = canShare" in viewer
assert "val sharedEnabled = canShare && shareLatched" in viewer
assert 'label = "photoChromeFit"' in viewer
assert "val progress = photoChromeProgress.value.coerceIn" in viewer
assert "animatedStageColor.value.copy(alpha = alpha)" in viewer
assert "videoPosterSharedElementEnabled(isSettled)" in viewer
assert "activity.navigationEventDispatcher.transitionState" in main
assert "NavigationEventTransitionState.InProgress" in main and "viewerPredictivePreview = true" in main
assert "!videoCinema && !overlayOpen && !predictiveBackPreview" not in viewer
assert "fittedMediaSize(width.toFloat(), height.toFloat(), currentAspect)" in viewer
assert "}.then(modifier).graphicsLayer" in viewer
assert "scaleX = scale.value * dragScale" in viewer
assert "translationY = dismissOffset" not in viewer
assert "imageModifier = modifier" in viewer
assert "currentVideoSwipeDown()" in viewer and "currentVideoSwipeUp()" in viewer
# Pending/empty projections cannot consume the one-shot return anchor.
assert "LocalGalleryReturnReady provides returnReadyFor(route)" in nav
assert "!libraryLoading && !reviewingMediaScope && currentMedia != null" in main
assert "route == returnOrigin && backStack.lastOrNull() == route" in main
assert "returnKey != null && interactionEnabled && returnReady" in grid
assert "LaunchedEffect(restoreKey, returnKey, readyGeneration, returnReady)" in grid
assert "val restoreKey = returnKey ?: previewReturnKey" in grid
assert "LocalGalleryPreviewReturnKey provides previewReturnKeyFor(route)" in nav
assert "returnKey != null && readyGeneration.matchesPresentation(currentReadyGeneration)" in grid
assert "returnIndexHint?.takeIf { items.getOrNull(it)?.key == key }" in grid
assert "gridState.requestScrollToItem(entryIndex + headerOffset, offset)" in grid
assert "initialState.rayaMotionRoute()" in main and "targetState.rayaMotionRoute()" in main
assert "entries.lastOrNull()?.metadata?.get(RAYA_ROUTE_METADATA)" in nav
assert "metadata = original.metadata + (RAYA_ROUTE_METADATA to route)" in nav
assert "contentKey = original.contentKey" in nav
assert "galleryUsesStationaryCanvas(from, to)" in nav
assert "activeRouteProvider(backStack, morphScope," in main
assert "LocalRouteActive provides (stack.lastOrNull() == route)" in nav
assert "LocalRouteActive.current && enabled" in (root / "ui/components/RouteBackHandler.kt").read_text()
vm = (root / "RayaViewModel.kt").read_text()
album = (root / "feature/albums/AlbumsScreen.kt").read_text()
assert "buildMediaThumbRequest(context, item, sizePx, animate, placeholderSizePx, fit)" in thumb
assert "buildMediaThumbRequest(context, item, policy.settledSize, false, fit = fit)" in grid and "is GridEntry.Cell -> sequenceOf(Triple(entry.item, previewPolicy, false))" in grid
assert "MediaStoreThumbnailFactory" in thumb
assert "knownBadgeFlags(request.key)" in grid and "thumbnailAiDetection(null, item.name)" in grid
assert "request.disk.takeUnless { request.filenameAi }" in grid
assert "BadgeObservationDisk.restore(misses, versions)" in grid
assert "gridState.isScrollInProgress" in grid and "scanBadgeFlags(context, request.item)" in grid
assert grid.count("scanBadgeFlags(context,") == 1
# Location stays in privacy details; no per-thumbnail GPS parsing or preference.
badge = (root / "ui/components/ThumbnailBadge.kt").read_text()
trace = (root / "data/ExifTrace.kt").read_text()
scan = trace.split("suspend fun scanBadgeFlags", 1)[1].split("suspend fun scanUriTraces", 1)[0]
assert "badgeGps" not in grid + prefs and "identityGps" not in grid + thumb
assert "gpsLabel" not in badge and "hasGpsHeaderMarker" not in scan and "ExifInterface(" not in scan
assert "val latLong = exif.latLong" in trace
assert "rememberGalleryPreviewSize" not in grid and "val previewSize = previewPolicy.settledSize" in grid
assert "scale(if (fit) Scale.FIT else Scale.FILL)" in thumb
assert "(!fit || item.width > 0 && item.height > 0)" in thumb
provider = (root / "data/MediaStoreThumbnail.kt").read_text()
assert "providerThumbnailAccepted(plan, bitmap.width, bitmap.height)" in provider
assert "outputRatio / ratio !in .88f..1.12f" in provider
assert "allowProvider = !fit" in thumb and "fitSuffix" in thumb
assert "entry.block.aspectRatios != null)" in grid
assert "SharingStarted.WhileSubscribed(5_000L, 0L)" not in vm
assert "val flatPresentation" in grid and "object : AbstractList<GridEntry>(), IndexedGridRows" in grid
assert "GroupedGridIndex" in grid and "GalleryPreviewPolicy.resolve" in grid
assert "val albumSnapshot by vm.albumSnapshot" in album
assert "createdFolders.isEmpty()" in album
assert "rememberGalleryPreviewSize" not in album
header = (root / "ui/components/ScrollAwayHeader.kt").read_text()
assert 'subcompose("connected-top-chrome")' in header and "drawRect(surface" in header
assert not (root / "ui/components/GalleryGlass.kt").exists()
assert not (root / "data/GalleryGlassMode.kt").exists()
active = "\n".join(path.read_text() for path in root.rglob("*.kt"))
assert all(name not in active for name in ("GalleryGlassHost", "galleryGlassSource", "renderGalleryGlass", "resolveGalleryGlassMaterial", "com.kyant.backdrop", "navigation-glass"))
assert 'val galleryGlassMode:' not in prefs
assert 'implementation(libs.kyant.backdrop)' not in (root.parents[6] / "app/build.gradle.kts").read_text()

# Restore 1.0's single dock glass without sampling for selection/rail/high contrast.
bottom_bar = (root / "ui/components/BottomBar.kt").read_text()
dock = bottom_bar.split("private fun DockedActionBar(", 1)[1].split("fun RegisterSelection(", 1)[0]
assert "glassEnabled && !highContrast && !opaque" in dock
assert "if (glassActive) Modifier.rayaBarGlass(enabled = true)" in dock
assert "palette.surface.copy(alpha = 0.97f)" in dock
assert "bottom = navBottom + DockGeometry.outerBottom" in dock
assert "opaque = mode == BottomBarMode.Seleksi" in bottom_bar
assert "DockedActionBar(height = bottomChromeHeight(false, true, effectiveChromeFontScale()), opaque = true)" in bottom_bar
assert "val homeGlassEnabled = atHome && !useRail && !hideTabNavigation &&" in main
assert "vmSelected.isEmpty() && !prefs.settings.highContrast" in main
assert "glassEnabled = homeGlassEnabled" in main
assert "LiquidGlassTheme(" in (root / "ui/theme/Theme.kt").read_text()
glass = (root / "ui/components/RayaGlass.kt").read_text()
assert "glassEffect(" in glass and "Glass.Regular.clarity(" in glass
assert "haze" not in glass.lower()
# Reference sRGB tint calculation only (not GPU output). Check normal and
# monochrome neutral foregrounds against adversarial black/white photos.
def srgb_lum(rgb):
    linear = [v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4 for v in rgb]
    return sum(c * w for c, w in zip(linear, (0.2126, 0.7152, 0.0722)))

def reference_tint_contrast(surface, foreground, tint, backdrop, fg_alpha=0.82):
    # Inactive dock labels are onSurface at 82% over the glass tint;
    # active labels are white on the opaque primary pill.
    bg = [s * tint + backdrop * (1 - tint) for s in surface]
    fg = [c * fg_alpha + b * (1 - fg_alpha) for c, b in zip(foreground, bg)]
    lum = sorted((srgb_lum([c / 255 for c in bg]), srgb_lum([c / 255 for c in fg])))
    return (lum[1] + 0.05) / (lum[0] + 0.05)

for surface, foreground, tint, backdrop in (
    ((22, 29, 66), (242, 244, 255), 0.72, 255),
    ((0, 0, 0), (242, 244, 255), 0.72, 255),
    ((18, 18, 18), (242, 242, 242), 0.72, 255),
    ((255, 255, 255), (19, 26, 58), 0.66, 0),
    ((250, 250, 250), (20, 20, 20), 0.66, 0),
):
    assert reference_tint_contrast(surface, foreground, tint, backdrop) >= 4.5
auto = (root / "feature/collections/AutoCollections.kt").read_text()
enqueue = auto.split("fun enqueue(context:", 1)[1].split("private fun enqueueInternal(", 1)[0]
assert "restartQueued" not in enqueue
assert "aiReviewProgress(progress, scanned + unreadableCount, total)" in ai_sheet
assert "var selected by remember {" in ai_sheet and "var index by remember(items)" in ai_sheet

# Startup path: query starts before first composition, no artificial
# delay, no redundant resume scan, first chunk paints before full load.
assert "vm.requestInitialLoad()" in main and "delay(100)" not in main
assert "startupLoadAction(previous, access, reviewingMediaScope)" in main
assert "setKeepOnScreenCondition" in main and "1_200" in main
repo = (root / "data/MediaRepository.kt").read_text()
assert "FIRST_CHUNK_ROWS = 360" in repo and "onFirstChunk" in repo
assert "libraryComplete" in vm and "coldPaint" in vm
loading = (root / "ui/components/GalleryLoading.kt").read_text()
assert "skeletonColumns" in loading and "SkeletonGrid" in loading

print("PASS: adaptive Tools/You; instantaneous thumbnails; idle-only optional gallery animation; revision-aware cache.")

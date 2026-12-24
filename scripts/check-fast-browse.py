"""Guard the deliberate no-animation defaults on the hot browsing path."""
from pathlib import Path

root = Path(__file__).resolve().parents[1] / "app/src/main/java/com/limaraya/raya"
tools = (root / "feature/tools/ToolsScreen.kt").read_text()
grid = (root / "ui/components/MediaGrid.kt").read_text()
you = (root / "feature/collections/CollectionsScreen.kt").read_text()
thumb = (root / "ui/components/Thumb.kt").read_text()
prefs = (root / "data/Prefs.kt").read_text()
main = (root / "MainActivity.kt").read_text()

assert "LazyColumn(" in tools and "toolGridColumns(maxWidth.value, fontScale)" in tools
assert "Modifier.fillMaxWidth().height(IntrinsicSize.Min)" in tools
assert "Modifier.weight(1f).fillMaxHeight()" in tools
assert "repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }" in tools
assert "minLines =" not in tools
assert "val fontScale = LocalDensity.current.fontScale" in tools
assert 'contentType = { "tool-row" }' in tools
assert 'key = "group:pinned", contentType = "heading"' in tools
# Personal shortcuts use the same lazy grid, never a full-width last row.
assert "columns = GridCells.Fixed(columns)" in you
personal = [line for line in you.splitlines() if 'items(youLayout.shortcuts,' in line]
assert len(personal) == 1 and 'key = { "personal:${it.name}" }' in personal[0] and "span" not in personal[0]
personal_layout = (root / "feature/collections/YouPersonalization.kt").read_text()
assert "enum class YouShortcut { Favorites, Vault, Archive, Trash, QuickReview, Memories }" in personal_layout
assert "val shortcuts: List<YouShortcut> = YouShortcut.entries.toList()" in personal_layout
assert "YouShortcut.QuickReview ->" in you and "YouShortcut.Memories ->" in you
assert 'R.drawable.ic_raya_check_square_light' in you
assert 'Button(onClick = create, modifier = Modifier.heightIn(min = Bloom.target))' in you
assert 'collectionOptionsMenu' in you and 'openedUtility = "backup"' in you
assert ".animateItem(" not in tools and ".animateItem(" not in grid and ".animateItem(" not in you
# Only the current origin photo may register shared bounds; never every tile.
assert "SharedTransitionLayout {" in main and grid.count(".sharedBounds(") == 1
assert "entry.item.key == morphKey && !selectionMode" in grid
assert "route == viewerOrigin" in main and "LocalGalleryMorphKey provides morphKeyFor(route)" in main
assert ".crossfade(false)" in thumb
assert "val gifGridAutoplay: Boolean = false" in prefs
assert "settings.gifGridAutoplay" in grid and "gridState.isScrollInProgress" in grid
assert "buildMediaThumbRequest(context, item, policy.settledSize, false, fit = fit)" in grid and "is GridEntry.Cell -> sequenceOf(Triple(entry.item, previewPolicy, false))" in grid and "thumbnailRevisionKey()" in thumb
rename = (root / "feature/tools/BatchRenameDialog.kt").read_text()
assert "ModalBottomSheet(" in rename and "LazyVerticalGrid(" in rename
assert "GridCells.Adaptive" in rename and "GridItemSpan(maxLineSpan)" in rename
assert "RayaAlertDialog(" not in rename and "selectedOrder" in rename
assert "ContactSheet" not in tools and not (root / "feature/tools/ContactSheetDialog.kt").exists()
# Predictive preview keeps destination canvases opaque and clipped.
assert "OpaqueRouteDecorator : NavEntryDecorator<Route>" in main
opaque = main.split("private class OpaqueRouteDecorator", 1)[1].split("private fun predictiveRouteTransition", 1)[0]
assert "Modifier.fillMaxSize().clipToBounds()" in opaque and "MaterialTheme.colorScheme.background" in opaque and "entry.Content()" in opaque
assert "remember { OpaqueRouteDecorator() }" in main
predictive = main.split("private fun predictiveRouteTransition", 1)[1].split("class MainActivity", 1)[0]
assert "slideOutHorizontally" in predictive and "BackEventCompat.EDGE_RIGHT" in predictive
# Predictive back seeks one opaque outgoing route, not two transparent pages.
assert "fadeIn(" not in predictive and "fadeOut(" not in predictive
assert predictive.count("scaleOut(") == 1
assert "motion == MotionMode.Penuh && viewing" in predictive
assert "EnterTransition.None togetherWith scaleOut(tween(220" in predictive
viewer = (root / "feature/viewer/ViewerScreen.kt").read_text()
assert "showNativeSurface = !predictiveBackPreview && routeActive" in viewer
assert "videoPosterSharedElementEnabled(isSettled)" in viewer
assert "activity.navigationEventDispatcher.transitionState" in main
assert "NavigationEventTransitionState.InProgress" in main and "morphSuppressedEpoch = morphEpoch" in main
assert main.count("morphSuppressedEpoch != morphEpoch") == 2
# Pending/empty projections cannot consume the one-shot return anchor.
assert "LocalGalleryReturnReady provides returnReadyFor(route)" in main
assert "!libraryLoading && !reviewingMediaScope && currentMedia != null" in main
assert "route == returnOrigin && backStack.lastOrNull() == route" in main
assert "returnKey != null && interactionEnabled && returnReady" in grid
assert "LaunchedEffect(returnKey, readyGeneration, returnReady)" in grid
assert "predictiveRouteTransition(motion, swipeEdge, backStack.lastOrNull() == Route.Viewer)" in main
assert "activeRouteProvider(backStack, morphScope," in main
assert "LocalRouteActive provides (stack.lastOrNull() == route)" in main
assert "LocalRouteActive.current && enabled" in (root / "ui/components/RouteBackHandler.kt").read_text()
vm = (root / "RayaViewModel.kt").read_text()
album = (root / "feature/albums/AlbumsScreen.kt").read_text()
assert "buildMediaThumbRequest(context, item, sizePx, animate, placeholderSizePx, fit)" in thumb
assert "buildMediaThumbRequest(context, item, policy.settledSize, false, fit = fit)" in grid and "is GridEntry.Cell -> sequenceOf(Triple(entry.item, previewPolicy, false))" in grid
assert "MediaStoreThumbnailFactory" in thumb
assert "knownBadgeFlags(request.key)" in grid and "thumbnailAiDetection(null, item.name)" in grid
assert "ai && !filenameAi" in grid
assert "BadgeObservationDisk.restore(misses, versions)" in grid
assert "gridState.isScrollInProgress" in grid and "scanBadgeFlags(context, request.item, request.key.gps, request.key.ai)" in grid
assert grid.count("scanBadgeFlags(context,") == 1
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
assert "if (host.useMovingScrim) this else this.layerBackdrop(backdrop)" in (root / "ui/components/GalleryGlass.kt").read_text()

print("PASS: adaptive Tools/You; instantaneous thumbnails; idle-only optional gallery animation; revision-aware cache.")

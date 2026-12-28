package com.limaraya.raya.ui.components

import com.limaraya.raya.data.t

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.limaraya.raya.R
import com.limaraya.raya.data.BottomBarMode
import com.limaraya.raya.data.normalizeTabOrder
import com.limaraya.raya.data.tabAtBarPosition
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.isOverflowOnly
import com.limaraya.raya.data.bottomBarMode
import com.limaraya.raya.data.selectionActionSlots
import com.limaraya.raya.data.showSelectionActionLabels
import com.limaraya.raya.data.selectionActionLayout
import com.limaraya.raya.ui.theme.LocalMotionMode
import com.limaraya.raya.ui.theme.Bloom
import androidx.compose.foundation.selection.selectableGroup

/**
 * Tinggi bar bawah rata tepi (tanpa margin melayang), anatomi
 * ShortNavigationBar Material 3 Expressive yang diadaptasi ala X:
 * full-width menempel tepi bawah, garis rambut di atas, ikon terisi
 * untuk tab aktif. Semua pemakai (grid inset lewat galleryBottomInset,
 * scrub, selection bar rute) membaca angka ini lewat
 * bottomChromeHeight, jadi tidak ada yang lompat.
 */
val BottomBarHeight: Dp = 64.dp
val BottomBarHeightLarge: Dp = 72.dp

/**
 * Geometri bar rata tepi, satu sumber untuk bar, indikator, ripple,
 * dan target sentuh. Di 390dp: bar 390x64dp sudut nol, item 78dp,
 * indikator aktif pill 56x32dp di belakang ikon 24dp, label 12sp di
 * bawahnya — anatomi ShortNavigationBar M3 Expressive, bukan titik
 * kecil yang hilang di atas glass. Rail memakai indikator yang sama.
 */
internal object DockGeometry {
    val outerHorizontal = 0.dp
    val outerTop = 0.dp
    val outerBottom = 0.dp
    val capsuleHorizontalPadding = 0.dp
    val capsuleVerticalPadding = 0.dp
    val pillInsetHorizontal = 11.dp
    val indicatorWidth = 56.dp
    val indicatorHeight = 32.dp
    val icon = 24.dp
    val iconLabelGap = 2.dp
    /** Label bar 12sp standar navigasi; diskalakan mengikuti preferensi font. */
    const val labelFontSizeSp = 12f
    const val labelLineHeightRatio = 1.2f
    // Rail anatomy (M3 navigation rail): indikator 56x32dp di belakang
    // ikon saja, label di bawahnya. Item 52dp, compact 48dp.
    val railIndicatorWidth = 56.dp
    val railIndicatorHeight = 32.dp
    val railCompactIndicatorHeight = 28.dp
    val railItemHeight = 52.dp
    val railCompactItemHeight = 48.dp

    fun capsuleWidth(containerWidth: Dp): Dp = containerWidth

    fun capsuleHeight(chromeHeight: Dp): Dp = chromeHeight

    /** Bar rata tepi tidak punya radius. */
    fun capsuleRadius(chromeHeight: Dp): Dp = 0.dp

    fun itemWidth(containerWidth: Dp, count: Int): Dp = containerWidth / count

    /** Lebar wash tekan/fokus di dalam item. */
    fun pillWidth(containerWidth: Dp, count: Int): Dp =
        itemWidth(containerWidth, count) - pillInsetHorizontal * 2

    fun pillHeight(chromeHeight: Dp): Dp = chromeHeight - 8.dp

    /** Tinggi target sentuh: seluruh tinggi bar, selalu >= 48dp. */
    fun touchHeight(chromeHeight: Dp): Dp = chromeHeight
}

internal fun bottomChromeHeight(largeTargets: Boolean, labels: Boolean, fontScale: Float): Dp {
    val base = if (largeTargets) BottomBarHeightLarge else BottomBarHeight
    // FontScale combines system accessibility and the independent app preference.
    // On extreme compact bars reserve a full active label line without
    // shrinking the four independently tappable icon targets below 48dp:
    // icon row keeps the base height, the label line is added on top.
    if (!labels || fontScale <= 1.3f) return base
    val scaled = base + ((fontScale - 1.3f) * 28f).coerceAtMost(36f).dp
    return if (fontScale >= 1.6f) maxOf(scaled, base + compactDockLabelHeight(fontScale)) else scaled
}

internal fun compactDockLabels(itemWidthDp: Float, fontScale: Float): Boolean =
    fontScale >= 1.6f && itemWidthDp < 46f * fontScale

private fun compactDockLabelHeight(fontScale: Float): Dp =
    (16f * fontScale).coerceIn(24f, 42f).dp


@Composable
private fun effectiveChromeFontScale(): Float =
    androidx.compose.ui.platform.LocalDensity.current.fontScale *
        (MaterialTheme.typography.labelSmall.fontSize.value / 11f)

/** Ukuran label dock mengikuti skala font aplikasi (labelSmall 11sp = 1x, lantai 12sp). */
@Composable
internal fun dockLabelFontSizeSp(): Float =
    DockGeometry.labelFontSizeSp *
        (MaterialTheme.typography.labelSmall.fontSize.value / 11f)

@Composable
internal fun dockLabelStyle() = MaterialTheme.typography.labelSmall.copy(
    fontSize = dockLabelFontSizeSp().sp,
    lineHeight = (dockLabelFontSizeSp() * DockGeometry.labelLineHeightRatio).sp,
)

/** Actual dock geometry, shared by every Home page. The body remains behind
 * the dock; only the end of the scrollable list reserves this much space. */
@Composable
internal fun galleryBottomInset(visible: Boolean, largeTargets: Boolean, labels: Boolean): Dp =
    if (!visible) 8.dp else bottomChromeHeight(largeTargets, labels, effectiveChromeFontScale()) +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp

/** Satu aksi seleksi: id logika + tampilan + handler permukaan asal. */
data class SelectionAction(
    val id: SelectionActionId,
    @DrawableRes val icon: Int,
    val label: String,
    val destructive: Boolean = false,
    val shortLabel: String? = null,
    val onClick: () -> Unit,
)

/**
 * Keadaan seleksi yang didaftarkan permukaan aktif (timeline/album
 * detail/cari/sampah/tools) ke bar bawah tunggal. Handler harus stabil
 * (membaca state terbaru lewat rememberUpdatedState di permukaan asal)
 * agar pendaftaran tidak memicu recompose berputar.
 */
data class SelectionBarState(
    val count: Int,
    val onClose: () -> Unit,
    val actions: List<SelectionAction>,
    /** Teks kecil di bawah hitungan, mis. "Membebaskan 12 MB". */
    val subtitle: String? = null,
    /** Valid selection at tap time. A stale surface returns no items. */
    val currentItems: (() -> List<MediaItem>)? = null,
)

/** Ikon menu utama. */
@DrawableRes
fun tabIcon(tab: RayaTab, selected: Boolean = false): Int = when (tab) {
    RayaTab.Timeline -> if (selected) R.drawable.ic_raya_grid_four_fill else R.drawable.ic_raya_grid_four_light
    RayaTab.Search -> if (selected) R.drawable.ic_raya_magnifying_glass_fill else R.drawable.ic_raya_magnifying_glass_light
    RayaTab.Album -> if (selected) R.drawable.ic_raya_folder_fill else R.drawable.ic_raya_folder_light
    RayaTab.Tools -> if (selected) R.drawable.ic_raya_wrench_fill else R.drawable.ic_raya_wrench_light
    RayaTab.Collections -> if (selected) R.drawable.ic_raya_user_circle_fill else R.drawable.ic_raya_user_circle_light
}

/**
 * One flat edge-to-edge glass bar for navigation and selection,
 * including the system gesture inset. Tidak melayang, tidak kapsul.
 */
@Composable
fun RayaBottomBar(
    tab: RayaTab,
    onTab: (RayaTab) -> Unit,
    order: List<RayaTab>,
    selection: SelectionBarState?,
    largeTargets: Boolean,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    modifier: Modifier = Modifier,
    highContrast: Boolean = false,
    showLabels: Boolean = true,
    toolsBusy: Boolean = false,
) {
    val motion = LocalMotionMode.current
    val mode = bottomBarMode(selection?.count ?: 0, selection != null)
    // Tahan seleksi terakhir selama morph keluar agar bar tidak kosong
    // berkedip di tengah animasi.
    var lastSelection by remember { mutableStateOf(selection) }
    androidx.compose.runtime.LaunchedEffect(selection) {
        if (selection != null) lastSelection = selection
    }
    val fontScale = effectiveChromeFontScale()
    val height = bottomChromeHeight(largeTargets, showLabels || mode == BottomBarMode.Seleksi, fontScale)
    DockedActionBar(modifier = modifier, height = height, highContrast = highContrast,
        opaque = mode == BottomBarMode.Seleksi) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                val enter = when (motion) {
                    MotionMode.Penuh -> fadeIn(motionEffectsSpec(motion)) + slideInVertically(GalleryMotion.chrome(motion)) { it / 3 }
                    MotionMode.Ringan -> fadeIn(motionEffectsSpec(motion))
                    MotionMode.Mati -> EnterTransition.None
                }
                val exit = when (motion) {
                    MotionMode.Penuh -> fadeOut(motionEffectsSpec(motion)) + slideOutVertically(GalleryMotion.chrome(motion)) { -it / 3 }
                    MotionMode.Ringan -> fadeOut(motionEffectsSpec(motion))
                    MotionMode.Mati -> ExitTransition.None
                }
                enter.togetherWith(exit)
            },
            label = "bottomBarMorph",
        ) { targetMode ->
            when (targetMode) {
                BottomBarMode.Navigasi -> NavRow(
                    tab = tab,
                    highContrast = highContrast,
                    showLabels = showLabels,
                    onTab = onTab,
                    order = order,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                    toolsBusy = toolsBusy,
                )
                BottomBarMode.Seleksi -> {
                    val shown = selection ?: lastSelection
                    if (shown != null) {
                        SelectionBarContent(
                            state = shown,
                            active = selection != null,
                            hapticsEnabled = hapticsEnabled,
                            hapticIntensity = hapticIntensity,
                        )
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun NavRow(
    tab: RayaTab,
    highContrast: Boolean,
    showLabels: Boolean,
    onTab: (RayaTab) -> Unit,
    order: List<RayaTab>,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    toolsBusy: Boolean,
) {
    val motion = LocalMotionMode.current
    val haptics = LocalHapticFeedback.current
    val tabs = remember(order) { normalizeTabOrder(order) }
    val activeTab by rememberUpdatedState(tab)
    val navigate by rememberUpdatedState(onTab)
    val hapticOn by rememberUpdatedState(hapticsEnabled)
    val hapticPower by rememberUpdatedState(hapticIntensity)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var hovered by remember(tabs) { mutableStateOf<RayaTab?>(null) }
    val shownTab = hovered ?: tab
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val itemWidth = maxWidth / tabs.size
        val fontScale = effectiveChromeFontScale()
        val compactLabels = showLabels && compactDockLabels(itemWidth.value, fontScale)
        val labelLine = if (compactLabels) compactDockLabelHeight(fontScale) else 0.dp
        // Indikator aktif pill M3 Expressive + ikon terisi + label
        // semibold; scrub tahan-geser tetap mempratinjau tab dilewati.
        Row(
            Modifier.fillMaxSize().padding(bottom = labelLine).selectableGroup().pointerInput(tabs, rtl) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                    if (held.id != down.id) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val anchor = held.position
                    var scrubbed = false
                    var cancelled = false
                    var released = false
                    if (hapticOn) haptics.performHapticFeedback(hapticType(hapticPower, longPress = true))
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == held.id } ?: break
                            val delta = change.position - anchor
                            val otherFinger = event.changes.any { it.id != held.id && it.pressed }
                            if (cancelTabScrub(change.position.x, change.position.y, size.width, size.height,
                                    slop, delta.x, delta.y, scrubbed, otherFinger)) {
                                cancelled = true
                                hovered = null
                            }
                            if (!cancelled && (abs(delta.x) > slop || scrubbed)) {
                                scrubbed = true
                                val target = tabAtBarPosition(tabs, change.position.x, size.width, rtl)
                                if (target != hovered) {
                                    hovered = target
                                    if (hapticOn && target != null && target != activeTab)
                                        haptics.performHapticFeedback(hapticType(hapticPower, longPress = false))
                                }
                            }
                            change.consume()
                            if (!change.pressed) { released = true; break }
                        }
                        if (released && !cancelled) {
                            // Urutan tab tetap; tahan tanpa geser memilih tab itu.
                            val target = if (scrubbed) hovered
                                else tabAtBarPosition(tabs, anchor.x, size.width, rtl)
                            target?.takeIf { it != activeTab }?.let(navigate)
                        }
                    } finally {
                        hovered = null
                    }
                }
            },
        ) {
            tabs.forEach { option -> key(option) {
                val selectedTab = tab == option
                val highlighted = shownTab == option
                val interaction = remember(option) { MutableInteractionSource() }
                val iconScale by animateFloatAsState(
                    if (highlighted && motion == MotionMode.Penuh) 1.08f else 1f,
                    motionSpec(motion), label = "navIconScale",
                )
                val tint by animateColorAsState(
                    if (highlighted) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    motionEffectsSpec(motion), label = "navTint",
                )
                // Touch bounds are the whole item (78,5x48dp at 390dp);
                // press/focus feedback is painted on the inset pill
                // (70,5x44dp), exactly where the active indicator sits.
                val dockPressed by interaction.collectIsPressedAsState()
                val dockFocused by interaction.collectIsFocusedAsState()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                Box(
                    Modifier.fillMaxSize()
                        .pressScale(interaction, pressedScale = .96f)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Tab) {
                            if (hapticsEnabled && !selectedTab) {
                                haptics.performHapticFeedback(hapticType(hapticIntensity, longPress = false))
                            }
                            onTab(option)
                        }
                        .semantics {
                            role = Role.Tab
                            selected = selectedTab
                            if (option == RayaTab.Tools && toolsBusy) stateDescription = t("Processing files", "Memproses file")
                            if (!showLabels || compactLabels) contentDescription = option.label
                        },
                ) {
                    if (dockPressed || dockFocused) Box(
                        Modifier.align(Alignment.TopCenter)
                            .padding(top = 4.dp)
                            .width(DockGeometry.indicatorWidth)
                            .height(DockGeometry.indicatorHeight)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    )
                Column(
                    Modifier.fillMaxSize().padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(DockGeometry.iconLabelGap, Alignment.CenterVertically),
                ) {
                    // Indikator aktif M3 Expressive: pill 56x32
                    // secondaryContainer di belakang ikon. Ini yang
                    // bikin tab aktif kebaca sekilas di atas glass.
                    Box(
                        Modifier.width(DockGeometry.indicatorWidth)
                            .height(DockGeometry.indicatorHeight)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        RayaIcon(
                            tabIcon(option, highlighted), contentDescription = null,
                            modifier = Modifier.size(DockGeometry.icon).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                            tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else tint,
                        )
                        if (option == RayaTab.Tools && toolsBusy) ToolActivityDot(
                            Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 2.dp),
                        )
                    }
                    if (showLabels && !compactLabels) Text(
                        option.label, modifier = Modifier.padding(horizontal = 2.dp),
                        style = dockLabelStyle(),
                        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (highlighted) MaterialTheme.colorScheme.primary else tint,
                        autoSize = if (effectiveChromeFontScale() > 1.3f)
                            TextAutoSize.StepBased(minFontSize = 9.sp,
                                maxFontSize = dockLabelFontSizeSp().coerceAtLeast(9f).sp,
                                stepSize = .5.sp) else null,
                        textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                }
                }
            } }
        }
        if (compactLabels) {
            // TalkBack gets each tab's full accessible name above; this is
            // a visual label of the current/previewed tab, not another action.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(labelLine)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    shownTab.label,
                    style = dockLabelStyle(),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Isi selection bar: X + "N terpilih" + aksi primer + overflow.
 * Dipakai bar morph di Home dan bar rute (album detail/sampah/cleanup)
 * agar bentuk dan tingginya persis sama di semua permukaan.
 */
@Composable
fun SelectionBarContent(
    state: SelectionBarState,
    active: Boolean = true,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
) {
    val haptics = LocalHapticFeedback.current
    fun tick() {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                hapticType(hapticIntensity, longPress = false),
            )
        }
    }
    // Dedupe: permukaan bisa mendaftarkan id sama dua kali (mis. aksi
    // koleksi + aksi bawaan); associateBy/getValue dengan duplikat dan
    // menu berisi kunci ganda pernah bikin crash saat More diklik.
    val actions = state.actions.distinctBy { it.id }
    val ids = actions.map { it.id }
    val byId = actions.associateBy { it.id }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Keep room for the count, and reserve a slot for the overflow on narrow displays.
        val fontScale = effectiveChromeFontScale()
        val slots = selectionActionSlots(maxWidth.value, fontScale)
        val hasOverflow = ids.size > slots || ids.any(SelectionActionId::isOverflowOnly)
        val (primaryIds, overflowIds) = selectionActionLayout(ids, slots - if (hasOverflow) 1 else 0)
        val moreLabel = t("More", "Lainnya")
        fun displayLabel(action: SelectionAction): String =
            action.shortLabel ?: action.label
        val labelStyle = MaterialTheme.typography.labelSmall
        val measurer = rememberTextMeasurer()
        val labelWidth = with(LocalDensity.current) { 50.dp.roundToPx() }
        val labels = primaryIds.map { displayLabel(byId.getValue(it)) } +
            if (overflowIds.isNotEmpty()) listOf(moreLabel) else emptyList()
        // Use the real font metrics, not a guessed number of characters.
        // If one label cannot fit, keep the entire row icon-only with full
        // accessible descriptions. This also handles custom font scaling.
        val showActionLabels = showSelectionActionLabels(maxWidth.value, fontScale) &&
            labels.all { label ->
                !measurer.measure(
                    AnnotatedString(label), style = labelStyle, maxLines = 1,
                    softWrap = false, constraints = Constraints(maxWidth = labelWidth),
                ).hasVisualOverflow
            }
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIconButton(
                icon = R.drawable.ic_raya_x_regular,
                label = t("Close selection", "Tutup seleksi"),
                showLabel = false,
                width = Bloom.target,
                circleBackground = true,
            ) {
                if (active) { tick(); state.onClose() }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 2.dp, end = 4.dp),
            ) {
                Text(
                    t("${state.count} selected", "${state.count} terpilih"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.subtitle != null) {
                    Text(
                        state.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            primaryIds.forEach { id ->
                val action = byId.getValue(id)
                BarIconButton(
                    icon = action.icon,
                    label = action.label,
                    visibleLabel = displayLabel(action),
                    showLabel = showActionLabels,
                    width = 52.dp,
                    tint = if (action.destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                ) {
                    if (active) { tick(); action.onClick() }
                }
            }
            if (overflowIds.isNotEmpty()) {
                var menuOpen by remember(active) { mutableStateOf(false) }
                BarIconButton(
                    icon = R.drawable.ic_raya_dots_three_light,
                    label = moreLabel,
                    showLabel = showActionLabels,
                    width = 52.dp,
                ) { if (active) menuOpen = true }
                if (menuOpen && active) {
                    SelectionActionsSheet(
                        actions = overflowIds.map { byId.getValue(it) },
                        onDismiss = { menuOpen = false },
                        onAction = { action ->
                            menuOpen = false
                            tick()
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}

/** A bounded, fully open action sheet; compact grids reveal more actions
 * immediately, with a scroll cue only when content actually overflows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionActionsSheet(
    actions: List<SelectionAction>,
    onDismiss: () -> Unit,
    onAction: (SelectionAction) -> Unit,
) {
    val scroll = rememberScrollState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                t("More actions", "Aksi lainnya"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp).semantics { heading() },
            )
            // Satu kolom kartu grup; Batal terpisah di bawah, selalu terlihat.
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                    // If an exceptionally narrow window has no primary slot,
                    // keep ordinary Delete at the top; permanent deletion
                    // remains a separate, confirmed action.
                    val ordered = actions.sortedBy {
                        when {
                            it.id == SelectionActionId.Hapus -> 0
                            it.destructive -> 2
                            else -> 1
                        }
                    }
                    ordered.forEachIndexed { index, action ->
                        val ink = if (action.destructive) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        if (index > 0) HorizontalDivider(
                            Modifier.padding(start = 48.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .56f),
                        )
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .clickable(role = Role.Button) { onAction(action) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RayaIcon(action.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = ink)
                            Text(action.label, style = MaterialTheme.typography.bodyLarge, color = ink)
                        }
                    }
                }
            }
            if (scroll.canScrollForward) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        t("Scroll for more ↓", "Gulir untuk lainnya ↓"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    t("Cancel", "Batal"),
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BarIconButton(
    @DrawableRes icon: Int,
    label: String,
    showLabel: Boolean,
    width: Dp,
    visibleLabel: String = label,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    circleBackground: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember(label) { MutableInteractionSource() }
    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .rippleClip()
            .pressScale(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement =
            androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (circleBackground) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                RayaIcon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = tint)
            }
        } else RayaIcon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = tint,
        )
        if (showLabel) {
            Text(
                visibleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Bar seleksi untuk rute tanpa bottom nav (album detail, sampah,
 * cleanup, favorit, arsip): wadah navigasi solid yang sama, muncul/hilang
 * dengan animasi halus, tidak menumpuk bar lain.
 */
@Composable
fun RouteSelectionBar(
    state: SelectionBarState?,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionMode.current
    androidx.compose.animation.AnimatedVisibility(
        visible = state != null,
        enter = when (motion) {
            MotionMode.Penuh -> fadeIn(motionEffectsSpec(motion)) + slideInVertically(GalleryMotion.chrome(motion)) { it / 2 }
            MotionMode.Ringan -> fadeIn(motionEffectsSpec(motion))
            MotionMode.Mati -> EnterTransition.None
        },
        exit = when (motion) {
            MotionMode.Penuh -> fadeOut(motionEffectsSpec(motion)) + slideOutVertically(GalleryMotion.chrome(motion)) { it / 2 }
            MotionMode.Ringan -> fadeOut(motionEffectsSpec(motion))
            MotionMode.Mati -> ExitTransition.None
        },
        modifier = modifier,
    ) {
        // Tahan state terakhir selama animasi keluar agar isi tidak
        // kosong berkedip; state baru menggantikannya.
        var lastState by remember { mutableStateOf(state) }
        androidx.compose.runtime.LaunchedEffect(state) {
            if (state != null) lastState = state
        }
        val shown = state ?: lastState
        if (shown != null) {
            DockedActionBar(height = bottomChromeHeight(false, true, effectiveChromeFontScale()), opaque = true) {
                SelectionBarContent(
                    state = shown,
                    active = state != null,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                )
            }
        }
    }
}

@Composable
private fun DockedActionBar(
    modifier: Modifier = Modifier,
    height: Dp,
    highContrast: Boolean = false,
    opaque: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Bar rata tepi ala X + glass Haze: full-width menempel bawah,
    // garis rambut pemisah di atas, konten scroll di belakangnya dan
    // terlihat terblur lewat glass. Kontras tinggi = permukaan opak
    // tanpa glass. Reserved height satu sumber bottomChromeHeight,
    // jadi grid inset dan scrub konsisten. Inset gesture sistem ikut
    // tertutup glass, bukan strip kosong di bawah bar.
    val palette = MaterialTheme.colorScheme
    val dark = palette.surface.luminance() < 0.5f
    // Bar seleksi selalu opak: rute detail tidak mendaftarkan sumber
    // Haze, jadi glass di sana transparan total dan label aksi hilang
    // di atas foto (screenshot Bobby 27 Des 2026). Navigasi tetap glass.
    val glassActive = !highContrast && !opaque && LocalRayaHazeState.current != null
    Column(
        modifier.fillMaxWidth()
            .then(
                when {
                    highContrast || opaque -> Modifier.background(palette.surface)
                    // Glass menggambar backdrop terblur + tint permukaan;
                    // latar alpha di atasnya akan mematikan efeknya.
                    glassActive -> Modifier.rayaBarGlass(enabled = true)
                    else -> Modifier.background(
                        palette.surface.copy(
                            alpha = if (dark) Bloom.chromeAlphaDark else Bloom.chromeAlpha,
                        ),
                    )
                },
            ),
    ) {
        if (highContrast || opaque) HorizontalDivider(
            thickness = 0.5.dp,
            color = palette.onSurface.copy(alpha = 0.28f),
        )
        Box(Modifier.fillMaxWidth().height(height)) {
            content()
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}

/**
 * Daftarkan keadaan seleksi permukaan aktif ke bar bawah tunggal di
 * Home. Pendaftaran dibersihkan saat permukaan meninggalkan komposisi
 * (ganti tab/rute) agar seleksi sisa tidak menimpa navigasi.
 */
@Composable
fun RegisterSelection(
    state: SelectionBarState?,
    onSelectionChange: (SelectionBarState?) -> Unit,
) {
    androidx.compose.runtime.SideEffect { onSelectionChange(state) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }
}

/** Navigation-level status; no per-progress animation or layout movement. */
@Composable
internal fun ToolActivityDot(modifier: Modifier = Modifier) {
    Box(modifier.size(7.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
}

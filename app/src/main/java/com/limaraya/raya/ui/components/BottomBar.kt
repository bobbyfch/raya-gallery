package com.limaraya.raya.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import com.limaraya.raya.data.t

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.limaraya.raya.R
import com.limaraya.raya.data.BottomBarMode
import com.limaraya.raya.data.normalizeTabOrder
import com.limaraya.raya.data.moveTab
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.RayaTab
import com.limaraya.raya.data.SelectionActionId
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.isOverflowOnly
import com.limaraya.raya.data.bottomBarMode
import com.limaraya.raya.data.selectionActionSlots
import com.limaraya.raya.data.selectionActionLayout
import com.limaraya.raya.ui.theme.LocalMotionMode

/** Tinggi bar bawah ramping: dulu ±84dp (ikon 48 + label + padding
 *  bertumpuk), sekarang 62dp total dengan target sentuh penuh. */
val BottomBarHeight: Dp = 62.dp
val BottomBarHeightLarge: Dp = 70.dp

/** Satu aksi seleksi: id logika + tampilan + handler permukaan asal. */
data class SelectionAction(
    val id: SelectionActionId,
    @DrawableRes val icon: Int,
    val label: String,
    val destructive: Boolean = false,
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
fun tabIcon(tab: RayaTab): Int = when (tab) {
    RayaTab.Timeline -> R.drawable.ic_grid_view
    RayaTab.Album -> R.drawable.ic_photo_album
    RayaTab.Tools -> R.drawable.ic_build
    RayaTab.Collections -> R.drawable.ic_dashboard
}

/**
 * Bar bawah tunggal liquid glass. Mode navigasi: 4 menu dengan pill
 * indikator bergeser spring. Mode seleksi: wadah yang SAMA bermorph
 * jadi selection bar (menu hilang sementara) — tidak pernah ada dua
 * bar bertumpuk menutupi aksi seperti bug laporan Bobby.
 */
@Composable
fun RayaBottomBar(
    tab: RayaTab,
    onTab: (RayaTab) -> Unit,
    order: List<RayaTab>,
    onOrderChange: (List<RayaTab>) -> Unit,
    selection: SelectionBarState?,
    showLabels: Boolean,
    largeTargets: Boolean,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
    backdrop: BackdropState?,
    modifier: Modifier = Modifier,
    highContrast: Boolean = false,
) {
    val motion = LocalMotionMode.current
    val mode = bottomBarMode(selection?.count ?: 0, selection != null)
    var editingOrder by remember { mutableStateOf(false) }
    if (editingOrder && mode == BottomBarMode.Navigasi) {
        BottomBarOrderDialog(
            initialOrder = order,
            onDismiss = { editingOrder = false },
            onSave = { next -> onOrderChange(next); editingOrder = false },
        )
    }
    // Tahan seleksi terakhir selama morph keluar agar bar tidak kosong
    // berkedip di tengah animasi.
    var lastSelection by remember { mutableStateOf(selection) }
    androidx.compose.runtime.LaunchedEffect(selection) {
        if (selection != null) lastSelection = selection
    }
    val height = if (largeTargets) BottomBarHeightLarge else BottomBarHeight
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        cornerRadius = height / 2,
        backdrop = backdrop.takeUnless { highContrast },
        solid = highContrast,
        contentPadding = 4.dp,
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (fadeIn(motionSpec(motion)) +
                    slideInVertically(motionSpec(motion)) { it / 3 })
                    .togetherWith(
                        fadeOut(motionSpec(motion)) +
                            slideOutVertically(
                                motionSpec(motion),
                            ) { -it / 3 },
                    )
            },
            label = "bottomBarMorph",
        ) { targetMode ->
            when (targetMode) {
                BottomBarMode.Navigasi -> NavRow(
                    tab = tab,
                    highContrast = highContrast,
                    onTab = onTab,
                    order = order,
                    onEditOrder = { editingOrder = true },
                    onOrderChange = onOrderChange,
                    showLabels = showLabels,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                )
                BottomBarMode.Seleksi -> {
                    val shown = selection ?: lastSelection
                    if (shown != null) {
                        SelectionBarContent(
                            state = shown,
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
    onTab: (RayaTab) -> Unit,
    order: List<RayaTab>,
    onEditOrder: () -> Unit,
    onOrderChange: (List<RayaTab>) -> Unit,
    showLabels: Boolean,
    hapticsEnabled: Boolean,
    hapticIntensity: Int,
) {
    val motion = LocalMotionMode.current
    val haptics = LocalHapticFeedback.current
    val tabs = remember(order) { normalizeTabOrder(order) }
    val commitOrder by rememberUpdatedState(onOrderChange)
    val hapticOn by rememberUpdatedState(hapticsEnabled)
    val hapticPower by rememberUpdatedState(hapticIntensity)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var preview by remember(tabs) { mutableStateOf(tabs) }
    var dragged by remember(tabs) { mutableStateOf<RayaTab?>(null) }
    var draggedPx by remember(tabs) { mutableStateOf(0f) }
    val logicalSign = if (rtl) -1f else 1f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val itemWidth = maxWidth / tabs.size
        val pillWidth = (itemWidth - 10.dp).coerceAtLeast(48.dp)
        val pillOffset by animateDpAsState(
            targetValue = itemWidth * preview.indexOf(tab).coerceAtLeast(0) + (itemWidth - pillWidth) / 2,
            animationSpec = motionSpec(motion),
            label = "navPill",
        )
        val pillCorner by animateDpAsState(
            if (dragged == null) 28.dp else 19.dp, animationSpec = motionSpec(motion), label = "navPillCorner",
        )
        val pillShape = RoundedCornerShape(pillCorner)
        // Pill indikator aktif bergeser spring antar menu.
        Box(
            Modifier
                .offset(x = pillOffset)
                .align(Alignment.CenterStart)
                .width(pillWidth)
                .fillMaxHeight()
                .padding(vertical = 3.dp)
                .clip(pillShape)
                .background(Brush.verticalGradient(listOf(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else .64f),
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (highContrast) 1f else .40f),
                )))
                .border(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .24f), pillShape),
        )
        Row(
            Modifier.fillMaxSize().pointerInput(tabs, rtl) {
                var start = 0
                var rawDx = 0f
                var target = 0
                var gestureOrder = tabs
                detectDragGesturesAfterLongPress(
                    onDragStart = { touch ->
                        // Start from the currently visible arrangement.
                        val width = size.width / tabs.size.toFloat()
                        if (width <= 0f) return@detectDragGesturesAfterLongPress
                        val physical = (touch.x / width).toInt().coerceIn(tabs.indices)
                        start = if (rtl) tabs.lastIndex - physical else physical
                        target = start
                        gestureOrder = preview
                        dragged = gestureOrder[start]
                        rawDx = 0f
                        draggedPx = 0f
                    },
                    onDragCancel = {
                        preview = gestureOrder
                        dragged = null
                        draggedPx = 0f
                    },
                    onDragEnd = {
                        if (dragged != null && preview != gestureOrder) commitOrder(preview)
                        dragged = null
                        draggedPx = 0f
                    },
                    onDrag = { change, delta ->
                        change.consume()
                        val moving = dragged ?: return@detectDragGesturesAfterLongPress
                        val width = size.width / tabs.size.toFloat()
                        if (width <= 0f) return@detectDragGesturesAfterLongPress
                        rawDx += delta.x
                        val center = (start + rawDx * logicalSign / width).coerceIn(0f, tabs.lastIndex.toFloat())
                        draggedPx = (center - tabs.indexOf(moving)) * width * logicalSign
                        val destination = center.roundToInt()
                        if (destination != target) {
                            target = destination
                            preview = moveTab(gestureOrder, moving, destination)
                            if (hapticOn) haptics.performHapticFeedback(hapticType(hapticPower, longPress = false))
                        }
                    },
                )
            },
        ) {
            tabs.forEach { option -> key(tabs, option) {
                val selectedTab = tab == option
                val lifted = option == dragged
                val offset by animateDpAsState(
                    itemWidth * (preview.indexOf(option) - tabs.indexOf(option)),
                    animationSpec = motionSpec(motion), label = "navReorder",
                )
                val interaction = remember(option) { MutableInteractionSource() }
                val iconScale by animateFloatAsState(
                    targetValue = if (motion == MotionMode.Penuh && lifted) 1.18f else if (selectedTab) 1.10f else 1f,
                    animationSpec = motionSpec(motion),
                    label = "navIconScale",
                )
                val tint by animateColorAsState(
                    targetValue = if (selectedTab) {
                        if (highContrast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = motionSpec(motion),
                    label = "navTint",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationX = if (lifted) draggedPx else offset.toPx() * logicalSign }
                        .clip(RoundedCornerShape(50))
                        .pressScale(interaction, pressedScale = 0.92f)
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(),
                            role = Role.Tab,
                            onClick = {
                                if (dragged != null) return@clickable
                                if (hapticsEnabled && !selectedTab) {
                                    haptics.performHapticFeedback(
                                        hapticType(hapticIntensity, longPress = false),
                                    )
                                }
                                onTab(option)
                            },
                        )
                        .semantics {
                            role = Role.Tab
                            selected = selectedTab
                            contentDescription = option.label
                            customActions = listOf(CustomAccessibilityAction(t("Reorder tabs", "Atur urutan tab")) {
                                onEditOrder()
                                true
                            })
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    RayaIcon(
                        tabIcon(option),
                        contentDescription = null,
                        modifier = Modifier
                            .size(23.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        tint = tint,
                    )
                    if (showLabels) {
                        Text(
                            option.label,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (selectedTab) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Medium
                            },
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } }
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
        val slots = selectionActionSlots(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale)
        val hasOverflow = ids.size > slots || ids.any(SelectionActionId::isOverflowOnly)
        val (primaryIds, overflowIds) = selectionActionLayout(ids, slots - if (hasOverflow) 1 else 0)
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarIconButton(
                icon = R.drawable.ic_close,
                label = t("Close selection", "Tutup seleksi"),
                showLabel = false,
                width = 46.dp,
            ) {
                tick()
                state.onClose()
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
                    showLabel = true,
                    width = 52.dp,
                    tint = if (action.destructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                ) {
                    tick()
                    action.onClick()
                }
            }
            if (overflowIds.isNotEmpty()) {
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    BarIconButton(
                        icon = R.drawable.ic_more_vert,
                        label = t("More", "Lainnya"),
                        showLabel = true,
                        width = 52.dp,
                    ) { menuOpen = true }
                    // JANGAN verticalScroll di modifier DropdownMenu: menu
                    // diukur dengan tinggi tak terbatas, scrollable di
                    // dalamnya crash "infinity maximum height constraints"
                    // persis saat More diklik (laporan Bobby). DropdownMenu
                    // Material3 sudah scroll sendiri bila itemnya banyak.
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        overflowIds.forEach { id ->
                            val action = byId.getValue(id)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        action.label,
                                        color = if (action.destructive) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            Color.Unspecified
                                        },
                                    )
                                },
                                leadingIcon = {
                                    RayaIcon(
                                        action.icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (action.destructive) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                onClick = {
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
    }
}

@Composable
private fun BarIconButton(
    @DrawableRes icon: Int,
    label: String,
    showLabel: Boolean,
    width: Dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    val interaction = remember(label) { MutableInteractionSource() }
    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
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
        RayaIcon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = tint,
        )
        if (showLabel) {
            Text(
                label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Bar seleksi untuk rute tanpa bottom nav (album detail, sampah,
 * cleanup, favorit, arsip): wadah glass yang sama, muncul/hilang
 * dengan animasi halus, tidak menumpuk bar lain.
 */
@Composable
fun RouteSelectionBar(
    state: SelectionBarState?,
    hapticsEnabled: Boolean = true,
    hapticIntensity: Int = 2,
    backdrop: BackdropState? = null,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionMode.current
    androidx.compose.animation.AnimatedVisibility(
        visible = state != null,
        enter = fadeIn(motionSpec(motion)) +
            slideInVertically(motionSpec(motion)) { it / 2 },
        exit = fadeOut(motionSpec(motion)) +
            slideOutVertically(motionSpec(motion)) { it / 2 },
        modifier = modifier,
    ) {
        // Tahan state terakhir selama animasi keluar agar isi tidak
        // kosong berkedip; state baru menggantikannya.
        var lastState by remember { mutableStateOf(state) }
        androidx.compose.runtime.LaunchedEffect(state) {
            if (state != null) lastState = state
        }
        val shown = lastState
        if (shown != null) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BottomBarHeight),
                cornerRadius = BottomBarHeight / 2,
                backdrop = backdrop,
                contentPadding = 4.dp,
            ) {
                SelectionBarContent(
                    state = shown,
                    hapticsEnabled = hapticsEnabled,
                    hapticIntensity = hapticIntensity,
                )
            }
        }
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

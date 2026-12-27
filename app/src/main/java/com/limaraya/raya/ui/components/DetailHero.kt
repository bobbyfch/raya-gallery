package com.limaraya.raya.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.SuccessResult
import com.limaraya.raya.R
import com.limaraya.raya.data.I18n
import com.limaraya.raya.data.MediaItem
import com.limaraya.raya.data.MotionMode
import com.limaraya.raya.data.t
import com.limaraya.raya.ui.theme.Bloom
import com.limaraya.raya.ui.theme.LocalMotionMode
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/**
 * Keadaan hero detail yang dibagi antara hero di dalam grid dan bar atas
 * melayang/terpin. Scroll ditulis grid (satu float, dibaca hanya di
 * graphicsLayer) sehingga parallax dan kolaps tidak memicu rekomposisi
 * per frame. Judul/aksen ditulis hero sekali per perubahan; bar kaca
 * membacanya saat hero sudah lewat, jadi judul tidak pernah dobel.
 */
internal class DetailHeroState {
    /** Jarak hero sudah tergeser ke atas dari posisi awal, px. */
    var scrollPx by mutableFloatStateOf(0f)
        private set

    /** Tinggi total hero terukur, px; 0 sebelum layout pertama. */
    var heroHeightPx by mutableFloatStateOf(0f)
        private set

    var title by mutableStateOf("")
        private set

    /** Aksen halus dari sampul; null sampai palette kecil selesai. */
    var accent by mutableStateOf<Color?>(null)
        private set

    /** True sesudah melewati ambang kolaps; berubah sekali per lintasan. */
    var collapsed by mutableStateOf(false)
        private set

    fun onScroll(px: Float) {
        val next = px.coerceAtLeast(0f)
        if (next == scrollPx) return
        scrollPx = next
        val now = heroCollapseFraction(next, heroHeightPx) >= 0.5f
        if (now != collapsed) collapsed = now
    }

    fun onHeroHeight(px: Int) {
        val next = px.coerceAtLeast(0).toFloat()
        if (next == heroHeightPx) return
        heroHeightPx = next
        val now = heroCollapseFraction(scrollPx, next) >= 0.5f
        if (now != collapsed) collapsed = now
    }

    fun onTitle(value: String) {
        if (value != title) title = value
    }

    fun onAccent(value: Color?) {
        if (value != accent) accent = value
    }
}

@Composable
internal fun rememberDetailHeroState(key: Any?): DetailHeroState =
    remember(key) { DetailHeroState() }

/** Cache aksen per revisi media; kecil, dibuang bersama proses. */
private val heroAccentCache by lazy { LruCache<String, Int>(32) }

/**
 * Hero detail album/koleksi: mozaik editorial potongan momen. Sampul
 * pilihan jadi potongan utama besar, 2–4 potongan isi lain beda ukuran
 * di sampingnya; tanpa sampul pilihan semua potongan dari isi teratas.
 * Ketuk potongan membuka foto itu. Parallax beda kecepatan tipis antar
 * potongan, judul/meta di permukaan tema beraksen sampul yang halus
 * (tidak menimpa foto), dan saat hero lewat judul menyusut jadi bar
 * kaca di [DetailOverlayBar] lewat [state]. Kosong memakai bunga tema,
 * bukan foto karangan. Dipakai sebagai header item di dalam grid.
 */
@Composable
internal fun DetailHero(
    title: String,
    kindLabel: String,
    items: List<MediaItem>,
    cover: MediaItem?,
    description: String = "",
    metaSuffix: String = "",
    state: DetailHeroState? = null,
    onItemClick: ((MediaItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionMode.current
    val pieces = remember(items, cover?.key) { heroPieces(items, cover, MediaItem::key) }
    val main = pieces.firstOrNull()
    val accent = rememberHeroAccent(main)
    SideEffect {
        state?.onTitle(title)
        state?.onAccent(accent)
    }
    val meta = remember(items, kindLabel, metaSuffix) {
        val count = if (items.size == 1) t("1 item", "1 berkas")
            else t("${items.size} items", "${items.size} item")
        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        for (item in items) {
            if (item.sortTimeMs in 1 until min) min = item.sortTimeMs
            if (item.sortTimeMs > max) max = item.sortTimeMs
        }
        // Meta satu baris: bila ada suffix (mis. petunjuk metadata AI),
        // rentang tanggal mengalah agar suffix tidak terpotong ellipsis.
        val range = if (max == Long.MIN_VALUE || metaSuffix.isNotEmpty()) null else {
            val format = DateFormat.getDateInstance(DateFormat.MEDIUM, I18n.locale)
            val end = format.format(Date(max))
            if (min == max) end else "${format.format(Date(min))} – $end"
        }
        listOfNotNull(count, range, metaSuffix.takeIf { it.isNotEmpty() })
            .joinToString(" · ")
    }
    // Ken Burns berhenti begitu scroll bergerak; boolean ini hanya
    // berubah di awal/akhir scroll, bukan per frame.
    var scrolling by remember(state) { mutableStateOf(false) }
    if (state != null) LaunchedEffect(state) {
        var last = state.scrollPx
        snapshotFlow { state.scrollPx }.distinctUntilChanged().collectLatest { px ->
            if (abs(px - last) > 0.5f) {
                scrolling = true
                last = px
                delay(220)
                scrolling = false
            }
        }
    }
    val powerSave = rememberGalleryPowerSave()
    val kenBurns = heroKenBurnsEnabled(
        motion, scrolling, powerSave, state?.collapsed == true,
    ) && pieces.isNotEmpty()
    val palette = MaterialTheme.colorScheme
    val dark = palette.surface.luminance() < 0.5f
    val surfaceTarget = if (accent == null) palette.surface
        else lerp(palette.surface, accent, if (dark) 0.16f else 0.10f)
    val titleSurface by animateColorAsState(
        surfaceTarget,
        animationSpec = if (motion == MotionMode.Mati) snap() else tween(420),
        label = "hero-accent-surface",
    )
    // Kartu inset: bingkai + margin + radius besar membedakan hero dari
    // grid rapat tepi di bawahnya sejak pandangan pertama. Judul/meta di
    // atas scrim di dalam kartu, tidak ada blok judul terpisah.
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .onSizeChanged { state?.onHeroHeight(it.height) }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        val cardWidth = maxWidth
        val cardHeight = heroCardHeightDp(
            cardWidth.value,
            LocalConfiguration.current.screenHeightDp.toFloat(),
        ).dp
        val shownPieces = pieces.take(
            heroShownPieceCount(pieces.size, cardWidth.value, cardHeight.value),
        )
        val shape = RoundedCornerShape(28.dp)
        Box(
            Modifier.fillMaxWidth().height(cardHeight)
                .shadow(12.dp, shape, clip = false)
                .clip(shape)
                .border(0.5.dp, palette.onSurface.copy(alpha = 0.12f), shape)
                .background(titleSurface),
        ) {
            if (pieces.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(cardHeight), contentAlignment = Alignment.Center) {
                    FlowerMotif(Modifier.size(64.dp))
                }
            } else {
                HeroMosaic(
                    pieces = shownPieces,
                    width = cardWidth,
                    height = cardHeight,
                    state = state,
                    motion = motion,
                    kenBurns = kenBurns,
                    onItemClick = onItemClick,
                )
            }
            // Scrim bawah cukup pekat untuk foto terang: putih di atas
            // hitam 0.78 kontrasnya jauh di atas AA.
            Box(
                Modifier.fillMaxWidth().height(cardHeight * 0.62f)
                    .align(Alignment.BottomStart)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.38f),
                            1f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
            )
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .then(
                        if (state?.collapsed == true) Modifier.clearAndSetSemantics {}
                        else Modifier
                    )
                    .graphicsLayer {
                        val fraction = state?.let {
                            heroCollapseFraction(it.scrollPx, it.heroHeightPx)
                        } ?: 0f
                        alpha = 1f - fraction
                        translationY = -fraction * 8.dp.toPx()
                    }
                    .padding(start = Bloom.gutter, end = Bloom.gutter, bottom = Bloom.gutter),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        kindLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                Text(
                    title,
                    Modifier.widthIn(max = 720.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    meta,
                    Modifier.widthIn(max = 720.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (description.isNotEmpty()) {
                    Text(
                        description,
                        Modifier.widthIn(max = 720.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Satu sel mozaik: posisi/ukuran relatif terhadap wadah mozaik. */
private data class HeroCell(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val parallaxFactor: Float,
)

/**
 * Geometri editorial per jumlah potongan: utama besar di kiri, sisanya
 * beda ukuran, celah 4dp. Fraksi dari lebar/tinggi wadah.
 */
private fun heroCells(count: Int): List<HeroCell> = when (count) {
    0 -> emptyList()
    1 -> listOf(HeroCell(0f, 0f, 1f, 1f, 0.16f))
    2 -> listOf(
        HeroCell(0f, 0f, 0.62f, 1f, 0.16f),
        HeroCell(0.62f, 0f, 0.38f, 1f, 0.26f),
    )
    3 -> listOf(
        HeroCell(0f, 0f, 0.58f, 1f, 0.16f),
        HeroCell(0.58f, 0f, 0.42f, 0.56f, 0.24f),
        HeroCell(0.58f, 0.56f, 0.42f, 0.44f, 0.10f),
    )
    4 -> listOf(
        HeroCell(0f, 0f, 0.56f, 1f, 0.16f),
        HeroCell(0.56f, 0f, 0.44f, 0.52f, 0.24f),
        HeroCell(0.56f, 0.52f, 0.22f, 0.48f, 0.10f),
        HeroCell(0.78f, 0.52f, 0.22f, 0.48f, 0.30f),
    )
    else -> listOf(
        HeroCell(0f, 0f, 0.54f, 1f, 0.16f),
        HeroCell(0.54f, 0f, 0.46f, 0.48f, 0.24f),
        HeroCell(0.54f, 0.48f, 0.23f, 0.52f, 0.10f),
        HeroCell(0.77f, 0.48f, 0.23f, 0.27f, 0.30f),
        HeroCell(0.77f, 0.75f, 0.23f, 0.25f, 0.20f),
    )
}

@Composable
private fun HeroMosaic(
    pieces: List<MediaItem>,
    width: Dp,
    height: Dp,
    state: DetailHeroState?,
    motion: MotionMode,
    kenBurns: Boolean,
    onItemClick: ((MediaItem) -> Unit)?,
) {
    val gap = 4.dp
    val cells = remember(pieces.size) { heroCells(pieces.size) }
    Box(Modifier.fillMaxWidth().height(height).clipToBounds()) {
        pieces.forEachIndexed { index, item ->
            val cell = cells[index]
            val cellWidth = width * cell.width
            val cellHeight = height * cell.height
            // Celah hanya di sisi dalam mozaik; tepi luar rata layar.
            val insetStart = if (cell.x > 0f) gap / 2 else 0.dp
            val insetTop = if (cell.y > 0f) gap / 2 else 0.dp
            val insetEnd = if (cell.x + cell.width < 1f) gap / 2 else 0.dp
            val insetBottom = if (cell.y + cell.height < 1f) gap / 2 else 0.dp
            HeroPiece(
                item = item,
                main = index == 0,
                parallaxFactor = if (motion == MotionMode.Mati) 0f else cell.parallaxFactor,
                state = state,
                kenBurns = kenBurns && index == 0,
                onClick = onItemClick?.let { open -> { open(item) } },
                modifier = Modifier
                    .offset {
                        IntOffset(
                            ((width * cell.x + insetStart).roundToPx()),
                            ((height * cell.y + insetTop).roundToPx()),
                        )
                    }
                    .width(cellWidth - insetStart - insetEnd)
                    .height(cellHeight - insetTop - insetBottom),
            )
        }
    }
}

/**
 * Satu potongan: gambar lebih tinggi dari selnya (overscan 16dp per sisi) lalu
 * digeser graphicsLayer saja mengikuti scroll. Decode sebatas lebar
 * potongan lewat pipeline/cache thumbnail yang sama; nol decode penuh.
 * Ken Burns sangat halus hanya di potongan utama.
 */
@Composable
private fun HeroPiece(
    item: MediaItem,
    main: Boolean,
    parallaxFactor: Float,
    state: DetailHeroState?,
    kenBurns: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val overscan = 16.dp
    // Animatable dibekukan apa adanya saat Ken Burns berhenti (scroll,
    // reduce motion, hemat daya): tidak melompat, tidak berputar diam-diam.
    val burn = remember(item.key) { Animatable(0f) }
    LaunchedEffect(kenBurns, item.key) {
        if (!kenBurns) return@LaunchedEffect
        val easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
        while (true) {
            burn.animateTo(1f, tween(18_000, easing = easing))
            burn.animateTo(0f, tween(18_000, easing = easing))
        }
    }
    BoxWithConstraints(
        modifier.clipToBounds().then(
            if (onClick != null) Modifier.clickable(
                role = Role.Button,
                onClickLabel = t("Open photo", "Buka foto"),
                onClick = onClick,
            ) else Modifier
        ),
    ) {
        val decodePx = remember(maxWidth, density.density) {
            heroPieceDecodePx(maxWidth.value, density.density)
        }
        MediaThumb(
            item,
            modifier = Modifier.fillMaxWidth()
                .height(maxHeight + overscan * 2)
                .offset(y = -overscan)
                .graphicsLayer {
                    val scroll = state?.scrollPx ?: 0f
                    val parallax = heroParallaxTranslationPx(
                        scroll, parallaxFactor, overscan.toPx(),
                    )
                    val progress = if (main) burn.value else 0f
                    translationY = parallax + (progress - 0.5f) * 4.dp.toPx()
                    translationX = (0.5f - progress) * 8.dp.toPx()
                    val scale = 1f + progress * 0.05f
                    scaleX = scale
                    scaleY = scale
                },
            contentDescription = null,
            cornerRadius = 0,
            sizePx = decodePx,
            showDurationBadge = false,
        )
    }
}

/**
 * Aksen sampul dari thumbnail 64px sekali lewat cache Coil yang sama,
 * dihitung di luar main thread, disimpan di LruCache kecil per revisi.
 * Format yang tidak bisa di-decode lokal tidak memaksa decode apa pun.
 */
@Composable
private fun rememberHeroAccent(main: MediaItem?): Color? {
    val context = LocalContext.current
    val cacheKey = main?.takeIf { !it.needsExternalDecoder }
        ?.let { it.key + it.thumbnailRevisionKey() }
    var accent by remember(cacheKey) {
        mutableStateOf(cacheKey?.let { heroAccentCache.get(it) }?.takeIf { it != 0 }?.let(::Color))
    }
    LaunchedEffect(cacheKey) {
        val item = main ?: return@LaunchedEffect
        val key = cacheKey ?: return@LaunchedEffect
        if (accent != null) return@LaunchedEffect
        val argb = withContext(Dispatchers.Default) {
            runCatching {
                val request = buildMediaThumbRequest(context, item, 64, animate = false)
                val result = SingletonImageLoader.get(context).execute(request)
                val bitmap = (result as? SuccessResult)?.image as? BitmapImage
                val source = bitmap?.bitmap ?: return@runCatching 0
                val scaled = Bitmap.createScaledBitmap(source, 48, 48, true)
                try {
                    val small = if (scaled.config == Bitmap.Config.HARDWARE) {
                        scaled.copy(Bitmap.Config.ARGB_8888, false) ?: scaled
                    } else scaled
                    try {
                        val pixels = IntArray(small.width * small.height)
                        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
                        heroAccentArgb(pixels)
                    } finally {
                        if (small !== scaled) small.recycle()
                    }
                } finally {
                    if (scaled !== source) scaled.recycle()
                }
            }.getOrDefault(0)
        }
        if (argb != 0) {
            heroAccentCache.put(key, argb)
            accent = Color(argb)
        }
    }
    return accent
}

/**
 * Bar atas detail: kembali + aksi melayang lingkaran kaca. Tanpa
 * [heroState] tidak ada judul (perilaku lama). Dengan [heroState],
 * saat hero lewat judul menyusut jadi pil kaca beraksen sampul di
 * tengah bar; judul besar di hero memudar pada rentang yang sama,
 * jadi tidak pernah dobel. Di dialog smart/AI bar ini melayang di
 * atas mozaik; di koleksi ia terpin di atas tab/shelf.
 */
@Composable
internal fun DetailOverlayBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    heroState: DetailHeroState? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChromeCircleButton(
            icon = R.drawable.ic_raya_arrow_left_regular,
            contentDescription = t("Back", "Kembali"),
            onClick = onBack,
        )
        if (heroState != null && heroState.collapsed && heroState.title.isNotEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val palette = MaterialTheme.colorScheme
                val dark = palette.surface.luminance() < 0.5f
                val base = heroState.accent?.let {
                    lerp(palette.surface, it, if (dark) 0.20f else 0.14f)
                } ?: palette.surface
                Box(
                    Modifier
                        .graphicsLayer {
                            val fraction = heroCollapseFraction(
                                heroState.scrollPx, heroState.heroHeightPx,
                            )
                            alpha = fraction
                            translationY = (1f - fraction) * 8.dp.toPx()
                            val scale = 0.96f + fraction * 0.04f
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(6.dp, RoundedCornerShape(50), clip = false)
                        .clip(RoundedCornerShape(50))
                        .background(
                            base.copy(
                                alpha = if (dark) Bloom.chromeAlphaDark
                                else Bloom.chromeAlpha,
                            ),
                        )
                        .border(
                            0.5.dp,
                            palette.onSurface.copy(alpha = 0.10f),
                            RoundedCornerShape(50),
                        )
                        .height(44.dp).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        heroState.title,
                        Modifier.widthIn(max = 220.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        actions()
    }
}

/** Pil kaca untuk aksi teks di bar detail (Pilih/Selesai/Lepas album). */
@Composable
internal fun DetailGlassPill(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val palette = MaterialTheme.colorScheme
    // Tinggi terkunci 44dp (pill dock) dan isi ditengah Box: padding
    // vertikal teks lama membuat isi rata atas, jadi bawah
    // terlihat kelebihan. Sekarang teks tengah persis.
    Surface(
        modifier = Modifier.height(44.dp),
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = palette.surface.copy(
            alpha = if (palette.surface.luminance() < 0.5f)
                Bloom.chromeAlphaDark else Bloom.chromeAlpha,
        ),
        border = BorderStroke(0.5.dp, palette.onSurface.copy(alpha = 0.10f)),
        shadowElevation = 6.dp,
    ) {
        Box(
            Modifier.height(44.dp).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

package com.limaraya.raya.data

import kotlin.math.roundToInt

/**
 * Logika murni gesture & seleksi (gelombang Nightly basis 0.3.2). Dipisah dari Compose agar
 * keputusan pentingnya bisa di-unit-test di JVM: toggle seleksi,
 * drag-select yang menambah/mengurangi dari pilihan sebelumnya, target
 * kolom dari pinch, dan target zoom double-tap/pinch.
 */

/** Tap satu item dalam mode seleksi: pilih bila belum, batalkan bila sudah. */
fun toggleSelection(selected: Set<String>, key: String): Set<String> =
    if (key in selected) selected - key else selected + key

/**
 * Hasil drag-select. [base] adalah pilihan saat drag dimulai, jadi
 * menyapu grid TIDAK menghapus pilihan yang sudah ditandai satu-satu
 * sebelumnya. Bila drag dimulai dari item yang sudah terpilih
 * ([deselect] = true), rentang yang disapu justru dibatalkan
 * (pola Google Photos/Aves), dan menyapu balik mengembalikannya.
 */
fun dragSelection(
    base: Set<String>,
    rangeKeys: Collection<String>,
    deselect: Boolean,
): Set<String> = if (deselect) base - rangeKeys.toSet() else base + rangeKeys

/** Range sweep uses one immutable snapshot publication without allocating a
 * temporary key list (or converting that list to a second set). */
internal fun <T> dragSelectionRange(
    base: Set<String>,
    rows: List<T>,
    from: Int,
    to: Int,
    deselect: Boolean,
    excluded: Set<String> = emptySet(),
    keyOf: (T) -> String,
): Set<String> {
    if (rows.isEmpty() || from !in rows.indices || to !in rows.indices) return base
    val next = base.toMutableSet()
    for (index in minOf(from, to)..maxOf(from, to)) {
        val key = keyOf(rows[index])
        if (key in excluded) continue
        if (deselect) next.remove(key) else next.add(key)
    }
    return next
}

/** One add/remove sweep implementation for all gallery collection surfaces.
 * Only selected keys are observable; transient contact state is not UI state. */
internal class RangeSelectionSession {
    private var base: Set<String>? = null
    private var deselect = false

    fun reset() {
        base = null
        deselect = false
    }

    fun <T> select(
        rows: List<T>, selected: Set<String>, anchor: Int, target: Int,
        start: Boolean, forceAdd: Boolean, excluded: Set<String> = emptySet(),
        keyOf: (T) -> String,
    ): Set<String> {
        if (anchor !in rows.indices || target !in rows.indices) return selected
        if (start || base == null) {
            base = selected
            deselect = !forceAdd && keyOf(rows[anchor]) in selected
        }
        return dragSelectionRange(base ?: selected, rows, anchor, target, deselect, excluded, keyOf)
    }
}

/**
 * Target jumlah kolom dari pinch yang sedang berjalan.
 * [pinchScale] = jarak dua jari sekarang / jarak saat pinch mulai.
 * Pinch-out (jari menjauh, scale > 1) memperbesar sel = kolom berkurang;
 * pinch-in sebaliknya. Dihitung dari kolom awal pinch (bukan langkah
 * per event) agar satu gerakan bisa melewati beberapa kolom dan tidak
 * bergantung pada kecepatan event / keterlambatan simpan prefs.
 */
fun pinchTargetColumns(
    startColumns: Int,
    pinchScale: Float,
    minColumns: Int,
    maxColumns: Int,
): Int {
    if (pinchScale <= 0f || !pinchScale.isFinite()) return startColumns
    return (startColumns / pinchScale).roundToInt()
        .coerceIn(minColumns, maxColumns)
}

/** A narrow dead-band at the rounding boundary avoids reflowing and decoding
 * the grid repeatedly when two resting fingers jitter. A large pinch still
 * moves directly to its final density without replaying intermediate steps. */
internal fun stablePinchTargetColumns(
    startColumns: Int,
    previousColumns: Int,
    pinchScale: Float,
    minColumns: Int,
    maxColumns: Int,
): Int {
    if (pinchScale <= 0f || !pinchScale.isFinite()) return previousColumns
    val density = startColumns / pinchScale
    val deadBand = .62f
    if (density in (previousColumns - deadBand)..(previousColumns + deadBand)) return previousColumns
    return pinchTargetColumns(startColumns, pinchScale, minColumns, maxColumns)
}

/** Skala di atas ini dianggap "sedang zoom" (pager terkunci, pan aktif). */
const val ZOOMED_THRESHOLD = 1.05f

/** Di bawah ini pinch dilepas = kembali fit, bukan nyangkut zoom tipis. */
const val ZOOM_SNAP_BACK_THRESHOLD = 1.12f

/**
 * Target zoom double-tap: sedang zoom -> kembali 1x (fit);
 * fit -> zoom masuk ke titik sentuh, dibatasi [maxZoom].
 */
fun doubleTapZoomTarget(currentScale: Float, maxZoom: Float): Float =
    if (currentScale > ZOOMED_THRESHOLD) {
        1f
    } else {
        minOf(2.6f, maxZoom.coerceAtLeast(1.5f))
    }

/**
 * Offset pan agar titik gambar di bawah [tap] tetap di bawah jari
 * sesudah zoom ke [targetScale] (gambar digeser menjauhi titik sentuh
 * relatif terhadap pusat kontainer), lalu dibatasi batas pan.
 */
fun zoomOffsetForTap(
    tapX: Float,
    tapY: Float,
    containerWidth: Float,
    containerHeight: Float,
    targetScale: Float,
    fittedWidth: Float = containerWidth,
    fittedHeight: Float = containerHeight,
): Pair<Float, Float> = clampPanOffset(
    x = (containerWidth / 2f - tapX) * (targetScale - 1f),
    y = (containerHeight / 2f - tapY) * (targetScale - 1f),
    scale = targetScale,
    containerWidth = containerWidth,
    containerHeight = containerHeight,
    fittedWidth = fittedWidth,
    fittedHeight = fittedHeight,
)

/**
 * Offset pan sesudah pinch: titik gambar yang tadinya di bawah centroid
 * lama tetap di bawah centroid baru pada skala baru, jadi zoom terasa
 * menempel di jari, bukan melompat ke tengah layar.
 */
fun pinchZoomOffset(
    offsetX: Float,
    offsetY: Float,
    oldScale: Float,
    newScale: Float,
    oldCentroidX: Float,
    oldCentroidY: Float,
    newCentroidX: Float,
    newCentroidY: Float,
    containerWidth: Float,
    containerHeight: Float,
    fittedWidth: Float = containerWidth,
    fittedHeight: Float = containerHeight,
): Pair<Float, Float> {
    val centerX = containerWidth / 2f
    val centerY = containerHeight / 2f
    // Titik gambar (koordinat tak-zoom, relatif pusat) di bawah centroid lama.
    val pointX = (oldCentroidX - centerX - offsetX) / oldScale
    val pointY = (oldCentroidY - centerY - offsetY) / oldScale
    return clampPanOffset(
        x = newCentroidX - centerX - pointX * newScale,
        y = newCentroidY - centerY - pointY * newScale,
        scale = newScale,
        containerWidth = containerWidth,
        containerHeight = containerHeight,
        fittedWidth = fittedWidth,
        fittedHeight = fittedHeight,
    )
}

/** Fitted image pixels inside a viewport, independent of letterbox area.
 * Missing/invalid metadata gives a viewport-sized fallback. */
internal fun fittedMediaSize(
    viewportWidth: Float, viewportHeight: Float, aspect: Float?,
): Pair<Float, Float> {
    val w = viewportWidth.takeIf { it.isFinite() && it > 0f } ?: 0f
    val h = viewportHeight.takeIf { it.isFinite() && it > 0f } ?: 0f
    if (w == 0f || h == 0f) return w to h
    val ratio = aspect?.takeIf { it.isFinite() && it > 0f } ?: return w to h
    return if (w / h > ratio) h * ratio to h else w to w / ratio
}

/** Batas pan: image edges cannot travel beyond the viewport; a letterboxed
 * axis remains centered until scaled pixels can actually cover it. */
fun clampPanOffset(
    x: Float,
    y: Float,
    scale: Float,
    containerWidth: Float,
    containerHeight: Float,
    fittedWidth: Float = containerWidth,
    fittedHeight: Float = containerHeight,
): Pair<Float, Float> {
    if (!scale.isFinite() || scale <= 1f) return 0f to 0f
    val maxX = ((fittedWidth * scale - containerWidth) / 2f).takeIf { it.isFinite() && it > 0f } ?: 0f
    val maxY = ((fittedHeight * scale - containerHeight) / 2f).takeIf { it.isFinite() && it > 0f } ?: 0f
    return (x.takeIf { it.isFinite() } ?: 0f).coerceIn(-maxX, maxX) to
        (y.takeIf { it.isFinite() } ?: 0f).coerceIn(-maxY, maxY)
}

internal fun scrubFractionAfterDrag(fraction: Float, deltaPx: Float, trackPx: Float): Float =
    if (trackPx <= 0f) fraction else (fraction + deltaPx / trackPx).coerceIn(0f, 1f)

internal fun scrubTargetIndex(fraction: Float, entryCount: Int): Int =
    (fraction.coerceIn(0f, 1f) * (entryCount - 1).coerceAtLeast(0)).roundToInt()


/** A dominant-axis lock avoids letting a diagonal gesture turn from a pager
 * swipe into a dismiss or info action later in the same contact. */
internal enum class PhotoGestureOwner { Pending, Pager, Pan, Dismiss, Info, Pinch }

internal fun photoGestureOwner(dx: Float, dy: Float, slop: Float, scale: Float): PhotoGestureOwner {
    val x = kotlin.math.abs(dx)
    val y = kotlin.math.abs(dy)
    if (kotlin.math.hypot(x, y) <= slop) return PhotoGestureOwner.Pending
    if (scale > ZOOMED_THRESHOLD) return PhotoGestureOwner.Pan
    return if (y > x * 1.4f) {
        if (dy > 0f) PhotoGestureOwner.Dismiss else PhotoGestureOwner.Info
    } else PhotoGestureOwner.Pager
}

/** Deliberate below-fit pinch only; releasing at fit (or a gentle overshoot)
 * must never close. The caller must invalidate eligibility on cancellation,
 * an interrupted dismiss, or an ambiguous pointer replacement. */
internal const val PINCH_DISMISS_THRESHOLD = 0.72f
internal fun shouldDismissPinch(scale: Float, eligible: Boolean, releasedNormally: Boolean): Boolean =
    eligible && releasedNormally && scale.isFinite() && scale > 0f && scale <= PINCH_DISMISS_THRESHOLD


/** Reordering two pointer records is harmless; replacing either contact is not. */
internal fun samePinchPair(first: Long, second: Long, currentFirst: Long, currentSecond: Long): Boolean =
    (first == currentFirst && second == currentSecond) ||
        (first == currentSecond && second == currentFirst)


/** A below-fit close belongs only to a pinch that started and stayed at fit.
 * Zooming in and out in a single contact is still image editing, not navigation. */
internal fun pinchDismissStillEligible(eligible: Boolean, scale: Float): Boolean =
    eligible && scale.isFinite() && scale > 0f && scale <= ZOOMED_THRESHOLD

/** Use distance or a deliberate fling, not the first event after touch slop.
 * Signed caller values keep a reversal on the same contact cancellable. */
internal fun shouldCommitVerticalPhotoAction(
    distancePx: Float,
    velocityPxPerSecond: Float,
    distanceThresholdPx: Float,
    velocityThresholdPx: Float,
    minimumFlingDistancePx: Float,
): Boolean =
    distancePx.isFinite() && distancePx > 0f &&
        distanceThresholdPx.isFinite() && distanceThresholdPx > 0f &&
        (distancePx >= distanceThresholdPx ||
            (minimumFlingDistancePx.isFinite() && minimumFlingDistancePx > 0f &&
                velocityThresholdPx.isFinite() && velocityThresholdPx > 0f &&
                distancePx >= minimumFlingDistancePx && velocityPxPerSecond.isFinite() &&
                velocityPxPerSecond >= velocityThresholdPx))

/** Keep captions above the measured controls, including any browse strip.
 * While controls are not measured, retain the former safe fallback. */
internal fun videoCaptionBottomFraction(
    viewportHeightPx: Int, controlHeightPx: Int, marginPx: Float, chromeVisible: Boolean,
): Float {
    if (!chromeVisible) return .085f
    if (viewportHeightPx <= 0 || controlHeightPx <= 0) return .24f
    return ((controlHeightPx + marginPx.coerceAtLeast(0f)) / viewportHeightPx)
        .coerceIn(.085f, .65f)
}

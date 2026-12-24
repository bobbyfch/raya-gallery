package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureLogicTest {

    // --- Seleksi tap satu-satu ---

    @Test
    fun toggleAddsThenRemoves() {
        var selected = emptySet<String>()
        selected = toggleSelection(selected, "a")
        selected = toggleSelection(selected, "b")
        selected = toggleSelection(selected, "c")
        assertEquals(setOf("a", "b", "c"), selected)
        // Tap item terpilih membatalkan hanya item itu.
        selected = toggleSelection(selected, "b")
        assertEquals(setOf("a", "c"), selected)
        // Membatalkan yang terakhir mengosongkan = keluar mode seleksi.
        selected = toggleSelection(selected, "a")
        selected = toggleSelection(selected, "c")
        assertTrue(selected.isEmpty())
    }

    // --- Drag-select ---

    @Test
    fun dragSelectKeepsEarlierPicks() {
        // Sudah menandai x dan y satu-satu, lalu menyapu a..c:
        // pilihan lama tidak boleh hilang.
        val result = dragSelection(
            base = setOf("x", "y"),
            rangeKeys = listOf("a", "b", "c"),
            deselect = false,
        )
        assertEquals(setOf("x", "y", "a", "b", "c"), result)
    }

    @Test
    fun dragSelectShrinkingRangeRestoresBase() {
        val base = setOf("x")
        val wide = dragSelection(base, listOf("a", "b", "c"), deselect = false)
        val narrow = dragSelection(base, listOf("a"), deselect = false)
        assertEquals(setOf("x", "a", "b", "c"), wide)
        assertEquals(setOf("x", "a"), narrow)
    }

    @Test
    fun dragFromSelectedItemDeselectsRange() {
        val base = setOf("a", "b", "c", "x")
        val result = dragSelection(base, listOf("a", "b"), deselect = true)
        assertEquals(setOf("c", "x"), result)
        // Menyapu balik (rentang mengecil) mengembalikan yang batal.
        val back = dragSelection(base, listOf("a"), deselect = true)
        assertEquals(setOf("b", "c", "x"), back)
    }

    // --- Pinch kolom ---

    @Test
    fun pinchOutReducesColumnsPinchInAdds() {
        // Mulai 3 kolom: jari menjauh 1,5x -> 2 kolom.
        assertEquals(2, pinchTargetColumns(3, 1.5f, 2, 6))
        // Jari mendekat sampai 0,6x -> 5 kolom.
        assertEquals(5, pinchTargetColumns(3, 0.6f, 2, 6))
        // Gerakan kecil belum mengubah kolom.
        assertEquals(3, pinchTargetColumns(3, 1.05f, 2, 6))
        assertEquals(3, pinchTargetColumns(3, 0.95f, 2, 6))
    }

    @Test
    fun pinchColumnsClampToBounds() {
        // Grid media 2..6, grid album 1..5.
        assertEquals(2, pinchTargetColumns(3, 4f, 2, 6))
        assertEquals(6, pinchTargetColumns(3, 0.2f, 2, 6))
        assertEquals(1, pinchTargetColumns(2, 3f, 1, 5))
        assertEquals(5, pinchTargetColumns(2, 0.2f, 1, 5))
        // Skala rusak tidak mengubah apa-apa.
        assertEquals(3, pinchTargetColumns(3, 0f, 2, 6))
        assertEquals(3, pinchTargetColumns(3, Float.NaN, 2, 6))
    }

    @Test
    fun pinchDensityDoesNotOscillateAcrossRoundingBoundary() {
        // 3.50 is the old rounding boundary; repeated noisy samples
        // around it must not relayout the gallery until intent is clear.
        assertEquals(3, stablePinchTargetColumns(3, 3, 3f / 3.55f, 2, 6))
        assertEquals(4, stablePinchTargetColumns(3, 3, 3f / 3.64f, 2, 6))
        assertEquals(4, stablePinchTargetColumns(3, 4, 3f / 3.45f, 2, 6))
        assertEquals(3, stablePinchTargetColumns(3, 4, 3f / 3.35f, 2, 6))
    }

    @Test
    fun pinchDensityStillMovesDirectlyAndIgnoresInvalidSamples() {
        assertEquals(6, stablePinchTargetColumns(3, 3, .4f, 2, 6))
        assertEquals(2, stablePinchTargetColumns(3, 6, 2f, 2, 6))
        assertEquals(4, stablePinchTargetColumns(3, 4, Float.NaN, 2, 6))
        assertEquals(4, stablePinchTargetColumns(3, 4, Float.POSITIVE_INFINITY, 2, 6))
        assertEquals(4, stablePinchTargetColumns(3, 4, 0f, 2, 6))
    }

    // --- Zoom viewer ---

    @Test
    fun doubleTapTogglesZoomInAndOut() {
        assertEquals(2.6f, doubleTapZoomTarget(1f, 6f), 0.001f)
        // Double-tap lagi saat zoom = kembali fit (bug v0.3.1).
        assertEquals(1f, doubleTapZoomTarget(2.6f, 6f), 0.001f)
        assertEquals(1f, doubleTapZoomTarget(1.2f, 6f), 0.001f)
        // maxZoom kecil membatasi target masuk.
        assertEquals(2f, doubleTapZoomTarget(1f, 2f), 0.001f)
    }

    @Test
    fun zoomOffsetKeepsTapPointAndClamps() {
        // Tap di tengah: tidak bergeser.
        val (cx, cy) = zoomOffsetForTap(500f, 1000f, 1000f, 2000f, 2.6f)
        assertEquals(0f, cx, 0.001f)
        assertEquals(0f, cy, 0.001f)
        // Tap di pojok kiri-atas: gambar digeser kanan-bawah, ter-clamp
        // di batas pan (scale-1)*ukuran/2.
        val (x, y) = zoomOffsetForTap(0f, 0f, 1000f, 2000f, 2.6f)
        assertEquals(800f, x, 0.001f)
        assertEquals(1600f, y, 0.001f)
    }

    @Test
    fun pinchZoomKeepsPointUnderCentroid() {
        // Tanpa gerak centroid, zoom 1x->2x di titik (750,1000) pada
        // kontainer 1000x2000: offset harus -250,0 agar titik itu diam.
        val (x, y) = pinchZoomOffset(
            offsetX = 0f, offsetY = 0f,
            oldScale = 1f, newScale = 2f,
            oldCentroidX = 750f, oldCentroidY = 1000f,
            newCentroidX = 750f, newCentroidY = 1000f,
            containerWidth = 1000f, containerHeight = 2000f,
        )
        assertEquals(-250f, x, 0.001f)
        assertEquals(0f, y, 0.001f)
        // Kembali ke 1x: offset nol lagi.
        val (x1, y1) = pinchZoomOffset(
            offsetX = x, offsetY = y,
            oldScale = 2f, newScale = 1f,
            oldCentroidX = 750f, oldCentroidY = 1000f,
            newCentroidX = 750f, newCentroidY = 1000f,
            containerWidth = 1000f, containerHeight = 2000f,
        )
        assertEquals(0f, x1, 0.001f)
        assertEquals(0f, y1, 0.001f)
    }

    @Test
    fun clampPanAtFitIsZero() {
        val (x, y) = clampPanOffset(300f, -300f, 1f, 1000f, 2000f)
        assertEquals(0f, x, 0.001f)
        assertEquals(0f, y, 0.001f)
    }

    @Test
    fun fastScrollDeltasStayOnTrackAndCanReachFirstAndLastPhoto() {
        assertEquals(0.5f, scrubFractionAfterDrag(0.25f, 187.5f, 750f), 0.001f)
        assertEquals(0f, scrubFractionAfterDrag(0.5f, -999f, 750f), 0.001f)
        assertEquals(1f, scrubFractionAfterDrag(0.5f, 999f, 750f), 0.001f)
        assertEquals(0.5f, scrubFractionAfterDrag(0.5f, 999f, 0f), 0.001f)
        assertEquals(0, scrubTargetIndex(0f, 10_000))
        assertEquals(9_999, scrubTargetIndex(1f, 10_000))
        assertEquals(0, scrubTargetIndex(1f, 0))
    }
    @Test
    fun photoOwnershipRespectsSlopDominantAxisAndZoom() {
        assertEquals(PhotoGestureOwner.Pending, photoGestureOwner(3f, 4f, 8f, 1f))
        assertEquals(PhotoGestureOwner.Pager, photoGestureOwner(30f, 25f, 8f, 1f))
        assertEquals(PhotoGestureOwner.Dismiss, photoGestureOwner(10f, 40f, 8f, 1f))
        assertEquals(PhotoGestureOwner.Info, photoGestureOwner(10f, -40f, 8f, 1f))
        assertEquals(PhotoGestureOwner.Pan, photoGestureOwner(30f, 40f, 8f, 2f))
    }

    @Test
    fun pinchDismissRequiresDeliberateNormalRelease() {
        assertTrue(shouldDismissPinch(.7f, eligible = true, releasedNormally = true))
        assertEquals(false, shouldDismissPinch(.8f, eligible = true, releasedNormally = true))
        assertEquals(false, shouldDismissPinch(1f, eligible = true, releasedNormally = true))
        assertEquals(false, shouldDismissPinch(.6f, eligible = false, releasedNormally = true))
        assertEquals(false, shouldDismissPinch(.6f, eligible = true, releasedNormally = false))
        assertEquals(false, shouldDismissPinch(Float.NaN, eligible = true, releasedNormally = true))
    }
    @Test fun gridPinchOwnsAStablePointerPair() {
        assertTrue(samePinchPair(1, 2, 2, 1))
        assertTrue(samePinchPair(1, 2, 1, 2))
        assertEquals(false, samePinchPair(1, 2, 1, 3))
        assertEquals(false, samePinchPair(1, 2, 3, 4))
    }

    @Test
    fun pinchFromZoomOrAfterZoomNeverClosesViewer() {
        assertEquals(false, pinchDismissStillEligible(true, 2f))
        assertEquals(false, pinchDismissStillEligible(false, .65f))
        assertEquals(false, pinchDismissStillEligible(true, Float.NaN))
        assertTrue(pinchDismissStillEligible(true, 1f))
        assertTrue(shouldDismissPinch(.68f, pinchDismissStillEligible(true, .68f), true))
    }

    @Test
    fun infoSwipeAndDismissOnlyCommitDeliberateRelease() {
        fun release(distance: Float, velocity: Float) =
            shouldCommitVerticalPhotoAction(distance, velocity, 64f, 600f, 24f)
        assertEquals(false, release(9f, 1200f))
        assertEquals(false, release(-30f, 1800f))
        assertEquals(false, release(42f, 300f))
        assertEquals(false, release(Float.NaN, 1200f))
        assertTrue(release(64f, 0f))
        assertTrue(release(25f, 750f))
    }

    @Test
    fun captionsUseMeasuredControlsAndFallBackWhenHidden() {
        assertEquals(.085f, videoCaptionBottomFraction(1000, 350, 16f, false), .001f)
        assertEquals(.24f, videoCaptionBottomFraction(0, 350, 16f, true), .001f)
        assertEquals(.366f, videoCaptionBottomFraction(1000, 350, 16f, true), .001f)
        assertEquals(.65f, videoCaptionBottomFraction(320, 260, 16f, true), .001f)
    }

    @Test fun sweepRangeUsesBaseAndPreservesReverseBehavior() {
        val rows = (0 until 1000).map(Int::toString)
        val base = setOf("0", "2", "9")
        assertEquals(setOf("0", "2", "3", "4", "9"),
            dragSelectionRange(base, rows, 4, 2, false) { it })
        assertEquals(setOf("0", "9"), dragSelectionRange(base, rows, 2, 4, true) { it })
        assertEquals(base, dragSelectionRange(base, rows, -1, 4, false) { it })
    }

    @Test fun sharedSweepRestoresBaselineWhenReversedAndSkipsExcludedRows() {
        val session = RangeSelectionSession()
        val rows = listOf("a", "b", "c", "d")
        val initial = setOf("a")
        val first = session.select(rows, initial, 1, 3, true, true, setOf("c")) { it }
        assertEquals(setOf("a", "b", "d"), first)
        assertEquals(setOf("a", "b"), session.select(rows, first, 1, 1, false, true, setOf("c")) { it })
        session.reset()
        assertEquals(setOf("a"), session.select(rows, first, 1, 3, true, false, setOf("c")) { it })
    }

    @Test fun `fitted photo excludes letterbox and cannot pan into blank margin`() {
        val (w, h) = fittedMediaSize(1000f, 2000f, 2f)
        assertEquals(1000f, w, .001f)
        assertEquals(500f, h, .001f)
        val (x, y) = clampPanOffset(1000f, 1000f, 2f, 1000f, 2000f, w, h)
        assertEquals(500f, x, .001f)
        assertEquals(0f, y, .001f)
        val (portraitW, portraitH) = fittedMediaSize(1000f, 2000f, .25f)
        assertEquals(500f, portraitW, .001f)
        assertEquals(2000f, portraitH, .001f)
        val (px, py) = clampPanOffset(-1000f, -1000f, 1.5f, 1000f, 2000f, portraitW, portraitH)
        assertEquals(0f, px, .001f)
        assertEquals(-500f, py, .001f)
    }

    @Test fun `unknown or invalid aspect falls back to full viewport`() {
        assertEquals(1000f to 2000f, fittedMediaSize(1000f, 2000f, null))
        assertEquals(1000f to 2000f, fittedMediaSize(1000f, 2000f, Float.NaN))
    }
}

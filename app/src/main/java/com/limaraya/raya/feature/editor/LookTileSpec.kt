package com.limaraya.raya.feature.editor

/**
 * Satu geometri tile look untuk strip preset editor dan strip filter
 * kolase. Lebar tidak pernah diturunkan dari panjang nama: tile pertama
 * ("Asli") dan tile bernama panjang persis sama lebar dan tingginya.
 * Label selalu menempati slot dua baris yang sama, jadi tinggi strip
 * tidak berubah mengikuti nama; ellipsis hanya sesudah dua baris dan
 * nama utuh tetap ada di contentDescription.
 */
internal object LookTileSpec {
    /** Lebar strip pada fontScale 1. */
    const val stripWidthDp = 84f
    const val gapDp = 8f
    const val cornerDp = 10f
    const val selectedRingDp = 2f
    const val hairlineDp = 1f
    const val labelLines = 2
    const val referenceLines = 2

    /**
     * Lebar strip mengikuti fontScale secukupnya supaya label dua baris
     * tetap terbaca pada teks besar, dibatasi supaya strip tidak
     * membengkak. Semua tile dalam satu strip memakai nilai yang sama.
     */
    fun stripWidthDp(fontScale: Float): Float =
        stripWidthDp * fontScale.coerceIn(1f, 1.4f)

    /** Tinggi label strip pada fontScale 1: padding 4+4 + dua baris labelSmall. */
    fun stripLabelHeightDp(fontScale: Float): Float =
        8f + labelLines * 16f * fontScale.coerceAtLeast(1f)

    fun stripHeightDp(fontScale: Float): Float =
        stripWidthDp(fontScale) + stripLabelHeightDp(fontScale)
}


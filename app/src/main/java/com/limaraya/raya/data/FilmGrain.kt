package com.limaraya.raya.data

/** Stable monochrome texture, independent of decode size and display density. */
internal object FilmGrain {
    const val TILE_EDGE = 256
    const val ROUGHNESS_STEPS = 5

    fun cellSize(shortEdge: Float, size: Float): Float =
        shortEdge * (0.65f + 1.75f * unit(size, 0.5f)) / 1080f

    fun opacity(amount: Float): Int = (unit(amount, 0f) * 255f + 0.5f).toInt()

    fun roughnessTier(value: Float): Int =
        (unit(value, 0.5f) * (ROUGHNESS_STEPS - 1) + 0.5f).toInt()

    fun tilePixels(tier: Int): IntArray {
        val roughness = tier.coerceIn(0, ROUGHNESS_STEPS - 1)
        return IntArray(TILE_EDGE * TILE_EDGE) { index ->
            // Integer avalanche yields the same pattern on every device.
            var hash = index + 0x65A72D53
            hash = (hash xor (hash ushr 16)) * 0x7FEB352D
            hash = (hash xor (hash ushr 15)) * 0x846CA68B.toInt()
            hash = hash xor (hash ushr 16)
            val magnitude = hash ushr 8 and 0xFF
            val gentle = magnitude * (magnitude + 128) / 383
            val coarse = minOf(255, magnitude * 5 / 4)
            val alpha = (gentle * (4 - roughness) + coarse * roughness) * 86 / (4 * 255)
            (alpha shl 24) or (if ((hash and 1) != 0) 0x00FFFFFF else 0)
        }
    }

    internal fun unit(value: Float, fallback: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, 1f) else fallback
}

/** Smooth onset at upper luma, without treating saturated single-channel colors as white. */
internal fun highlightMask(pixel: Int): Int {
    val alpha = pixel ushr 24
    val r = pixel ushr 16 and 255
    val g = pixel ushr 8 and 255
    val b = pixel and 255
    val luma = (54 * r + 183 * g + 19 * b) ushr 8
    val knee = (luma - 166).coerceAtLeast(0)
    return (knee * knee * alpha) / (89 * 89)
}

/** Separable box blur with clamped boundaries; work is linear in proxy size. */
internal fun blurHighlightMask(
    input: IntArray,
    tmp: IntArray,
    output: IntArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    val diameter = 2 * radius + 1
    for (y in 0 until height) {
        val row = y * width
        var sum = 0
        for (dx in -radius..radius) sum += input[row + dx.coerceIn(0, width - 1)]
        for (x in 0 until width) {
            tmp[row + x] = sum / diameter
            sum += input[row + (x + radius + 1).coerceAtMost(width - 1)] -
                input[row + (x - radius).coerceAtLeast(0)]
        }
    }
    for (x in 0 until width) {
        var sum = 0
        for (dy in -radius..radius) sum += tmp[dy.coerceIn(0, height - 1) * width + x]
        for (y in 0 until height) {
            output[y * width + x] = sum / diameter
            sum += tmp[(y + radius + 1).coerceAtMost(height - 1) * width + x] -
                tmp[(y - radius).coerceAtLeast(0) * width + x]
        }
    }
}

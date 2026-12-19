package com.limaraya.raya.data

internal object SensitivePreviewLogic {
    const val inputSide = 320
    const val outputs = 22
    const val anchors = 2100
    private val sensitive = setOf(3, 4, 5, 6, 14)

    // Check only the most probable class per anchor, as NudeNet v3 does.
    // NMS is not needed for the yes/no result; duplicated detections are harmless.
    fun detect(rows: Array<FloatArray>, threshold: Float = 0.32f): Boolean? {
        if (rows.size != outputs || rows.any { it.size != anchors }) return null
        for (anchor in 0 until anchors) {
            var best = -1
            var confidence = threshold
            for (label in 0 until outputs - 4) {
                val score = rows[label + 4][anchor]
                if (!score.isFinite() || score !in 0f..1f) return null
                if (score > confidence) {
                    confidence = score
                    best = label
                }
            }
            if (best in sensitive) {
                val width = rows[2][anchor]
                val height = rows[3][anchor]
                if (width.isFinite() && height.isFinite() && width >= 3f && height >= 3f) {
                    return true
                }
            }
        }
        return false
    }

    // ONNX graph declares batch, input dimensions and anchor count symbolically.
    // Real output shape is independently enforced after the source-size probe.
    fun acceptsShape(declared: LongArray, actual: LongArray): Boolean =
        declared.size == actual.size && declared.indices.all { declared[it] < 0L || declared[it] == actual[it] }

    /** At most seven evenly spaced samples, including near the two ends. */
    fun videoSampleUs(durationMs: Long): List<Long> {
        if (durationMs <= 0) return emptyList()
        val count = if (durationMs < 1_500) 3 else if (durationMs < 10_000) 5 else 7
        // Limit arithmetic to safely representable media timestamps.
        val last = durationMs.coerceIn(1, Long.MAX_VALUE / 20_000) * 1000 - 1
        return List(count) { index -> last * (2 * index + 1) / (2 * count) }.distinct()
    }
}

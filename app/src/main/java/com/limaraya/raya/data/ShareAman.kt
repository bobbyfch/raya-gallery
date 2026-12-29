package com.limaraya.raya.data

import android.net.Uri
import java.io.File

data class SafeCopy(
    val uri: Uri,
    val fileName: String,
    /** Jejak yang masih terdeteksi sesudah dibersihkan; kosong = bersih. */
    val remainingTraces: List<Trace>,
)

/** Round up both dimensions, including panoramas and hostile decoder bounds. */
internal fun privatePhotoSample(width: Int, height: Int, edge: Int, heapBytes: Long): Int? {
    if (width <= 0 || height <= 0 || edge <= 0 || heapBytes < 16) return null
    // Allow a second ARGB bitmap during orientation or alpha flattening.
    val budget = heapBytes / 16L
    var sample = 1
    while (true) {
        val w = (width - 1L) / sample + 1
        val h = (height - 1L) / sample + 1
        if (maxOf(w, h) <= edge && w * h <= budget) return sample
        if (sample > Int.MAX_VALUE / 2) return null
        sample *= 2
    }
}

/** Reserve a new name before writing. Never truncate an earlier share URI. */
internal inline fun <T : Any> withShareFile(file: File, write: (File) -> T): T {
    check(file.createNewFile())
    var ready = false
    try {
        val result = write(file)
        check(file.length() > 0)
        ready = true
        return result
    } finally {
        if (!ready) file.delete()
    }
}

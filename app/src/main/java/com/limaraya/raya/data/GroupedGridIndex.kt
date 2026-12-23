package com.limaraya.raya.data

/** Compact row index for a grouped lazy grid. Each group adds exactly one header.
 * Avoids storing a Cell object for every photo when a large library is grouped. */
internal class GroupedGridIndex(private val count: Int, private val starts: IntArray) {
    val size: Int get() = count + starts.size

    /** Header rows return an encoded negative flat index; cells return their flat index. */
    fun flatIndexAt(row: Int): Int {
        require(row in 0 until size)
        var lo = 0
        var hi = starts.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] + mid <= row) lo = mid + 1 else hi = mid
        }
        val group = lo - 1
        if (group >= 0 && starts[group] + group == row) return -starts[group] - 1
        return row - lo
    }

    fun rowOfFlatIndex(index: Int): Int {
        require(index in 0 until count)
        var lo = 0
        var hi = starts.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (starts[mid] <= index) lo = mid + 1 else hi = mid
        }
        return index + lo
    }
}

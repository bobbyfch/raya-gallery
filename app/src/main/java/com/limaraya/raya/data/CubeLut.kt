package com.limaraya.raya.data

import java.io.BufferedReader
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.Reader
import java.nio.charset.CodingErrorAction
import kotlin.math.roundToInt

internal class InvalidCubeLutException(message: String) : IllegalArgumentException(message)

/** RGB 3D LUT in .cube order: red changes fastest, then green, then blue. */
internal class CubeLut private constructor(
    val size: Int,
    val title: String?,
    private val minimum: FloatArray,
    private val maximum: FloatArray,
    private val data: FloatArray,
    val sourceCode: String? = null,
) {
    // Input is 8-bit sRGB, so domain conversion can be paid once per cube.
    private val axes = Array(3) { channel ->
        val low = minimum[channel].toDouble()
        val high = maximum[channel].toDouble()
        DoubleArray(256) { ((it / 255.0 - low) / (high - low)).coerceIn(0.0, 1.0) * (size - 1) }
    }

    fun transformArgb(argb: Int, strength: Float = 1f): Int {
        val s = if (strength.isFinite()) strength.coerceIn(0f, 1f) else 0f
        if (s == 0f) return argb
        val r0 = argb ushr 16 and 255
        val g0 = argb ushr 8 and 255
        val b0 = argb and 255
        val rx = axes[0][r0]
        val gx = axes[1][g0]
        val bx = axes[2][b0]
        val r = rx.toInt().coerceAtMost(size - 2)
        val g = gx.toInt().coerceAtMost(size - 2)
        val b = bx.toInt().coerceAtMost(size - 2)
        val dr = rx - r
        val dg = gx - g
        val db = bx - b
        val stride = size * 3
        val plane = size * stride
        val offset = b * plane + g * stride + r * 3
        val red = channel(offset, stride, plane, dr, dg, db, r0, s)
        val green = channel(offset + 1, stride, plane, dr, dg, db, g0, s)
        val blue = channel(offset + 2, stride, plane, dr, dg, db, b0, s)
        return (argb and 0xff000000.toInt()) or (red shl 16) or (green shl 8) or blue
    }

    private fun channel(
        i: Int, stride: Int, plane: Int, r: Double, g: Double, b: Double, source: Int, strength: Float,
    ): Int {
        val lower = blend(blend(data[i].toDouble(), data[i + 3].toDouble(), r),
            blend(data[i + stride].toDouble(), data[i + stride + 3].toDouble(), r), g)
        val upper = blend(blend(data[i + plane].toDouble(), data[i + plane + 3].toDouble(), r),
            blend(data[i + plane + stride].toDouble(), data[i + plane + stride + 3].toDouble(), r), g)
        // Resolve half-value ties consistently despite interpolation roundoff.
        return (blend(source.toDouble(), blend(lower, upper, b) * 255.0, strength.toDouble()) + 1e-9)
            .coerceIn(0.0, 255.0).roundToInt()
    }

    /** Writes ASCII-compatible UTF-8 and leaves [output] open. */
    fun writeTo(output: OutputStream, title: String? = this.title) {
        val writer = output.bufferedWriter(Charsets.UTF_8)
        sourceCode?.takeIf(rawTherapeeCode::matches)?.let { code ->
            writer.append("# RAYA-RAWTHERAPEE ").append(code).append('\n')
            writer.append("# Source: RawTherapee Film Simulation Collection (2015-09-20)\n")
            writer.append("# Credits: Pat David, Pavlov Dmitry, Michael Ezra.\n")
            writer.append("# https://rawpedia.pixls.us/film_simulation/\n")
            writer.append("# CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/\n")
            writer.append("# Adapted by Raya: resampling and optional color adjustment.\n")
        }
        fun vec(value: FloatArray) = value.joinToString(" ")
        val safeTitle = title?.filterNot { it == '"' || it.isISOControl() || it.isSurrogate() }?.take(512)
        if (!safeTitle.isNullOrBlank()) writer.append("TITLE \"").append(safeTitle).append("\"\n")
        writer.append("LUT_3D_SIZE ").append(size.toString()).append('\n')
        writer.append("DOMAIN_MIN ").append(vec(minimum)).append('\n')
        writer.append("DOMAIN_MAX ").append(vec(maximum)).append('\n')
        for (j in data.indices step 3) {
            writer.append(data[j].toString()).append(' ')
                .append(data[j + 1].toString()).append(' ')
                .append(data[j + 2].toString()).append('\n')
        }
        writer.flush()
    }

    companion object {
        private const val MAX_SIZE = 65
        private const val MAX_BYTES = 16 * 1024 * 1024
        private const val MAX_LINE = 4096
        private val number = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?")
        private val rawTherapeeCode = Regex("FL-0[1-6]")
        private val integers = Regex("[0-9]{1,2}")
        private val spaces = Regex("[ \\t]+")

        private fun blend(a: Double, b: Double, t: Double) = a * (1 - t) + b * t

        /** Builds a cube from RGB-only samples of an 8-bit sRGB pixel transform. */
        fun sample(size: Int = 33, title: String? = null, sourceCode: String? = null, transform: (Int) -> Int): CubeLut {
            require(size in 2..MAX_SIZE)
            val values = FloatArray(size * size * size * 3)
            val codes = IntArray(size) { (255.0 * it / (size - 1)).roundToInt() }
            var offset = 0
            for (b in codes) for (g in codes) for (r in codes) {
                val output = transform(0xff000000.toInt() or (r shl 16) or (g shl 8) or b)
                values[offset++] = (output ushr 16 and 255) / 255f
                values[offset++] = (output ushr 8 and 255) / 255f
                values[offset++] = (output and 255) / 255f
            }
            return CubeLut(size, title, FloatArray(3), FloatArray(3) { 1f }, values, sourceCode)
        }

        /** Bounded UTF-8 import. Leaves the caller's stream open. */
        fun read(input: InputStream): CubeLut {
            val bounded = object : FilterInputStream(input) {
                private var remaining = MAX_BYTES
                private fun counted(result: Int, count: Int): Int {
                    remaining -= count
                    if (remaining < 0) throw InvalidCubeLutException("LUT exceeds 16 MiB")
                    return result
                }
                override fun read(): Int {
                    val result = super.read()
                    return counted(result, if (result >= 0) 1 else 0)
                }
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val result = super.read(b, off, minOf(len, remaining + 1))
                    return counted(result, result.coerceAtLeast(0))
                }
            }
            val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            return read(InputStreamReader(bounded, decoder))
        }

        /** Reader callers get the same structural limits and a 16 Mi-character cap. */
        fun read(input: Reader): CubeLut {
            val reader = if (input is BufferedReader) input else input.buffered()
            var consumed = 0
            var lineNumber = 0
            var size = 0
            var title: String? = null
            var sourceCode: String? = null
            var low: FloatArray? = null
            var high: FloatArray? = null
            var values: FloatArray? = null
            var count = 0
            val line = StringBuilder()
            fun fail(detail: String): Nothing = throw InvalidCubeLutException("Line $lineNumber: $detail")
            fun parse(token: String): Float {
                if (!number.matches(token)) fail("invalid number")
                return token.toFloatOrNull()?.takeIf { it.isFinite() } ?: fail("nonfinite number")
            }
            fun triple(parts: List<String>, first: Int): FloatArray {
                if (parts.size != first + 3) fail("expected three numbers")
                return FloatArray(3) { parse(parts[first + it]) }
            }
            // Handle LF, CRLF, and bare CR without allowing a giant BufferedReader.readLine().
            var previousCr = false
            fun nextLine(): String? {
                line.setLength(0)
                while (true) {
                    val c = reader.read()
                    if (c < 0) return if (line.isEmpty()) null else line.toString()
                    if (++consumed > MAX_BYTES) fail("LUT exceeds 16 Mi characters")
                    val wasCr = previousCr
                    previousCr = c == 13
                    if (c == 10 && wasCr) continue
                    if (c == 10 || c == 13) return line.toString()
                    if (line.length == MAX_LINE) fail("line exceeds $MAX_LINE characters")
                    line.append(c.toChar())
                }
            }
            while (true) {
                var text = nextLine() ?: break
                lineNumber++
                if (lineNumber == 1) text = text.removePrefix("\uFEFF")
                val header = text.trim()
                if (count == 0 && sourceCode == null && header.startsWith("# RAYA-RAWTHERAPEE ")) {
                    sourceCode = header.removePrefix("# RAYA-RAWTHERAPEE ").takeIf(rawTherapeeCode::matches)
                }
                var quoted = false
                for (index in text.indices) {
                    if (text[index] == '"') quoted = !quoted
                    else if (text[index] == '#' && !quoted) {
                        text = text.substring(0, index)
                        break
                    }
                }
                text = text.trim()
                if (text.isEmpty()) continue
                val separator = text.indexOfFirst { it == ' ' || it == '\t' }
                val key = if (separator < 0) text else text.substring(0, separator)
                when (key) {
                    "TITLE" -> {
                        if (count != 0 || title != null || separator < 0) fail("misplaced or duplicate TITLE")
                        val rest = text.substring(separator).trim()
                        if (rest.length < 2 || rest.first() != '"' || rest.last() != '"' ||
                            rest.substring(1, rest.lastIndex).any { it == '"' || it.isISOControl() }
                        ) fail("expected quoted TITLE")
                        title = rest.substring(1, rest.lastIndex)
                    }
                    "LUT_1D_SIZE", "LUT_1D_INPUT_RANGE" -> fail("1D and combined LUTs are not supported")
                    "LUT_3D_SIZE" -> {
                        val parts = text.split(spaces)
                        if (size != 0 || count != 0 || parts.size != 2 || !integers.matches(parts[1])) {
                            fail("invalid or duplicate LUT_3D_SIZE")
                        }
                        size = parts[1].toInt()
                        if (size !in 2..MAX_SIZE) fail("3D size must be between 2 and $MAX_SIZE")
                        values = FloatArray(size * size * size * 3)
                    }
                    "DOMAIN_MIN", "DOMAIN_MAX" -> {
                        if (count != 0) fail("domain must precede LUT entries")
                        val parts = text.split(spaces)
                        if (key == "DOMAIN_MIN") {
                            if (low != null) fail("duplicate DOMAIN_MIN")
                            low = triple(parts, 1)
                        } else {
                            if (high != null) fail("duplicate DOMAIN_MAX")
                            high = triple(parts, 1)
                        }
                    }
                    else -> {
                        val target = values ?: fail("LUT_3D_SIZE must precede LUT entries")
                        if (count == target.size) fail("extra LUT entries")
                        val parts = text.split(spaces)
                        if (parts.size != 3) fail("expected an RGB triple")
                        repeat(3) { target[count++] = parse(parts[it]) }
                    }
                }
            }
            val target = values ?: fail("missing LUT_3D_SIZE")
            if (count != target.size) fail("expected ${target.size / 3} entries, got ${count / 3}")
            val minimum = low ?: FloatArray(3)
            val maximum = high ?: FloatArray(3) { 1f }
            if (minimum.indices.any { minimum[it] >= maximum[it] }) fail("DOMAIN_MIN must be below DOMAIN_MAX")
            return CubeLut(size, title, minimum, maximum, target, sourceCode)
        }
    }
}

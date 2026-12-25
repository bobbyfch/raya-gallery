package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings recommendations were removed; compression advice stays contextual. */
class CompressionAdviceTest {
    @Test
    fun compressionAdviceUsesAvailableStorageWithoutPromisingOutputBytes() {
        assertEquals(null, suggestedCompression(200L * 1024, 10.0))
        assertEquals(null, suggestedCompression(null, .5))
        assertEquals(CompressionAdvice(1080, 82), suggestedCompression(25_000_000L, .5))
        assertEquals(CompressionAdvice(4096, 82), suggestedCompression(25_000_000L, 10.0))
        assertEquals(CompressionAdvice(2048, 82), suggestedCompression(5_000_000L, 10.0))
    }
}

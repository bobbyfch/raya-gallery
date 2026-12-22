package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatchTagTest {
    @Test fun localBatchPreservesOtherMetadataAndDoesNotOverrunTagCap() {
        val existing = ItemMeta(setOf("travel"), rating = 5, caption = "keep me")
        val full = ItemMeta(tags = (1..32).map { "tag $it" }.toSet(), caption = "full")
        val original = mapOf("a" to existing, "b" to full, "c" to ItemMeta(tags = setOf("TRAVEL")))
        val (next, result) = prepareBatchTag(original, setOf("a", "b", "c", "d"), " travel ")
        assertEquals(BatchTagResult(1, 2, 1), result)
        assertEquals(existing, next["a"])
        assertEquals(full, next["b"])
        assertEquals(original["c"], next["c"])
        assertEquals(ItemMeta(tags = setOf("travel")), next["d"])
        assertEquals(3, original.size)
    }

    @Test fun invalidTagsAreRejected() {
        assertNull(normalizeBatchTag(" \n"))
        assertNull(normalizeBatchTag("bad\"tag"))
        assertNull(normalizeBatchTag("a".repeat(65)))
    }
}

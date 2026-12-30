package com.limaraya.raya.feature.tools

import com.limaraya.raya.data.CompressionResult
import com.limaraya.raya.data.CopyFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompressBatchPhotoTest {
    @Test fun localReferencesMustMatchSelectionAndSystemGrantHasNoReferences() {
        val selected = listOf("content://media/photo1", "content://media/photo2")
        assertEquals(emptyMap<String, String>(), batchPhotoReferences(selected, emptyList()))
        assertEquals(selected.zip(listOf("r1", "r2")).toMap(), batchPhotoReferences(selected, listOf("r1", "r2")))
        assertNull(batchPhotoReferences(selected, listOf("r1")))
        assertNull(batchPhotoReferences(selected, listOf("r1", "")))
        assertNull(batchPhotoReferences(listOf(selected[0], selected[0]), emptyList()))
        assertNull(batchPhotoReferences(List(BATCH_PHOTO_LIMIT + 1) { "photo$it" }, emptyList()))
    }

    @Test fun batchReportsSizeConstraintsRatherThanGenericSaveFailure() {
        assertEquals(CopyFailure.NotSmaller, batchCompressionFailure(CompressionResult.NotSmaller(100, 200)))
        assertEquals(CopyFailure.TargetMissed, batchCompressionFailure(CompressionResult.TargetMissed(100, 200)))
        assertEquals(CopyFailure.OriginalSizeUnknown, batchCompressionFailure(CompressionResult.OriginalSizeUnknown))
        assertEquals(CopyFailure.Unsupported, batchCompressionFailure(CompressionResult.Unsupported))
        assertEquals(CopyFailure.Unavailable, batchCompressionFailure(CompressionResult.Unavailable))
        assertEquals(CopyFailure.Memory, batchCompressionFailure(CompressionResult.Memory))
        assertEquals(CopyFailure.Save, batchCompressionFailure(CompressionResult.SaveFailed))
    }
}

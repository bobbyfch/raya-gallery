package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleFacesTest {
    private fun face(key: String, vararg v: Float) =
        FaceRecord(key, 0f, 0f, 0.5f, 0.5f, l2Normalize(v.toList().toFloatArray()))

    @Test fun samePersonClustersAndStrangersSeparate() {
        val faces = listOf(
            face("a", 1f, 0f, 0f), face("b", 0.95f, 0.1f, 0f),
            face("c", 0f, 1f, 0f), face("d", 0.1f, 0.95f, 0f),
            face("e", 0f, 0f, 1f),
        )
        val groups = clusterFaces(faces, emptyMap())
        assertEquals(2, groups.size)
        assertTrue(groups.all { it.itemKeys.size == 2 })
    }

    @Test fun nameSurvivesViaStoredCentroidAndMergeApplies() {
        val faces = listOf(
            face("a", 1f, 0f), face("b", 0.95f, 0.1f),
            face("c", 0f, 1f), face("d", 0.1f, 0.95f),
        )
        val first = clusterFaces(faces, emptyMap())
        val meta = first.associate { it.id to PersonMeta(name = "Orang ${it.id.take(2)}", centroid = it.centroid) }
        val again = clusterFaces(faces + face("e", 0.9f, 0.2f), meta)
        assertEquals(first.map { it.id }.toSet(), again.map { it.id }.toSet())
        val mergedMeta = meta + (again[1].id to meta.getValue(again[1].id).copy(mergedInto = again[0].id))
        val merged = clusterFaces(faces, mergedMeta)
        assertEquals(1, merged.size)
        assertEquals(4, merged[0].itemKeys.size)
    }

    @Test fun cosineAndNormalize() {
        assertEquals(1f, cosine(floatArrayOf(1f, 0f), floatArrayOf(2f, 0f)), 0.001f)
        assertEquals(0f, cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 0.001f)
    }
}

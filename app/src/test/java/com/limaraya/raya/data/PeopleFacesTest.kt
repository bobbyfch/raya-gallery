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

class PeopleCoverAndCentroidTest {
    private fun face(key: String, l: Float, t: Float, r: Float, b: Float, vararg v: Float) =
        FaceRecord(key, l, t, r, b, l2Normalize(v.toList().toFloatArray()))

    @org.junit.Test fun coverTransformCentersOffCenterFace() {
        // Wajah kecil di kiri foto landscape: skala naik, geser ke kanan.
        val f = face("a", 0.05f, 0.3f, 0.25f, 0.6f, 1f, 0f)
        val tr = faceCoverTransform(f, 4000, 3000)
        org.junit.Assert.assertTrue(tr.scale > 1f)
        org.junit.Assert.assertTrue(tr.shiftX > 0f)
        // Wajah besar di tengah: tanpa skala/geser berarti.
        val big = face("b", 0.1f, 0.1f, 0.9f, 0.9f, 1f, 0f)
        val tr2 = faceCoverTransform(big, 3000, 3000)
        org.junit.Assert.assertEquals(1f, tr2.scale, 0.001f)
        org.junit.Assert.assertEquals(0f, tr2.shiftX, 0.001f)
    }

    @org.junit.Test fun storedCentroidNotOverwrittenByFirstNewFace() {
        val meta = mapOf("old" to PersonMeta(
            name = "Ibu", centroid = l2Normalize(floatArrayOf(1f, 0f))))
        val faces = listOf(
            face("a", 0f, 0f, 0.5f, 0.5f, 0.8f, 0.6f),
            face("b", 0f, 0f, 0.5f, 0.5f, 0.85f, 0.5f),
        )
        val groups = clusterFaces(faces, meta)
        org.junit.Assert.assertEquals(1, groups.size)
        org.junit.Assert.assertEquals("Ibu", groups[0].name)
        // Centroid tetap dekat arah lama, bukan menempel wajah pertama.
        org.junit.Assert.assertTrue(groups[0].centroid[0] > 0.9f)
        org.junit.Assert.assertTrue(groups[0].coverFace != null)
    }
}

class PeopleScannedTokenTest {
    @org.junit.Test fun editedPhotoGetsNewToken() {
        val before = peopleScannedToken("content://media/1", 10, 1000, 100)
        // Revisi sama = token sama (tidak dipindai ulang), foto diedit
        // (generation/ukuran berubah) = token baru (dipindai ulang).
        org.junit.Assert.assertEquals(
            before, peopleScannedToken("content://media/1", 10, 1000, 100))
        org.junit.Assert.assertNotEquals(
            before, peopleScannedToken("content://media/1", 11, 1200, 200))
        org.junit.Assert.assertNotEquals(
            before, peopleScannedToken("content://media/2", 10, 1000, 100))
    }
}

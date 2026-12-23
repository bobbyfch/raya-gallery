package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemMetaAnnotationTest {
    @Test fun yearAndMonthPrecisionAreDistinctAndNeverCreateADay() {
        assertEquals(CaptureDateEstimate(1998), parseCaptureDateEstimate("1998", ""))
        assertEquals("1998", CaptureDateEstimate(1998).label)
        assertEquals(CaptureDateEstimate(1998, 3), parseCaptureDateEstimate("1998", "03"))
        assertEquals("1998-03", CaptureDateEstimate(1998, 3).label)
        assertNull(parseCaptureDateEstimate("", "3"))
        assertNull(parseCaptureDateEstimate("199", "3"))
        assertNull(parseCaptureDateEstimate("1998", "13"))
        assertNull(parseCaptureDateEstimate("1998-"))
        assertNull(parseCaptureDateEstimate("1998-03-01"))
    }

    @Test fun oldJsonPreservesUserDataAndNewJsonRoundTrips() {
        val legacy = """{"p":{"tags":["trip"],"rating":4,"caption":"keep this"}}"""
        val old = decodeItemMeta(legacy).getValue("p")
        assertEquals(ItemMeta(setOf("trip"), 4, "keep this"), old)
        val extended = old.copy(captureEstimate = CaptureDateEstimate(1998, 3),
            placeLabel = "Jogja", people = setOf("Ibu", "Ayu"), contextIdentity = ItemContextIdentity(123L, "primary"))
        assertEquals(mapOf("p" to extended), decodeItemMeta(encodeItemMeta(mapOf("p" to extended))))
        val yearOnly = extended.copy(captureEstimate = CaptureDateEstimate(1998))
        assertEquals(yearOnly, decodeItemMeta(encodeItemMeta(mapOf("p" to yearOnly))).getValue("p"))
        assertFalse(encodeItemMeta(mapOf("p" to old)).contains("captureEstimate"))
    }

    @Test fun invalidPrecisionDoesNotDropLegacyTagsOrCaption() {
        val raw = """{"p":{"tags":["trip"],"rating":3,"caption":"retain","captureEstimate":{"year":1998,"month":13},"placeLabel":"Jogja","people":["Ayu",7]}}"""
        val row = decodeItemMeta(raw).getValue("p")
        assertEquals(setOf("trip"), row.tags)
        assertEquals("retain", row.caption)
        assertEquals(3, row.rating)
        assertNull(row.captureEstimate)
        assertEquals("Jogja", row.placeLabel)
        assertEquals(setOf("Ayu"), row.people)
    }

    @Test fun contextOnlyRecordsAreNotEmptyAndBatchTagKeepsThem() {
        val old = ItemMeta(captureEstimate = CaptureDateEstimate(1988), placeLabel = "Solo", people = setOf("Ibu"))
        assertFalse(old.isEmpty)
        assertFalse(ItemMeta(placeLabel = "Solo").isEmpty)
        assertFalse(ItemMeta(people = setOf("Ibu")).isEmpty)
        assertTrue(ItemMeta().isEmpty)
        val (rows, _) = prepareBatchTag(mapOf("p" to old), setOf("p"), "Family")
        assertEquals(old.copy(tags = setOf("Family")), rows.getValue("p"))
    }

    @Test fun editsMergeConcurrentBatchTagsAndPreserveExistingContext() {
        val baseline = ItemMeta(tags = setOf("old"), rating = 2, caption = "note",
            captureEstimate = CaptureDateEstimate(1998), people = setOf("Ibu"))
        val current = baseline.copy(tags = setOf("old", "batch"), placeLabel = "Jogja")
        val draft = baseline.copy(tags = setOf("new"), rating = 4)
        assertEquals(current.copy(tags = setOf("batch", "new"), rating = 4),
            mergeItemMetaEdits(current, baseline, draft))
        val cleared = draft.copy(captureEstimate = null, people = emptySet())
        val saved = mergeItemMetaEdits(current, baseline, cleared)
        assertNull(saved.captureEstimate)
        assertTrue(saved.people.isEmpty())
        assertEquals("Jogja", saved.placeLabel)
        assertEquals("note", saved.caption)
    }

    @Test fun normalizesBoundedPeopleAndPlaceWithLegacyFieldsUnchanged() {
        val draft = mediaInfoEdits("travel", 5, "memo", CaptureDateEstimate(1998),
            " Solo ", " Ayu, ayu , Ibu , , Budi")
        assertEquals(setOf("Ayu", "Ibu", "Budi"), draft.people)
        assertEquals("Solo", draft.placeLabel)
        assertEquals(ItemMeta(setOf("travel"), 5, "memo", CaptureDateEstimate(1998), "Solo",
            setOf("Ayu", "Ibu", "Budi")), draft.asItemMeta())
        assertEquals(120, normalizeManualPlace("x".repeat(140)).length)
        assertEquals(32, normalizeManualPeople((1..100).map { "person $it" }).size)
    }

    @Test fun privateContextIsScopedToProviderIdentityAndDoesNotLeakAfterReuse() {
        val old = ItemMeta(tags = setOf("legacy"), rating = 4, caption = "note",
            captureEstimate = CaptureDateEstimate(1998), placeLabel = "Jogja", people = setOf("Ibu"))
        val identity = ItemContextIdentity(1000L, "primary")
        val bound = old.bindContext(identity)
        assertEquals(bound, bound.forIdentity(identity))
        val withheld = ItemMeta(setOf("legacy"), 4, "note")
        assertEquals(withheld, bound.forIdentity(ItemContextIdentity(1001L, "primary")))
        assertEquals(withheld, bound.forIdentity(ItemContextIdentity(1000L, "other")))
        assertEquals(withheld, bound.forIdentity(null))
        assertEquals(withheld, old.forIdentity(identity)) // unbound rows not exposed
        assertEquals(withheld, old.bindContext(null))
        val query = parseQuery("person:Ibu place:Jogja estimate:1998")
        assertFalse(matchesAnnotationFilters(query, bound.forIdentity(ItemContextIdentity(1001L, "primary"))))
        assertTrue(matchesAnnotationFilters(query, bound.forIdentity(identity)))
    }

    @Test fun localContextSearchIsExplicitAndNeverInventsMonth() {
        val row = ItemMeta(caption = "Memo", tags = setOf("Family"), people = setOf("Ayu Video", "Ibu"),
            placeLabel = "Jawa Tengah", captureEstimate = CaptureDateEstimate(1998))
        val parsed = parseQuery("""person:"Ayu Video" place:"Jawa Tengah" estimate:1998""")
        assertTrue(parsed.valid)
        assertTrue(parsed.terms.isEmpty())
        assertFalse(parsed.onlyVideo)
        assertNull(parsed.fromMs)
        assertEquals(CaptureDateEstimate(1998), parsed.estimatedCapture)
        assertTrue(matchesAnnotationFilters(parsed, row))
        assertFalse(matchesAnnotationFilters(parsed, ItemMeta()))
        assertFalse(matchesAnnotationFilters(parseQuery("estimate:1998-03"), row))
        assertTrue(matchesAnnotationFilters(parseQuery("estimate:1998-03"),
            row.copy(captureEstimate = CaptureDateEstimate(1998, 3))))
        assertFalse(parseQuery("estimate:1998-13").valid)
        assertFalse(parseQuery("estimate:1998 estimate:1999").valid)
        assertEquals(setOf("ayu video"), parseQuery(SearchFilterChoice.Photos.toggle(
            "person:\"Ayu Video\"", "photo")).requiredPeople)
        assertEquals(setOf("jawa tengah", "ayu video", "ibu", "memo", "family"),
            annotationSearchFields(row).toSet())
    }
}

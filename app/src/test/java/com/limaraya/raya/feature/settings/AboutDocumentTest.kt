package com.limaraya.raya.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutDocumentTest {
    @Test fun documentSearchAndMarkdownNavigationBoundary() {
        val item = AboutBlock.Paragraph(aboutInline("Film Lab [source](https://example.com/NOTICE.md#credits)"))
        assertTrue(matchesAboutSearch(item, "film lab"))
        assertTrue(matchesAboutSearch(item, "NOTICE"))
        assertFalse(matchesAboutSearch(item, "vault"))
        assertFalse(mayOpenAboutSource("https://github.com/a/b/blob/main/README.md?x=1"))
        assertFalse(mayOpenAboutSource("https://raw.githubusercontent.com/a/b/main/LICENSE"))
        assertTrue(mayOpenAboutSource("https://commons.wikimedia.org/wiki/File:example.jpg"))
    }

    @Test fun notesRetainHeadingsAndWrappedBulletsWithoutMarkup() {
        val source = """
            # Changelog
            ## Latest
            - **Crop** works with
              a wrapped detail and [local guide](EDITOR.md).
            - `Another` change.
            ## Earlier
            Historical information.
        """.trimIndent()
        val blocks = parseAboutDocument(source)
        assertEquals(6, blocks.size)
        assertEquals(AboutBlock.Heading("Latest"), blocks[1])
        val first = blocks[2] as AboutBlock.Paragraph
        assertTrue(first.bullet)
        assertEquals("Crop works with a wrapped detail and local guide.", first.inline.text)
        assertTrue(first.inline.links.isEmpty())
        assertEquals("Another change.", (blocks[3] as AboutBlock.Paragraph).inline.text)
        assertEquals(AboutBlock.Heading("Earlier"), blocks[4])
        assertEquals("Historical information.", (blocks[5] as AboutBlock.Paragraph).inline.text)
    }

    @Test fun historicalAttributionRetainsFullParenthesizedSourceAndLicense() {
        val photo = "https://commons.wikimedia.org/wiki/File:Fujifilm_X100_(5759943145).jpg"
        val license = "https://creativecommons.org/licenses/by/2.0/"
        val inline = aboutInline("[Fujifilm X100 (5759943145)]($photo) by **bfishadow**, [CC BY 2.0]($license).")
        assertEquals("Fujifilm X100 (5759943145) by bfishadow, CC BY 2.0.", inline.text)
        assertEquals(listOf(photo, license), inline.links.map { it.url })
    }

    @Test fun filmLabTableRetainsEachSourceAndWholeSha() {
        val sha = "bf39dca9fffb798a88ffa9139f4adedb4523ed37aabd667cec3ecc045cf64a04"
        val source = """
            # Film Lab
            | Code | Upstream table | SHA-256 of adapted table |
            |---|---|---|
            | FL-01 | [Kodak Portra 400 2.png](https://example.com/source.png) | `$sha` |
        """.trimIndent()
        val blocks = parseAboutDocument(source)
        assertEquals(2, blocks.size)
        val row = blocks[1] as AboutBlock.TableEntry
        assertEquals("FL-01", row.cells[0].text)
        assertEquals("https://example.com/source.png", row.cells[1].links.single().url)
        assertEquals(sha, row.cells[2].text)
    }

    @Test fun fullLegalTextIsNotMarkdownAndOnlyHttpsSourcesAreActions() {
        val source = "Terms with *literal* characters.\nLine 2.\n\nParagraph 2."
        val legal = parseAboutLegalText(source)
        assertEquals(2, legal.size)
        assertEquals("Terms with *literal* characters.\nLine 2.", (legal[0] as AboutBlock.Paragraph).inline.text)
        val inline = aboutInline("[Site](https://example.com) ([File](file:///private.txt))")
        assertEquals("Site (File)", inline.text)
        assertEquals(listOf("https://example.com"), inline.links.map { it.url })
        assertFalse((legal[0] as AboutBlock.Paragraph).bullet)
    }
}

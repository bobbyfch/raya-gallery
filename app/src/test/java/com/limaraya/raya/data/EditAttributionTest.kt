package com.limaraya.raya.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditAttributionTest {
    private fun packet(body: String) = """
        <r:RDF xmlns:r="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
               xmlns:x="http://ns.adobe.com/xap/1.0/"
               xmlns:m="http://ns.adobe.com/xap/1.0/mm/"
               xmlns:e="http://ns.adobe.com/xap/1.0/sType/ResourceEvent#">
          <r:Description x:CreatorTool="Adobe Photoshop">
            $body
          </r:Description>
        </r:RDF>
    """.trimIndent().encodeToByteArray()

    @Test fun creatorToolAndExifSoftwareAreNotEditEvidence() {
        assertEquals(EditAttribution(listOf("Adobe Photoshop", "Apple Camera"), null),
            describeEditAttribution(" Apple Camera ", packet("")))
    }

    @Test fun editActionAndAgentMustBeInSameHistoryEvent() {
        val before = """<r:li e:action="edited"/><r:li e:action="saved" e:softwareAgent="Lightroom"/>"""
        assertNull(describeEditAttribution(null, packet("<m:History><r:Seq>$before</r:Seq></m:History>"))?.editedBy)
        val explicit = """<r:li r:parseType="Resource"><e:action>edited</e:action><e:softwareAgent>Snapseed</e:softwareAgent></r:li>"""
        assertEquals("Snapseed", describeEditAttribution(null, packet("<m:History><r:Seq>$explicit$before</r:Seq></m:History>"))?.editedBy)
        assertNull(describeEditAttribution(null, packet(explicit))?.editedBy)
    }

    @Test fun badPacketsCannotEraseExifOrResolveExternalEntities() {
        val packet = """<!DOCTYPE doc [<!ENTITY injected SYSTEM "urn:raya:blocked-entity">]><doc>&injected;</doc>"""
        assertEquals(EditAttribution(listOf("Camera"), null), describeEditAttribution("Camera", packet.encodeToByteArray()))
        assertNull(describeEditAttribution(null, packet.encodeToByteArray()))
        assertNull(describeEditAttribution(null, ByteArray(65537)))
    }
}

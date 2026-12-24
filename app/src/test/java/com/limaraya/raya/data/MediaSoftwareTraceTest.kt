package com.limaraya.raya.data

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.util.zip.CRC32

class MediaSoftwareTraceTest {
    @Test fun xmpHistoryKeepsSeveralAppsAndActionsSeparate() {
        val text = """<r:RDF xmlns:r="http://www.w3.org/1999/02/22-rdf-syntax-ns#" xmlns:x="http://ns.adobe.com/xap/1.0/"
           xmlns:m="http://ns.adobe.com/xap/1.0/mm/" xmlns:e="http://ns.adobe.com/xap/1.0/sType/ResourceEvent#">
           <r:Description x:CreatorTool="Lightroom"><m:History><r:Seq>
           <r:li e:action="created" e:softwareAgent="Adobe Lightroom"/>
           <r:li e:action="edited" e:softwareAgent="Adobe Photoshop"/>
           <r:li e:action="cropped" e:softwareAgent="Snapseed"/>
           <r:li e:action="filtered" e:softwareAgent="VSCO"/>
           <r:li e:action="saved" e:softwareAgent="CapCut"/>
           </r:Seq></m:History></r:Description></r:RDF>"""
        val result = requireNotNull(mediaSoftwareAttribution(null,listOf(("head"+text+"tail").encodeToByteArray()),false))
        assertEquals(listOf("Adobe Lightroom"),result.createdBy)
        assertEquals(listOf("Adobe Photoshop","Snapseed"),result.editedHistory)
        assertEquals(listOf("VSCO"),result.processedBy)
        assertEquals(listOf("CapCut"),result.savedBy)
        assertEquals("Snapseed",result.editedBy)
        assertNull(mediaSoftwareAttribution(null,listOf("Edited by Photoshop in the caption".encodeToByteArray()),false))
    }
    @Test fun pngSoftwareIsAnAppTraceNotEditProof() {
        val signature = byteArrayOf(0x89.toByte(),0x50,0x4e,0x47,13,10,26,10)
        val payload = "Software\u0000Adobe Photoshop 2026".encodeToByteArray()
        val type = "tEXt".encodeToByteArray()
        val crc = CRC32().apply { update(type); update(payload) }.value.toInt()
        val chunk = ByteBuffer.allocate(payload.size+12).putInt(payload.size).put(type).put(payload).putInt(crc).array()
        val result = requireNotNull(mediaSoftwareAttribution(null,listOf(signature+chunk),false))
        assertEquals(listOf("Adobe Photoshop 2026"),result.containerTools)
        assertNull(result.editedBy)
        val damaged = (signature+chunk).apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        assertNull(mediaSoftwareAttribution(null,listOf(damaged),false))
    }
    @Test fun bmffCompleteEncoderTagDoesNotClaimEdit() {
        val name = "DaVinci Resolve".encodeToByteArray()
        val child = ByteBuffer.allocate(16+name.size).putInt(16+name.size).put("data".encodeToByteArray())
            .putInt(1).putInt(0).put(name).array()
        val tag = ByteBuffer.allocate(8+child.size).putInt(8+child.size)
            .put(byteArrayOf(0xa9.toByte(),0x74,0x6f,0x6f)).put(child).array()
        val head = ByteBuffer.allocate(16).putInt(16).put("ftyp".encodeToByteArray()).put("isom".encodeToByteArray()).putInt(0).array()
        val result = requireNotNull(mediaSoftwareAttribution(null,listOf(head, tag),true))
        assertEquals(listOf("DaVinci Resolve"),result.containerTools)
        assertNull(result.editedBy)
        assertNull(mediaSoftwareAttribution(null,listOf(head,tag.copyOf(tag.size-1)),true))
    }
    @Test fun matroskaReadingIsRestrictedToSegmentInfo() {
        val app = "mkvmerge".encodeToByteArray()
        val element = byteArrayOf(0x57,0x41,(0x80+app.size).toByte())+app
        val info = byteArrayOf(0x15,0x49,0xa9.toByte(),0x66,(0x80+element.size).toByte())+element
        val header = byteArrayOf(0x1a,0x45,0xdf.toByte(),0xa3.toByte(),0x80.toByte(),0x18,0x53,0x80.toByte(),0x67,0xff.toByte())
        assertEquals(listOf("mkvmerge"),matroskaWritingTools(header+info))
        assertTrue(matroskaWritingTools(header+element).isEmpty())
        assertTrue(matroskaWritingTools((header+info).copyOf(header.size+info.size-1)).isEmpty())
    }
}

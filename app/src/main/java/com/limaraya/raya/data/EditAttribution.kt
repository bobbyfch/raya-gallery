package com.limaraya.raya.data

import java.io.StringReader
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

internal data class EditAttribution(
    val software: List<String>,
    val editedBy: String?,
    val createdBy: List<String> = emptyList(),
    val editedHistory: List<String> = emptyList(),
    val processedBy: List<String> = emptyList(),
    val savedBy: List<String> = emptyList(),
    val containerTools: List<String> = emptyList(),
)

private const val RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#"
private const val XMP = "http://ns.adobe.com/xap/1.0/"
private const val MM = "http://ns.adobe.com/xap/1.0/mm/"
private const val EVENT = "http://ns.adobe.com/xap/1.0/sType/ResourceEvent#"
private val blockedMarkup = Regex("<!\\s*(?:DOCTYPE|ENTITY)\\b", RegexOption.IGNORE_CASE)

internal fun String?.cleanSoftware(): String? = this?.trim()?.takeIf {
    it.length in 1..120 && it.none { ch -> ch.isISOControl() || ch in '\u202A'..'\u202E' ||
        ch in '\u2066'..'\u2069' || ch == '\uFFFD' }
}

/** Reports declared history, never authentication. CreatorTool/Software alone do not prove a pixel edit. */
internal fun describeEditAttribution(exifSoftware: String?, xmp: ByteArray?): EditAttribution? {
    val exif = exifSoftware.cleanSoftware()
    val packet = xmp?.takeIf { it.size in 1..65536 }?.decodeToString()?.removePrefix("\uFEFF")
    val history = packet?.takeUnless { blockedMarkup.containsMatchIn(it) || '\u0000' in it }?.let { xml ->
        runCatching {
            val facts = XmpEditFacts()
            val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().xmlReader
            parser.entityResolver = org.xml.sax.EntityResolver { _, _ -> InputSource(StringReader("")) }
            parser.contentHandler = facts
            parser.errorHandler = facts
            parser.parse(InputSource(StringReader(xml)))
            facts
        }.getOrNull()
    }
    val software = listOfNotNull(history?.creator, exif).distinctBy { it.lowercase() }
    val result = EditAttribution(software, history?.editor,
        history?.creators.orEmpty(), history?.editors.orEmpty(), history?.processors.orEmpty(), history?.savers.orEmpty())
    return result.takeIf { it.software.isNotEmpty() || it.editedBy != null || it.createdBy.isNotEmpty() ||
        it.processedBy.isNotEmpty() || it.savedBy.isNotEmpty() }
}

private class XmpEditFacts : DefaultHandler() {
    var creator: String? = null
    var editor: String? = null
    val creators = mutableListOf<String>()
    val editors = mutableListOf<String>()
    val processors = mutableListOf<String>()
    val savers = mutableListOf<String>()
    private fun MutableList<String>.record(text: String) {
        if (size < 12 && none { it.equals(text, true) }) add(text)
    }
    private var depth = 0
    private var historyDepth = 0
    private var eventDepth = 0
    private var captureDepth = 0
    private var field = ""
    private val value = StringBuilder()
    private var action: String? = null
    private var agent: String? = null

    override fun startElement(uri: String, name: String, qName: String, attr: Attributes) {
        depth++
        if (depth > 40) throw org.xml.sax.SAXException("XMP too deeply nested")
        if (uri == MM && name == "History" && historyDepth == 0) historyDepth = depth
        if (historyDepth != 0 && uri == RDF && name == "li" && eventDepth == 0) {
            eventDepth = depth
            action = null
            agent = null
        }
        if (eventDepth != 0 && (depth == eventDepth || (depth == eventDepth + 1 && uri == RDF && name == "Description"))) {
            action = attr.getValue(EVENT, "action").cleanSoftware() ?: action
            agent = attr.getValue(EVENT, "softwareAgent").cleanSoftware() ?: agent
        }
        if (historyDepth == 0 && uri == RDF && name == "Description" && creator == null) {
            creator = attr.getValue(XMP, "CreatorTool").cleanSoftware()
        }
        if (captureDepth == 0) {
            field = when {
                historyDepth == 0 && uri == XMP && name == "CreatorTool" -> "creator"
                eventDepth != 0 && depth in (eventDepth + 1)..(eventDepth + 2) && uri == EVENT &&
                    name in setOf("action", "softwareAgent") -> name
                else -> ""
            }
            if (field.isNotEmpty()) {
                captureDepth = depth
                value.clear()
            }
        } else if (depth > captureDepth) {
            field = ""
        }
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        if (field.isNotEmpty() && value.length <= 120) {
            value.append(ch, start, length.coerceAtMost(121 - value.length))
        }
    }

    override fun endElement(uri: String, name: String, qName: String) {
        if (depth == captureDepth) {
            value.toString().cleanSoftware()?.let { text ->
                when (field) {
                    "creator" -> if (creator == null) creator = text
                    "action" -> action = text
                    "softwareAgent" -> agent = text
                }
            }
            field = ""
            captureDepth = 0
        }
        if (depth == eventDepth) {
            agent?.let { name ->
                when (action?.lowercase()) {
                    "created" -> creators.record(name)
                    "edited", "cropped" -> { editor = name; editors.record(name) }
                    "filtered", "resized", "converted", "formatted", "produced" -> processors.record(name)
                    "saved", "published", "exported", "version_updated" -> savers.record(name)
                }
            }
            eventDepth = 0
        }
        if (depth == historyDepth) historyDepth = 0
        depth--
    }
}

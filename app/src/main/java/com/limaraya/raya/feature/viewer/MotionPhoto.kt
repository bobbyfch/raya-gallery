package com.limaraya.raya.feature.viewer

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Xml
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

private const val CAMERA = "http://ns.google.com/photos/1.0/camera/"
private const val CONTAINER = "http://ns.google.com/photos/1.0/container/"
private const val ITEM = "http://ns.google.com/photos/1.0/container/item/"

/** Support the common Android layout: a primary JPEG followed by a terminal MP4. */
internal suspend fun hasJpegMotionPhoto(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val xmp = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeBytes(ExifInterface.TAG_XMP)
        } ?: return@withContext false
        if (xmp.size !in 1..65_536) return@withContext false
        val length = motionLength(xmp.toString(Charsets.UTF_8)) ?: return@withContext false
        if (length !in 16..80_000_000) return@withContext false
        val fd = resolver.openFileDescriptor(uri, "r") ?: return@withContext false
        ParcelFileDescriptor.AutoCloseInputStream(fd).use { stream ->
            val total = fd.statSize
            if (total <= length + 2) return@use false
            val channel = stream.channel
            val header = ByteArray(2)
            if (stream.read(header) != 2 || header[0] != 0xff.toByte() || header[1] != 0xd8.toByte()) return@use false
            channel.position(total - length)
            val box = ByteArray(8)
            if (stream.read(box) != 8) return@use false
            val boxSize = box.take(4).fold(0L) { n, x -> (n shl 8) or (x.toLong() and 255) }
            boxSize in 8..length && box.copyOfRange(4, 8).contentEquals("ftyp".toByteArray())
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
}

internal fun motionLength(xmp: String): Long? {
    if (xmp.contains("<!DOCTYPE", ignoreCase = true)) return null
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    parser.setInput(StringReader(xmp))
    var flag: String? = null
    var legacyFlag: String? = null
    var legacyOffset: Long? = null
    var directoryDepth = -1
    val entries = mutableListOf<Triple<String?, String?, Long?>>()
    while (parser.eventType != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG) {
            flag = parser.getAttributeValue(CAMERA, "MotionPhoto") ?: flag
            legacyFlag = parser.getAttributeValue(CAMERA, "MicroVideo") ?: legacyFlag
            legacyOffset = parser.getAttributeValue(CAMERA, "MicroVideoOffset")?.toLongOrNull() ?: legacyOffset
            if (parser.namespace == CONTAINER && parser.name == "Directory") directoryDepth = parser.depth
            if (directoryDepth >= 0 && parser.namespace == CONTAINER && parser.name == "Item") {
                entries += Triple(parser.getAttributeValue(ITEM, "Semantic"), parser.getAttributeValue(ITEM, "Mime"),
                    parser.getAttributeValue(ITEM, "Length")?.toLongOrNull())
            }
        } else if (parser.eventType == XmlPullParser.END_TAG && parser.depth == directoryDepth) directoryDepth = -1
        parser.next()
    }
    // Never treat a file explicitly marked as a still as motion, even if it carries legacy tags.
    if (flag != null) {
        if (flag != "1" || entries.size != 2 || entries.first().first != "Primary") return null
        return entries.last().takeIf { it.first == "MotionPhoto" && it.second == "video/mp4" }?.third
    }
    return legacyOffset.takeIf { legacyFlag == "1" }
}

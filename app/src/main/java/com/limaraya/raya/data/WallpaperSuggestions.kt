package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val WALLPAPER_SCAN_LIMIT = 48
internal const val WALLPAPER_RESULT_LIMIT = 24
internal const val WALLPAPER_PREVIEW_EDGE = 800
internal const val WALLPAPER_EXPORT_EDGE = 2560

internal enum class WallpaperTarget { Lock, Home, Both }

/** Only stable, ordinary stills from the supplied visible scope are suggested. */
internal fun wallpaperSourceEligible(id: Long, key: String, added: Long, mime: String, trashed: Boolean,
                                     video: Boolean, animated: Boolean, raw: Boolean, external: Boolean,
                                     screenshot: Boolean): Boolean =
    id >= 0 && added > 0 && key.startsWith("content://media/") && mime.startsWith("image/", true) &&
        !trashed && !video && !animated && !raw && !external && !screenshot

internal fun MediaItem.isWallpaperSuggestionEligible(): Boolean =
    wallpaperSourceEligible(id, key, dateAddedSec, mimeType, trashed, isVideo, isAnimated,
        rawFormat != null, needsExternalDecoder, isScreenshot)

/** Portrait preview from actual window proportions; tablets retain their wider shape. */
internal fun wallpaperAspect(width: Int, height: Int): Float =
    if (width > 0 && height > 0) (minOf(width, height).toFloat() / maxOf(width, height)).coerceIn(0.38f, 1f)
    else 9f / 20f

internal data class WallpaperCrop(val x: Int, val y: Int, val width: Int, val height: Int)

/** A single alignment shifts along the cropped axis; no stretch and no pixels outside the source. */
internal fun wallpaperCrop(width: Int, height: Int, ratio: Float, alignment: Float = .5f): WallpaperCrop? {
    if (width <= 0 || height <= 0 || !ratio.isFinite() || ratio !in .38f..1f || !alignment.isFinite()) return null
    val a = alignment.coerceIn(0f, 1f)
    val source = width.toDouble() / height
    return if (source > ratio) {
        val cropWidth = (height * ratio).roundToInt().coerceIn(1, width)
        WallpaperCrop(((width - cropWidth) * a).roundToInt().coerceIn(0, width - cropWidth), 0, cropWidth, height)
    } else {
        val cropHeight = (width / ratio).roundToInt().coerceIn(1, height)
        WallpaperCrop(0, ((height - cropHeight) * a).roundToInt().coerceIn(0, height - cropHeight), width, cropHeight)
    }
}

internal fun wallpaperFitScore(width: Int, height: Int, ratio: Float, favorite: Boolean): Float {
    val crop = wallpaperCrop(width, height, ratio) ?: return -1f
    val retained = crop.width.toDouble() * crop.height / (width.toDouble() * height)
    val longResolution = (maxOf(crop.width, crop.height) / 1600f).coerceIn(0f, 1f)
    if (minOf(crop.width, crop.height) < 360) return -1f
    return (retained * .58 + longResolution * .32 + if (favorite) .1 else 0.0).toFloat()
}

/** Downsample budget is evaluated before decode; never upscale low-resolution originals. */
internal fun wallpaperDecodeSize(width: Int, height: Int, ratio: Float, edge: Int): Pair<Int, Int>? {
    val crop = wallpaperCrop(width, height, ratio) ?: return null
    if (edge <= 0) return null
    val decodeEdge = if (edge <= WALLPAPER_PREVIEW_EDGE) minOf(4096.0, edge * 2.0) else 4096.0
    val scale = minOf(1.0, edge.toDouble() / maxOf(crop.width, crop.height),
        decodeEdge / maxOf(width, height), sqrt(6_000_000.0 / (width.toDouble() * height)))
    return (width * scale).toInt().coerceAtLeast(1) to (height * scale).toInt().coerceAtLeast(1)
}

internal data class WallpaperZone(val texture: Float, val luminance: Float)

/** A low-frequency texture measurement, not a person/subject detector or a contrast guarantee. */
internal fun wallpaperZone(pixels: IntArray, width: Int, height: Int, crop: WallpaperCrop,
                           target: WallpaperTarget): WallpaperZone? {
    if (width <= 0 || height <= 0 || width.toLong() * height != pixels.size.toLong() ||
        crop.x < 0 || crop.y < 0 || crop.width <= 0 || crop.height <= 0 ||
        crop.x.toLong() + crop.width > width || crop.y.toLong() + crop.height > height) return null
    if (target == WallpaperTarget.Both) {
        val lock = wallpaperZone(pixels, width, height, crop, WallpaperTarget.Lock) ?: return null
        val home = wallpaperZone(pixels, width, height, crop, WallpaperTarget.Home) ?: return null
        return WallpaperZone(maxOf(lock.texture, home.texture), (lock.luminance + home.luminance) / 2f)
    }
    val from = if (target == WallpaperTarget.Lock) .08f else .12f
    val to = if (target == WallpaperTarget.Lock) .36f else .86f
    val x0 = (crop.x + crop.width * .12f).toInt().coerceIn(crop.x, crop.x + crop.width - 1)
    val x1 = (crop.x + crop.width * .88f).toInt().coerceIn(x0 + 1, crop.x + crop.width)
    val y0 = (crop.y + crop.height * from).toInt().coerceIn(crop.y, crop.y + crop.height - 1)
    val y1 = (crop.y + crop.height * to).toInt().coerceIn(y0 + 1, crop.y + crop.height)
    fun luminance(color: Int): Float =
        ((color shr 16 and 255) * .2126f + (color shr 8 and 255) * .7152f + (color and 255) * .0722f) / 255f
    var lum = 0f
    var grad = 0f
    var count = 0
    val step = maxOf(1, minOf(crop.width, crop.height) / 48)
    for (y in y0 until y1 step step) for (x in x0 until x1 step step) {
        val here = luminance(pixels[y * width + x])
        lum += here
        val adjacent = luminance(pixels[y * width + minOf(x + step, width - 1)])
        val below = luminance(pixels[minOf(y + step, height - 1) * width + x])
        grad += (abs(here - adjacent) + abs(here - below)) / 2f
        count++
    }
    return if (count == 0) null else WallpaperZone(grad / count, lum / count)
}

internal data class WallpaperZoneChoice(val alignment: Float, val zone: WallpaperZone)
internal fun bestWallpaperZone(pixels: IntArray, width: Int, height: Int, ratio: Float,
                                target: WallpaperTarget): WallpaperZoneChoice? =
    listOf(.5f, .25f, .75f).mapNotNull { offset ->
        val crop = wallpaperCrop(width, height, ratio, offset) ?: return@mapNotNull null
        wallpaperZone(pixels, width, height, crop, target)?.let { WallpaperZoneChoice(offset, it) }
    }.minByOrNull { it.zone.texture + abs(it.alignment - .5f) * .025f }

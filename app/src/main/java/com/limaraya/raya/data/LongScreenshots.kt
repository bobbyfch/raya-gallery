package com.limaraya.raya.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private val longShotWorker = Dispatchers.IO.limitedParallelism(1)
internal class LongShotInputError(val index:Int):IOException()
internal class LongShotCancelled:IOException()
internal data class LongShotAnalysis(val sizes:List<LongShotSize>,val matches:List<LongShotMatch>)
internal data class LongShotPreview(val bitmap:Bitmap,val layout:LongShotLayout)
internal data class LongShotSaved(val uri:Uri,val width:Int,val height:Int)

internal object LongScreenshots {
    suspend fun analyze(context:Context,photos:List<Uri>,trim:LongShotTrim):LongShotAnalysis=withContext(longShotWorker) {
        require(photos.size in 2..LONG_SHOT_LIMIT && photos.distinct().size==photos.size)
        val sizes=ArrayList<LongShotSize>(); val matches=ArrayList<LongShotMatch>(); var previous:LongShotFrame?=null
        for((index,uri) in photos.withIndex()) {
            coroutineContext.ensureActive()
            var original:LongShotSize?=null
            val bitmap=decode(context,uri,index) { size ->
                original=size
                // Frame analisis dibatasi tinggi 2000: tangkapan sangat
                // panjang menyusut lebarnya, bukan meledakkan memori.
                val w = minOf(96, (2000L * size.width / size.height).toInt()).coerceAtLeast(8)
                w to (size.height.toLong()*w/size.width).toInt().coerceIn(2, 2000)
            }
            val frame=try {
                val pixels=IntArray(bitmap.width*bitmap.height)
                bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                LongShotFrame(bitmap.width,bitmap.height,pixels).crop(trim)
            }finally{bitmap.recycle()}
            sizes+=checkNotNull(original)
            val job = coroutineContext
            previous?.let { matches += findLongShotOverlap(it, frame) { job.ensureActive() } }
            previous=frame
        }
        LongShotAnalysis(sizes,matches)
    }

    suspend fun preview(context:Context,photos:List<Uri>,sizes:List<LongShotSize>,trim:LongShotTrim,overlaps:List<Int>):LongShotPreview=withContext(longShotWorker) {
        val layout=planLongShot(sizes,trim,overlaps,true)
        LongShotPreview(render(context,photos,sizes,layout),layout)
    }

    suspend fun save(context:Context,photos:List<Uri>,sizes:List<LongShotSize>,trim:LongShotTrim,overlaps:List<Int>,stopped:()->Boolean,authorizePublish:suspend ()->Boolean={true},onProgress:suspend (Int)->Unit):LongShotSaved=withContext(longShotWorker) {
        val layout=planLongShot(sizes,trim,overlaps)
        val bitmap=render(context,photos,sizes,layout,stopped,onProgress)
        val resolver=context.contentResolver
        var output:Uri?=null; var published=false
        try {
            checkRunning(stopped)
            val values=ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME,"Raya-LongShot-"+UUID.randomUUID().toString().take(12)+".png")
                put(MediaStore.MediaColumns.MIME_TYPE,"image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Raya")
                put(MediaStore.MediaColumns.IS_PENDING,1)
            }
            val destination=resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),values)
                ?:throw IOException("No destination")
            output=destination
            resolver.openOutputStream(destination,"w")?.use {
                if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,it))throw IOException("PNG encoding failed")
            }?:throw IOException("No output stream")
            checkRunning(stopped)
            if(!authorizePublish())throw LongShotCancelled()
            checkRunning(stopped)
            if(resolver.update(destination,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)!=1)
                throw IOException("Publication failed")
            published=true
            LongShotSaved(destination,layout.width,layout.height)
        }finally {
            bitmap.recycle()
            if(!published)output?.let{runCatching{resolver.delete(it,null,null)}}
        }
    }

    private suspend fun checkRunning(stopped:()->Boolean) {
        coroutineContext.ensureActive()
        if(stopped())throw LongShotCancelled()
    }

    private suspend fun render(context:Context,photos:List<Uri>,sizes:List<LongShotSize>,layout:LongShotLayout,stopped:()->Boolean={false},onProgress:suspend (Int)->Unit={}):Bitmap {
        require(photos.size==sizes.size && photos.size==layout.segments.size)
        checkRunning(stopped)
        val bitmap=Bitmap.createBitmap(layout.width,layout.height,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for((i,segment) in layout.segments.withIndex()) {
                checkRunning(stopped)
                val source=decode(context,photos[i],i){actual->
                    if(actual!=sizes[i])throw LongShotInputError(i)
                    layout.width to segment.fullHeight
                }
                try {
                    checkRunning(stopped)
                    canvas.drawBitmap(source,Rect(0,segment.sourceY,layout.width,segment.sourceY+segment.height),
                        Rect(0,segment.destY,layout.width,segment.destY+segment.height),paint)
                }finally{source.recycle()}
                onProgress(i+1)
            }
            checkRunning(stopped)
            return bitmap
        }catch(failure:Throwable){
            bitmap.recycle()
            throw failure
        }
    }

    private fun decode(context:Context,uri:Uri,index:Int,dimensions:(LongShotSize)->Pair<Int,Int>):Bitmap {
        if(uri.scheme!="content")throw LongShotInputError(index)
        val resolver=context.contentResolver
        return try {
            val mime=resolver.getType(uri)
            if(mime!=null && !mime.startsWith("image/"))throw LongShotInputError(index)
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri)){decoder,info,_->
                if(info.isAnimated)throw LongShotInputError(index)
                val size=LongShotSize(info.size.width,info.size.height)
                val(width,height)=dimensions(size)
                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                decoder.setTargetSize(width,height)
            }
        }catch(error:LongShotInputError){throw error}
        catch(_:SecurityException){throw LongShotInputError(index)}
        catch(_:IOException){throw LongShotInputError(index)}
        catch(_:IllegalArgumentException){throw LongShotInputError(index)}
        catch(_:IllegalStateException){throw LongShotInputError(index)}
    }
}

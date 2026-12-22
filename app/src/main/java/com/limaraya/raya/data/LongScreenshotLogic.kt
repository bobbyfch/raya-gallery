package com.limaraya.raya.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val LONG_SHOT_LIMIT = 12
internal data class LongShotSize(val width:Int,val height:Int) {
    init { require(width >= 32 && height >= 32 && height.toLong() <= width.toLong()*20) }
}
internal data class LongShotTrim(val top:Int=0,val bottom:Int=0) {
    init { require(top in 0..250 && bottom in 0..250) }
}
internal data class LongShotMatch(val permille:Int,val confident:Boolean)
internal data class LongShotFrame(val width:Int,val height:Int,val pixels:IntArray) {
    init { require(width in 8..128 && height in 2..2560 && pixels.size == width*height) }
    operator fun get(x:Int,y:Int)=pixels[y*width+x]
    fun crop(trim:LongShotTrim):LongShotFrame {
        val top=height*trim.top/1000
        val bottom=height-height*trim.bottom/1000
        return LongShotFrame(width,bottom-top,pixels.copyOfRange(top*width,bottom*width))
    }
}
private fun colorGap(a:Int,b:Int)=(abs((a shr 16 and 255)-(b shr 16 and 255))+abs((a shr 8 and 255)-(b shr 8 and 255))+abs((a and 255)-(b and 255)))/3
private fun brightness(v:Int)=((v shr 16 and 255)*54+(v shr 8 and 255)*183+(v and 255)*19) shr 8

/** Conservative bounded thumbnail matching. Flat or ambiguous candidates are never auto accepted. */
internal fun findLongShotOverlap(
    a: LongShotFrame,
    b: LongShotFrame,
    checkCancelled: () -> Unit = {},
): LongShotMatch {
    require(a.width==b.width)
    val maxOverlap=min(a.height,b.height)*9/10
    val minOverlap=max(8,min(a.height,b.height)/12)
    if(maxOverlap<minOverlap) return LongShotMatch(0,false)
    data class Candidate(val rows:Int,val error:Double)
    val candidates=ArrayList<Candidate>()
    for(overlap in minOverlap..maxOverlap) {
        // Reordering or adjusting trim cancels obsolete overlap work instead of
        // keeping the single analysis worker busy with a stale request.
        checkCancelled()
        val start=a.height-overlap
        var weightSum=0; var errorSum=0L; var textured=0; var samples=0
        for(y in 1 until overlap step max(1,overlap/44)) for(x in 2 until a.width-2 step max(1,a.width/30)) {
            val p=a[x,start+y]; val q=b[x,y]
            val ea=abs(brightness(p)-brightness(a[x-1,start+y]))+abs(brightness(p)-brightness(a[x,start+y-1]))
            val eb=abs(brightness(q)-brightness(b[x-1,y]))+abs(brightness(q)-brightness(b[x,y-1]))
            val weight=if(max(ea,eb)>=14) 4 else 1
            if(weight==4) textured++
            samples++; weightSum+=weight; errorSum+=colorGap(p,q).toLong()*weight
        }
        if(samples>0 && textured>=max(12,samples/20)) candidates+=Candidate(overlap,errorSum.toDouble()/weightSum)
    }
    val best=candidates.minByOrNull { it.error } ?:return LongShotMatch(0,false)
    val second=candidates.filter { abs(it.rows-best.rows)>2 }.minByOrNull { it.error }
    if(best.error>16 || second==null || second.error-best.error<3.5) return LongShotMatch(0,false)
    return LongShotMatch((best.rows*1000+b.height/2)/b.height,true)
}

internal const val LONG_SHOT_MAX_HEIGHT=16384
internal const val LONG_SHOT_MAX_PIXELS=16_000_000L
internal data class LongShotSegment(val fullHeight:Int,val sourceY:Int,val height:Int,val destY:Int)
internal data class LongShotLayout(val width:Int,val height:Int,val segments:List<LongShotSegment>)

internal fun planLongShot(sizes:List<LongShotSize>,trim:LongShotTrim,overlaps:List<Int>,preview:Boolean=false):LongShotLayout {
    require(sizes.size in 2..LONG_SHOT_LIMIT && overlaps.size==sizes.size-1 && overlaps.all { it in 0..900 })
    val maxH=if(preview)4096 else LONG_SHOT_MAX_HEIGHT
    val maxP=if(preview)2_000_000L else LONG_SHOT_MAX_PIXELS
    val maxW=min(sizes.minOf { it.width },if(preview)480 else 1440)
    fun at(w:Int):LongShotLayout? {
        val segments=ArrayList<LongShotSegment>()
        var prev=0; var dest=0
        for((i,s) in sizes.withIndex()) {
            val full=(s.height.toLong()*w/s.width).coerceAtLeast(1).toInt()
            if(full>LONG_SHOT_MAX_HEIGHT || full.toLong()*w>8_000_000) return null
            val top=full*trim.top/1000; val bottom=full-full*trim.bottom/1000; val cropped=bottom-top
            val skip=if(i==0)0 else (cropped*overlaps[i-1]/1000).coerceAtMost(min(cropped-1,(prev-1).coerceAtLeast(0)))
            val h=cropped-skip
            segments+=LongShotSegment(full,top+skip,h,dest)
            dest+=h; prev=cropped
            if(dest>maxH || dest.toLong()*w>maxP)return null
        }
        return LongShotLayout(w,dest,segments)
    }
    var lo=1;var hi=maxW; var best=at(1)?:error("Unsupported dimensions")
    while(lo<=hi) {
        val mid=(lo+hi)/2; val layout=at(mid)
        if(layout==null) hi=mid-1 else {best=layout;lo=mid+1}
    }
    require(best.width>=32){"Output would be too small"}
    return best
}

package com.limaraya.raya.feature.tools

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.limaraya.raya.R
import com.limaraya.raya.data.*
import com.limaraya.raya.ui.components.RayaIcon
import com.limaraya.raya.ui.components.RayaChoiceChip
import com.limaraya.raya.ui.components.RayaPrimaryButton
import com.limaraya.raya.ui.components.RayaSecondaryButton
import com.limaraya.raya.ui.components.RayaPhotoPicker
import com.limaraya.raya.ui.components.LocalMediaScopeReview
import com.limaraya.raya.ui.theme.Bloom
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ShotInputs(val photos:List<Uri>,val trim:LongShotTrim,val revisions:List<Pair<Long,Long>>)
private data class AnalyzedShot(val inputs:ShotInputs,val analysis:LongShotAnalysis)
private data class ShotPreviewState(val analyzed:AnalyzedShot,val overlaps:List<Int>,val output:LongShotPreview)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LongScreenshotDialog(items: List<MediaItem>, onDismiss:()->Unit,onSaved:()->Unit={}) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val colors=MaterialTheme.colorScheme
    val available = remember(items) { items.filterNot { it.isVideo || it.trashed || it.isGif || it.needsExternalDecoder }
        .filter { it.uri.scheme == "content" }.associateBy { it.photoPickerIdentity() } }
    val pickablePhotos = remember(available) { available.values.toList() }
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val rows = remember(selectedIds, available) {
        pickerSelection(selectedIds, available.keys, LONG_SHOT_LIMIT).mapNotNull(available::get)
    }
    val photos = remember(rows) { rows.map { it.uri } }
    val scopeReview = LocalMediaScopeReview.current
    val latestRows by rememberUpdatedState(rows)
    val latestReview by rememberUpdatedState(scopeReview)
    var showingPicker by rememberSaveable { mutableStateOf(true) }
    var selectedShot by rememberSaveable { mutableIntStateOf(0) }
    var activeSeam by rememberSaveable { mutableIntStateOf(0) }
    var trimTop by rememberSaveable { mutableIntStateOf(0) }
    var trimBottom by rememberSaveable { mutableIntStateOf(0) }
    var manual by rememberSaveable(photos,trimTop,trimBottom){mutableStateOf(arrayListOf<Int>())}
    var analyzed by remember { mutableStateOf<AnalyzedShot?>(null) }
    var previewState by remember { mutableStateOf<ShotPreviewState?>(null) }
    var analysisError by remember { mutableStateOf<String?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf<LongShotSaved?>(null) }
    var running by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var showWhole by rememberSaveable { mutableStateOf(false) }
    val stop=remember{AtomicBoolean(false)}
    val inputs=ShotInputs(photos.toList(),LongShotTrim(trimTop,trimBottom),
        selectedIds.mapNotNull(available::get).map { it.generationModified to it.dateModifiedSec })
    val current=analyzed?.takeIf{it.inputs==inputs}
    val matches=current?.analysis?.matches.orEmpty()
    val overlaps=matches.mapIndexed{i,m->manual.getOrNull(i)?.takeIf{it>=0}?:m.permille}
    val ready=previewState?.takeIf{it.analyzed==current && it.overlaps==overlaps}?.output
    val outputLayout=remember(current,overlaps) {
        current?.let{runCatching{planLongShot(it.analysis.sizes,inputs.trim,overlaps)}.getOrNull()}
    }
    fun choose(){ showingPicker=true }
    LaunchedEffect(available, selectedIds) {
        val valid=pickerSelection(selectedIds, available.keys, LONG_SHOT_LIMIT)
        if(valid!=selectedIds){
            stop.set(true)
            selectedIds=ArrayList(valid)
            manual=arrayListOf();selectedShot=0;activeSeam=0;saved=null
            message=t("Some screenshots are no longer available.","Beberapa screenshot tidak lagi tersedia.")
            if(!running && valid.size<2) showingPicker=true
        }
    }
    fun explain(e:LongShotInputError)=t("Screenshot "+(e.index+1)+" can't be read. Choose accessible still images.",
        "Tangkapan layar "+(e.index+1)+" tidak dapat dibuka. Pilih foto diam yang bisa diakses.")
    fun move(delta:Int) {
        val destination=selectedShot+delta
        if(destination !in photos.indices || selectedShot !in photos.indices)return
        selectedIds=ArrayList(pickerSelection(selectedIds,available.keys,LONG_SHOT_LIMIT)).apply{add(destination,removeAt(selectedShot))}
        selectedShot=destination;manual=arrayListOf()
        activeSeam=activeSeam.coerceIn(0,(photos.size-2).coerceAtLeast(0))
        saved=null;message=null
    }
    LaunchedEffect(inputs, scopeReview) {
        analyzed=null;analysisError=null
        if(scopeReview){stop.set(true);return@LaunchedEffect}
        if(inputs.photos.size in 2..LONG_SHOT_LIMIT)try{
            delay(100)
            analyzed=AnalyzedShot(inputs,LongScreenshots.analyze(context.applicationContext,inputs.photos,inputs.trim))
        }catch(e:CancellationException){throw e}
        catch(e:LongShotInputError){analysisError=explain(e)}
        catch(_:OutOfMemoryError){analysisError=t("Not enough memory. Try fewer screenshots.","Memori kurang. Coba lebih sedikit tangkapan layar.")}
        catch(_:Exception){analysisError=t("Couldn't analyze screenshots.","Tangkapan layar tidak dapat dianalisis.")}
    }
    LaunchedEffect(current,overlaps,scopeReview) {
        previewState=null;previewError=null
        if(scopeReview)return@LaunchedEffect
        val request=current?:return@LaunchedEffect
        try {
            delay(120)
            previewState=ShotPreviewState(request,overlaps,LongScreenshots.preview(context.applicationContext,request.inputs.photos,request.analysis.sizes,request.inputs.trim,overlaps))
        }catch(e:CancellationException){throw e}
        catch(e:LongShotInputError){previewError=explain(e)}
        catch(_:OutOfMemoryError){previewError=t("Not enough memory for preview.","Memori tidak cukup untuk pratinjau.")}
        catch(_:Exception){previewError=t("Image too large or preview failed. Try fewer screenshots.","Gambar terlalu besar atau pratinjau gagal. Coba lebih sedikit tangkapan layar.")}
    }
    // Release obsolete bitmap references when preview changes or sheet closes.
    val previewBitmap=previewState?.output?.bitmap
    DisposableEffect(previewBitmap){onDispose{previewBitmap?.recycle()}}
    if(scopeReview)return
    if(showingPicker && !running){
        RayaPhotoPicker(
            photos=pickablePhotos, existing=selectedIds, title=t("Choose screenshots","Pilih screenshot"),
            minimum=2,maximum=LONG_SHOT_LIMIT,preferScreenshots=true,
            onDismiss={showingPicker=false;if(photos.size<2)onDismiss()},
            onApply={ chosen->
                selectedIds=ArrayList(chosen.map{it.photoPickerIdentity()})
                manual=arrayListOf();selectedShot=0;activeSeam=0;saved=null;message=null;showingPicker=false
            }
        )
        return
    }
    val receipt=saved
    val busy=running
    val enabled=!busy && receipt==null
    val busyNow by rememberUpdatedState(busy)
    val sheet=rememberModalBottomSheetState(skipPartiallyExpanded=true,
        confirmValueChange={it!=SheetValue.Hidden || !busyNow})
    ModalBottomSheet(onDismissRequest={if(!busy)onDismiss()},sheetState=sheet,
        containerColor=colors.surface,sheetGesturesEnabled=!busy,
        dragHandle=null, // dedicated accessible close control, no extra bar consuming short-window height
        properties=ModalBottomSheetProperties(shouldDismissOnBackPress=!busy), shape = RoundedCornerShape(topStart = Bloom.sheetRadius, topEnd = Bloom.sheetRadius)) {
        Column(Modifier.fillMaxHeight().widthIn(max=740.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
            .padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(t("Long screenshot","Screenshot panjang"),Modifier.weight(1f).semantics{heading()},
                    style=MaterialTheme.typography.titleLarge)
                IconButton(enabled=!busy,onClick=onDismiss){
                    RayaIcon(R.drawable.ic_raya_x_regular,t("Close","Tutup"))
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).clipToBounds().verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(photos.size<2) {
                    Text(t("Join overlapping screenshots into one image. Reorder and adjust each seam.",
                        "Sambungkan tangkapan layar. Atur urutan dan sesuaikan sambungan."),
                        style=MaterialTheme.typography.bodyMedium,color=colors.onSurfaceVariant)
                } else {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Text(t("Order · "+photos.size+" screenshots","Urutan · "+photos.size+" screenshot"),
                            Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                        if(receipt==null)TextButton(enabled=enabled,onClick=::choose){Text(t("Change","Ganti"))}
                    }
                    // One compact order strip leaves the first trim controls visible on small phones.
                    // The move buttons act on the selected image; they stay outside the horizontal scroll.
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                            photos.forEachIndexed{i,uri->
                                val shape=RoundedCornerShape(10.dp)
                                val selected=selectedShot==i
                                val request=remember(context,uri){ImageRequest.Builder(context).data(uri).size(112).diskCachePolicy(CachePolicy.DISABLED).build()}
                                Box(Modifier.size(54.dp,72.dp).clip(shape)
                                    .selectable(selected=selected,enabled=enabled,role=Role.RadioButton){selectedShot=i}
                                    .border(if(selected)2.dp else 0.dp,if(selected)colors.primary else colors.outlineVariant,shape).padding(4.dp)) {
                                    AsyncImage(model=request,contentDescription=t("Screenshot "+(i+1),"Screenshot "+(i+1)),
                                        modifier=Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)),contentScale=ContentScale.Crop)
                                    Surface(Modifier.align(Alignment.BottomEnd).padding(2.dp), shape=RoundedCornerShape(8.dp),
                                        color=if(selected)colors.primary else colors.surfaceContainerHigh,
                                        contentColor=if(selected)colors.onPrimary else colors.onSurface) {
                                        Text((i+1).toString(),Modifier.padding(horizontal=6.dp,vertical=2.dp),
                                            style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if(receipt==null) {
                            IconButton(enabled=enabled && selectedShot>0,onClick={move(-1)}) {
                                RayaIcon(R.drawable.ic_raya_arrow_left_regular,t("Move earlier","Majukan"))
                            }
                            IconButton(enabled=enabled && selectedShot<photos.lastIndex,onClick={move(1)}) {
                                RayaIcon(R.drawable.ic_raya_arrow_left_regular,t("Move later","Mundurkan"),
                                    modifier=Modifier.size(24.dp).graphicsLayer{ rotationZ=180f })
                            }
                        }
                    }
                    if(receipt==null) {
                        Text(t("Trim repeated bars","Potong bilah berulang"),style=MaterialTheme.typography.titleSmall)
                        val trimTopControl: @Composable () -> Unit = {
                            LongShotSlider(t("Top","Atas"),trimTop,250,enabled,"top"){trimTop=it;manual=arrayListOf()}
                        }
                        val trimBottomControl: @Composable () -> Unit = {
                            LongShotSlider(t("Bottom","Bawah"),trimBottom,250,enabled,"bottom"){trimBottom=it;manual=arrayListOf()}
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth >= 264.dp && LocalDensity.current.fontScale <= 1.25f) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Column(Modifier.weight(1f)) { trimTopControl() }
                                    Column(Modifier.weight(1f)) { trimBottomControl() }
                                }
                            } else Column(Modifier.fillMaxWidth()) {
                                trimTopControl(); trimBottomControl()
                            }
                        }
                        Text(t("Seams","Sambungan"),style=MaterialTheme.typography.titleSmall)
                        analysisError?.let{Text(it,color=colors.error,style=MaterialTheme.typography.bodySmall)}
                        if(current==null && analysisError==null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(t("Finding overlap…","Mencari bagian bertumpuk…"),style=MaterialTheme.typography.bodySmall)
                        }
                        if(matches.isNotEmpty()) {
                            val index=activeSeam.coerceIn(0,matches.lastIndex)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                matches.indices.forEach{i->RayaChoiceChip(
                                    label=(i+1).toString()+"–"+(i+2),selected=i==index,enabled=enabled,
                                    onClick={activeSeam=i;showWhole=false})}
                            }
                            val isManual=manual.getOrNull(index)?.let{it>=0}==true
                            val confident=matches[index].confident
                            Text(when {
                                isManual->t("Manual adjustment","Disesuaikan manual")
                                confident->t("Overlap found · check preview","Tumpukan ditemukan · periksa pratinjau")
                                else->t("No reliable match · keeps all pixels","Tidak ada kecocokan meyakinkan · semua piksel dipertahankan")
                            },color=if(isManual||confident)colors.onSurfaceVariant else colors.error,style=MaterialTheme.typography.bodySmall)
                            fun set(value:Int){manual=ArrayList(List(matches.size){i->if(i==index)value else manual.getOrNull(i)?:-1})}
                            LongShotSlider(t("Remove overlap from next shot","Potong tumpukan gambar berikutnya"),overlaps[index],900,enabled,index,::set)
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                TextButton(enabled=enabled && overlaps[index]>0,onClick={set((overlaps[index]-1).coerceAtLeast(0))}){Text("− 0.1%")}
                                TextButton(enabled=enabled && overlaps[index]<900,onClick={set((overlaps[index]+1).coerceAtMost(900))}){Text("+ 0.1%")}
                                TextButton(enabled=enabled && isManual,onClick={set(-1)}){Text(t("Auto","Otomatis"))}
                            }
                        }
                    }
                    previewError?.let{Text(it,color=colors.error,style=MaterialTheme.typography.bodySmall)}
                    if(ready!=null && outputLayout!=null) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                            Text(t("Preview","Pratinjau"),style=MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                                RayaChoiceChip(label=t("Seam","Sambungan"),selected=!showWhole,onClick={showWhole=false})
                                RayaChoiceChip(label=t("Whole","Utuh"),selected=showWhole,onClick={showWhole=true})
                            }
                        }
                        val whole=ready.bitmap
                        val shown=remember(ready,activeSeam,showWhole) {
                            if(showWhole)whole else {
                                val seam=ready.layout.segments.getOrNull(activeSeam+1)?.destY?:whole.height/2
                                val start=(seam-whole.width/2).coerceAtLeast(0)
                                val end=(seam+whole.width/2).coerceAtMost(whole.height)
                                Bitmap.createBitmap(whole,0,start,whole.width,(end-start).coerceAtLeast(1))
                            }
                        }
                        DisposableEffect(shown,whole){onDispose{if(shown!==whole)shown.recycle()}}
                        key(showWhole,activeSeam){
                            Box(Modifier.fillMaxWidth().heightIn(max=300.dp).clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceContainerHigh).verticalScroll(rememberScrollState())){
                                Image(shown.asImageBitmap(),t("Stitch preview","Pratinjau sambungan"),
                                    modifier=Modifier.fillMaxWidth().aspectRatio(shown.width.toFloat()/shown.height),contentScale=ContentScale.Fit)
                            }
                        }
                        val dimensions=outputLayout.width.toString()+" × "+outputLayout.height
                        Text(t("PNG · $dimensions px · Originals unchanged","PNG · $dimensions px · Foto asli tidak diubah"),
                            style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        if(outputLayout.width<(current?.analysis?.sizes?.minOfOrNull{it.width}?:outputLayout.width))
                            Text(t("Sized down to fit safe export limits.","Ukuran diperkecil agar ekspor tetap aman."),style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }else if(current!=null && previewError==null && receipt==null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(t("Refreshing preview…","Memperbarui pratinjau…"),style=MaterialTheme.typography.bodySmall)
                    }
                }
                if(receipt!=null)Text(t("Saved to Pictures/Raya.","Tersimpan di Pictures/Raya."),style=MaterialTheme.typography.bodyMedium,color=colors.primary)
                message?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)}
                if(busy) {
                    LinearProgressIndicator(progress={(progress.toFloat()/photos.size.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
                    Text(if(stopping)t("Stopping…","Menghentikan…") else t("Saving "+progress+"/"+photos.size+"…","Menyimpan "+progress+"/"+photos.size+"…"),style=MaterialTheme.typography.bodySmall)
                }
            }
            when {
                receipt!=null->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    RayaSecondaryButton(label=t("Open","Buka"),onClick={openSavedMedia(context,receipt.uri,"image/png")},modifier=Modifier.weight(1f))
                    RayaPrimaryButton(label=t("Share","Bagikan"),modifier=Modifier.weight(1f),onClick={
                        runCatching{context.startActivity(com.limaraya.raya.ui.components.chooserWithGrant(context,Intent(Intent.ACTION_SEND).apply{
                            type="image/png";putExtra(Intent.EXTRA_STREAM,receipt.uri)
                            clipData=ClipData.newRawUri("Long screenshot",receipt.uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        },t("Share","Bagikan"),listOf(receipt.uri)))}.onFailure{message=t("Couldn't share image.","Gambar tidak dapat dibagikan.")}
                    })
                }
                busy->RayaSecondaryButton(label=t("Cancel export","Batalkan ekspor"),onClick={stop.set(true);stopping=true},enabled=!stopping,modifier=Modifier.fillMaxWidth())
                photos.size<2->RayaPrimaryButton(label=t("Choose screenshots","Pilih screenshot"),onClick=::choose,modifier=Modifier.fillMaxWidth())
                else->RayaPrimaryButton(label=t("Save long screenshot","Simpan screenshot panjang"),enabled=ready!=null && photos.size>=2 && outputLayout!=null && current!=null,modifier=Modifier.fillMaxWidth(),onClick=save@{
                    val request=current?:return@save
                    val seamValues=overlaps.toList()
                    stop.set(false);stopping=false;running=true;progress=0;message=null
                    scope.launch {
                        try {
                            saved=LongScreenshots.save(context.applicationContext,request.inputs.photos,request.analysis.sizes,request.inputs.trim,seamValues,stop::get,authorizePublish={
                                !latestReview && rows.map { it.photoPickerIdentity() } == latestRows.map { it.photoPickerIdentity() } &&
                                    pickerSourcesCurrent(context,rows)
                            }){
                                count->withContext(Dispatchers.Main.immediate){progress=count}
                            }
                            onSaved()
                        }catch(e:CancellationException){throw e}
                        catch(_:LongShotCancelled){message=t("Export cancelled.","Ekspor dibatalkan.")}
                        catch(e:LongShotInputError){message=explain(e)}
                        catch(_:OutOfMemoryError){message=t("Not enough memory. Try fewer images.","Memori kurang. Coba dengan lebih sedikit gambar.")}
                        catch(_:Exception){message=t("Couldn't save. Check available storage.","Gagal menyimpan. Periksa ruang penyimpanan.")}
                        finally{running=false;stopping=false}
                    }
                })
            }
        }
    }
}

@Composable
private fun LongShotSlider(label:String,value:Int,maximum:Int,enabled:Boolean,identity:Any,onCommit:(Int)->Unit) {
    var draft by remember(value,identity){mutableStateOf(value.toFloat())}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
        val n=draft.roundToInt()
        Text((n/10).toString()+"."+(n%10)+"%",style=MaterialTheme.typography.labelMedium)
    }
    Slider(value=draft,onValueChange={draft=it},enabled=enabled,valueRange=0f..maximum.toFloat(),
        modifier=Modifier.semantics { contentDescription=label },
        onValueChangeFinished={onCommit(draft.roundToInt())})
}

package org.masterboard.nativeapp.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.File

@Composable
internal fun AiRequest(action:String,board:GpuBoardView?,page:String,close:()->Unit,open:(String,Uri?)->Unit) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val audio=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) open("Transcribe literalmente el audio adjunto. Distingue a los hablantes y marca los fragmentos inaudibles.",uri)
        else close()
    }
    if(action=="Transcribir" || action=="Abrir la IA") {
        LaunchedEffect(action) { if(action=="Transcribir") audio.launch(arrayOf("audio/*")) else open("",null) }
        return
    }
    val textAction=action=="Resumen" || action=="Traducción"
    var detail by remember { mutableStateOf(if(action=="Traducción") "Español" else "") }
    var source by remember { mutableStateOf(page.trim()) }
    var usePicture by remember { mutableStateOf(!textAction || source.isEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf(Rect(0f,0f,1f,1f)) }
    val image=remember { if(action=="Crear imagen") null else board?.captureVisibleBitmap() }
    AlertDialog(onDismissRequest=close,title={Text(action)},text={
        Column {
            if(textAction) {
                TextButton(onClick={usePicture=!usePicture}) {Text(if(usePicture) "Usar texto" else "Seleccionar zona del lienzo")}
                if(!usePicture) OutlinedTextField(source,{source=it},maxLines=6,label={Text("Texto de la página")})
            }
            if(usePicture && image!=null) {
                Text("Arrastra para recortar o usa la vista completa")
                Box(Modifier.fillMaxWidth().aspectRatio(image.width.toFloat()/image.height).heightIn(max=260.dp)) {
                    Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
                    Canvas(Modifier.fillMaxSize().pointerInput(image) {
                        var start=Offset.Zero
                        detectDragGestures(onDragStart={start=it}) { change,_ ->
                            val p=change.position
                            crop=Rect(minOf(start.x,p.x)/size.width,minOf(start.y,p.y)/size.height,
                                maxOf(start.x,p.x)/size.width,maxOf(start.y,p.y)/size.height).intersect(Rect(0f,0f,1f,1f))
                        }
                    }) { drawRect(Color.Cyan,Offset(crop.left*size.width,crop.top*size.height),
                        Size(crop.width*size.width,crop.height*size.height),style=Stroke(4f)) }
                }
            }
            if(action!="Quitar fondo") OutlinedTextField(detail,{detail=it},label={Text(when(action){
                "Traducción" -> "Idioma de destino"
                "Crear imagen" -> "Describe la imagen"
                "Borrado generativo" -> "Qué borrar"
                else -> "Indicaciones opcionales"
            })})
            if(failure) Text("No se pudo preparar la imagen")
        }
    },confirmButton={TextButton(enabled=!busy && (action=="Resumen" || action=="Quitar fondo" || detail.isNotBlank()),onClick={
        val prompt=when(action) {
            "Resumen" -> "Resume las ideas principales del contenido. $detail"
            "Traducción" -> "Detecta el idioma de origen y traduce a $detail conservando el formato."
            "Crear imagen" -> "Crea esta imagen: $detail"
            "Quitar fondo" -> "Elimina el fondo de la imagen adjunta y entrega un PNG con transparencia."
            else -> "Borra $detail de la imagen y reconstruye el fondo sin modificar el resto."
        }
        if(!usePicture || image==null) open(if(textAction) "$prompt\n$source" else prompt,null)
        else scope.launch {
            busy=true
            val uri=withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap=Bitmap.createBitmap(image,(image.width*crop.left).toInt(),(image.height*crop.top).toInt(),
                        (image.width*crop.width).toInt(),(image.height*crop.height).toInt())
                    val dir=File(ctx.cacheDir,"ai").apply { mkdirs() }
                    val file=File.createTempFile("recorte_",".png",dir)
                    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                    FileProvider.getUriForFile(ctx,ctx.packageName+".files",file)
                }.getOrNull()
            }
            busy=false
            if(uri!=null) open(prompt,uri) else failure=true
        }
    }){Text("Preparar")}},dismissButton={TextButton(onClick=close){Text("Cancelar")}})
}

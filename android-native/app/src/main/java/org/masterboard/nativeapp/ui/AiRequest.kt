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

import org.masterboard.nativeapp.data.PdfLine
import org.masterboard.nativeapp.model.BoardPage
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.math.roundToInt

private val pageNumber = Regex("""(?i)^\s*(?:p[aá]g(?:ina)?\.?|page)?\s*\d+(?:\s*(?:de|/|of)\s*\d+)?\s*$""")

private fun selectedContent(lines: List<PdfLine>, page: BoardPage, area: android.graphics.RectF?): String {
    val parts = mutableListOf<String>()
    for (line in lines) {
        if (area != null && !android.graphics.RectF.intersects(area, line.bounds)) continue
        val text = if (area == null || area.contains(line.bounds) || line.glyphs.isEmpty()) line.text
        else line.glyphs.filter { area.contains(it.bounds.centerX(),it.bounds.centerY()) }
            .joinToString("") { it.text }
        if (text.isNotBlank()) parts.add(text)
    }
    for (item in page.texts) {
        if (area == null || android.graphics.RectF.intersects(area,textBounds(item))) parts.add(item.text)
    }
    val result = parts.joinToString(" ").trim()
    return if (area == null && page.pdfPageIndex != null && pageNumber.matches(result)) "" else result
}

@Composable
internal fun AiRequest(action: String, board: GpuBoardView?, lines: List<PdfLine>, page: BoardPage,
                       loaded: Boolean, close: () -> Unit, open: (String,Uri?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val audio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) open("Transcribe literalmente el audio adjunto. Distingue a los hablantes y marca los fragmentos inaudibles.",uri)
        else close()
    }
    if (action == "Transcribir" || action == "Abrir la IA") {
        LaunchedEffect(action) { if (action == "Transcribir") audio.launch(arrayOf("audio/*")) else open("",null) }
        return
    }
    val textAction = action == "Resumen" || action == "Traducción"
    val create = action == "Crear imagen"
    var detail by remember(action) { mutableStateOf(if (action=="Traducción") "Español" else "") }
    val full = Rect(0f,0f,1f,1f)
    var crop by remember { mutableStateOf(full) }
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf(false) }
    var image by remember(board,loaded,action) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(board,loaded,action) {
        if (!create && loaded && board != null) {
            // Wait for AndroidView to receive the new PDF bitmap before capturing it.
            withFrameNanos { }
            image = runCatching { board.captureVisibleBitmap() }.getOrNull()
        }
    }
    val snapshot = image
    val extracted = remember(lines, page, crop, snapshot) {
        val area = if (board == null || snapshot == null || crop == full) null else {
            val a = board.screenToPage(crop.left*snapshot.width,crop.top*snapshot.height)
            val b = board.screenToPage(crop.right*snapshot.width,crop.bottom*snapshot.height)
            android.graphics.RectF(a.x,a.y,b.x,b.y).apply { sort() }
        }
        if (textAction) selectedContent(lines,page,area) else ""
    }
    var source by remember(extracted,crop) { mutableStateOf(TextFieldValue(extracted)) }
    var picture by remember(extracted,crop) { mutableStateOf(!create && (!textAction || extracted.isEmpty())) }
    val range = source.selection
    val selected = if (range.collapsed) source.text else source.text.substring(range.min,range.max)
    val ready = !busy && (create || loaded) && (action=="Resumen" || action=="Quitar fondo" || detail.isNotBlank()) &&
        (if (picture) snapshot != null && crop.width>0f && crop.height>0f else create || selected.isNotBlank())
    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth=false),
        modifier = Modifier.padding(16.dp).widthIn(max=840.dp),
        onDismissRequest=close, title={ Text(action) },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                if (!loaded && !create) Text("Leyendo el documento…")
                if (snapshot != null) {
                    Text("Arrastra sobre la zona que quieres usar. Sin recorte se usa la vista completa.")
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment=Alignment.Center) {
                        val ratio = snapshot.width.toFloat()/snapshot.height
                        Box(Modifier.width(minOf(maxWidth,360.dp*ratio)).aspectRatio(ratio)) {
                            Image(snapshot.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
                            Canvas(Modifier.matchParentSize().pointerInput(snapshot) {
                                var start = Offset.Zero
                                detectDragGestures(onDragStart={ start=it }) { change,_ ->
                                    change.consume()
                                    val p = change.position
                                    crop = Rect(minOf(start.x,p.x)/size.width,minOf(start.y,p.y)/size.height,
                                        maxOf(start.x,p.x)/size.width,maxOf(start.y,p.y)/size.height)
                                        .intersect(full)
                                }
                            }) {
                                drawRect(Color.Cyan,Offset(crop.left*size.width,crop.top*size.height),
                                    Size(crop.width*size.width,crop.height*size.height),style=Stroke(4f))
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(onClick={ crop=full; source=TextFieldValue(selectedContent(lines,page,null)) }) { Text("Restablecer") }
                        if (textAction) TextButton(onClick={picture=!picture}) {
                            Text(if (picture) "Usar texto" else "Usar captura")
                        }
                    }
                }
                if (textAction && !picture) {
                    OutlinedTextField(value=source,onValueChange={source=it},modifier=Modifier.fillMaxWidth(),
                        maxLines=6,label={Text("Texto editable")})
                    Text(if (range.collapsed) "Selecciona un fragmento para usar solo esa parte." else "Se usarán ${selected.length} caracteres seleccionados.")
                } else if (picture && loaded) {
                    Text(if (snapshot == null) "No se pudo capturar el lienzo." else "Se preparará una captura de la zona indicada.")
                }
                if (action!="Quitar fondo") OutlinedTextField(detail,{detail=it},modifier=Modifier.fillMaxWidth(),label={Text(when(action) {
                    "Traducción" -> "Idioma de destino"
                    "Crear imagen" -> "Describe la imagen"
                    "Borrado generativo" -> "Qué borrar"
                    else -> "Indicaciones opcionales"
                })})
                if (failure) Text("No se pudo preparar la imagen")
            }
        }, confirmButton={ TextButton(enabled=ready,onClick={
            val prompt = when(action) {
                "Resumen" -> "Resume las ideas principales del contenido. $detail"
                "Traducción" -> "Detecta el idioma de origen y traduce a $detail conservando el formato."
                "Crear imagen" -> "Crea esta imagen: $detail"
                "Quitar fondo" -> "Elimina el fondo de la imagen adjunta y entrega un PNG con transparencia."
                else -> "Borra $detail de la imagen y reconstruye el fondo sin modificar el resto."
            }.trim()
            if (!picture) open(if (textAction) "$prompt\n\n${selected.trim()}" else prompt,null)
            else if (snapshot != null) {
                busy = true
                val area = crop
                scope.launch {
                    val uri = withContext(Dispatchers.IO) {
                        runCatching {
                            val x = (snapshot.width*area.left).toInt().coerceIn(0,snapshot.width-1)
                            val y = (snapshot.height*area.top).toInt().coerceIn(0,snapshot.height-1)
                            val right = (snapshot.width*area.right).roundToInt().coerceIn(x+1,snapshot.width)
                            val bottom = (snapshot.height*area.bottom).roundToInt().coerceIn(y+1,snapshot.height)
                            val bitmap = Bitmap.createBitmap(snapshot,x,y,right-x,bottom-y)
                            val dir = File(ctx.cacheDir,"ai").apply { mkdirs() }
                            val file = File.createTempFile("recorte_",".png",dir)
                            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                            FileProvider.getUriForFile(ctx,ctx.packageName+".files",file)
                        }.getOrNull()
                    }
                    busy=false
                    if (uri!=null) open(prompt,uri) else failure=true
                }
            }
        }) { Text("Preparar en la IA") } },
        dismissButton={TextButton(onClick=close){Text("Cancelar")}}
    )
}

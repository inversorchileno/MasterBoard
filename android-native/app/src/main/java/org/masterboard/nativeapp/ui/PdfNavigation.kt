package org.masterboard.nativeapp.ui

import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.masterboard.nativeapp.data.*
import org.masterboard.nativeapp.model.BoardDocument

@Composable
fun PageBrowser(doc:BoardDocument, renderer:PdfPageRenderer, go:(Int)->Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(doc.id,doc.currentPageIndex) { state.scrollToItem(doc.currentPageIndex) }
    LazyColumn(Modifier.width(130.dp).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xff263346)),state) {
        itemsIndexed(doc.pages) { i,page ->
            val picture by produceState<Bitmap?>(null,doc.id,page) {
                val pdf = page.pdfPageIndex?.let { index -> doc.pdfUri?.let { runCatching { renderer.renderPage(it,index,0f) }.getOrNull() } }
                value = withContext(Dispatchers.Default) {
                    val scale = minOf(240f/page.width,320f/page.height)
                    Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888).also { bmp ->
                        val c = android.graphics.Canvas(bmp)
                        c.drawColor(page.backgroundColor)
                        c.scale(scale,scale)
                        if(pdf!=null) c.drawBitmap(pdf,null,android.graphics.RectF(0f,0f,page.width,page.height),null)
                        else UbzRepository.drawPageBackground(c,page,scale)
                        UbzRepository.drawPageContent(c,page,true)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().clickable { go(i) }.padding(8.dp)) {
                Text("Página ${i+1}",color=if(i==doc.currentPageIndex) androidx.compose.ui.graphics.Color.Cyan else androidx.compose.ui.graphics.Color.White)
                picture?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxWidth().aspectRatio(page.width/page.height)) }
            }
        }
    }
}

@Composable
fun PdfLookup(doc:BoardDocument,pdf:PdfContent,outline:Boolean,bookmarks:List<PageLink>?,close:()->Unit,go:(Int)->Unit) {
    var query by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    var links by remember { mutableStateOf(listOf<PageLink>()) }
    var notice by remember { mutableStateOf("") }
    LaunchedEffect(term,doc.id) {
        if(!outline && term.isBlank()) return@LaunchedEffect
        notice = "Consultando PDF…"
        links = emptyList()
        try {
            links = if(outline) bookmarks ?: pdf.outline(doc) else pdf.search(doc,term)
            notice = when {
                links.isNotEmpty() -> ""
                outline -> "Índice no disponible en este PDF"
                else -> "Sin resultados en el texto del PDF ni en las anotaciones"
            }
        } catch(e:java.io.IOException) { notice="No se pudo leer el PDF" }
          catch(e:RuntimeException) { if(e is kotlinx.coroutines.CancellationException) throw e; notice="No se pudo leer el PDF" }
    }
    AlertDialog(onDismissRequest=close,title={ Text(if(outline) "Índice" else "Buscar") },text={
        Column {
            if(!outline) OutlinedTextField(query,{query=it},label={Text("Palabra o página")},singleLine=true,
                keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSearch={ term=query.trim() }))
            Text(notice)
            LazyColumn(Modifier.heightIn(max=360.dp)) {
                items(links) { item -> Text("${item.index+1}  ·  ${item.title}",Modifier.fillMaxWidth().clickable { go(item.index) }.padding(10.dp)) }
            }
        }
    },confirmButton={ if(!outline) TextButton(onClick={
        val page=query.trim().toIntOrNull()
        if(page!=null && page in 1..doc.pages.size) go(page-1) else term=query.trim()
    }) {Text("Buscar")} },dismissButton={TextButton(onClick=close){Text("Cerrar")}})
}

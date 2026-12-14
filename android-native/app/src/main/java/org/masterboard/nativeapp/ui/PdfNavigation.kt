package org.masterboard.nativeapp.ui

import android.graphics.Bitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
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
fun PdfOutline(doc: BoardDocument, pdf: PdfContent, bookmarks: List<PageLink>?, close: () -> Unit, go: (Int) -> Unit) {
    val links by produceState(bookmarks, doc.id, bookmarks) {
        value = bookmarks ?: runCatching { pdf.outline(doc) }.getOrDefault(emptyList())
    }
    AlertDialog(onDismissRequest = close, title = { Text("Índice") }, text = {
        when {
            links == null -> Text("Consultando PDF…")
            links.isNullOrEmpty() -> Text("Índice no disponible en este PDF")
            else -> LazyColumn(Modifier.heightIn(max=360.dp)) {
                items(links.orEmpty()) { item ->
                    Text("${item.index+1}  ·  ${item.title}", Modifier.fillMaxWidth().clickable { go(item.index) }.padding(10.dp))
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Cerrar") } })
}

@Composable
internal fun PdfSearchPanel(modifier: Modifier, doc: BoardDocument, pdf: PdfContent,
    close: () -> Unit, reveal: (SearchHit?) -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<SearchHit>()) }
    var current by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val currentPage by rememberUpdatedState(doc.currentPageIndex)
    fun select(index: Int) {
        if (results.isEmpty()) return
        current = (index + results.size) % results.size
        reveal(results[current])
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query, doc.pages) {
        results = emptyList()
        current = -1
        reveal(null)
        notice = ""
        if (query.isBlank()) return@LaunchedEffect
        delay(400)
        notice = "Buscando…"
        try {
            results = pdf.search(doc, query)
            notice = if (results.isEmpty()) "Sin resultados" else ""
            if (results.isNotEmpty()) select(results.indexOfFirst { it.index >= currentPage }.coerceAtLeast(0))
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (e: Exception) {
            notice = "No se pudo leer el PDF"
        }
    }
    LaunchedEffect(current) { if (current >= 0) list.scrollToItem(current) }
    Column(modifier.background(Color(0xff1d2026)).padding(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(query, { query = it }, Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) false else when (it.key) {
                    Key.Enter, Key.NumPadEnter -> { select(current + if (it.isShiftPressed) -1 else 1); true }
                    Key.Escape -> { close(); true }
                    else -> false
                }
            }, placeholder = { Text("Buscar en el PDF", fontSize = 13.sp) }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch={ select(current+1) }))
            IconButton(onClick = close) { Text("✕", color = Color.White) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (current >= 0) "${current+1} de ${results.size}" else notice, Modifier.weight(1f),
                color = Color.White, fontSize = 12.sp)
            IconButton(onClick = { select(current-1) }, enabled = current >= 0) { Text("▲", color=Color.White) }
            IconButton(onClick = { select(current+1) }, enabled = current >= 0) { Text("▼", color=Color.White) }
        }
        LazyColumn(Modifier.weight(1f), list) {
            itemsIndexed(results) { index, result ->
                Column(Modifier.fillMaxWidth().background(if (index == current) Color(0xff3d5a80) else Color.Transparent)
                    .clickable { select(index) }.padding(9.dp)) {
                    Text("Página ${result.index+1}", color=Color(0xffa5ccff), fontSize=12.sp)
                    Text(result.snippet, color=Color.White, fontSize=13.sp, maxLines=4, overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

package org.masterboard.nativeapp.ui

import android.annotation.SuppressLint
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

enum class WebPanelKind { AI, GIF }

private val AI_TABS = listOf(
    "ChatGPT" to "https://chatgpt.com/",
    "Claude" to "https://claude.ai/",
    "Gemini" to "https://gemini.google.com/",
    "Copilot" to "https://copilot.microsoft.com/",
    "DeepSeek" to "https://chat.deepseek.com/",
    "Grok" to "https://grok.com/",
    "Le Chat" to "https://chat.mistral.ai/",
    "Perplexity" to "https://www.perplexity.ai/"
)

private val GIF_TABS = listOf(
    "KLIPY GIFs" to "https://klipy.com/gifs"
)

/**
 * Native Android WebView side panel for AI assistants and KLIPY GIFs
 * with persistent CookieManager flushing so cookie consent is only asked once.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeWebSidePanel(
    kind: WebPanelKind,
    instruction:String,
    attachment:android.net.Uri?,
    paste:(String)->Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx=androidx.compose.ui.platform.LocalContext.current
    var webViewRef by remember(kind) { mutableStateOf<WebView?>(null) }
    val tabs = if (kind == WebPanelKind.AI) AI_TABS else GIF_TABS
    var activeIdx by remember(kind) { mutableIntStateOf(0) }
    val origin = tabs[activeIdx].second.trimEnd('/')
    val js = remember { ctx.assets.open("ai-compose.js").bufferedReader().use { it.readText() } }
    var retry by remember { mutableIntStateOf(0) }
    var status by remember(kind,activeIdx,instruction) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(webViewRef, kind, activeIdx, instruction, retry) {
        val view = webViewRef ?: return@LaunchedEffect
        if (kind != WebPanelKind.AI || instruction.isBlank()) return@LaunchedEffect
        status = "Buscando el cuadro de mensaje…"
        repeat(24) {
            when (view.fillAssistant(js,origin,instruction)) {
                "ready" -> {
                    status = "Instrucción en la IA. Revísala antes de enviar."
                    return@LaunchedEffect
                }
                "draft" -> {
                    status = "Hay un borrador. Vacía el cuadro y pulsa Insertar en IA."
                    return@LaunchedEffect
                }
            }
            delay(800)
        }
        status = "Abre un chat o inicia sesión y pulsa Insertar en IA. También puedes copiar la instrucción."
    }
    val clipboard=ctx.getSystemService(android.content.ClipboardManager::class.java)
    var callback by remember { mutableStateOf<android.webkit.ValueCallback<Array<android.net.Uri>>?>(null) }
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        callback?.onReceiveValue(uri?.let { arrayOf(it) })
        callback=null
    }
    val currentFile=androidx.compose.runtime.rememberUpdatedState(attachment)
    var pending by remember { mutableStateOf(false) }
    val selectedOrigin = androidx.compose.runtime.rememberUpdatedState(origin)
    if(pending) androidx.compose.material3.AlertDialog(onDismissRequest={pending=false;callback?.onReceiveValue(null);callback=null},
        title={Text("¿Adjuntar el archivo preparado?")},text={Text("Se compartirá con ${android.net.Uri.parse(webViewRef?.url.orEmpty()).host}")},
        confirmButton={androidx.compose.material3.TextButton(onClick={
            callback?.onReceiveValue(currentFile.value?.takeIf {
                webViewRef?.url?.startsWith(origin + "/") == true
            }?.let { arrayOf(it) })
            callback=null
            pending=false
        }) {Text("Adjuntar")}},
        dismissButton={androidx.compose.material3.TextButton(onClick={pending=false;picker.launch(arrayOf("*/*"))}){Text("Otro archivo")}})
    var generation by remember(kind) { mutableIntStateOf(0) }
    var loading by remember(kind, generation) { mutableStateOf(true) }
    var failure by remember(kind, generation) { mutableStateOf<String?>(null) }
    var navigation by remember(kind, generation) { mutableIntStateOf(0) }
    var crashed by remember(kind, generation) { mutableStateOf(false) }
    LaunchedEffect(webViewRef, navigation, loading) {
        val view = webViewRef ?: return@LaunchedEffect
        if (loading) {
            delay(25000)
            failure = "La página tarda demasiado en responder."
        } else if (failure == null) {
            delay(4000)
            val page = navigation
            view.evaluateJavascript("!!(document.body && (document.body.innerText.trim() || document.querySelector('input,textarea,video,img,canvas,iframe,svg')))") {
                if (webViewRef === view && navigation == page && it == "false") {
                    failure = "El sitio no mostró contenido."
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(Color(0xFF20242B))
            .border(1.dp, Color(0xFF3A4250))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF282E38))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (kind == WebPanelKind.AI) "Asistentes IA" else "GIFs (KLIPY)",
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (kind == WebPanelKind.AI) AndroidView(factory = { ctx ->
                android.widget.TextView(ctx).apply {
                    text = "Arrastrar selección"
                    setTextColor(android.graphics.Color.WHITE)
                    textSize = 12f
                    setPadding(12,12,12,12)
                    setOnLongClickListener { handle ->
                        webViewRef?.evaluateJavascript("window.getSelection().toString()") { json ->
                            val selected = org.json.JSONArray("[$json]").optString(0,"")
                            if (selected.isNotBlank() && selected != "null") {
                                handle.startDragAndDrop(android.content.ClipData.newPlainText("Texto",selected),
                                    android.view.View.DragShadowBuilder(handle),null,0)
                            } else android.widget.Toast.makeText(ctx,"Selecciona primero el texto",android.widget.Toast.LENGTH_SHORT).show()
                        }
                        true
                    }
                }
            })
            IconButton(onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { if (failure != null) generation++ else webViewRef?.reload() }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Recargar", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                CookieManager.getInstance().flush()
                onClose()
            }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color(0xFFF87171), modifier = Modifier.size(20.dp))
            }
        }

        // Keep the web content reachable when the phone keyboard reduces the viewport.
        BoxWithConstraints {
            val limit = minOf(180.dp, maxHeight * .48f)
            Column(Modifier.heightIn(max = limit).verticalScroll(rememberScrollState())) {
                if(kind==WebPanelKind.AI) {
                    if (status.isNotBlank()) Text(status,color=Color.White,fontSize=12.sp,modifier=Modifier.padding(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (instruction.isNotBlank()) {
                            androidx.compose.material3.TextButton(onClick={retry++}) { Text("Insertar en IA",color=Color.White) }
                            if (attachment != null && attachment.authority == ctx.packageName+".files") {
                                androidx.compose.material3.TextButton(onClick={
                                    val view = webViewRef ?: return@TextButton
                                    val target = origin
                                    scope.launch {
                                        val file = prepareCapture(ctx,attachment)
                                        val result = if (file != null) view.fillAssistant(js,target,"",file) else "manual"
                                        status = if (result == "attached") "Comprueba el adjunto en la IA antes de enviar."
                                            else "Usa el botón de adjuntar de la IA y confirma la captura preparada."
                                    }
                                }) { Text("Adjuntar captura",color=Color.White) }
                            }
                            androidx.compose.material3.TextButton(onClick={
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Instrucción",instruction))
                                status = "Instrucción copiada. Puedes pegarla en el chat."
                            }) { Text("Copiar instrucción",color=Color.White) }
                        }
                        androidx.compose.material3.TextButton(onClick={
                            clipboard.primaryClip?.let { clip ->
                                if (clip.itemCount>0) clip.getItemAt(0).text?.toString()?.takeIf { it.isNotBlank() }?.let(paste)
                            }
                        }) { Text("Pegar respuesta en el lienzo",color=Color.White) }
                    }
                    if (attachment!=null) Text(
                        if (attachment.authority == ctx.packageName+".files") "Pulsa Adjuntar captura para compartirla con " + tabs[activeIdx].first + "."
                        else "Usa Adjuntar en la IA y confirma el audio preparado.",
                        color=Color.White,fontSize=12.sp,modifier=Modifier.padding(horizontal=6.dp))
                }
                if (tabs.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF282E38))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tabs.forEachIndexed { idx, (name, url) ->
                            val sel = idx == activeIdx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) Color(0xFF2F5FA8) else Color(0xFF3A4250))
                                    .clickable {
                                        if (idx != activeIdx) {
                                            activeIdx = idx
                                            if (crashed) generation++ else webViewRef?.loadUrl(url)
                                        } else retry++
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        if (loading && failure == null) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        failure?.let { message ->
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.TextButton(onClick = { generation++ }) { Text("Reintentar", color=Color.White) }
                androidx.compose.material3.TextButton(onClick = {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(tabs[activeIdx].second))) }.onFailure { failure = "No hay navegador disponible." }
                }) { Text("Abrir en navegador", color=Color.White) }
                Text(message, color=Color.White, fontSize=12.sp)
            }
        }
        if (!crashed) androidx.compose.runtime.key(kind, generation) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    enableImageDrag(kind==WebPanelKind.GIF)
                    settings.loadWithOverviewMode = false
                    settings.useWideViewPort = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                            navigation++
                            loading = true
                            failure = null
                        }
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (url != view.url) return
                            loading = false
                            if (failure?.startsWith("La página tarda") == true) failure = null
                        }
                        override fun onReceivedError(view: WebView, request: android.webkit.WebResourceRequest,
                            error: android.webkit.WebResourceError) {
                            if (request.isForMainFrame) {
                                loading = false
                                failure = "Error de carga: ${error.description}"
                            }
                        }
                        override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                            crashed = true
                            loading = false
                            failure = "El navegador se cerró."
                            return true
                        }
                    }
                    webChromeClient = object:WebChromeClient() {
                        override fun onShowFileChooser(view:WebView, result:android.webkit.ValueCallback<Array<android.net.Uri>>, params:FileChooserParams):Boolean {
                            callback?.onReceiveValue(null)
                            callback=result
                            if(currentFile.value!=null && kind==WebPanelKind.AI &&
                                view.url?.startsWith(selectedOrigin.value + "/") == true) pending=true
                            else picker.launch(arrayOf("*/*"))
                            return true
                        }
                    }
                    loadUrl(tabs[activeIdx].second)
                    webViewRef = this
                }
            },
            modifier = Modifier.fillMaxWidth().weight(1f),
            onReset = null,
            onRelease = { view ->
                if (view === webViewRef) {
                    callback?.onReceiveValue(null)
                    callback = null
                    pending = false
                    webViewRef = null
                }
                view.destroy()
            }
        )
        }
    }
}

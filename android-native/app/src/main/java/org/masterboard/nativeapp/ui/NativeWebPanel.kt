package org.masterboard.nativeapp.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
    "Perplexity" to "https://www.perplexity.ai/"
)

private val GIF_TABS = listOf(
    "KLIPY GIFs" to "https://klipy.com/"
)

/**
 * Native Android WebView side panel for AI assistants and KLIPY GIFs
 * with persistent CookieManager flushing so cookie consent is only asked once.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeWebSidePanel(
    kind: WebPanelKind,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = if (kind == WebPanelKind.AI) AI_TABS else GIF_TABS
    var activeIdx by remember(kind) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(
        modifier = modifier
            .width(460.dp)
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
            IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Recargar", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = {
                CookieManager.getInstance().flush()
                onClose()
            }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color(0xFFF87171), modifier = Modifier.size(20.dp))
            }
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
                                activeIdx = idx
                                webViewRef?.loadUrl(url)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        androidx.compose.runtime.key(kind) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    enableImageDrag()
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            CookieManager.getInstance().flush()
                        }
                    }
                    webChromeClient = WebChromeClient()
                    loadUrl(tabs[activeIdx].second)
                    webViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        }
    }
}

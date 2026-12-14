package org.masterboard.nativeapp.ui

import android.content.ClipData
import android.content.Context
import android.graphics.BitmapFactory
import android.view.View
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.UUID

internal class WebImage(private val view: WebView, val url: String,val gif:Boolean, val page:String, val alternatives:List<String>) {
    // Temporary image URLs only exist inside the page that created them.
    suspend fun source(): String {
        if (!url.startsWith("blob:")) return url
        val key = "mb" + UUID.randomUUID().toString().replace("-", "")
        val quoted = org.json.JSONObject.quote(url)
        view.evaluateJavascript("""
            fetch($quoted).then(r => r.blob()).then(b => {
                if (b.size > 16777216 || !b.type.startsWith('image/')) throw Error();
                const reader = new FileReader();
                reader.onload = () => window.$key = reader.result;
                reader.readAsDataURL(b);
            }).catch(() => window.$key = 'error');
        """.trimIndent(),null)
        try {
            repeat(50) {
                kotlinx.coroutines.delay(100)
                val value = kotlinx.coroutines.suspendCancellableCoroutine<String> { c ->
                    view.evaluateJavascript("window.$key || ''") {
                        if (c.isActive) c.resumeWith(Result.success(it ?: "null"))
                    }
                }
                if (value.length > 2) {
                    val data = org.json.JSONArray("[$value]").getString(0)
                    require(data.startsWith("data:image/"))
                    return data
                }
            }
            error("Imagen no disponible")
        } finally {
            view.evaluateJavascript("delete window.$key",null)
        }
    }
}

internal fun WebView.enableImageDrag(gif:Boolean) {
    val script = context.assets.open("drag-media.js").bufferedReader().use { it.readText() }
    var sources = emptyList<String>()
    var detail = ""
    var gesture = 0
    setOnTouchListener { _,event ->
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            val token = ++gesture
            sources = emptyList()
            detail = ""
            val x = event.x / width.coerceAtLeast(1)
            val y = event.y / height.coerceAtLeast(1)
            evaluateJavascript("$script($x,$y,$gif)") { raw ->
                val urls = runCatching { org.json.JSONArray(raw) }.getOrNull()
                if (token == gesture && urls != null) {
                    detail = urls.optString(0)
                    sources = (1 until urls.length()).map { urls.getString(it) }.filter { it.isNotBlank() }
                }
            }
        }
        false
    }
    setOnLongClickListener {
        val hit = hitTestResult
        val fallback = if (hit.type == WebView.HitTestResult.IMAGE_TYPE ||
            hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) hit.extra.orEmpty() else ""
        val src = sources.firstOrNull() ?: fallback
        if (src.isEmpty() && (!gif || detail.isBlank())) return@setOnLongClickListener false
        val shadow = object : View.DragShadowBuilder(this) {
            override fun onProvideShadowMetrics(size: android.graphics.Point, touch: android.graphics.Point) {
                size.set(120,80)
                touch.set(60,40)
            }
            override fun onDrawShadow(canvas: android.graphics.Canvas) {
                val paint = android.graphics.Paint().apply { color = 0xEE2F5FA8.toInt() }
                canvas.drawRoundRect(0f,0f,120f,80f,12f,12f,paint)
                paint.color = android.graphics.Color.WHITE
                paint.textSize = 24f
                canvas.drawText("Imagen",18f,49f,paint)
            }
        }
        startDragAndDrop(ClipData.newPlainText("Imagen","Imagen"),shadow, WebImage(this,src,gif,detail,sources.drop(1)),0)
    }
}

internal suspend fun copyWebImage(context: Context, source: String): File = withContext(Dispatchers.IO) {
    val file = File(context.filesDir,"drop_${UUID.randomUUID()}")
    try {
        val limit = 16 * 1024 * 1024
        val input = if (source.startsWith("data:image/")) {
            require(source.length <= limit * 2)
            android.util.Base64InputStream(source.substringAfter(',').byteInputStream(),android.util.Base64.DEFAULT)
        } else {
            val url = URL(source)
            require(url.protocol == "https" && url.userInfo == null)
            val conn = url.openConnection() as javax.net.ssl.HttpsURLConnection
            if(klipy(source)) conn.setRequestProperty("Referer","https://klipy.com/")
            conn.connectTimeout = 10000
            conn.readTimeout = 15000
            require(conn.contentType?.startsWith("image/") == true)
            // KLIPY can respond HTTP 200 with its animated "Content no longer available" card.
            if (klipy(source) && conn.getHeaderField("ETag")?.trim('"') == "52e983c16a00a92c66eaeb9cbaee2110") {
                conn.disconnect()
                error("Contenido retirado")
            }
            conn.inputStream
        }
        input.use { stream ->
            file.outputStream().use { out ->
                val buffer = ByteArray(16384)
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= limit)
                    out.write(buffer,0,read)
                }
            }
        }
        val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path,info)
        require(info.outWidth > 0 && info.outHeight > 0 && info.outWidth.toLong()*info.outHeight <= 16000000)
        file
    } catch (e: Exception) {
        file.delete()
        throw e
    }
}

private fun klipy(url:String):Boolean = runCatching {
    val host=URL(url).host.lowercase()
    host=="klipy.com" || host.endsWith(".klipy.com")
}.getOrDefault(false)

internal suspend fun WebImage.download(context:Context):File {
    if (!gif) return copyWebImage(context,source())
    val candidates = linkedSetOf<String>()
    fun add(address: String) {
        val path = address.substringBefore('?').lowercase()
        if (klipy(address) && (path.endsWith(".gif") || path.endsWith(".webp"))) candidates.add(address)
    }
    add(url)
    alternatives.forEach(::add)
    val detail = android.net.Uri.parse(page)
    if (detail.scheme == "https" && klipy(page) && detail.pathSegments.size == 2 &&
        detail.pathSegments.first() in listOf("gifs","stickers")) {
        val html=withContext(Dispatchers.IO) {
            runCatching {
                val c=URL(page).openConnection() as javax.net.ssl.HttpsURLConnection
                c.readTimeout=6000
                c.connectTimeout=6000
                c.setRequestProperty("Referer","https://klipy.com/")
                c.inputStream.bufferedReader().use { reader ->
                    val chars=CharArray(1024*1024)
                    var used=0
                    while(used<chars.size) {
                        val n=reader.read(chars,used,chars.size-used)
                        if(n<0) break
                        used+=n
                    }
                    String(chars,0,used).replace("\\/","/").replace("&amp;","&")
                }
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault("")
        }
        Regex("""<meta[^>]+>""",RegexOption.IGNORE_CASE).findAll(html).filter {
            it.value.contains("og:image") || it.value.contains("twitter:image") || it.value.contains("og:video")
        }.forEach {
            Regex("""content=["'](https://[^"']+)["']""").find(it.value)?.groupValues?.get(1)?.let { url ->
                if(klipy(url)) add(url)
            }
        }
    }
    if (url.startsWith("blob:") && candidates.isEmpty()) candidates.add(source())
    var best:File?=null
    var width=0
    // Prefer full-size variants; retain the card preview only if it actually animates.
    for (address in candidates.take(12)) {
        val file=try { copyWebImage(context,address) } catch(e:Exception) {
            if(e is kotlinx.coroutines.CancellationException) throw e
            continue
        }
        val size=withContext(Dispatchers.IO) {
            runCatching {
                val d=android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(file)) { decoder, info, _ ->
                    decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width,info.size.height)/1024))
                }
                if(d is android.graphics.drawable.AnimatedImageDrawable) d.intrinsicWidth else 0
            }.getOrDefault(0)
        }
        if(size>width) {
            best?.delete()
            best=file
            width=size
            if(size>=480) break
        } else file.delete()
    }
    return best ?: error("Sin original animado")
}

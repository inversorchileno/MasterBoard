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

internal class WebImage(private val view: WebView, private val url: String,val gif:Boolean,val page:String) {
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
    var picture=""
    var detail=""
    setOnTouchListener { _,event ->
        if(event.actionMasked==android.view.MotionEvent.ACTION_DOWN) {
            picture=""
            detail=""
            val x=event.x/width.coerceAtLeast(1)
            val y=event.y/height.coerceAtLeast(1)
            evaluateJavascript("""
                (() => {
                    const e=document.elementFromPoint($x*innerWidth,$y*innerHeight);
                    const a=e?.closest('a');
                    const img=e?.closest('img,video') || a?.querySelector('img,video');
                    const link=a?.href || (location.pathname.startsWith('/gifs/') ? location.href : '');
                    return [img?.dataset?.original || img?.currentSrc || img?.src || '',link];
                })()
            """.trimIndent()) { raw ->
                val urls=runCatching { org.json.JSONArray(raw) }.getOrNull()
                picture=urls?.optString(0).orEmpty()
                detail=urls?.optString(1).orEmpty()
            }
        }
        false
    }
    setOnLongClickListener {
        val hit = hitTestResult
        val src=picture.ifBlank { hit.extra.orEmpty() }
        if(src.isEmpty() || (picture.isBlank() && hit.type !in listOf(WebView.HitTestResult.IMAGE_TYPE,
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE))) return@setOnLongClickListener false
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
        startDragAndDrop(ClipData.newPlainText("Imagen","Imagen"),shadow, WebImage(this,src,gif,detail),0)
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
    val src=source()
    if(!gif) return copyWebImage(context,src)
    val candidates=linkedSetOf<String>()
    fun add(address:String) {
        val path=address.substringBefore('?')
        if(path.endsWith(".mp4") || path.endsWith(".webp") || path.endsWith(".webm"))
            candidates.add(path.substringBeforeLast('.')+".gif")
        candidates.add(address)
    }
    if(page.isNotBlank() && klipy(page) && page.startsWith("https://")) {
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
            }.getOrDefault("")
        }
        Regex("""<meta[^>]+>""",RegexOption.IGNORE_CASE).findAll(html).filter {
            it.value.contains("og:image") || it.value.contains("twitter:image") || it.value.contains("og:video")
        }.forEach {
            Regex("""content=["'](https://[^"']+)["']""").find(it.value)?.groupValues?.get(1)?.let { url ->
                if(klipy(url)) add(url)
            }
        }
    }
    add(src)
    var best:File?=null
    var width=0
    for(address in candidates.take(8)) {
        val file=try { copyWebImage(context,address) } catch(e:Exception) {
            if(e is kotlinx.coroutines.CancellationException) throw e
            continue
        }
        val size=withContext(Dispatchers.IO) {
            runCatching {
                val d=android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(file))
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

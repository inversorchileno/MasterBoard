package org.masterboard.nativeapp.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Hardware-friendly async PDF renderer backed by Android's native PdfRenderer
 * with bounded LRU bitmap caching so zooming heavy architectural PDFs stays fluid.
 */
class PdfPageRenderer(private val context: Context) {

    private val mutex = Mutex()
    private var currentUri: Uri? = null
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    private val cache = object : LruCache<String, Bitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun open(uri: Uri): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (currentUri == uri && renderer != null) {
                return@withLock renderer!!.pageCount
            }
            closeLocked()
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("No se pudo abrir el PDF")
            pfd = descriptor
            renderer = PdfRenderer(descriptor)
            currentUri = uri
            renderer!!.pageCount
        }
    }

    suspend fun pageSize(uri: Uri, pageIndex: Int): Pair<Float, Float> = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureOpenLocked(uri)
            val r = renderer ?: return@withLock 1920f to 1200f
            if (pageIndex !in 0 until r.pageCount) return@withLock 1920f to 1200f
            r.openPage(pageIndex).use { page ->
                // Scale standard 72dpi PDF points to crisp board coordinates (~2x)
                (page.width * 2f).coerceAtLeast(800f) to (page.height * 2f).coerceAtLeast(600f)
            }
        }
    }

    suspend fun renderPage(uri: Uri, pageIndex: Int, zoom: Float): Bitmap? = withContext(Dispatchers.IO) {
        val bucket = when {
            zoom == 0f -> 0
            zoom < 0.8f -> 1
            zoom < 1.6f -> 2
            else -> 3
        }
        val key = "${uri}_p${pageIndex}_b$bucket"
        cache.get(key)?.let { return@withContext it }

        mutex.withLock {
            ensureOpenLocked(uri)
            val r = renderer ?: return@withLock null
            if (pageIndex !in 0 until r.pageCount) return@withLock null
            r.openPage(pageIndex).use { page ->
                val scale = when (bucket) {
                    0 -> 320f / maxOf(page.width,page.height)
                    1 -> 1.2f
                    2 -> 2.0f
                    else -> 2.8f
                }
                val maxDim = 3200
                var w = (page.width * scale).roundToInt().coerceAtLeast(1)
                var h = (page.height * scale).roundToInt().coerceAtLeast(1)
                if (w > maxDim || h > maxDim) {
                    val ratio = maxDim.toFloat() / maxOf(w, h)
                    w = (w * ratio).roundToInt().coerceAtLeast(1)
                    h = (h * ratio).roundToInt().coerceAtLeast(1)
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            }
        }
    }

    private fun ensureOpenLocked(uri: Uri) {
        if (currentUri != uri || renderer == null) {
            closeLocked()
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return
            pfd = descriptor
            renderer = PdfRenderer(descriptor)
            currentUri = uri
        }
    }

    private fun closeLocked() {
        cache.evictAll()
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        renderer = null
        pfd = null
        currentUri = null
    }

    fun close() {
        closeLocked()
    }
}

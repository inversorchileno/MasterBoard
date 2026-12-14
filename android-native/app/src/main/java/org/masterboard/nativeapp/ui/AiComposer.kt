package org.masterboard.nativeapp.ui

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Run only in the selected assistant, never on identity providers or links opened in its tab. */
internal suspend fun WebView.fillAssistant(script: String, origin: String, prompt: String, file: JSONObject? = null): String {
    val page = Uri.parse(url.orEmpty())
    if (page.scheme != "https" || "https://${page.authority}" != origin) return "waiting"
    val js = "$script(${JSONObject.quote(origin)},${JSONObject.quote(prompt)},${file ?: "null"})"
    return suspendCancellableCoroutine { continuation ->
        evaluateJavascript(js) { value ->
            if (continuation.isActive) continuation.resumeWith(Result.success(value?.trim('"') ?: "waiting"))
        }
    }
}

/** User-initiated PNG attachment. Audio and large files use the site's native chooser. */
internal suspend fun prepareCapture(context: Context, uri: Uri): JSONObject? = withContext(Dispatchers.IO) {
    if (uri.authority != context.packageName + ".files") return@withContext null
    runCatching {
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        require(bytes.size <= 4*1024*1024)
        JSONObject().put("type","image/png").put("name","MasterBoard.png")
            .put("data",Base64.encodeToString(bytes,Base64.NO_WRAP))
    }.getOrNull()
}

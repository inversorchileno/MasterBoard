package org.masterboard.nativeapp.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.NoteItem
import org.masterboard.nativeapp.model.PageBackground
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.RecentProjectInfo
import org.masterboard.nativeapp.model.ShapeItem
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.StrokeItem
import org.masterboard.nativeapp.model.StrokePoint
import org.masterboard.nativeapp.model.TextItem
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/**
 * Persists Master Board documents in .ubz ZIP format (compatible with Master Board Windows:
 * metadata.rdf + pageNNN.svg + pageNNN.thumbnail.png), lists recent projects, and exports
 * screenshots/PNG/JPG/PDF via Android MediaStore.
 */
class UbzRepository(private val context: Context) {

    fun projectsDirectory(): File {
        val docs = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: File(context.filesDir, "Documents")
        val dir = File(docs, "MasterBoard")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun newProjectFile(rawName: String): File {
        val safe = rawName.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifEmpty { "Proyecto_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date()) }
        val fileName = if (safe.endsWith(".ubz", ignoreCase = true)) safe else "$safe.ubz"
        return File(projectsDirectory(), fileName)
    }

    suspend fun listRecentProjects(limit: Int = 10): List<RecentProjectInfo> = withContext(Dispatchers.IO) {
        val dir = projectsDirectory()
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("ubz", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.take(limit)
            ?: emptyList()

        val thumbCacheDir = File(context.cacheDir, "ubz_thumbs").apply { if (!exists()) mkdirs() }
        files.map { file ->
            val thumbFile = File(thumbCacheDir, "${file.nameWithoutExtension}_${file.lastModified()}.png")
            if (!thumbFile.exists()) {
                extractFirstThumbnail(file, thumbFile)
            }
            RecentProjectInfo(
                name = file.nameWithoutExtension,
                filePath = file.absolutePath,
                lastModifiedMs = file.lastModified(),
                thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else null
            )
        }
    }

    private fun extractFirstThumbnail(ubzFile: File, outThumb: File) {
        runCatching {
            ZipInputStream(BufferedInputStream(FileInputStream(ubzFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val lower = entry.name.lowercase(Locale.US)
                    if (lower.endsWith(".thumbnail.png") || lower.endsWith("page000.thumbnail.jpg")) {
                        FileOutputStream(outThumb).use { fos -> zis.copyTo(fos) }
                        return
                    }
                    entry = zis.nextEntry
                }
            }
        }
    }

    suspend fun deleteProject(filePath: String) = withContext(Dispatchers.IO) {
        runCatching { File(filePath).delete() }
    }

    suspend fun saveDocument(doc: BoardDocument): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = doc.ubzPath?.let { File(it) } ?: newProjectFile(doc.name)
            target.parentFile?.mkdirs()
            val temp = File.createTempFile("board-", ".tmp", target.parentFile)
            try {

            ZipOutputStream(FileOutputStream(temp)).use { zos ->
                // 1. OpenBoard metadata.rdf
                zos.putNextEntry(ZipEntry("metadata.rdf"))
                zos.write(buildMetadataRdf(doc).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                val media = doc.pages.flatMap { it.stamps }.mapNotNull { it.imagePath }.distinct()
                for (path in media) {
                    val image = File(path).canonicalFile
                    if (!image.isFile || image.parentFile != context.filesDir ||
                        !(image.name.startsWith("drop_") || image.name.startsWith("custom_stamp_"))) continue
                    zos.putNextEntry(ZipEntry("media/"+image.name))
                    image.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                val audioDir=File(context.filesDir,"audios").canonicalFile
                for(path in doc.pages.flatMap { it.audios }.map { it.filePath }.distinct()) {
                    val file=File(path).canonicalFile
                    require(file.parentFile==audioDir && file.isFile && file.name.endsWith(".wav"))
                    zos.putNextEntry(ZipEntry("audios/"+file.name))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                // 2. Each page as OpenBoard-compatible SVG + thumbnail PNG
                doc.pages.forEachIndexed { idx, page ->
                    val pageNum = String.format(Locale.US, "%03d", idx)
                    zos.putNextEntry(ZipEntry("page$pageNum.svg"))
                    zos.write(buildPageSvg(page).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    if (idx == 0) {
                        val thumb = renderPageToBitmap(page, 360, 225)
                        val baos = ByteArrayOutputStream()
                        thumb.compress(Bitmap.CompressFormat.PNG, 90, baos)
                        thumb.recycle()
                        zos.putNextEntry(ZipEntry("page$pageNum.thumbnail.png"))
                        zos.write(baos.toByteArray())
                        zos.closeEntry()
                    }
                }
            }

            java.nio.file.Files.move(temp.toPath(),target.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            target
            } finally {
                temp.delete()
            }
        }
    }

    suspend fun loadDocument(filePath: String): Result<BoardDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            val images = mutableMapOf<String,String>()
            val svgPages = mutableMapOf<Int, String>()
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if(name.matches(Regex("audios/[a-zA-Z0-9_-]+[.]wav"))) {
                        val dir=File(context.filesDir,"audios").apply { mkdirs() }
                        val temp=File.createTempFile("import_",".wav",dir)
                        try {
                            val digest=java.security.MessageDigest.getInstance("SHA-256")
                            java.security.DigestOutputStream(temp.outputStream(),digest).use { stream ->
                                val buffer=ByteArray(16384)
                                var total=0L
                                while(true) {
                                    val n=zis.read(buffer)
                                    if(n<0) break
                                    total+=n
                                    require(total<=512L*1024*1024)
                                    stream.write(buffer,0,n)
                                }
                            }
                            val key=digest.digest().joinToString("") { "%02x".format(it) }
                            val stored=File(dir,"audio_$key.wav")
                            if(!stored.exists()) check(temp.renameTo(stored))
                            images[name]=stored.path
                        } finally { temp.delete() }
                    }
                    if (name.matches(Regex("media/(drop_|custom_stamp_)[a-zA-Z0-9._-]+"))) {
                        val out = File.createTempFile("drop_", ".img", context.filesDir)
                        try {
                            out.outputStream().use { stream ->
                                val buf = ByteArray(16384)
                                var total = 0
                                while (true) {
                                    val n = zis.read(buf)
                                    if (n < 0) break
                                    total += n
                                    require(total <= 32*1024*1024)
                                    stream.write(buf,0,n)
                                }
                            }
                            val hash = java.security.MessageDigest.getInstance("SHA-256")
                            out.inputStream().use { input ->
                                val buf = ByteArray(16384)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    hash.update(buf,0,n)
                                }
                            }
                            val key = hash.digest().joinToString("") { "%02x".format(it) }
                            val stored = File(context.filesDir,"drop_"+key)
                            if (!stored.exists()) check(out.renameTo(stored))
                            images[name] = stored.path
                        } finally { out.delete() }
                    }
                    val match = Regex("page(\\d+)\\.svg$", RegexOption.IGNORE_CASE).find(name)
                    if (match != null) {
                        val idx = match.groupValues[1].toIntOrNull() ?: 0
                        svgPages[idx] = zis.bufferedReader(Charsets.UTF_8).readText()
                    }
                    entry = zis.nextEntry
                }
            }

            val pages = if (svgPages.isEmpty()) {
                listOf(BoardPage(index = 0))
            } else {
                svgPages.toSortedMap().entries.mapIndexed { i, (_, svg) ->
                    parsePageSvg(i, svg,images)
                }
            }

            BoardDocument(
                name = file.nameWithoutExtension,
                ubzPath = file.absolutePath,
                pages = pages,
                currentPageIndex = 0,
                isModified = false
            )
        }
    }

    suspend fun saveScreenshotToGallery(bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val displayName = "MasterBoard_$stamp.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return@runCatching false
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    suspend fun exportPageAsImage(page: BoardPage, format: Bitmap.CompressFormat, docName: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val bmp = renderPageToBitmap(page, page.width.roundToInt(), page.height.roundToInt())
                val ext = if (format == Bitmap.CompressFormat.JPEG) "jpg" else "png"
                val mime = if (format == Bitmap.CompressFormat.JPEG) "image/jpeg" else "image/png"
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "${docName}_$stamp.$ext")
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MasterBoard")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out -> bmp.compress(format, 95, out) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                bmp.recycle()
                uri != null
            }.getOrDefault(false)
        }

    suspend fun exportDocumentAsPdf(doc: BoardDocument): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val pdfDoc = PdfDocument()
            doc.pages.forEachIndexed { idx, page ->
                val pageInfo = PdfDocument.PageInfo.Builder(
                    page.width.roundToInt(),
                    page.height.roundToInt(),
                    idx + 1
                ).create()
                val pdfPage = pdfDoc.startPage(pageInfo)
                val bmp = renderPageToBitmap(page, page.width.roundToInt(), page.height.roundToInt())
                pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                bmp.recycle()
                pdfDoc.finishPage(pdfPage)
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "${doc.name}_$stamp.pdf")
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/MasterBoard")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out -> pdfDoc.writeTo(out) }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            pdfDoc.close()
            uri != null
        }.getOrDefault(false)
    }

    fun renderPageToBitmap(page: BoardPage, outW: Int, outH: Int): Bitmap {
        val bmp = Bitmap.createBitmap(outW.coerceAtLeast(1), outH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(page.backgroundColor)
        val sx = outW / page.width
        val sy = outH / page.height
        canvas.scale(sx, sy)

        drawPageBackground(canvas, page, zoom = 1f)
        drawPageContent(canvas, page)
        return bmp
    }

    private fun buildMetadataRdf(doc: BoardDocument): String {
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <RDF xmlns="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
                 xmlns:dc="http://purl.org/dc/elements/1.1/"
                 xmlns:ub="http://uniboard.mnemis.com/document">
                <Description about="http://uniboard.mnemis.com/document/${doc.id}">
                    <dc:title>${escapeXml(doc.name)}</dc:title>
                    <dc:type>MyDocuments</dc:type>
                    <dc:date>$now</dc:date>
                    <ub:version>4.8.0</ub:version>
                    <ub:size>${doc.currentPage.width.roundToInt()}x${doc.currentPage.height.roundToInt()}</ub:size>
                    <ub:updated-at>$now</ub:updated-at>
                </Description>
            </RDF>
        """.trimIndent()
    }

    private fun buildPageSvg(page: BoardPage): String {
        val sb = StringBuilder()
        val bgHex = String.format(Locale.US, "#%06X", 0xFFFFFF and page.backgroundColor)
        val darkFlag = if (Color.luminance(page.backgroundColor) < 0.4f) "true" else "false"
        val crossedFlag = if (page.background == PageBackground.GRID) "true" else "false"
        val ruledFlag = if (page.background == PageBackground.RULED || page.background == PageBackground.SEYES) "true" else "false"

        sb.append(
            """<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" xmlns:ub="http://uniboard.mnemis.com/document" version="1.1" ub:version="4.8.0" viewBox="0 0 ${page.width.roundToInt()} ${page.height.roundToInt()}" ub:dark-background="$darkFlag" ub:crossed-background="$crossedFlag" ub:ruled-background="$ruledFlag" ub:rotation="${page.rotationDeg}" ub:template="${page.template}" ub:date="${page.templateDateMillis}" ub:sunday="${page.weekStartsOnSunday}" ub:grid-size="${page.gridSize.roundToInt()}" ub:bg-color="$bgHex">
<rect x="0" y="0" width="${page.width.roundToInt()}" height="${page.height.roundToInt()}" fill="$bgHex" />
"""
        )

        for (stroke in page.strokes) {
            if (stroke.points.isEmpty()) continue
            val colorHex = String.format(Locale.US, "#%06X", 0xFFFFFF and stroke.color)
            val pts = stroke.points.joinToString(" ") {
                String.format(Locale.US, "%.1f,%.1f", it.x, it.y)
            }
            sb.append(
                """<polyline points="$pts" fill="none" stroke="$colorHex" stroke-width="${String.format(Locale.US, "%.2f", stroke.width)}" stroke-opacity="${String.format(Locale.US, "%.2f", stroke.alpha)}" stroke-linecap="round" stroke-linejoin="round" ub:pressure="${stroke.points.joinToString(" ") { it.pressure.toString() }}" ub:chisel="${stroke.chiselTip}" ub:pen-style="${stroke.style.name}" ub:highlighter="${stroke.isHighlighter}" ub:highlight-text="${stroke.textHighlight}" />"""
            ).append('\n')
        }

        for (shape in page.shapes) {
            val strokeHex = String.format(Locale.US, "#%06X", 0xFFFFFF and shape.strokeColor)
            val fillHex = if (shape.fillColor == Color.TRANSPARENT) "none" else String.format(Locale.US, "#%06X", 0xFFFFFF and shape.fillColor)
            sb.append(
                """<line x1="${shape.startX}" y1="${shape.startY}" x2="${shape.endX}" y2="${shape.endY}" stroke="$strokeHex" stroke-width="${shape.strokeWidth}" fill="$fillHex" ub:start="${shape.startEnding}" ub:end="${shape.endEnding}" ub:taper="${shape.tapered}" ub:shape-kind="${shape.kind.name}" />"""
            ).append('\n')
        }

        for (t in page.texts) {
            val colorHex = String.format(Locale.US, "#%06X", 0xFFFFFF and t.color)
            sb.append(
                """<text x="${t.x}" y="${t.y}" fill="$colorHex" font-size="${t.fontSizeSp}" ub:font="${escapeXml(t.fontFamily)}" ub:bold="${t.bold}" ub:italic="${t.italic}">${escapeXml(t.text)}</text>"""
            ).append('\n')
        }

        for (n in page.notes) {
            val bg = String.format(Locale.US, "#%06X", 0xFFFFFF and n.backgroundColor)
            sb.append(
                """<text x="${n.x}" y="${n.y}" ub:note="true" ub:note-bg="$bg">${escapeXml(n.text)}</text>"""
            ).append('\n')
        }

        for (cm in page.comments) {
            sb.append("""<text x="${cm.x}" y="${cm.y}" ub:comment="true" ub:created="${cm.timestampMs}">${escapeXml(cm.text)}</text>""")
        }
        for (st in page.stamps) {
            sb.append("""<ub:stamp x="${st.x}" y="${st.y}" label="${escapeXml(st.label)}" color="${st.color}" size="${st.size}" rotation="${st.rotation}" image="${escapeXml(st.imagePath?.let { "media/"+File(it).name }.orEmpty())}"/>""")
        }
        for(audio in page.audios) {
            sb.append("""<ub:audio x="${audio.x}" y="${audio.y}" label="${escapeXml(audio.label)}" src="audios/${File(audio.filePath).name}"/>""")
        }
        sb.append("</svg>")
        return sb.toString()
    }

    private fun parsePageSvg(index: Int, svg: String, images: Map<String,String>): BoardPage {
        var bgColor = Color.WHITE
        var background = PageBackground.PLAIN
        var gridSize = 40f

        Regex("""ub:bg-color="(#[0-9A-Fa-f]{6})"""").find(svg)?.let {
            runCatching { bgColor = Color.parseColor(it.groupValues[1]) }
        }
        if (svg.contains("""ub:crossed-background="true"""")) background = PageBackground.GRID
        else if (svg.contains("""ub:ruled-background="true"""")) background = PageBackground.RULED
        Regex("""ub:grid-size="(\d+)"""").find(svg)?.let {
            gridSize = it.groupValues[1].toFloatOrNull() ?: 40f
        }

        val strokes = mutableListOf<StrokeItem>()
        Regex("""<polyline\s+([^>]+)/?>""").findAll(svg).forEach { m ->
            val attrs = m.groupValues[1]
            val ptsRaw = attr(attrs, "points") ?: return@forEach
            val pressures = attr(attrs, "ub:pressure")?.split(" ")
            val pts = ptsRaw.trim().split(Regex("\\s+")).mapIndexedNotNull { i, pair ->
                val parts = pair.split(",")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) StrokePoint(x, y, pressures?.getOrNull(i)?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f,1f) ?: .5f) else null
                } else null
            }
            if (pts.isNotEmpty()) {
                val color = runCatching { Color.parseColor(attr(attrs, "stroke") ?: "#111827") }.getOrDefault(Color.BLACK)
                val width = attr(attrs, "stroke-width")?.toFloatOrNull() ?: 4f
                val alpha = attr(attrs, "stroke-opacity")?.toFloatOrNull() ?: 1f
                val style = runCatching { PenStyle.valueOf(attr(attrs, "ub:pen-style") ?: "BALLPOINT") }.getOrDefault(PenStyle.BALLPOINT)
                val isHl = attr(attrs, "ub:highlighter") == "true"
                strokes += StrokeItem(points = pts, color = color, width = width, alpha = alpha, style = style, isHighlighter = isHl, textHighlight = attr(attrs,"ub:highlight-text") == "true", chiselTip = attr(attrs,"ub:chisel") == "true")
            }
        }

        val shapes = mutableListOf<ShapeItem>()
        Regex("""<line\s+([^>]+)/?>""").findAll(svg).forEach { m ->
            val attrs = m.groupValues[1]
            val kind = runCatching { ShapeKind.valueOf(attr(attrs, "ub:shape-kind") ?: "LINE") }.getOrDefault(ShapeKind.LINE)
            val x1 = attr(attrs, "x1")?.toFloatOrNull() ?: return@forEach
            val y1 = attr(attrs, "y1")?.toFloatOrNull() ?: return@forEach
            val x2 = attr(attrs, "x2")?.toFloatOrNull() ?: return@forEach
            val y2 = attr(attrs, "y2")?.toFloatOrNull() ?: return@forEach
            val strokeColor = runCatching { Color.parseColor(attr(attrs, "stroke") ?: "#111827") }.getOrDefault(Color.BLACK)
            val width = attr(attrs, "stroke-width")?.toFloatOrNull() ?: 4f
            val fillRaw = attr(attrs, "fill")
            val fillColor = if (fillRaw == null || fillRaw == "none") Color.TRANSPARENT else runCatching { Color.parseColor(fillRaw) }.getOrDefault(Color.TRANSPARENT)
            val ends = org.masterboard.nativeapp.model.LineEnding.entries
            shapes += ShapeItem(startEnding = ends.firstOrNull { it.name == attr(attrs,"ub:start") } ?: ends.first(),
                endEnding = ends.firstOrNull { it.name == attr(attrs,"ub:end") } ?: org.masterboard.nativeapp.model.LineEnding.NONE,
                tapered = attr(attrs,"ub:taper") == "true", kind = kind, startX = x1, startY = y1, endX = x2, endY = y2, strokeColor = strokeColor, strokeWidth = width, fillColor = fillColor)
        }

        val texts = mutableListOf<TextItem>()
        val notes = mutableListOf<NoteItem>()
        val comments = mutableListOf<org.masterboard.nativeapp.model.CommentItem>()
        val audioMarks=Regex("""<ub:audio ([^>]+)>""").findAll(svg).map { match ->
            val attrs=match.groupValues[1]
            org.masterboard.nativeapp.model.AudioMarkItem(x=attr(attrs,"x")!!.toFloat(),y=attr(attrs,"y")!!.toFloat(),
                filePath=images.getValue(attr(attrs,"src").orEmpty()),label=unescapeXml(attr(attrs,"label").orEmpty()))
        }.toList()
        val stamps = Regex("""<ub:stamp ([^>]+)>""").findAll(svg).mapNotNull { match ->
            val attrs = match.groupValues[1]
            val file = unescapeXml(attr(attrs,"image").orEmpty())
            org.masterboard.nativeapp.model.StampItem(
                x = attr(attrs,"x")?.toFloatOrNull() ?: return@mapNotNull null,
                y = attr(attrs,"y")?.toFloatOrNull() ?: return@mapNotNull null,
                color = attr(attrs,"color")?.toIntOrNull() ?: Color.RED,
                size = attr(attrs,"size")?.toFloatOrNull() ?: 1f,
                label = unescapeXml(attr(attrs,"label").orEmpty()),
                rotation = attr(attrs,"rotation")?.toFloatOrNull()?.takeIf { it.isFinite() }
                    ?: if (file.isBlank()) -12f else 0f,
                imagePath = images[file])
        }.toList()
        Regex("""<text\s+([^>]*)>(.*?)</text>""", RegexOption.DOT_MATCHES_ALL).findAll(svg).forEach { m ->
            val attrs = m.groupValues[1]
            val body = unescapeXml(m.groupValues[2])
            val x = attr(attrs, "x")?.toFloatOrNull() ?: 100f
            val y = attr(attrs, "y")?.toFloatOrNull() ?: 100f
            if (attr(attrs,"ub:comment") == "true") {
                comments += org.masterboard.nativeapp.model.CommentItem(x=x,y=y,text=body,
                    timestampMs=attr(attrs,"ub:created")?.toLongOrNull() ?: System.currentTimeMillis())
            } else if (attr(attrs, "ub:note") == "true") {
                val bg = runCatching { Color.parseColor(attr(attrs, "ub:note-bg") ?: "#FFF59D") }.getOrDefault(0xFFFFF59D.toInt())
                notes += NoteItem(x = x, y = y, text = body, backgroundColor = bg)
            } else {
                val fill = runCatching { Color.parseColor(attr(attrs, "fill") ?: "#111827") }.getOrDefault(Color.BLACK)
                val fs = attr(attrs, "font-size")?.toFloatOrNull() ?: 22f
                texts += TextItem(x = x, y = y, text = body, color = fill, fontSizeSp = fs, bold = attr(attrs,"ub:bold") == "true", italic = attr(attrs,"ub:italic") == "true", fontFamily = attr(attrs,"ub:font") ?: "Sans")
            }
        }

        return BoardPage(
            index = index,
            rotationDeg = attr(svg,"ub:rotation")?.toIntOrNull() ?: 0,
            template = org.masterboard.nativeapp.model.TemplateKind.entries.firstOrNull { it.name == attr(svg,"ub:template") }
                ?: org.masterboard.nativeapp.model.TemplateKind.NONE,
            templateDateMillis = attr(svg,"ub:date")?.toLongOrNull() ?: System.currentTimeMillis(),
            weekStartsOnSunday = attr(svg,"ub:sunday") == "true",
            background = background,
            backgroundColor = bgColor,
            gridSize = gridSize,
            strokes = strokes,
            shapes = shapes,
            texts = texts,
            comments = comments, stamps = stamps, notes = notes, audios=audioMarks
        )
    }

    private fun attr(attrs: String, name: String): String? =
        Regex("""$name="([^"]*)"""").find(attrs)?.groupValues?.getOrNull(1)

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun unescapeXml(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&gt;", ">")
        .replace("&lt;", "<")
        .replace("&amp;", "&")

    companion object {
        fun drawPageBackground(canvas: Canvas, page: BoardPage, zoom: Float) {
            if (page.template != org.masterboard.nativeapp.model.TemplateKind.NONE) {
                drawTemplate(canvas, page)
                return
            }
            if (page.background == PageBackground.PLAIN) return
            val baseAlpha = (page.gridAlpha.coerceIn(0.1f, 1f) * 255).roundToInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = page.gridColor
                alpha = baseAlpha
                strokeWidth = (1.2f / zoom).coerceAtLeast(0.8f)
                style = Paint.Style.STROKE
            }
            val step = page.gridSize.coerceAtLeast(12f)
            when (page.background) {
                PageBackground.GRID -> {
                    var y = step
                    while (y < page.height) {
                        canvas.drawLine(0f, y, page.width, y, paint)
                        y += step
                    }
                    var x = step
                    while (x < page.width) {
                        canvas.drawLine(x, 0f, x, page.height, paint)
                        x += step
                    }
                    if (page.intermediateLines) {
                        paint.alpha = (baseAlpha * 0.45f).roundToInt()
                        var iy = step / 2f
                        while (iy < page.height) {
                            canvas.drawLine(0f, iy, page.width, iy, paint)
                            iy += step
                        }
                        var ix = step / 2f
                        while (ix < page.width) {
                            canvas.drawLine(ix, 0f, ix, page.height, paint)
                            ix += step
                        }
                    }
                }
                PageBackground.RULED, PageBackground.SEYES -> {
                    var y = step
                    while (y < page.height) {
                        canvas.drawLine(0f, y, page.width, y, paint)
                        y += step
                    }
                    if (page.background == PageBackground.SEYES) {
                        paint.color = 0xFFE57373.toInt()
                        paint.alpha = baseAlpha
                        canvas.drawLine(step * 2.5f, 0f, step * 2.5f, page.height, paint)
                    }
                }
                PageBackground.PLAIN -> Unit
            }
        }

        private fun drawTemplate(canvas: Canvas, page: BoardPage) {
            val darkBg = Color.luminance(page.backgroundColor) < 0.35f
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (darkBg) 0xFF64748B.toInt() else 0xFF94A3B8.toInt()
                strokeWidth = 2f
                style = Paint.Style.STROKE
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (darkBg) 0xFFF1F5F9.toInt() else 0xFF1E293B.toInt()
                textSize = 34f
                isFakeBoldText = true
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (darkBg) 0xFFCBD5E1.toInt() else 0xFF475569.toInt()
                textSize = 20f
                isFakeBoldText = true
            }
            val margin = 70f
            val w = page.width - margin * 2
            val h = page.height - margin * 2
            val date = java.util.Calendar.getInstance().apply { timeInMillis = page.templateDateMillis }
            val spanish = Locale("es","CL")
            val start = if (page.weekStartsOnSunday) 1 else 2
            fun week(): List<String> {
                date.add(java.util.Calendar.DATE, -((date.get(java.util.Calendar.DAY_OF_WEEK) - start + 7) % 7))
                val formatter = SimpleDateFormat("EEE dd/MM", spanish)
                return List(7) { formatter.format(date.time).also { date.add(java.util.Calendar.DATE, 1) } }
            }
            val format = when (page.template) {
                org.masterboard.nativeapp.model.TemplateKind.DAILY_PLANNER -> "EEEE dd/MM/yyyy"
                org.masterboard.nativeapp.model.TemplateKind.MONTHLY_CALENDAR -> "MMMM yyyy"
                org.masterboard.nativeapp.model.TemplateKind.YEAR_PLANNER -> "yyyy"
                else -> null
            }
            val suffix = format?.let { " · " + SimpleDateFormat(it,spanish).format(date.time) }.orEmpty()
            canvas.drawText(page.template.labelEs + suffix, margin, margin - 14f, titlePaint)

            when (page.template) {
                org.masterboard.nativeapp.model.TemplateKind.TODO_LIST,
                org.masterboard.nativeapp.model.TemplateKind.SHOPPING_LIST -> {
                    val rows = 14
                    val rowH = h / rows
                    for (i in 0 until rows) {
                        val y = margin + i * rowH
                        canvas.drawRect(margin + 8f, y + 14f, margin + 34f, y + 40f, linePaint)
                        canvas.drawLine(margin + 50f, y + rowH - 8f, margin + w, y + rowH - 8f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.BULLET_LIST -> {
                    val rows = 14
                    val rowH = h / rows
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = labelPaint.color; style = Paint.Style.FILL }
                    for (i in 0 until rows) {
                        val y = margin + i * rowH
                        canvas.drawCircle(margin + 20f, y + rowH * 0.6f, 6f, dotPaint)
                        canvas.drawLine(margin + 42f, y + rowH - 8f, margin + w, y + rowH - 8f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.DAILY_PLANNER -> {
                    val rowH = h / 14f
                    for (i in 0 until 14) {
                        val y = margin + i * rowH
                        canvas.drawLine(margin, y, margin + w, y, linePaint)
                        canvas.drawText(String.format(Locale.US, "%02d:00", 8 + i), margin + 6f, y + rowH * 0.65f, labelPaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.WEEKLY_CALENDAR -> {
                    val days = week()
                    val colW = w / 7f
                    days.forEachIndexed { c, d ->
                        val x = margin + c * colW
                        canvas.drawRect(x, margin + 10f, x + colW, margin + h, linePaint)
                        canvas.drawText(d, x + 10f, margin + 44f, labelPaint)
                        canvas.drawLine(x, margin + 58f, x + colW, margin + 58f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.WEEKLY_HOURS -> {
                    val days = listOf("Hora") + week()
                    val colW = w / 8f
                    val rowH = (h - 44f) / 12f
                    days.forEachIndexed { c, d ->
                        val x = margin + c * colW
                        canvas.drawText(d, x + 8f, margin + 30f, labelPaint)
                        canvas.drawLine(x, margin, x, margin + h, linePaint)
                    }
                    canvas.drawLine(margin + w, margin, margin + w, margin + h, linePaint)
                    for (r in 0..12) {
                        val y = margin + 44f + r * rowH
                        canvas.drawLine(margin, y, margin + w, y, linePaint)
                        if (r < 12) canvas.drawText(String.format(Locale.US, "%02d:00", 8 + r), margin + 8f, y + rowH * 0.65f, labelPaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.MONTHLY_CALENDAR -> {
                    val days = List(7) { java.text.DateFormatSymbols(spanish).shortWeekdays[(start-1+it)%7+1] }
                    date.set(java.util.Calendar.DAY_OF_MONTH, 1)
                    val offset = (date.get(java.util.Calendar.DAY_OF_WEEK) - start + 7) % 7
                    val colW = w / 7f
                    val rows = (offset + date.getActualMaximum(java.util.Calendar.DAY_OF_MONTH) + 6) / 7
                    val rowH = (h - 44f) / rows
                    for (day in 1..date.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)) {
                        val cell = day - 1 + offset
                        canvas.drawText(day.toString(), margin + cell%7 * colW + 10f,
                            margin + 72f + cell/7 * rowH, labelPaint)
                    }
                    days.forEachIndexed { c, d -> canvas.drawText(d, margin + c * colW + 12f, margin + 30f, labelPaint) }
                    for (r in 0..rows) canvas.drawLine(margin, margin + 44f + r * rowH, margin + w, margin + 44f + r * rowH, linePaint)
                    for (c in 0..7) canvas.drawLine(margin + c * colW, margin + 44f, margin + c * colW, margin + h, linePaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.YEAR_PLANNER -> {
                    val months = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
                    val colW = w / 4f
                    val rowH = h / 3f
                    months.forEachIndexed { idx, m ->
                        val cx = margin + (idx % 4) * colW
                        val cy = margin + (idx / 4) * rowH
                        canvas.drawRect(cx + 6f, cy + 6f, cx + colW - 6f, cy + rowH - 6f, linePaint)
                        canvas.drawText(m, cx + 16f, cy + 36f, labelPaint)
                        canvas.drawLine(cx + 6f, cy + 48f, cx + colW - 6f, cy + 48f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.HABIT_TRACKER -> {
                    val cols = 16
                    val rows = 10
                    val habitW = w * 0.25f
                    val cellW = (w - habitW) / cols
                    val rowH = h / rows
                    canvas.drawText("Hábito", margin + 10f, margin + 34f, labelPaint)
                    for (c in 0..cols) {
                        val x = margin + habitW + c * cellW
                        canvas.drawLine(x, margin, x, margin + h, linePaint)
                        if (c < cols) canvas.drawText("${c + 1}", x + 8f, margin + 34f, labelPaint)
                    }
                    for (r in 0..rows) canvas.drawLine(margin, margin + r * rowH, margin + w, margin + r * rowH, linePaint)
                    canvas.drawLine(margin, margin, margin, margin + h, linePaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.CORNELL_NOTES -> {
                    val cueX = margin + w * 0.28f
                    val sumY = margin + h * 0.78f
                    canvas.drawRect(margin, margin, margin + w, margin + h, linePaint)
                    canvas.drawLine(cueX, margin, cueX, sumY, linePaint)
                    canvas.drawLine(margin, sumY, margin + w, sumY, linePaint)
                    canvas.drawText("Ideas clave", margin + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Apuntes", cueX + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Resumen", margin + 14f, sumY + 34f, labelPaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.MEETING_NOTES,
                org.masterboard.nativeapp.model.TemplateKind.LESSON_PLAN -> {
                    canvas.drawRect(margin, margin, margin + w, margin + h, linePaint)
                    canvas.drawLine(margin, margin + 120f, margin + w, margin + 120f, linePaint)
                    canvas.drawLine(margin, margin + h * 0.72f, margin + w, margin + h * 0.72f, linePaint)
                    canvas.drawText(if (page.template == org.masterboard.nativeapp.model.TemplateKind.MEETING_NOTES) "Fecha / Asistentes / Tema" else "Objetivo / Curso / Fecha", margin + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Desarrollo", margin + 14f, margin + 156f, labelPaint)
                    canvas.drawText(if (page.template == org.masterboard.nativeapp.model.TemplateKind.MEETING_NOTES) "Acuerdos y tareas" else "Evaluación / Cierre", margin + 14f, margin + h * 0.72f + 34f, labelPaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.DOT_GRID -> {
                    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = linePaint.color; style = Paint.Style.FILL }
                    var y = margin
                    while (y <= margin + h) {
                        var x = margin
                        while (x <= margin + w) {
                            canvas.drawCircle(x, y, 2.5f, dotPaint)
                            x += 36f
                        }
                        y += 36f
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.HANDWRITING -> {
                    val dash = Paint(linePaint).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f) }
                    val band = 90f
                    var y = margin + 20f
                    while (y + band < margin + h) {
                        canvas.drawLine(margin, y, margin + w, y, linePaint)
                        canvas.drawLine(margin, y + band * 0.45f, margin + w, y + band * 0.45f, dash)
                        canvas.drawLine(margin, y + band * 0.85f, margin + w, y + band * 0.85f, linePaint)
                        y += band + 24f
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.GRAPH_PAPER -> {
                    val thin = Paint(linePaint).apply { strokeWidth = 0.8f; alpha = 120 }
                    var x = margin
                    var idx = 0
                    while (x <= margin + w) {
                        canvas.drawLine(x, margin, x, margin + h, if (idx % 5 == 0) linePaint else thin)
                        x += 20f; idx++
                    }
                    var y = margin
                    idx = 0
                    while (y <= margin + h) {
                        canvas.drawLine(margin, y, margin + w, y, if (idx % 5 == 0) linePaint else thin)
                        y += 20f; idx++
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.MUSIC_STAFF -> {
                    var y = margin + 20f
                    while (y + 80f < margin + h) {
                        for (l in 0 until 5) canvas.drawLine(margin, y + l * 16f, margin + w, y + l * 16f, linePaint)
                        y += 140f
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.ATTENDANCE,
                org.masterboard.nativeapp.model.TemplateKind.GRADEBOOK -> {
                    val cols = 10
                    val rows = 16
                    val nameW = w * 0.3f
                    val colW = (w - nameW) / cols
                    val rowH = h / rows
                    canvas.drawText("Nombre", margin + 10f, margin + 32f, labelPaint)
                    for (c in 0..cols) {
                        val x = margin + nameW + c * colW
                        canvas.drawLine(x, margin, x, margin + h, linePaint)
                    }
                    for (r in 0..rows) canvas.drawLine(margin, margin + r * rowH, margin + w, margin + r * rowH, linePaint)
                    canvas.drawLine(margin, margin, margin, margin + h, linePaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.TWO_COLUMNS -> {
                    canvas.drawRect(margin, margin, margin + w, margin + h, linePaint)
                    canvas.drawLine(margin + w * 0.5f, margin, margin + w * 0.5f, margin + h, linePaint)
                    canvas.drawLine(margin, margin + 54f, margin + w, margin + 54f, linePaint)
                    canvas.drawText("Columna 1", margin + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Columna 2", margin + w * 0.5f + 14f, margin + 36f, labelPaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.MIND_MAP -> {
                    val cx = margin + w * 0.5f
                    val cy = margin + h * 0.5f
                    canvas.drawOval(cx - 130f, cy - 65f, cx + 130f, cy + 65f, linePaint)
                    canvas.drawText("Idea central", cx - 58f, cy + 8f, labelPaint)
                    val angles = listOf(-145.0, -35.0, 35.0, 145.0, -90.0, 90.0)
                    for (deg in angles) {
                        val rad = Math.toRadians(deg)
                        val sx = cx + 130f * kotlin.math.cos(rad).toFloat()
                        val sy = cy + 65f * kotlin.math.sin(rad).toFloat()
                        val ex = cx + 380f * kotlin.math.cos(rad).toFloat()
                        val ey = cy + 240f * kotlin.math.sin(rad).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, linePaint)
                        canvas.drawOval(ex - 90f, ey - 40f, ex + 90f, ey + 40f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.STORYBOARD -> {
                    val cols = 3
                    val rows = 2
                    val cellW = (w - 40f) / cols
                    val cellH = (h - 30f) / rows
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val x = margin + c * (cellW + 20f)
                            val y = margin + r * (cellH + 30f)
                            canvas.drawRect(x, y, x + cellW, y + cellH * 0.72f, linePaint)
                            canvas.drawLine(x, y + cellH * 0.85f, x + cellW, y + cellH * 0.85f, linePaint)
                            canvas.drawLine(x, y + cellH, x + cellW, y + cellH, linePaint)
                        }
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.NONE -> Unit
            }
        }

        fun drawPageContent(canvas: Canvas, page: BoardPage, showComments: Boolean = true, media: ((Canvas, org.masterboard.nativeapp.model.StampItem) -> Boolean)? = null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            for (stroke in page.strokes) {
                drawStroke(canvas, stroke, paint)
            }
            for (shape in page.shapes) {
                drawShape(canvas, shape)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (t in page.texts) {
                textPaint.color = t.color
                textPaint.textSize = t.fontSizeSp * 1.4f
                val baseTypeface = when (t.fontFamily) {
                    "Serif" -> android.graphics.Typeface.SERIF
                    "Monospace" -> android.graphics.Typeface.MONOSPACE
                    else -> android.graphics.Typeface.SANS_SERIF
                }
                val styleInt = when {
                    t.bold && t.italic -> android.graphics.Typeface.BOLD_ITALIC
                    t.bold -> android.graphics.Typeface.BOLD
                    t.italic -> android.graphics.Typeface.ITALIC
                    else -> android.graphics.Typeface.NORMAL
                }
                textPaint.typeface = android.graphics.Typeface.create(baseTypeface, styleInt)
                if (tableGrid(t, textPaint, canvas) != null) continue
                var curY = t.y
                for (line in t.text.split("\n")) {
                    canvas.drawText(line, t.x, curY, textPaint)
                    curY += textPaint.textSize * 1.25f
                }
            }
            textPaint.typeface = android.graphics.Typeface.DEFAULT
            for (n in page.notes) {
                canvas.save()
                canvas.translate(n.x,n.y)
                val tab = Path().apply {
                    moveTo(7f,1f); lineTo(35f,1f); lineTo(35f,41f)
                    lineTo(21f,30f); lineTo(7f,41f); close()
                }
                val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = n.backgroundColor }
                canvas.drawPath(tab,ink)
                ink.color = if (Color.luminance(n.backgroundColor) < .35f) Color.WHITE else Color.DKGRAY
                ink.style = Paint.Style.STROKE
                ink.strokeWidth = 2f
                canvas.drawPath(tab,ink)
                for (y in 11..20 step 9) canvas.drawLine(12f,y.toFloat(),30f,y.toFloat(),ink)
                canvas.restore()
            }
            for (st in page.stamps) {
                val saved = canvas.save()
                canvas.rotate(st.rotation, st.x, st.y)
                try {
                    if (media?.invoke(canvas,st) == true) continue
                    if (st.imagePath != null && File(st.imagePath).exists()) {
                        val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(st.imagePath) }.getOrNull()
                        if (bmp != null) {
                            val sw = 180f * st.size
                            val sh = sw * (bmp.height.toFloat() / bmp.width.coerceAtLeast(1))
                            canvas.drawBitmap(bmp, null, android.graphics.RectF(st.x - sw / 2f, st.y - sh / 2f, st.x + sw / 2f, st.y + sh / 2f), null)
                            bmp.recycle()
                            continue
                        }
                    }
                    canvas.save()
                    canvas.translate(st.x, st.y)
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.color
                        style = Paint.Style.STROKE
                        strokeWidth = 5f * st.size
                    }
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.color
                        textSize = 30f * st.size
                        isFakeBoldText = true
                    }
                    val tw = tp.measureText(st.label)
                    val padX = 18f * st.size
                    val padY = 14f * st.size
                    canvas.drawRoundRect(-tw * 0.5f - padX, -26f * st.size - padY, tw * 0.5f + padX, padY, 10f, 10f, border)
                    canvas.drawText(st.label, -tw * 0.5f, 0f, tp)
                    canvas.restore()
                } finally {
                    canvas.restoreToCount(saved)
                }
            }
            for (em in page.emojis) {
                textPaint.textSize = em.sizePx
                canvas.drawText(em.emoji, em.x - em.sizePx * 0.4f, em.y + em.sizePx * 0.35f, textPaint)
            }
            if (showComments) {
                for (cm in page.comments) {
                    val bubble = Path().apply {
                        moveTo(-18f,-14f); lineTo(18f,-14f); lineTo(18f,12f)
                        lineTo(-2f,12f); lineTo(-13f,22f); lineTo(-11f,12f); lineTo(-18f,12f); close()
                    }
                    canvas.save()
                    canvas.translate(cm.x,cm.y)
                    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFDB43.toInt() }
                    canvas.drawPath(bubble,ink)
                    ink.color = Color.DKGRAY
                    ink.strokeWidth = 2f
                    ink.style = Paint.Style.STROKE
                    canvas.drawPath(bubble,ink)
                    for (x in -8..8 step 8) canvas.drawCircle(x.toFloat(),0f,1.4f,ink)
                    canvas.restore()
                }
            }
            for (au in page.audios) {
                val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() }
                canvas.drawRoundRect(au.x, au.y, au.x + 170f, au.y + 44f, 22f, 22f, pill)
                textPaint.color = Color.WHITE
                textPaint.textSize = 20f
                canvas.drawText("▶ ${au.label.take(12)}", au.x + 16f, au.y + 29f, textPaint)
            }
            for (at in page.attachments) {
                val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt() }
                canvas.drawRoundRect(at.x, at.y, at.x + 210f, at.y + 42f, 10f, 10f, pill)
                textPaint.color = 0xFF93C5FD.toInt()
                textPaint.textSize = 19f
                canvas.drawText("📎 ${at.title.take(16)}", at.x + 12f, at.y + 28f, textPaint)
            }
        }

        fun drawStroke(canvas: Canvas, stroke: StrokeItem, paint: Paint) {
            if (stroke.points.isEmpty()) return
            paint.color = stroke.color
            paint.alpha = (stroke.alpha * 255).roundToInt().coerceIn(10, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = if (stroke.chiselTip) Paint.Cap.SQUARE else Paint.Cap.ROUND
            val pts = stroke.points
            if (stroke.textHighlight) {
                // One fill for the entire band, including on a reverse drag.
                val half = stroke.width / 2f
                val left = pts.minOf { it.x }
                val right = pts.maxOf { it.x }
                val center = pts.first().y
                paint.style = Paint.Style.FILL
                canvas.drawRect(if (left == right) left - half else left, center - half,
                    if (left == right) right + half else right, center + half, paint)
                return
            }
            val pressure = pts.sumOf { it.pressure.toDouble() }.toFloat() / pts.size
            val width = stroke.width
            paint.strokeWidth = when {
                stroke.isHighlighter -> width
                stroke.style == PenStyle.MARKER -> width * 1.8f * (.8f + pressure * .2f)
                stroke.style == PenStyle.PENCIL -> width * (.3f + pressure * .2f)
                else -> width
            }
            if (stroke.style == PenStyle.PENCIL) {
                paint.alpha = (paint.alpha * (.28f + pressure * .58f)).roundToInt()
            }
            if (pts.size == 1) {
                canvas.drawPoint(pts.first().x, pts.first().y, paint)
                return
            }
            // Sweep the nib once, so overlapping samples do not darken translucent ink.
            val flat = stroke.style == PenStyle.FOUNTAIN || (stroke.chiselTip && stroke.isHighlighter)
            if (flat || stroke.style == PenStyle.CALLIGRAPHY) {
                val angle = Math.toRadians(if (stroke.style == PenStyle.FOUNTAIN) -45.0 else -65.0)
                val outline = Path()
                var force = pts.first().pressure
                var lastX = 0f
                var lastY = 0f
                for ((i,p) in pts.withIndex()) {
                    val prev = pts.getOrNull(i-1) ?: p
                    val next = pts.getOrNull(i+1) ?: p
                    force += (p.pressure-force)*.3f
                    val radius = width * (if (stroke.isHighlighter) .5f else force.coerceIn(.12f,1f))
                    val theta = if(flat) angle else kotlin.math.atan2((next.y-prev.y).toDouble(),(next.x-prev.x).toDouble())+Math.PI/2
                    val dx = kotlin.math.cos(theta).toFloat()*radius
                    val dy = kotlin.math.sin(theta).toFloat()*radius
                    if(i>0) {
                        val sign = if((p.x-prev.x)*dy-(p.y-prev.y)*dx < 0) -1 else 1
                        outline.moveTo(prev.x+sign*lastX,prev.y+sign*lastY)
                        outline.lineTo(p.x+sign*dx,p.y+sign*dy)
                        outline.lineTo(p.x-sign*dx,p.y-sign*dy)
                        outline.lineTo(prev.x-sign*lastX,prev.y-sign*lastY)
                        outline.close()
                    }
                    lastX=dx
                    lastY=dy
                }
                paint.style=Paint.Style.FILL
                canvas.drawPath(outline,paint)
                if(flat && !stroke.isHighlighter) {
                    paint.style=Paint.Style.STROKE
                    paint.strokeWidth=maxOf(.65f,width*.1f)
                    paint.strokeCap=Paint.Cap.BUTT
                    val spine=Path()
                    pts.forEachIndexed { i,p -> if(i==0) spine.moveTo(p.x,p.y) else spine.lineTo(p.x,p.y) }
                    canvas.drawPath(spine,paint)
                }
                return
            }
            val path = Path()
            val first = stroke.points[0]
            path.moveTo(first.x, first.y)
            for (i in 1 until stroke.points.size) {
                val prev = stroke.points[i - 1]
                val curr = stroke.points[i]
                val midX = (prev.x + curr.x) * 0.5f
                val midY = (prev.y + curr.y) * 0.5f
                path.quadTo(prev.x, prev.y, midX, midY)
            }
            val last = stroke.points.last()
            path.lineTo(last.x, last.y)
            canvas.drawPath(path, paint)
            if (stroke.style == PenStyle.PENCIL) {
                val grain = Paint(paint).apply {
                    strokeWidth *= 0.45f
                    pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 3f), 0f)
                }
                canvas.drawPath(path, grain)
            }
        }

        private fun buildShapePath(shape: ShapeItem): Path {
            val l = minOf(shape.startX, shape.endX)
            val t = minOf(shape.startY, shape.endY)
            val r = maxOf(shape.startX, shape.endX)
            val b = maxOf(shape.startY, shape.endY)
            val w = (r - l).coerceAtLeast(1f)
            val h = (b - t).coerceAtLeast(1f)
            val cx = (l + r) * 0.5f
            val cy = (t + b) * 0.5f
            val p = Path()

            fun regularPoly(sides: Int, startDeg: Double = -90.0) {
                for (i in 0 until sides) {
                    val rad = Math.toRadians(startDeg + 360.0 * i / sides)
                    val px = cx + (w * 0.5f) * kotlin.math.cos(rad).toFloat()
                    val py = cy + (h * 0.5f) * kotlin.math.sin(rad).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
            }

            fun starPoly(points: Int) {
                for (i in 0 until points * 2) {
                    val rad = Math.toRadians(-90.0 + 180.0 * i / points)
                    val mult = if (i % 2 == 0) 0.5f else 0.22f
                    val px = cx + w * mult * kotlin.math.cos(rad).toFloat()
                    val py = cy + h * mult * kotlin.math.sin(rad).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
            }

            when (shape.kind) {
                ShapeKind.LINE, ShapeKind.POLYLINE -> {
                    p.moveTo(shape.startX, shape.startY)
                    p.lineTo(shape.endX, shape.endY)
                }
                ShapeKind.ELLIPSE -> p.addOval(l, t, r, b, Path.Direction.CW)
                ShapeKind.RECTANGLE -> p.addRect(l, t, r, b, Path.Direction.CW)
                ShapeKind.PARALLELOGRAM -> {
                    val skew = w * 0.2f
                    p.moveTo(l + skew, t); p.lineTo(r, t); p.lineTo(r - skew, b); p.lineTo(l, b); p.close()
                }
                ShapeKind.TRIANGLE -> {
                    p.moveTo(cx, t); p.lineTo(r, b); p.lineTo(l, b); p.close()
                }
                ShapeKind.RIGHT_TRIANGLE -> {
                    p.moveTo(l, t); p.lineTo(r, b); p.lineTo(l, b); p.close()
                }
                ShapeKind.DIAMOND -> {
                    p.moveTo(cx, t); p.lineTo(r, cy); p.lineTo(cx, b); p.lineTo(l, cy); p.close()
                }
                ShapeKind.PENTAGON -> regularPoly(5)
                ShapeKind.HEXAGON -> regularPoly(6, 0.0)
                ShapeKind.ARROW_RIGHT -> {
                    p.moveTo(l, t + h * 0.28f); p.lineTo(l + w * 0.58f, t + h * 0.28f); p.lineTo(l + w * 0.58f, t)
                    p.lineTo(r, cy); p.lineTo(l + w * 0.58f, b); p.lineTo(l + w * 0.58f, b - h * 0.28f)
                    p.lineTo(l, b - h * 0.28f); p.close()
                }
                ShapeKind.ARROW_LEFT -> {
                    p.moveTo(r, t + h * 0.28f); p.lineTo(l + w * 0.42f, t + h * 0.28f); p.lineTo(l + w * 0.42f, t)
                    p.lineTo(l, cy); p.lineTo(l + w * 0.42f, b); p.lineTo(l + w * 0.42f, b - h * 0.28f)
                    p.lineTo(r, b - h * 0.28f); p.close()
                }
                ShapeKind.ARROW_UP -> {
                    p.moveTo(l + w * 0.28f, b); p.lineTo(l + w * 0.28f, t + h * 0.42f); p.lineTo(l, t + h * 0.42f)
                    p.lineTo(cx, t); p.lineTo(r, t + h * 0.42f); p.lineTo(r - w * 0.28f, t + h * 0.42f)
                    p.lineTo(r - w * 0.28f, b); p.close()
                }
                ShapeKind.ARROW_DOWN -> {
                    p.moveTo(l + w * 0.28f, t); p.lineTo(l + w * 0.28f, b - h * 0.42f); p.lineTo(l, b - h * 0.42f)
                    p.lineTo(cx, b); p.lineTo(r, b - h * 0.42f); p.lineTo(r - w * 0.28f, b - h * 0.42f)
                    p.lineTo(r - w * 0.28f, t); p.close()
                }
                ShapeKind.STAR_4 -> starPoly(4)
                ShapeKind.STAR_5 -> starPoly(5)
                ShapeKind.STAR_6 -> starPoly(6)
                ShapeKind.CALLOUT_RECT -> {
                    val bodyB = t + h * 0.78f
                    p.addRoundRect(l, t, r, bodyB, 14f, 14f, Path.Direction.CW)
                    p.moveTo(l + w * 0.22f, bodyB); p.lineTo(l + w * 0.14f, b); p.lineTo(l + w * 0.40f, bodyB)
                }
                ShapeKind.CALLOUT_OVAL -> {
                    val bodyB = t + h * 0.78f
                    p.addOval(l, t, r, bodyB, Path.Direction.CW)
                    p.moveTo(l + w * 0.25f, bodyB - h * 0.06f); p.lineTo(l + w * 0.12f, b); p.lineTo(l + w * 0.42f, bodyB)
                }
                ShapeKind.CLOUD -> {
                    p.addCircle(l + w * 0.28f, cy + h * 0.08f, minOf(w, h) * 0.28f, Path.Direction.CW)
                    p.addCircle(cx, cy - h * 0.12f, minOf(w, h) * 0.34f, Path.Direction.CW)
                    p.addCircle(r - w * 0.28f, cy + h * 0.08f, minOf(w, h) * 0.28f, Path.Direction.CW)
                    p.addRoundRect(l + w * 0.14f, cy - h * 0.02f, r - w * 0.14f, b - h * 0.12f, 24f, 24f, Path.Direction.CW)
                }
            }
            return p
        }

        private fun drawLineEnding(
            canvas: Canvas,
            tipX: Float,
            tipY: Float,
            angleRad: Double,
            ending: org.masterboard.nativeapp.model.LineEnding,
            strokeWidth: Float,
            strokePaint: Paint
        ) {
            if (ending == org.masterboard.nativeapp.model.LineEnding.NONE) return
            val sz = (strokeWidth * 4.2f).coerceAtLeast(16f)
            val fillPaint = Paint(strokePaint).apply { style = Paint.Style.FILL; pathEffect = null }
            val cleanStroke = Paint(strokePaint).apply { pathEffect = null }
            when (ending) {
                org.masterboard.nativeapp.model.LineEnding.OPEN_ARROW -> {
                    val spread = Math.toRadians(28.0)
                    val x1 = tipX - sz * kotlin.math.cos(angleRad - spread).toFloat()
                    val y1 = tipY - sz * kotlin.math.sin(angleRad - spread).toFloat()
                    val x2 = tipX - sz * kotlin.math.cos(angleRad + spread).toFloat()
                    val y2 = tipY - sz * kotlin.math.sin(angleRad + spread).toFloat()
                    canvas.drawLine(tipX, tipY, x1, y1, cleanStroke)
                    canvas.drawLine(tipX, tipY, x2, y2, cleanStroke)
                }
                org.masterboard.nativeapp.model.LineEnding.CLOSED_ARROW -> {
                    val spread = Math.toRadians(26.0)
                    val path = Path().apply {
                        moveTo(tipX, tipY)
                        lineTo(tipX - sz * kotlin.math.cos(angleRad - spread).toFloat(), tipY - sz * kotlin.math.sin(angleRad - spread).toFloat())
                        lineTo(tipX - sz * kotlin.math.cos(angleRad + spread).toFloat(), tipY - sz * kotlin.math.sin(angleRad + spread).toFloat())
                        close()
                    }
                    canvas.drawPath(path, fillPaint)
                }
                org.masterboard.nativeapp.model.LineEnding.CIRCLE -> {
                    canvas.drawCircle(tipX, tipY, sz * 0.42f, fillPaint)
                }
                org.masterboard.nativeapp.model.LineEnding.SQUARE -> {
                    val r = sz * 0.4f
                    canvas.drawRect(tipX - r, tipY - r, tipX + r, tipY + r, fillPaint)
                }
                org.masterboard.nativeapp.model.LineEnding.DIAMOND -> {
                    val r = sz * 0.5f
                    val path = Path().apply {
                        moveTo(tipX, tipY - r); lineTo(tipX + r, tipY); lineTo(tipX, tipY + r); lineTo(tipX - r, tipY); close()
                    }
                    canvas.drawPath(path, fillPaint)
                }
                org.masterboard.nativeapp.model.LineEnding.NONE -> Unit
            }
        }

        fun drawShape(canvas: Canvas, shape: ShapeItem) {
            val alphaByte = (shape.alpha.coerceIn(0.05f, 1f) * 255).roundToInt()
            val path = buildShapePath(shape)
            val isLineLike = shape.kind == ShapeKind.LINE || shape.kind == ShapeKind.POLYLINE

            if (!isLineLike && shape.fillColor != Color.TRANSPARENT) {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = shape.fillColor
                    alpha = alphaByte
                    style = Paint.Style.FILL
                }
                canvas.drawPath(path, fill)
            }

            val effectiveDash = if (shape.dashStyle != org.masterboard.nativeapp.model.DashStyle.SOLID) shape.dashStyle
            else if (shape.dashed) org.masterboard.nativeapp.model.DashStyle.SHORT_DASH
            else org.masterboard.nativeapp.model.DashStyle.SOLID

            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shape.strokeColor
                alpha = alphaByte
                strokeWidth = shape.strokeWidth
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                pathEffect = when {
                    shape.borderStyle == org.masterboard.nativeapp.model.BorderEdgeStyle.CLOUD && !isLineLike ->
                        android.graphics.DashPathEffect(floatArrayOf(18f, 6f), 0f)
                    effectiveDash == org.masterboard.nativeapp.model.DashStyle.DOTTED ->
                        android.graphics.DashPathEffect(floatArrayOf(3f, 10f), 0f)
                    effectiveDash == org.masterboard.nativeapp.model.DashStyle.SHORT_DASH ->
                        android.graphics.DashPathEffect(floatArrayOf(14f, 10f), 0f)
                    effectiveDash == org.masterboard.nativeapp.model.DashStyle.LONG_DASH ->
                        android.graphics.DashPathEffect(floatArrayOf(28f, 14f), 0f)
                    effectiveDash == org.masterboard.nativeapp.model.DashStyle.DASH_DOT ->
                        android.graphics.DashPathEffect(floatArrayOf(20f, 8f, 4f, 8f), 0f)
                    else -> null
                }
            }

            if (!isLineLike) {
                canvas.drawPath(path, stroke)
            } else {
                val dx = shape.endX - shape.startX
                val dy = shape.endY - shape.startY
                val length = kotlin.math.hypot(dx, dy)
                if (length == 0f) return
                val angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble())
                fun trim(end: org.masterboard.nativeapp.model.LineEnding) = when (end) {
                    org.masterboard.nativeapp.model.LineEnding.CLOSED_ARROW ->
                        minOf(length * .4f, maxOf(16f, shape.strokeWidth * 4.2f) * .75f)
                    org.masterboard.nativeapp.model.LineEnding.OPEN_ARROW -> minOf(length * .4f, shape.strokeWidth * .55f)
                    else -> 0f
                } / length
                val sx = shape.startX + dx * trim(shape.startEnding)
                val sy = shape.startY + dy * trim(shape.startEnding)
                val ex = shape.endX - dx * trim(shape.endEnding)
                val ey = shape.endY - dy * trim(shape.endEnding)
                if (shape.tapered) {
                    val px = -dy / length * shape.strokeWidth * .85f
                    val py = dx / length * shape.strokeWidth * .85f
                    canvas.drawPath(Path().apply {
                        moveTo(sx, sy)
                        lineTo(ex + px, ey + py)
                        lineTo(ex - px, ey - py)
                        close()
                    }, Paint(stroke).apply { style = Paint.Style.FILL; pathEffect = null })
                } else canvas.drawLine(sx, sy, ex, ey, stroke)
                drawLineEnding(canvas, shape.endX, shape.endY, angle, shape.endEnding, shape.strokeWidth, stroke)
                drawLineEnding(canvas, shape.startX, shape.startY, angle + Math.PI, shape.startEnding, shape.strokeWidth, stroke)
            }
        }
    }
}

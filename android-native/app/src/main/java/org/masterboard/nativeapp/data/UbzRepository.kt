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
            val temp = File(target.parentFile, "${target.name}.tmp")

            ZipOutputStream(FileOutputStream(temp)).use { zos ->
                // 1. OpenBoard metadata.rdf
                zos.putNextEntry(ZipEntry("metadata.rdf"))
                zos.write(buildMetadataRdf(doc).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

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

            if (target.exists()) target.delete()
            temp.renameTo(target)
            target
        }
    }

    suspend fun loadDocument(filePath: String): Result<BoardDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            val svgPages = mutableMapOf<Int, String>()
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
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
                    parsePageSvg(i, svg)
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
<svg xmlns="http://www.w3.org/2000/svg" xmlns:ub="http://uniboard.mnemis.com/document" version="1.1" ub:version="4.8.0" viewBox="0 0 ${page.width.roundToInt()} ${page.height.roundToInt()}" ub:dark-background="$darkFlag" ub:crossed-background="$crossedFlag" ub:ruled-background="$ruledFlag" ub:grid-size="${page.gridSize.roundToInt()}" ub:bg-color="$bgHex">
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
                """<polyline points="$pts" fill="none" stroke="$colorHex" stroke-width="${String.format(Locale.US, "%.2f", stroke.width)}" stroke-opacity="${String.format(Locale.US, "%.2f", stroke.alpha)}" stroke-linecap="round" stroke-linejoin="round" ub:pen-style="${stroke.style.name}" ub:highlighter="${stroke.isHighlighter}" />"""
            ).append('\n')
        }

        for (shape in page.shapes) {
            val strokeHex = String.format(Locale.US, "#%06X", 0xFFFFFF and shape.strokeColor)
            val fillHex = if (shape.fillColor == Color.TRANSPARENT) "none" else String.format(Locale.US, "#%06X", 0xFFFFFF and shape.fillColor)
            sb.append(
                """<line x1="${shape.startX}" y1="${shape.startY}" x2="${shape.endX}" y2="${shape.endY}" stroke="$strokeHex" stroke-width="${shape.strokeWidth}" fill="$fillHex" ub:shape-kind="${shape.kind.name}" />"""
            ).append('\n')
        }

        for (t in page.texts) {
            val colorHex = String.format(Locale.US, "#%06X", 0xFFFFFF and t.color)
            sb.append(
                """<text x="${t.x}" y="${t.y}" fill="$colorHex" font-size="${t.fontSizeSp}">${escapeXml(t.text)}</text>"""
            ).append('\n')
        }

        for (n in page.notes) {
            val bg = String.format(Locale.US, "#%06X", 0xFFFFFF and n.backgroundColor)
            sb.append(
                """<text x="${n.x}" y="${n.y}" ub:note="true" ub:note-bg="$bg">${escapeXml(n.text)}</text>"""
            ).append('\n')
        }

        sb.append("</svg>")
        return sb.toString()
    }

    private fun parsePageSvg(index: Int, svg: String): BoardPage {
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
            val pts = ptsRaw.trim().split(Regex("\\s+")).mapNotNull { pair ->
                val parts = pair.split(",")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) StrokePoint(x, y) else null
                } else null
            }
            if (pts.isNotEmpty()) {
                val color = runCatching { Color.parseColor(attr(attrs, "stroke") ?: "#111827") }.getOrDefault(Color.BLACK)
                val width = attr(attrs, "stroke-width")?.toFloatOrNull() ?: 4f
                val alpha = attr(attrs, "stroke-opacity")?.toFloatOrNull() ?: 1f
                val style = runCatching { PenStyle.valueOf(attr(attrs, "ub:pen-style") ?: "BALLPOINT") }.getOrDefault(PenStyle.BALLPOINT)
                val isHl = attr(attrs, "ub:highlighter") == "true"
                strokes += StrokeItem(points = pts, color = color, width = width, alpha = alpha, style = style, isHighlighter = isHl)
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
            shapes += ShapeItem(kind = kind, startX = x1, startY = y1, endX = x2, endY = y2, strokeColor = strokeColor, strokeWidth = width, fillColor = fillColor)
        }

        val texts = mutableListOf<TextItem>()
        val notes = mutableListOf<NoteItem>()
        Regex("""<text\s+([^>]*)>(.*?)</text>""", RegexOption.DOT_MATCHES_ALL).findAll(svg).forEach { m ->
            val attrs = m.groupValues[1]
            val body = unescapeXml(m.groupValues[2])
            val x = attr(attrs, "x")?.toFloatOrNull() ?: 100f
            val y = attr(attrs, "y")?.toFloatOrNull() ?: 100f
            if (attr(attrs, "ub:note") == "true") {
                val bg = runCatching { Color.parseColor(attr(attrs, "ub:note-bg") ?: "#FFF59D") }.getOrDefault(0xFFFFF59D.toInt())
                notes += NoteItem(x = x, y = y, text = body, backgroundColor = bg)
            } else {
                val fill = runCatching { Color.parseColor(attr(attrs, "fill") ?: "#111827") }.getOrDefault(Color.BLACK)
                val fs = attr(attrs, "font-size")?.toFloatOrNull() ?: 22f
                texts += TextItem(x = x, y = y, text = body, color = fill, fontSizeSp = fs)
            }
        }

        return BoardPage(
            index = index,
            background = background,
            backgroundColor = bgColor,
            gridSize = gridSize,
            strokes = strokes,
            shapes = shapes,
            texts = texts,
            notes = notes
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
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = page.gridColor
                strokeWidth = (1.2f / zoom).coerceAtLeast(0.8f)
                style = Paint.Style.STROKE
            }
            val step = page.gridSize.coerceAtLeast(16f)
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
                        paint.alpha = (paint.alpha * 0.45f).roundToInt()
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
                        canvas.drawLine(step * 2.5f, 0f, step * 2.5f, page.height, paint)
                    }
                }
                PageBackground.PLAIN -> Unit
            }
        }

        private fun drawTemplate(canvas: Canvas, page: BoardPage) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF94A3B8.toInt()
                strokeWidth = 2f
                style = Paint.Style.STROKE
            }
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E293B.toInt()
                textSize = 34f
                isFakeBoldText = true
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF475569.toInt()
                textSize = 22f
                isFakeBoldText = true
            }
            val margin = 70f
            val w = page.width - margin * 2
            val h = page.height - margin * 2
            when (page.template) {
                org.masterboard.nativeapp.model.TemplateKind.MONTHLY_CALENDAR -> {
                    canvas.drawText("Calendario mensual", margin, margin - 14f, titlePaint)
                    val days = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
                    val colW = w / 7f
                    val rowH = (h - 44f) / 5f
                    days.forEachIndexed { c, d ->
                        canvas.drawText(d, margin + c * colW + 12f, margin + 30f, labelPaint)
                    }
                    for (r in 0..5) {
                        val y = margin + 44f + r * rowH
                        canvas.drawLine(margin, y, margin + w, y, linePaint)
                    }
                    for (c in 0..7) {
                        val x = margin + c * colW
                        canvas.drawLine(x, margin + 44f, x, margin + h, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.WEEKLY_PLANNER -> {
                    canvas.drawText("Planificador semanal", margin, margin - 14f, titlePaint)
                    val days = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
                    val colW = w / 7f
                    days.forEachIndexed { c, d ->
                        val x = margin + c * colW
                        canvas.drawRect(x, margin + 10f, x + colW, margin + h, linePaint)
                        canvas.drawText(d, x + 10f, margin + 44f, labelPaint)
                        canvas.drawLine(x, margin + 58f, x + colW, margin + 58f, linePaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.DAILY_PLANNER -> {
                    canvas.drawText("Planificador diario", margin, margin - 14f, titlePaint)
                    val rowH = h / 14f
                    for (i in 0 until 14) {
                        val y = margin + i * rowH
                        canvas.drawLine(margin, y, margin + w, y, linePaint)
                        canvas.drawText(String.format(Locale.US, "%02d:00", 8 + i), margin + 6f, y + rowH * 0.65f, labelPaint)
                    }
                }
                org.masterboard.nativeapp.model.TemplateKind.CORNELL_NOTES -> {
                    canvas.drawText("Notas Cornell", margin, margin - 14f, titlePaint)
                    val cueX = margin + w * 0.28f
                    val sumY = margin + h * 0.78f
                    canvas.drawRect(margin, margin, margin + w, margin + h, linePaint)
                    canvas.drawLine(cueX, margin, cueX, sumY, linePaint)
                    canvas.drawLine(margin, sumY, margin + w, sumY, linePaint)
                    canvas.drawText("Ideas clave", margin + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Apuntes", cueX + 14f, margin + 36f, labelPaint)
                    canvas.drawText("Resumen", margin + 14f, sumY + 34f, labelPaint)
                }
                org.masterboard.nativeapp.model.TemplateKind.TODO_LIST -> {
                    canvas.drawText("Lista de tareas", margin, margin - 14f, titlePaint)
                    val rowH = h / 14f
                    for (i in 0 until 14) {
                        val y = margin + i * rowH
                        canvas.drawRect(margin + 8f, y + 14f, margin + 34f, y + 40f, linePaint)
                        canvas.drawLine(margin + 50f, y + rowH - 8f, margin + w, y + rowH - 8f, linePaint)
                    }
                }
                else -> Unit
            }
        }

        fun drawPageContent(canvas: Canvas, page: BoardPage, showComments: Boolean = true) {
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
                textPaint.isFakeBoldText = t.bold
                var curY = t.y
                for (line in t.text.split("\n")) {
                    canvas.drawText(line, t.x, curY, textPaint)
                    curY += textPaint.textSize * 1.25f
                }
            }
            textPaint.isFakeBoldText = false
            for (n in page.notes) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = n.backgroundColor }
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x40000000
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
                val noteW = 240f
                val noteH = 150f
                canvas.drawRoundRect(n.x, n.y, n.x + noteW, n.y + noteH, 12f, 12f, bgPaint)
                canvas.drawRoundRect(n.x, n.y, n.x + noteW, n.y + noteH, 12f, 12f, borderPaint)
                textPaint.color = 0xFF1F2937.toInt()
                textPaint.textSize = 22f
                var cy = n.y + 34f
                for (line in n.text.split("\n").take(4)) {
                    canvas.drawText(line.take(26), n.x + 14f, cy, textPaint)
                    cy += 28f
                }
            }
            for (st in page.stamps) {
                canvas.save()
                canvas.translate(st.x, st.y)
                canvas.rotate(-12f)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.color
                    style = Paint.Style.STROKE
                    strokeWidth = 5f * st.size
                }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.color
                    textSize = 32f * st.size
                    isFakeBoldText = true
                }
                val tw = tp.measureText(st.label)
                val padX = 18f * st.size
                val padY = 14f * st.size
                canvas.drawRoundRect(-tw * 0.5f - padX, -28f * st.size - padY, tw * 0.5f + padX, padY, 10f, 10f, border)
                canvas.drawText(st.label, -tw * 0.5f, 0f, tp)
                canvas.restore()
            }
            for (em in page.emojis) {
                textPaint.textSize = em.sizePx
                canvas.drawText(em.emoji, em.x - em.sizePx * 0.4f, em.y + em.sizePx * 0.35f, textPaint)
            }
            if (showComments) {
                for (cm in page.comments) {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF59E0B.toInt() }
                    canvas.drawCircle(cm.x, cm.y, 18f, bg)
                    textPaint.color = Color.WHITE
                    textPaint.textSize = 20f
                    canvas.drawText("!", cm.x - 4f, cm.y + 7f, textPaint)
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
            paint.strokeWidth = when (stroke.style) {
                PenStyle.MARKER -> stroke.width * 1.8f
                PenStyle.CALLIGRAPHY -> stroke.width * 1.4f
                else -> stroke.width
            }
            paint.strokeCap = if (stroke.style == PenStyle.CALLIGRAPHY || stroke.isHighlighter) {
                Paint.Cap.SQUARE
            } else {
                Paint.Cap.ROUND
            }
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                canvas.drawPoint(p.x, p.y, paint)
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
        }

        fun drawShape(canvas: Canvas, shape: ShapeItem) {
            val left = minOf(shape.startX, shape.endX)
            val top = minOf(shape.startY, shape.endY)
            val right = maxOf(shape.startX, shape.endX)
            val bottom = maxOf(shape.startY, shape.endY)

            if (shape.fillColor != Color.TRANSPARENT) {
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = shape.fillColor
                    style = Paint.Style.FILL
                }
                when (shape.kind) {
                    ShapeKind.RECTANGLE -> canvas.drawRect(left, top, right, bottom, fill)
                    ShapeKind.ELLIPSE -> canvas.drawOval(left, top, right, bottom, fill)
                    ShapeKind.TRIANGLE -> {
                        val tri = Path().apply {
                            moveTo((left + right) * 0.5f, top)
                            lineTo(right, bottom)
                            lineTo(left, bottom)
                            close()
                        }
                        canvas.drawPath(tri, fill)
                    }
                    else -> Unit
                }
            }

            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = shape.strokeColor
                strokeWidth = shape.strokeWidth
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (shape.dashed) {
                    pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f, 10f), 0f)
                }
            }
            when (shape.kind) {
                ShapeKind.RECTANGLE -> canvas.drawRect(left, top, right, bottom, stroke)
                ShapeKind.ELLIPSE -> canvas.drawOval(left, top, right, bottom, stroke)
                ShapeKind.TRIANGLE -> {
                    val tri = Path().apply {
                        moveTo((left + right) * 0.5f, top)
                        lineTo(right, bottom)
                        lineTo(left, bottom)
                        close()
                    }
                    canvas.drawPath(tri, stroke)
                }
                ShapeKind.LINE -> canvas.drawLine(shape.startX, shape.startY, shape.endX, shape.endY, stroke)
                ShapeKind.ARROW -> {
                    canvas.drawLine(shape.startX, shape.startY, shape.endX, shape.endY, stroke)
                    val angle = kotlin.math.atan2(
                        (shape.endY - shape.startY).toDouble(),
                        (shape.endX - shape.startX).toDouble()
                    )
                    val headLen = (shape.strokeWidth * 4.5f).coerceAtLeast(18f)
                    val spread = Math.toRadians(28.0)
                    val ax1 = shape.endX - headLen * kotlin.math.cos(angle - spread).toFloat()
                    val ay1 = shape.endY - headLen * kotlin.math.sin(angle - spread).toFloat()
                    val ax2 = shape.endX - headLen * kotlin.math.cos(angle + spread).toFloat()
                    val ay2 = shape.endY - headLen * kotlin.math.sin(angle + spread).toFloat()
                    canvas.drawLine(shape.endX, shape.endY, ax1, ay1, stroke)
                    canvas.drawLine(shape.endX, shape.endY, ax2, ay2, stroke)
                }
            }
        }
    }
}

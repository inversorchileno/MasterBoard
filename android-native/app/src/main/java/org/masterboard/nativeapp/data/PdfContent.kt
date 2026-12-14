package org.masterboard.nativeapp.data

import android.content.Context
import android.net.Uri
import android.graphics.RectF
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.*
import org.masterboard.nativeapp.model.BoardDocument
import java.text.Normalizer

data class PdfGlyph(val text: String, val bounds: RectF)
data class PdfLine(val text:String, val bounds:RectF, val glyphs:List<PdfGlyph> = emptyList())
data class SearchHit(val index: Int, val snippet: String, val bounds: List<RectF>)
data class PageLink(val index:Int, val title:String)

class PdfContent(private val context: Context, private val uri:Uri) {
    private suspend fun <T> read(block:(PDDocument)->T):T = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        context.contentResolver.openInputStream(uri)!!.use { stream ->
            PDDocument.load(stream).use(block)
        }
    }

    suspend fun lines(index:Int, width:Float, height:Float) = read { doc ->
        val page = doc.getPage(index)
        val rotated = page.rotation % 180 != 0
        val sx = width / (if(rotated) page.cropBox.height else page.cropBox.width)
        val sy = height / (if(rotated) page.cropBox.width else page.cropBox.height)
        val result = mutableListOf<PdfLine>()
        val stripper = object: PDFTextStripper() {
            override fun writeString(text:String, positions:MutableList<TextPosition>) {
                if (positions.isEmpty() || text.isBlank()) return
                val box = RectF(positions.minOf { it.x } * sx, positions.minOf { it.y-it.height } * sy,
                    positions.maxOf { it.x+it.width } * sx, positions.maxOf { it.y + it.height*.25f } * sy)
                val glyphs = positions.map { pos ->
                    PdfGlyph(pos.unicode.orEmpty(), RectF(pos.x*sx, (pos.y-pos.height)*sy,
                        (pos.x+pos.width)*sx, (pos.y+pos.height*.25f)*sy))
                }
                result.add(PdfLine(text,box,glyphs))
            }
        }
        stripper.sortByPosition = true
        stripper.startPage = index+1
        stripper.endPage = index+1
        stripper.getText(doc)
        result
    }

    suspend fun outline(board:BoardDocument) = read { doc ->
        val links = mutableListOf<PageLink>()
        fun walk(parent:PDOutlineNode, depth:Int) {
            if (depth > 32) return
            for (item in parent.children()) {
                val target = runCatching { item.findDestinationPage(doc) }.getOrNull()
                if (target != null) {
                    val pdf = doc.pages.indexOf(target)
                    val i = board.pages.indexOfFirst { it.pdfPageIndex == pdf }
                    if (i >= 0) links.add(PageLink(i,"  ".repeat(depth)+item.title))
                }
                walk(item,depth+1)
            }
        }
        doc.documentCatalog.documentOutline?.let { walk(it,0) }
        links
    }

    suspend fun search(board: BoardDocument, query: String): List<SearchHit> {
        val job = currentCoroutineContext().job
        val key = fold(query.trim()).replace(Regex("\\s+"), " ")
        if (key.isBlank()) return emptyList()
        return read { doc ->
            val results = mutableListOf<SearchHit>()
            val boardPages = board.pages.withIndex().groupBy { it.value.pdfPageIndex }
            val stripper = object : PDFTextStripper() {
                private val words = mutableListOf<List<PdfGlyph>>()

                override fun writeString(text: String, positions: MutableList<TextPosition>) {
                    if (positions.isEmpty() || text.isBlank()) return
                    words.add(positions.map { p ->
                        PdfGlyph(p.unicode.orEmpty(), RectF(p.x, p.y-p.height, p.x+p.width, p.y+p.height*.25f))
                    })
                }

                override fun endPage(page: com.tom_roush.pdfbox.pdmodel.PDPage) {
                    super.endPage(page)
                    job.ensureActive()
                    for ((index, target) in boardPages[currentPageNo-1].orEmpty()) {
                        val rotated = page.rotation % 180 != 0
                        val sx = target.width / (if (rotated) page.cropBox.height else page.cropBox.width)
                        val sy = target.height / (if (rotated) page.cropBox.width else page.cropBox.height)
                        val stream = SearchStream()
                        for (word in words) {
                            stream.append(" ", null)
                            for ((text, box) in word) stream.append(text, box)
                        }
                        stream.find(key) { snippet, boxes ->
                            results.add(SearchHit(index, snippet, boxes.map {
                                RectF(it.left*sx, it.top*sy, it.right*sx, it.bottom*sy)
                            }))
                        }
                    }
                    words.clear()
                }
            }
            stripper.sortByPosition = true
            stripper.writeText(doc, object : java.io.Writer() {
                override fun write(buffer: CharArray, offset: Int, count: Int) {}
                override fun flush() {}
                override fun close() {}
            })
            board.pages.forEachIndexed { index, page ->
                fun annotation(value: String, bounds: RectF) {
                    SearchStream().apply {
                        append(value, bounds)
                        find(key) { snippet, _ -> results.add(SearchHit(index, snippet, listOf(bounds))) }
                    }
                }
                page.texts.forEach { annotation(it.text, org.masterboard.nativeapp.ui.textBounds(it)) }
                page.notes.forEach { annotation(it.text, RectF(it.x, it.y, it.x+48f, it.y+48f)) }
            }
            results.sortedBy { it.index }
        }
    }
}

private val marks = Regex("""\p{M}+""")
private fun fold(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKD)
    .replace(marks, "").lowercase()

// Keep original offsets for snippets and glyphs when a ligature expands or an accent disappears.
private class SearchStream {
    private val original = StringBuilder()
    private val normalized = StringBuilder()
    private val offsets = mutableListOf<Int>()
    private val geometry = mutableListOf<RectF?>()

    fun append(text: String, bounds: RectF?) {
        for (ch in text) {
            val value = if (ch.isWhitespace()) " " else if (ch.code < 128) ch.lowercase() else fold(ch.toString())
            if (value == " " && (normalized.isEmpty() || normalized.last() == ' ')) continue
            repeat(value.length) {
                offsets.add(original.length)
                geometry.add(bounds)
            }
            normalized.append(value)
            original.append(if (value == " ") ' ' else ch)
        }
    }

    fun find(key: String, hit: (String, List<RectF>) -> Unit) {
        val text = normalized.toString()
        var start = text.indexOf(key)
        while (start >= 0) {
            val end = start + key.length
            val from = maxOf(0, offsets[start] - 45)
            val to = minOf(original.length, offsets[end-1] + 46)
            val snippet = (if (from > 0) "…" else "") + original.substring(from, to) +
                (if (to < original.length) "…" else "")
            val boxes = mutableListOf<RectF>()
            for (i in start until end) {
                val box = geometry[i] ?: continue
                val last = boxes.lastOrNull()
                if (last != null && box.centerY() in last.top..last.bottom && box.left >= last.left &&
                    box.left <= last.right + last.height()) last.union(box)
                else boxes.add(RectF(box))
            }
            if (boxes.isNotEmpty()) hit(snippet, boxes)
            start = text.indexOf(key, end)
        }
    }
}

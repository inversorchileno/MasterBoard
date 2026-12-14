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

    suspend fun search(board:BoardDocument, query:String):List<PageLink> {
        val job = currentCoroutineContext().job
        fun clean(s:String) = Normalizer.normalize(s,Normalizer.Form.NFKD)
            .replace(Regex("""\p{M}+|\s+"""),"").lowercase()
        val key = clean(query)
        return read { doc ->
            val pages=mutableMapOf<Int,String>()
            val output=java.io.StringWriter()
            val stripper=object:PDFTextStripper() {
                override fun endPage(page:com.tom_roush.pdfbox.pdmodel.PDPage) {
                    super.endPage(page)
                    job.ensureActive()
                    pages[currentPageNo-1]=output.toString()
                    output.buffer.setLength(0)
                }
            }
            stripper.sortByPosition=true
            stripper.writeText(doc,output)
            board.pages.mapIndexedNotNull { i,p ->
                val text=pages[p.pdfPageIndex].orEmpty()+" "+p.texts.joinToString(" "){it.text}+" "+p.notes.joinToString(" "){it.text}
                if (clean(text).contains(key)) {
                    val start = (text.indexOf(query,ignoreCase=true)-25).coerceAtLeast(0)
                    PageLink(i,text.drop(start).trim().take(110))
                } else null
            }
        }
    }
}

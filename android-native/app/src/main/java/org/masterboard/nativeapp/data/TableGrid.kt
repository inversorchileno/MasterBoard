package org.masterboard.nativeapp.data

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import org.masterboard.nativeapp.model.TextItem

// A monospaced table remains readable as ordinary text in an exported document.
internal fun tableRows(text:String): List<List<String>> {
    if (!text.startsWith("┌") || !text.endsWith("┘")) return emptyList()
    return text.lines().filter { it.startsWith("│") && it.endsWith("│") }.map { line ->
        line.drop(1).dropLast(1).split("│").map { it.trim() }
    }
}

// The same geometry drives rendering, hit testing and proportional resizing.
internal fun tableGrid(item: TextItem, paint: Paint, canvas: Canvas? = null): RectF? {
    val rows = tableRows(item.text)
    if (rows.isEmpty() || rows.any { it.size != rows.first().size }) return null
    val em = paint.textSize
    val x = FloatArray(rows.first().size + 1)
    x[0] = item.x
    for (c in rows.first().indices) {
        x[c+1] = x[c] + em + rows.maxOf { paint.measureText(it[c]) }.coerceAtLeast(em*2.4f)
    }
    val top = item.y - em
    val step = em * 2f
    val box = RectF(item.x, top, x.last(), top + step*rows.size)
    if (canvas != null) {
        val line = Paint(paint).apply { strokeWidth = (em * .055f).coerceAtLeast(1f) }
        x.forEach { canvas.drawLine(it, top, it, box.bottom, line) }
        for (r in 0..rows.size) {
            val y = top + r * step
            canvas.drawLine(item.x, y, box.right, y, line)
            if (r < rows.size) rows[r].forEachIndexed { col, value ->
                canvas.drawText(value, x[col] + em/2, y + step/2 - (paint.ascent()+paint.descent())/2, paint)
            }
        }
    }
    return box
}

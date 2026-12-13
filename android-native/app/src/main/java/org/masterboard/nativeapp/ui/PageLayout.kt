package org.masterboard.nativeapp.ui

import android.graphics.RectF
import org.masterboard.nativeapp.model.*

internal fun layoutPages(pages: List<BoardPage>, flow: PageFlow): List<RectF> {
    val horizontal = flow == PageFlow.HORIZONTAL || flow == PageFlow.HORIZONTAL_PAIRS
    val pairs = flow == PageFlow.VERTICAL_PAIRS || flow == PageFlow.HORIZONTAL_PAIRS
    val gap = 48f
    val result = mutableListOf<RectF>()
    var advance = 0f
    for (group in pages.chunked(if (pairs) 2 else 1)) {
        var across = 0f
        var extent = 0f
        for (page in group) {
            val rotated = page.rotationDeg % 180 != 0
            val w = if (rotated) page.height else page.width
            val h = if (rotated) page.width else page.height
            val x = if (horizontal) advance + across else across
            val y = if (horizontal) 0f else advance
            result += RectF(x,y,x+w,y+h)
            across += w + 6f
            extent = if (horizontal) across - 6f else maxOf(extent,h)
        }
        advance += extent + gap
    }
    return result
}

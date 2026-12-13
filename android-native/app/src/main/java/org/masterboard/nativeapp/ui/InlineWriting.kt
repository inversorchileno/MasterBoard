package org.masterboard.nativeapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import org.masterboard.nativeapp.model.TextItem

@Composable
internal fun InlineWriting(view: GpuBoardView, item: TextItem, zoom: Float, onEdit: (String) -> Unit) {
    val cursor = remember(item.id) { FocusRequester() }
    val pos = view.pageToScreen(item.x,item.y)
    val px = item.fontSizeSp * 1.4f * zoom
    val fg = Color(if (view.darkCanvasMode) item.color xor 0x00FFFFFF else item.color)
    val style = TextStyle(
        color = fg, fontSize = with(LocalDensity.current) { px.toSp() },
        lineHeight = with(LocalDensity.current) { (px*1.25f).toSp() },
        fontFamily = when(item.fontFamily) {
            "Serif" -> FontFamily.Serif
            "Monospace" -> FontFamily.Monospace
            else -> FontFamily.SansSerif
        },
        fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal
    )
    BasicTextField(value=item.text,onValueChange=onEdit, textStyle=style, cursorBrush=SolidColor(fg),
        modifier=Modifier.offset { IntOffset(pos.x.toInt(), (pos.y-px).toInt()) }
            .widthIn(min=32.dp).focusRequester(cursor))
    LaunchedEffect(cursor) { cursor.requestFocus() }
}

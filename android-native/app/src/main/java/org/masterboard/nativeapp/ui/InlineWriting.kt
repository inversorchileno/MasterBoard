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
    var content by remember(item.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(item.text,androidx.compose.ui.text.TextRange(item.text.length))) }
    LaunchedEffect(item.text) {
        if(item.text!=content.text) content=androidx.compose.ui.text.input.TextFieldValue(item.text,androidx.compose.ui.text.TextRange(item.text.length))
    }
    BasicTextField(value=content,onValueChange={ next ->
        var value=next
        if(next.text==content.text+"\n") {
            val line=content.text.substringAfterLast('\n')
            val prefix=Regex("""^(☐ |☑ |• |[0-9]+\. )""").find(line)?.value
            if(prefix!=null) {
                val number=prefix.substringBefore('.').toIntOrNull()
                val text=if(line==prefix) content.text.dropLast(prefix.length) else next.text+
                    (if(number!=null) "${number+1}. " else prefix.replace("☑","☐"))
                value=androidx.compose.ui.text.input.TextFieldValue(text,androidx.compose.ui.text.TextRange(text.length))
            }
        }
        if(value.text!=content.text) onEdit(value.text)
        content=value
    }, textStyle=style, cursorBrush=SolidColor(fg),
        modifier=Modifier.offset { IntOffset(pos.x.toInt(), (pos.y-px).toInt()) }
            .widthIn(min=32.dp).focusRequester(cursor))
    LaunchedEffect(cursor) { cursor.requestFocus() }
}

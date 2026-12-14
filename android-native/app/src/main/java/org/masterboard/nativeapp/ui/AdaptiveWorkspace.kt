package org.masterboard.nativeapp.ui

import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.masterboard.nativeapp.R
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.ToolKind

internal enum class WorkspaceLayout(val phone: Boolean) {
    TABLET_WIDE(false), TABLET_TALL(false), PHONE_WIDE(true), PHONE_TALL(true);

    companion object {
        // Use the window before IME insets. Opening the keyboard must not move the tools.
        fun forWindow(width: Int, height: Int): WorkspaceLayout {
            val tablet = minOf(width, height) >= 600
            return when {
                tablet && width > height -> TABLET_WIDE
                tablet -> TABLET_TALL
                width > height -> PHONE_WIDE
                else -> PHONE_TALL
            }
        }
    }
}

internal class PageActions(
    val undoEnabled: Boolean,
    val redoEnabled: Boolean,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onAddPage: () -> Unit,
    val onDeletePage: () -> Unit,
    val onPrevPage: () -> Unit,
    val onNextPage: () -> Unit,
    val onRotateLeft: () -> Unit,
    val onRotateRight: () -> Unit,
    val onToggleTemplateStyle: () -> Unit,
    val onClearAll: () -> Unit,
    val onClearAnnotations: () -> Unit,
    val onClearBackground: () -> Unit
)

@Composable
private fun ImageButton(res: Int, label: String, enabled: Boolean, action: () -> Unit) {
    IconButton(onClick = action, enabled = enabled) {
        Image(painterResource(res), label, Modifier.size(24.dp), alpha = if (enabled) 1f else .35f)
    }
}

@Composable
internal fun CompactHeader(
    layout: WorkspaceLayout, colors: WorkspaceColors, docs: List<BoardDocument>, index: Int,
    pages: PageActions, onMenu: () -> Unit, onSelect: (Int) -> Unit, onClose: (Int) -> Unit,
    onNew: () -> Unit, commands: List<Pair<String, () -> Unit>>
) {
    val doc = docs.getOrElse(index) { docs.first() }
    var menu by remember { mutableStateOf(false) }
    var documents by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().background(colors.bar), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, "Menú", tint = colors.text) }
        Box(Modifier.weight(1f)) {
            Text(doc.name + (if (doc.isModified) " *" else "") + " ▾",
                modifier = Modifier.fillMaxWidth().clickable { documents = true }.padding(vertical = 12.dp),
                color = colors.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DropdownMenu(expanded = documents, onDismissRequest = { documents = false }) {
                docs.forEachIndexed { i, item ->
                    DropdownMenuItem(
                        text = { Text((if (index == i) "✓ " else "") + item.name + if (item.isModified) " *" else "") },
                        trailingIcon = {
                            if (docs.size > 1) IconButton(onClick = { documents = false; onClose(i) }) {
                                Icon(Icons.Default.Close, "Cerrar " + item.name)
                            }
                        },
                        onClick = { documents = false; onSelect(i) }
                    )
                }
                DropdownMenuItem(text = { Text("+ Nueva pizarra") }, onClick = { documents = false; onNew() })
            }
        }
        ImageButton(R.drawable.ic_tb_undo, "Deshacer", pages.undoEnabled, pages.onUndo)
        ImageButton(R.drawable.ic_tb_redo, "Rehacer", pages.redoEnabled, pages.onRedo)
        if (layout != WorkspaceLayout.PHONE_TALL) PageNavigator(doc, pages, colors)
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más opciones", tint = colors.text) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                commands.forEach { (label, action) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; action() })
                }
            }
        }
    }
}

@Composable
internal fun PageNavigator(doc: BoardDocument, pages: PageActions, colors: WorkspaceColors) {
    var expanded by remember(doc.id) { mutableStateOf(false) }
    val count = doc.pages.size
    Row(Modifier.clip(RoundedCornerShape(24.dp)).background(colors.tile),
        verticalAlignment = Alignment.CenterVertically) {
        ImageButton(R.drawable.ic_tb_prev_page, "Anterior", doc.currentPageIndex > 0, pages.onPrevPage)
        Box(Modifier.heightIn(min = 48.dp).clickable(onClickLabel = "Opciones de página") { expanded = true }
            .padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text("${doc.currentPageIndex + 1} / $count", color = colors.text, fontSize = 13.sp,
                maxLines = 1, fontWeight = FontWeight.Bold)
        }
        ImageButton(R.drawable.ic_tb_next_page, "Siguiente", doc.currentPageIndex < count - 1, pages.onNextPage)
    }
    if (expanded) PagePanel(doc, pages, colors) { expanded = false }
}

@Composable
private fun PagePanel(doc: BoardDocument, pages: PageActions, colors: WorkspaceColors, close: () -> Unit) {
    var clearing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.matchParentSize().clickable(onClick = close))
            Surface(Modifier.widthIn(max = 500.dp).fillMaxWidth(), color = colors.panel,
                contentColor = colors.text, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
                Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Página ${doc.currentPageIndex + 1} de ${doc.pages.size}", Modifier.weight(1f),
                            fontWeight = FontWeight.Bold)
                        IconButton(onClick = close) { Icon(Icons.Default.Close, "Cerrar") }
                    }
                    when {
                        deleting -> {
                            Text("¿Borrar esta página?")
                            Row {
                                TextButton(onClick = { close(); pages.onDeletePage() }) { Text("Borrar") }
                                TextButton(onClick = { deleting = false }) { Text("Cancelar") }
                            }
                        }
                        clearing -> {
                            listOf("Limpiar página completa" to pages.onClearAll,
                                "Borrar solo anotaciones" to pages.onClearAnnotations,
                                "Borrar fondo / plantilla" to pages.onClearBackground).forEach { (label, action) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = { close(); action() })
                            }
                        }
                        else -> {
                            Row {
                                PageTile(R.drawable.ic_tb_add_page, "Agregar") { close(); pages.onAddPage() }
                                PageTile(R.drawable.ic_tb_delete_page, "Borrar", doc.pages.size > 1) { deleting = true }
                                PageTile(R.drawable.ic_tb_bg, "Plantilla") { close(); pages.onToggleTemplateStyle() }
                            }
                            Row {
                                PageTile(R.drawable.ic_tb_rotate_left, "Girar izq.") { close(); pages.onRotateLeft() }
                                PageTile(R.drawable.ic_tb_rotate_right, "Girar der.") { close(); pages.onRotateRight() }
                                PageTile(R.drawable.ic_tb_clear, "Limpiar", hold = { clearing = true }) { close(); pages.onClearAll() }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun RowScope.PageTile(icon: Int, label: String, enabled: Boolean = true, hold: (() -> Unit)? = null, click: () -> Unit) {
    Column(Modifier.weight(1f).combinedClickable(enabled = enabled, onLongClick = hold, onClick = click).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(icon), null, Modifier.size(26.dp), alpha = if (enabled) 1f else .35f)
        Text(label, fontSize = 13.sp, color = LocalContentColor.current.copy(alpha = if (enabled) 1f else .5f))
    }
}

@Composable
internal fun PhoneTools(
    vertical: Boolean, visible: List<ToolKind>, active: ToolKind, noteColor: Int, background: Color,
    icon: (ToolKind) -> Int, select: (ToolKind) -> Unit, more: () -> Unit
) {
    val moreColor = if (background.luminance() > .5f) Color.Black else Color.White
    val strip = if (vertical) Modifier.fillMaxHeight().width(52.dp) else Modifier.fillMaxWidth().height(52.dp)
    BoxWithConstraints(strip.background(background), contentAlignment = Alignment.Center) {
        val space = if (vertical) maxHeight else maxWidth
        val slots = ((space / 48.dp).toInt() - 1).coerceIn(1, 5)
        val favorites = listOf(ToolKind.SELECTOR, ToolKind.PEN, ToolKind.HIGHLIGHT, ToolKind.ERASER, ToolKind.TEXT)
        val tools = (favorites.filter { it in visible } + visible).distinct().take(slots).toMutableList()
        // A tool picked in Más must stay reachable for the second tap, even if hidden in the main palette.
        if (active !in tools) {
            if (tools.size == slots) tools.removeAt(tools.lastIndex)
            tools.add(active)
        }
        val buttons: @Composable () -> Unit = {
            tools.forEach { tool ->
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    PaletteToolTile(noteColor, icon(tool), tool.labelEs, tool == active) { select(tool) }
                }
            }
            IconButton(onClick = more) { Icon(Icons.Default.MoreVert, "Más herramientas", tint = moreColor) }
        }
        if (vertical) {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { buttons() }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) { buttons() }
        }
    }
}

// Keep both AndroidViews at stable positions in the composition when the split changes.
@Composable
internal fun BoardAndWeb(
    modifier: Modifier, below: Boolean, panelWidth: Dp,
    panel: @Composable (Modifier) -> Unit,
    content: @Composable RowScope.() -> Unit
) {
    BoxWithConstraints(modifier) {
        val bottom = if (below && panelWidth > 0.dp) maxHeight * .55f else 0.dp
        val end = if (below) 0.dp else panelWidth
        Row(Modifier.fillMaxSize().padding(end = end, bottom = bottom), content = content)
        if (panelWidth > 0.dp) {
            val size = if (below) Modifier.fillMaxWidth().height(bottom) else Modifier.width(end).fillMaxHeight()
            panel(Modifier.align(Alignment.BottomEnd).then(size))
        }
    }
}

package org.masterboard.nativeapp.ui

import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import org.masterboard.nativeapp.model.AppThemeMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.masterboard.nativeapp.R
import org.masterboard.nativeapp.model.AttachmentKind
import org.masterboard.nativeapp.model.BarEdge
import org.masterboard.nativeapp.model.BarStyleConfig
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.ReadingTone
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.ToolKind

internal fun paletteIcon(tool: ToolKind, spotlight: SpotlightMode, attachment: AttachmentKind): Int = when {
    tool == ToolKind.SPOTLIGHT && spotlight == SpotlightMode.MAGNIFIER -> R.drawable.ic_tool_magnifier
    tool == ToolKind.ATTACHMENT && attachment == AttachmentKind.HYPERLINK -> R.drawable.ic_tool_hyperlink
    else -> toolDrawableRes(tool)
}

@Composable
fun FloatingStylusPalette(
    noteColor:Int,
    barStyle: BarStyleConfig,
    barCornerDp: Dp,
    barInnerColor: Color,
    barOuterColor: Color,
    collapsed: Boolean,
    onCollapsedChange: (Boolean) -> Unit,
    visibleTools: List<ToolKind>,
    activeTool: ToolKind,
    spotlightMode: SpotlightMode,
    attachmentKind: AttachmentKind,
    onSelectTool: (ToolKind) -> Unit
) {
    val isHorizontalBar = barStyle.edge == BarEdge.TOP || barStyle.edge == BarEdge.BOTTOM
    if (barStyle.autoHide && collapsed) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(barInnerColor)
                .border(1.5.dp, barOuterColor, RoundedCornerShape(12.dp))
                .clickable { onCollapsedChange(false) }
                .padding(horizontal = 10.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                when (barStyle.edge) {
                    BarEdge.RIGHT -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
                    BarEdge.LEFT -> Icons.AutoMirrored.Filled.KeyboardArrowRight
                    BarEdge.TOP -> Icons.Default.KeyboardArrowDown
                    BarEdge.BOTTOM -> Icons.Default.KeyboardArrowUp
                },
                contentDescription = "Mostrar barra", tint = Color.White, modifier = Modifier.size(20.dp)
            )
        }
    } else {
        val barModifier = Modifier
            .clip(RoundedCornerShape(barCornerDp))
            .background(barInnerColor)
            .border(1.5.dp, barOuterColor, RoundedCornerShape(barCornerDp))
            .padding(5.dp)

        if (isHorizontalBar) {
            Row(
                modifier = barModifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visibleTools.forEach { tool ->
                    PaletteToolTile(noteColor,paletteIcon(tool, spotlightMode, attachmentKind), tool.labelEs, activeTool == tool) {
                        onSelectTool(tool)
                    }
                }
                if (barStyle.autoHide) {
                    IconButton(onClick = { onCollapsedChange(true) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Ocultar", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else {
            Column(
                modifier = barModifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                visibleTools.forEach { tool ->
                    PaletteToolTile(noteColor,paletteIcon(tool, spotlightMode, attachmentKind), tool.labelEs, activeTool == tool) {
                        onSelectTool(tool)
                    }
                }
                if (barStyle.autoHide) {
                    IconButton(onClick = { onCollapsedChange(true) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Ocultar", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun PaletteToolTile(noteColor:Int,drawableRes: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) Color(0xFF93C5FD) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if(drawableRes==R.drawable.ic_note_ribbon) {
            androidx.compose.foundation.Canvas(Modifier.size(36.dp)) {
                val path=androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width*.28f,size.height*.14f)
                    lineTo(size.width*.7f,size.height*.14f)
                    lineTo(size.width*.7f,size.height*.82f)
                    lineTo(size.width*.49f,size.height*.65f)
                    lineTo(size.width*.28f,size.height*.82f)
                    close()
                }
                drawPath(path,androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(Color.White,Color(noteColor),Color(noteColor),Color.Black)))
                for(f in listOf(.29f,.41f)) drawLine(Color.White,androidx.compose.ui.geometry.Offset(size.width*.37f,size.height*f),
                    androidx.compose.ui.geometry.Offset(size.width*.59f,size.height*f),size.width*.05f)
            }
        } else Image(painter = painterResource(drawableRes), contentDescription = label, modifier = Modifier.size(30.dp))
    }
}

@Composable
fun FloatingReadingBarOverlay(
    barCornerDp: Dp,
    barInnerColor: Color,
    barOuterColor: Color,
    pageIndex: Int,
    pageCount: Int,
    isSpeaking: Boolean,
    activeTool: ToolKind,
    penColor: Int,
    readingTone: ReadingTone,
    highlightPopupOpen: Boolean,
    optValues: ToolOptionsValues,
    optCallbacks: ToolOptionsCallbacks,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onVoiceSettings: () -> Unit,
    paused: Boolean,
    onToggleSpeak: () -> Unit,
    onToggleHighlight: () -> Unit,
    onToggleHighlightPopup: () -> Unit,
    onCycleTone: () -> Unit,
    onExitReading: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (highlightPopupOpen) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xF520242B))
                    .border(1.dp, Color(0xFF475569), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                MasterToolOptionsBody(tool = ToolKind.HIGHLIGHT, v = optValues, cb = optCallbacks, isPopup = true, fg = Color.White)
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(barCornerDp))
                .background(barInnerColor)
                .border(1.5.dp, barOuterColor, RoundedCornerShape(barCornerDp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("◀", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onPrevPage))
            Text("${pageIndex + 1} / $pageCount", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("▶", color = Color.White, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onNextPage))

            Box(Modifier.width(1.dp).height(24.dp).background(Color(0xFF475569)))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSpeaking) Color(0xFFDC2626) else Color(0xFF2F5FA8))
                    .clickable(onClick = onToggleSpeak)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(if (isSpeaking) "Pausar" else if (paused) "Reanudar" else "Leer en voz alta", color = Color.White, fontSize = 12.sp)
            }
            Text("Voz y velocidad", Modifier.clickable(onClick = onVoiceSettings).padding(5.dp), color = Color.White, fontSize = 12.sp)

            Box(Modifier.width(1.dp).height(24.dp).background(Color(0xFF475569)))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (activeTool == ToolKind.HIGHLIGHT) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                    .clickable(onClick = onToggleHighlight)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(painter = painterResource(R.drawable.ic_tool_highlight), contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Resaltar", color = Color.White, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2C323D))
                    .clickable(onClick = onToggleHighlightPopup)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) { Text("▾", color = Color(penColor), fontSize = 14.sp, fontWeight = FontWeight.Bold) }

            Box(Modifier.width(1.dp).height(24.dp).background(Color(0xFF475569)))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2C323D))
                    .clickable(onClick = onCycleTone)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) { Text("Tono: ${readingTone.labelEs}", color = Color.White, fontSize = 12.sp) }

            Box(Modifier.width(1.dp).height(24.dp).background(Color(0xFF475569)))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFDC2626))
                    .clickable(onClick = onExitReading)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) { Text("Salir", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

data class WorkspaceColors(
    val bar: Color,
    val panel: Color,
    val tile: Color,
    val text: Color,
    val isLight: Boolean = false
)

@Composable
fun workspaceColors(mode: AppThemeMode): WorkspaceColors {
    val light = when (mode) {
        AppThemeMode.SYSTEM -> !androidx.compose.foundation.isSystemInDarkTheme()
        AppThemeMode.LIGHT -> true
        AppThemeMode.DARK, AppThemeMode.GRAY -> false
    }
    return when {
        mode == AppThemeMode.GRAY -> WorkspaceColors(Color(0xFF555555), Color(0xFF494949), Color(0xFF656565), Color.White)
        light -> WorkspaceColors(Color(0xFFE8ECF2), Color(0xFFF4F6F9), Color.White, Color(0xFF111827), isLight = true)
        else -> WorkspaceColors(Color(0xFF323232), Color(0xFF20242B), Color(0xFF323842), Color(0xFFF1F5F9))
    }
}

@Composable
fun MasterBoardMainMenuOverlay(
    colors: WorkspaceColors,
    menuCategory: String,
    onSelectCategory: (String) -> Unit,
    showCustomizeVisibility: Boolean,
    onShowCustomizeVisibility: (Boolean) -> Unit,
    toolOrder: List<ToolKind>,
    hiddenTools: Set<ToolKind>,
    activeTool: ToolKind,
    onToggleToolVisibility: (ToolKind, Boolean) -> Unit,
    onSelectTool: (ToolKind) -> Unit,
    inicioCards: List<Pair<String, () -> Unit>>,
    edicionCards: List<Pair<String, () -> Unit>>,
    personalizacionCards: List<Pair<String, () -> Unit>>,
    acercaCards: List<Pair<String, () -> Unit>>,
    onClose: () -> Unit
) {
    val accentBlue = Color(0xFF2F5FA8)
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color(0x88000000)).clickable(onClick = onClose)) {
        val narrow = maxWidth < 560.dp
        val categories = listOf("Inicio", "Edición", "Herramientas", "Personalización", "Acerca")
        Row(
            modifier = Modifier
                .padding(top = 48.dp, start = 8.dp)
                .width(690.dp)
                .height(510.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panel)
                .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(14.dp))
                .clickable(enabled = false) {}
        ) {
            if (!narrow) Column(
                modifier = Modifier.width(175.dp).fillMaxHeight().background(colors.bar)
                    .verticalScroll(rememberScrollState()).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    Image(painter = painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Master Board", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                categories.forEach { cat ->
                    val sel = menuCategory == cat
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) accentBlue else Color.Transparent)
                            .clickable { onSelectCategory(cat); onShowCustomizeVisibility(false) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(cat, color = if (sel) Color.White else colors.text, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showCustomizeVisibility) "Personalización · Pizarra / PDF" else menuCategory,
                        modifier = Modifier.weight(1f), color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFDC2626)).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
                if (narrow) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        categories.forEach { cat ->
                            val selected = cat == menuCategory
                            Text(cat, color = if (selected) Color.White else colors.text, fontSize = 13.sp,
                                modifier = Modifier.background(if (selected) accentBlue else colors.tile, RoundedCornerShape(8.dp))
                                    .clickable { onSelectCategory(cat); onShowCustomizeVisibility(false) }
                                    .padding(10.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                when {
                    menuCategory == "Personalización" && showCustomizeVisibility -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(184.dp),
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(toolOrder) { tool ->
                                val isVis = tool !in hiddenTools
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isVis) colors.tile else colors.panel)
                                        .clickable { onToggleToolVisibility(tool, !isVis) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = isVis, onCheckedChange = { c -> onToggleToolVisibility(tool, c) })
                                    Image(painter = painterResource(toolDrawableRes(tool)), contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tool.labelEs, color = colors.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        TextButton(onClick = { onShowCustomizeVisibility(false) }) { Text("← Volver a Personalización", color = colors.text) }
                    }
                    menuCategory == "Inicio" -> TwoColCards(colors, inicioCards)
                    menuCategory == "Edición" -> TwoColCards(colors, edicionCards)
                    menuCategory == "Herramientas" -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(184.dp),
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(toolOrder) { tool ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (activeTool == tool) accentBlue else colors.tile)
                                        .clickable { onClose(); onSelectTool(tool) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(painter = painterResource(toolDrawableRes(tool)), contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(tool.labelEs, color = if (activeTool == tool) Color.White else colors.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    menuCategory == "Personalización" -> TwoColCards(colors, personalizacionCards)
                    menuCategory == "Acerca" -> TwoColCards(colors, acercaCards)
                }
            }
        }
    }
}

@Composable
private fun TwoColCards(colors: WorkspaceColors, items: List<Pair<String, () -> Unit>>) {
    LazyVerticalGrid(columns = GridCells.Adaptive(184.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { (label, action) ->
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(10.dp))
                    .background(colors.tile).border(1.dp, Color(0xFF3E4654), RoundedCornerShape(10.dp))
                    .clickable(onClick = action).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
             ) {
                val icon=when(label.removePrefix("✓ ").substringBefore(" ")) {
                    "Volver" -> R.drawable.ic_menu_home
                    "Nueva" -> R.drawable.ic_menu_newdocument
                    "Abrir" -> R.drawable.ic_menu_open
                    "Guardar" -> if(label.contains("ubz")) R.drawable.ic_menu_save else R.drawable.ic_menu_export
                    "Exportar" -> R.drawable.ic_menu_pdf
                    "Tamaño" -> R.drawable.ic_tb_page_size
                    "Reglas" -> R.drawable.ic_tool_measure
                    "Deshacer" -> R.drawable.ic_tb_undo
                    "Rehacer" -> R.drawable.ic_tb_redo
                    "Suspender","Modo" -> R.drawable.ic_menu_hide
                    "Estilo" -> if(label.contains("barra")) R.drawable.ic_menu_color else R.drawable.ic_tb_bg
                    "Limpiar" -> R.drawable.ic_tb_clear
                    "Pizarra" -> R.drawable.ic_menu_tools
                    "Mover" -> R.drawable.ic_tool_hand
                    "Dirección:" -> R.drawable.ic_menu_display
                    "Preferencias" -> R.drawable.ic_menu_settings
                    "Atajos" -> R.drawable.ic_tb_keyboard
                    "Master" -> R.drawable.ic_tb_github
                    "Actualizar" -> R.drawable.ic_menu_softwareupdate
                    else -> R.drawable.ic_launcher
                }
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    Image(painterResource(icon),null,Modifier.size(28.dp))
                    Text(label, color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
internal fun WorkspaceTopBars(
    layout: WorkspaceLayout,
    pages: PageActions,
    onFit: () -> Unit,
    colors: WorkspaceColors,
    darkCanvas: Boolean,
    appMode: org.masterboard.nativeapp.model.AppMode,
    docs: List<org.masterboard.nativeapp.model.BoardDocument>,
    activeDocIdx: Int,
    statusNotice: String?,
    penOnly: Boolean,
    canvasLocked: Boolean,
    toolbarHidden: Boolean,
    showPdfOutline: Boolean,
    noIndex:Boolean,
    showPdfSearch: Boolean,
    onToggleMainMenu: () -> Unit,
    onSelectMode: (org.masterboard.nativeapp.model.AppMode) -> Unit,
    onSave: () -> Unit,
    onToggleDark: () -> Unit,
    onTogglePenOnly: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleOutline: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleToolbarHidden: () -> Unit,
    onSelectDoc: (Int) -> Unit,
    onCloseDoc: (Int) -> Unit,
    onNewBoard: () -> Unit,

) {
    val activeDoc = docs.getOrElse(activeDocIdx) { docs.first() }
    if (layout != WorkspaceLayout.TABLET_WIDE) {
        val commands = buildList<Pair<String, () -> Unit>> {
            add("Guardar" to onSave)
            add("Ajustar a pantalla" to onFit)
            add("Pizarra" to { onSelectMode(org.masterboard.nativeapp.model.AppMode.BOARD) })
            add("Doble pizarra" to { onSelectMode(org.masterboard.nativeapp.model.AppMode.DUAL_BOARD) })
            add("Lectura" to { onSelectMode(org.masterboard.nativeapp.model.AppMode.READING) })
            if (activeDoc.isPdf) {
                add("Buscar en PDF" to onToggleSearch)
                add((if (noIndex) "Índice · No disponible en este PDF" else "Índice") to onToggleOutline)
            }
            add((if (canvasLocked) "Desbloquear" else "Bloquear") to onToggleLock)
            add((if (penOnly) "Permitir el dedo" else "Solo lápiz") to onTogglePenOnly)
            add((if (darkCanvas) "Lienzo claro" else "Lienzo oscuro") to onToggleDark)
            add((if (toolbarHidden) "Mostrar herramientas" else "Ocultar herramientas") to onToggleToolbarHidden)
        }
        CompactHeader(layout, colors, docs, activeDocIdx, pages, onToggleMainMenu, onSelectDoc,
            onCloseDoc, onNewBoard, commands)
        return
    }
    val topBarBg = colors.bar
    val optionsBarBg = colors.panel
    val chromeFg = colors.text
    val accentBlue = Color(0xFF2F5FA8)

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1. Fixed Top Menu Bar (#323232)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .horizontalScroll(rememberScrollState())
                .background(topBarBg)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF3E4652))
                    .clickable(onClick = onToggleMainMenu)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("☰", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Menú", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            TopModeBtn(R.drawable.ic_tb_board, "Pizarra", appMode == org.masterboard.nativeapp.model.AppMode.BOARD, chromeFg) {
                onSelectMode(org.masterboard.nativeapp.model.AppMode.BOARD)
            }
            TopModeBtn(R.drawable.ic_tb_dual_board, "Doble", appMode == org.masterboard.nativeapp.model.AppMode.DUAL_BOARD, chromeFg) {
                onSelectMode(org.masterboard.nativeapp.model.AppMode.DUAL_BOARD)
            }
            TopModeBtn(R.drawable.ic_tb_reading, "Lectura", false, chromeFg) {
                onSelectMode(org.masterboard.nativeapp.model.AppMode.READING)
            }

            Spacer(Modifier.weight(1f))

            if (statusNotice != null) {
                Text(statusNotice, color = if (colors.isLight) Color(0xFF146535) else Color(0xFF8FE3A0), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(end = 6.dp))
            }

            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(7.dp)).clickable(onClick = onSave),
                contentAlignment = Alignment.Center
            ) { Text("💾", fontSize = 16.sp) }

            Row(
                modifier = Modifier.height(32.dp).clip(RoundedCornerShape(7.dp)).clickable(onClick = onToggleDark).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(if (darkCanvas) "🌙" else "☀️", fontSize = 14.sp)
                Text("Modo oscuro", color = chromeFg, fontSize = 11.sp)
            }

            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (penOnly) accentBlue else Color.Transparent)
                    .border(1.dp, if (penOnly) Color(0xFF60A5FA) else Color(0xFF4B5563), RoundedCornerShape(7.dp))
                    .clickable(onClick = onTogglePenOnly)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(if (penOnly) "✏️" else "🚫", fontSize = 13.sp)
                Text("Solo lápiz", color = if (penOnly) Color.White else chromeFg, fontSize = 11.sp)
            }

            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (canvasLocked) Color(0xFFDC2626) else Color.Transparent)
                    .clickable(onClick = onToggleLock)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(painter = painterResource(if (canvasLocked) R.drawable.ic_tb_lock_closed else R.drawable.ic_tb_lock_open), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    if (activeDoc.isPdf) (if (canvasLocked) "Desbloq. PDF" else "Bloquear PDF")
                    else (if (canvasLocked) "Desbloq." else "Bloquear"),
                    color = if (canvasLocked) Color.White else chromeFg, fontSize = 11.sp
                )
            }

            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(7.dp))
                    .background(if (showPdfOutline && activeDoc.isPdf) accentBlue else Color.Transparent)
                    .clickable(enabled = activeDoc.isPdf && !noIndex, onClick = onToggleOutline),
                contentAlignment = Alignment.Center
            ) {
                Image(painter = painterResource(R.drawable.ic_tb_outline), contentDescription = "Índice", modifier = Modifier.size(19.dp), alpha = if (activeDoc.isPdf && !noIndex) 1f else 0.35f)
            }
            if(noIndex && activeDoc.isPdf) Text("No disponible en este PDF",fontSize=11.sp,color=chromeFg)

            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(7.dp))
                    .background(if (showPdfSearch && activeDoc.isPdf) accentBlue else Color.Transparent)
                    .clickable(enabled = activeDoc.isPdf, onClick = onToggleSearch),
                contentAlignment = Alignment.Center
            ) {
                Image(painter = painterResource(R.drawable.ic_tb_search), contentDescription = "Buscar", modifier = Modifier.size(19.dp), alpha = if (activeDoc.isPdf) 1f else 0.35f)
            }

            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(7.dp)).clickable(onClick = onToggleToolbarHidden),
                contentAlignment = Alignment.Center
            ) { Text(if (toolbarHidden) "▼" else "▲", color = chromeFg, fontSize = 12.sp) }
        }

        // 2. Dedicated Document Tabs Bar (#20242B, yellow active tab)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(colors.panel)
                .border(0.5.dp, Color(0xFF3A4250))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                docs.forEachIndexed { idx, doc ->
                    val selected = idx == activeDocIdx
                    Row(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (selected) Color(0xFFF6D77A) else colors.tile)
                            .clickable { onSelectDoc(idx) }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = (if (doc.isPdf) "PDF · " else "") + doc.name + (if (doc.isModified) " *" else ""),
                            color = if (selected) Color(0xFF111111) else colors.text,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (docs.size > 1) {
                            Icon(
                                Icons.Default.Close, contentDescription = "Cerrar",
                                tint = if (selected) Color(0xFF111111) else colors.text,
                                modifier = Modifier.size(13.dp).clickable { onCloseDoc(idx) }
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier.size(24.dp).clip(RoundedCornerShape(5.dp)).background(colors.tile).clickable(onClick = onNewBoard),
                    contentAlignment = Alignment.Center
                ) { Text("+", color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }

    }
}

@Composable
internal fun PageActions.FixedOptions(
    colors: WorkspaceColors,
    activeDoc: org.masterboard.nativeapp.model.BoardDocument,
    portrait: Boolean,
    activeTool: ToolKind,
    optValues: ToolOptionsValues,
    optCallbacks: ToolOptionsCallbacks,
    showEraseMenu: Boolean,
    onEraseMenuChange: (Boolean) -> Unit
) {
    val chromeFg = colors.text
    val optionsBarBg = colors.panel
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides chromeFg) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Keep page actions together. Only a window too narrow for the entire
            // strip needs an overflow gesture, including when fonts are enlarged.
            val minStripWidth = if (portrait) 0.dp else 200.dp + 370.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val strip = if (maxWidth < minStripWidth) {
                Modifier.horizontalScroll(rememberScrollState()).width(minStripWidth)
            } else {
                Modifier.fillMaxWidth()
            }
            Row(
                modifier = strip
                    .heightIn(min = 72.dp)
                    .background(optionsBarBg)
                    .border(0.5.dp, Color(0xFF3A4250))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!portrait) {
                    TopOptBtn(R.drawable.ic_tb_undo, "Deshacer", undoEnabled, onUndo)
                    TopOptBtn(R.drawable.ic_tb_redo, "Rehacer", redoEnabled, onRedo)
                    Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    MasterToolOptionsBody(tool = activeTool, v = optValues, cb = optCallbacks, isPopup = false, fg = chromeFg)
                }

                Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))

                if (!portrait) {
                    Column(
                        modifier = Modifier.width(IntrinsicSize.Max),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TopMiniBtn(R.drawable.ic_tb_add_page, "Agregar\npág", true, onAddPage)
                        TopMiniBtn(R.drawable.ic_tb_delete_page, "Borrar\npág", activeDoc.pages.size > 1, onDeletePage)
                    }
                    TopOptBtn(R.drawable.ic_tb_prev_page, "Anterior", activeDoc.currentPageIndex > 0, onPrevPage)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!portrait) Text(
                        "${activeDoc.currentPageIndex + 1} / ${activeDoc.pages.size}",
                        fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                    Row {
                        RotatePageButton(R.drawable.ic_tb_rotate_left, "Girar a la izquierda", onRotateLeft)
                        RotatePageButton(R.drawable.ic_tb_rotate_right, "Girar a la derecha", onRotateRight)
                    }
                    Text("Girar", fontSize = 11.sp, lineHeight = 14.sp)
                }
                if (!portrait) {
                    TopOptBtn(R.drawable.ic_tb_next_page, "Siguiente", activeDoc.currentPageIndex < activeDoc.pages.lastIndex, onNextPage)
                }
                Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))
                TopOptBtn(R.drawable.ic_tb_bg, "Estilo\nplantilla", true, onToggleTemplateStyle)
                Box {
                    TopOptBtn(R.drawable.ic_tb_clear, "Limpiar", true, onClearAll) { onEraseMenuChange(true) }
                    androidx.compose.material3.DropdownMenu(expanded = showEraseMenu, onDismissRequest = { onEraseMenuChange(false) }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Limpiar página completa") }, onClick = { onEraseMenuChange(false); onClearAll() })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Borrar solo anotaciones") }, onClick = { onEraseMenuChange(false); onClearAnnotations() })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Borrar fondo / plantilla") }, onClick = { onEraseMenuChange(false); onClearBackground() })
                    }
                }
            }
        }
    }
}

@Composable
private fun RotatePageButton(drawableRes: Int, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(36.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(drawableRes), label, Modifier.size(25.dp))
    }
}

@Composable
private fun TopModeBtn(drawableRes: Int, label: String, selected: Boolean, fg: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.height(34.dp).clip(RoundedCornerShape(7.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Image(painter = painterResource(drawableRes), contentDescription = label, modifier = Modifier.size(20.dp))
        Text(label, color = if (selected) Color.White else fg, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun TopOptBtn(drawableRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit, hold: (() -> Unit)? = null) {
    Column(
        Modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
            .combinedClickable(enabled = enabled, onLongClick = hold, onClick = onClick).padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Top)
    ) {
        Image(painterResource(drawableRes), null, Modifier.size(24.dp), alpha = if (enabled) 1f else .35f)
        Text(desc, fontSize = 10.sp, lineHeight = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun TopMiniBtn(drawableRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 33.dp).clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Image(painterResource(drawableRes), null, Modifier.size(17.dp), alpha = if (enabled) 1f else .35f)
        Text(
            desc, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
            fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2
        )
    }
}

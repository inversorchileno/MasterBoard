package org.masterboard.nativeapp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun FloatingStylusPalette(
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
    val dynamicRes: (ToolKind) -> Int = { t ->
        when {
            t == ToolKind.SPOTLIGHT && spotlightMode == SpotlightMode.MAGNIFIER -> R.drawable.ic_tool_magnifier
            t == ToolKind.ATTACHMENT && attachmentKind == AttachmentKind.HYPERLINK -> R.drawable.ic_tool_hyperlink
            else -> toolDrawableRes(t)
        }
    }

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
                    PaletteToolTile(dynamicRes(tool), tool.labelEs, activeTool == tool) {
                        onSelectTool(tool)
                        if (barStyle.autoHide) onCollapsedChange(true)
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
                    PaletteToolTile(dynamicRes(tool), tool.labelEs, activeTool == tool) {
                        onSelectTool(tool)
                        if (barStyle.autoHide) onCollapsedChange(true)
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
private fun PaletteToolTile(drawableRes: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .border(if (selected) 1.5.dp else 0.dp, if (selected) Color(0xFF93C5FD) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(painter = painterResource(drawableRes), contentDescription = label, modifier = Modifier.size(30.dp))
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
                Text(if (isSpeaking) "Detener" else "Leer en voz alta", color = Color.White, fontSize = 12.sp)
            }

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

@Composable
fun MasterBoardMainMenuOverlay(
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
    Box(modifier = Modifier.fillMaxSize().background(Color(0x88000000)).clickable(onClick = onClose)) {
        Row(
            modifier = Modifier
                .padding(top = 48.dp, start = 8.dp)
                .width(690.dp)
                .height(510.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1F242D))
                .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(14.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.width(175.dp).fillMaxHeight().background(Color(0xFF262E3A)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    Image(painter = painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Master Board", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                listOf("Inicio", "Edición", "Herramientas", "Personalización", "Acerca").forEach { cat ->
                    val sel = menuCategory == cat
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) accentBlue else Color.Transparent)
                            .clickable { onSelectCategory(cat); onShowCustomizeVisibility(false) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(cat, color = if (sel) Color.White else Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (showCustomizeVisibility) "Personalización · Pizarra / PDF" else menuCategory, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFDC2626)).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
                Spacer(Modifier.height(10.dp))

                when {
                    menuCategory == "Personalización" && showCustomizeVisibility -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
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
                                        .background(if (isVis) Color(0xFF283446) else Color(0xFF252932))
                                        .clickable { onToggleToolVisibility(tool, !isVis) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = isVis, onCheckedChange = { c -> onToggleToolVisibility(tool, c) })
                                    Image(painter = painterResource(toolDrawableRes(tool)), contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tool.labelEs, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        TextButton(onClick = { onShowCustomizeVisibility(false) }) { Text("← Volver a Personalización", color = Color(0xFF93C5FD)) }
                    }
                    menuCategory == "Inicio" -> TwoColCards(inicioCards)
                    menuCategory == "Edición" -> TwoColCards(edicionCards)
                    menuCategory == "Herramientas" -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(toolOrder) { tool ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (activeTool == tool) accentBlue else Color(0xFF2B313C))
                                        .clickable { onClose(); onSelectTool(tool) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(painter = painterResource(toolDrawableRes(tool)), contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(tool.labelEs, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    menuCategory == "Personalización" -> TwoColCards(personalizacionCards)
                    menuCategory == "Acerca" -> TwoColCards(acercaCards)
                }
            }
        }
    }
}

@Composable
private fun TwoColCards(items: List<Pair<String, () -> Unit>>) {
    LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { (label, action) ->
            Box(
                modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2B313C)).border(1.dp, Color(0xFF3E4654), RoundedCornerShape(10.dp))
                    .clickable(onClick = action).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) { Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2) }
        }
    }
}

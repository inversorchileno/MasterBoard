package org.masterboard.nativeapp.ui

import org.masterboard.nativeapp.model.AppThemeMode
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.masterboard.nativeapp.R
import org.masterboard.nativeapp.model.BAR_PRESET_COLORS
import org.masterboard.nativeapp.model.BarEdge
import org.masterboard.nativeapp.model.BarHideEffect
import org.masterboard.nativeapp.model.BarStyleConfig
import org.masterboard.nativeapp.model.DEFAULT_TOOL_ORDER
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.ToolKind
import kotlin.math.roundToInt

fun toolDrawableRes(tool: ToolKind): Int = when (tool) {
    ToolKind.TEXT -> R.drawable.ic_tool_text
    ToolKind.PEN -> R.drawable.ic_tool_pen
    ToolKind.ERASER -> R.drawable.ic_tool_eraser
    ToolKind.MARKER -> R.drawable.ic_tool_marker
    ToolKind.LASER -> R.drawable.ic_tool_laser
    ToolKind.SPOTLIGHT -> R.drawable.ic_tool_spotlight
    ToolKind.HIGHLIGHT -> R.drawable.ic_tool_highlight
    ToolKind.SELECTOR -> R.drawable.ic_tool_selector
    ToolKind.HAND -> R.drawable.ic_tool_hand
    ToolKind.NOTE -> R.drawable.ic_note_ribbon
    ToolKind.STAMP -> R.drawable.ic_tool_stamp
    ToolKind.EMOJI -> R.drawable.ic_tool_emoji
    ToolKind.COMMENT -> R.drawable.ic_tool_comment
    ToolKind.ATTACHMENT -> R.drawable.ic_tool_attachment
    ToolKind.SOUND -> R.drawable.ic_tool_sound
    ToolKind.UNDERLINE -> R.drawable.ic_tool_underline
    ToolKind.VOICE -> R.drawable.ic_tool_voice
    ToolKind.ARROW -> R.drawable.ic_tool_arrow
    ToolKind.SHAPE -> R.drawable.ic_tool_shapes
    ToolKind.AI -> R.drawable.ic_tool_ai
    ToolKind.MEASURE -> R.drawable.ic_tool_measure
    ToolKind.SCREENSHOT -> R.drawable.ic_tool_screenshot
}

/**
 * Exact Master Board "Estilo barra..." customization dialog: inner/outer color,
 * opacity, corner roundness, location (Top/Bottom/Left/Right), auto-hide & effect.
 */
@Composable
fun BarStyleDialog(
    initial: BarStyleConfig,
    onApply: (BarStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var cfg by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Estilo de barra", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .width(480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Color interior", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomColor(cfg.innerColor) { cfg=cfg.copy(innerColor=it) }
                    BAR_PRESET_COLORS.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    if (cfg.innerColor == col) 2.5.dp else 1.dp,
                                    if (cfg.innerColor == col) Color(0xFF60A5FA) else MaterialTheme.colorScheme.onSurface,
                                    CircleShape
                                )
                                .clickable { cfg = cfg.copy(innerColor = col) }
                        )
                    }
                }

                Text("Color exterior / borde", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomColor(cfg.outerColor) { cfg=cfg.copy(outerColor=it) }
                    BAR_PRESET_COLORS.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    if (cfg.outerColor == col) 2.5.dp else 1.dp,
                                    if (cfg.outerColor == col) Color(0xFF60A5FA) else MaterialTheme.colorScheme.onSurface,
                                    CircleShape
                                )
                                .clickable { cfg = cfg.copy(outerColor = col) }
                        )
                    }
                }

                Text("Opacidad: ${cfg.opacityPercent} %", fontSize = 13.sp)
                Slider(
                    value = cfg.opacityPercent.toFloat(),
                    onValueChange = { cfg = cfg.copy(opacityPercent = it.roundToInt()) },
                    valueRange = 20f..100f
                )

                Text("Esquinas (Cuadradas ↔ Redondeadas): ${cfg.roundnessPercent} %", fontSize = 13.sp)
                Slider(
                    value = cfg.roundnessPercent.toFloat(),
                    onValueChange = { cfg = cfg.copy(roundnessPercent = it.roundToInt()) },
                    valueRange = 0f..100f
                )

                BarControls(cfg) { cfg = it }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { cfg = BarStyleConfig() }) {
                    Text("Restaurar", color = MaterialTheme.colorScheme.onSurface)
                }
                Button(
                    onClick = { onApply(cfg); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8), contentColor = Color.White)
                ) { Text("Aplicar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurface) }
        }
    )
}

/**
 * Exact Master Board "Mover elementos..." dialog to reorder side toolbar buttons.
 */
@Composable
fun MoveItemsDialog(
    currentOrder: List<ToolKind>,
    onApply: (List<ToolKind>) -> Unit,
    onDismiss: () -> Unit
) {
    val order = remember { mutableStateListOf<ToolKind>().apply { addAll(currentOrder) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("Mover elementos de la barra", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .width(420.dp)
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(order, key = { _, t -> t.name }) { idx, tool ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(toolDrawableRes(tool)),
                            contentDescription = tool.labelEs,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(tool.labelEs, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val item = order.removeAt(idx)
                                    order.add(idx - 1, item)
                                }
                            },
                            enabled = idx > 0,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                if (idx < order.lastIndex) {
                                    val item = order.removeAt(idx)
                                    order.add(idx + 1, item)
                                }
                            },
                            enabled = idx < order.lastIndex,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    order.clear()
                    order.addAll(DEFAULT_TOOL_ORDER)
                }) { Text("Restaurar orden", color = MaterialTheme.colorScheme.onSurface) }
                Button(
                    onClick = { onApply(order.toList()); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8), contentColor = Color.White)
                ) { Text("Aceptar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = MaterialTheme.colorScheme.onSurface) }
        }
    )
}

@Composable
private fun BarControls(initial: BarStyleConfig, onChange: (BarStyleConfig) -> Unit) {
    val cfg = initial
    Text("Ubicación de la barra", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BarEdge.entries.forEach { e ->
            val sel = cfg.edge == e
            Button(
                onClick = { onChange(cfg.copy(edge = e,anchorX=-1f,anchorY=-1f)) },
                colors = ButtonDefaults.buttonColors(
                    contentColor = Color.White,
                    containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF334155)
                )
            ) { Text(e.labelEs, fontSize = 12.sp) }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = cfg.autoHide,
            onCheckedChange = { onChange(cfg.copy(autoHide = it)) }
        )
        Text("Ocultar automáticamente", fontSize = 13.sp)
    }

    if (cfg.autoHide) {
        Text("Espera antes de ocultar", fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(500,1000,1500,2000,3000,5000,8000,10000).forEach { ms ->
                Text("${ms/1000f} s", color = Color.White, fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(if (ms == cfg.hideDelayMs) Color(0xFF2F5FA8) else Color(0xFF334155))
                        .clickable { onChange(cfg.copy(hideDelayMs = ms)) }.padding(8.dp))
            }
        }
        Text("Efecto al ocultar", fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BarHideEffect.entries.forEach { ef ->
                val sel = cfg.hideEffect == ef
                Button(
                    onClick = { onChange(cfg.copy(hideEffect = ef)) },
                    colors = ButtonDefaults.buttonColors(
                        contentColor = Color.White,
                    containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF334155)
                    )
                ) { Text(ef.labelEs, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
fun PreferencesDialog(
    pressure: Boolean,
    bottomOptions: Boolean,
    barStyle: BarStyleConfig,
    autoSaveMinutes: Int,
    showRulers: Boolean,
    pageFlow: PageFlow,
    themeMode: AppThemeMode,
    colors: WorkspaceColors,
    onSave: (Int, Boolean, PageFlow, AppThemeMode, Boolean, Boolean, BarStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var usePressure by remember { mutableStateOf(pressure) }
    var bottom by remember { mutableStateOf(bottomOptions) }
    var style by remember { mutableStateOf(barStyle) }
    var mins by remember { mutableStateOf(autoSaveMinutes) }
    var rulers by remember { mutableStateOf(showRulers) }
    var flow by remember { mutableStateOf(pageFlow) }
    var theme by remember { mutableStateOf(themeMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panel,
        titleContentColor = colors.text,
        textContentColor = colors.text,
        title = { Text("Preferencias", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.width(440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Autoguardado cada $mins minuto(s)", fontSize = 13.sp)
                Slider(
                    value = mins.toFloat(),
                    onValueChange = { mins = it.roundToInt() },
                    valueRange = 1f..10f
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rulers, onCheckedChange = { rulers = it })
                    Text("Mostrar reglas / medidas del lienzo (px)", fontSize = 13.sp)
                }
                Text("Tema de la aplicación", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                AppThemeMode.entries.chunked(2).forEach { modes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        modes.forEach { mode ->
                            val selected = theme == mode
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color(0xFF2F5FA8) else colors.tile)
                                    .clickable { theme = mode }.padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.labelEs, color = if (selected) Color.White else colors.text, fontSize = 13.sp)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(usePressure, { usePressure = it })
                    Text("Presión del lápiz", fontSize = 13.sp)
                }
                Text("Barra fija de opciones")
                Row {
                    listOf("Arriba","Abajo").forEachIndexed { i,label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(bottom == (i == 1), { bottom = i == 1 })
                            Text(label)
                        }
                    }
                }
                BarControls(style) { style = it }
                Text("Dirección de desplazamiento de páginas", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PageFlow.entries.forEach { pf ->
                        val sel = flow == pf
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF2F5FA8) else colors.tile)
                                .clickable { flow = pf }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FlowIcon(pf)
                                Text(pf.labelEs, color = if (sel) Color.White else colors.text, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(mins, rulers, flow, theme, usePressure, bottom, style); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8), contentColor = Color.White)
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = colors.text) }
        }
    )
}

@Composable
fun ShortcutsDialog(onDismiss: () -> Unit) {
    val rows = listOf(
        "Ctrl + Z" to "Deshacer",
        "Ctrl + Y" to "Rehacer",
        "Ctrl + S" to "Guardar proyecto (.ubz)",
        "Ctrl + F" to "Buscar en PDF",
        "Supr / Backspace" to "Borrar elementos seleccionados",
        "Pellizco (2 dedos)" to "Acercar / alejar zoom",
        "1 dedo (en Solo lápiz)" to "Desplazar página o plano"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("Atajos de teclado y gestos", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (key, desc) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(key, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(desc, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8), contentColor = Color.White)) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun AboutMasterBoardDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painter = painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text("Acerca de Master Board", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Master Board fue creado por Luis, conocido en YouTube como «Inversor Chileno».",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Nació de una idea simple: reunir en un solo programa todo lo que antes estaba repartido en muchas herramientas — pizarra digital, lectura y anotación de PDFs, plantillas, formas, sellos, emojis y GIFs, lectura en voz alta, IA, medición y grabación de audio.",
                    fontSize = 13.sp
                )
                Text(
                    "Versión 3.1 Nativa Android (Kotlin + Jetpack Compose + Motor GPU) compatible con los archivos .ubz de Master Board Windows.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8), contentColor = Color.White)) {
                Text("Aceptar")
            }
        }
    )
}

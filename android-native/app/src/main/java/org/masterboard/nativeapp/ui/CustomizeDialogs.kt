package org.masterboard.nativeapp.ui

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
    ToolKind.NOTE -> R.drawable.ic_tool_note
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
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BAR_PRESET_COLORS.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    if (cfg.innerColor == col) 2.5.dp else 1.dp,
                                    if (cfg.innerColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                                    CircleShape
                                )
                                .clickable { cfg = cfg.copy(innerColor = col) }
                        )
                    }
                }

                Text("Color exterior / borde", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BAR_PRESET_COLORS.forEach { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    if (cfg.outerColor == col) 2.5.dp else 1.dp,
                                    if (cfg.outerColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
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

                Text("Ubicación de la barra", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BarEdge.entries.forEach { e ->
                        val sel = cfg.edge == e
                        Button(
                            onClick = { cfg = cfg.copy(edge = e) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF334155)
                            )
                        ) { Text(e.labelEs, fontSize = 12.sp) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = cfg.autoHide,
                        onCheckedChange = { cfg = cfg.copy(autoHide = it) }
                    )
                    Text("Ocultar automáticamente", fontSize = 13.sp)
                }

                if (cfg.autoHide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BarHideEffect.entries.forEach { ef ->
                            val sel = cfg.hideEffect == ef
                            Button(
                                onClick = { cfg = cfg.copy(hideEffect = ef) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF334155)
                                )
                            ) { Text(ef.labelEs, fontSize = 11.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { cfg = BarStyleConfig() }) {
                    Text("Restaurar", color = Color(0xFF94A3B8))
                }
                Button(
                    onClick = { onApply(cfg); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))
                ) { Text("Aplicar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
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
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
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
                            .background(Color(0xFF2B313C))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(toolDrawableRes(tool)),
                            contentDescription = tool.labelEs,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(tool.labelEs, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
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
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = Color.White, modifier = Modifier.size(18.dp))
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
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = Color.White, modifier = Modifier.size(18.dp))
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
                }) { Text("Restaurar orden", color = Color(0xFF94A3B8)) }
                Button(
                    onClick = { onApply(order.toList()); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))
                ) { Text("Aceptar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
        }
    )
}

@Composable
fun PreferencesDialog(
    autoSaveMinutes: Int,
    showRulers: Boolean,
    pageFlow: PageFlow,
    darkMode: Boolean,
    onSave: (Int, Boolean, PageFlow, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var mins by remember { mutableStateOf(autoSaveMinutes) }
    var rulers by remember { mutableStateOf(showRulers) }
    var flow by remember { mutableStateOf(pageFlow) }
    var dark by remember { mutableStateOf(darkMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Preferencias", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.width(440.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dark, onCheckedChange = { dark = it })
                    Text("Modo oscuro en barras y menús", fontSize = 13.sp)
                }
                Text("Dirección de desplazamiento de páginas", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PageFlow.entries.forEach { pf ->
                        val sel = flow == pf
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                                .clickable { flow = pf }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(pf.labelEs, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(mins, rulers, flow, dark); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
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
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Atajos de teclado y gestos", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (key, desc) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(key, color = Color(0xFF93C5FD), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(desc, color = Color(0xFFE2E8F0), fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun AboutMasterBoardDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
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
                    "Versión Nativa Android (Kotlin + Jetpack Compose + Motor GPU) compatible con los archivos .ubz de Master Board Windows.",
                    fontSize = 12.sp,
                    color = Color(0xFF93C5FD)
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))) {
                Text("Aceptar")
            }
        }
    )
}

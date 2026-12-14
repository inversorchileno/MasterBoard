package org.masterboard.nativeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.LINE_GRID_COLORS
import org.masterboard.nativeapp.model.PAGE_COLORS
import org.masterboard.nativeapp.model.PageBackground
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.TemplateKind
import kotlin.math.roundToInt

/**
 * Exact Master Board "Estilo plantilla" overlay (UBBackgroundPalette parity):
 * - Instant Hoja / Plantillas tabs + prominent red top-right X
 * - Shared Page color (9 colors)
 * - Hoja tab: Plain / Grid / Ruled / Seyes, Grid size (12..96) + Reset, Intermediate lines,
 *   9 Grid line colors + Line opacity (10..100%)
 * - Plantillas tab: All 21 built-in templates + Week starts on Sunday
 * - Shared Footer: Scroll direction (4 PageFlow options)
 */
@Composable
fun TemplateStyleOverlay(
    page: BoardPage,
    pageFlow: PageFlow,
    weekStartsOnSunday: Boolean,
    onUpdatePage: ((BoardPage) -> BoardPage) -> Unit,
    onChangeFlow: (PageFlow) -> Unit,
    onToggleSunday: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val date = java.util.Calendar.getInstance().apply { timeInMillis = page.templateDateMillis }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Hoja, 1 = Plantillas

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x77000000))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(700.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(16.dp))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) 8.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: [ Hoja | Plantillas ]   [ Red X ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabPill("Hoja", selected = activeTab == 0) { activeTab = 0 }
                    TabPill("Plantillas (21)", selected = activeTab == 1) { activeTab = 1 }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            // Shared: Page color (visible in both tabs, exact UBBackgroundPalette)
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Color de hoja:", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                CustomColor(page.backgroundColor) { color -> onUpdatePage { it.copy(backgroundColor=color) } }
                PAGE_COLORS.forEach { c ->
                    val sel = page.backgroundColor == c
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(if (sel) 2.5.dp else 1.dp, if (sel) Color(0xFF60A5FA) else Color(0xFF64748B), CircleShape)
                            .clickable { onUpdatePage { it.copy(backgroundColor = c) } }
                    )
                }
            }

            if (activeTab == 0) {
                // ── TAB HOJA ─────────────────────────────────────────────────
                Text("Tipo de fondo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageBackground.entries.forEach { bg ->
                        val sel = page.template == TemplateKind.NONE && page.background == bg
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color(0xFF2F5FA8) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onUpdatePage { it.copy(background = bg, template = TemplateKind.NONE) } }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SheetPreview(BoardPage(width=360f,height=200f,background=bg,gridSize=44f))
                            Text(bg.labelEs, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tamaño cuadrícula: ${page.gridSize.roundToInt()} px", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    Slider(
                        value = page.gridSize,
                        onValueChange = { sz -> onUpdatePage { it.copy(gridSize = sz) } },
                        valueRange = 12f..96f,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onUpdatePage { it.copy(gridSize = 24f) } }) {
                        Text("Restaurar", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = page.intermediateLines,
                        onCheckedChange = { checked -> onUpdatePage { it.copy(intermediateLines = checked) } }
                    )
                    Text("Dibujar líneas intermedias en cuadrícula", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                }

                // Line colors (9) + Line opacity (10% - 100%)
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Color líneas:", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    CustomColor(page.gridColor) { color -> onUpdatePage { it.copy(gridColor=color) } }
                    LINE_GRID_COLORS.forEach { lc ->
                        val sel = page.gridColor == lc
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(lc))
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color(0xFF60A5FA) else Color(0xFF64748B), CircleShape)
                                .clickable { onUpdatePage { it.copy(gridColor = lc) } }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${(page.gridAlpha * 100).roundToInt()}%", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    Slider(
                        value = page.gridAlpha,
                        onValueChange = { a -> onUpdatePage { it.copy(gridAlpha = a) } },
                        valueRange = 0.1f..1f,
                        modifier = Modifier.width(110.dp)
                    )
                }
            } else {
                // ── TAB PLANTILLAS (ALL 21 TEMPLATES) ────────────────────────
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            android.app.DatePickerDialog(context, { _, year, month, day ->
                                date.set(year,month,day,12,0,0)
                                onUpdatePage { it.copy(templateDateMillis = date.timeInMillis) }
                            }, date.get(java.util.Calendar.YEAR), date.get(java.util.Calendar.MONTH),
                                date.get(java.util.Calendar.DAY_OF_MONTH)).show()
                        }) { Text(java.text.SimpleDateFormat("dd/MM/yyyy",java.util.Locale("es","CL")).format(date.time)) }
                        Checkbox(checked = weekStartsOnSunday, onCheckedChange = { sunday ->
                            onToggleSunday(sunday)
                            onUpdatePage { it.copy(weekStartsOnSunday = sunday) }
                        })
                        Text("La semana comienza en domingo", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                    }
                    TextButton(onClick = { onUpdatePage { it.copy(template = TemplateKind.NONE) } }) {
                        Text("Quitar plantilla", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }

                val templates = remember { TemplateKind.entries.filter { it != TemplateKind.NONE } }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(130.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(templates) { tpl ->
                        val sel = page.template == tpl
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF2F5FA8) else MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, if (sel) Color(0xFF60A5FA) else Color(0xFF3E4654), RoundedCornerShape(8.dp))
                                .clickable { onUpdatePage { it.copy(template = tpl, weekStartsOnSunday = weekStartsOnSunday, background = PageBackground.PLAIN) } }
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SheetPreview(BoardPage(template=tpl,templateDateMillis=page.templateDateMillis,weekStartsOnSunday=weekStartsOnSunday))
                            Text(
                                tpl.labelEs,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Shared footer: Scroll direction (PageFlow)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF3A4250)))
            Text("Desplazamiento", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PageFlow.entries.forEach { pf ->
                    val sel = pageFlow == pf
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF2F5FA8) else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onChangeFlow(pf) }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FlowIcon(pf)
                        Text(pf.labelEs, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF2F5FA8) else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

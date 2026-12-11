package org.masterboard.nativeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.PAGE_COLORS
import org.masterboard.nativeapp.model.PageBackground
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.TemplateKind
import kotlin.math.roundToInt

/**
 * Exact Master Board "Estilo plantilla" overlay: instant Hoja / Plantillas tabs,
 * page colors, grid size & intermediate lines, scroll direction, and prominent red top-right X.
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
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Hoja, 1 = Plantillas

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(620.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF20242B))
                .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(16.dp))
                .clickable(enabled = false) {}
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: [ Hoja | Plantillas ]   [ Red X ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2C313A))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Hoja", "Plantillas").forEachIndexed { idx, label ->
                        val sel = activeTab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF2F5FA8) else Color.Transparent)
                                .clickable { activeTab = idx }
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {
                            Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }

            // Page color (shared by both tabs, just like Master Board Windows)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Color de hoja", color = Color(0xFFE2E8F0), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                PAGE_COLORS.forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .border(
                                if (page.backgroundColor == col) 2.5.dp else 1.dp,
                                if (page.backgroundColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                                CircleShape
                            )
                            .clickable { onUpdatePage { it.copy(backgroundColor = col) } }
                    )
                }
            }

            if (activeTab == 0) {
                // HOJA TAB
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PageBackground.entries.forEach { bg ->
                        val sel = page.background == bg && page.template == TemplateKind.NONE
                        Button(
                            onClick = { onUpdatePage { it.copy(background = bg, template = TemplateKind.NONE) } },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF2C313A)
                            )
                        ) { Text(bg.labelEs, fontSize = 13.sp) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tamaño cuadrícula: ${page.gridSize.roundToInt()} px", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                    Spacer(Modifier.width(12.dp))
                    Slider(
                        value = page.gridSize,
                        onValueChange = { sz -> onUpdatePage { it.copy(gridSize = sz) } },
                        valueRange = 20f..100f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = page.intermediateLines,
                        onCheckedChange = { on -> onUpdatePage { it.copy(intermediateLines = on) } }
                    )
                    Text("Dibujar líneas intermedias de la cuadrícula", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                }
            } else {
                // PLANTILLAS TAB
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = weekStartsOnSunday, onCheckedChange = onToggleSunday)
                    Text("Las semanas comienzan en domingo", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemplateKind.entries.filter { it != TemplateKind.NONE }.chunked(3).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { tpl ->
                                val sel = page.template == tpl
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) Color(0xFF2F5FA8) else Color(0xFF2C313A))
                                        .border(1.dp, if (sel) Color(0xFF60A5FA) else Color(0xFF3E4652), RoundedCornerShape(10.dp))
                                        .clickable { onUpdatePage { it.copy(template = tpl) } }
                                        .padding(vertical = 14.dp, horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(tpl.labelEs, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }

            // Scroll direction (bottom section, just like Master Board Windows)
            Text("Dirección de desplazamiento", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PageFlow.entries.forEach { pf ->
                    val sel = pageFlow == pf
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF2F5FA8) else Color(0xFF2C313A))
                            .clickable { onChangeFlow(pf) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(pf.labelEs, color = Color.White, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

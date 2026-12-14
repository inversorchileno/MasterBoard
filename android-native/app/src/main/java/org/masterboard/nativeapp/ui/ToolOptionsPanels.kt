package org.masterboard.nativeapp.ui

import android.graphics.Color as AColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.masterboard.nativeapp.R
import org.masterboard.nativeapp.model.AttachmentKind
import org.masterboard.nativeapp.model.StampItem
import org.masterboard.nativeapp.model.BorderEdgeStyle
import org.masterboard.nativeapp.model.DashStyle
import org.masterboard.nativeapp.model.EMOJIS_LIST
import org.masterboard.nativeapp.model.EraserMode
import org.masterboard.nativeapp.model.FONT_FAMILIES
import org.masterboard.nativeapp.model.LASER_COLORS
import org.masterboard.nativeapp.model.LaserEffect
import org.masterboard.nativeapp.model.LaserMode
import org.masterboard.nativeapp.model.LineEnding
import org.masterboard.nativeapp.model.MeasureMode
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.ReadSource
import org.masterboard.nativeapp.model.STANDARD_COLORS
import org.masterboard.nativeapp.model.STAMPS_LIST
import org.masterboard.nativeapp.model.SelectorMode
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.ToolKind
import kotlin.math.roundToInt

/**
 * Exact parity with UBToolOptionsPopup::hasOptions: Hand, Sound, Screenshot have no options popup.
 */
fun hasToolOptions(tool: ToolKind): Boolean = when (tool) {
    ToolKind.HAND, ToolKind.SOUND, ToolKind.SCREENSHOT -> false
    else -> true
}

data class ToolOptionsCallbacks(
    val onPenStyle: (PenStyle) -> Unit,
    val onPenColor: (Int) -> Unit,
    val onPenWidth: (Float) -> Unit,
    val onPenAlpha: (Float) -> Unit,
    val onHandwriting: (Boolean) -> Unit,
    val onRecognizeShapes: (Boolean) -> Unit,
    val onEraserMode: (EraserMode) -> Unit,
    val onEraseAllAnnotations: () -> Unit,
    val onMarkerChiselTip: (Boolean) -> Unit,
    val onLaserMode: (LaserMode) -> Unit,
    val onLaserEffect: (LaserEffect) -> Unit,
    val onLaserColor: (Int) -> Unit,
    val onLaserWidth: (Float) -> Unit,
    val onLaserAlpha: (Float) -> Unit,
    val onLaserWait: (Float) -> Unit,
    val onLaserFade: (Float) -> Unit,
    val onToggleSpotlight: (SpotlightMode) -> Unit,
    val onSpotlightRadius: (Float) -> Unit,
    val onSpotlightDarkness: (Float) -> Unit,
    val onMagnifierZoom: (Float) -> Unit,
    val onHighlightFitText: (Boolean) -> Unit,
    val onSelectorMode: (SelectorMode) -> Unit,
    val onDeleteSelected: () -> Unit,
    val onNoteColor: (Int) -> Unit,
    val onStampRemoveMode: (Boolean) -> Unit,
    val onSelectStamp: (Int) -> Unit,
    val onPickCustomStampPng: () -> Unit,
    val onStampSize: (Float) -> Unit,
    val onModifyStamp: (StampItem) -> Unit,
    val onSelectEmoji: (String) -> Unit,
    val onEmojiSize: (Float) -> Unit,
    val onOpenGifs: () -> Unit,
    val onCommentPrev: () -> Unit,
    val onCommentNext: () -> Unit,
    val onCommentList: () -> Unit,
    val onToggleComments: () -> Unit,
    val onCommentMerge: () -> Unit,
    val onAttachmentKind: (AttachmentKind) -> Unit,
    val onOpenAudioRecorder: () -> Unit,
    val onTextFontFamily: (String) -> Unit,
    val onTextSize: (Float) -> Unit,
    val onTextBold: (Boolean) -> Unit,
    val onTextItalic: (Boolean) -> Unit,
    val onInsertTextSnippet: (String) -> Unit,
    val onStartDictation: () -> Unit,
    val onReadSource: (ReadSource) -> Unit,
    val onVoiceSettings: () -> Unit,
    val onVoicePlay: () -> Unit,
    val onVoicePause: () -> Unit,
    val onVoiceStop: () -> Unit,
    val onVoiceNextPage: () -> Unit,
    val onShapeKind: (ShapeKind) -> Unit,
    val onShapeFillColor: (Int) -> Unit,
    val onShapeDashStyle: (DashStyle) -> Unit,
    val onShapeBorderStyle: (BorderEdgeStyle) -> Unit,
    val onArrowStartEnding: (LineEnding) -> Unit,
    val onArrowEndEnding: (LineEnding) -> Unit,
    val onArrowTapered: (Boolean) -> Unit,
    val onAiAction: (String) -> Unit,
    val onMeasureMode: (MeasureMode) -> Unit,
    val onMeasureUnit: (String) -> Unit
)

data class ToolOptionsValues(
    val penStyle: PenStyle,
    val penColor: Int,
    val penWidth: Float,
    val penAlpha: Float,
    val handwriting: Boolean,
    val recognizeShapes: Boolean,
    val eraserMode: EraserMode,
    val markerChiselTip: Boolean,
    val laserMode: LaserMode,
    val laserEffect: LaserEffect,
    val laserColor: Int,
    val laserWidth: Float,
    val laserAlpha: Float,
    val laserWaitSec: Float,
    val laserFadeSec: Float,
    val spotlightActive: Boolean,
    val spotlightMode: SpotlightMode,
    val spotlightRadius: Float,
    val spotlightDarkness: Float,
    val magnifierZoom: Float,
    val highlightFitText: Boolean,
    val selectorMode: SelectorMode,
    val selectedStrokeCount: Int,
    val noteColor: Int,
    val stampRemoveMode: Boolean,
    val selectedStampIdx: Int,
    val stampSize: Float,
    val selectedStamp: StampItem?,
    val selectedEmoji: String,
    val emojiSizePx: Float,
    val showComments: Boolean,
    val commentCount: Int,
    val attachmentKind: AttachmentKind,
    val textFontFamily: String,
    val textSizeSp: Float,
    val textBold: Boolean,
    val textItalic: Boolean,
    val readSource: ReadSource,
    val isSpeaking: Boolean,
    val shapeKind: ShapeKind,
    val shapeFillColor: Int,
    val shapeDashStyle: DashStyle,
    val shapeBorderStyle: BorderEdgeStyle,
    val arrowStartEnding: LineEnding,
    val arrowEndEnding: LineEnding,
    val arrowTapered: Boolean,
    val measureMode: MeasureMode,
    val measureUnit: String,
    val measureResult: String?
)

/**
 * Shared exact tool options renderer used BOTH in the horizontal fixed Top Options Bar
 * and in the vertical floating UBToolOptionsPopup (2nd tap on active tool).
 */
@Composable
fun MasterToolOptionsBody(
    tool: ToolKind,
    v: ToolOptionsValues,
    cb: ToolOptionsCallbacks,
    isPopup: Boolean,
    fg: Color
) {
    if (isPopup) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToolSpecificControls(tool = tool, v = v, cb = cb, isPopup = true, fg = fg)
        }
    } else {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToolSpecificControls(tool = tool, v = v, cb = cb, isPopup = false, fg = fg)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolSpecificControls(
    tool: ToolKind,
    v: ToolOptionsValues,
    cb: ToolOptionsCallbacks,
    isPopup: Boolean,
    fg: Color
) {
    if (tool == ToolKind.SELECTOR || tool == ToolKind.STAMP) {
        v.selectedStamp?.let { stamp ->
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                OptPill("−",false) { cb.onModifyStamp(stamp.copy(size=(stamp.size / 1.2f).coerceAtLeast(.2f))) }
                Text("${(stamp.size*100).roundToInt()}%",color=fg,fontSize=12.sp)
                OptPill("+",false) { cb.onModifyStamp(stamp.copy(size=(stamp.size * 1.2f).coerceAtMost(5f))) }
                OptPill("↶",false) { cb.onModifyStamp(stamp.copy(rotation=(stamp.rotation-15f)%360f)) }
                OptPill("↷",false) { cb.onModifyStamp(stamp.copy(rotation=(stamp.rotation+15f)%360f)) }
                if (tool == ToolKind.STAMP) OptPill("Borrar",false,Color(0xffba2834),cb.onDeleteSelected)
            }
        }
    }
    when (tool) {
        // 1. PEN (5 distinct original pen icons from penStyleIcon(), Size 1..50, 13 colors, Opacity 0..100, Recognize shapes)
        ToolKind.PEN -> {
            if (isPopup) StrokePreviewBox(color = v.penColor, width = v.penWidth, alpha = v.penAlpha)
            GroupContainer(isPopup) {
                PenStyle.entries.forEach { st ->
                    val sel = v.penStyle == st
                    Column(
                        modifier = Modifier
                            .height(58.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(8.dp))
                            .clickable { cb.onPenStyle(st) }
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        OriginalPenStyleIcon(color = Color(v.penColor), style = st, sizeDp = 32.dp)
                        Text(st.labelEs.substringBefore(" "), color = Color.White, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
            CompactSliderBlock("Tamaño", "${v.penWidth.roundToInt()} pt", v.penWidth, 1f..50f, cb.onPenWidth, fg, isPopup)
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            CompactSliderBlock("Opacidad", "${(v.penAlpha * 100).roundToInt()}%", v.penAlpha, 0.05f..1f, cb.onPenAlpha, fg, isPopup)
            Column {
                Row(Modifier.height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(v.recognizeShapes, cb.onRecognizeShapes)
                    Text("Reconocer formas", color = fg, fontSize = 11.sp)
                }
                Row(Modifier.height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(v.handwriting, cb.onHandwriting)
                    Text("Reconocer texto manuscrito", color = fg, fontSize = 11.sp)
                }
            }
        }

        // 2. ERASER (Whole / Partial visual icons, Size 1..50, Erase all annotations — ZERO COLORS!)
        ToolKind.ERASER -> {
            GroupContainer(isPopup) {
                EraserMode.entries.forEach { m ->
                    val sel = v.eraserMode == m
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(8.dp))
                            .clickable { cb.onEraserMode(m) }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        EraserModeIcon(m)
                        Text(m.labelEs, color = Color.White, fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
            CompactSliderBlock("Tamaño", "${v.penWidth.roundToInt()} pt", v.penWidth, 1f..50f, cb.onPenWidth, fg, isPopup)
            OptPill("Borrar todas las anotaciones", false, bg = Color(0xFF991B1B), onClick = cb.onEraseAllAnnotations)
        }

        // 3. MARKER (13 colors, Size 20..100, Round / Straight tip, Opacity 0..100)
        ToolKind.MARKER -> {
            if (isPopup) StrokePreviewBox(color = v.penColor, width = v.penWidth / 3f, alpha = v.penAlpha)
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            StrokeSliders(v, cb, fg, arrow = false)
            GroupContainer(isPopup) {
                OptPill("Punta redonda", !v.markerChiselTip) { cb.onMarkerChiselTip(false) }
                OptPill("Punta recta", v.markerChiselTip) { cb.onMarkerChiselTip(true) }
            }

        }

        // 4. LASER POINTER (Mode Trail/Point/Follow icons, Size 0.5..64, 9 colors, Effect Standard/WhiteBurn/Rainbow icons, Opacity, Wait, Fade)
        ToolKind.LASER -> {
            GroupContainer(isPopup) {
                LaserMode.entries.forEach { m ->
                    val sel = v.laserMode == m
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(8.dp))
                            .clickable { cb.onLaserMode(m) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LaserModeIcon(m, Color(v.laserColor))
                        Text(m.labelEs, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            CompactSliderBlock("Tamaño", "${v.laserWidth.roundToInt()} pt", v.laserWidth, 1f..64f, cb.onLaserWidth, fg, isPopup)
            ThreeRowColorGrid(LASER_COLORS, v.laserColor, offerNone = false, onSelect = cb.onLaserColor, isPopup = isPopup)
            GroupContainer(isPopup) {
                LaserEffect.entries.forEach { ef ->
                    val sel = v.laserEffect == ef
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(8.dp))
                            .clickable { cb.onLaserEffect(ef) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LaserEffectIcon(ef, Color(v.laserColor))
                        Text(ef.labelEs, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            CompactSliderBlock("Opacidad", "${(v.laserAlpha * 100).roundToInt()}%", v.laserAlpha, 0.1f..1f, cb.onLaserAlpha, fg, isPopup)
            CompactSliderBlock("Espera", String.format("%.1f s", v.laserWaitSec), v.laserWaitSec, 0f..5f, cb.onLaserWait, fg, isPopup)
            CompactSliderBlock("Desvanecer", String.format("%.1f s", v.laserFadeSec), v.laserFadeSec, 0.1f..10f, cb.onLaserFade, fg, isPopup)
        }

        // 5. SPOTLIGHT / MAGNIFIER (Real original spotlight.svg & magnifier.svg icons, Radius 40..400, Darkness OR Zoom — ZERO COLORS!)
        ToolKind.SPOTLIGHT -> {
            GroupContainer(isPopup) {
                MeasureIconPill(R.drawable.ic_tool_spotlight, "Foco", v.spotlightActive && v.spotlightMode == SpotlightMode.SPOTLIGHT) {
                    cb.onToggleSpotlight(SpotlightMode.SPOTLIGHT)
                }
                MeasureIconPill(R.drawable.ic_tool_magnifier, "Lupa", v.spotlightActive && v.spotlightMode == SpotlightMode.MAGNIFIER) {
                    cb.onToggleSpotlight(SpotlightMode.MAGNIFIER)
                }
            }
            CompactSliderBlock("Radio", "${v.spotlightRadius.roundToInt()} px", v.spotlightRadius, 40f..400f, cb.onSpotlightRadius, fg, isPopup)
            if (v.spotlightMode == SpotlightMode.SPOTLIGHT) {
                CompactSliderBlock("Oscuridad", "${(v.spotlightDarkness * 100).roundToInt()}%", v.spotlightDarkness, 0.1f..0.95f, cb.onSpotlightDarkness, fg, isPopup)
            } else {
                CompactSliderBlock("Aumento", "${(v.magnifierZoom * 100).roundToInt()}%", v.magnifierZoom, 1.5f..6.0f, cb.onMagnifierZoom, fg, isPopup)
            }
        }

        // 6. HIGHLIGHT TEXT (13 colors, Height 8..60, Fit to text size, Opacity 0..100)
        ToolKind.HIGHLIGHT -> {
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            CompactSliderBlock("Altura", "${v.penWidth.roundToInt()} pt", v.penWidth, 8f..60f, cb.onPenWidth, fg, isPopup)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = v.highlightFitText, onCheckedChange = cb.onHighlightFitText)
                Text("Ajustar al texto", color = fg, fontSize = 11.sp)
            }
            CompactSliderBlock("Opacidad", "${(v.penAlpha * 100).roundToInt()}%", v.penAlpha, 0.1f..1f, cb.onPenAlpha, fg, isPopup)
        }

        // 7. SELECTOR (Arrow / Lasso visual icons, Red Delete button, Hint — ZERO COLORS!)
        ToolKind.SELECTOR -> {
            GroupContainer(isPopup) {
                SelectorMode.entries.forEach { sm ->
                    val sel = v.selectorMode == sm
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                            .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(8.dp))
                            .clickable { cb.onSelectorMode(sm) }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        SelectorModeIcon(sm)
                        Text(sm.labelEs, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (v.selectedStrokeCount > 0) Color(0xFFDC2626) else Color(0xFF374151))
                    .clickable(enabled = v.selectedStrokeCount > 0, onClick = cb.onDeleteSelected)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Borrar", tint = Color.White, modifier = Modifier.size(22.dp))
                Text("Borrar (${v.selectedStrokeCount})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                if (v.selectorMode == SelectorMode.ARROW) "Arrastra un rectángulo para seleccionar."
                else "Dibuja un lazo alrededor de lo que quieres seleccionar.",
                color = Color(0xFF9AA3B2),
                fontSize = 11.sp
            )
        }

        // 8. HAND (No options)
        ToolKind.HAND -> {
            Text("Esta herramienta no tiene opciones.", color = Color(0xFF9AA3B2), fontSize = 12.sp)
        }

        // 9. NOTE (Marker color — 13 standard colors)
        ToolKind.NOTE -> {
            Text("Color:", color = fg, fontSize = 11.sp)
            ThreeRowColorGrid(STANDARD_COLORS, v.noteColor, offerNone = false, onSelect = cb.onNoteColor, isPopup = isPopup)
            Text("Toca la página para agregar nota.", color = Color(0xFF9AA3B2), fontSize = 11.sp)
        }

        // 10. STAMP (Remove toggle, Your PNG, 14 standard stamps gallery + scale)
        ToolKind.STAMP -> {
            var showStampMenu by remember { mutableStateOf(false) }
            OptPill(if (v.stampRemoveMode) "Quitar ✓" else "Quitar", v.stampRemoveMode, bg = if (v.stampRemoveMode) Color(0xFFDC2626) else Color(0xFF2C323D)) {
                cb.onStampRemoveMode(!v.stampRemoveMode)
            }
            Column(Modifier.clickable { cb.onPickCustomStampPng() },horizontalAlignment=Alignment.CenterHorizontally) {
                Text("+",fontSize=22.sp,color=fg)
                Text("Tu PNG",fontSize=11.sp,color=fg)
            }
            if (isPopup) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    STAMPS_LIST.forEachIndexed { idx, (lbl, col) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (!v.stampRemoveMode && v.selectedStampIdx == idx) Color(0xFF2F5FA8) else Color(0xFF2B313C))
                                .border(1.5.dp, Color(col), RoundedCornerShape(6.dp))
                                .clickable { cb.onStampRemoveMode(false); cb.onSelectStamp(idx) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            StampPreview(lbl, col)
                        }
                    }
                }
            } else {
                Box {
                    val curLabel = STAMPS_LIST.getOrElse(v.selectedStampIdx) { STAMPS_LIST.first() }.first
                    Row(Modifier.clickable { showStampMenu=true },verticalAlignment=Alignment.CenterVertically) {
                        StampPreview(curLabel,STAMPS_LIST[v.selectedStampIdx].second)
                        Text(" ▾",color=fg)
                    }
                    DropdownMenu(expanded = showStampMenu, onDismissRequest = { showStampMenu = false }) {
                        STAMPS_LIST.forEachIndexed { idx, (lbl, col) ->
                            DropdownMenuItem(
                                text = { StampPreview(lbl, col) },
                                onClick = {
                                    cb.onStampRemoveMode(false)
                                    cb.onSelectStamp(idx)
                                    showStampMenu = false
                                }
                            )
                        }
                    }
                }
            }
            if (v.selectedStamp == null) CompactSliderBlock("Escala", "${(v.stampSize * 100).roundToInt()}%", v.stampSize, 0.2f..5f, cb.onStampSize, fg, isPopup)
        }

        // 11. EMOJIS & GIFS (Emojis / GIFs switch, ALL 72 emojis in 3 rows, Size 32..240 pt)
        ToolKind.EMOJI -> {
            OptPill("GIFs (KLIPY)", false, bg = Color(0xFF7C3AED), onClick = cb.onOpenGifs)
            if (isPopup) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EMOJIS_LIST.forEach { em ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (v.selectedEmoji == em) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                                .clickable { cb.onSelectEmoji(em) },
                            contentAlignment = Alignment.Center
                        ) { Text(em, fontSize = 18.sp) }
                    }
                }
            } else {
                // 3-row compact grid of ALL 72 emojis (24 columns) matching UBEmojiOptionsPanel!
                val perRow = (EMOJIS_LIST.size + 2) / 3
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (row in 0 until 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            val start = row * perRow
                            val end = minOf(start + perRow, EMOJIS_LIST.size)
                            for (i in start until end) {
                                val em = EMOJIS_LIST[i]
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (v.selectedEmoji == em) Color(0xFF2F5FA8) else Color.Transparent)
                                        .clickable { cb.onSelectEmoji(em) },
                                    contentAlignment = Alignment.Center
                                ) { Text(em, fontSize = 13.sp) }
                            }
                        }
                    }
                }
            }
            CompactSliderBlock("Tamaño", "${v.emojiSizePx.roundToInt()} pt", v.emojiSizePx, 32f..240f, cb.onEmojiSize, fg, isPopup)
        }

        // 12. QUICK NOTE / COMMENT (5 buttons: Prev, Next, List, Show/Hide, Merge)
        ToolKind.COMMENT -> {
            GroupContainer(isPopup) {
                OptPill("‹ Anterior", false, onClick = cb.onCommentPrev)
                OptPill("Siguiente ›", false, onClick = cb.onCommentNext)
                OptPill("Lista (${v.commentCount})", false, onClick = cb.onCommentList)
                OptPill(if (v.showComments) "Mostrar ●" else "Ocultas", v.showComments, onClick = cb.onToggleComments)
                OptPill("Combinar ↓", false, onClick = cb.onCommentMerge)
            }
        }

        // 13. ATTACHMENT / HYPERLINK (File vs Hyperlink)
        ToolKind.ATTACHMENT -> {
            GroupContainer(isPopup) {
                AttachmentKind.entries.forEach { ak ->
                    OptPill(ak.labelEs, v.attachmentKind == ak) { cb.onAttachmentKind(ak) }
                }
            }
            Text(
                if (v.attachmentKind == AttachmentKind.FILE) "Toca la página para adjuntar un archivo."
                else "Toca la página para insertar un hipervínculo.",
                color = Color(0xFF9AA3B2),
                fontSize = 11.sp
            )
        }

        // 14. SOUND
        ToolKind.SOUND -> {
            OptPill("Grabar audio ahora", true, onClick = cb.onOpenAudioRecorder)
            Text("Toca la página para grabar.", color = Color(0xFF9AA3B2), fontSize = 11.sp)
        }

        // 15. UNDERLINE (13 colors + Size 1..50 — ZERO OPACITY!)
        ToolKind.UNDERLINE -> {
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            CompactSliderBlock("Grosor", "${v.penWidth.roundToInt()} pt", v.penWidth, 1f..50f, cb.onPenWidth, fg, isPopup)
        }

        // 16. TEXT / KEYBOARD (Font family, Size 8..72, B/I, 13 colors, Checklist/Bullets/Numbers, Table, Dictate, Transcribe)
        ToolKind.TEXT -> {
            GroupContainer(isPopup) {
                FONT_FAMILIES.forEach { f ->
                    OptPill(f, v.textFontFamily == f) { cb.onTextFontFamily(f) }
                }
            }
            CompactSliderBlock("Tamaño", "${v.textSizeSp.roundToInt()} pt", v.textSizeSp, 8f..72f, cb.onTextSize, fg, isPopup)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (v.textBold) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                        .clickable { cb.onTextBold(!v.textBold) },
                    contentAlignment = Alignment.Center
                ) { Text("B", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (v.textItalic) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                        .clickable { cb.onTextItalic(!v.textItalic) },
                    contentAlignment = Alignment.Center
                ) { Text("I", color = Color.White, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            GroupContainer(isPopup) {
                OptPill("☑ Lista", false) { cb.onInsertTextSnippet("☐ ") }
                OptPill("• Viñetas", false) { cb.onInsertTextSnippet("• ") }
                OptPill("1. Números", false) { cb.onInsertTextSnippet("1. ") }
                OptPill("⊞ Tabla", false) { cb.onInsertTextSnippet("Col 1 | Col 2\n------|------\n      |      ") }
                OptPill("🎤 Dictar", false, onClick = cb.onStartDictation)
                OptPill("✨ Transcribir", false) { cb.onAiAction("Transcribir") }
            }
        }

        // 17. VOICE / READ ALOUD (Source: From start / Selection / From click + Play, Pause, Stop, Next page)
        ToolKind.VOICE -> {
            GroupContainer(isPopup) {
                ReadSource.entries.forEach { rs -> OptPill(rs.labelEs, v.readSource == rs) { cb.onReadSource(rs) } }
            }
            GroupContainer(isPopup) {
                OptPill("Voz y velocidad", false, onClick = cb.onVoiceSettings)
                OptPill("▶ Reproducir", v.isSpeaking, onClick = cb.onVoicePlay)
                OptPill("⏸ Pausar", false, onClick = cb.onVoicePause)
                OptPill("⏹ Detener", false, onClick = cb.onVoiceStop)
                OptPill("⏭ Sig. pág", false, onClick = cb.onVoiceNextPage)
            }
        }

        // 18. ARROW (Tapered, Opacity, 13 colors, Size 1..50, visual Dash styles, visual Start & End endings)
        ToolKind.ARROW -> {
            StrokeSliders(v, cb, fg, arrow = true)
            ThreeRowColorGrid(STANDARD_COLORS, v.penColor, offerNone = false, onSelect = cb.onPenColor, isPopup = isPopup)
            OptPill("Cónica", v.arrowTapered) { cb.onArrowTapered(!v.arrowTapered) }
            VisualDashPicker(v.shapeDashStyle, cb.onShapeDashStyle)
            VisualEndingPicker("Inicio", v.arrowStartEnding, isStart = true, onSelect = cb.onArrowStartEnding)
            VisualEndingPicker("Fin", v.arrowEndEnding, isStart = false, onSelect = cb.onArrowEndEnding)
        }

        // 19. SHAPES (Exact visual 3-row 20-shape grid matching UBShapeChoice, Border/Fill, 13 colors + None, Size, visual Dash & Border edge, Opacity)
        ToolKind.SHAPE -> {
            var colorTargetIsFill by remember { mutableStateOf(false) }
            val shapes = ShapeKind.entries
            if (isPopup) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    shapes.forEach { sk ->
                        val sel = v.shapeKind == sk
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                                .border(if (sel) 1.5.dp else 1.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(6.dp))
                                .clickable { cb.onShapeKind(sk) },
                            contentAlignment = Alignment.Center
                        ) { ShapeOutlineIcon(sk, Modifier.size(20.dp)) }
                    }
                }
            } else {
                // Exact UBShapeChoice 3-row x 7-column visual shape grid right in the top options bar!
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (r in 0 until 3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (c in 0 until 7) {
                                val idx = r * 7 + c
                                if (idx < shapes.size) {
                                    val sk = shapes[idx]
                                    val sel = v.shapeKind == sk
                                    Box(
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (sel) Color(0xFF3D4452) else Color(0xFF2C313A))
                                            .border(if (sel) 1.5.dp else 0.5.dp, if (sel) Color(0xFFF0F0F0) else Color(0xFF3A404B), RoundedCornerShape(4.dp))
                                            .clickable { cb.onShapeKind(sk) },
                                        contentAlignment = Alignment.Center
                                    ) { ShapeOutlineIcon(sk, Modifier.size(15.dp)) }
                                }
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                OptPill("Borde", !colorTargetIsFill) { colorTargetIsFill = false }
                OptPill("Relleno", colorTargetIsFill) { colorTargetIsFill = true }
            }
            ThreeRowColorGrid(
                colors = STANDARD_COLORS,
                selectedColor = if (colorTargetIsFill) v.shapeFillColor else v.penColor,
                offerNone = colorTargetIsFill,
                onSelect = { c -> if (colorTargetIsFill) cb.onShapeFillColor(c) else cb.onPenColor(c) },
                isPopup = isPopup
            )
            CompactSliderBlock("Grosor", "${v.penWidth.roundToInt()} pt", v.penWidth, 1f..50f, cb.onPenWidth, fg, isPopup)
            VisualDashPicker(v.shapeDashStyle, cb.onShapeDashStyle)
            CompactSliderBlock("Opacidad", "${(v.penAlpha * 100).roundToInt()}%", v.penAlpha, 0.1f..1f, cb.onPenAlpha, fg, isPopup)
        }

        // 20. AI (7 exact action tiles)
        ToolKind.AI -> {
            val actions = listOf("Resumen", "Traducción", "Crear imagen", "Quitar fondo", "Borrado generativo", "Transcribir", "Abrir la IA")
            GroupContainer(isPopup) {
                actions.forEach { act ->
                    OptPill(act, act == "Abrir la IA") { cb.onAiAction(act) }
                }
            }
        }

        // 21. MEASURE (Real icons for Distance / Perimeter / Area + Calibrate + Units + Live Readout)
        ToolKind.MEASURE -> {
            GroupContainer(isPopup) {
                OptPill("Ref (1${v.measureUnit})", v.measureMode == MeasureMode.CALIBRATE) { cb.onMeasureMode(MeasureMode.CALIBRATE) }
                MeasureIconPill(R.drawable.ic_measure_distance, "Distancia", v.measureMode == MeasureMode.DISTANCE) { cb.onMeasureMode(MeasureMode.DISTANCE) }
                MeasureIconPill(R.drawable.ic_measure_perimeter, "Perímetro", v.measureMode == MeasureMode.PERIMETER) { cb.onMeasureMode(MeasureMode.PERIMETER) }
                MeasureIconPill(R.drawable.ic_measure_area, "Área", v.measureMode == MeasureMode.AREA) { cb.onMeasureMode(MeasureMode.AREA) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("m", "cm", "mm", "km").forEach { u ->
                    OptPill(u, v.measureUnit == u) { cb.onMeasureUnit(u) }
                }
            }
            if (v.measureResult != null) {
                Text(v.measureResult, color = Color(0xFF86EFAC), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        ToolKind.SCREENSHOT -> {
            Text("Toca para guardar captura en Imágenes/Screenshots.", color = Color(0xFF9AA3B2), fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupContainer(isPopup: Boolean, content: @Composable () -> Unit) {
    if (isPopup) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            content()
        }
    }
}

@Composable
private fun OptPill(
    label: String,
    selected: Boolean,
    bg: Color = if (selected) Color(0xFF2F5FA8) else Color(0xFF2C323D),
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, if (selected) Color(0xFF60A5FA) else Color(0xFF3E4654), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            val icon=when(label) {
                "Cónica" -> {
                    Canvas(Modifier.size(26.dp, 14.dp)) {
                        drawPath(androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, size.height / 2)
                            lineTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            close()
                        }, Color.White)
                    }
                    null
                }
                "Punta redonda", "Punta recta" -> {
                    MarkerTipPreview(label == "Punta redonda")
                    null
                }
                AttachmentKind.FILE.labelEs, AttachmentKind.HYPERLINK.labelEs -> {
                    Image(painterResource(if (label == AttachmentKind.FILE.labelEs) R.drawable.ic_tool_attachment
                        else R.drawable.ic_tool_hyperlink), null, Modifier.size(26.dp))
                    null
                }
                "Borde" -> Icons.Default.BorderOuter
                "Relleno" -> Icons.Default.FormatColorFill
                "Desde el inicio" -> Icons.Default.SkipPrevious
                "Selección" -> Icons.Default.SelectAll
                "Desde el toque" -> Icons.Default.TouchApp
                "Resumen" -> Icons.Default.Summarize
                "Traducción" -> Icons.Default.Translate
                "Crear imagen" -> Icons.Default.Image
                "Quitar fondo" -> Icons.Default.ContentCut
                "Borrado generativo" -> Icons.Default.AutoFixHigh
                "Transcribir" -> Icons.Default.GraphicEq
                "Abrir la IA" -> Icons.Default.AutoAwesome
                else -> null
            }
            if(icon!=null) Icon(icon,null,Modifier.size(17.dp),tint=Color.White)
            Text(label,color=Color.White,fontSize=11.sp,fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Normal,maxLines=1)
        }
    }
}

@Composable
private fun MeasureIconPill(res: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color(0xFF2C323D))
            .border(1.dp, if (selected) Color(0xFF60A5FA) else Color(0xFF3E4654), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Image(painter = painterResource(res), contentDescription = label, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun EnumDropdownPill(
    prefix: String,
    currentLabel: String,
    options: List<String>,
    onSelectIndex: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OptPill("$prefix: $currentLabel ▾", false) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { idx, lbl ->
                DropdownMenuItem(
                    text = { Text(lbl, fontSize = 12.sp) },
                    onClick = { onSelectIndex(idx); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun CompactSliderBlock(
    caption: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    fg: Color,
    isPopup: Boolean
) {
    Column(modifier = Modifier.width(if (isPopup) 300.dp else 118.dp)) {
        Row(
            modifier = Modifier.width(if (isPopup) 300.dp else 118.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(caption, color = Color(0xFF94A3B8), fontSize = 10.sp)
            Text(valueText, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(24.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreeRowColorGrid(
    colors: List<Int>,
    selectedColor: Int,
    offerNone: Boolean,
    onSelect: (Int) -> Unit,
    isPopup: Boolean
) {
    val diameter = if (isPopup) 26 else 18
    val columns = (colors.size + 4) / 3
    ColorActions(selectedColor, onSelect) { wheel, picker ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (offerNone) SwatchCircle(AColor.TRANSPARENT, selectedColor == AColor.TRANSPARENT, diameter) {
                onSelect(AColor.TRANSPARENT)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(3) { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(columns) { col ->
                            when (val index = r * columns + col) {
                                colors.size -> wheel(diameter)
                                colors.size + 1 -> picker(diameter)
                                in colors.indices -> {
                                    val color = colors[index]
                                    SwatchCircle(color, color == selectedColor, diameter) { onSelect(color) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchCircle(colorInt: Int, selected: Boolean, sizeDp: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (colorInt == AColor.TRANSPARENT) Color(0xFF1E293B) else Color(colorInt))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color(0xFF60A5FA) else Color(0xFF64748B),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (colorInt == AColor.TRANSPARENT) {
            Text("∅", color = Color(0xFFF87171), fontSize = (sizeDp - 6).sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StrokePreviewBox(color: Int, width: Float, alpha: Float) {
    Box(
        modifier = Modifier
            .width(320.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFF475569), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.width(280.dp).height(34.dp)) {
            drawLine(
                color = Color(color).copy(alpha = alpha.coerceIn(0.05f, 1f)),
                start = Offset(12f, size.height / 2f),
                end = Offset(size.width - 12f, size.height / 2f),
                strokeWidth = width.coerceIn(1.5f, 24f),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun VisualDashPicker(current: DashStyle, onSelect: (DashStyle) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF2C313A))
                .border(1.dp, Color(0xFF3A404B), RoundedCornerShape(7.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DashStyleIcon(current)
            Text("▾", color = Color(0xFFCBD5E1), fontSize = 11.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DashStyle.entries.forEach { ds ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DashStyleIcon(ds)
                            Text(ds.labelEs, fontSize = 12.sp)
                        }
                    },
                    onClick = { onSelect(ds); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun VisualEndingPicker(label: String, current: LineEnding, isStart: Boolean, onSelect: (LineEnding) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF2C313A))
                .border(1.dp, Color(0xFF3A404B), RoundedCornerShape(7.dp))
                .clickable { expanded = true }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp)
            LineEndingIcon(current, isStart = isStart)
            Text("▾", color = Color(0xFFCBD5E1), fontSize = 11.sp)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            LineEnding.entries.forEach { le ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LineEndingIcon(le, isStart = isStart)
                            Text(le.labelEs, fontSize = 12.sp)
                        }
                    },
                    onClick = { onSelect(le); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun StrokeSliders(v: ToolOptionsValues, cb: ToolOptionsCallbacks, fg: Color, arrow: Boolean) {
    Column(Modifier.width(186.dp)) {
        repeat(2) { row ->
            val opacity = (row == 0) == arrow
            Row(Modifier.height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (opacity) "Opacidad" else if (arrow) "Grosor" else "Tamaño",
                    Modifier.width(55.dp), fontSize = 11.sp, color = fg)
                Slider(if (opacity) v.penAlpha else v.penWidth,
                    if (opacity) cb.onPenAlpha else cb.onPenWidth,
                    modifier = Modifier.weight(1f).height(28.dp),
                    valueRange = if (opacity) .1f..1f else if (arrow) 1f..50f else 20f..100f)
                Text(if (opacity) "${(v.penAlpha*100).roundToInt()}%" else "${v.penWidth.roundToInt()} pt",
                    Modifier.width(42.dp), fontSize = 11.sp, color = fg,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

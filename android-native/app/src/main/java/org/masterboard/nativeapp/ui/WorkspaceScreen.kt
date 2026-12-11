package org.masterboard.nativeapp.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.masterboard.nativeapp.data.PdfPageRenderer
import org.masterboard.nativeapp.data.UbzRepository
import org.masterboard.nativeapp.model.AppMode
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.MeasureMode
import org.masterboard.nativeapp.model.NoteItem
import org.masterboard.nativeapp.model.PAGE_COLORS
import org.masterboard.nativeapp.model.PageBackground
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.ReadingTone
import org.masterboard.nativeapp.model.STANDARD_COLORS
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.TextItem
import org.masterboard.nativeapp.model.ToolKind
import org.masterboard.nativeapp.model.UndoSnapshot
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WorkspaceScreen(
    initialDocs: List<BoardDocument>,
    repository: UbzRepository,
    pdfRenderer: PdfPageRenderer,
    onReturnToHub: () -> Unit,
    onRequestOpenPdf: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val docs = remember { mutableStateListOf<BoardDocument>().apply { addAll(initialDocs) } }
    var activeTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(initialDocs) {
        val existingIds = docs.map { it.id }.toSet()
        val added = initialDocs.filterNot { it.id in existingIds }
        if (added.isNotEmpty()) {
            docs.addAll(added)
            activeTab = docs.lastIndex
        }
    }
    val activeDoc = docs.getOrElse(activeTab) { docs.first() }
    val activePage = activeDoc.currentPage

    var appMode by remember { mutableStateOf(AppMode.BOARD) }
    var readingTone by remember { mutableStateOf(ReadingTone.SEPIA) }
    var darkChrome by remember { mutableStateOf(true) }
    var penOnly by remember { mutableStateOf(false) }
    var canvasLocked by remember { mutableStateOf(false) }
    var toolBarHidden by remember { mutableStateOf(false) }

    var activeTool by remember { mutableStateOf(ToolKind.PEN) }
    var penStyle by remember { mutableStateOf(PenStyle.BALLPOINT) }
    var penColor by remember { mutableIntStateOf(STANDARD_COLORS[0]) }
    var penWidth by remember { mutableFloatStateOf(5f) }
    var penAlpha by remember { mutableFloatStateOf(1f) }
    var shapeKind by remember { mutableStateOf(ShapeKind.RECTANGLE) }
    var spotlightActive by remember { mutableStateOf(false) }
    var spotlightMode by remember { mutableStateOf(SpotlightMode.SPOTLIGHT) }
    var spotlightRadius by remember { mutableFloatStateOf(180f) }
    var measureMode by remember { mutableStateOf(MeasureMode.NONE) }
    var measureReadout by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showMainMenu by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Text & Note input popups
    var pendingTextPos by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingNotePos by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    // Undo / Redo stacks per active session
    val undoStack = remember { mutableStateListOf<UndoSnapshot>() }
    val redoStack = remember { mutableStateListOf<UndoSnapshot>() }

    // Reference to the primary GpuBoardView for screenshots & zoom buttons
    var boardViewRef by remember { mutableStateOf<GpuBoardView?>(null) }

    // Async PDF bitmap for current page
    var currentPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(activeDoc.pdfUri, activeDoc.currentPageIndex, (activeDoc.zoom * 2f).roundToInt()) {
        val uri = activeDoc.pdfUri
        val pdfIdx = activePage.pdfPageIndex
        currentPdfBitmap = if (uri != null && pdfIdx != null) {
            pdfRenderer.renderPage(uri, pdfIdx, activeDoc.zoom)
        } else {
            null
        }
    }

    // Native Android TTS for Reading mode
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    fun showToast(msg: String) {
        statusNotice = msg
        scope.launch {
            delay(2600)
            if (statusNotice == msg) statusNotice = null
        }
    }

    fun updateActiveDoc(transform: (BoardDocument) -> BoardDocument) {
        if (activeTab in docs.indices) {
            docs[activeTab] = transform(docs[activeTab])
        }
    }

    fun updateActivePage(recordUndo: Boolean = true, transform: (BoardPage) -> BoardPage) {
        val doc = docs.getOrNull(activeTab) ?: return
        val idx = doc.currentPageIndex
        val page = doc.pages.getOrNull(idx) ?: return
        if (recordUndo) {
            undoStack.add(UndoSnapshot(idx, page.strokes, page.shapes, page.texts, page.notes))
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        val updatedPages = doc.pages.toMutableList()
        updatedPages[idx] = transform(page)
        docs[activeTab] = doc.copy(pages = updatedPages, isModified = true)
    }

    fun doUndo() {
        val snap = undoStack.removeLastOrNull() ?: return
        val doc = docs.getOrNull(activeTab) ?: return
        val cur = doc.pages.getOrNull(snap.pageIndex) ?: return
        redoStack.add(UndoSnapshot(snap.pageIndex, cur.strokes, cur.shapes, cur.texts, cur.notes))
        val pages = doc.pages.toMutableList()
        pages[snap.pageIndex] = cur.copy(
            strokes = snap.strokes,
            shapes = snap.shapes,
            texts = snap.texts,
            notes = snap.notes
        )
        docs[activeTab] = doc.copy(pages = pages, isModified = true)
    }

    fun doRedo() {
        val snap = redoStack.removeLastOrNull() ?: return
        val doc = docs.getOrNull(activeTab) ?: return
        val cur = doc.pages.getOrNull(snap.pageIndex) ?: return
        undoStack.add(UndoSnapshot(snap.pageIndex, cur.strokes, cur.shapes, cur.texts, cur.notes))
        val pages = doc.pages.toMutableList()
        pages[snap.pageIndex] = cur.copy(
            strokes = snap.strokes,
            shapes = snap.shapes,
            texts = snap.texts,
            notes = snap.notes
        )
        docs[activeTab] = doc.copy(pages = pages, isModified = true)
    }

    fun saveNow(silent: Boolean = false) {
        val doc = docs.getOrNull(activeTab) ?: return
        scope.launch {
            val res = repository.saveDocument(doc)
            res.onSuccess { savedFile ->
                updateActiveDoc { it.copy(ubzPath = savedFile.absolutePath, isModified = false) }
                if (!silent) showToast("Guardado (${savedFile.name})")
            }.onFailure {
                if (!silent) showToast("Error al guardar")
            }
        }
    }

    // Silent autosave every 2 minutes
    LaunchedEffect(Unit) {
        while (true) {
            delay(120_000L)
            val doc = docs.getOrNull(activeTab)
            if (doc != null && doc.isModified && !doc.isPdf) {
                saveNow(silent = true)
            }
        }
    }

    val chromeBg = if (darkChrome) Color(0xFF20242B) else Color(0xFFF1F5F9)
    val chromeBarBg = if (darkChrome) Color(0xFF2B303A) else Color(0xFFE2E8F0)
    val chromeText = if (darkChrome) Color(0xFFF1F5F9) else Color(0xFF1E293B)

    Box(modifier = Modifier.fillMaxSize().background(chromeBg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. FIXED TOP MENU BAR: [Menú] [3 Modos] [Tabs] ... [Guardado] [Oscuro] [Solo lápiz] [Bloquear] [Ocultar barra]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(chromeBarBg)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Menú button
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF3E4652))
                        .clickable { showMainMenu = !showMainMenu }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Menu, contentDescription = "Menú", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Menú", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.width(8.dp))

                // 3 Fixed Mode Icons: Pizarra, Doble Pizarra, Lectura
                ModeIconButton(
                    icon = Icons.Default.ViewAgenda,
                    label = "Pizarra",
                    selected = appMode == AppMode.BOARD,
                    tint = chromeText
                ) { appMode = AppMode.BOARD }

                ModeIconButton(
                    icon = Icons.Default.ViewColumn,
                    label = "Doble pizarra",
                    selected = appMode == AppMode.DUAL_BOARD,
                    tint = chromeText
                ) { appMode = AppMode.DUAL_BOARD }

                ModeIconButton(
                    icon = Icons.Default.ChromeReaderMode,
                    label = "Lectura",
                    selected = appMode == AppMode.READING,
                    tint = chromeText
                ) { appMode = AppMode.READING }

                Spacer(Modifier.width(10.dp))

                // Document Tabs (preserving zoom/pan per document!)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    docs.forEachIndexed { idx, d ->
                        val isCur = idx == activeTab
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (isCur) Color(0xFF2F5FA8) else Color(0x3364748B))
                                .clickable {
                                    activeTab = idx
                                    selectedIds = emptySet()
                                    boardViewRef?.setTransform(d.zoom, d.panX, d.panY)
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = d.name + if (d.isModified) " •" else "",
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Status notice ("Guardado", etc.)
                statusNotice?.let { msg ->
                    Text(
                        text = msg,
                        color = Color(0xFF86EFAC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Quick Save button
                IconButton(onClick = { saveNow(false) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Save, contentDescription = "Guardar", tint = chromeText, modifier = Modifier.size(20.dp))
                }

                // Dark mode
                IconButton(onClick = { darkChrome = !darkChrome }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.DarkMode,
                        contentDescription = "Modo oscuro",
                        tint = if (darkChrome) Color(0xFFF6D77A) else chromeText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Solo lápiz (Icon only: blue pen vs red crossed-out pen!)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (penOnly) Color(0xFF2F5FA8) else Color.Transparent)
                        .clickable { penOnly = !penOnly }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PenOnlyStatusIcon(enabled = penOnly, sizeDp = 20.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("Solo lápiz", color = if (penOnly) Color.White else chromeText, fontSize = 12.sp)
                }

                // Lock canvas / PDF
                IconButton(onClick = { canvasLocked = !canvasLocked }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (canvasLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Bloquear",
                        tint = if (canvasLocked) Color(0xFF4ADE80) else chromeText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Toggle toolbar
                IconButton(onClick = { toolBarHidden = !toolBarHidden }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (toolBarHidden) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = "Ocultar barra",
                        tint = chromeText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 2. TOP TOOL OPTIONS BAR (finger-scrollable horizontally!)
            if (!toolBarHidden) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(chromeBg)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Undo / Redo
                    IconButton(onClick = { doUndo() }, enabled = undoStack.isNotEmpty()) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Deshacer",
                            tint = if (undoStack.isNotEmpty()) Color(0xFFF59E0B) else Color(0xFF64748B)
                        )
                    }
                    IconButton(onClick = { doRedo() }, enabled = redoStack.isNotEmpty()) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Rehacer",
                            tint = if (redoStack.isNotEmpty()) Color(0xFFF59E0B) else Color(0xFF64748B)
                        )
                    }

                    // Contextual options by active tool or Reading mode
                    if (appMode == AppMode.READING) {
                        ReadingToneButton("Normal", readingTone == ReadingTone.NORMAL) { readingTone = ReadingTone.NORMAL }
                        ReadingToneButton("Sepia", readingTone == ReadingTone.SEPIA) { readingTone = ReadingTone.SEPIA }
                        ReadingToneButton("Oscuro", readingTone == ReadingTone.DARK) { readingTone = ReadingTone.DARK }
                        Button(
                            onClick = {
                                val textToRead = activePage.texts.joinToString(". ") { it.text }
                                    .ifBlank { activePage.notes.joinToString(". ") { it.text } }
                                    .ifBlank { "No hay texto escrito en esta página para leer en voz alta." }
                                tts?.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "mb_read")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Leer en voz alta", fontSize = 12.sp)
                        }
                    } else {
                        when (activeTool) {
                            ToolKind.PEN, ToolKind.MARKER, ToolKind.HIGHLIGHT -> {
                                if (activeTool == ToolKind.PEN) {
                                    PenStyle.entries.forEach { st ->
                                        val sel = penStyle == st
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) Color(0xFF334155) else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (sel) Color(0xFF60A5FA) else Color.Transparent,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable { penStyle = st }
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            VerticalPenIcon(style = st, inkColor = Color(penColor), modifier = Modifier.size(28.dp))
                                            Text(st.labelEs, color = chromeText, fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                }

                                // Size slider
                                Column(modifier = Modifier.width(110.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Tamaño ${penWidth.roundToInt()} pt", color = chromeText, fontSize = 10.sp)
                                    Slider(
                                        value = penWidth,
                                        onValueChange = { penWidth = it },
                                        valueRange = 1.5f..28f,
                                        modifier = Modifier.height(24.dp)
                                    )
                                }

                                // Color swatches
                                STANDARD_COLORS.forEach { col ->
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(col))
                                            .border(
                                                if (penColor == col) 2.5.dp else 1.dp,
                                                if (penColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                                                CircleShape
                                            )
                                            .clickable { penColor = col }
                                    )
                                }
                            }

                            ToolKind.SHAPE -> {
                                ShapeKind.entries.forEach { sk ->
                                    val sel = shapeKind == sk
                                    TextButton(
                                        onClick = { shapeKind = sk },
                                        colors = ButtonDefaults.textButtonColors(
                                            containerColor = if (sel) Color(0xFF2F5FA8) else Color.Transparent,
                                            contentColor = Color.White
                                        )
                                    ) { Text(sk.labelEs, fontSize = 12.sp) }
                                }
                                STANDARD_COLORS.take(6).forEach { col ->
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(col))
                                            .border(
                                                if (penColor == col) 2.5.dp else 1.dp,
                                                if (penColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                                                CircleShape
                                            )
                                            .clickable { penColor = col }
                                    )
                                }
                            }

                            ToolKind.SELECTOR -> {
                                Button(
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) {
                                            val toDelete = selectedIds
                                            updateActivePage { p ->
                                                p.copy(strokes = p.strokes.filterNot { it.id in toDelete })
                                            }
                                            selectedIds = emptySet()
                                        }
                                    },
                                    enabled = selectedIds.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Borrar (${selectedIds.size})", fontSize = 13.sp)
                                }
                            }

                            ToolKind.SPOTLIGHT -> {
                                val isSpot = spotlightActive && spotlightMode == SpotlightMode.SPOTLIGHT
                                val isMag = spotlightActive && spotlightMode == SpotlightMode.MAGNIFIER
                                TextButton(
                                    onClick = {
                                        if (isSpot) spotlightActive = false
                                        else {
                                            spotlightMode = SpotlightMode.SPOTLIGHT
                                            spotlightActive = true
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColors(
                                        containerColor = if (isSpot) Color(0xFF2F5FA8) else Color(0xFF334155),
                                        contentColor = Color.White
                                    )
                                ) { Text("Foco", fontSize = 13.sp) }

                                TextButton(
                                    onClick = {
                                        if (isMag) spotlightActive = false
                                        else {
                                            spotlightMode = SpotlightMode.MAGNIFIER
                                            spotlightActive = true
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColors(
                                        containerColor = if (isMag) Color(0xFF2F5FA8) else Color(0xFF334155),
                                        contentColor = Color.White
                                    )
                                ) { Text("Lupa", fontSize = 13.sp) }

                                Column(modifier = Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Radio ${spotlightRadius.roundToInt()} px", color = chromeText, fontSize = 10.sp)
                                    Slider(
                                        value = spotlightRadius,
                                        onValueChange = { spotlightRadius = it },
                                        valueRange = 80f..340f,
                                        modifier = Modifier.height(24.dp)
                                    )
                                }
                            }

                            ToolKind.MEASURE -> {
                                listOf(
                                    MeasureMode.CALIBRATE to "Referencia (1 m)",
                                    MeasureMode.DISTANCE to "Distancia",
                                    MeasureMode.PERIMETER to "Perímetro",
                                    MeasureMode.AREA to "Área"
                                ).forEach { (m, label) ->
                                    val sel = measureMode == m
                                    TextButton(
                                        onClick = { measureMode = if (sel) MeasureMode.NONE else m },
                                        colors = ButtonDefaults.textButtonColors(
                                            containerColor = if (sel) Color(0xFFD97706) else Color(0xFF334155),
                                            contentColor = Color.White
                                        )
                                    ) { Text(label, fontSize = 12.sp) }
                                }
                                measureReadout?.let { res ->
                                    Text(
                                        text = res,
                                        color = Color(0xFFFDE68A),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }
                            }

                            else -> {
                                Text(
                                    text = when (activeTool) {
                                        ToolKind.TEXT -> "Toca el lienzo para escribir texto"
                                        ToolKind.NOTE -> "Toca el lienzo para agregar una nota"
                                        ToolKind.ERASER -> "Desliza sobre los trazos para borrar"
                                        ToolKind.HAND -> "Arrastra para mover · Pellizca para hacer zoom"
                                        ToolKind.LASER -> "Puntero láser activo"
                                        else -> ""
                                    },
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    // Page navigation + Add Page + Template Style + Clear Page
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = {
                                if (activeDoc.currentPageIndex > 0) {
                                    updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex - 1) }
                                }
                            },
                            enabled = activeDoc.currentPageIndex > 0,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Anterior", tint = chromeText)
                        }
                        Text(
                            text = "${activeDoc.currentPageIndex + 1} / ${activeDoc.pages.size}",
                            color = chromeText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(
                            onClick = {
                                if (activeDoc.currentPageIndex < activeDoc.pages.lastIndex) {
                                    updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex + 1) }
                                }
                            },
                            enabled = activeDoc.currentPageIndex < activeDoc.pages.lastIndex,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Siguiente", tint = chromeText)
                        }
                        if (!activeDoc.isPdf) {
                            IconButton(
                                onClick = {
                                    updateActiveDoc { d ->
                                        val newPage = BoardPage(
                                            index = d.pages.size,
                                            background = d.currentPage.background,
                                            backgroundColor = d.currentPage.backgroundColor,
                                            gridSize = d.currentPage.gridSize
                                        )
                                        d.copy(pages = d.pages + newPage, currentPageIndex = d.pages.size, isModified = true)
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Agregar página", tint = Color(0xFF4ADE80))
                            }
                        }
                        IconButton(onClick = { showTemplateSheet = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.GridOn, contentDescription = "Estilo plantilla", tint = chromeText)
                        }
                        IconButton(
                            onClick = {
                                updateActivePage { p ->
                                    p.copy(strokes = emptyList(), shapes = emptyList(), texts = emptyList(), notes = emptyList())
                                }
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Limpiar página", tint = Color(0xFFF87171))
                        }
                    }
                }
            }

            // 3. MAIN GPU BOARD AREA (Single, Dual Board, or Reading)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Primary GPU Canvas
                    AndroidView(
                        factory = { ctx ->
                            GpuBoardView(ctx).also { v -> boardViewRef = v }
                        },
                        update = { view ->
                            view.page = activePage
                            view.pdfBitmap = currentPdfBitmap
                            view.activeTool = activeTool
                            view.penStyle = penStyle
                            view.penColor = penColor
                            view.penWidth = penWidth
                            view.penAlpha = penAlpha
                            view.shapeKind = shapeKind
                            view.penOnly = penOnly
                            view.canvasLocked = canvasLocked
                            view.readingTone = if (appMode == AppMode.READING) readingTone else ReadingTone.NORMAL
                            view.spotlightActive = spotlightActive
                            view.spotlightMode = spotlightMode
                            view.spotlightRadiusPx = spotlightRadius
                            view.measureMode = measureMode
                            view.selectedStrokeIds = selectedIds

                            view.onStrokeCommitted = { stroke ->
                                updateActivePage { p -> p.copy(strokes = p.strokes + stroke) }
                            }
                            view.onShapeCommitted = { shape ->
                                updateActivePage { p -> p.copy(shapes = p.shapes + shape) }
                            }
                            view.onEraseStrokeIds = { hitIds ->
                                updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in hitIds }) }
                            }
                            view.onTapForText = { x, y -> pendingTextPos = x to y }
                            view.onTapForNote = { x, y -> pendingNotePos = x to y }
                            view.onSelectionChanged = { ids -> selectedIds = ids }
                            view.onTransformChanged = { z, px, py ->
                                updateActiveDoc { it.copy(zoom = z, panX = px, panY = py) }
                            }
                            view.onMeasureCalibrated = {
                                measureMode = MeasureMode.DISTANCE
                                showToast("Referencia calibrada (1 m)")
                            }
                            view.onMeasureResultChanged = { readout -> measureReadout = readout }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )

                    // Second split board when Dual Board mode is active
                    if (appMode == AppMode.DUAL_BOARD) {
                        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(Color(0xFF475569)))
                        val secondDoc = docs.getOrElse(if (docs.size > 1) (activeTab + 1) % docs.size else 0) { activeDoc }
                        AndroidView(
                            factory = { ctx -> GpuBoardView(ctx) },
                            update = { view ->
                                view.page = secondDoc.currentPage
                                view.activeTool = ToolKind.HAND
                                view.penOnly = true
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }

                // 4. RIGHT SIDE STYLUS TOOLBAR (Keyboard/Text FIRST, before Pen!)
                if (appMode != AppMode.READING) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xE820242B))
                            .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        SideToolButton(Icons.Default.Keyboard, "Escribir", activeTool == ToolKind.TEXT) { activeTool = ToolKind.TEXT }
                        SideToolButton(Icons.Default.Edit, "Lápiz", activeTool == ToolKind.PEN) { activeTool = ToolKind.PEN }
                        SideToolButton(Icons.Default.AutoFixHigh, "Borrador", activeTool == ToolKind.ERASER) { activeTool = ToolKind.ERASER }
                        SideToolButton(Icons.Default.BorderColor, "Resaltador", activeTool == ToolKind.MARKER) { activeTool = ToolKind.MARKER }
                        SideToolButton(Icons.Default.Highlight, "Láser", activeTool == ToolKind.LASER) { activeTool = ToolKind.LASER }
                        SideToolButton(Icons.Default.FlashlightOn, "Foco/Lupa", activeTool == ToolKind.SPOTLIGHT) {
                            activeTool = ToolKind.SPOTLIGHT
                            spotlightActive = true
                        }
                        SideToolButton(Icons.Default.SelectAll, "Selección", activeTool == ToolKind.SELECTOR) { activeTool = ToolKind.SELECTOR }
                        SideToolButton(Icons.Default.PanTool, "Mano", activeTool == ToolKind.HAND) { activeTool = ToolKind.HAND }
                        SideToolButton(Icons.Default.StickyNote2, "Nota", activeTool == ToolKind.NOTE) { activeTool = ToolKind.NOTE }
                        SideToolButton(Icons.Default.Category, "Formas", activeTool == ToolKind.SHAPE) { activeTool = ToolKind.SHAPE }
                        SideToolButton(Icons.Default.Straighten, "Medir", activeTool == ToolKind.MEASURE) {
                            activeTool = ToolKind.MEASURE
                            if (measureMode == MeasureMode.NONE) measureMode = MeasureMode.CALIBRATE
                        }
                        SideToolButton(Icons.Default.CameraAlt, "Captura", false) {
                            val bmp = boardViewRef?.captureVisibleBitmap()
                            if (bmp != null) {
                                scope.launch {
                                    val ok = repository.saveScreenshotToGallery(bmp)
                                    bmp.recycle()
                                    showToast(if (ok) "Captura guardada en Pictures/Screenshots" else "No se pudo guardar la captura")
                                }
                            }
                        }
                    }
                }

                // 5. BOTTOM-RIGHT ZOOM PILL
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 68.dp, bottom = 14.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xE020242B))
                        .border(1.dp, Color(0xFF3B4352), RoundedCornerShape(10.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { boardViewRef?.zoomBy(0.85f) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) {
                        Text("−", color = Color.White, fontSize = 18.sp)
                    }
                    Text(
                        text = "${(activeDoc.zoom * 100).roundToInt()} %",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { boardViewRef?.fitPageToView() }
                            .padding(horizontal = 8.dp)
                    )
                    TextButton(onClick = { boardViewRef?.zoomBy(1.18f) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) {
                        Text("+", color = Color.White, fontSize = 18.sp)
                    }
                }
            }
        }

        // 6. NATIVE 2-COLUMN TOUCH MENU OVERLAY (zero Qt::Popup bugs!)
        if (showMainMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showMainMenu = false }
            ) {
                Row(
                    modifier = Modifier
                        .padding(top = 50.dp, start = 10.dp)
                        .width(520.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(14.dp))
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier
                            .width(150.dp)
                            .background(Color(0xFF262E3A))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Master Board", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(6.dp))
                        Text("Nativo Android", color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MenuActionCard("Volver al inicio (Proyectos)", Icons.Default.Home) {
                            showMainMenu = false
                            saveNow(silent = true)
                            onReturnToHub()
                        }
                        MenuActionCard("Abrir PDF / Archivo", Icons.Default.PictureAsPdf) {
                            showMainMenu = false
                            onRequestOpenPdf()
                        }
                        MenuActionCard("Guardar proyecto (.ubz)", Icons.Default.Save) {
                            showMainMenu = false
                            saveNow(false)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MenuActionCard("Exportar PNG", Icons.Default.CameraAlt, Modifier.weight(1f)) {
                                showMainMenu = false
                                scope.launch {
                                    val ok = repository.exportPageAsImage(activePage, Bitmap.CompressFormat.PNG, activeDoc.name)
                                    showToast(if (ok) "PNG guardado en Pictures/MasterBoard" else "Error al exportar PNG")
                                }
                            }
                            MenuActionCard("Exportar PDF", Icons.Default.PictureAsPdf, Modifier.weight(1f)) {
                                showMainMenu = false
                                scope.launch {
                                    val ok = repository.exportDocumentAsPdf(activeDoc)
                                    showToast(if (ok) "PDF guardado en Documents/MasterBoard" else "Error al exportar PDF")
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MenuActionCard("Acerca de", Icons.Default.Home, Modifier.weight(1f)) {
                                showMainMenu = false
                                showAboutDialog = true
                            }
                            MenuActionCard("Actualizar (GitHub)", Icons.Default.Add, Modifier.weight(1f)) {
                                showMainMenu = false
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/inversorchileno/MasterBoard/releases/tag/android-native-preview")
                                )
                                context.startActivity(intent)
                            }
                        }
                    }
                }
            }
        }

        // 7. TEMPLATE & GRID STYLE OVERLAY (prominent red top-right X!)
        if (showTemplateSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .clickable { showTemplateSheet = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(560.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF20242B))
                        .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(16.dp))
                        .clickable(enabled = false) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Estilo de hoja y cuadrícula", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626))
                                .clickable { showTemplateSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }

                    // Background pattern
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            PageBackground.PLAIN to "Lisa",
                            PageBackground.GRID to "Cuadrícula",
                            PageBackground.RULED to "Líneas",
                            PageBackground.SEYES to "Seyes"
                        ).forEach { (bg, lbl) ->
                            val sel = activePage.background == bg
                            Button(
                                onClick = { updateActivePage(recordUndo = false) { it.copy(background = bg) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (sel) Color(0xFF2F5FA8) else Color(0xFF334155)
                                )
                            ) { Text(lbl, fontSize = 13.sp) }
                        }
                    }

                    // Page colors
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Color de hoja:", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                        PAGE_COLORS.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(col))
                                    .border(
                                        if (activePage.backgroundColor == col) 2.5.dp else 1.dp,
                                        if (activePage.backgroundColor == col) Color(0xFF60A5FA) else Color(0xFF94A3B8),
                                        CircleShape
                                    )
                                    .clickable { updateActivePage(recordUndo = false) { it.copy(backgroundColor = col) } }
                            )
                        }
                    }

                    // Grid size + intermediate lines
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tamaño cuadrícula: ${activePage.gridSize.roundToInt()} px", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                        Spacer(Modifier.width(12.dp))
                        Slider(
                            value = activePage.gridSize,
                            onValueChange = { sz -> updateActivePage(recordUndo = false) { it.copy(gridSize = sz) } },
                            valueRange = 20f..100f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = activePage.intermediateLines,
                            onCheckedChange = { on -> updateActivePage(recordUndo = false) { it.copy(intermediateLines = on) } }
                        )
                        Text("Dibujar líneas intermedias de la cuadrícula", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                    }
                }
            }
        }
    }

    // Native Text Input Dialog (instant, uses physical keyboard if connected!)
    pendingTextPos?.let { (tx, ty) ->
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextPos = null },
            title = { Text("Escribir texto") },
            text = {
                OutlinedTextField(
                    value = txt,
                    onValueChange = { txt = it },
                    placeholder = { Text("Escribe aquí...") },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (txt.isNotBlank()) {
                        updateActivePage { p ->
                            p.copy(texts = p.texts + TextItem(x = tx, y = ty, text = txt, color = penColor))
                        }
                    }
                    pendingTextPos = null
                }) { Text("Insertar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPos = null }) { Text("Cancelar") }
            }
        )
    }

    // Native Sticky Note Dialog
    pendingNotePos?.let { (nx, ny) ->
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingNotePos = null },
            title = { Text("Añadir nota") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Texto de la nota...") },
                    minLines = 3
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (noteText.isNotBlank()) {
                        updateActivePage { p ->
                            p.copy(notes = p.notes + NoteItem(x = nx, y = ny, text = noteText))
                        }
                    }
                    pendingNotePos = null
                }) { Text("Guardar nota") }
            },
            dismissButton = {
                TextButton(onClick = { pendingNotePos = null }) { Text("Cancelar") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Master Board (Nativo Android)") },
            text = {
                Text(
                    "Versión nativa construida desde cero en Kotlin + Jetpack Compose + lienzo GPU para lograr fluidez real en tablets Android, manteniendo compatibilidad con proyectos .ubz de Master Board Windows."
                )
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) { Text("Aceptar") }
            }
        )
    }
}

@Composable
private fun ModeIconButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Color.White else tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun SideToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Color.White else Color(0xFFCBD5E1), modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun ReadingToneButton(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) Color(0xFF2F5FA8) else Color(0xFF334155),
            contentColor = Color.White
        )
    ) { Text(label, fontSize = 12.sp) }
}

@Composable
private fun MenuActionCard(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFDDE3EC), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFF2F5FA8), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color(0xFF1F2937), fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

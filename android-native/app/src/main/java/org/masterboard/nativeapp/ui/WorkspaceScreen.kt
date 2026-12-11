package org.masterboard.nativeapp.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.masterboard.nativeapp.R
import org.masterboard.nativeapp.data.AudioRecorderEngine
import org.masterboard.nativeapp.data.PdfPageRenderer
import org.masterboard.nativeapp.data.PreferencesStore
import org.masterboard.nativeapp.data.UbzRepository
import org.masterboard.nativeapp.model.AppMode
import org.masterboard.nativeapp.model.AttachmentItem
import org.masterboard.nativeapp.model.AudioMarkItem
import org.masterboard.nativeapp.model.BarEdge
import org.masterboard.nativeapp.model.BarStyleConfig
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.CommentItem
import org.masterboard.nativeapp.model.EMOJIS_LIST
import org.masterboard.nativeapp.model.EmojiItem
import org.masterboard.nativeapp.model.LASER_COLORS
import org.masterboard.nativeapp.model.MeasureMode
import org.masterboard.nativeapp.model.NOTE_COLORS
import org.masterboard.nativeapp.model.NoteItem
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.ReadingTone
import org.masterboard.nativeapp.model.STANDARD_COLORS
import org.masterboard.nativeapp.model.STAMPS_LIST
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.StampItem
import org.masterboard.nativeapp.model.TextItem
import org.masterboard.nativeapp.model.ToolKind
import org.masterboard.nativeapp.model.UndoSnapshot
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private const val RELEASE_PAGE_URL =
    "https://github.com/inversorchileno/MasterBoard/releases/tag/android-native-preview"
private const val GITHUB_REPO_URL =
    "https://github.com/inversorchileno/MasterBoard"

@Composable
fun WorkspaceScreen(
    initialDocs: List<BoardDocument>,
    repository: UbzRepository,
    pdfRenderer: PdfPageRenderer,
    prefsStore: PreferencesStore,
    audioEngine: AudioRecorderEngine,
    onReturnToHub: () -> Unit,
    onRequestOpenPdf: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Open documents & tabs
    val docs = remember { mutableStateListOf<BoardDocument>().apply { addAll(initialDocs) } }
    var activeDocIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialDocs) {
        if (initialDocs.size > docs.size) {
            for (i in docs.size until initialDocs.size) {
                docs.add(initialDocs[i])
            }
            activeDocIdx = docs.lastIndex
        }
    }

    val activeDoc = docs.getOrElse(activeDocIdx) { docs.first() }
    val activePage = activeDoc.currentPage

    // Persisted Master Board customization & preferences
    var barStyle by remember { mutableStateOf(prefsStore.loadBarStyle()) }
    var hiddenTools by remember { mutableStateOf(prefsStore.loadHiddenTools()) }
    var toolOrder by remember { mutableStateOf(prefsStore.loadToolOrder()) }
    var darkChrome by remember { mutableStateOf(prefsStore.darkMode) }
    var penOnly by remember { mutableStateOf(prefsStore.penOnly) }
    var showRulers by remember { mutableStateOf(prefsStore.showRulers) }
    var autoSaveMinutes by remember { mutableIntStateOf(prefsStore.autoSaveMinutes) }
    var pageFlow by remember { mutableStateOf(prefsStore.pageFlow) }
    var weekStartsOnSunday by remember { mutableStateOf(prefsStore.weekStartsOnSunday) }

    // Modes & chrome state
    var appMode by remember { mutableStateOf(AppMode.BOARD) }
    var readingTone by remember { mutableStateOf(ReadingTone.NORMAL) }
    var canvasLocked by remember { mutableStateOf(false) }
    var toolbarHidden by remember { mutableStateOf(false) }
    var barAutoHiddenCollapsed by remember { mutableStateOf(false) }

    // Active tool & parameters
    var activeTool by remember { mutableStateOf(ToolKind.PEN) }
    var penStyle by remember { mutableStateOf(PenStyle.BALLPOINT) }
    var penColor by remember { mutableIntStateOf(STANDARD_COLORS[0]) }
    var penWidth by remember { mutableFloatStateOf(5f) }
    var penAlpha by remember { mutableFloatStateOf(1f) }
    var laserColor by remember { mutableIntStateOf(LASER_COLORS[0]) }
    var shapeKind by remember { mutableStateOf(ShapeKind.RECTANGLE) }
    var shapeFillColor by remember { mutableIntStateOf(AColor.TRANSPARENT) }
    var shapeDashed by remember { mutableStateOf(false) }
    var textSizeSp by remember { mutableFloatStateOf(24f) }
    var textBold by remember { mutableStateOf(false) }
    var noteBgColor by remember { mutableIntStateOf(NOTE_COLORS[0]) }
    var selectedStampIdx by remember { mutableIntStateOf(0) }
    var stampSize by remember { mutableFloatStateOf(1f) }
    var selectedEmoji by remember { mutableStateOf(EMOJIS_LIST[0]) }
    var emojiSizePx by remember { mutableFloatStateOf(64f) }
    var showComments by remember { mutableStateOf(true) }

    // Spotlight / Magnifier
    var spotlightActive by remember { mutableStateOf(false) }
    var spotlightMode by remember { mutableStateOf(SpotlightMode.SPOTLIGHT) }
    var spotlightRadius by remember { mutableFloatStateOf(180f) }
    var spotlightDarkness by remember { mutableFloatStateOf(0.72f) }
    var magnifierZoom by remember { mutableFloatStateOf(2.2f) }

    // Measure
    var measureMode by remember { mutableStateOf(MeasureMode.NONE) }
    var measureUnit by remember { mutableStateOf("m") }
    var measurePpu by remember { mutableFloatStateOf(0f) }
    var measureResultText by remember { mutableStateOf<String?>(null) }

    // Selection & Undo/Redo
    var selectedStrokeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val undoStack = remember { mutableStateListOf<UndoSnapshot>() }
    val redoStack = remember { mutableStateListOf<UndoSnapshot>() }

    // Overlays, panels & dialogs
    var showMainMenu by remember { mutableStateOf(false) }
    var menuCategory by remember { mutableStateOf("Inicio") }
    var showCustomizeVisibility by remember { mutableStateOf(false) }
    var showFloatingOptions by remember { mutableStateOf(false) }
    var showTemplateStyle by remember { mutableStateOf(false) }
    var showBarStyleDialog by remember { mutableStateOf(false) }
    var showMoveItemsDialog by remember { mutableStateOf(false) }
    var showPreferencesDialog by remember { mutableStateOf(false) }
    var showShortcutsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var pendingAudioPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var activeWebPanel by remember { mutableStateOf<WebPanelKind?>(null) }
    var showPdfOutline by remember { mutableStateOf(false) }
    var showPdfSearch by remember { mutableStateOf(false) }
    var pdfSearchQuery by remember { mutableStateOf("") }
    var showNewBoardDialog by remember { mutableStateOf(false) }
    var newBoardName by remember { mutableStateOf("") }
    var pendingTextPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingNotePoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingCommentPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingAttachmentPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dialogTextInput by remember { mutableStateOf("") }
    var dialogUrlInput by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // PDF bitmaps
    var primaryPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var secondaryPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var boardViewRef by remember { mutableStateOf<GpuBoardView?>(null) }

    // Android native TTS
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsEngine?.language = Locale("es", "CL")
            }
        }
        ttsEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    fun showNotice(msg: String) {
        statusNotice = msg
        scope.launch {
            delay(2600)
            if (statusNotice == msg) statusNotice = null
        }
    }

    fun updateActiveDoc(transform: (BoardDocument) -> BoardDocument) {
        val current = docs.getOrElse(activeDocIdx) { return }
        docs[activeDocIdx] = transform(current)
    }

    fun snapshotForUndo(page: BoardPage) {
        undoStack.add(
            UndoSnapshot(
                pageIndex = page.index,
                strokes = page.strokes,
                shapes = page.shapes,
                texts = page.texts,
                notes = page.notes,
                stamps = page.stamps,
                emojis = page.emojis,
                comments = page.comments,
                audios = page.audios,
                attachments = page.attachments
            )
        )
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun updateActivePage(recordUndo: Boolean = true, transform: (BoardPage) -> BoardPage) {
        val doc = docs.getOrElse(activeDocIdx) { return }
        val page = doc.currentPage
        if (recordUndo) snapshotForUndo(page)
        val newPages = doc.pages.toMutableList()
        newPages[doc.currentPageIndex] = transform(page)
        docs[activeDocIdx] = doc.copy(pages = newPages, isModified = true)
    }

    fun performUndo() {
        val snap = undoStack.removeLastOrNull() ?: return
        val doc = docs.getOrElse(activeDocIdx) { return }
        val cur = doc.currentPage
        redoStack.add(
            UndoSnapshot(
                cur.index, cur.strokes, cur.shapes, cur.texts, cur.notes,
                cur.stamps, cur.emojis, cur.comments, cur.audios, cur.attachments
            )
        )
        val newPages = doc.pages.toMutableList()
        val idx = doc.currentPageIndex
        newPages[idx] = cur.copy(
            strokes = snap.strokes,
            shapes = snap.shapes,
            texts = snap.texts,
            notes = snap.notes,
            stamps = snap.stamps,
            emojis = snap.emojis,
            comments = snap.comments,
            audios = snap.audios,
            attachments = snap.attachments
        )
        docs[activeDocIdx] = doc.copy(pages = newPages, isModified = true)
    }

    fun performRedo() {
        val snap = redoStack.removeLastOrNull() ?: return
        val doc = docs.getOrElse(activeDocIdx) { return }
        val cur = doc.currentPage
        undoStack.add(
            UndoSnapshot(
                cur.index, cur.strokes, cur.shapes, cur.texts, cur.notes,
                cur.stamps, cur.emojis, cur.comments, cur.audios, cur.attachments
            )
        )
        val newPages = doc.pages.toMutableList()
        val idx = doc.currentPageIndex
        newPages[idx] = cur.copy(
            strokes = snap.strokes,
            shapes = snap.shapes,
            texts = snap.texts,
            notes = snap.notes,
            stamps = snap.stamps,
            emojis = snap.emojis,
            comments = snap.comments,
            audios = snap.audios,
            attachments = snap.attachments
        )
        docs[activeDocIdx] = doc.copy(pages = newPages, isModified = true)
    }

    fun saveCurrentDocument(silent: Boolean = false) {
        val doc = docs.getOrElse(activeDocIdx) { return }
        scope.launch {
            val targetDoc = if (doc.ubzPath == null) {
                val file = repository.newProjectFile(doc.name)
                doc.copy(ubzPath = file.absolutePath)
            } else doc
            repository.saveDocument(targetDoc).onSuccess {
                docs[activeDocIdx] = targetDoc.copy(isModified = false)
                if (!silent) showNotice("Guardado (${targetDoc.name}.ubz)")
            }.onFailure {
                if (!silent) showNotice("Error al guardar: ${it.message}")
            }
        }
    }

    fun captureToSystemScreenshots() {
        val bmp = boardViewRef?.renderPageBitmap() ?: return
        val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_p${activeDoc.currentPageIndex + 1}")
        showNotice(if (ok) "Captura guardada en Imágenes / Screenshots" else "No se pudo guardar la captura")
    }

    fun readPageAloud() {
        if (isSpeaking) {
            ttsEngine?.stop()
            isSpeaking = false
            showNotice("Lectura detenida")
            return
        }
        val combined = buildString {
            activePage.texts.forEach { append(it.text).append(". ") }
            activePage.notes.forEach { append(it.text).append(". ") }
            activePage.comments.forEach { append(it.text).append(". ") }
        }.trim()
        if (combined.isBlank()) {
            showNotice("No hay texto ni notas en esta página para leer")
            return
        }
        isSpeaking = true
        ttsEngine?.speak(combined, TextToSpeech.QUEUE_FLUSH, null, "mb_read")
        showNotice("Leyendo página en voz alta...")
    }

    fun selectTool(tool: ToolKind) {
        if (tool == ToolKind.SCREENSHOT) {
            captureToSystemScreenshots()
            return
        }
        if (tool == ToolKind.AI) {
            activeWebPanel = if (activeWebPanel == WebPanelKind.AI) null else WebPanelKind.AI
            activeTool = tool
            return
        }
        if (tool == ToolKind.SOUND) {
            activeTool = tool
            pendingAudioPoint = (activePage.width * 0.5f) to (activePage.height * 0.5f)
            showAudioDialog = true
            return
        }
        if (tool == ToolKind.VOICE) {
            activeTool = tool
            readPageAloud()
            return
        }
        if (tool == ToolKind.SPOTLIGHT) {
            if (activeTool == ToolKind.SPOTLIGHT && spotlightActive) {
                spotlightActive = false
                showFloatingOptions = false
            } else {
                activeTool = ToolKind.SPOTLIGHT
                spotlightActive = true
            }
            return
        }

        // Second tap on active tool opens floating options popover (Windows parity)
        if (activeTool == tool) {
            showFloatingOptions = !showFloatingOptions
        } else {
            activeTool = tool
            showFloatingOptions = false
            spotlightActive = false
            if (tool != ToolKind.MEASURE) measureMode = MeasureMode.NONE
            else if (measureMode == MeasureMode.NONE) measureMode = MeasureMode.CALIBRATE
            if (tool == ToolKind.ARROW) shapeKind = ShapeKind.ARROW
        }
    }

    // Load PDF pages
    LaunchedEffect(activeDoc.pdfUri, activeDoc.currentPageIndex, activeDoc.zoom) {
        val uri = activeDoc.pdfUri
        val pIdx = activePage.pdfPageIndex
        primaryPdfBitmap = if (uri != null && pIdx != null) {
            pdfRenderer.renderPage(uri, pIdx, activeDoc.zoom)
        } else null
    }

    val secondDoc = if (docs.size > 1) docs[(activeDocIdx + 1) % docs.size] else activeDoc
    LaunchedEffect(appMode, secondDoc.pdfUri, secondDoc.currentPageIndex) {
        if (appMode == AppMode.DUAL_BOARD) {
            val uri = secondDoc.pdfUri
            val pIdx = secondDoc.currentPage.pdfPageIndex
            secondaryPdfBitmap = if (uri != null && pIdx != null) {
                pdfRenderer.renderPage(uri, pIdx, secondDoc.zoom)
            } else null
        } else {
            secondaryPdfBitmap = null
        }
    }

    // Autosave loop respecting Preferences
    LaunchedEffect(activeDoc.id, autoSaveMinutes) {
        while (true) {
            delay(autoSaveMinutes * 60_000L)
            val doc = docs.getOrNull(activeDocIdx)
            if (doc != null && doc.isModified && doc.ubzPath != null) {
                saveCurrentDocument(silent = true)
            }
        }
    }

    // Android Back button
    BackHandler {
        when {
            showMainMenu -> showMainMenu = false
            showTemplateStyle -> showTemplateStyle = false
            showFloatingOptions -> showFloatingOptions = false
            activeWebPanel != null -> activeWebPanel = null
            showPdfOutline -> showPdfOutline = false
            showPdfSearch -> showPdfSearch = false
            spotlightActive -> spotlightActive = false
            else -> {
                saveCurrentDocument(silent = true)
                onReturnToHub()
            }
        }
    }

    // Exact Master Board palette
    val topBarBg = if (darkChrome) Color(0xFF323232) else Color(0xFFE8ECF2)
    val optionsBarBg = if (darkChrome) Color(0xFF20242B) else Color(0xFFF4F6F9)
    val chromeFg = if (darkChrome) Color(0xFFF1F5F9) else Color(0xFF111827)
    val chromeMuted = if (darkChrome) Color(0xFF9CA3AF) else Color(0xFF4B5563)
    val accentBlue = Color(0xFF2F5FA8)

    Box(modifier = Modifier.fillMaxSize().background(if (darkChrome) Color(0xFF181A1F) else Color(0xFFE2E8F0))) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. TOP MENU BAR (#323232) ────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(topBarBg)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Menú button (exact touch target)
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(accentBlue)
                        .clickable {
                            showCustomizeVisibility = false
                            showMainMenu = !showMainMenu
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Menu, contentDescription = "Menú", tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Menú", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                // 3 Fixed Mode Buttons using REAL Master Board drawables
                ModeDrawableButton(
                    drawableRes = R.drawable.ic_tb_board,
                    label = "Pizarra",
                    selected = appMode == AppMode.BOARD,
                    fg = chromeFg
                ) { appMode = AppMode.BOARD }

                ModeDrawableButton(
                    drawableRes = R.drawable.ic_tb_dual_board,
                    label = "Doble",
                    selected = appMode == AppMode.DUAL_BOARD,
                    fg = chromeFg
                ) { appMode = AppMode.DUAL_BOARD }

                ModeDrawableButton(
                    drawableRes = R.drawable.ic_tb_reading,
                    label = "Lectura",
                    selected = appMode == AppMode.READING,
                    fg = chromeFg
                ) { appMode = AppMode.READING }

                Spacer(Modifier.width(4.dp))

                // Document Tabs (preserving zoom & pan per tab)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    docs.forEachIndexed { idx, doc ->
                        val selected = idx == activeDocIdx
                        Row(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (selected) Color(0xFF475569)
                                    else if (darkChrome) Color(0xFF262A30) else Color(0xFFD5DCE6)
                                )
                                .clickable { activeDocIdx = idx }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = (if (doc.isPdf) "PDF · " else "") + doc.name + (if (doc.isModified) " *" else ""),
                                color = if (selected) Color.White else chromeFg,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp)
                            )
                            if (docs.size > 1) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cerrar pestaña",
                                    tint = chromeMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            docs.removeAt(idx)
                                            if (activeDocIdx >= docs.size) activeDocIdx = docs.lastIndex
                                        }
                                )
                            }
                        }
                    }
                }

                // Right actions
                if (statusNotice != null) {
                    Text(
                        text = statusNotice!!,
                        color = Color(0xFF86EFAC),
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }

                // Save button
                TopBarSmallButton(onClick = { saveCurrentDocument(false) }, bg = Color.Transparent) {
                    Icon(Icons.Default.Save, contentDescription = "Guardar", tint = chromeFg, modifier = Modifier.size(18.dp))
                }

                // Dark / Light chrome toggle
                TopBarSmallButton(
                    onClick = {
                        darkChrome = !darkChrome
                        prefsStore.darkMode = darkChrome
                    },
                    bg = Color.Transparent
                ) {
                    Icon(
                        if (darkChrome) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Tema",
                        tint = chromeFg,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Pen-Only status icon (no checkbox: upright pen / crossed pen)
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (penOnly) accentBlue else Color.Transparent)
                        .border(1.dp, if (penOnly) Color(0xFF60A5FA) else Color(0xFF4B5563), RoundedCornerShape(7.dp))
                        .clickable {
                            penOnly = !penOnly
                            prefsStore.penOnly = penOnly
                            showNotice(if (penOnly) "Solo lápiz activado (dedo desplaza)" else "Solo lápiz desactivado")
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PenOnlyStatusIcon(penOnly = penOnly, tint = if (penOnly) Color.White else chromeFg)
                    Text("Solo lápiz", color = if (penOnly) Color.White else chromeFg, fontSize = 11.sp)
                }

                // Lock canvas (real drawable)
                TopBarSmallButton(
                    onClick = { canvasLocked = !canvasLocked },
                    bg = if (canvasLocked) Color(0xFFDC2626) else Color.Transparent
                ) {
                    Image(
                        painter = painterResource(if (canvasLocked) R.drawable.ic_tb_lock_closed else R.drawable.ic_tb_lock_open),
                        contentDescription = "Bloquear",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // PDF Outline (active ONLY for PDF)
                TopBarSmallButton(
                    onClick = { if (activeDoc.isPdf) showPdfOutline = !showPdfOutline },
                    bg = if (showPdfOutline && activeDoc.isPdf) accentBlue else Color.Transparent,
                    enabled = activeDoc.isPdf
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_tb_outline),
                        contentDescription = "Índice PDF",
                        modifier = Modifier.size(20.dp),
                        alpha = if (activeDoc.isPdf) 1f else 0.35f
                    )
                }

                // PDF Search (active ONLY for PDF)
                TopBarSmallButton(
                    onClick = { if (activeDoc.isPdf) showPdfSearch = !showPdfSearch },
                    bg = if (showPdfSearch && activeDoc.isPdf) accentBlue else Color.Transparent,
                    enabled = activeDoc.isPdf
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_tb_search),
                        contentDescription = "Buscar PDF",
                        modifier = Modifier.size(20.dp),
                        alpha = if (activeDoc.isPdf) 1f else 0.35f
                    )
                }

                // Collapse / Expand tool options bar
                TopBarSmallButton(onClick = { toolbarHidden = !toolbarHidden }, bg = Color.Transparent) {
                    Icon(
                        if (toolbarHidden) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = "Ocultar barra",
                        tint = chromeFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ── 2. TOOL OPTIONS BAR (#20242B, FIXED UNIFORM HEIGHT 54.dp) ───
            if (!toolbarHidden) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(optionsBarBg)
                        .border(0.5.dp, Color(0xFF3A4250))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Undo / Redo (real Master Board drawables)
                    OptionDrawableButton(R.drawable.ic_tb_undo, "Deshacer", enabled = undoStack.isNotEmpty()) { performUndo() }
                    OptionDrawableButton(R.drawable.ic_tb_redo, "Rehacer", enabled = redoStack.isNotEmpty()) { performRedo() }

                    Box(Modifier.width(1.dp).height(30.dp).background(Color(0xFF3A4250)))

                    // Horizontally scrollable contextual options (touch swipe!)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (appMode == AppMode.READING) {
                            ReadingModeOptionsRow(
                                readingTone = readingTone,
                                isSpeaking = isSpeaking,
                                onSelectTone = { readingTone = it },
                                onToggleSpeak = { readPageAloud() },
                                fg = chromeFg
                            )
                        } else {
                            ToolOptionsStrip(
                                activeTool = activeTool,
                                penStyle = penStyle,
                                onPenStyle = { penStyle = it },
                                penColor = penColor,
                                onPenColor = { penColor = it },
                                penWidth = penWidth,
                                onPenWidth = { penWidth = it },
                                penAlpha = penAlpha,
                                onPenAlpha = { penAlpha = it },
                                laserColor = laserColor,
                                onLaserColor = { laserColor = it },
                                spotlightActive = spotlightActive,
                                spotlightMode = spotlightMode,
                                spotlightRadius = spotlightRadius,
                                spotlightDarkness = spotlightDarkness,
                                magnifierZoom = magnifierZoom,
                                onToggleSpotlightMode = { mode ->
                                    if (spotlightActive && spotlightMode == mode) {
                                        spotlightActive = false
                                    } else {
                                        spotlightMode = mode
                                        spotlightActive = true
                                    }
                                },
                                onSpotlightRadius = { spotlightRadius = it },
                                onSpotlightDarkness = { spotlightDarkness = it },
                                onMagnifierZoom = { magnifierZoom = it },
                                selectedStrokeCount = selectedStrokeIds.size,
                                onDeleteSelected = {
                                    if (selectedStrokeIds.isNotEmpty()) {
                                        val ids = selectedStrokeIds
                                        updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids }) }
                                        selectedStrokeIds = emptySet()
                                    }
                                },
                                shapeKind = shapeKind,
                                onShapeKind = { shapeKind = it },
                                shapeFillColor = shapeFillColor,
                                onShapeFillColor = { shapeFillColor = it },
                                shapeDashed = shapeDashed,
                                onShapeDashed = { shapeDashed = it },
                                textSizeSp = textSizeSp,
                                onTextSize = { textSizeSp = it },
                                textBold = textBold,
                                onTextBold = { textBold = it },
                                noteBgColor = noteBgColor,
                                onNoteBgColor = { noteBgColor = it },
                                selectedStampIdx = selectedStampIdx,
                                onSelectStamp = { selectedStampIdx = it },
                                stampSize = stampSize,
                                onStampSize = { stampSize = it },
                                selectedEmoji = selectedEmoji,
                                onSelectEmoji = { selectedEmoji = it },
                                emojiSizePx = emojiSizePx,
                                onEmojiSize = { emojiSizePx = it },
                                onOpenGifs = { activeWebPanel = WebPanelKind.GIF },
                                showComments = showComments,
                                commentCount = activePage.comments.size,
                                onToggleComments = { showComments = !showComments },
                                onClearComments = { updateActivePage { it.copy(comments = emptyList()) } },
                                onOpenAudioRecorder = {
                                    pendingAudioPoint = (activePage.width * 0.5f) to (activePage.height * 0.5f)
                                    showAudioDialog = true
                                },
                                isSpeaking = isSpeaking,
                                onToggleSpeak = { readPageAloud() },
                                onOpenAiPanel = { activeWebPanel = WebPanelKind.AI },
                                measureMode = measureMode,
                                onMeasureMode = { measureMode = it },
                                measureUnit = measureUnit,
                                onMeasureUnit = { measureUnit = it },
                                measureResult = measureResultText,
                                onClearPage = {
                                    updateActivePage {
                                        it.copy(
                                            strokes = emptyList(), shapes = emptyList(), texts = emptyList(),
                                            notes = emptyList(), stamps = emptyList(), emojis = emptyList(),
                                            comments = emptyList(), audios = emptyList(), attachments = emptyList()
                                        )
                                    }
                                },
                                fg = chromeFg
                            )
                        }
                    }

                    Box(Modifier.width(1.dp).height(30.dp).background(Color(0xFF3A4250)))

                    // Page navigation & Template Style (real Master Board drawables)
                    OptionDrawableButton(R.drawable.ic_tb_prev_page, "Anterior", enabled = activeDoc.currentPageIndex > 0) {
                        updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex - 1).coerceAtLeast(0)) }
                    }
                    Text(
                        "${activeDoc.currentPageIndex + 1}/${activeDoc.pages.size}",
                        color = chromeFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OptionDrawableButton(R.drawable.ic_tb_next_page, "Siguiente", enabled = activeDoc.currentPageIndex < activeDoc.pages.lastIndex) {
                        updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex + 1).coerceAtMost(it.pages.lastIndex)) }
                    }
                    OptionDrawableButton(R.drawable.ic_tb_add_page, "Nueva página") {
                        updateActiveDoc { doc ->
                            val newPage = BoardPage(index = doc.pages.size)
                            doc.copy(pages = doc.pages + newPage, currentPageIndex = doc.pages.size, isModified = true)
                        }
                    }
                    OptionDrawableButton(R.drawable.ic_tb_delete_page, "Borrar página", enabled = activeDoc.pages.size > 1) {
                        updateActiveDoc { doc ->
                            val list = doc.pages.toMutableList()
                            list.removeAt(doc.currentPageIndex)
                            val reindexed = list.mapIndexed { i, p -> p.copy(index = i) }
                            doc.copy(pages = reindexed, currentPageIndex = doc.currentPageIndex.coerceAtMost(reindexed.lastIndex), isModified = true)
                        }
                    }
                    OptionDrawableButton(R.drawable.ic_tb_bg, "Estilo plantilla") {
                        showTemplateStyle = !showTemplateStyle
                    }
                    OptionDrawableButton(R.drawable.ic_tb_clear, "Limpiar página") {
                        updateActivePage {
                            it.copy(
                                strokes = emptyList(), shapes = emptyList(), texts = emptyList(),
                                notes = emptyList(), stamps = emptyList(), emojis = emptyList(),
                                comments = emptyList(), audios = emptyList(), attachments = emptyList()
                            )
                        }
                    }
                }
            }

            // ── 3. MAIN GPU CANVAS AREA + OPTIONAL AI/GIF WEB PANEL ─────────
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Primary GPU Board
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GpuBoardView(ctx).also { view ->
                                boardViewRef = view
                            }
                        },
                        update = { view ->
                            view.page = activePage
                            view.pdfBitmap = primaryPdfBitmap
                            view.activeTool = activeTool
                            view.penStyle = penStyle
                            view.penColor = penColor
                            view.penWidth = penWidth
                            view.penAlpha = penAlpha
                            view.laserColor = laserColor
                            view.shapeKind = shapeKind
                            view.shapeFillColor = shapeFillColor
                            view.shapeDashed = shapeDashed
                            view.penOnly = penOnly
                            view.canvasLocked = canvasLocked
                            view.showRulers = showRulers
                            view.showComments = showComments
                            view.readingTone = if (appMode == AppMode.READING) readingTone else ReadingTone.NORMAL
                            view.spotlightActive = spotlightActive
                            view.spotlightMode = spotlightMode
                            view.spotlightRadiusPx = spotlightRadius
                            view.spotlightDarkness = spotlightDarkness
                            view.magnifierZoom = magnifierZoom
                            view.measureMode = measureMode
                            view.measureUnit = measureUnit
                            view.measurePixelsPerUnit = measurePpu
                            view.selectedStrokeIds = selectedStrokeIds

                            view.onStrokeCommitted = { stroke ->
                                updateActivePage { p -> p.copy(strokes = p.strokes + stroke) }
                            }
                            view.onShapeCommitted = { shape ->
                                updateActivePage { p -> p.copy(shapes = p.shapes + shape) }
                            }
                            view.onEraseStrokeIds = { ids ->
                                updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids }) }
                            }
                            view.onTapForText = { x, y ->
                                dialogTextInput = ""
                                pendingTextPoint = x to y
                            }
                            view.onTapForNote = { x, y ->
                                dialogTextInput = ""
                                pendingNotePoint = x to y
                            }
                            view.onTapForStamp = { x, y ->
                                val (lbl, col) = STAMPS_LIST.getOrElse(selectedStampIdx) { STAMPS_LIST.first() }
                                updateActivePage { p ->
                                    p.copy(stamps = p.stamps + StampItem(x = x, y = y, label = lbl, color = col, size = stampSize))
                                }
                            }
                            view.onTapForEmoji = { x, y ->
                                updateActivePage { p ->
                                    p.copy(emojis = p.emojis + EmojiItem(x = x, y = y, emoji = selectedEmoji, sizePx = emojiSizePx))
                                }
                            }
                            view.onTapForComment = { x, y ->
                                dialogTextInput = ""
                                pendingCommentPoint = x to y
                            }
                            view.onTapForAudio = { x, y ->
                                pendingAudioPoint = x to y
                                showAudioDialog = true
                            }
                            view.onTapForAttachment = { x, y ->
                                dialogTextInput = ""
                                dialogUrlInput = ""
                                pendingAttachmentPoint = x to y
                            }
                            view.onPlayAudioFile = { path ->
                                audioEngine.playFile(path)
                                showNotice("Reproduciendo audio...")
                            }
                            view.onSelectionChanged = { ids ->
                                selectedStrokeIds = ids
                            }
                            view.onTransformChanged = { z, px, py ->
                                updateActiveDoc { it.copy(zoom = z, panX = px, panY = py) }
                            }
                            view.onMeasureCalibrated = { ppu ->
                                measurePpu = ppu
                                showNotice("Referencia calibrada (1 $measureUnit)")
                            }
                            view.onMeasureResultChanged = { text ->
                                measureResultText = text
                            }
                        }
                    )

                    // Floating quick-options popover (2nd tap on active tool)
                    if (showFloatingOptions) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 78.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xF020242B))
                                .border(1.dp, Color(0xFF475569), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.width(320.dp)
                                ) {
                                    Text(activeTool.labelEs, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Cerrar",
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(18.dp).clickable { showFloatingOptions = false }
                                    )
                                }
                                Row(
                                    modifier = Modifier.width(320.dp).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    STANDARD_COLORS.forEach { c ->
                                        ColorDot(c, selected = penColor == c) { penColor = c }
                                    }
                                }
                                Row(
                                    modifier = Modifier.width(320.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Grosor ${penWidth.roundToInt()}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                                    Slider(
                                        value = penWidth,
                                        onValueChange = { penWidth = it },
                                        valueRange = 1f..40f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Secondary board for DUAL_BOARD mode
                if (appMode == AppMode.DUAL_BOARD) {
                    Box(Modifier.width(2.dp).fillMaxHeight().background(Color(0xFF3A4250)))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx -> GpuBoardView(ctx) },
                            update = { view ->
                                view.page = secondDoc.currentPage
                                view.pdfBitmap = secondaryPdfBitmap
                                view.activeTool = ToolKind.HAND
                                view.canvasLocked = true
                                view.showRulers = showRulers
                            }
                        )
                    }
                }

                // Native WebView side panel for IA & GIFs
                if (activeWebPanel != null) {
                    NativeWebSidePanel(
                        kind = activeWebPanel!!,
                        onClose = { activeWebPanel = null }
                    )
                }
            }
        }

        // ── 4. CUSTOMIZABLE FLOATING STYLUS PALETTE (LIVE BarStyleConfig) ───
        val visibleTools = remember(toolOrder, hiddenTools) {
            toolOrder.filterNot { it in hiddenTools }
        }
        val barAlignment = when (barStyle.edge) {
            BarEdge.RIGHT -> Alignment.CenterEnd
            BarEdge.LEFT -> Alignment.CenterStart
            BarEdge.TOP -> Alignment.TopCenter
            BarEdge.BOTTOM -> Alignment.BottomCenter
        }
        val isHorizontalBar = barStyle.edge == BarEdge.TOP || barStyle.edge == BarEdge.BOTTOM
        val cornerDp = ((barStyle.roundnessPercent / 100f) * 24f).dp
        val innerColorCompose = Color(barStyle.innerColor).copy(alpha = (barStyle.opacityPercent / 100f).coerceIn(0.2f, 1f))
        val outerColorCompose = Color(barStyle.outerColor)

        Box(
            modifier = Modifier
                .align(barAlignment)
                .padding(
                    top = if (barStyle.edge == BarEdge.TOP) 108.dp else 10.dp,
                    bottom = 10.dp,
                    start = 8.dp,
                    end = 8.dp
                )
        ) {
            if (barStyle.autoHide && barAutoHiddenCollapsed) {
                // Collapsed edge tab to reveal bar
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(innerColorCompose)
                        .border(1.5.dp, outerColorCompose, RoundedCornerShape(12.dp))
                        .clickable { barAutoHiddenCollapsed = false }
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        when (barStyle.edge) {
                            BarEdge.RIGHT -> Icons.Default.KeyboardArrowLeft
                            BarEdge.LEFT -> Icons.Default.KeyboardArrowRight
                            BarEdge.TOP -> Icons.Default.KeyboardArrowDown
                            BarEdge.BOTTOM -> Icons.Default.KeyboardArrowUp
                        },
                        contentDescription = "Mostrar barra",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                val barModifier = Modifier
                    .clip(RoundedCornerShape(cornerDp))
                    .background(innerColorCompose)
                    .border(1.5.dp, outerColorCompose, RoundedCornerShape(cornerDp))
                    .padding(6.dp)

                if (isHorizontalBar) {
                    Row(
                        modifier = barModifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleTools.forEach { tool ->
                            StylusToolTile(
                                tool = tool,
                                selected = activeTool == tool,
                                onClick = {
                                    selectTool(tool)
                                    if (barStyle.autoHide) barAutoHiddenCollapsed = true
                                }
                            )
                        }
                        if (barStyle.autoHide) {
                            IconButton(onClick = { barAutoHiddenCollapsed = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Ocultar", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = barModifier
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        visibleTools.forEach { tool ->
                            StylusToolTile(
                                tool = tool,
                                selected = activeTool == tool,
                                onClick = {
                                    selectTool(tool)
                                    if (barStyle.autoHide) barAutoHiddenCollapsed = true
                                }
                            )
                        }
                        if (barStyle.autoHide) {
                            IconButton(onClick = { barAutoHiddenCollapsed = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Ocultar", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // ── 5. FULL 2-COLUMN MASTER BOARD TOUCH MENU ────────────────────────
        if (showMainMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { showMainMenu = false }
            ) {
                Row(
                    modifier = Modifier
                        .padding(top = 50.dp, start = 8.dp)
                        .width(680.dp)
                        .height(500.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1F242D))
                        .border(1.dp, Color(0xFF3A4250), RoundedCornerShape(14.dp))
                        .clickable(enabled = false) {}
                ) {
                    // Left category sidebar
                    Column(
                        modifier = Modifier
                            .width(180.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF262E3A))
                            .padding(10.dp),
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
                                    .clickable {
                                        menuCategory = cat
                                        showCustomizeVisibility = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(cat, color = if (sel) Color.White else Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }

                    // Right 2-column content area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (showCustomizeVisibility) "Personalización · Pizarra / PDF" else menuCategory,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFDC2626))
                                    .clickable { showMainMenu = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        when {
                            menuCategory == "Personalización" && showCustomizeVisibility -> {
                                Text("Activa o desactiva qué herramientas se muestran en la barra:", color = Color(0xFF94A3B8), fontSize = 12.sp)
                                Spacer(Modifier.height(6.dp))
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(toolOrder) { tool ->
                                        val isVisible = tool !in hiddenTools
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isVisible) Color(0xFF283446) else Color(0xFF252932))
                                                .clickable {
                                                    hiddenTools = if (isVisible) hiddenTools + tool else hiddenTools - tool
                                                    prefsStore.saveHiddenTools(hiddenTools)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isVisible,
                                                onCheckedChange = { checked ->
                                                    hiddenTools = if (checked) hiddenTools - tool else hiddenTools + tool
                                                    prefsStore.saveHiddenTools(hiddenTools)
                                                }
                                            )
                                            Image(painter = painterResource(toolDrawableRes(tool)), contentDescription = null, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(tool.labelEs, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                TextButton(onClick = { showCustomizeVisibility = false }) {
                                    Text("← Volver a Personalización", color = Color(0xFF93C5FD))
                                }
                            }

                            menuCategory == "Inicio" -> {
                                MenuCardsGrid(
                                    items = listOf(
                                        "Volver al inicio" to { showMainMenu = false; saveCurrentDocument(true); onReturnToHub() },
                                        "Nueva pizarra" to { showMainMenu = false; newBoardName = ""; showNewBoardDialog = true },
                                        "Abrir PDF" to { showMainMenu = false; onRequestOpenPdf() },
                                        "Guardar (.ubz)" to { showMainMenu = false; saveCurrentDocument(false) },
                                        "Exportar PNG" to {
                                            showMainMenu = false
                                            boardViewRef?.renderPageBitmap()?.let { bmp ->
                                                val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_export", Bitmap.CompressFormat.PNG, "png")
                                                showNotice(if (ok) "Exportado como PNG" else "Error al exportar PNG")
                                            }
                                        },
                                        "Exportar JPG" to {
                                            showMainMenu = false
                                            boardViewRef?.renderPageBitmap()?.let { bmp ->
                                                val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_export", Bitmap.CompressFormat.JPEG, "jpg")
                                                showNotice(if (ok) "Exportado como JPG" else "Error al exportar JPG")
                                            }
                                        },
                                        "Exportar PDF" to {
                                            showMainMenu = false
                                            val bmp = boardViewRef?.renderPageBitmap()
                                            if (bmp != null) {
                                                val ok = exportBitmapToPdf(context, bmp, activeDoc.name)
                                                showNotice(if (ok) "Exportado como PDF en Descargas" else "Error al exportar PDF")
                                            }
                                        },
                                        "Preferencias..." to { showMainMenu = false; showPreferencesDialog = true }
                                    )
                                )
                            }

                            menuCategory == "Edición" -> {
                                MenuCardsGrid(
                                    items = listOf(
                                        (if (showRulers) "✓ Reglas del lienzo (px)" else "Reglas del lienzo (px)") to {
                                            showRulers = !showRulers
                                            prefsStore.showRulers = showRulers
                                        },
                                        "Deshacer" to { showMainMenu = false; performUndo() },
                                        "Rehacer" to { showMainMenu = false; performRedo() },
                                        "Leer en voz alta" to { showMainMenu = false; readPageAloud() },
                                        "Estilo plantilla" to { showMainMenu = false; showTemplateStyle = true },
                                        "Limpiar página" to {
                                            showMainMenu = false
                                            updateActivePage {
                                                it.copy(
                                                    strokes = emptyList(), shapes = emptyList(), texts = emptyList(),
                                                    notes = emptyList(), stamps = emptyList(), emojis = emptyList(),
                                                    comments = emptyList(), audios = emptyList(), attachments = emptyList()
                                                )
                                            }
                                        }
                                    )
                                )
                            }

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
                                                .clickable {
                                                    showMainMenu = false
                                                    selectTool(tool)
                                                }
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

                            menuCategory == "Personalización" -> {
                                MenuCardsGrid(
                                    items = listOf(
                                        "Pizarra / PDF (Mostrar u ocultar)" to { showCustomizeVisibility = true },
                                        "Mover elementos..." to { showMainMenu = false; showMoveItemsDialog = true },
                                        "Estilo barra..." to { showMainMenu = false; showBarStyleDialog = true },
                                        (if (darkChrome) "✓ Modo oscuro" else "Modo oscuro") to {
                                            darkChrome = !darkChrome
                                            prefsStore.darkMode = darkChrome
                                        },
                                        "Dirección: ${pageFlow.labelEs}" to {
                                            val entries = PageFlow.entries
                                            pageFlow = entries[(entries.indexOf(pageFlow) + 1) % entries.size]
                                            prefsStore.pageFlow = pageFlow
                                        },
                                        "Preferencias generales..." to { showMainMenu = false; showPreferencesDialog = true }
                                    )
                                )
                            }

                            menuCategory == "Acerca" -> {
                                MenuCardsGrid(
                                    items = listOf(
                                        "Atajos de teclado" to { showMainMenu = false; showShortcutsDialog = true },
                                        "Master Board en GitHub" to {
                                            showMainMenu = false
                                            openExternalUrl(context, GITHUB_REPO_URL)
                                        },
                                        "Buscar actualización (APK)" to {
                                            showMainMenu = false
                                            openExternalUrl(context, RELEASE_PAGE_URL)
                                        },
                                        "Acerca de Master Board" to { showMainMenu = false; showAboutDialog = true }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 6. OVERLAYS & DIALOGS ───────────────────────────────────────────
        if (showTemplateStyle) {
            TemplateStyleOverlay(
                page = activePage,
                pageFlow = pageFlow,
                weekStartsOnSunday = weekStartsOnSunday,
                onUpdatePage = { transform -> updateActivePage(recordUndo = false, transform = transform) },
                onChangeFlow = {
                    pageFlow = it
                    prefsStore.pageFlow = it
                },
                onToggleSunday = {
                    weekStartsOnSunday = it
                    prefsStore.weekStartsOnSunday = it
                },
                onClose = { showTemplateStyle = false }
            )
        }

        if (showBarStyleDialog) {
            BarStyleDialog(
                initial = barStyle,
                onApply = { cfg ->
                    barStyle = cfg
                    barAutoHiddenCollapsed = false
                    prefsStore.saveBarStyle(cfg)
                    showNotice("Estilo de barra aplicado")
                },
                onDismiss = { showBarStyleDialog = false }
            )
        }

        if (showMoveItemsDialog) {
            MoveItemsDialog(
                currentOrder = toolOrder,
                onApply = { newOrder ->
                    toolOrder = newOrder
                    prefsStore.saveToolOrder(newOrder)
                    showNotice("Orden de herramientas guardado")
                },
                onDismiss = { showMoveItemsDialog = false }
            )
        }

        if (showPreferencesDialog) {
            PreferencesDialog(
                autoSaveMinutes = autoSaveMinutes,
                showRulers = showRulers,
                pageFlow = pageFlow,
                darkMode = darkChrome,
                onSave = { mins, rulers, flow, dark ->
                    autoSaveMinutes = mins
                    showRulers = rulers
                    pageFlow = flow
                    darkChrome = dark
                    prefsStore.autoSaveMinutes = mins
                    prefsStore.showRulers = rulers
                    prefsStore.pageFlow = flow
                    prefsStore.darkMode = dark
                    showNotice("Preferencias guardadas")
                },
                onDismiss = { showPreferencesDialog = false }
            )
        }

        if (showShortcutsDialog) {
            ShortcutsDialog(onDismiss = { showShortcutsDialog = false })
        }

        if (showAboutDialog) {
            AboutMasterBoardDialog(onDismiss = { showAboutDialog = false })
        }

        if (showAudioDialog) {
            AudioRecorderDialog(
                engine = audioEngine,
                onInsertAudio = { path ->
                    val pt = pendingAudioPoint ?: (activePage.width * 0.5f to activePage.height * 0.5f)
                    val label = File(path).nameWithoutExtension
                    updateActivePage { p ->
                        p.copy(audios = p.audios + AudioMarkItem(x = pt.first, y = pt.second, filePath = path, label = label))
                    }
                    showNotice("Audio insertado en la página (toca la píldora para reproducir)")
                },
                onDismiss = { showAudioDialog = false }
            )
        }

        // PDF Outline panel (only when activeDoc.isPdf)
        if (showPdfOutline && activeDoc.isPdf) {
            AlertDialog(
                onDismissRequest = { showPdfOutline = false },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Índice de páginas (${activeDoc.pages.size})", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.width(340.dp).heightIn(max = 360.dp)) {
                        items(activeDoc.pages) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (p.index == activeDoc.currentPageIndex) accentBlue else Color.Transparent)
                                    .clickable {
                                        updateActiveDoc { it.copy(currentPageIndex = p.index) }
                                        showPdfOutline = false
                                    }
                                    .padding(10.dp)
                            ) {
                                Text("Página ${p.index + 1}", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showPdfOutline = false }) { Text("Cerrar", color = Color(0xFF93C5FD)) }
                }
            )
        }

        // PDF Search dialog (only when activeDoc.isPdf)
        if (showPdfSearch && activeDoc.isPdf) {
            AlertDialog(
                onDismissRequest = { showPdfSearch = false },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Ir a página / Buscar en notas", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pdfSearchQuery,
                            onValueChange = { pdfSearchQuery = it },
                            label = { Text("Número de página o texto") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val pageNum = pdfSearchQuery.trim().toIntOrNull()
                            if (pageNum != null && pageNum in 1..activeDoc.pages.size) {
                                updateActiveDoc { it.copy(currentPageIndex = pageNum - 1) }
                                showPdfSearch = false
                            } else {
                                val matchIdx = activeDoc.pages.indexOfFirst { p ->
                                    p.texts.any { it.text.contains(pdfSearchQuery, true) } ||
                                        p.notes.any { it.text.contains(pdfSearchQuery, true) }
                                }
                                if (matchIdx >= 0) {
                                    updateActiveDoc { it.copy(currentPageIndex = matchIdx) }
                                    showPdfSearch = false
                                } else {
                                    showNotice("Sin coincidencias para \"$pdfSearchQuery\"")
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentBlue)
                    ) { Text("Buscar") }
                },
                dismissButton = {
                    TextButton(onClick = { showPdfSearch = false }) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
                }
            )
        }

        // New board tab dialog
        if (showNewBoardDialog) {
            AlertDialog(
                onDismissRequest = { showNewBoardDialog = false },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Nueva pizarra", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = newBoardName,
                        onValueChange = { newBoardName = it },
                        label = { Text("Nombre del proyecto") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val file = repository.newProjectFile(newBoardName.ifBlank { "Pizarra" })
                            val doc = BoardDocument(name = file.nameWithoutExtension, ubzPath = file.absolutePath)
                            docs.add(doc)
                            activeDocIdx = docs.lastIndex
                            showNewBoardDialog = false
                            saveCurrentDocument(true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentBlue)
                    ) { Text("Crear") }
                },
                dismissButton = {
                    TextButton(onClick = { showNewBoardDialog = false }) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
                }
            )
        }

        // Text / Note / Comment / Attachment input dialogs
        if (pendingTextPoint != null) {
            AlertDialog(
                onDismissRequest = { pendingTextPoint = null },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Escribir texto") },
                text = {
                    OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Texto") })
                },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingTextPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p ->
                                p.copy(texts = p.texts + TextItem(x = pt.first, y = pt.second, text = dialogTextInput, color = penColor, fontSizeSp = textSizeSp, bold = textBold))
                            }
                        }
                        pendingTextPoint = null
                    }) { Text("Insertar") }
                },
                dismissButton = { TextButton(onClick = { pendingTextPoint = null }) { Text("Cancelar") } }
            )
        }

        if (pendingNotePoint != null) {
            AlertDialog(
                onDismissRequest = { pendingNotePoint = null },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Agregar nota adhesiva") },
                text = {
                    OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Contenido de la nota") })
                },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingNotePoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p ->
                                p.copy(notes = p.notes + NoteItem(x = pt.first, y = pt.second, text = dialogTextInput, backgroundColor = noteBgColor))
                            }
                        }
                        pendingNotePoint = null
                    }) { Text("Agregar") }
                },
                dismissButton = { TextButton(onClick = { pendingNotePoint = null }) { Text("Cancelar") } }
            )
        }

        if (pendingCommentPoint != null) {
            AlertDialog(
                onDismissRequest = { pendingCommentPoint = null },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Nota rápida / Comentario") },
                text = {
                    OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Comentario") })
                },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingCommentPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p ->
                                p.copy(comments = p.comments + CommentItem(x = pt.first, y = pt.second, text = dialogTextInput))
                            }
                        }
                        pendingCommentPoint = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { pendingCommentPoint = null }) { Text("Cancelar") } }
            )
        }

        if (pendingAttachmentPoint != null) {
            AlertDialog(
                onDismissRequest = { pendingAttachmentPoint = null },
                containerColor = Color(0xFF20242B),
                titleContentColor = Color.White,
                title = { Text("Adjuntar enlace o referencia") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Título") })
                        OutlinedTextField(value = dialogUrlInput, onValueChange = { dialogUrlInput = it }, label = { Text("Enlace o ruta") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingAttachmentPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p ->
                                p.copy(attachments = p.attachments + AttachmentItem(x = pt.first, y = pt.second, title = dialogTextInput, uriOrUrl = dialogUrlInput))
                            }
                        }
                        pendingAttachmentPoint = null
                    }) { Text("Adjuntar") }
                },
                dismissButton = { TextButton(onClick = { pendingAttachmentPoint = null }) { Text("Cancelar") } }
            )
        }
    }
}

// ── UI BUILDING BLOCKS ──────────────────────────────────────────────────────

@Composable
private fun ModeDrawableButton(
    drawableRes: Int,
    label: String,
    selected: Boolean,
    fg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Image(painter = painterResource(drawableRes), contentDescription = label, modifier = Modifier.size(20.dp))
        Text(label, color = if (selected) Color.White else fg, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun TopBarSmallButton(
    onClick: () -> Unit,
    bg: Color,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun OptionDrawableButton(
    drawableRes: Int,
    desc: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = desc,
            modifier = Modifier.size(24.dp),
            alpha = if (enabled) 1f else 0.35f
        )
    }
}

@Composable
private fun StylusToolTile(
    tool: ToolKind,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Color(0xFF93C5FD) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(toolDrawableRes(tool)),
            contentDescription = tool.labelEs,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun MenuCardsGrid(items: List<Pair<String, () -> Unit>>) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items) { (label, action) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2B313C))
                    .border(1.dp, Color(0xFF3E4654), RoundedCornerShape(10.dp))
                    .clickable(onClick = action)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2)
            }
        }
    }
}

@Composable
private fun ColorDot(colorInt: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color(colorInt))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) Color(0xFF60A5FA) else Color(0xFF64748B),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    )
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF2F5FA8) else Color(0xFF2C323D))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ReadingModeOptionsRow(
    readingTone: ReadingTone,
    isSpeaking: Boolean,
    onSelectTone: (ReadingTone) -> Unit,
    onToggleSpeak: () -> Unit,
    fg: Color
) {
    Text("Tono:", color = fg, fontSize = 12.sp)
    OptionChip("Normal", readingTone == ReadingTone.NORMAL) { onSelectTone(ReadingTone.NORMAL) }
    OptionChip("Sepia", readingTone == ReadingTone.SEPIA) { onSelectTone(ReadingTone.SEPIA) }
    OptionChip("Oscuro", readingTone == ReadingTone.DARK) { onSelectTone(ReadingTone.DARK) }
    Spacer(Modifier.width(8.dp))
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSpeaking) Color(0xFFDC2626) else Color(0xFF2F5FA8))
            .clickable(onClick = onToggleSpeak)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(if (isSpeaking) "Detener voz" else "Leer en voz alta", color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun ToolOptionsStrip(
    activeTool: ToolKind,
    penStyle: PenStyle,
    onPenStyle: (PenStyle) -> Unit,
    penColor: Int,
    onPenColor: (Int) -> Unit,
    penWidth: Float,
    onPenWidth: (Float) -> Unit,
    penAlpha: Float,
    onPenAlpha: (Float) -> Unit,
    laserColor: Int,
    onLaserColor: (Int) -> Unit,
    spotlightActive: Boolean,
    spotlightMode: SpotlightMode,
    spotlightRadius: Float,
    spotlightDarkness: Float,
    magnifierZoom: Float,
    onToggleSpotlightMode: (SpotlightMode) -> Unit,
    onSpotlightRadius: (Float) -> Unit,
    onSpotlightDarkness: (Float) -> Unit,
    onMagnifierZoom: (Float) -> Unit,
    selectedStrokeCount: Int,
    onDeleteSelected: () -> Unit,
    shapeKind: ShapeKind,
    onShapeKind: (ShapeKind) -> Unit,
    shapeFillColor: Int,
    onShapeFillColor: (Int) -> Unit,
    shapeDashed: Boolean,
    onShapeDashed: (Boolean) -> Unit,
    textSizeSp: Float,
    onTextSize: (Float) -> Unit,
    textBold: Boolean,
    onTextBold: (Boolean) -> Unit,
    noteBgColor: Int,
    onNoteBgColor: (Int) -> Unit,
    selectedStampIdx: Int,
    onSelectStamp: (Int) -> Unit,
    stampSize: Float,
    onStampSize: (Float) -> Unit,
    selectedEmoji: String,
    onSelectEmoji: (String) -> Unit,
    emojiSizePx: Float,
    onEmojiSize: (Float) -> Unit,
    onOpenGifs: () -> Unit,
    showComments: Boolean,
    commentCount: Int,
    onToggleComments: () -> Unit,
    onClearComments: () -> Unit,
    onOpenAudioRecorder: () -> Unit,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onOpenAiPanel: () -> Unit,
    measureMode: MeasureMode,
    onMeasureMode: (MeasureMode) -> Unit,
    measureUnit: String,
    onMeasureUnit: (String) -> Unit,
    measureResult: String?,
    onClearPage: () -> Unit,
    fg: Color
) {
    when (activeTool) {
        ToolKind.PEN -> {
            PenStyle.entries.forEach { style ->
                val sel = penStyle == style
                Column(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) Color(0xFF2F5FA8) else Color(0xFF2A303A))
                        .clickable { onPenStyle(style) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    VerticalPenIcon(color = Color(penColor), style = style)
                    Text(
                        style.labelEs.substringBefore(" "),
                        color = Color.White,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
            }
            Text("${penWidth.roundToInt()}px", color = fg, fontSize = 11.sp)
            Slider(value = penWidth, onValueChange = onPenWidth, valueRange = 1f..32f, modifier = Modifier.width(96.dp))
            STANDARD_COLORS.forEach { c -> ColorDot(c, penColor == c) { onPenColor(c) } }
            Text("${(penAlpha * 100).roundToInt()}%", color = fg, fontSize = 11.sp)
            Slider(value = penAlpha, onValueChange = onPenAlpha, valueRange = 0.2f..1f, modifier = Modifier.width(72.dp))
        }

        ToolKind.MARKER, ToolKind.HIGHLIGHT, ToolKind.UNDERLINE -> {
            Text("Grosor ${penWidth.roundToInt()}", color = fg, fontSize = 11.sp)
            Slider(value = penWidth, onValueChange = onPenWidth, valueRange = 4f..48f, modifier = Modifier.width(100.dp))
            STANDARD_COLORS.forEach { c -> ColorDot(c, penColor == c) { onPenColor(c) } }
            Text("Opacidad", color = fg, fontSize = 11.sp)
            Slider(value = penAlpha, onValueChange = onPenAlpha, valueRange = 0.15f..1f, modifier = Modifier.width(80.dp))
        }

        ToolKind.ERASER -> {
            Text("Tamaño borrador ${penWidth.roundToInt()}", color = fg, fontSize = 12.sp)
            Slider(value = penWidth, onValueChange = onPenWidth, valueRange = 6f..60f, modifier = Modifier.width(130.dp))
            OptionChip("Limpiar página", false, onClearPage)
        }

        ToolKind.LASER -> {
            Text("Color láser:", color = fg, fontSize = 12.sp)
            LASER_COLORS.forEach { c -> ColorDot(c, laserColor == c) { onLaserColor(c) } }
        }

        ToolKind.SPOTLIGHT -> {
            OptionChip("Foco", spotlightActive && spotlightMode == SpotlightMode.SPOTLIGHT) {
                onToggleSpotlightMode(SpotlightMode.SPOTLIGHT)
            }
            OptionChip("Lupa", spotlightActive && spotlightMode == SpotlightMode.MAGNIFIER) {
                onToggleSpotlightMode(SpotlightMode.MAGNIFIER)
            }
            Text("Radio ${spotlightRadius.roundToInt()}", color = fg, fontSize = 11.sp)
            Slider(value = spotlightRadius, onValueChange = onSpotlightRadius, valueRange = 80f..380f, modifier = Modifier.width(96.dp))
            if (spotlightMode == SpotlightMode.SPOTLIGHT) {
                Text("Oscuridad ${(spotlightDarkness * 100).roundToInt()}%", color = fg, fontSize = 11.sp)
                Slider(value = spotlightDarkness, onValueChange = onSpotlightDarkness, valueRange = 0.25f..0.95f, modifier = Modifier.width(96.dp))
            } else {
                Text("Zoom ${(magnifierZoom * 100).roundToInt()}%", color = fg, fontSize = 11.sp)
                Slider(value = magnifierZoom, onValueChange = onMagnifierZoom, valueRange = 1.5f..6.0f, modifier = Modifier.width(96.dp))
            }
        }

        ToolKind.SELECTOR -> {
            Text("Seleccionados: $selectedStrokeCount", color = fg, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selectedStrokeCount > 0) Color(0xFFDC2626) else Color(0xFF374151))
                    .clickable(enabled = selectedStrokeCount > 0, onClick = onDeleteSelected)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Borrar", tint = Color.White, modifier = Modifier.size(22.dp))
                Text("Borrar", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        ToolKind.SHAPE, ToolKind.ARROW -> {
            ShapeKind.entries.forEach { sk ->
                OptionChip(sk.labelEs, shapeKind == sk) { onShapeKind(sk) }
            }
            OptionChip(if (shapeDashed) "Punteada ✓" else "Punteada", shapeDashed) { onShapeDashed(!shapeDashed) }
            OptionChip(if (shapeFillColor != AColor.TRANSPARENT) "Relleno ✓" else "Sin relleno", shapeFillColor != AColor.TRANSPARENT) {
                onShapeFillColor(if (shapeFillColor == AColor.TRANSPARENT) penColor else AColor.TRANSPARENT)
            }
            STANDARD_COLORS.take(8).forEach { c -> ColorDot(c, penColor == c) { onPenColor(c) } }
        }

        ToolKind.TEXT -> {
            Text("Tamaño ${textSizeSp.roundToInt()}pt", color = fg, fontSize = 11.sp)
            Slider(value = textSizeSp, onValueChange = onTextSize, valueRange = 12f..64f, modifier = Modifier.width(100.dp))
            OptionChip("Negrita", textBold) { onTextBold(!textBold) }
            STANDARD_COLORS.take(8).forEach { c -> ColorDot(c, penColor == c) { onPenColor(c) } }
            Text("Toca la pizarra para escribir", color = Color(0xFF94A3B8), fontSize = 11.sp)
        }

        ToolKind.NOTE -> {
            Text("Color de nota:", color = fg, fontSize = 12.sp)
            NOTE_COLORS.forEach { c -> ColorDot(c, noteBgColor == c) { onNoteBgColor(c) } }
            Text("Toca la pizarra para insertar nota", color = Color(0xFF94A3B8), fontSize = 11.sp)
        }

        ToolKind.STAMP -> {
            STAMPS_LIST.forEachIndexed { idx, (lbl, _) ->
                OptionChip(lbl, selectedStampIdx == idx) { onSelectStamp(idx) }
            }
            Text("Escala ${(stampSize * 100).roundToInt()}%", color = fg, fontSize = 11.sp)
            Slider(value = stampSize, onValueChange = onStampSize, valueRange = 0.6f..2.2f, modifier = Modifier.width(80.dp))
        }

        ToolKind.EMOJI -> {
            OptionChip("GIFs (KLIPY)", false, onOpenGifs)
            EMOJIS_LIST.take(18).forEach { em ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selectedEmoji == em) Color(0xFF2F5FA8) else Color(0xFF2C323D))
                        .clickable { onSelectEmoji(em) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(em, fontSize = 18.sp)
                }
            }
            Slider(value = emojiSizePx, onValueChange = onEmojiSize, valueRange = 36f..120f, modifier = Modifier.width(80.dp))
        }

        ToolKind.COMMENT -> {
            OptionChip(if (showComments) "Ocultar notas ($commentCount)" else "Mostrar notas ($commentCount)", showComments, onToggleComments)
            OptionChip("Limpiar notas rápidas", false, onClearComments)
            Text("Toca el lienzo para comentar", color = Color(0xFF94A3B8), fontSize = 11.sp)
        }

        ToolKind.SOUND -> {
            OptionChip("Grabar audio (Micrófono)", true, onOpenAudioRecorder)
            Text("O toca cualquier lugar del lienzo para grabar allí", color = Color(0xFF94A3B8), fontSize = 11.sp)
        }

        ToolKind.VOICE -> {
            OptionChip(if (isSpeaking) "Detener lectura" else "Leer página en voz alta", isSpeaking, onToggleSpeak)
        }

        ToolKind.AI -> {
            OptionChip("Abrir panel IA (ChatGPT / Claude / Gemini)", true, onOpenAiPanel)
        }

        ToolKind.MEASURE -> {
            listOf("m", "cm", "mm", "km").forEach { u ->
                OptionChip(u, measureUnit == u) { onMeasureUnit(u) }
            }
            OptionChip("Referencia (1$measureUnit)", measureMode == MeasureMode.CALIBRATE) { onMeasureMode(MeasureMode.CALIBRATE) }
            OptionChip("Distancia", measureMode == MeasureMode.DISTANCE) { onMeasureMode(MeasureMode.DISTANCE) }
            OptionChip("Perímetro", measureMode == MeasureMode.PERIMETER) { onMeasureMode(MeasureMode.PERIMETER) }
            OptionChip("Área", measureMode == MeasureMode.AREA) { onMeasureMode(MeasureMode.AREA) }
            if (measureResult != null) {
                Text(measureResult, color = Color(0xFF86EFAC), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        else -> {
            Text(activeTool.labelEs, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun VerticalPenIcon(color: Color, style: PenStyle) {
    Canvas(modifier = Modifier.size(width = 16.dp, height = 22.dp)) {
        val w = size.width
        val h = size.height
        val tipPath = Path().apply {
            moveTo(w * 0.5f, 1f)
            lineTo(w * 0.8f, h * 0.34f)
            lineTo(w * 0.2f, h * 0.34f)
            close()
        }
        drawPath(tipPath, color = Color(0xFFE2E8F0))
        val bodyColor = if (color == Color.White) Color(0xFFCBD5E1) else color
        drawRect(
            color = bodyColor,
            topLeft = Offset(w * 0.2f, h * 0.34f),
            size = androidx.compose.ui.geometry.Size(w * 0.6f, h * 0.62f)
        )
        if (style == PenStyle.FOUNTAIN || style == PenStyle.CALLIGRAPHY) {
            drawLine(Color.White, Offset(w * 0.5f, 2f), Offset(w * 0.5f, h * 0.3f), strokeWidth = 1.4f)
        }
    }
}

@Composable
private fun PenOnlyStatusIcon(penOnly: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        // Upright stylus icon
        drawLine(tint, Offset(w * 0.5f, h * 0.15f), Offset(w * 0.5f, h * 0.85f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.32f), Offset(w * 0.5f, h * 0.12f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.32f), Offset(w * 0.5f, h * 0.12f), strokeWidth = 2f, cap = StrokeCap.Round)
        if (!penOnly) {
            // Diagonal slash when Pen-Only is OFF
            drawLine(Color(0xFFEF4444), Offset(w * 0.15f, h * 0.85f), Offset(w * 0.85f, h * 0.15f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun saveBitmapToScreenshots(
    context: Context,
    bitmap: Bitmap,
    baseName: String,
    format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
    ext: String = "png"
): Boolean {
    return runCatching {
        val filename = "${baseName}_${System.currentTimeMillis()}.$ext"
        val mime = if (format == Bitmap.CompressFormat.JPEG) "image/jpeg" else "image/png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Screenshots")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(format, 95, out)
        }
        true
    }.getOrDefault(false)
}

private fun exportBitmapToPdf(context: Context, bitmap: Bitmap, baseName: String): Boolean {
    return runCatching {
        val pdf = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = pdf.startPage(pageInfo)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        pdf.finishPage(page)

        val filename = "${baseName}_${System.currentTimeMillis()}.pdf"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        true
    }.getOrDefault(false)
}

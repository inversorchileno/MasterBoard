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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.StrokeCap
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
import org.masterboard.nativeapp.model.AttachmentKind
import org.masterboard.nativeapp.model.AudioMarkItem
import org.masterboard.nativeapp.model.BarEdge
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.BorderEdgeStyle
import org.masterboard.nativeapp.model.CommentItem
import org.masterboard.nativeapp.model.DashStyle
import org.masterboard.nativeapp.model.EMOJIS_LIST
import org.masterboard.nativeapp.model.EmojiItem
import org.masterboard.nativeapp.model.EraserMode
import org.masterboard.nativeapp.model.LASER_COLORS
import org.masterboard.nativeapp.model.LaserEffect
import org.masterboard.nativeapp.model.LaserMode
import org.masterboard.nativeapp.model.LineEnding
import org.masterboard.nativeapp.model.MeasureMode
import org.masterboard.nativeapp.model.NoteItem
import org.masterboard.nativeapp.model.PageBackground
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.ReadSource
import org.masterboard.nativeapp.model.ReadingTone
import org.masterboard.nativeapp.model.STANDARD_COLORS
import org.masterboard.nativeapp.model.STAMPS_LIST
import org.masterboard.nativeapp.model.SelectorMode
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.StampItem
import org.masterboard.nativeapp.model.TemplateKind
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

    val docs = remember { mutableStateListOf<BoardDocument>().apply { addAll(initialDocs) } }
    var activeDocIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialDocs) {
        if (initialDocs.size > docs.size) {
            for (i in docs.size until initialDocs.size) docs.add(initialDocs[i])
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
    var readingTone by remember { mutableStateOf(ReadingTone.SEPIA) }
    var readingHighlightPopup by remember { mutableStateOf(false) }
    var canvasLocked by remember { mutableStateOf(false) }
    var toolbarHidden by remember { mutableStateOf(false) }
    var barAutoHiddenCollapsed by remember { mutableStateOf(false) }
    var blackoutActive by remember { mutableStateOf(false) }

    // All 22 tool states
    var activeTool by remember { mutableStateOf(ToolKind.PEN) }
    var penStyle by remember { mutableStateOf(PenStyle.BALLPOINT) }
    var penColor by remember { mutableIntStateOf(STANDARD_COLORS[2]) } // Black
    var penWidth by remember { mutableFloatStateOf(4f) }
    var penAlpha by remember { mutableFloatStateOf(1f) }
    var recognizeShapes by remember { mutableStateOf(false) }
    var eraserMode by remember { mutableStateOf(EraserMode.WHOLE) }
    var markerChiselTip by remember { mutableStateOf(false) }
    var laserMode by remember { mutableStateOf(LaserMode.TRAIL) }
    var laserEffect by remember { mutableStateOf(LaserEffect.STANDARD) }
    var laserColor by remember { mutableIntStateOf(LASER_COLORS[0]) }
    var laserWidth by remember { mutableFloatStateOf(6f) }
    var laserAlpha by remember { mutableFloatStateOf(1f) }
    var laserWaitSec by remember { mutableFloatStateOf(1.0f) }
    var laserFadeSec by remember { mutableFloatStateOf(1.5f) }
    var spotlightActive by remember { mutableStateOf(false) }
    var spotlightMode by remember { mutableStateOf(SpotlightMode.SPOTLIGHT) }
    var spotlightRadius by remember { mutableFloatStateOf(180f) }
    var spotlightDarkness by remember { mutableFloatStateOf(0.75f) }
    var magnifierZoom by remember { mutableFloatStateOf(2.0f) }
    var highlightFitText by remember { mutableStateOf(false) }
    var selectorMode by remember { mutableStateOf(SelectorMode.ARROW) }
    var noteColor by remember { mutableIntStateOf(STANDARD_COLORS[8]) } // Yellow
    var stampRemoveMode by remember { mutableStateOf(false) }
    var selectedStampIdx by remember { mutableIntStateOf(0) }
    var customStampPath by remember { mutableStateOf<String?>(null) }
    var stampSize by remember { mutableFloatStateOf(1f) }
    var selectedEmoji by remember { mutableStateOf(EMOJIS_LIST[32]) } // ✅
    var emojiSizePx by remember { mutableFloatStateOf(64f) }
    var showComments by remember { mutableStateOf(true) }
    var showCommentListDialog by remember { mutableStateOf(false) }
    var attachmentKind by remember { mutableStateOf(AttachmentKind.FILE) }
    var textFontFamily by remember { mutableStateOf("Sans") }
    var textSizeSp by remember { mutableFloatStateOf(24f) }
    var textBold by remember { mutableStateOf(false) }
    var textItalic by remember { mutableStateOf(false) }
    var readSource by remember { mutableStateOf(ReadSource.FROM_START) }
    var shapeKind by remember { mutableStateOf(ShapeKind.RECTANGLE) }
    var shapeFillColor by remember { mutableIntStateOf(AColor.TRANSPARENT) }
    var shapeDashStyle by remember { mutableStateOf(DashStyle.SOLID) }
    var shapeBorderStyle by remember { mutableStateOf(BorderEdgeStyle.STRAIGHT) }
    var arrowStartEnding by remember { mutableStateOf(LineEnding.NONE) }
    var arrowEndEnding by remember { mutableStateOf(LineEnding.CLOSED_ARROW) }
    var arrowTapered by remember { mutableStateOf(false) }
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
    var showEraseMenu by remember { mutableStateOf(false) }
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

    fun showNotice(msg: String) {
        statusNotice = msg
        scope.launch {
            delay(2800)
            if (statusNotice == msg) statusNotice = null
        }
    }

    // Custom PNG stamp picker
    val customStampPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val outFile = File(context.filesDir, "custom_stamp_${System.currentTimeMillis()}.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                customStampPath = outFile.absolutePath
                stampRemoveMode = false
                showNotice("Sello PNG cargado (toca la página para aplicarlo)")
            }
        }
    }

    // Real file attachment picker
    val fileAttachPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pt = pendingAttachmentPoint
        if (uri != null && pt != null) {
            val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Archivo adjunto"
            val doc = docs.getOrNull(activeDocIdx) ?: return@rememberLauncherForActivityResult
            val page = doc.currentPage
            val newPages = doc.pages.toMutableList()
            newPages[doc.currentPageIndex] = page.copy(
                attachments = page.attachments + AttachmentItem(x = pt.first, y = pt.second, title = title, uriOrUrl = uri.toString())
            )
            docs[activeDocIdx] = doc.copy(pages = newPages, isModified = true)
            pendingAttachmentPoint = null
            showNotice("Archivo adjuntado: $title")
        }
    }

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

    fun updateActiveDoc(transform: (BoardDocument) -> BoardDocument) {
        val current = docs.getOrElse(activeDocIdx) { return }
        docs[activeDocIdx] = transform(current)
    }

    fun snapshotForUndo(page: BoardPage) {
        undoStack.add(
            UndoSnapshot(
                page.index, page.strokes, page.shapes, page.texts, page.notes,
                page.stamps, page.emojis, page.comments, page.audios, page.attachments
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
            UndoSnapshot(cur.index, cur.strokes, cur.shapes, cur.texts, cur.notes, cur.stamps, cur.emojis, cur.comments, cur.audios, cur.attachments)
        )
        val newPages = doc.pages.toMutableList()
        newPages[doc.currentPageIndex] = cur.copy(
            strokes = snap.strokes, shapes = snap.shapes, texts = snap.texts, notes = snap.notes,
            stamps = snap.stamps, emojis = snap.emojis, comments = snap.comments, audios = snap.audios, attachments = snap.attachments
        )
        docs[activeDocIdx] = doc.copy(pages = newPages, isModified = true)
    }

    fun performRedo() {
        val snap = redoStack.removeLastOrNull() ?: return
        val doc = docs.getOrElse(activeDocIdx) { return }
        val cur = doc.currentPage
        undoStack.add(
            UndoSnapshot(cur.index, cur.strokes, cur.shapes, cur.texts, cur.notes, cur.stamps, cur.emojis, cur.comments, cur.audios, cur.attachments)
        )
        val newPages = doc.pages.toMutableList()
        newPages[doc.currentPageIndex] = cur.copy(
            strokes = snap.strokes, shapes = snap.shapes, texts = snap.texts, notes = snap.notes,
            stamps = snap.stamps, emojis = snap.emojis, comments = snap.comments, audios = snap.audios, attachments = snap.attachments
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
                if (!silent) showNotice("Guardado")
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
        showNotice("Leyendo en voz alta...")
    }

    fun stopReadingAloud() {
        ttsEngine?.stop()
        isSpeaking = false
    }

    fun selectTool(tool: ToolKind) {
        if (tool == ToolKind.SCREENSHOT) {
            captureToSystemScreenshots()
            return
        }
        if (tool == ToolKind.SOUND) {
            activeTool = tool
            showFloatingOptions = false
            pendingAudioPoint = (activePage.width * 0.5f) to (activePage.height * 0.5f)
            showAudioDialog = true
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

        // Exact UBStylusPalette Android behavior: 2nd tap on already-active tool toggles its REAL popup (only if hasToolOptions!)
        if (activeTool == tool) {
            if (hasToolOptions(tool)) showFloatingOptions = !showFloatingOptions
        } else {
            activeTool = tool
            showFloatingOptions = false
            spotlightActive = false
            if (tool != ToolKind.MEASURE) measureMode = MeasureMode.NONE
            else if (measureMode == MeasureMode.NONE) measureMode = MeasureMode.CALIBRATE
            if (tool == ToolKind.MARKER && penWidth < 20f) penWidth = 30f
            if (tool == ToolKind.PEN && penWidth > 20f) penWidth = 4f
        }
    }

    // Build shared ToolOptionsValues & ToolOptionsCallbacks for BOTH fixed top bar and floating popup
    val optValues = ToolOptionsValues(
        penStyle = penStyle, penColor = penColor, penWidth = penWidth, penAlpha = penAlpha,
        recognizeShapes = recognizeShapes, eraserMode = eraserMode, markerChiselTip = markerChiselTip,
        laserMode = laserMode, laserEffect = laserEffect, laserColor = laserColor, laserWidth = laserWidth,
        laserAlpha = laserAlpha, laserWaitSec = laserWaitSec, laserFadeSec = laserFadeSec,
        spotlightActive = spotlightActive, spotlightMode = spotlightMode, spotlightRadius = spotlightRadius,
        spotlightDarkness = spotlightDarkness, magnifierZoom = magnifierZoom, highlightFitText = highlightFitText,
        selectorMode = selectorMode, selectedStrokeCount = selectedStrokeIds.size, noteColor = noteColor,
        stampRemoveMode = stampRemoveMode, selectedStampIdx = selectedStampIdx, stampSize = stampSize,
        selectedEmoji = selectedEmoji, emojiSizePx = emojiSizePx, showComments = showComments,
        commentCount = activePage.comments.size, attachmentKind = attachmentKind,
        textFontFamily = textFontFamily, textSizeSp = textSizeSp, textBold = textBold, textItalic = textItalic,
        readSource = readSource, isSpeaking = isSpeaking, shapeKind = shapeKind, shapeFillColor = shapeFillColor,
        shapeDashStyle = shapeDashStyle, shapeBorderStyle = shapeBorderStyle,
        arrowStartEnding = arrowStartEnding, arrowEndEnding = arrowEndEnding, arrowTapered = arrowTapered,
        measureMode = measureMode, measureUnit = measureUnit, measureResult = measureResultText
    )

    val optCallbacks = ToolOptionsCallbacks(
        onPenStyle = { penStyle = it },
        onPenColor = { penColor = it },
        onPenWidth = { penWidth = it },
        onPenAlpha = { penAlpha = it },
        onRecognizeShapes = { recognizeShapes = it },
        onEraserMode = { eraserMode = it },
        onEraseAllAnnotations = {
            updateActivePage { it.copy(strokes = emptyList(), shapes = emptyList()) }
            showNotice("Anotaciones borradas")
        },
        onMarkerChiselTip = { markerChiselTip = it },
        onLaserMode = { laserMode = it },
        onLaserEffect = { laserEffect = it },
        onLaserColor = {
            laserColor = it
            if (laserEffect == LaserEffect.RAINBOW) laserEffect = LaserEffect.STANDARD
        },
        onLaserWidth = { laserWidth = it },
        onLaserAlpha = { laserAlpha = it },
        onLaserWait = { laserWaitSec = it },
        onLaserFade = { laserFadeSec = it },
        onToggleSpotlight = { mode ->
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
        onHighlightFitText = { highlightFitText = it },
        onSelectorMode = { selectorMode = it },
        onDeleteSelected = {
            if (selectedStrokeIds.isNotEmpty()) {
                val ids = selectedStrokeIds
                updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids }) }
                selectedStrokeIds = emptySet()
            }
        },
        onNoteColor = { noteColor = it },
        onStampRemoveMode = { stampRemoveMode = it },
        onSelectStamp = { customStampPath = null; selectedStampIdx = it },
        onPickCustomStampPng = { customStampPicker.launch(arrayOf("image/*")) },
        onStampSize = { stampSize = it },
        onSelectEmoji = { selectedEmoji = it },
        onEmojiSize = { emojiSizePx = it },
        onOpenGifs = { activeWebPanel = WebPanelKind.GIF },
        onCommentPrev = {
            if (activeDoc.currentPageIndex > 0) updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex - 1) }
        },
        onCommentNext = {
            if (activeDoc.currentPageIndex < activeDoc.pages.lastIndex) updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex + 1) }
        },
        onCommentList = { showCommentListDialog = true },
        onToggleComments = { showComments = !showComments },
        onCommentMerge = { showNotice("Notas rápidas combinadas en la página") },
        onAttachmentKind = { attachmentKind = it },
        onOpenAudioRecorder = {
            pendingAudioPoint = (activePage.width * 0.5f) to (activePage.height * 0.5f)
            showAudioDialog = true
        },
        onTextFontFamily = { textFontFamily = it },
        onTextSize = { textSizeSp = it },
        onTextBold = { textBold = it },
        onTextItalic = { textItalic = it },
        onInsertTextSnippet = { snippet ->
            dialogTextInput = snippet
            pendingTextPoint = (activePage.width * 0.35f) to (activePage.height * 0.35f)
        },
        onStartDictation = {
            showNotice("Toca el micrófono del teclado al insertar texto para dictar")
            dialogTextInput = ""
            pendingTextPoint = (activePage.width * 0.35f) to (activePage.height * 0.35f)
        },
        onReadSource = { readSource = it },
        onVoicePlay = { readPageAloud() },
        onVoicePause = { stopReadingAloud(); showNotice("Lectura pausada") },
        onVoiceStop = { stopReadingAloud(); showNotice("Lectura detenida") },
        onVoiceNextPage = {
            stopReadingAloud()
            if (activeDoc.currentPageIndex < activeDoc.pages.lastIndex) {
                updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex + 1) }
            }
        },
        onShapeKind = { shapeKind = it },
        onShapeFillColor = { shapeFillColor = it },
        onShapeDashStyle = { shapeDashStyle = it },
        onShapeBorderStyle = { shapeBorderStyle = it },
        onArrowStartEnding = { arrowStartEnding = it },
        onArrowEndEnding = { arrowEndEnding = it },
        onArrowTapered = { arrowTapered = it },
        onAiAction = { act ->
            activeWebPanel = WebPanelKind.AI
            showNotice("IA: $act")
        },
        onMeasureMode = { measureMode = it },
        onMeasureUnit = { measureUnit = it }
    )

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
        } else secondaryPdfBitmap = null
    }

    // Autosave loop
    LaunchedEffect(activeDoc.id, autoSaveMinutes) {
        while (true) {
            delay(autoSaveMinutes * 60_000L)
            val doc = docs.getOrNull(activeDocIdx)
            if (doc != null && doc.isModified && doc.ubzPath != null) {
                saveCurrentDocument(silent = true)
            }
        }
    }

    BackHandler {
        when {
            blackoutActive -> blackoutActive = false
            showMainMenu -> showMainMenu = false
            showTemplateStyle -> showTemplateStyle = false
            showFloatingOptions -> showFloatingOptions = false
            readingHighlightPopup -> readingHighlightPopup = false
            activeWebPanel != null -> activeWebPanel = null
            showPdfOutline -> showPdfOutline = false
            showPdfSearch -> showPdfSearch = false
            spotlightActive -> spotlightActive = false
            appMode == AppMode.READING -> appMode = AppMode.BOARD
            else -> {
                saveCurrentDocument(silent = true)
                onReturnToHub()
            }
        }
    }

    val topBarBg = if (darkChrome) Color(0xFF323232) else Color(0xFFE8ECF2)
    val optionsBarBg = if (darkChrome) Color(0xFF20242B) else Color(0xFFF4F6F9)
    val chromeFg = if (darkChrome) Color(0xFFF1F5F9) else Color(0xFF111827)
    val chromeMuted = if (darkChrome) Color(0xFF9CA3AF) else Color(0xFF4B5563)
    val accentBlue = Color(0xFF2F5FA8)

    Box(modifier = Modifier.fillMaxSize().background(if (darkChrome) Color(0xFF181A1F) else Color(0xFFE2E8F0))) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. FIXED TOP MENU BAR (#323232, hidden in Reading Mode) ──────
            if (appMode != AppMode.READING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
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

                    ModeDrawableButton(R.drawable.ic_tb_board, "Pizarra", appMode == AppMode.BOARD, chromeFg) { appMode = AppMode.BOARD }
                    ModeDrawableButton(R.drawable.ic_tb_dual_board, "Doble", appMode == AppMode.DUAL_BOARD, chromeFg) { appMode = AppMode.DUAL_BOARD }
                    ModeDrawableButton(R.drawable.ic_tb_reading, "Lectura", false, chromeFg) {
                        readingTone = ReadingTone.SEPIA
                        activeTool = ToolKind.HAND
                        appMode = AppMode.READING
                    }

                    Spacer(Modifier.weight(1f))

                    if (statusNotice != null) {
                        Text(statusNotice!!, color = Color(0xFF8FE3A0), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(end = 6.dp))
                    }

                    TopBarSmallButton(onClick = { saveCurrentDocument(false) }, bg = Color.Transparent) {
                        Icon(Icons.Default.Save, contentDescription = "Guardar", tint = chromeFg, modifier = Modifier.size(18.dp))
                    }

                    // Dark Mode
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { darkChrome = !darkChrome; prefsStore.darkMode = darkChrome }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(if (darkChrome) Icons.Default.DarkMode else Icons.Default.LightMode, contentDescription = null, tint = Color(0xFFF6D77A), modifier = Modifier.size(17.dp))
                        Text("Modo oscuro", color = chromeFg, fontSize = 11.sp)
                    }

                    // Pen-Only status icon (no checkbox)
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (penOnly) accentBlue else Color.Transparent)
                            .border(1.dp, if (penOnly) Color(0xFF60A5FA) else Color(0xFF4B5563), RoundedCornerShape(7.dp))
                            .clickable {
                                penOnly = !penOnly
                                prefsStore.penOnly = penOnly
                                showNotice(if (penOnly) "Solo lápiz activado" else "Solo lápiz desactivado")
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PenOnlyStatusIcon(penOnly = penOnly, tint = if (penOnly) Color.White else chromeFg)
                        Text("Solo lápiz", color = if (penOnly) Color.White else chromeFg, fontSize = 11.sp)
                    }

                    // Lock canvas / Lock PDF (dynamic label!)
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (canvasLocked) Color(0xFFDC2626) else Color.Transparent)
                            .clickable { canvasLocked = !canvasLocked }
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Image(
                            painter = painterResource(if (canvasLocked) R.drawable.ic_tb_lock_closed else R.drawable.ic_tb_lock_open),
                            contentDescription = "Bloquear",
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            if (activeDoc.isPdf) (if (canvasLocked) "Desbloq. PDF" else "Bloquear PDF")
                            else (if (canvasLocked) "Desbloq." else "Bloquear"),
                            color = if (canvasLocked) Color.White else chromeFg,
                            fontSize = 11.sp
                        )
                    }

                    // Index (PDF only)
                    TopBarSmallButton(onClick = { if (activeDoc.isPdf) showPdfOutline = !showPdfOutline }, bg = if (showPdfOutline && activeDoc.isPdf) accentBlue else Color.Transparent, enabled = activeDoc.isPdf) {
                        Image(painter = painterResource(R.drawable.ic_tb_outline), contentDescription = "Índice", modifier = Modifier.size(19.dp), alpha = if (activeDoc.isPdf) 1f else 0.35f)
                    }

                    // Search (PDF only)
                    TopBarSmallButton(onClick = { if (activeDoc.isPdf) showPdfSearch = !showPdfSearch }, bg = if (showPdfSearch && activeDoc.isPdf) accentBlue else Color.Transparent, enabled = activeDoc.isPdf) {
                        Image(painter = painterResource(R.drawable.ic_tb_search), contentDescription = "Buscar", modifier = Modifier.size(19.dp), alpha = if (activeDoc.isPdf) 1f else 0.35f)
                    }

                    // Collapse / expand board toolbar
                    TopBarSmallButton(onClick = { toolbarHidden = !toolbarHidden }, bg = Color.Transparent) {
                        Text(if (toolbarHidden) "▼" else "▲", color = chromeFg, fontSize = 12.sp)
                    }
                }

                // ── 2. DEDICATED DOCUMENT TABS BAR (#20242B, yellow active tab) ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(Color(0xFF20242B))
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
                                    .background(if (selected) Color(0xFFF6D77A) else Color(0xFF323842))
                                    .clickable { activeDocIdx = idx }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = (if (doc.isPdf) "PDF · " else "") + doc.name + (if (doc.isModified) " *" else ""),
                                    color = if (selected) Color(0xFF111111) else Color(0xFFD8D8D8),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(min = 80.dp, max = 220.dp)
                                )
                                if (docs.size > 1) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Cerrar",
                                        tint = if (selected) Color(0xFF111111) else Color(0xFF9CA3AF),
                                        modifier = Modifier.size(13.dp).clickable {
                                            docs.removeAt(idx)
                                            if (activeDocIdx >= docs.size) activeDocIdx = docs.lastIndex
                                        }
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color(0xFF323842))
                                .clickable { newBoardName = ""; showNewBoardDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Nueva pizarra", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // ── 3. FIXED BOARD TOOL OPTIONS BAR (UNIFORM 72dp HEIGHT) ────
                if (!toolbarHidden) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .background(optionsBarBg)
                            .border(0.5.dp, Color(0xFF3A4250))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Undo / Redo
                        OptionDrawableButton(R.drawable.ic_tb_undo, "Deshacer", enabled = undoStack.isNotEmpty()) { performUndo() }
                        OptionDrawableButton(R.drawable.ic_tb_redo, "Rehacer", enabled = redoStack.isNotEmpty()) { performRedo() }

                        Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))

                        // Contextual Tool Options Bar (EXACT 22-tool options!)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            MasterToolOptionsBody(tool = activeTool, v = optValues, cb = optCallbacks, isPopup = false, fg = chromeFg)
                        }

                        Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))

                        // Exact UBPageButtons (Add page / Delete page stacked)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            MiniIconBtn(R.drawable.ic_tb_add_page, "Agregar pág", true) {
                                updateActiveDoc { doc ->
                                    doc.copy(pages = doc.pages + BoardPage(index = doc.pages.size), currentPageIndex = doc.pages.size, isModified = true)
                                }
                            }
                            MiniIconBtn(R.drawable.ic_tb_delete_page, "Borrar pág", activeDoc.pages.size > 1) {
                                updateActiveDoc { doc ->
                                    val list = doc.pages.toMutableList()
                                    list.removeAt(doc.currentPageIndex)
                                    val re = list.mapIndexed { i, p -> p.copy(index = i) }
                                    doc.copy(pages = re, currentPageIndex = doc.currentPageIndex.coerceAtMost(re.lastIndex), isModified = true)
                                }
                            }
                        }

                        // Previous page
                        OptionDrawableButton(R.drawable.ic_tb_prev_page, "Anterior", enabled = activeDoc.currentPageIndex > 0) {
                            updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex - 1).coerceAtLeast(0)) }
                        }

                        // Exact UBPageIndicator (Page N / Total + Rotate Left / Rotate Right)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${activeDoc.currentPageIndex + 1} / ${activeDoc.pages.size}", color = chromeFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                MiniIconBtn(R.drawable.ic_tb_rotate_left, "Rotar -90°", true) {
                                    updateActivePage(recordUndo = false) { it.copy(rotationDeg = (it.rotationDeg - 90 + 360) % 360) }
                                    showNotice("Página rotada -90°")
                                }
                                MiniIconBtn(R.drawable.ic_tb_rotate_right, "Rotar +90°", true) {
                                    updateActivePage(recordUndo = false) { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
                                    showNotice("Página rotada +90°")
                                }
                            }
                        }

                        // Next page
                        OptionDrawableButton(R.drawable.ic_tb_next_page, "Siguiente", enabled = activeDoc.currentPageIndex < activeDoc.pages.lastIndex) {
                            updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex + 1).coerceAtMost(it.pages.lastIndex)) }
                        }

                        Box(Modifier.width(1.dp).height(44.dp).background(Color(0xFF3A4250)))

                        // Backgrounds / Templates
                        OptionDrawableButton(R.drawable.ic_tb_bg, "Estilo plantilla") {
                            showTemplateStyle = !showTemplateStyle
                        }

                        // Erase menu (Clear page / Erase annotations / Erase background)
                        Box {
                            OptionDrawableButton(R.drawable.ic_tb_clear, "Borrar") { showEraseMenu = true }
                            DropdownMenu(expanded = showEraseMenu, onDismissRequest = { showEraseMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Limpiar página completa") },
                                    onClick = {
                                        showEraseMenu = false
                                        updateActivePage {
                                            it.copy(
                                                strokes = emptyList(), shapes = emptyList(), texts = emptyList(),
                                                notes = emptyList(), stamps = emptyList(), emojis = emptyList(),
                                                comments = emptyList(), audios = emptyList(), attachments = emptyList()
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Borrar solo anotaciones (trazos y formas)") },
                                    onClick = {
                                        showEraseMenu = false
                                        updateActivePage { it.copy(strokes = emptyList(), shapes = emptyList()) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Borrar fondo / plantilla") },
                                    onClick = {
                                        showEraseMenu = false
                                        updateActivePage(recordUndo = false) {
                                            it.copy(background = PageBackground.PLAIN, template = TemplateKind.NONE, backgroundColor = AColor.WHITE)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ── 4. MAIN GPU CANVAS AREA + OPTIONAL AI/GIF WEB PANEL ─────────
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx -> GpuBoardView(ctx).also { boardViewRef = it } },
                        update = { view ->
                            view.page = activePage
                            view.pdfBitmap = primaryPdfBitmap
                            view.activeTool = activeTool
                            view.penStyle = penStyle
                            view.penColor = penColor
                            view.penWidth = penWidth
                            view.penAlpha = penAlpha
                            view.recognizeShapes = recognizeShapes
                            view.eraserMode = eraserMode
                            view.markerChiselTip = markerChiselTip
                            view.laserColor = laserColor
                            view.laserMode = laserMode
                            view.laserEffect = laserEffect
                            view.laserWidth = laserWidth
                            view.laserAlpha = laserAlpha
                            view.selectorMode = selectorMode
                            view.stampRemoveMode = stampRemoveMode
                            view.shapeKind = shapeKind
                            view.shapeFillColor = shapeFillColor
                            view.shapeDashStyle = shapeDashStyle
                            view.shapeBorderStyle = shapeBorderStyle
                            view.arrowStartEnding = arrowStartEnding
                            view.arrowEndEnding = arrowEndEnding
                            view.arrowTapered = arrowTapered
                            view.penOnly = penOnly
                            view.canvasLocked = canvasLocked
                            view.showRulers = showRulers && appMode != AppMode.READING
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

                            view.onStrokeCommitted = { stroke -> updateActivePage { p -> p.copy(strokes = p.strokes + stroke) } }
                            view.onShapeCommitted = { shape -> updateActivePage { p -> p.copy(shapes = p.shapes + shape) } }
                            view.onEraseStrokeIds = { ids -> updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids }) } }
                            view.onReplaceStrokes = { next -> updateActivePage { p -> p.copy(strokes = next) } }
                            view.onRemoveStampId = { id -> updateActivePage { p -> p.copy(stamps = p.stamps.filterNot { it.id == id }) } }
                            view.onTapForText = { x, y -> dialogTextInput = ""; pendingTextPoint = x to y }
                            view.onTapForNote = { x, y -> dialogTextInput = ""; pendingNotePoint = x to y }
                            view.onTapForStamp = { x, y ->
                                val (lbl, col) = STAMPS_LIST.getOrElse(selectedStampIdx) { STAMPS_LIST.first() }
                                updateActivePage { p ->
                                    p.copy(stamps = p.stamps + StampItem(x = x, y = y, label = lbl, color = col, size = stampSize, imagePath = customStampPath))
                                }
                            }
                            view.onTapForEmoji = { x, y ->
                                updateActivePage { p ->
                                    p.copy(emojis = p.emojis + EmojiItem(x = x, y = y, emoji = selectedEmoji, sizePx = emojiSizePx))
                                }
                            }
                            view.onTapForComment = { x, y -> dialogTextInput = ""; pendingCommentPoint = x to y }
                            view.onTapForAudio = { x, y -> pendingAudioPoint = x to y; showAudioDialog = true }
                            view.onTapForAttachment = { x, y ->
                                pendingAttachmentPoint = x to y
                                if (attachmentKind == AttachmentKind.FILE) {
                                    fileAttachPicker.launch(arrayOf("*/*"))
                                } else {
                                    dialogTextInput = ""; dialogUrlInput = ""
                                }
                            }
                            view.onPlayAudioFile = { path -> audioEngine.playFile(path); showNotice("Reproduciendo audio...") }
                            view.onSelectionChanged = { ids -> selectedStrokeIds = ids }
                            view.onTransformChanged = { z, px, py -> updateActiveDoc { it.copy(zoom = z, panX = px, panY = py) } }
                            view.onMeasureCalibrated = { ppu -> measurePpu = ppu; showNotice("Referencia calibrada (1 $measureUnit)") }
                            view.onMeasureResultChanged = { text -> measureResultText = text }
                        }
                    )

                    // ── REAL UBToolOptionsPopup (2nd tap on active tool, tool-specific!) ──
                    if (showFloatingOptions && hasToolOptions(activeTool) && appMode != AppMode.READING) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xF520242B))
                                .border(1.dp, Color(0xFF475569), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.width(340.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(activeTool.labelEs, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp).clickable { showFloatingOptions = false })
                            }
                            MasterToolOptionsBody(tool = activeTool, v = optValues, cb = optCallbacks, isPopup = true, fg = Color.White)
                        }
                    }
                }

                // Dual Board secondary canvas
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
                    NativeWebSidePanel(kind = activeWebPanel!!, onClose = { activeWebPanel = null })
                }
            }
        }

        // ── 5. CUSTOMIZABLE FLOATING STYLUS PALETTE (Hidden in Reading Mode) ─
        val barCornerDp = ((barStyle.roundnessPercent / 100f) * 24f).dp
        val barInnerColor = Color(barStyle.innerColor).copy(alpha = (barStyle.opacityPercent / 100f).coerceIn(0.2f, 1f))
        val barOuterColor = Color(barStyle.outerColor)

        if (appMode != AppMode.READING) {
            val visibleTools = remember(toolOrder, hiddenTools) { toolOrder.filterNot { it in hiddenTools } }
            val barAlignment = when (barStyle.edge) {
                BarEdge.RIGHT -> Alignment.CenterEnd
                BarEdge.LEFT -> Alignment.CenterStart
                BarEdge.TOP -> Alignment.TopCenter
                BarEdge.BOTTOM -> Alignment.BottomCenter
            }

            Box(
                modifier = Modifier
                    .align(barAlignment)
                    .padding(
                        top = if (barStyle.edge == BarEdge.TOP) 152.dp else 10.dp,
                        bottom = 10.dp, start = 8.dp, end = 8.dp
                    )
            ) {
                FloatingStylusPalette(
                    barStyle = barStyle,
                    barCornerDp = barCornerDp,
                    barInnerColor = barInnerColor,
                    barOuterColor = barOuterColor,
                    collapsed = barAutoHiddenCollapsed,
                    onCollapsedChange = { barAutoHiddenCollapsed = it },
                    visibleTools = visibleTools,
                    activeTool = activeTool,
                    spotlightMode = spotlightMode,
                    attachmentKind = attachmentKind,
                    onSelectTool = { selectTool(it) }
                )
            }

            // ── 6. FLOATING ZOOM PALETTE (Bottom-Right, UBZoomPalette parity) ─
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = if (barStyle.edge == BarEdge.RIGHT) 72.dp else 14.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xDD20242B))
                    .border(1.dp, Color(0xFF475569), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable { boardViewRef?.zoomOut() },
                    contentAlignment = Alignment.Center
                ) { Text("−", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                Text(
                    "${(activeDoc.zoom * 100f).roundToInt()} %",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { boardViewRef?.setZoomPercent(100f) }.padding(horizontal = 4.dp)
                )
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable { boardViewRef?.zoomIn() },
                    contentAlignment = Alignment.Center
                ) { Text("+", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }

        // ── 7. REAL FLOATING READING MODE BAR (UBReadingBar parity) ──────────
        if (appMode == AppMode.READING) {
            Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) {
                FloatingReadingBarOverlay(
                    barCornerDp = barCornerDp,
                    barInnerColor = barInnerColor,
                    barOuterColor = barOuterColor,
                    pageIndex = activeDoc.currentPageIndex,
                    pageCount = activeDoc.pages.size,
                    isSpeaking = isSpeaking,
                    activeTool = activeTool,
                    penColor = penColor,
                    readingTone = readingTone,
                    highlightPopupOpen = readingHighlightPopup,
                    optValues = optValues,
                    optCallbacks = optCallbacks,
                    onPrevPage = { if (activeDoc.currentPageIndex > 0) updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex - 1) } },
                    onNextPage = { if (activeDoc.currentPageIndex < activeDoc.pages.lastIndex) updateActiveDoc { it.copy(currentPageIndex = it.currentPageIndex + 1) } },
                    onToggleSpeak = { if (isSpeaking) stopReadingAloud() else readPageAloud() },
                    onToggleHighlight = { activeTool = if (activeTool == ToolKind.HIGHLIGHT) ToolKind.HAND else ToolKind.HIGHLIGHT },
                    onToggleHighlightPopup = { readingHighlightPopup = !readingHighlightPopup },
                    onCycleTone = {
                        readingTone = when (readingTone) {
                            ReadingTone.SEPIA -> ReadingTone.DARK
                            ReadingTone.DARK -> ReadingTone.NORMAL
                            ReadingTone.NORMAL -> ReadingTone.SEPIA
                        }
                    },
                    onExitReading = {
                        stopReadingAloud()
                        readingHighlightPopup = false
                        appMode = AppMode.BOARD
                    }
                )
            }
        }

        // ── 8. FULL 2-COLUMN MASTER BOARD TOUCH MENU ────────────────────────
        if (showMainMenu) {
            MasterBoardMainMenuOverlay(
                menuCategory = menuCategory,
                onSelectCategory = { menuCategory = it },
                showCustomizeVisibility = showCustomizeVisibility,
                onShowCustomizeVisibility = { showCustomizeVisibility = it },
                toolOrder = toolOrder,
                hiddenTools = hiddenTools,
                activeTool = activeTool,
                onToggleToolVisibility = { tool, visible ->
                    hiddenTools = if (visible) hiddenTools - tool else hiddenTools + tool
                    prefsStore.saveHiddenTools(hiddenTools)
                },
                onSelectTool = { selectTool(it) },
                inicioCards = listOf(
                    "Volver al inicio" to { showMainMenu = false; saveCurrentDocument(true); onReturnToHub() },
                    "Nueva pizarra" to { showMainMenu = false; newBoardName = ""; showNewBoardDialog = true },
                    "Abrir / Importar PDF" to { showMainMenu = false; onRequestOpenPdf() },
                    "Guardar (.ubz)" to { showMainMenu = false; saveCurrentDocument(false) },
                    "Guardar como PNG" to {
                        showMainMenu = false
                        boardViewRef?.renderPageBitmap()?.let { bmp ->
                            val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_export", Bitmap.CompressFormat.PNG, "png")
                            showNotice(if (ok) "Exportado como PNG" else "Error al exportar")
                        }
                    },
                    "Guardar como JPG" to {
                        showMainMenu = false
                        boardViewRef?.renderPageBitmap()?.let { bmp ->
                            val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_export", Bitmap.CompressFormat.JPEG, "jpg")
                            showNotice(if (ok) "Exportado como JPG" else "Error al exportar")
                        }
                    },
                    "Exportar como PDF" to {
                        showMainMenu = false
                        boardViewRef?.renderPageBitmap()?.let { bmp ->
                            val ok = exportBitmapToPdf(context, bmp, activeDoc.name)
                            showNotice(if (ok) "Exportado como PDF en Descargas" else "Error al exportar PDF")
                        }
                    },
                    "Preferencias..." to { showMainMenu = false; showPreferencesDialog = true }
                ),
                edicionCards = listOf(
                    "Tamaño 16:9 (Ancho)" to {
                        showMainMenu = false
                        updateActivePage(recordUndo = false) { it.copy(width = 1920f, height = 1080f) }
                        showNotice("Hoja ajustada a 16:9")
                    },
                    "Tamaño 4:3 (Clásico)" to {
                        showMainMenu = false
                        updateActivePage(recordUndo = false) { it.copy(width = 1600f, height = 1200f) }
                        showNotice("Hoja ajustada a 4:3")
                    },
                    (if (showRulers) "✓ Reglas del lienzo (px)" else "Reglas del lienzo (px)") to {
                        showRulers = !showRulers; prefsStore.showRulers = showRulers
                    },
                    "Deshacer" to { showMainMenu = false; performUndo() },
                    "Rehacer" to { showMainMenu = false; performRedo() },
                    "Suspender (Pantalla negra)" to { showMainMenu = false; blackoutActive = true },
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
                ),
                personalizacionCards = listOf(
                    "Pizarra / PDF (Mostrar u ocultar)" to { showCustomizeVisibility = true },
                    "Mover elementos..." to { showMainMenu = false; showMoveItemsDialog = true },
                    "Estilo barra..." to { showMainMenu = false; showBarStyleDialog = true },
                    (if (darkChrome) "✓ Modo oscuro" else "Modo oscuro") to { darkChrome = !darkChrome; prefsStore.darkMode = darkChrome },
                    "Dirección: ${pageFlow.labelEs}" to {
                        val entries = PageFlow.entries
                        pageFlow = entries[(entries.indexOf(pageFlow) + 1) % entries.size]
                        prefsStore.pageFlow = pageFlow
                    },
                    "Preferencias generales..." to { showMainMenu = false; showPreferencesDialog = true }
                ),
                acercaCards = listOf(
                    "Atajos de teclado" to { showMainMenu = false; showShortcutsDialog = true },
                    "Master Board en GitHub" to { showMainMenu = false; openExternalUrl(context, GITHUB_REPO_URL) },
                    "Actualizar (Descargar APK)" to { showMainMenu = false; openExternalUrl(context, RELEASE_PAGE_URL) },
                    "Acerca de Master Board" to { showMainMenu = false; showAboutDialog = true }
                ),
                onClose = { showMainMenu = false }
            )
        }

        // ── 9. DIALOGS & OVERLAYS ───────────────────────────────────────────
        if (blackoutActive) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black).clickable { blackoutActive = false },
                contentAlignment = Alignment.Center
            ) {
                Text("Toca cualquier lugar para volver a Master Board", color = Color(0xFF475569), fontSize = 14.sp)
            }
        }

        if (showTemplateStyle) {
            TemplateStyleOverlay(
                page = activePage,
                pageFlow = pageFlow,
                weekStartsOnSunday = weekStartsOnSunday,
                onUpdatePage = { transform -> updateActivePage(recordUndo = false, transform = transform) },
                onChangeFlow = { pageFlow = it; prefsStore.pageFlow = it },
                onToggleSunday = { weekStartsOnSunday = it; prefsStore.weekStartsOnSunday = it },
                onClose = { showTemplateStyle = false }
            )
        }

        if (showBarStyleDialog) {
            BarStyleDialog(
                initial = barStyle,
                onApply = { cfg -> barStyle = cfg; barAutoHiddenCollapsed = false; prefsStore.saveBarStyle(cfg); showNotice("Estilo de barra aplicado") },
                onDismiss = { showBarStyleDialog = false }
            )
        }

        if (showMoveItemsDialog) {
            MoveItemsDialog(
                currentOrder = toolOrder,
                onApply = { newOrder -> toolOrder = newOrder; prefsStore.saveToolOrder(newOrder); showNotice("Orden guardado") },
                onDismiss = { showMoveItemsDialog = false }
            )
        }

        if (showPreferencesDialog) {
            PreferencesDialog(
                autoSaveMinutes = autoSaveMinutes, showRulers = showRulers, pageFlow = pageFlow, darkMode = darkChrome,
                onSave = { mins, rulers, flow, dark ->
                    autoSaveMinutes = mins; showRulers = rulers; pageFlow = flow; darkChrome = dark
                    prefsStore.autoSaveMinutes = mins; prefsStore.showRulers = rulers; prefsStore.pageFlow = flow; prefsStore.darkMode = dark
                    showNotice("Preferencias guardadas")
                },
                onDismiss = { showPreferencesDialog = false }
            )
        }

        if (showShortcutsDialog) ShortcutsDialog(onDismiss = { showShortcutsDialog = false })
        if (showAboutDialog) AboutMasterBoardDialog(onDismiss = { showAboutDialog = false })

        if (showAudioDialog) {
            AudioRecorderDialog(
                engine = audioEngine,
                onInsertAudio = { path ->
                    val pt = pendingAudioPoint ?: (activePage.width * 0.5f to activePage.height * 0.5f)
                    updateActivePage { p -> p.copy(audios = p.audios + AudioMarkItem(x = pt.first, y = pt.second, filePath = path, label = File(path).nameWithoutExtension)) }
                    showNotice("Audio insertado (toca para reproducir)")
                },
                onDismiss = { showAudioDialog = false }
            )
        }

        if (showCommentListDialog) {
            AlertDialog(
                onDismissRequest = { showCommentListDialog = false },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Lista de notas rápidas (${activePage.comments.size})") },
                text = {
                    if (activePage.comments.isEmpty()) Text("No hay notas rápidas en esta página.", color = Color(0xFF94A3B8))
                    else LazyColumn(modifier = Modifier.width(360.dp).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(activePage.comments) { cm ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF2B313C)).padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cm.text, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.Close, contentDescription = "Borrar", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp).clickable {
                                    updateActivePage { p -> p.copy(comments = p.comments.filterNot { it.id == cm.id }) }
                                })
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showCommentListDialog = false }) { Text("Cerrar", color = Color(0xFF93C5FD)) } }
            )
        }

        if (showPdfOutline && activeDoc.isPdf) {
            AlertDialog(
                onDismissRequest = { showPdfOutline = false },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Índice de páginas (${activeDoc.pages.size})", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.width(340.dp).heightIn(max = 360.dp)) {
                        items(activeDoc.pages) { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .background(if (p.index == activeDoc.currentPageIndex) accentBlue else Color.Transparent)
                                    .clickable { updateActiveDoc { it.copy(currentPageIndex = p.index) }; showPdfOutline = false }
                                    .padding(10.dp)
                            ) { Text("Página ${p.index + 1}", color = Color.White, fontSize = 13.sp) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showPdfOutline = false }) { Text("Cerrar", color = Color(0xFF93C5FD)) } }
            )
        }

        if (showPdfSearch && activeDoc.isPdf) {
            AlertDialog(
                onDismissRequest = { showPdfSearch = false },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Ir a página / Buscar", fontWeight = FontWeight.Bold) },
                text = { OutlinedTextField(value = pdfSearchQuery, onValueChange = { pdfSearchQuery = it }, label = { Text("Número de página o texto") }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        val n = pdfSearchQuery.trim().toIntOrNull()
                        if (n != null && n in 1..activeDoc.pages.size) {
                            updateActiveDoc { it.copy(currentPageIndex = n - 1) }; showPdfSearch = false
                        } else {
                            val idx = activeDoc.pages.indexOfFirst { p -> p.texts.any { it.text.contains(pdfSearchQuery, true) } || p.notes.any { it.text.contains(pdfSearchQuery, true) } }
                            if (idx >= 0) { updateActiveDoc { it.copy(currentPageIndex = idx) }; showPdfSearch = false }
                            else showNotice("Sin coincidencias")
                        }
                    }, colors = ButtonDefaults.buttonColors(containerColor = accentBlue)) { Text("Buscar") }
                },
                dismissButton = { TextButton(onClick = { showPdfSearch = false }) { Text("Cancelar", color = Color(0xFFCBD5E1)) } }
            )
        }

        if (showNewBoardDialog) {
            AlertDialog(
                onDismissRequest = { showNewBoardDialog = false },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Nueva pizarra", fontWeight = FontWeight.Bold) },
                text = { OutlinedTextField(value = newBoardName, onValueChange = { newBoardName = it }, label = { Text("Nombre del proyecto") }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        val file = repository.newProjectFile(newBoardName.ifBlank { "Pizarra" })
                        docs.add(BoardDocument(name = file.nameWithoutExtension, ubzPath = file.absolutePath))
                        activeDocIdx = docs.lastIndex
                        showNewBoardDialog = false
                        saveCurrentDocument(true)
                    }, colors = ButtonDefaults.buttonColors(containerColor = accentBlue)) { Text("Crear") }
                },
                dismissButton = { TextButton(onClick = { showNewBoardDialog = false }) { Text("Cancelar", color = Color(0xFFCBD5E1)) } }
            )
        }

        if (pendingTextPoint != null) {
            AlertDialog(
                onDismissRequest = { pendingTextPoint = null },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Escribir texto ($textFontFamily · ${textSizeSp.roundToInt()}pt)") },
                text = { OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Texto") }) },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingTextPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p ->
                                p.copy(texts = p.texts + TextItem(x = pt.first, y = pt.second, text = dialogTextInput, color = penColor, fontSizeSp = textSizeSp, bold = textBold, italic = textItalic, fontFamily = textFontFamily))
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
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Agregar nota adhesiva") },
                text = { OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Nota") }) },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingNotePoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p -> p.copy(notes = p.notes + NoteItem(x = pt.first, y = pt.second, text = dialogTextInput, backgroundColor = noteColor)) }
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
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Nota rápida / Comentario") },
                text = { OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Comentario") }) },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingCommentPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p -> p.copy(comments = p.comments + CommentItem(x = pt.first, y = pt.second, text = dialogTextInput)) }
                        }
                        pendingCommentPoint = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { pendingCommentPoint = null }) { Text("Cancelar") } }
            )
        }

        if (pendingAttachmentPoint != null && attachmentKind == AttachmentKind.HYPERLINK) {
            AlertDialog(
                onDismissRequest = { pendingAttachmentPoint = null },
                containerColor = Color(0xFF20242B), titleContentColor = Color.White,
                title = { Text("Insertar hipervínculo") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Título") })
                        OutlinedTextField(value = dialogUrlInput, onValueChange = { dialogUrlInput = it }, label = { Text("URL (https://...)") })
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingAttachmentPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p -> p.copy(attachments = p.attachments + AttachmentItem(x = pt.first, y = pt.second, title = dialogTextInput, uriOrUrl = dialogUrlInput)) }
                        }
                        pendingAttachmentPoint = null
                    }) { Text("Insertar") }
                },
                dismissButton = { TextButton(onClick = { pendingAttachmentPoint = null }) { Text("Cancelar") } }
            )
        }
    }
}

@Composable
private fun ModeDrawableButton(drawableRes: Int, label: String, selected: Boolean, fg: Color, onClick: () -> Unit) {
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
private fun TopBarSmallButton(onClick: () -> Unit, bg: Color, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(7.dp)).background(bg).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun OptionDrawableButton(drawableRes: Int, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Image(painter = painterResource(drawableRes), contentDescription = desc, modifier = Modifier.size(26.dp), alpha = if (enabled) 1f else 0.35f)
    }
}

@Composable
private fun MiniIconBtn(drawableRes: Int, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Image(painter = painterResource(drawableRes), contentDescription = desc, modifier = Modifier.size(19.dp), alpha = if (enabled) 1f else 0.35f)
    }
}

@Composable
private fun StylusToolTile(drawableRes: Int, label: String, selected: Boolean, onClick: () -> Unit) {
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
private fun MenuCardsGrid(items: List<Pair<String, () -> Unit>>) {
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

@Composable
private fun PenOnlyStatusIcon(penOnly: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width; val h = size.height
        drawLine(tint, Offset(w * 0.5f, h * 0.15f), Offset(w * 0.5f, h * 0.85f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.32f), Offset(w * 0.5f, h * 0.12f), strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.32f), Offset(w * 0.5f, h * 0.12f), strokeWidth = 2f, cap = StrokeCap.Round)
        if (!penOnly) drawLine(Color(0xFFEF4444), Offset(w * 0.15f, h * 0.85f), Offset(w * 0.85f, h * 0.15f), strokeWidth = 2.4f, cap = StrokeCap.Round)
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun saveBitmapToScreenshots(
    context: Context,
    bitmap: Bitmap,
    baseName: String,
    format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
    ext: String = "png"
): Boolean = runCatching {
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
    context.contentResolver.openOutputStream(uri)?.use { out -> bitmap.compress(format, 95, out) }
    true
}.getOrDefault(false)

private fun exportBitmapToPdf(context: Context, bitmap: Bitmap, baseName: String): Boolean = runCatching {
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
    context.contentResolver.openOutputStream(uri)?.use { out -> pdf.writeTo(out) }
    pdf.close()
    true
}.getOrDefault(false)

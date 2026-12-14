package org.masterboard.nativeapp.ui

import org.masterboard.nativeapp.model.AppThemeMode
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.masterboard.nativeapp.data.tableRows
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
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
    themeMode: AppThemeMode,
    colors: WorkspaceColors,
    onThemeChange: (AppThemeMode) -> Unit,
    audioEngine: AudioRecorderEngine,
    onReturnToHub: () -> Unit,
    onRequestOpenPdf: () -> Unit
) {
    val context = LocalContext.current
    val window = LocalConfiguration.current
    val layout = WorkspaceLayout.forWindow(window.screenWidthDp, window.screenHeightDp)
    val tallTablet = layout == WorkspaceLayout.TABLET_TALL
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
    var pressure by remember { mutableStateOf(prefsStore.pressure) }
    var bottomOptions by remember { mutableStateOf(prefsStore.bottomOptions) }
    var barStyle by remember { mutableStateOf(prefsStore.loadBarStyle()) }
    var portraitEdge by remember(barStyle.edge) {
        mutableStateOf(if (barStyle.edge == BarEdge.RIGHT) BarEdge.RIGHT else BarEdge.LEFT)
    }
    var hiddenTools by remember { mutableStateOf(prefsStore.loadHiddenTools()) }
    var toolOrder by remember { mutableStateOf(prefsStore.loadToolOrder()) }
    var darkCanvas by remember { mutableStateOf(prefsStore.darkCanvas) }
    fun toggleCanvas() {
        darkCanvas = !darkCanvas
        prefsStore.darkCanvas = darkCanvas
    }
    var penOnly by remember { mutableStateOf(prefsStore.penOnly) }
    var showRulers by remember { mutableStateOf(prefsStore.showRulers) }
    var autoSaveMinutes by remember { mutableIntStateOf(prefsStore.autoSaveMinutes) }
    var pageFlow by remember { mutableStateOf(prefsStore.pageFlow) }
    var weekStartsOnSunday by remember { mutableStateOf(prefsStore.weekStartsOnSunday) }

    // Modes & chrome state
    var pairIds by remember { mutableStateOf(emptyList<String>()) }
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
    val inkReader = remember { InkReader() }
    DisposableEffect(inkReader) { onDispose { inkReader.close() } }
    var handwriting by remember { mutableStateOf(false) }
    var inkReady by remember { mutableStateOf(false) }
    var inkBatch by remember(activeDoc.id,activeDoc.currentPageIndex) {
        mutableStateOf(emptyList<org.masterboard.nativeapp.model.StrokeItem>())
    }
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
    var highlightFitText by remember { mutableStateOf(true) }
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
    var selectedStrokeIds by remember(activeDoc.id,activeDoc.currentPageIndex,activeTool) { mutableStateOf<Set<String>>(emptySet()) }
    // Separate histories survive changing focus between the two canvases.
    val histories = remember { linkedMapOf<Pair<String,Int>, Pair<MutableList<UndoSnapshot>, MutableList<UndoSnapshot>>>() }
    fun history(doc: BoardDocument) = histories.getOrPut(doc.id to doc.currentPageIndex) {
        if (histories.size >= 12) histories.remove(histories.keys.first())
        mutableStateListOf<UndoSnapshot>() to mutableStateListOf<UndoSnapshot>()
    }
    val (undoStack, redoStack) = history(activeDoc)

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
    var aiAction by remember { mutableStateOf("") }
    var aiRequest by remember { mutableStateOf("") }
    var aiFile by remember { mutableStateOf<android.net.Uri?>(null) }
    var activeWebPanel by remember { mutableStateOf<WebPanelKind?>(null) }
    var showPdfOutline by remember { mutableStateOf(false) }
    var showPdfSearch by remember(activeDoc.id) { mutableStateOf(false) }
    var hit by remember(activeDoc.id, showPdfSearch) { mutableStateOf<org.masterboard.nativeapp.data.SearchHit?>(null) }
    var revealRequest by remember { mutableIntStateOf(0) }
    val pdf = remember(activeDoc.pdfUri) { activeDoc.pdfUri?.let { org.masterboard.nativeapp.data.PdfContent(context,it) } }
    var loaded by remember(pdf,activePage.pdfPageIndex) { mutableStateOf(activePage.pdfPageIndex==null) }
    val lines by androidx.compose.runtime.produceState<List<org.masterboard.nativeapp.data.PdfLine>>(emptyList(),pdf,activePage.pdfPageIndex) {
        value=emptyList()
        val index=activePage.pdfPageIndex
        if(pdf!=null && index!=null) value=runCatching { pdf.lines(index,activePage.width,activePage.height) }.getOrDefault(emptyList())
        loaded=true
    }
    val bookmarks by androidx.compose.runtime.produceState<List<org.masterboard.nativeapp.data.PageLink>?>(null,pdf,activeDoc.pages.map { it.pdfPageIndex }) {
        value=null
        if(pdf!=null) value=runCatching { pdf.outline(activeDoc) }.getOrNull()
    }
    var thumbnails by remember { mutableStateOf(false) }
    var voiceText by remember(activeDoc.id,activeDoc.currentPageIndex,readSource) { mutableStateOf("") }
    var resumeText by remember { mutableStateOf("") }
    var spoken by remember { mutableStateOf("") }
    var advance by remember { mutableStateOf(false) }
    var speakingId by remember { mutableStateOf("") }
    var audioMark by remember(activeDoc.id,activeDoc.currentPageIndex) { mutableStateOf<AudioMarkItem?>(null) }
    var askDelete by remember(activeDoc.id,activeDoc.currentPageIndex) { mutableStateOf(false) }
    DisposableEffect(activeDoc.id,activeDoc.currentPageIndex,activeTool) { onDispose { audioEngine.stopPlayback() } }

    var showNewBoardDialog by remember { mutableStateOf(false) }
    var newBoardName by remember { mutableStateOf("") }
    var editing by remember(activeDoc.id,activeDoc.currentPageIndex,activeTool) { mutableStateOf<TextItem?>(null) }
    var existingNote by remember(activeDoc.id,activeDoc.currentPageIndex,activeTool) { mutableStateOf<NoteItem?>(null) }
    var existingComment by remember { mutableStateOf<CommentItem?>(null) }
    val flash = remember { androidx.compose.animation.core.Animatable(0f) }
    var pendingNotePoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingCommentPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var pendingAttachmentPoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var dialogTextInput by remember { mutableStateOf("") }
    var dialogUrlInput by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // PDF bitmaps
    var pageRendered by remember(activeDoc.id,activeDoc.currentPageIndex) {
        mutableStateOf(activePage.pdfPageIndex == null)
    }
    var boardViewRef by remember { mutableStateOf<GpuBoardView?>(null) }

    // Android native TTS
    val voicePrefs = remember { context.getSharedPreferences("reader", android.content.Context.MODE_PRIVATE) }
    var voiceSettings by remember { mutableStateOf(false) }
    var voiceReady by remember { mutableStateOf(false) }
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
                selectedStrokeIds = emptySet()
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
                val engine=ttsEngine
                if (engine != null) {
                    if (engine.setLanguage(Locale("es","CL")) < 0) engine.language = Locale("es","ES")
                    engine.voices?.find { it.name == voicePrefs.getString("voice", null) }?.let { engine.voice = it }
                    engine.setSpeechRate(voicePrefs.getFloat("speed", 1f))
                    voiceReady = true
                }
            }
        }
        engine.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener(){
            private fun current(id: String) = speakingId.isNotEmpty() && id.substringBefore(':') == speakingId
            private fun bookmark(id: String, offset: Int) {
                scope.launch {
                    if (current(id)) {
                        val start = id.substringAfter(':').substringBefore(':').toInt()
                        resumeText = spoken.drop(start + offset)
                    }
                }
            }
            override fun onStart(id: String) = bookmark(id, 0)
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) = bookmark(id, start)
            override fun onDone(id: String) {
                scope.launch {
                    if (current(id) && id.endsWith(":last")) {
                        isSpeaking = false
                        speakingId = ""
                        resumeText = ""
                        advance = true
                    }
                }
            }
            override fun onError(id: String) {
                scope.launch {
                    if (current(id)) {
                        isSpeaking = false
                        speakingId = ""
                        ttsEngine?.stop()
                        showNotice("Revisa la voz del dispositivo")
                    }
                }
            }
        })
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

    fun snapshotForUndo(doc: BoardDocument) {
        val page = doc.currentPage
        val (undoStack, redoStack) = history(doc)
        undoStack.add(
            UndoSnapshot(
                page.index, page.strokes, page.shapes, page.texts, page.notes,
                page.stamps, page.emojis, page.comments, page.audios, page.attachments
            )
        )
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun updateDocumentPage(index: Int, recordUndo: Boolean, transform: (BoardPage) -> BoardPage) {
        val doc = docs.getOrNull(index) ?: return
        val page = transform(doc.currentPage)
        if (page == doc.currentPage) return
        if (recordUndo) snapshotForUndo(doc)
        val newPages = doc.pages.toMutableList()
        newPages[doc.currentPageIndex] = page
        docs[index] = doc.copy(pages = newPages, isModified = true)
    }

    fun updateActivePage(recordUndo: Boolean = true, transform: (BoardPage) -> BoardPage) {
        updateDocumentPage(activeDocIdx, recordUndo, transform)
    }

    fun startText(x:Float,y:Float, initial:String = "") {
        editing = TextItem(x=x,y=y,text=initial,color=penColor,fontSizeSp=textSizeSp,
            bold=textBold,italic=textItalic,fontFamily=textFontFamily)
        if (initial.isNotEmpty()) updateActivePage { it.copy(texts=it.texts+editing!!) }
    }

    fun editCurrent(next:TextItem) {
        editing=next
        updateActivePage { p -> p.copy(texts=p.texts.filterNot { it.id==next.id } + next) }
    }
    fun insertText(value:String) {
        val item=editing
        if(item==null) startText(activePage.width*.25f,activePage.height*.3f,value)
        else editCurrent(item.copy(text=item.text+value))
    }
    var tableItem by remember { mutableStateOf<TextItem?>(null) }
    var tableDialog by remember { mutableStateOf(false) }
    val dictate=rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { insertText(it) }
    }
    fun performUndo() {
        editing = null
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

    fun saveCurrentDocument(silent: Boolean = false, indexToSave: Int = activeDocIdx) {
        val doc = docs.getOrNull(indexToSave) ?: return
        scope.launch {
            val targetDoc = if (doc.ubzPath == null) {
                val file = repository.newProjectFile(doc.name)
                doc.copy(ubzPath = file.absolutePath)
            } else doc
            repository.saveDocument(targetDoc).onSuccess {
                val index = docs.indexOfFirst { it.id == doc.id }
                if (index >= 0) {
                    val latest = docs[index]
                    docs[index] = latest.copy(ubzPath=targetDoc.ubzPath, isModified=latest.pages != doc.pages)
                }
                if (!silent) showNotice("Guardado")
            }.onFailure {
                if (!silent) showNotice("Error al guardar: ${it.message}")
            }
        }
    }

    fun captureToSystemScreenshots() {
        val bmp = boardViewRef?.renderPageBitmap() ?: return
        val ok = saveBitmapToScreenshots(context, bmp, "${activeDoc.name}_p${activeDoc.currentPageIndex + 1}")
        if (ok) scope.launch { flash.snapTo(.85f); flash.animateTo(0f, androidx.compose.animation.core.tween(260)) }
        showNotice(if (ok) "Captura guardada en Imágenes / Screenshots" else "No se pudo guardar la captura")
    }

    fun pauseReading() {
        speakingId=""
        ttsEngine?.stop()
        isSpeaking=false
        advance=false
    }
    fun stopReadingAloud() {
        pauseReading()
        resumeText=""
    }
    LaunchedEffect(activeDoc.id,activeDoc.currentPageIndex,readSource) { stopReadingAloud() }
    fun readPageAloud() {
        val combined = resumeText.ifBlank {
            if(activeTool==ToolKind.VOICE && readSource!=ReadSource.FROM_START && appMode!=AppMode.READING) voiceText
            else (lines.map { it.text } + activePage.texts.map { it.text } + activePage.notes.map { it.text } + activePage.comments.map { it.text }).joinToString(" ")
        }.trim()
        if(combined.isBlank()) {
            showNotice(if(readSource!=ReadSource.FROM_START) "Toca o arrastra sobre el texto" else "No hay texto legible en esta página")
            return
        }
        if (!voiceReady) { showNotice("La síntesis de voz no está disponible aún"); return }
        val engine=ttsEngine ?: return
        speakingId=java.util.UUID.randomUUID().toString()
        spoken=combined
        resumeText=combined
        isSpeaking=true
        // Engines without word callbacks can still resume from the current short phrase.
        var offset = 0
        while (offset < combined.length) {
            val limit = minOf(offset + 110, combined.length)
            val space = combined.lastIndexOf(' ', limit - 1)
            val end = if (limit == combined.length || space <= offset) limit else space + 1
            val id = "$speakingId:$offset" + if (end == combined.length) ":last" else ""
            val queue = if (offset == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val chunk = combined.substring(offset, end)
            offset = end
            if (engine.speak(chunk, queue, null, id) == TextToSpeech.ERROR) {
                stopReadingAloud()
                showNotice("No se pudo iniciar la voz")
                return
            }
        }
    }

    var nextVoicePage by remember(activeDoc.id) { mutableIntStateOf(-1) }
    fun playReading() {
        if (!loaded) nextVoicePage = activeDoc.currentPageIndex else readPageAloud()
    }
    if (voiceSettings && voiceReady) ttsEngine?.let { engine ->
        VoiceSettings(engine, voicePrefs.getFloat("speed",1f), { voiceSettings=false }) { voice, speed ->
            val playing = isSpeaking
            if (playing) pauseReading()
            if (voice != null && engine.setVoice(voice) == TextToSpeech.ERROR) showNotice("Voz no disponible")
            engine.setSpeechRate(speed)
            voicePrefs.edit().putFloat("speed", speed).putString("voice", engine.voice?.name).apply()
            voiceSettings = false
            if (playing) playReading()
        }
    }
    LaunchedEffect(advance) {
        if(advance) {
            advance=false
            if(activeTool==ToolKind.VOICE && readSource==ReadSource.FROM_START && activeDoc.currentPageIndex<activeDoc.pages.lastIndex) {
                nextVoicePage=activeDoc.currentPageIndex+1
                updateActiveDoc { it.copy(currentPageIndex=nextVoicePage) }
            }
        }
    }
    LaunchedEffect(activeDoc.currentPageIndex,loaded,nextVoicePage) {
        if(loaded && nextVoicePage==activeDoc.currentPageIndex) {
            nextVoicePage=-1
            readPageAloud()
        }
    }
    fun selectTool(tool: ToolKind) {
        if(tool!=ToolKind.VOICE) { nextVoicePage=-1;stopReadingAloud() }

        audioMark=null
        audioEngine.stopPlayback()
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
            if (layout.phone && activeTool == tool && spotlightActive) {
                showFloatingOptions = !showFloatingOptions
            } else if (activeTool == ToolKind.SPOTLIGHT && spotlightActive) {
                spotlightActive = false
                showFloatingOptions = false
            } else {
                activeTool = ToolKind.SPOTLIGHT
                showFloatingOptions = false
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
            if (tool==ToolKind.UNDERLINE && penWidth>10f) penWidth=3f
            if (tool == ToolKind.HIGHLIGHT) penWidth = penWidth.coerceIn(8f, 60f)
            if (tool == ToolKind.PEN && penWidth > 20f) penWidth = 4f
        }
    }

    // Build shared ToolOptionsValues & ToolOptionsCallbacks for BOTH fixed top bar and floating popup
    fun modifyStamp(item: StampItem) {
        if (!canvasLocked && activePage.stamps.any { it.id == item.id && it != item }) {
            updateActivePage { p -> p.copy(stamps=p.stamps.map { if (it.id == item.id) item else it }) }
        }
    }
    val optValues = ToolOptionsValues(
        selectedStamp = activePage.stamps.firstOrNull { it.id in selectedStrokeIds && !canvasLocked },
        penStyle = penStyle, penColor = penColor, penWidth = penWidth, penAlpha = penAlpha,
        handwriting = handwriting, recognizeShapes = recognizeShapes, eraserMode = eraserMode, markerChiselTip = markerChiselTip,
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
        onPenColor = { value -> penColor=value; if(activeTool==ToolKind.TEXT) editing?.let { editCurrent(it.copy(color=value)) } },
        onPenWidth = { penWidth = it },
        onPenAlpha = { penAlpha = it },
        onRecognizeShapes = { recognizeShapes = it; if (it) handwriting = false },
        onHandwriting = { enabled ->
            handwriting = enabled
            if (enabled) {
                recognizeShapes = false
                if (!inkReady) {
                    showNotice("Preparando reconocimiento en español…")
                    inkReader.prepare {
                        inkReady = it
                        if (!it) handwriting = false
                        showNotice(if (it) "Reconocimiento listo" else "No se pudo descargar el modelo. Se conservan los trazos.")
                    }
                }
            } else inkBatch = emptyList()
        },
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
            if (!canvasLocked && selectedStrokeIds.isNotEmpty()) {
                val ids = selectedStrokeIds
                updateActivePage { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids },
                    stamps = p.stamps.filterNot { it.id in ids }, texts=p.texts.filterNot { it.id in ids }) }
                selectedStrokeIds = emptySet()
            }
        },
        onNoteColor = { color ->
            noteColor=color
            existingNote?.let { old -> if(activePage.notes.any { it.id==old.id }) updateActivePage { p ->
                p.copy(notes=p.notes.map { if(it.id==old.id) it.copy(backgroundColor=color) else it })
            } }
        },
        onStampRemoveMode = { stampRemoveMode = it },
        onSelectStamp = { selectedStrokeIds = emptySet(); customStampPath = null; selectedStampIdx = it },
        onPickCustomStampPng = { customStampPicker.launch(arrayOf("image/*")) },
        onStampSize = { stampSize = it },
        onModifyStamp = ::modifyStamp,
        onSelectEmoji = { selectedEmoji = it },
        onEmojiSize = { emojiSizePx = it },
        onOpenGifs = { showFloatingOptions = false; aiRequest=""; aiFile=null; activeWebPanel = WebPanelKind.GIF },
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
        onTextFontFamily = { value -> textFontFamily=value; if(activeTool==ToolKind.TEXT) editing?.let { editCurrent(it.copy(fontFamily=value)) } },
        onTextSize = { value -> textSizeSp=value; if(activeTool==ToolKind.TEXT) editing?.let { editCurrent(it.copy(fontSizeSp=value)) } },
        onTextBold = { value -> textBold=value; if(activeTool==ToolKind.TEXT) editing?.let { editCurrent(it.copy(bold=value)) } },
        onTextItalic = { value -> textItalic=value; if(activeTool==ToolKind.TEXT) editing?.let { editCurrent(it.copy(italic=value)) } },
        onInsertTextSnippet = { snippet ->
            if(snippet.contains("|")) { tableItem=null;tableDialog=true }
            else {
                val current=editing
                if(current==null) insertText(snippet)
                else {
                    val rows=current.text.lines()
                    val numbered=snippet.startsWith("1.")
                    val clean=Regex("""^(☐ |☑ |• |[0-9]+\. )""")
                    val remove=rows.first().startsWith(snippet)
                    editCurrent(current.copy(text=rows.mapIndexed { i,line ->
                        (if(remove) "" else if(numbered) "${i+1}. " else snippet)+line.replaceFirst(clean,"")
                    }.joinToString("\n")))
                }
            }
        },
        onStartDictation = {
            val intent=android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"es-CL")
            runCatching { dictate.launch(intent) }.onFailure { showNotice("Instala un servicio de reconocimiento de voz") }
        },
        onReadSource = { readSource = it },
        onVoiceSettings = { voiceSettings=true },
        onVoicePlay = { if (!isSpeaking) playReading() },
        onVoicePause = { nextVoicePage=-1; pauseReading(); showNotice("Lectura pausada") },
        onVoiceStop = { nextVoicePage=-1;stopReadingAloud(); showNotice("Lectura detenida") },
        onVoiceNextPage = {
            nextVoicePage=activeDoc.currentPageIndex+1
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
            aiAction=act
            showFloatingOptions=false
        },
        onMeasureMode = { measureMode = it },
        onMeasureUnit = { measureUnit = it;measurePpu=0f;measureMode=MeasureMode.CALIBRATE }
    )

    LaunchedEffect(inkBatch, inkReady, handwriting) {
        if (!handwriting || !inkReady || inkBatch.isEmpty()) return@LaunchedEffect
        delay(1000)
        val batch = inkBatch
        val text = kotlinx.coroutines.suspendCancellableCoroutine<String?> { continuation ->
            inkReader.read(batch) { if (continuation.isActive) continuation.resumeWith(Result.success(it)) }
        }
        inkBatch = emptyList()
        val current = docs.getOrNull(activeDocIdx) ?: return@LaunchedEffect
        if (current.id != activeDoc.id || current.currentPageIndex != activeDoc.currentPageIndex ||
            !current.currentPage.strokes.containsAll(batch)) return@LaunchedEffect
        if (text.isNullOrBlank()) showNotice("No se pudo reconocer. Se conservan los trazos.")
        else {
            val points = batch.flatMap { it.points }
            val typed = TextItem(x = points.minOf { it.x }, y = points.maxOf { it.y },
                text = text, color = batch.first().color, fontSizeSp = textSizeSp)
            updateActivePage { it.copy(strokes = it.strokes - batch.toSet(), texts = it.texts + typed) }
        }
    }

    val split = appMode == AppMode.DUAL_BOARD && docs.size > 1
    val paneIds = when {
        !split -> listOf(activeDoc.id)
        activeDoc.id in pairIds -> pairIds
        else -> listOf(activeDoc.id, docs[(activeDocIdx+1) % docs.size].id)
    }
    LaunchedEffect(paneIds) { if (split) pairIds = paneIds }

    // Autosave loop
    LaunchedEffect(autoSaveMinutes, paneIds) {
        while (true) {
            delay(autoSaveMinutes * 60_000L)
            docs.forEachIndexed { index, doc ->
                if (doc.id in paneIds && doc.isModified && doc.ubzPath != null) {
                    saveCurrentDocument(silent = true, indexToSave = index)
                }
            }
        }
    }

    BackHandler {
        when {
            editing != null -> editing = null
            blackoutActive -> blackoutActive = false
            showMainMenu -> showMainMenu = false
            showTemplateStyle -> showTemplateStyle = false
            showFloatingOptions -> showFloatingOptions = false
            readingHighlightPopup -> readingHighlightPopup = false
            activeWebPanel != null -> { activeWebPanel = null; aiFile = null; aiRequest = "" }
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

    val deletion=androidx.compose.runtime.rememberUpdatedState {
        val canDelete = activeTool == ToolKind.SELECTOR || (activeTool == ToolKind.STAMP && optValues.selectedStamp != null)
        if (canDelete && selectedStrokeIds.isNotEmpty() && !showMainMenu && !canvasLocked && activeWebPanel == null) {
            optCallbacks.onDeleteSelected()
            true
        } else false
    }
    DisposableEffect(context) {
        val activity=context as? org.masterboard.nativeapp.MainActivity
        activity?.deleteSelection={ deletion.value() }
        onDispose {activity?.deleteSelection=null}
    }
    val accentBlue = Color(0xFF2F5FA8)

    val pageActions = PageActions(
        undoEnabled = undoStack.isNotEmpty(),
        redoEnabled = redoStack.isNotEmpty(),
        onUndo = { performUndo() },
        onRedo = { performRedo() },
        onAddPage = {
            updateActiveDoc { doc ->
                doc.copy(pages = doc.pages + BoardPage(index = doc.pages.size), currentPageIndex = doc.pages.size, isModified = true)
            }
        },
        onDeletePage = {
            updateActiveDoc { doc ->
                histories.keys.removeAll { it.first == doc.id && it.second >= doc.currentPageIndex }
                val list = doc.pages.toMutableList()
                list.removeAt(doc.currentPageIndex)
                val re = list.mapIndexed { i, p -> p.copy(index = i) }
                doc.copy(pages = re, currentPageIndex = doc.currentPageIndex.coerceAtMost(re.lastIndex), isModified = true)
            }
        },
        onPrevPage = { updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex - 1).coerceAtLeast(0)) } },
        onNextPage = { updateActiveDoc { it.copy(currentPageIndex = (it.currentPageIndex + 1).coerceAtMost(it.pages.lastIndex)) } },
        onRotateLeft = {
            updateActivePage(recordUndo = false) { it.copy(rotationDeg = (it.rotationDeg - 90 + 360) % 360) }
            showNotice("Página rotada -90°")
        },
        onRotateRight = {
            updateActivePage(recordUndo = false) { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
            showNotice("Página rotada +90°")
        },
        onToggleTemplateStyle = { showTemplateStyle = !showTemplateStyle },
        onClearAll = {
            nextVoicePage = -1
            audioEngine.stopPlayback()
            audioMark = null
            editing = null
            selectedStrokeIds = emptySet()
            stopReadingAloud()
            updateActivePage {
                it.copy(
                    strokes = emptyList(), shapes = emptyList(), texts = emptyList(),
                    notes = emptyList(), stamps = emptyList(), emojis = emptyList(),
                    comments = emptyList(), audios = emptyList(), attachments = emptyList()
                )
            }
        },
        onClearAnnotations = { updateActivePage { it.copy(strokes = emptyList(), shapes = emptyList()) } },
        onClearBackground = {
            updateActivePage(recordUndo = false) {
                it.copy(background = PageBackground.PLAIN, template = TemplateKind.NONE, backgroundColor = AColor.WHITE)
            }
        }
    )
    val visibleTools = remember(toolOrder, hiddenTools) { toolOrder.filterNot { it in hiddenTools } }
    val showTools = appMode != AppMode.READING && !toolbarHidden
    val phoneTools: @Composable () -> Unit = {
        PhoneTools(layout == WorkspaceLayout.PHONE_WIDE, visibleTools, activeTool, noteColor,
            Color(barStyle.innerColor), { paletteIcon(it, spotlightMode, attachmentKind) }, ::selectTool) {
            showFloatingOptions = false
            showCustomizeVisibility = false
            menuCategory = "Herramientas"
            showMainMenu = true
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalCanvas provides boardViewRef) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.panel).displayCutoutPadding().imePadding()) {
        val searching = activeWebPanel == null && showPdfSearch && pdf != null
        val panelWidth = when {
            activeWebPanel != null -> minOf(460.dp, maxWidth * .60f)
            searching -> minOf(330.dp, maxWidth * .46f)
            else -> 0.dp
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1-3. FIXED TOP MENU BAR + TABS BAR + 72dp TOOL OPTIONS BAR ──
            if (appMode != AppMode.READING) {
                Box(modifier = Modifier.fillMaxWidth().zIndex(10f)) {
                    WorkspaceTopBars(
                        layout = layout,
                        pages = pageActions,
                        onFit = { boardViewRef?.fitPageToView() },
                        colors = colors,
                        darkCanvas = darkCanvas,
                        appMode = appMode,
                        docs = docs,
                        activeDocIdx = activeDocIdx,
                        statusNotice = statusNotice,
                        penOnly = penOnly,
                        canvasLocked = canvasLocked,
                        toolbarHidden = toolbarHidden,
                        showPdfOutline = showPdfOutline,
                        noIndex = bookmarks?.isEmpty()==true,
                        showPdfSearch = showPdfSearch,
                        onToggleMainMenu = { showFloatingOptions = false; showCustomizeVisibility = false; showMainMenu = !showMainMenu },
                        onSelectMode = { mode ->
                            showFloatingOptions = false
                            if (mode == AppMode.READING) {
                                readingTone = ReadingTone.SEPIA
                                activeTool = ToolKind.HAND
                            }
                            if (mode == AppMode.DUAL_BOARD && appMode != mode) {
                                if (docs.size == 1) docs.add(BoardDocument(name = "Pizarra 2"))
                                pairIds = listOf(activeDoc.id, docs[(activeDocIdx + 1) % docs.size].id)
                            }
                            appMode = mode
                        },
                        onSave = { saveCurrentDocument(false) },
                        onToggleDark = { toggleCanvas() },
                        onTogglePenOnly = {
                            penOnly = !penOnly
                            prefsStore.penOnly = penOnly
                            showNotice(if (penOnly) "Solo lápiz activado" else "Solo lápiz desactivado")
                        },
                        onToggleLock = { canvasLocked = !canvasLocked },
                        onToggleOutline = {
                            if (bookmarks?.isEmpty() == true) showNotice("No disponible en este PDF")
                            else if (activeDoc.isPdf) showPdfOutline = !showPdfOutline
                        },
                        onToggleSearch = { if (activeDoc.isPdf) showPdfSearch = !showPdfSearch },
                        onToggleToolbarHidden = { showFloatingOptions = false; toolbarHidden = !toolbarHidden },
                        onSelectDoc = { showFloatingOptions = false; activeDocIdx = it },
                        onCloseDoc = { idx ->
                            val removed = docs.removeAt(idx)
                            histories.keys.removeAll { it.first == removed.id }
                            if (removed.id in pairIds) {
                                pairIds = emptyList()
                                if (appMode == AppMode.DUAL_BOARD) appMode = AppMode.BOARD
                            }
                            if (idx < activeDocIdx || activeDocIdx > docs.lastIndex) activeDocIdx--
                        },
                        onNewBoard = { newBoardName = ""; showNewBoardDialog = true },

                    )
                }
            }

            val options: @Composable () -> Unit = {
                if (appMode != AppMode.READING && !toolbarHidden) {
                    val mark=audioMark
                    if(mark!=null && activePage.audios.any { it.id==mark.id }) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.SpaceEvenly) {
                            TextButton(onClick={ audioEngine.resumeOrPlay(mark.filePath) }) { Text("▶ Reproducir",color=colors.text) }
                            TextButton(onClick={ audioEngine.pausePlayback() }) { Text("Ⅱ Pausar",color=colors.text) }
                            TextButton(onClick={ audioEngine.stopPlayback() }) { Text("■ Detener",color=colors.text) }
                            TextButton(onClick={ askDelete=true }) { Text("Borrar",color=colors.text) }
                            TextButton(onClick={ audioEngine.stopPlayback();audioMark=null }) { Text("✕",color=colors.text) }
                        }
                        if(askDelete) AlertDialog(onDismissRequest={askDelete=false},title={Text("¿Está seguro de borrar este audio?")},
                            confirmButton={TextButton(onClick={
                                audioEngine.stopPlayback()
                                updateActivePage { p -> p.copy(audios=p.audios.filterNot { it.id==mark.id }) }
                                audioMark=null
                                askDelete=false
                            }) {Text("Sí")}},dismissButton={TextButton(onClick={askDelete=false}){Text("No")}})
                    } else if (!layout.phone) {
                        pageActions.FixedOptions(colors, activeDoc, tallTablet, activeTool, optValues, optCallbacks,
                            showEraseMenu, onEraseMenuChange = { showEraseMenu = it })
                    }
                }
            }
            if (!bottomOptions) options()
            // ── 4. MAIN GPU CANVAS AREA + OPTIONAL AI/GIF WEB PANEL ─────────
            BoardAndWeb(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                below = layout == WorkspaceLayout.PHONE_TALL,
                panelWidth = panelWidth,
                panel = { panelModifier ->
                    if (searching) androidx.compose.runtime.key(activeDoc.id) {
                        PdfSearchPanel(panelModifier, activeDoc, pdf, { showPdfSearch = false }) { result ->
                            hit = result
                            if (result != null) {
                                updateActiveDoc { it.copy(currentPageIndex = result.index) }
                                revealRequest++
                            }
                        }
                    }
                    activeWebPanel?.let { kind ->
                        NativeWebSidePanel(
                            kind = kind, instruction = aiRequest, attachment = aiFile, modifier = panelModifier,
                            paste = { value -> updateActivePage { p ->
                                p.copy(texts = p.texts + TextItem(x = p.width * .12f, y = p.height * .25f,
                                    text = value, color = penColor, fontSizeSp = textSizeSp))
                            } },
                            onClose = { activeWebPanel = null; aiFile = null; aiRequest = "" }
                        )
                    }
                }
            ) {
                if (showTools && layout == WorkspaceLayout.PHONE_WIDE) phoneTools()
                if (tallTablet && showTools && portraitEdge == BarEdge.LEFT) Spacer(Modifier.width(66.dp))
                if(thumbnails && activeWebPanel == null && !searching) PageBrowser(activeDoc,pdfRenderer) { index ->
                    updateActiveDoc { it.copy(currentPageIndex=index,panX=0f,panY=0f) }
                }
                paneIds.forEachIndexed { paneNumber, paneId ->
                    if (paneNumber > 0) Spacer(Modifier.width(2.dp).fillMaxHeight().background(Color(0xFF3A4250)))
                    androidx.compose.runtime.key(paneId) {
                        val focused = activeDoc.id == paneId
                        val activeDoc = docs.first { it.id == paneId }
                        val activePage = activeDoc.currentPage
                        var paneView by remember { mutableStateOf<GpuBoardView?>(null) }
                        val marks = hit?.takeIf { focused && searching && it.index == activeDoc.currentPageIndex }?.bounds.orEmpty()
                        LaunchedEffect(revealRequest, paneView, marks) {
                            marks.firstOrNull()?.let { paneView?.revealSearchResult(it) }
                        }
                        val paneLines = if (focused) lines else {
                            val inactive by androidx.compose.runtime.produceState(emptyList<org.masterboard.nativeapp.data.PdfLine>(), activePage.pdfPageIndex) {
                                value = emptyList()
                                val uri = activeDoc.pdfUri
                                val index = activePage.pdfPageIndex
                                if (uri != null && index != null) value = runCatching {
                                    org.masterboard.nativeapp.data.PdfContent(context, uri).lines(index, activePage.width, activePage.height)
                                }.getOrDefault(emptyList())
                            }
                            inactive
                        }
                        val frames = remember(activeDoc.pages, pageFlow) { layoutPages(activeDoc.pages, pageFlow) }
                        LaunchedEffect(pageFlow, activeDoc.id, layout, appMode, activeWebPanel, thumbnails, paneView, searching) {
                            paneView?.post { paneView?.fitPageToView() }
                        }
                        var visible by remember { mutableStateOf(emptyList<Int>()) }
                        var neighbors by remember(activeDoc.id) { mutableStateOf(emptyMap<Int,Bitmap>()) }
                        val pdfIndices = activeDoc.pages.map { it.pdfPageIndex }
                        LaunchedEffect(activeDoc.id, visible, pdfIndices) {
                            val uri = activeDoc.pdfUri ?: return@LaunchedEffect
                            neighbors = neighbors.filterKeys { it in visible }
                            for (idx in visible) {
                                val pdf = pdfIndices.getOrNull(idx) ?: continue
                                val bmp = pdfRenderer.renderPage(uri,pdf,.6f) ?: continue
                                neighbors = neighbors + (idx to bmp)
                            }
                        }

                        var primaryPdfBitmap by remember(activePage.pdfPageIndex) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(activeDoc.id, activeDoc.pdfUri, activeDoc.currentPageIndex, activeDoc.zoom) {
                            val uri = activeDoc.pdfUri
                            val pIdx = activePage.pdfPageIndex
                            primaryPdfBitmap = if (uri != null && pIdx != null) {
                                pdfRenderer.renderPage(uri, pIdx, activeDoc.zoom)
                            } else null
                        }

                        androidx.compose.runtime.SideEffect {
                            if (focused) {
                                boardViewRef = paneView
                                pageRendered = activePage.pdfPageIndex == null || primaryPdfBitmap != null
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().then(if (split && focused) Modifier.border(2.dp, Color(0xFF60A5FA)) else Modifier)) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().clipToBounds(),
                                factory = { ctx -> GpuBoardView(ctx).also { paneView = it } },
                                update = { view ->
                                    fun focus() {
                                        val index = docs.indexOfFirst { it.id == paneId }
                                        if (index >= 0 && index != activeDocIdx) {
                                            activeDocIdx = index
                                            boardViewRef = view
                                        }
                                    }
                                    // Complete strokes on the board where the gesture began, even if focus changes.
                                    fun editPane(transform: (BoardPage) -> BoardPage) {
                                        updateDocumentPage(docs.indexOfFirst { it.id == paneId }, true, transform)
                                    }
                                    view.onPaneTouch = ::focus
                                    view.searchMarks = marks
                                    view.pages = activeDoc.pages
                                    view.frames = frames
                                    view.paired = pageFlow == PageFlow.HORIZONTAL_PAIRS || pageFlow == PageFlow.VERTICAL_PAIRS
                                    view.focusPage = activeDoc.currentPageIndex
                                    view.pdfNeighbors = neighbors
                                    view.onVisiblePages = { visible = it }
                                    view.onFocusPage = { index,x,y ->
                                        updateActiveDoc { it.copy(currentPageIndex=index,panX=x,panY=y) }
                                    }
                                    view.page = editing?.takeIf { focused }?.let { item -> activePage.copy(texts=activePage.texts.filterNot { it.id == item.id }) } ?: activePage
                                    view.pdfBitmap = primaryPdfBitmap
                                    view.pdfLines=paneLines
                                    view.measureLabel=measureResultText
                                    view.voicePick=if(readSource==ReadSource.FROM_START) null else { rect ->
                                        val source=paneLines + activePage.texts.map { org.masterboard.nativeapp.data.PdfLine(it.text,textBounds(it)) }
                                        val nearest=source.minByOrNull { kotlin.math.abs(it.bounds.centerY()-rect.top) }
                                        voiceText=if(readSource==ReadSource.FROM_CLICK) source.dropWhile { it!=nearest }.joinToString(" "){it.text}
                                            else source.filter { android.graphics.RectF.intersects(rect,it.bounds) || it.bounds.contains(rect.left,rect.top) }.joinToString(" "){it.text}
                                        resumeText=""
                                        readPageAloud()
                                    }
                                    view.activeTool = activeTool
                                    view.penStyle = penStyle
                                    view.penColor = penColor
                                    view.penWidth = penWidth
                                    view.penAlpha = penAlpha
                                    view.highlightFitText = highlightFitText
                                    view.recognizeShapes = recognizeShapes
                                    view.eraserMode = eraserMode
                                    view.markerChiselTip = markerChiselTip
                                    view.laserColor = laserColor
                                    view.laserMode = laserMode
                                    view.laserEffect = laserEffect
                                    view.laserWidth = laserWidth
                                    view.laserAlpha = laserAlpha
                                    view.laserWaitSec = laserWaitSec
                                    view.laserFadeSec = laserFadeSec
                                    view.selectorMode = selectorMode
                                    view.stampRemoveMode = stampRemoveMode
                                    view.shapeKind = shapeKind
                                    view.shapeFillColor = shapeFillColor
                                    view.shapeDashStyle = shapeDashStyle
                                    view.shapeBorderStyle = shapeBorderStyle
                                    view.arrowStartEnding = arrowStartEnding
                                    view.arrowEndEnding = arrowEndEnding
                                    view.arrowTapered = arrowTapered
                                    view.usePenPressure = pressure
                                    view.penOnly = penOnly
                                    view.darkCanvasMode = darkCanvas && appMode != AppMode.READING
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
                                    view.selectedStrokeIds = if (focused) selectedStrokeIds else emptySet()

                                    view.onStrokeCommitted = { stroke ->
                                        editPane { p -> p.copy(strokes = p.strokes + stroke) }
                                        if (handwriting && activeTool == ToolKind.PEN) inkBatch = inkBatch + stroke
                                    }
                                    view.onShapeCommitted = { shape -> editPane { p -> p.copy(shapes = p.shapes + shape) } }
                                    view.onEraseStrokeIds = { ids -> editPane { p -> p.copy(strokes = p.strokes.filterNot { it.id in ids }) } }
                                    view.onReplaceStrokes = { next -> editPane { p -> p.copy(strokes = next) } }
                                    view.commitStamp = { stamp ->
                                        if (!canvasLocked) editPane { p -> p.copy(stamps = p.stamps.map { if (it.id == stamp.id) stamp else it }) }
                                    }
                                    view.onRemoveStampId = { id -> editPane { p -> p.copy(stamps = p.stamps.filterNot { it.id == id }) } }
                                    view.onDropContent = { point, text, image ->
                                        focus()
                                        editing = null
                                        val docId = activeDoc.id
                                        val index = view.focusPage
                                        val target = docs[activeDocIdx].pages.getOrNull(index)
                                        if (image != null) {
                                            scope.launch {
                                                val file = runCatching { image.download(context) }.getOrNull()
                                                val doc = docs.find { it.id == paneId }
                                                if (file == null) showNotice(if(image.gif) "KLIPY no entregó una animación disponible para este GIF." else "El sitio no permitió copiar la imagen")
                                                else if (doc?.id == docId && doc.currentPageIndex == index && doc.currentPage === target) {
                                                    editPane { it.copy(stamps=it.stamps + StampItem(
                                                        x=point.x,y=point.y,label="Imagen",size=1.8f,imagePath=file.absolutePath)) }
                                                } else {
                                                    file.delete()
                                                    showNotice("La página cambió. Vuelve a soltar la imagen.")
                                                }
                                            }
                                        } else if (!text.isNullOrBlank()) {
                                            editPane { it.copy(texts=it.texts + TextItem(x=point.x,y=point.y,
                                                text=text,color=penColor,fontSizeSp=textSizeSp)) }
                                        }
                                    }
                                    view.commitText={ next -> editPane { p -> p.copy(texts=p.texts.map { if(it.id==next.id) next else it }) } }
                                    view.onTapForText = { x, y ->
                                        val hit=activePage.texts.lastOrNull { textBounds(it).contains(x,y) }
                                        if(hit==null) startText(x,y)
                                        else if(tableRows(hit.text).isNotEmpty()) {
                                            tableItem=hit
                                            tableDialog=true
                                        } else if(x-hit.x<hit.fontSizeSp*1.6f && hit.text.contains(Regex("[☐☑]"))) {
                                            val row=((y-hit.y+hit.fontSizeSp*1.4f)/(hit.fontSizeSp*1.75f)).toInt()
                                            val value=hit.text.lines().mapIndexed { i,line -> when {
                                                i!=row -> line
                                                line.startsWith("☐") -> "☑"+line.drop(1)
                                                line.startsWith("☑") -> "☐"+line.drop(1)
                                                else -> line
                                            } }.joinToString("\n")
                                            editing=null
                                            editPane { p -> p.copy(texts=p.texts.map { if(it.id==hit.id) hit.copy(text=value) else it }) }
                                        } else {
                                            editing=hit
                                            textFontFamily=hit.fontFamily
                                            textBold=hit.bold
                                            textItalic=hit.italic
                                            textSizeSp=hit.fontSizeSp
                                            penColor=hit.color
                                        }
                                    }
                                    view.onNote = { n -> existingNote = n; noteColor=n.backgroundColor; dialogTextInput = n.text; pendingNotePoint = n.x to n.y }
                                    view.onComment = { n -> existingComment = n; dialogTextInput = n.text; pendingCommentPoint = n.x to n.y }
                                    view.onTapForNote = { x, y -> existingNote = null; dialogTextInput = ""; pendingNotePoint = x to y }
                                    view.onTapForStamp = { x, y ->
                                        val (lbl, col) = STAMPS_LIST.getOrElse(selectedStampIdx) { STAMPS_LIST.first() }
                                        editPane { p ->
                                            p.copy(stamps = p.stamps + StampItem(x = x, y = y, label = lbl, color = col, size = stampSize, imagePath = customStampPath))
                                        }
                                    }
                                    view.onTapForEmoji = { x, y ->
                                        editPane { p ->
                                            p.copy(emojis = p.emojis + EmojiItem(x = x, y = y, emoji = selectedEmoji, sizePx = emojiSizePx))
                                        }
                                    }
                                    view.onTapForComment = { x, y -> existingComment = null; dialogTextInput = ""; pendingCommentPoint = x to y }
                                    view.onTapForAudio = { x, y -> pendingAudioPoint = x to y; showAudioDialog = true }
                                    view.onTapForAttachment = { x, y ->
                                        pendingAttachmentPoint = x to y
                                        if (attachmentKind == AttachmentKind.FILE) {
                                            fileAttachPicker.launch(arrayOf("*/*"))
                                        } else {
                                            dialogTextInput = ""; dialogUrlInput = ""
                                        }
                                    }
                                    view.onAudio = { mark -> audioEngine.stopPlayback();activeTool=ToolKind.SOUND;audioMark=mark;toolbarHidden=false }
                                    view.onSelectionChanged = { ids -> selectedStrokeIds = ids }
                                    view.onTransformChanged = { z, px, py ->
                                        val index = docs.indexOfFirst { it.id == paneId }
                                        if (index >= 0) docs[index] = docs[index].copy(zoom = z, panX = px, panY = py)
                                    }
                                    view.onMeasureCalibrated = { ppu -> measurePpu = ppu; measureMode=MeasureMode.DISTANCE; showNotice("Referencia calibrada (1 $measureUnit)") }
                                    view.onMeasureResultChanged = { text -> measureResultText = text }
                                }
                            )

                            if (focused && activeWebPanel == null) Text(if(thumbnails) "◀" else "▤ ▶",color=Color.White,modifier=Modifier.align(Alignment.TopStart)
                                .background(Color(0xcc334155)).clickable { thumbnails=!thumbnails }.padding(8.dp))
                            if (focused) editing?.let { item ->
                                boardViewRef?.let { view ->
                                    androidx.compose.runtime.key(item.id) {
                                        InlineWriting(view,item,view.zoom) { value ->
                                            if (docs.getOrNull(activeDocIdx)?.id != paneId) return@InlineWriting
                                            val next = item.copy(text=value)
                                            editing = next
                                            updateActivePage(recordUndo=item.text.isEmpty()) { p ->
                                                p.copy(texts = p.texts.filterNot { it.id == item.id } +
                                                    if (value.isEmpty()) emptyList() else listOf(next))
                                            }
                                        }
                                    }
                                }
                            }
                            if (focused && layout == WorkspaceLayout.PHONE_TALL && appMode != AppMode.READING &&
                                activeWebPanel == null && !showFloatingOptions && editing == null && !thumbnails) {
                                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)) {
                                    PageNavigator(activeDoc, pageActions, colors)
                                }
                            }

                        }

                    }
                }

                if (tallTablet && showTools && portraitEdge == BarEdge.RIGHT) Spacer(Modifier.width(66.dp))
            }
            if (bottomOptions) options()
            if (showTools && layout == WorkspaceLayout.PHONE_TALL) phoneTools()
        }

        // ── 5. CUSTOMIZABLE FLOATING STYLUS PALETTE (Hidden in Reading Mode) ─
        val barCornerDp = ((barStyle.roundnessPercent / 100f) * 24f).dp
        val barInnerColor = Color(barStyle.innerColor).copy(alpha = (barStyle.opacityPercent / 100f).coerceIn(0.2f, 1f))
        val barOuterColor = Color(barStyle.outerColor)

        if (appMode != AppMode.READING && !layout.phone) {
            // Portrait uses a side rail without overwriting the saved landscape anchor.
            val dock = if (tallTablet) barStyle.copy(
                edge = portraitEdge,
                anchorX = -1f, anchorY = -1f
            ) else barStyle
            val barAlignment = when (dock.edge) {
                BarEdge.RIGHT -> Alignment.CenterEnd
                BarEdge.LEFT -> Alignment.CenterStart
                BarEdge.TOP -> Alignment.TopCenter
                BarEdge.BOTTOM -> Alignment.BottomCenter
            }

            if (!tallTablet || showTools) DockableBar(dock, barAlignment, bottomOptions, toolbarHidden, barAutoHiddenCollapsed,
                endInset = panelWidth,
                onCollapse = { barAutoHiddenCollapsed = true },
                onDock = { edge,x,y ->
                    if (tallTablet) {
                        portraitEdge = if (x < .5f) BarEdge.LEFT else BarEdge.RIGHT
                    } else {
                        barStyle = barStyle.copy(edge = edge, anchorX = x, anchorY = y)
                        prefsStore.saveBarStyle(barStyle)
                    }
                }) {
                FloatingStylusPalette(
                    noteColor=noteColor,
                    barStyle = dock,
                    barCornerDp = barCornerDp,
                    barInnerColor = barInnerColor,
                    barOuterColor = barOuterColor,
                    collapsed = it,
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
                    .padding(end = panelWidth + (if (dock.edge == BarEdge.RIGHT) 72.dp else 14.dp), bottom = if (bottomOptions && !toolbarHidden) 84.dp else 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.panel.copy(alpha = 0.92f))
                    .border(1.dp, Color(0xFF475569), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable { boardViewRef?.zoomOut() },
                    contentAlignment = Alignment.Center
                ) { Text("−", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                Text(
                    "${(activeDoc.zoom * 100f).roundToInt()} %",
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { boardViewRef?.setZoomPercent(100f) }.padding(horizontal = 4.dp)
                )
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).clickable { boardViewRef?.zoomIn() },
                    contentAlignment = Alignment.Center
                ) { Text("+", color = colors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }

        if (layout != WorkspaceLayout.TABLET_WIDE && statusNotice != null) {
            Text(statusNotice.orEmpty(), color = colors.text, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 52.dp)
                    .background(colors.tile, RoundedCornerShape(8.dp)).padding(8.dp))
        }
        if (showFloatingOptions && hasToolOptions(activeTool) && appMode != AppMode.READING) {
            val fromBottom = layout == WorkspaceLayout.PHONE_TALL
            val margin = when {
                fromBottom -> Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp)
                layout.phone -> Modifier.align(Alignment.CenterEnd).padding(start = 56.dp, top = 48.dp)
                else -> Modifier.align(Alignment.TopEnd).padding(top = if (bottomOptions) 78.dp else 152.dp, end = 74.dp)
            }
            Column(
                modifier = margin.widthIn(max = if (layout.phone && !fromBottom) 320.dp else 364.dp)
                    .fillMaxWidth().heightIn(max = maxHeight * (if (fromBottom) .6f else .85f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.panel.copy(alpha = 0.96f))
                    .clickable(enabled = false) {}
                    .border(1.dp, Color(0xFF475569), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeTool.labelEs, modifier = Modifier.weight(1f), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = colors.text, modifier = Modifier.size(32.dp).clickable { showFloatingOptions = false })
                }
                androidx.compose.runtime.key(activeTool) {
                    MasterToolOptionsBody(tool = activeTool, v = optValues, cb = optCallbacks, isPopup = true, fg = colors.text)
                }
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
                    paused = !isSpeaking && resumeText.isNotEmpty(),
                    onVoiceSettings = { voiceSettings=true },
                    onToggleSpeak = { if (isSpeaking) pauseReading() else playReading() },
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
                colors = colors,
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
                        pageActions.onClearAll()
                    }
                ),
                personalizacionCards = listOf(
                    "Pizarra / PDF (Mostrar u ocultar)" to { showCustomizeVisibility = true },
                    "Mover elementos..." to { showMainMenu = false; showMoveItemsDialog = true },
                    "Estilo barra..." to { showMainMenu = false; showBarStyleDialog = true },
                    (if (darkCanvas) "✓ Modo oscuro" else "Modo oscuro") to { toggleCanvas() },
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
                weekStartsOnSunday = if (activePage.template == TemplateKind.NONE) weekStartsOnSunday else activePage.weekStartsOnSunday,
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
            PreferencesDialog(pressure, bottomOptions, barStyle,
                autoSaveMinutes = autoSaveMinutes, showRulers = showRulers, pageFlow = pageFlow, themeMode = themeMode, colors = colors,
                onSave = { mins, rulers, flow, theme, usePressure, bottom, style ->
                    pressure = usePressure
                    prefsStore.pressure = pressure
                    bottomOptions = bottom
                    prefsStore.bottomOptions = bottom
                    barStyle = style
                    barAutoHiddenCollapsed = false
                    prefsStore.saveBarStyle(style)
                    autoSaveMinutes = mins; showRulers = rulers; pageFlow = flow
                    onThemeChange(theme)
                    prefsStore.autoSaveMinutes = mins; prefsStore.showRulers = rulers; prefsStore.pageFlow = flow
                    showNotice("Preferencias guardadas")
                },
                onDismiss = { showPreferencesDialog = false }
            )
        }

        if (showShortcutsDialog) ShortcutsDialog(onDismiss = { showShortcutsDialog = false })
        if (showAboutDialog) AboutMasterBoardDialog(onDismiss = { showAboutDialog = false })

        if(aiAction.isNotEmpty()) AiRequest(aiAction, boardViewRef, lines, activePage, loaded && pageRendered,
            {aiAction=""}) { prompt,uri ->
                aiRequest=prompt
                aiFile=uri
                activeWebPanel=WebPanelKind.AI
                aiAction=""
            }
        if (showAudioDialog) {
            AudioRecorderDialog(
                engine = audioEngine,
                onInsertAudio = { path ->
                    val pt = pendingAudioPoint ?: (activePage.width * 0.5f to activePage.height * 0.5f)
                    updateActivePage { p -> p.copy(audios = p.audios + AudioMarkItem(x = pt.first, y = pt.second, filePath = path, label = File(path).nameWithoutExtension)) }
                    showNotice("Audio insertado (toca para ver opciones)")
                },
                onDismiss = { showAudioDialog = false }
            )
        }

        if (showCommentListDialog) {
            AlertDialog(
                onDismissRequest = { showCommentListDialog = false },
                containerColor = colors.panel, titleContentColor = colors.text,
                title = { Text("Lista de notas rápidas (${activePage.comments.size})") },
                text = {
                    if (activePage.comments.isEmpty()) Text("No hay notas rápidas en esta página.", color = colors.text)
                    else LazyColumn(modifier = Modifier.width(360.dp).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(activePage.comments) { cm ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.tile).padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cm.text, color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.Close, contentDescription = "Borrar", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp).clickable {
                                    updateActivePage { p -> p.copy(comments = p.comments.filterNot { it.id == cm.id }) }
                                })
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showCommentListDialog = false }) { Text("Cerrar", color = colors.text) } }
            )
        }

        if (showPdfOutline && pdf!=null) {
            fun closePdf() { showPdfOutline=false }
            PdfOutline(activeDoc,pdf,bookmarks,::closePdf) { index ->
                updateActiveDoc { it.copy(currentPageIndex=index,panX=0f,panY=0f) }
                closePdf()
            }
        }

        if(tableDialog) TableEditor(tableItem?.text.orEmpty(),{tableDialog=false}) { grid ->
            val next=tableItem?.copy(text=grid) ?: TextItem(x=activePage.width*.1f,y=activePage.height*.2f,
                color=penColor,fontFamily="Monospace",fontSizeSp=minOf(textSizeSp,activePage.width*.8f/grid.lineSequence().first().length),text=grid)
            updateActivePage { p -> p.copy(texts=p.texts.filterNot { it.id==next.id }+next) }
            editing=null
            tableDialog=false
        }
        if (showNewBoardDialog) {
            AlertDialog(
                onDismissRequest = { showNewBoardDialog = false },
                containerColor = colors.panel, titleContentColor = colors.text,
                title = { Text("Nueva pizarra", fontWeight = FontWeight.Bold) },
                text = { OutlinedTextField(value = newBoardName, onValueChange = { newBoardName = it }, label = { Text("Nombre del proyecto") }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        val file = repository.newProjectFile(newBoardName.ifBlank { "Pizarra" })
                        docs.add(BoardDocument(name = file.nameWithoutExtension, ubzPath = file.absolutePath))
                        activeDocIdx = docs.lastIndex
                        showNewBoardDialog = false
                        saveCurrentDocument(true)
                    }, colors = ButtonDefaults.buttonColors(containerColor = accentBlue, contentColor = Color.White)) { Text("Crear") }
                },
                dismissButton = { TextButton(onClick = { showNewBoardDialog = false }) { Text("Cancelar", color = colors.text) } }
            )
        }

        if (pendingNotePoint != null) {
            AlertDialog(
                onDismissRequest = { noteColor=existingNote?.backgroundColor ?: noteColor;pendingNotePoint = null },
                containerColor = colors.panel, titleContentColor = colors.text,
                title = { Text(if (existingNote == null) "Agregar nota adhesiva" else "Nota adhesiva") },
                text = { Column {
                    OutlinedTextField(value=dialogTextInput,onValueChange={dialogTextInput=it},label={Text("Nota")})
                    ThreeRowColorGrid(STANDARD_COLORS,noteColor,false,{noteColor=it},true)
                } },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingNotePoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p -> p.copy(notes = existingNote?.let { old -> p.notes.map { if (it.id == old.id) it.copy(text=dialogTextInput,backgroundColor=noteColor) else it } } ?: p.notes + NoteItem(x = pt.first, y = pt.second, text = dialogTextInput, backgroundColor = noteColor)) }
                        }
                        existingNote=docs[activeDocIdx].currentPage.notes.lastOrNull { if(existingNote!=null) it.id==existingNote?.id else it.x==pt.first && it.y==pt.second }
                        pendingNotePoint = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { noteColor=existingNote?.backgroundColor ?: noteColor;pendingNotePoint = null }) { Text("Cancelar") } }
            )
        }

        if (pendingCommentPoint != null) {
            AlertDialog(
                onDismissRequest = { pendingCommentPoint = null },
                containerColor = colors.panel, titleContentColor = colors.text,
                title = { Text("Nota rápida / Comentario") },
                text = { OutlinedTextField(value = dialogTextInput, onValueChange = { dialogTextInput = it }, label = { Text("Comentario") }) },
                confirmButton = {
                    Button(onClick = {
                        val pt = pendingCommentPoint!!
                        if (dialogTextInput.isNotBlank()) {
                            updateActivePage { p -> p.copy(comments = existingComment?.let { old -> p.comments.map { if (it.id == old.id) it.copy(text=dialogTextInput) else it } } ?: p.comments + CommentItem(x = pt.first, y = pt.second, text = dialogTextInput)) }
                        }
                        pendingCommentPoint = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { pendingCommentPoint = null }) { Text("Cancelar") } }
            )
        }

        if (flash.value > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha=flash.value)))
        if (pendingAttachmentPoint != null && attachmentKind == AttachmentKind.HYPERLINK) {
            AlertDialog(
                onDismissRequest = { pendingAttachmentPoint = null },
                containerColor = colors.panel, titleContentColor = colors.text,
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

package org.masterboard.nativeapp.model

import android.graphics.Color
import android.net.Uri
import java.util.UUID

enum class AppMode {
    BOARD,
    DUAL_BOARD,
    READING
}

enum class ReadingTone {
    NORMAL,
    SEPIA,
    DARK
}

enum class ToolKind(val labelEs: String) {
    TEXT("Escribir"),
    PEN("Lápiz"),
    ERASER("Borrador"),
    MARKER("Marcador"),
    LASER("Puntero láser"),
    SPOTLIGHT("Foco / Lupa"),
    HIGHLIGHT("Resaltar"),
    SELECTOR("Seleccionar"),
    HAND("Mano"),
    NOTE("Nota"),
    STAMP("Sello"),
    EMOJI("Emojis y GIFs"),
    COMMENT("Nota rápida"),
    ATTACHMENT("Adjunto"),
    SOUND("Grabar audio"),
    UNDERLINE("Subrayar"),
    VOICE("Leer en voz alta"),
    ARROW("Flecha"),
    SHAPE("Formas"),
    AI("IA"),
    MEASURE("Medir"),
    SCREENSHOT("Captura")
}

enum class PenStyle(val labelEs: String) {
    BALLPOINT("Lápiz pasta"),
    FOUNTAIN("Pluma fuente"),
    CALLIGRAPHY("Caligráfica"),
    PENCIL("Lápiz grafito"),
    MARKER("Marcador")
}

enum class ShapeKind(val labelEs: String) {
    RECTANGLE("Rectángulo"),
    ELLIPSE("Elipse"),
    TRIANGLE("Triángulo"),
    ARROW("Flecha"),
    LINE("Línea")
}

enum class SpotlightMode {
    SPOTLIGHT,
    MAGNIFIER
}

enum class MeasureMode {
    NONE,
    CALIBRATE,
    DISTANCE,
    PERIMETER,
    AREA
}

enum class PageBackground(val labelEs: String) {
    PLAIN("Lisa"),
    GRID("Cuadrícula"),
    RULED("Líneas"),
    SEYES("Seyes")
}

enum class TemplateKind(val labelEs: String) {
    NONE("Ninguna"),
    MONTHLY_CALENDAR("Calendario mensual"),
    WEEKLY_PLANNER("Planificador semanal"),
    DAILY_PLANNER("Planificador diario"),
    CORNELL_NOTES("Notas Cornell"),
    TODO_LIST("Lista de tareas")
}

enum class PageFlow(val labelEs: String) {
    VERTICAL("Vertical"),
    VERTICAL_PAIRS("Vertical en 2 páginas"),
    HORIZONTAL("Horizontal"),
    HORIZONTAL_PAIRS("Horizontal en 2 páginas")
}

enum class BarEdge(val labelEs: String) {
    TOP("Arriba"),
    BOTTOM("Abajo"),
    LEFT("Izquierda"),
    RIGHT("Derecha")
}

enum class BarHideEffect(val labelEs: String) {
    SLIDE("Deslizar hacia su borde"),
    FADE("Desvanecer")
}

data class BarStyleConfig(
    val innerColor: Int = 0xFF20242B.toInt(),
    val outerColor: Int = 0xFF3A4250.toInt(),
    val opacityPercent: Int = 94,
    val roundnessPercent: Int = 60,
    val edge: BarEdge = BarEdge.RIGHT,
    val autoHide: Boolean = false,
    val hideEffect: BarHideEffect = BarHideEffect.SLIDE,
    val hideDelayMs: Int = 1500
)

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 0.5f
)

data class StrokeItem(
    val id: String = UUID.randomUUID().toString(),
    val points: List<StrokePoint>,
    val color: Int,
    val width: Float,
    val alpha: Float = 1f,
    val style: PenStyle = PenStyle.BALLPOINT,
    val isHighlighter: Boolean = false
)

data class ShapeItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: ShapeKind,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val strokeColor: Int,
    val strokeWidth: Float,
    val fillColor: Int = Color.TRANSPARENT,
    val alpha: Float = 1f,
    val dashed: Boolean = false
)

data class TextItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int = Color.BLACK,
    val fontSizeSp: Float = 22f,
    val bold: Boolean = false,
    val italic: Boolean = false
)

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val backgroundColor: Int = 0xFFFFF59D.toInt()
)

data class StampItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val label: String,
    val color: Int = 0xFFDC2626.toInt(),
    val size: Float = 1f
)

data class EmojiItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val emoji: String,
    val sizePx: Float = 64f
)

data class CommentItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AudioMarkItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val filePath: String,
    val label: String
)

data class AttachmentItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val title: String,
    val uriOrUrl: String
)

data class BoardPage(
    val index: Int = 0,
    val width: Float = 1920f,
    val height: Float = 1200f,
    val background: PageBackground = PageBackground.PLAIN,
    val template: TemplateKind = TemplateKind.NONE,
    val backgroundColor: Int = Color.WHITE,
    val gridSize: Float = 40f,
    val gridColor: Int = 0xFFB0B8C4.toInt(),
    val intermediateLines: Boolean = false,
    val pdfPageIndex: Int? = null,
    val strokes: List<StrokeItem> = emptyList(),
    val shapes: List<ShapeItem> = emptyList(),
    val texts: List<TextItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val stamps: List<StampItem> = emptyList(),
    val emojis: List<EmojiItem> = emptyList(),
    val comments: List<CommentItem> = emptyList(),
    val audios: List<AudioMarkItem> = emptyList(),
    val attachments: List<AttachmentItem> = emptyList()
)

data class BoardDocument(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val ubzPath: String? = null,
    val pdfUri: Uri? = null,
    val pages: List<BoardPage> = listOf(BoardPage(index = 0)),
    val currentPageIndex: Int = 0,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val isModified: Boolean = false
) {
    val isPdf: Boolean get() = pdfUri != null
    val currentPage: BoardPage
        get() = pages.getOrElse(currentPageIndex) { pages.first() }
}

data class RecentProjectInfo(
    val name: String,
    val filePath: String,
    val lastModifiedMs: Long,
    val thumbnailPath: String?
)

data class UndoSnapshot(
    val pageIndex: Int,
    val strokes: List<StrokeItem>,
    val shapes: List<ShapeItem>,
    val texts: List<TextItem>,
    val notes: List<NoteItem>,
    val stamps: List<StampItem>,
    val emojis: List<EmojiItem>,
    val comments: List<CommentItem>,
    val audios: List<AudioMarkItem>,
    val attachments: List<AttachmentItem>
)

val STANDARD_COLORS = listOf(
    0xFF111827.toInt(),
    0xFFEF4444.toInt(),
    0xFF2563EB.toInt(),
    0xFF16A34A.toInt(),
    0xFFF59E0B.toInt(),
    0xFF9333EA.toInt(),
    0xFFEC4899.toInt(),
    0xFF06B6D4.toInt(),
    0xFF78350F.toInt(),
    0xFF6B7280.toInt(),
    0xFF10B981.toInt(),
    0xFFFFFFFF.toInt()
)

val LASER_COLORS = listOf(
    0xFFFF2828.toInt(),
    0xFFFF9A1F.toInt(),
    0xFFFF1FD2.toInt(),
    0xFF2BFF2B.toInt(),
    0xFF2F54FF.toInt(),
    0xFF9A46F0.toInt(),
    0xFF000000.toInt(),
    0xFF14B85A.toInt(),
    0xFFFFEE1F.toInt()
)

val PAGE_COLORS = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111418.toInt(),
    0xFFFDF6E3.toInt(),
    0xFFFFF7B0.toInt(),
    0xFFDBEAFE.toInt(),
    0xFFDCFCE7.toInt(),
    0xFFFDE2EC.toInt(),
    0xFF1E3A5F.toInt(),
    0xFF1F4D2B.toInt()
)

val NOTE_COLORS = listOf(
    0xFFFFF59D.toInt(),
    0xFFFFCCBC.toInt(),
    0xFFBBDEFB.toInt(),
    0xFFC8E6C9.toInt(),
    0xFFE1BEE7.toInt()
)

val BAR_PRESET_COLORS = listOf(
    0xFF20242B.toInt(),
    0xFF111827.toInt(),
    0xFF1E293B.toInt(),
    0xFF1E3A5F.toInt(),
    0xFF2B213A.toInt(),
    0xFF1B3B2B.toInt(),
    0xFF3F2323.toInt(),
    0xFFF1F5F9.toInt()
)

val STAMPS_LIST = listOf(
    "APROBADO" to 0xFF16A34A.toInt(),
    "REVISADO" to 0xFF2563EB.toInt(),
    "IMPORTANTE" to 0xFFDC2626.toInt(),
    "CORREGIR" to 0xFFD97706.toInt(),
    "PENDIENTE" to 0xFF9333EA.toInt(),
    "EXCELENTE" to 0xFF059669.toInt()
)

val EMOJIS_LIST = listOf(
    "✅", "❌", "❓", "❗", "⭐", "🌟", "💯", "🏆", "🎯", "💡", "📌", "🔥",
    "👍", "👎", "👏", "🙌", "📝", "📚", "📐", "📏", "🧮", "🔬", "⏰", "📅",
    "😀", "😎", "🤔", "😮", "❤️", "💚", "💙", "⚡", "➡️", "⬅️", "⬆️", "⬇️"
)

val DEFAULT_TOOL_ORDER: List<ToolKind> = ToolKind.entries.toList()

package org.masterboard.nativeapp.model

import android.graphics.Color
import android.net.Uri
import java.util.UUID

enum class AppMode {
    BOARD,
    DUAL_BOARD,
    READING
}

enum class ReadingTone(val labelEs: String) {
    NORMAL("Normal"),
    SEPIA("Sepia"),
    DARK("Oscuro")
}

enum class AppThemeMode(val labelEs: String) {
    SYSTEM("Igual al sistema"),
    DARK("Oscuro"),
    LIGHT("Claro"),
    GRAY("Gris")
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
    SOUND("Sonido"),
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

enum class EraserMode(val labelEs: String) {
    WHOLE("Completo"),
    PARTIAL("Parcial")
}

enum class LaserMode(val labelEs: String) {
    TRAIL("Estela"),
    POINT("Punto"),
    FOLLOW("Seguir")
}

enum class LaserEffect(val labelEs: String) {
    STANDARD("Estándar"),
    WHITE_BURN("Quemado"),
    RAINBOW("Arcoíris")
}

enum class SelectorMode(val labelEs: String) {
    ARROW("Flecha"),
    LASSO("Lazo")
}

enum class AttachmentKind(val labelEs: String) {
    FILE("Archivo"),
    HYPERLINK("Hipervínculo")
}

enum class ReadSource(val labelEs: String) {
    FROM_START("Desde el inicio"),
    SELECTION("Selección"),
    FROM_CLICK("Desde el toque")
}

enum class DashStyle(val labelEs: String) {
    SOLID("Sólida"),
    DOTTED("Punteada"),
    SHORT_DASH("Guion corto"),
    LONG_DASH("Guion largo"),
    DASH_DOT("Guion-punto")
}

enum class BorderEdgeStyle(val labelEs: String) {
    STRAIGHT("Recto"),
    CLOUD("Nube")
}

enum class LineEnding(val labelEs: String) {
    NONE("Ninguno"),
    OPEN_ARROW("Flecha abierta"),
    CLOSED_ARROW("Flecha cerrada"),
    CIRCLE("Círculo"),
    SQUARE("Cuadrado"),
    DIAMOND("Rombo")
}

enum class ShapeKind(val labelEs: String) {
    LINE("Línea"),
    POLYLINE("Polilínea"),
    ELLIPSE("Elipse"),
    RECTANGLE("Rectángulo"),
    PARALLELOGRAM("Paralelogramo"),
    TRIANGLE("Triángulo"),
    RIGHT_TRIANGLE("Triángulo rect."),
    DIAMOND("Rombo"),
    PENTAGON("Pentágono"),
    HEXAGON("Hexágono"),
    ARROW_RIGHT("Flecha der."),
    ARROW_LEFT("Flecha izq."),
    ARROW_UP("Flecha arriba"),
    ARROW_DOWN("Flecha abajo"),
    STAR_4("Estrella 4"),
    STAR_5("Estrella 5"),
    STAR_6("Estrella 6"),
    CALLOUT_RECT("Globo rect."),
    CALLOUT_OVAL("Globo oval."),
    CLOUD("Nube")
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
    TODO_LIST("Lista de tareas"),
    BULLET_LIST("Lista con viñetas"),
    DAILY_PLANNER("Planificador diario"),
    WEEKLY_CALENDAR("Calendario semanal"),
    WEEKLY_HOURS("Semanal con horas"),
    MONTHLY_CALENDAR("Calendario mensual"),
    YEAR_PLANNER("Planificador anual"),
    SHOPPING_LIST("Lista de compras"),
    HABIT_TRACKER("Hábitos"),
    CORNELL_NOTES("Notas Cornell"),
    MEETING_NOTES("Hoja de reunión"),
    DOT_GRID("Hoja de puntos"),
    HANDWRITING("Caligrafía"),
    GRAPH_PAPER("Papel milimetrado"),
    MUSIC_STAFF("Pentagrama"),
    LESSON_PLAN("Plan de clase"),
    ATTENDANCE("Lista asistencia"),
    GRADEBOOK("Planilla notas"),
    TWO_COLUMNS("Tabla 2 columnas"),
    MIND_MAP("Mapa mental"),
    STORYBOARD("Guion gráfico")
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
    FADE("Desvanecer"), SHRINK("Achicar")
}

data class BarStyleConfig(
    val innerColor: Int = 0xFF323232.toInt(),
    val outerColor: Int = 0xFFAAAAAA.toInt(),
    val opacityPercent: Int = 100,
    val roundnessPercent: Int = 40,
    val edge: BarEdge = BarEdge.RIGHT,
    val autoHide: Boolean = false,
    val hideEffect: BarHideEffect = BarHideEffect.SLIDE,
    val anchorX:Float=-1f,
    val anchorY:Float=-1f,
    val hideDelayMs: Int = 1000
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
    val isHighlighter: Boolean = false,
    val textHighlight: Boolean = false,
    val chiselTip: Boolean = false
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
    val dashed: Boolean = false,
    val dashStyle: DashStyle = DashStyle.SOLID,
    val borderStyle: BorderEdgeStyle = BorderEdgeStyle.STRAIGHT,
    val startEnding: LineEnding = LineEnding.NONE,
    val endEnding: LineEnding = LineEnding.NONE,
    val tapered: Boolean = false
)

data class TextItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int = Color.BLACK,
    val fontSizeSp: Float = 22f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val fontFamily: String = "Sans"
)

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val backgroundColor: Int = 0xFFFFEE1F.toInt()
)

data class StampItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val label: String,
    val color: Int = 0xFFDC2626.toInt(),
    val size: Float = 1f,
    val imagePath: String? = null,
    val rotation: Float = if (imagePath == null) -12f else 0f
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
    val rotationDeg: Int = 0,
    val background: PageBackground = PageBackground.PLAIN,
    val template: TemplateKind = TemplateKind.NONE,
    val templateDateMillis: Long = System.currentTimeMillis(),
    val weekStartsOnSunday: Boolean = false,
    val backgroundColor: Int = Color.WHITE,
    val gridSize: Float = 24f,
    val gridColor: Int = 0xFFA5E1FF.toInt(),
    val gridAlpha: Float = 0.85f,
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

// Exact 13 colors from UBColorSwatches::standardColors()
val STANDARD_COLORS = listOf(
    0xFFFF3B30.toInt(), // Red
    0xFF2F54FF.toInt(), // Blue
    0xFF000000.toInt(), // Black
    0xFF14B85A.toInt(), // Green
    0xFF9A46F0.toInt(), // Purple
    0xFFFF9A1F.toInt(), // Orange
    0xFF12B5E8.toInt(), // Cyan
    0xFFFF1FD2.toInt(), // Magenta
    0xFFFFEE1F.toInt(), // Yellow
    0xFFFFFFFF.toInt(), // White
    0xFF8E8E93.toInt(), // Gray
    0xFF8B5A2B.toInt(), // Brown
    0xFF1A237E.toInt()  // Dark Navy
)

// Exact 9 colors from laserColors()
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

// Exact 9 page colors from UBBackgroundPalette
val PAGE_COLORS = listOf(
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt(),
    0xFFFDF6E3.toInt(),
    0xFFFFF7B0.toInt(),
    0xFFDBEAFE.toInt(),
    0xFFDCFCE7.toInt(),
    0xFFFDE2EC.toInt(),
    0xFF1E3A5F.toInt(),
    0xFF1F4D2B.toInt()
)

// Exact 9 grid line colors from UBBackgroundPalette
val LINE_GRID_COLORS = listOf(
    0xFFA5E1FF.toInt(),
    0xFFC0C0C0.toInt(),
    0xFF808080.toInt(),
    0xFF000000.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF93C5FD.toInt(),
    0xFF86EFAC.toInt(),
    0xFFFCA5A5.toInt(),
    0xFFFCD34D.toInt()
)

val BAR_PRESET_COLORS = listOf(
    0xFF323232.toInt(),
    0xFF20242B.toInt(),
    0xFF111827.toInt(),
    0xFF1E3A5F.toInt(),
    0xFF2B213A.toInt(),
    0xFF1B3B2B.toInt(),
    0xFF3F2323.toInt(),
    0xFFF1F5F9.toInt()
)

// Exact 14 built-in standard stamps from UBStamps.cpp (Spanish)
val STAMPS_LIST = listOf(
    "APROBADO" to 0xFF16A34A.toInt(),
    "TAL CUAL" to 0xFF2563EB.toInt(),
    "CONFIDENCIAL" to 0xFFDC2626.toInt(),
    "DEPARTAMENTAL" to 0xFF1D4ED8.toInt(),
    "BORRADOR" to 0xFFD97706.toInt(),
    "EXPERIMENTAL" to 0xFF7C3AED.toInt(),
    "VENCIDO" to 0xFFB91C1C.toInt(),
    "FINAL" to 0xFF059669.toInt(),
    "PARA COMENTAR" to 0xFF0284C7.toInt(),
    "DIVULGACIÓN PÚBLICA" to 0xFF0F766E.toInt(),
    "NO APROBADO" to 0xFFDC2626.toInt(),
    "NO DIVULGAR" to 0xFF991B1B.toInt(),
    "VENDIDO" to 0xFF15803D.toInt(),
    "ALTO SECRETO" to 0xFF7F1D1D.toInt()
)

// Full 72 emojis from UBEmojis::all()
val EMOJIS_LIST = listOf(
    "😀", "😃", "😄", "😁", "😊", "😉", "😍", "😎", "🤩", "🥳", "🤔", "😮",
    "😲", "😢", "😭", "😡", "🤯", "😴", "👍", "👎", "👏", "🙌", "🤝", "🙏",
    "✋", "👌", "✌️", "🤞", "👉", "👈", "👆", "👇", "✅", "❌", "❓", "❗",
    "⚠️", "🚫", "⭐", "🌟", "✨", "💯", "🏆", "🥇", "🥈", "🥉", "🎯", "🔥",
    "💡", "📌", "📎", "📝", "✏️", "🖊️", "📚", "📖", "📐", "📏", "🧮", "🔬",
    "🔭", "💻", "⏰", "📅", "❤️", "🧡", "💛", "💚", "💙", "💜", "⚡", "🎉"
)

val FONT_FAMILIES = listOf("Sans", "Serif", "Monospace")

val DEFAULT_TOOL_ORDER: List<ToolKind> = ToolKind.entries.toList()

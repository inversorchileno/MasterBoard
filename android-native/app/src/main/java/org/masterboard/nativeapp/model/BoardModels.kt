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

enum class ToolKind {
    TEXT,
    PEN,
    ERASER,
    MARKER,
    LASER,
    SPOTLIGHT,
    HIGHLIGHT,
    SELECTOR,
    HAND,
    NOTE,
    SHAPE,
    MEASURE
}

enum class PenStyle(val labelEs: String, val labelEn: String) {
    BALLPOINT("Lápiz pasta", "Ballpoint"),
    FOUNTAIN("Pluma fuente", "Fountain"),
    CALLIGRAPHY("Caligráfica", "Calligraphy"),
    PENCIL("Lápiz grafito", "Pencil"),
    MARKER("Marcador", "Marker")
}

enum class ShapeKind(val labelEs: String) {
    RECTANGLE("Rectángulo"),
    ELLIPSE("Elipse"),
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

enum class PageBackground {
    PLAIN,
    GRID,
    RULED,
    SEYES
}

enum class PageFlow(val labelEs: String) {
    VERTICAL("Vertical"),
    VERTICAL_PAIRS("Vertical 2 pág."),
    HORIZONTAL("Horizontal"),
    HORIZONTAL_PAIRS("Horizontal 2 pág.")
}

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
    val alpha: Float = 1f
)

data class TextItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val color: Int = Color.BLACK,
    val fontSizeSp: Float = 22f
)

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val backgroundColor: Int = 0xFFFFF59D.toInt()
)

data class BoardPage(
    val index: Int = 0,
    val width: Float = 1920f,
    val height: Float = 1200f,
    val background: PageBackground = PageBackground.PLAIN,
    val backgroundColor: Int = Color.WHITE,
    val gridSize: Float = 40f,
    val gridColor: Int = 0xFFB0B8C4.toInt(),
    val intermediateLines: Boolean = false,
    val pdfPageIndex: Int? = null,
    val strokes: List<StrokeItem> = emptyList(),
    val shapes: List<ShapeItem> = emptyList(),
    val texts: List<TextItem> = emptyList(),
    val notes: List<NoteItem> = emptyList()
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
    val notes: List<NoteItem>
)

val STANDARD_COLORS = listOf(
    0xFF111827.toInt(), // Black
    0xFFEF4444.toInt(), // Red
    0xFF2563EB.toInt(), // Blue
    0xFF16A34A.toInt(), // Green
    0xFFF59E0B.toInt(), // Amber
    0xFF9333EA.toInt(), // Purple
    0xFFEC4899.toInt(), // Pink
    0xFF06B6D4.toInt(), // Cyan
    0xFFFFFFFF.toInt()  // White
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

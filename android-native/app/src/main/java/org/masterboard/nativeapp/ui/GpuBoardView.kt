package org.masterboard.nativeapp.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import org.masterboard.nativeapp.data.UbzRepository
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.MeasureMode
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.ReadingTone
import org.masterboard.nativeapp.model.ShapeItem
import org.masterboard.nativeapp.model.ShapeKind
import org.masterboard.nativeapp.model.SpotlightMode
import org.masterboard.nativeapp.model.StrokeItem
import org.masterboard.nativeapp.model.StrokePoint
import org.masterboard.nativeapp.model.ToolKind
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Hardware-accelerated GPU canvas view engineered for 60-120 FPS S-Pen drawing,
 * real palm rejection (penOnly mode), pinch-zoom/pan, live shapes, eraser, laser,
 * spotlight/magnifier, selection, and draggable-vertex measurement.
 */
class GpuBoardView(context: Context) : View(context) {

    var page: BoardPage = BoardPage()
        set(value) {
            field = value
            invalidate()
        }

    var pdfBitmap: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }

    var activeTool: ToolKind = ToolKind.PEN
    var penStyle: PenStyle = PenStyle.BALLPOINT
    var penColor: Int = 0xFF000000.toInt()
    var penWidth: Float = 5f
    var penAlpha: Float = 1f
    var recognizeShapes: Boolean = false
    var eraserMode: org.masterboard.nativeapp.model.EraserMode = org.masterboard.nativeapp.model.EraserMode.WHOLE
    var markerChiselTip: Boolean = false
    var laserColor: Int = 0xFFFF2828.toInt()
    var laserMode: org.masterboard.nativeapp.model.LaserMode = org.masterboard.nativeapp.model.LaserMode.TRAIL
    var laserEffect: org.masterboard.nativeapp.model.LaserEffect = org.masterboard.nativeapp.model.LaserEffect.STANDARD
    var laserWidth: Float = 6f
    var laserAlpha: Float = 1f
    var selectorMode: org.masterboard.nativeapp.model.SelectorMode = org.masterboard.nativeapp.model.SelectorMode.ARROW
    var stampRemoveMode: Boolean = false
    var shapeKind: ShapeKind = ShapeKind.RECTANGLE
    var shapeFillColor: Int = Color.TRANSPARENT
    var shapeDashed: Boolean = false
    var shapeDashStyle: org.masterboard.nativeapp.model.DashStyle = org.masterboard.nativeapp.model.DashStyle.SOLID
    var shapeBorderStyle: org.masterboard.nativeapp.model.BorderEdgeStyle = org.masterboard.nativeapp.model.BorderEdgeStyle.STRAIGHT
    var arrowStartEnding: org.masterboard.nativeapp.model.LineEnding = org.masterboard.nativeapp.model.LineEnding.NONE
    var arrowEndEnding: org.masterboard.nativeapp.model.LineEnding = org.masterboard.nativeapp.model.LineEnding.CLOSED_ARROW
    var arrowTapered: Boolean = false
    var penOnly: Boolean = false
    var canvasLocked: Boolean = false
    var showRulers: Boolean = false
        set(value) { field = value; invalidate() }
    var showComments: Boolean = true
        set(value) { field = value; invalidate() }
    var readingTone: ReadingTone = ReadingTone.NORMAL

    // Spotlight & Magnifier (rendered inside canvas, never blocks toolbar taps!)
    var spotlightActive: Boolean = false
        set(value) {
            field = value
            invalidate()
        }
    var spotlightMode: SpotlightMode = SpotlightMode.SPOTLIGHT
    var spotlightRadiusPx: Float = 180f
    var spotlightDarkness: Float = 0.72f
    var magnifierZoom: Float = 2.0f
    private var pointerScreenX: Float = -1f
    private var pointerScreenY: Float = -1f

    // Measure tool state
    var measureMode: MeasureMode = MeasureMode.NONE
        set(value) {
            if (field != value) {
                field = value
                measurePoints.clear()
                grabbedMeasureVertex = -1
                onMeasureResultChanged?.invoke(null)
                invalidate()
            }
        }
    var measureUnit: String = "m"
    var measurePixelsPerUnit: Float = 0f
    private val measurePoints = mutableListOf<PointF>()
    private var grabbedMeasureVertex: Int = -1

    // Selection state
    var selectedStrokeIds: Set<String> = emptySet()
        set(value) {
            field = value
            invalidate()
        }
    private var selectionRect: RectF? = null
    private val lassoPoints = mutableListOf<PointF>()

    // Viewport transform
    var zoom: Float = 1f
        private set
    var panX: Float = 0f
        private set
    var panY: Float = 0f
        private set
    private var hasInitializedViewport = false

    // Callbacks
    var onStrokeCommitted: ((StrokeItem) -> Unit)? = null
    var onShapeCommitted: ((ShapeItem) -> Unit)? = null
    var onEraseStrokeIds: ((Set<String>) -> Unit)? = null
    var onReplaceStrokes: ((List<StrokeItem>) -> Unit)? = null
    var onRemoveStampId: ((String) -> Unit)? = null
    var onTapForText: ((Float, Float) -> Unit)? = null
    var onTapForNote: ((Float, Float) -> Unit)? = null
    var onTapForStamp: ((Float, Float) -> Unit)? = null
    var onTapForEmoji: ((Float, Float) -> Unit)? = null
    var onTapForComment: ((Float, Float) -> Unit)? = null
    var onTapForAudio: ((Float, Float) -> Unit)? = null
    var onTapForAttachment: ((Float, Float) -> Unit)? = null
    var onPlayAudioFile: ((String) -> Unit)? = null
    var onSelectionChanged: ((Set<String>) -> Unit)? = null
    var onTransformChanged: ((Float, Float, Float) -> Unit)? = null
    var onMeasureCalibrated: ((Float) -> Unit)? = null
    var onMeasureResultChanged: ((String?) -> Unit)? = null

    // Active drawing state
    private var activeStrokePoints = mutableListOf<StrokePoint>()
    private var isDrawingStroke = false
    private var activeShape: ShapeItem? = null
    private var laserPoints = mutableListOf<PointF>()
    private var isPanning = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var isScaling = false

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x30000000
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pageRect = RectF()
    private val inverseMatrix = Matrix()
    private val viewMatrix = Matrix()

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                isDrawingStroke = false
                activeStrokePoints.clear()
                activeShape = null
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                val newZoom = (zoom * factor).coerceIn(0.2f, 6.0f)
                val actualFactor = newZoom / zoom
                val fx = detector.focusX
                val fy = detector.focusY
                panX = fx - (fx - panX) * actualFactor
                panY = fy - (fy - panY) * actualFactor
                zoom = newZoom
                onTransformChanged?.invoke(zoom, panX, panY)
                invalidate()
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        }
    )

    fun setTransform(newZoom: Float, newPanX: Float, newPanY: Float) {
        zoom = newZoom.coerceIn(0.2f, 6.0f)
        panX = newPanX
        panY = newPanY
        hasInitializedViewport = true
        invalidate()
    }

    fun fitPageToView() {
        if (width <= 0 || height <= 0) return
        val margin = 32f
        val sx = (width - margin * 2) / page.width
        val sy = (height - margin * 2) / page.height
        zoom = minOf(sx, sy).coerceIn(0.25f, 2.0f)
        panX = (width - page.width * zoom) * 0.5f
        panY = (height - page.height * zoom) * 0.5f
        hasInitializedViewport = true
        onTransformChanged?.invoke(zoom, panX, panY)
        invalidate()
    }

    fun zoomBy(factor: Float) {
        if (width <= 0 || height <= 0) return
        val newZoom = (zoom * factor).coerceIn(0.2f, 6.0f)
        val actual = newZoom / zoom
        val cx = width * 0.5f
        val cy = height * 0.5f
        panX = cx - (cx - panX) * actual
        panY = cy - (cy - panY) * actual
        zoom = newZoom
        onTransformChanged?.invoke(zoom, panX, panY)
        invalidate()
    }

    fun captureVisibleBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        draw(c)
        return bmp
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!hasInitializedViewport && w > 0 && h > 0) {
            fitPageToView()
        }
    }

    private fun screenToPage(sx: Float, sy: Float): PointF {
        return PointF((sx - panX) / zoom, (sy - panY) / zoom)
    }

    private fun pageToScreen(px: Float, py: Float): PointF {
        return PointF(px * zoom + panX, py * zoom + panY)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        pointerScreenX = event.x
        pointerScreenY = event.y

        if (spotlightActive) {
            invalidate()
        }

        if (event.pointerCount >= 2 || isScaling) {
            isDrawingStroke = false
            activeStrokePoints.clear()
            activeShape = null
            if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount >= 2) {
                // Two-finger pan alongside pinch zoom
                val cx = (event.getX(0) + event.getX(1)) * 0.5f
                val cy = (event.getY(0) + event.getY(1)) * 0.5f
                if (isPanning) {
                    panX += cx - lastTouchX
                    panY += cy - lastTouchY
                    onTransformChanged?.invoke(zoom, panX, panY)
                    invalidate()
                }
                lastTouchX = cx
                lastTouchY = cy
                isPanning = true
            } else if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_POINTER_UP) {
                isPanning = false
            }
            return true
        }

        val toolType = event.getToolType(0)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        val isEraserTip = toolType == MotionEvent.TOOL_TYPE_ERASER

        // Measure mode has priority over normal drawing
        if (activeTool == ToolKind.MEASURE && measureMode != MeasureMode.NONE) {
            return handleMeasureTouch(event)
        }

        // In Pen-only mode, single finger always pans the board while S-Pen draws!
        val shouldPan = activeTool == ToolKind.HAND ||
            (penOnly && !isStylus && activeTool != ToolKind.LASER && activeTool != ToolKind.SPOTLIGHT)

        if (shouldPan) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                    isPanning = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isPanning) {
                        panX += event.x - lastTouchX
                        panY += event.y - lastTouchY
                        lastTouchX = event.x
                        lastTouchY = event.y
                        onTransformChanged?.invoke(zoom, panX, panY)
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isPanning = false
                }
            }
            return true
        }

        // Laser pointer works even when canvas is locked
        if (activeTool == ToolKind.LASER) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    laserPoints.clear()
                    laserPoints.add(screenToPage(event.x, event.y))
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    laserPoints.add(screenToPage(event.x, event.y))
                    if (laserPoints.size > 24) laserPoints.removeAt(0)
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    laserPoints.clear()
                    invalidate()
                }
            }
            return true
        }

        if (activeTool == ToolKind.SPOTLIGHT) {
            invalidate()
            return true
        }

        if (canvasLocked) {
            return true
        }

        val effectiveTool = if (isEraserTip) ToolKind.ERASER else activeTool
        val pt = screenToPage(event.x, event.y)

        if (event.actionMasked == MotionEvent.ACTION_UP) {
            // Tapping an existing audio pill plays it directly in any non-drawing or hand/selector mode
            val hitAudio = page.audios.firstOrNull { au ->
                pt.x in au.x..(au.x + 170f) && pt.y in au.y..(au.y + 44f)
            }
            if (hitAudio != null && (activeTool == ToolKind.HAND || activeTool == ToolKind.SELECTOR || activeTool == ToolKind.SOUND)) {
                onPlayAudioFile?.invoke(hitAudio.filePath)
                return true
            }
        }

        when (effectiveTool) {
            ToolKind.PEN, ToolKind.MARKER, ToolKind.HIGHLIGHT -> {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activeStrokePoints.clear()
                        activeStrokePoints.add(StrokePoint(pt.x, pt.y, event.pressure))
                        isDrawingStroke = true
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isDrawingStroke) {
                            for (h in 0 until event.historySize) {
                                val hp = screenToPage(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                                activeStrokePoints.add(StrokePoint(hp.x, hp.y, event.getHistoricalPressure(0, h)))
                            }
                            activeStrokePoints.add(StrokePoint(pt.x, pt.y, event.pressure))
                            invalidate()
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDrawingStroke && activeStrokePoints.isNotEmpty()) {
                            val isHl = effectiveTool == ToolKind.MARKER || effectiveTool == ToolKind.HIGHLIGHT
                            val stroke = StrokeItem(
                                points = activeStrokePoints.toList(),
                                color = penColor,
                                width = if (isHl) maxOf(penWidth, 16f) else penWidth,
                                alpha = if (effectiveTool == ToolKind.HIGHLIGHT) penAlpha.coerceAtMost(0.55f) else penAlpha,
                                style = if (isHl) PenStyle.MARKER else penStyle,
                                isHighlighter = isHl,
                                chiselTip = effectiveTool == ToolKind.MARKER && markerChiselTip
                            )
                            onStrokeCommitted?.invoke(stroke)
                        }
                        isDrawingStroke = false
                        activeStrokePoints.clear()
                        invalidate()
                    }
                }
                return true
            }

            ToolKind.ERASER -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
                    val radius = (penWidth * 3f).coerceAtLeast(18f) / zoom
                    if (eraserMode == org.masterboard.nativeapp.model.EraserMode.WHOLE) {
                        val hitIds = page.strokes.filter { s ->
                            s.points.any { hypot((it.x - pt.x).toDouble(), (it.y - pt.y).toDouble()) <= radius }
                        }.map { it.id }.toSet()
                        if (hitIds.isNotEmpty()) {
                            onEraseStrokeIds?.invoke(hitIds)
                        }
                    } else {
                        // Partial eraser: split touched strokes around the eraser circle
                        var changed = false
                        val nextStrokes = mutableListOf<StrokeItem>()
                        for (s in page.strokes) {
                            val anyHit = s.points.any { hypot((it.x - pt.x).toDouble(), (it.y - pt.y).toDouble()) <= radius }
                            if (!anyHit) {
                                nextStrokes.add(s)
                            } else {
                                changed = true
                                var segment = mutableListOf<StrokePoint>()
                                for (sp in s.points) {
                                    if (hypot((sp.x - pt.x).toDouble(), (sp.y - pt.y).toDouble()) <= radius) {
                                        if (segment.size >= 2) {
                                            nextStrokes.add(s.copy(id = java.util.UUID.randomUUID().toString(), points = segment.toList()))
                                        }
                                        segment = mutableListOf()
                                    } else {
                                        segment.add(sp)
                                    }
                                }
                                if (segment.size >= 2) {
                                    nextStrokes.add(s.copy(id = java.util.UUID.randomUUID().toString(), points = segment.toList()))
                                }
                            }
                        }
                        if (changed) onReplaceStrokes?.invoke(nextStrokes)
                    }
                }
                return true
            }

            ToolKind.SHAPE, ToolKind.ARROW, ToolKind.UNDERLINE -> {
                val kind = when (effectiveTool) {
                    ToolKind.ARROW -> ShapeKind.LINE
                    ToolKind.UNDERLINE -> ShapeKind.LINE
                    else -> shapeKind
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activeShape = ShapeItem(
                            kind = kind,
                            startX = pt.x,
                            startY = pt.y,
                            endX = pt.x,
                            endY = pt.y,
                            strokeColor = penColor,
                            strokeWidth = if (effectiveTool == ToolKind.UNDERLINE) maxOf(penWidth, 3f) else penWidth,
                            fillColor = if (effectiveTool == ToolKind.SHAPE) shapeFillColor else Color.TRANSPARENT,
                            alpha = if (effectiveTool == ToolKind.UNDERLINE) 1f else penAlpha,
                            dashed = shapeDashed,
                            dashStyle = if (effectiveTool == ToolKind.UNDERLINE) org.masterboard.nativeapp.model.DashStyle.SOLID else shapeDashStyle,
                            borderStyle = if (effectiveTool == ToolKind.SHAPE) shapeBorderStyle else org.masterboard.nativeapp.model.BorderEdgeStyle.STRAIGHT,
                            startEnding = if (effectiveTool == ToolKind.ARROW) arrowStartEnding else org.masterboard.nativeapp.model.LineEnding.NONE,
                            endEnding = if (effectiveTool == ToolKind.ARROW) arrowEndEnding else org.masterboard.nativeapp.model.LineEnding.NONE,
                            tapered = effectiveTool == ToolKind.ARROW && arrowTapered
                        )
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val endY = if (effectiveTool == ToolKind.UNDERLINE) (activeShape?.startY ?: pt.y) else pt.y
                        activeShape = activeShape?.copy(endX = pt.x, endY = endY)
                        invalidate()
                    }
                    MotionEvent.ACTION_UP -> {
                        activeShape?.let { shape ->
                            if (hypot((shape.endX - shape.startX).toDouble(), (shape.endY - shape.startY).toDouble()) > 6.0) {
                                onShapeCommitted?.invoke(shape)
                            }
                        }
                        activeShape = null
                        invalidate()
                    }
                }
                return true
            }

            ToolKind.TEXT -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForText?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.NOTE -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForNote?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.STAMP -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    if (stampRemoveMode) {
                        val hit = page.stamps.lastOrNull { st ->
                            hypot((st.x - pt.x).toDouble(), (st.y - pt.y).toDouble()) <= 110.0 * st.size
                        }
                        if (hit != null) onRemoveStampId?.invoke(hit.id)
                    } else {
                        onTapForStamp?.invoke(pt.x, pt.y)
                    }
                }
                return true
            }

            ToolKind.EMOJI -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForEmoji?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.COMMENT -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForComment?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.SOUND -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForAudio?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.ATTACHMENT -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) onTapForAttachment?.invoke(pt.x, pt.y)
                return true
            }

            ToolKind.SELECTOR -> {
                if (selectorMode == org.masterboard.nativeapp.model.SelectorMode.LASSO) {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lassoPoints.clear()
                            lassoPoints.add(PointF(pt.x, pt.y))
                            invalidate()
                        }
                        MotionEvent.ACTION_MOVE -> {
                            lassoPoints.add(PointF(pt.x, pt.y))
                            invalidate()
                        }
                        MotionEvent.ACTION_UP -> {
                            if (lassoPoints.size >= 3) {
                                val minX = lassoPoints.minOf { it.x }
                                val maxX = lassoPoints.maxOf { it.x }
                                val minY = lassoPoints.minOf { it.y }
                                val maxY = lassoPoints.maxOf { it.y }
                                val bounds = RectF(minX, minY, maxX, maxY)
                                val hits = page.strokes.filter { s ->
                                    s.points.any { bounds.contains(it.x, it.y) }
                                }.map { it.id }.toSet()
                                onSelectionChanged?.invoke(hits)
                            }
                            lassoPoints.clear()
                            invalidate()
                        }
                    }
                    return true
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        selectionRect = RectF(pt.x, pt.y, pt.x, pt.y)
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        selectionRect?.let {
                            it.right = pt.x
                            it.bottom = pt.y
                        }
                        invalidate()
                    }
                    MotionEvent.ACTION_UP -> {
                        selectionRect?.let { raw ->
                            val norm = RectF(
                                minOf(raw.left, raw.right),
                                minOf(raw.top, raw.bottom),
                                maxOf(raw.left, raw.right),
                                maxOf(raw.top, raw.bottom)
                            )
                            val selected = page.strokes.filter { s ->
                                s.points.any { norm.contains(it.x, it.y) }
                            }.map { it.id }.toSet()
                            onSelectionChanged?.invoke(selected)
                        }
                        selectionRect = null
                        invalidate()
                    }
                }
                return true
            }

            else -> return true
        }
    }

    private fun handleMeasureTouch(event: MotionEvent): Boolean {
        val pt = screenToPage(event.x, event.y)
        val isLineMode = measureMode == MeasureMode.CALIBRATE || measureMode == MeasureMode.DISTANCE

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (isLineMode) {
                    measurePoints.clear()
                    measurePoints.add(pt)
                    measurePoints.add(PointF(pt.x, pt.y))
                } else {
                    // Perimeter / Area: check if pressing an existing vertex to drag it!
                    val hitRadiusPx = 30f
                    grabbedMeasureVertex = -1
                    for (i in measurePoints.indices) {
                        val sp = pageToScreen(measurePoints[i].x, measurePoints[i].y)
                        if (hypot((sp.x - event.x).toDouble(), (sp.y - event.y).toDouble()) <= hitRadiusPx) {
                            grabbedMeasureVertex = i
                            break
                        }
                    }
                    if (grabbedMeasureVertex < 0) {
                        measurePoints.add(pt)
                    }
                }
                updateMeasureReadout()
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                if (isLineMode && measurePoints.size >= 2) {
                    measurePoints[1] = pt
                } else if (grabbedMeasureVertex in measurePoints.indices) {
                    measurePoints[grabbedMeasureVertex] = pt
                }
                updateMeasureReadout()
                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                if (measureMode == MeasureMode.CALIBRATE && measurePoints.size >= 2) {
                    val dist = hypot(
                        (measurePoints[1].x - measurePoints[0].x).toDouble(),
                        (measurePoints[1].y - measurePoints[0].y).toDouble()
                    ).toFloat()
                    if (dist > 8f) {
                        measurePixelsPerUnit = dist
                        onMeasureCalibrated?.invoke(dist)
                    }
                }
                grabbedMeasureVertex = -1
                updateMeasureReadout()
                invalidate()
            }
        }
        return true
    }

    private fun updateMeasureReadout() {
        if (measurePoints.size < 2) {
            onMeasureResultChanged?.invoke(null)
            return
        }
        val ppu = measurePixelsPerUnit
        if (measureMode == MeasureMode.CALIBRATE) {
            val px = hypot(
                (measurePoints[1].x - measurePoints[0].x).toDouble(),
                (measurePoints[1].y - measurePoints[0].y).toDouble()
            )
            onMeasureResultChanged?.invoke("Referencia 1 $measureUnit (${px.roundToInt()} px)")
            return
        }
        if (ppu <= 0f) {
            onMeasureResultChanged?.invoke("Traza primero 1 $measureUnit de referencia")
            return
        }
        when (measureMode) {
            MeasureMode.DISTANCE -> {
                val px = hypot(
                    (measurePoints[1].x - measurePoints[0].x).toDouble(),
                    (measurePoints[1].y - measurePoints[0].y).toDouble()
                )
                onMeasureResultChanged?.invoke(String.format("%.2f %s", px / ppu, measureUnit))
            }
            MeasureMode.PERIMETER -> {
                var totalPx = 0.0
                for (i in 0 until measurePoints.size - 1) {
                    totalPx += hypot(
                        (measurePoints[i + 1].x - measurePoints[i].x).toDouble(),
                        (measurePoints[i + 1].y - measurePoints[i].y).toDouble()
                    )
                }
                if (measurePoints.size >= 3) {
                    totalPx += hypot(
                        (measurePoints.first().x - measurePoints.last().x).toDouble(),
                        (measurePoints.first().y - measurePoints.last().y).toDouble()
                    )
                }
                onMeasureResultChanged?.invoke(String.format("Perímetro: %.2f %s", totalPx / ppu, measureUnit))
            }
            MeasureMode.AREA -> {
                if (measurePoints.size < 3) {
                    onMeasureResultChanged?.invoke("Toca al menos 3 vértices")
                } else {
                    var sum = 0.0
                    for (i in measurePoints.indices) {
                        val a = measurePoints[i]
                        val b = measurePoints[(i + 1) % measurePoints.size]
                        sum += (a.x * b.y - b.x * a.y)
                    }
                    val areaPx = abs(sum) * 0.5
                    val areaUnits = areaPx / (ppu * ppu)
                    onMeasureResultChanged?.invoke(String.format("Área: %.2f %s²", areaUnits, measureUnit))
                }
            }
            else -> onMeasureResultChanged?.invoke(null)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Outer backdrop
        val outerBg = when (readingTone) {
            ReadingTone.SEPIA -> 0xFFEDE2CC.toInt()
            ReadingTone.DARK -> 0xFF101318.toInt()
            ReadingTone.NORMAL -> 0xFF282E38.toInt()
        }
        canvas.drawColor(outerBg)

        canvas.save()
        canvas.translate(panX, panY)
        canvas.scale(zoom, zoom)

        // Page sheet
        pageRect.set(0f, 0f, page.width, page.height)
        overlayPaint.style = Paint.Style.FILL
        overlayPaint.color = when (readingTone) {
            ReadingTone.SEPIA -> 0xFFF7EEDB.toInt()
            ReadingTone.DARK -> 0xFF1E222A.toInt()
            ReadingTone.NORMAL -> page.backgroundColor
        }
        canvas.drawRect(pageRect, overlayPaint)
        canvas.drawRect(pageRect, shadowPaint)

        // PDF page bitmap (if PDF document)
        pdfBitmap?.let { bmp ->
            canvas.drawBitmap(bmp, null, pageRect, null)
            if (readingTone == ReadingTone.SEPIA) {
                overlayPaint.color = 0x26D4A359
                canvas.drawRect(pageRect, overlayPaint)
            }
        } ?: run {
            UbzRepository.drawPageBackground(canvas, page, zoom)
        }

        // Committed strokes, shapes, texts, notes, stamps, emojis, comments, audios, attachments
        UbzRepository.drawPageContent(canvas, page, showComments)

        // Highlight selected strokes
        if (selectedStrokeIds.isNotEmpty()) {
            val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF3B82F6.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3f / zoom
                pathEffect = DashPathEffect(floatArrayOf(10f / zoom, 6f / zoom), 0f)
            }
            for (s in page.strokes) {
                if (s.id in selectedStrokeIds && s.points.isNotEmpty()) {
                    val minX = s.points.minOf { it.x } - 8f
                    val minY = s.points.minOf { it.y } - 8f
                    val maxX = s.points.maxOf { it.x } + 8f
                    val maxY = s.points.maxOf { it.y } + 8f
                    canvas.drawRect(minX, minY, maxX, maxY, selPaint)
                }
            }
        }

        // Live stroke in progress
        if (isDrawingStroke && activeStrokePoints.isNotEmpty()) {
            val isHl = activeTool == ToolKind.MARKER || activeTool == ToolKind.HIGHLIGHT
            val live = StrokeItem(
                points = activeStrokePoints,
                color = penColor,
                width = if (isHl) maxOf(penWidth, 16f) else penWidth,
                alpha = if (activeTool == ToolKind.HIGHLIGHT) penAlpha.coerceAtMost(0.55f) else penAlpha,
                style = if (isHl) PenStyle.MARKER else penStyle,
                isHighlighter = isHl,
                chiselTip = activeTool == ToolKind.MARKER && markerChiselTip
            )
            UbzRepository.drawStroke(canvas, live, strokePaint)
        }

        // Live shape preview
        activeShape?.let { UbzRepository.drawShape(canvas, it) }

        // Selection marquee (rectangle or lasso)
        selectionRect?.let { r ->
            val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x283B82F6; style = Paint.Style.FILL }
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF3B82F6.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2f / zoom
                pathEffect = DashPathEffect(floatArrayOf(8f / zoom, 6f / zoom), 0f)
            }
            val norm = RectF(minOf(r.left, r.right), minOf(r.top, r.bottom), maxOf(r.left, r.right), maxOf(r.top, r.bottom))
            canvas.drawRect(norm, box)
            canvas.drawRect(norm, border)
        }
        if (lassoPoints.size >= 2) {
            val lp = Path().apply {
                moveTo(lassoPoints[0].x, lassoPoints[0].y)
                for (i in 1 until lassoPoints.size) lineTo(lassoPoints[i].x, lassoPoints[i].y)
            }
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF3B82F6.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2.5f / zoom
                pathEffect = DashPathEffect(floatArrayOf(10f / zoom, 6f / zoom), 0f)
            }
            canvas.drawPath(lp, border)
        }

        // Laser pointer (Trail / Point / Follow + Standard / White burn / Rainbow)
        if (laserPoints.isNotEmpty()) {
            val maxA = (laserAlpha.coerceIn(0.1f, 1f) * 255).roundToInt()
            val w = (laserWidth.coerceIn(1f, 64f)) / zoom
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = w
                strokeCap = Paint.Cap.ROUND
            }
            if (laserMode != org.masterboard.nativeapp.model.LaserMode.POINT) {
                for (i in 1 until laserPoints.size) {
                    val frac = i.toFloat() / laserPoints.size
                    lp.color = if (laserEffect == org.masterboard.nativeapp.model.LaserEffect.RAINBOW) {
                        Color.HSVToColor(floatArrayOf((i * 18f) % 360f, 1f, 1f))
                    } else laserColor
                    lp.alpha = (maxA * frac).roundToInt().coerceIn(20, 255)
                    canvas.drawLine(laserPoints[i - 1].x, laserPoints[i - 1].y, laserPoints[i].x, laserPoints[i].y, lp)
                    if (laserEffect == org.masterboard.nativeapp.model.LaserEffect.WHITE_BURN) {
                        val core = Paint(lp).apply { color = Color.WHITE; strokeWidth = w * 0.4f }
                        canvas.drawLine(laserPoints[i - 1].x, laserPoints[i - 1].y, laserPoints[i].x, laserPoints[i].y, core)
                    }
                }
            }
            val tip = laserPoints.last()
            lp.style = Paint.Style.FILL
            lp.color = laserColor
            lp.alpha = maxA
            canvas.drawCircle(tip.x, tip.y, (w * 1.4f).coerceAtLeast(8f / zoom), lp)
            if (laserEffect == org.masterboard.nativeapp.model.LaserEffect.WHITE_BURN) {
                lp.color = Color.WHITE
                canvas.drawCircle(tip.x, tip.y, (w * 0.65f).coerceAtLeast(4f / zoom), lp)
            }
        }

        // Measure overlay (lines + draggable vertices)
        if (measurePoints.isNotEmpty()) {
            val mLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF59E0B.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3.5f / zoom
            }
            val mVertex = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFEF4444.toInt()
                style = Paint.Style.FILL
            }
            for (i in 0 until measurePoints.size - 1) {
                canvas.drawLine(measurePoints[i].x, measurePoints[i].y, measurePoints[i + 1].x, measurePoints[i + 1].y, mLine)
            }
            if ((measureMode == MeasureMode.PERIMETER || measureMode == MeasureMode.AREA) && measurePoints.size >= 3) {
                canvas.drawLine(measurePoints.last().x, measurePoints.last().y, measurePoints.first().x, measurePoints.first().y, mLine)
            }
            for (p in measurePoints) {
                canvas.drawCircle(p.x, p.y, 9f / zoom, mVertex)
            }
        }

        canvas.restore()

        // Canvas Rulers (pixels along top and left edges when enabled)
        if (showRulers) {
            val rulerBg = Paint().apply { color = 0xD820242B.toInt() }
            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFCBD5E1.toInt()
                strokeWidth = 1.5f
                textSize = 18f
            }
            canvas.drawRect(0f, 0f, width.toFloat(), 26f, rulerBg)
            canvas.drawRect(0f, 26f, 34f, height.toFloat(), rulerBg)
            var px = 0
            while (px <= page.width.toInt()) {
                val sx = px * zoom + panX
                if (sx in 34f..width.toFloat()) {
                    canvas.drawLine(sx, 14f, sx, 26f, tickPaint)
                    canvas.drawText(px.toString(), sx + 3f, 16f, tickPaint)
                }
                px += 200
            }
            var py = 0
            while (py <= page.height.toInt()) {
                val sy = py * zoom + panY
                if (sy in 26f..height.toFloat()) {
                    canvas.drawLine(22f, sy, 34f, sy, tickPaint)
                    canvas.drawText(py.toString(), 2f, sy + 6f, tickPaint)
                }
                py += 200
            }
        }

        // Spotlight / Magnifier drawn purely inside this View (never blocks top/side toolbars!)
        if (spotlightActive && pointerScreenX >= 0f && pointerScreenY >= 0f) {
            if (spotlightMode == SpotlightMode.SPOTLIGHT) {
                val shade = Path().apply {
                    addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
                    addCircle(pointerScreenX, pointerScreenY, spotlightRadiusPx, Path.Direction.CCW)
                }
                overlayPaint.style = Paint.Style.FILL
                val alphaByte = (spotlightDarkness.coerceIn(0.1f, 0.95f) * 255).roundToInt()
                overlayPaint.color = Color.argb(alphaByte, 0, 0, 0)
                canvas.drawPath(shade, overlayPaint)
            } else {
                val lens = Path().apply {
                    addCircle(pointerScreenX, pointerScreenY, spotlightRadiusPx, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(lens)
                canvas.drawColor(outerBg)
                val magZoom = zoom * magnifierZoom.coerceIn(1.5f, 6.0f)
                val pageCenter = screenToPage(pointerScreenX, pointerScreenY)
                canvas.translate(pointerScreenX - pageCenter.x * magZoom, pointerScreenY - pageCenter.y * magZoom)
                canvas.scale(magZoom, magZoom)
                overlayPaint.color = page.backgroundColor
                canvas.drawRect(pageRect, overlayPaint)
                pdfBitmap?.let { canvas.drawBitmap(it, null, pageRect, null) }
                    ?: UbzRepository.drawPageBackground(canvas, page, magZoom)
                UbzRepository.drawPageContent(canvas, page, showComments)
                canvas.restore()

                val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 4f
                }
                canvas.drawCircle(pointerScreenX, pointerScreenY, spotlightRadiusPx, ring)
            }
        }
    }

    fun renderPageBitmap(): Bitmap {
        val w = page.width.roundToInt().coerceIn(400, 3840)
        val h = page.height.roundToInt().coerceIn(400, 3840)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(page.backgroundColor)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        pdfBitmap?.let { c.drawBitmap(it, null, rect, null) }
            ?: UbzRepository.drawPageBackground(c, page, 1f)
        UbzRepository.drawPageContent(c, page, showComments)
        return bmp
    }

    fun setZoomPercent(percent: Float) {
        val target = (percent / 100f).coerceIn(0.15f, 6.0f)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val factor = target / zoom
        panX = cx - (cx - panX) * factor
        panY = cy - (cy - panY) * factor
        zoom = target
        onTransformChanged?.invoke(zoom, panX, panY)
        invalidate()
    }

    fun zoomIn() = setZoomPercent((zoom * 100f) * 1.15f)
    fun zoomOut() = setZoomPercent((zoom * 100f) / 1.15f)
}

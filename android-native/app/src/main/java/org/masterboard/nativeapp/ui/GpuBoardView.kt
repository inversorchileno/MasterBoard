package org.masterboard.nativeapp.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlendMode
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
internal fun textBounds(item:org.masterboard.nativeapp.model.TextItem): RectF {
    val font=item.fontSizeSp*1.4f
    val p=Paint().apply {
        textSize=font
        typeface=android.graphics.Typeface.create(if(item.fontFamily=="Sans") "sans-serif" else item.fontFamily.lowercase(),(if(item.bold) 1 else 0)+(if(item.italic) 2 else 0))
    }
    org.masterboard.nativeapp.data.tableGrid(item, p)?.let { return it }
    val rows=item.text.lines()
    return RectF(item.x,item.y-font,item.x+rows.maxOf { p.measureText(it) }.coerceAtLeast(font),
        item.y+(rows.size-1)*font*1.25f+p.descent())
}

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
        set(value) { if(field!=value) { erasePoint=null;previewText=null;grabbedText=null;readRect=null;stampEditor.cancel() };field=value }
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
    var laserWaitSec: Float = 1.0f
    var laserFadeSec: Float = 1.5f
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
    var darkCanvasMode: Boolean = false
        set(value) { field = value; invalidate() }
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
            if (value && (pointerScreenX < 0f || pointerScreenY < 0f) && width > 0 && height > 0) {
                pointerScreenX = width * 0.5f
                pointerScreenY = height * 0.5f
            }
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
    private val stampEditor = StampEditor(resources.displayMetrics.density)
    var commitStamp: ((org.masterboard.nativeapp.model.StampItem) -> Unit)? = null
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
    var onNote: ((org.masterboard.nativeapp.model.NoteItem) -> Unit)? = null
    var onComment: ((org.masterboard.nativeapp.model.CommentItem) -> Unit)? = null
    private var tapStart = PointF()
    internal var onDropContent: ((PointF, String?, WebImage?) -> Unit)? = null
    override fun onDragEvent(event: android.view.DragEvent): Boolean {
        if (canvasLocked) return false
        when (event.action) {
            android.view.DragEvent.ACTION_DRAG_STARTED ->
                return event.localState is WebImage || event.clipDescription?.hasMimeType("text/*") == true
            android.view.DragEvent.ACTION_DROP -> {
                activateAt(event.x,event.y)
                val image = event.localState as? WebImage
                val text = event.clipData?.getItemAt(0)?.text?.toString()
                onDropContent?.invoke(screenToPage(event.x,event.y),text,image)
            }
        }
        return true
    }

    private val media = mutableMapOf<String, android.graphics.drawable.Drawable>()
    override fun verifyDrawable(who: android.graphics.drawable.Drawable) =
        media.containsValue(who) || super.verifyDrawable(who)

    private fun releaseMedia() {
        media.values.forEach { (it as? android.graphics.drawable.Animatable)?.stop(); it.callback = null }
        media.clear()
    }

    override fun onDetachedFromWindow() {
        releaseMedia()
        super.onDetachedFromWindow()
    }

    private fun drawMedia(canvas: Canvas, stamp: org.masterboard.nativeapp.model.StampItem): Boolean {
        val path = stamp.imagePath ?: return false
        if (!java.io.File(path).name.startsWith("drop_") && !java.io.File(path).name.startsWith("custom_stamp_")) return false
        val drawable = media.getOrPut(path) {
            runCatching {
                android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(java.io.File(path))) { decoder, info, _ ->
                    decoder.setTargetSampleSize(maxOf(1,maxOf(info.size.width,info.size.height)/1024))
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull() ?: return false
        }
        drawable.callback = this
        if (drawable is android.graphics.drawable.AnimatedImageDrawable && !drawable.isRunning) {
            drawable.repeatCount = android.graphics.drawable.AnimatedImageDrawable.REPEAT_INFINITE
            drawable.start()
        }
        val w = 90f*stamp.size
        val h = w*drawable.intrinsicHeight/drawable.intrinsicWidth.coerceAtLeast(1)
        drawable.setBounds((stamp.x-w).toInt(),(stamp.y-h).toInt(),(stamp.x+w).toInt(),(stamp.y+h).toInt())
        drawable.draw(canvas)
        return true
    }

    var onTapForNote: ((Float, Float) -> Unit)? = null
    var onTapForStamp: ((Float, Float) -> Unit)? = null
    var onTapForEmoji: ((Float, Float) -> Unit)? = null
    var onTapForComment: ((Float, Float) -> Unit)? = null
    var onTapForAudio: ((Float, Float) -> Unit)? = null
    var onTapForAttachment: ((Float, Float) -> Unit)? = null
    var onAudio: ((org.masterboard.nativeapp.model.AudioMarkItem) -> Unit)? = null
    var commitText:((org.masterboard.nativeapp.model.TextItem)->Unit)?=null
    private var grabbedText:org.masterboard.nativeapp.model.TextItem?=null
    private var previewText:org.masterboard.nativeapp.model.TextItem?=null
    private var resizeText=false
    var onSelectionChanged: ((Set<String>) -> Unit)? = null
    var onTransformChanged: ((Float, Float, Float) -> Unit)? = null
    var onMeasureCalibrated: ((Float) -> Unit)? = null
    var onMeasureResultChanged: ((String?) -> Unit)? = null

    private data class LaserTrail(
        val points: MutableList<PointF>,
        val color: Int,
        val width: Float,
        val alpha: Float,
        val mode: org.masterboard.nativeapp.model.LaserMode,
        val effect: org.masterboard.nativeapp.model.LaserEffect,
        val waitMs: Long,
        val fadeMs: Long,
        var releasedAtMs: Long = 0L // 0 = still actively drawing
    )

    // Active drawing state
    private var activeStrokePoints = mutableListOf<StrokePoint>()
    private var isDrawingStroke = false
    private var activeShape: ShapeItem? = null
    private val laserTrails = mutableListOf<LaserTrail>()
    private var activeLaserTrail: LaserTrail? = null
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
    private val darkCanvasPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        blendMode = BlendMode.DIFFERENCE
    }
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
        if (paired && focusPage in frames.indices) {
            val first = focusPage / 2 * 2
            val group = RectF(frames[first])
            frames.getOrNull(first+1)?.let { group.union(it) }
            val origin = frameOrigin(focusPage)
            zoom = minOf((width-2*margin)/group.width(), (height-2*margin)/group.height()).coerceIn(.2f,2f)
            setTransform(zoom,width/2f - (group.centerX()-origin.x)*zoom,height/2f - (group.centerY()-origin.y)*zoom)
            onTransformChanged?.invoke(zoom,panX,panY)
            return
        }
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

    var pages = emptyList<BoardPage>()
    var frames = emptyList<RectF>()
    var paired = false
    var focusPage = 0
    var pdfNeighbors = emptyMap<Int, Bitmap>()
    var onFocusPage: ((Int,Float,Float) -> Unit)? = null
    var onVisiblePages: ((List<Int>) -> Unit)? = null
    private var visible = emptyList<Int>()

    private fun frameOrigin(index: Int): PointF {
        val rect = frames[index]
        val p = pages[index]
        return PointF(rect.centerX()-p.width/2, rect.centerY()-p.height/2)
    }

    private fun activateAt(x: Float, y: Float) {
        if (focusPage !in frames.indices) return
        val from = frameOrigin(focusPage)
        val idx = frames.indexOfFirst { it.contains((x-panX)/zoom+from.x,(y-panY)/zoom+from.y) }
        if (idx < 0 || idx == focusPage) return
        val to = frameOrigin(idx)
        panX += (to.x-from.x)*zoom
        panY += (to.y-from.y)*zoom
        focusPage = idx
        page = pages[idx]
        pdfLines = emptyList()
        pdfBitmap = pdfNeighbors[idx]
        onFocusPage?.invoke(idx,panX,panY)
    }

    private fun drawNeighbors(canvas: Canvas) {
        if (focusPage !in frames.indices) return
        val from = frameOrigin(focusPage)
        val indices = mutableListOf<Int>()
        frames.forEachIndexed { i, rect ->
            if (i == focusPage || (rect.right-from.x)*zoom+panX < 0 ||
                (rect.bottom-from.y)*zoom+panY < 0 || (rect.left-from.x)*zoom+panX > width ||
                (rect.top-from.y)*zoom+panY > height) return@forEachIndexed
            val p = pages[i]
            if (p.pdfPageIndex != null) indices.add(i)
            val origin = frameOrigin(i)
            canvas.save()
            canvas.translate(origin.x-from.x,origin.y-from.y)
            canvas.rotate(p.rotationDeg.toFloat(),p.width/2,p.height/2)
            val r = RectF(0f,0f,p.width,p.height)
            canvas.clipRect(r)
            overlayPaint.color = p.backgroundColor
            canvas.drawRect(r,overlayPaint)
            pdfNeighbors[i]?.let { canvas.drawBitmap(it,null,r,null) }
                ?: UbzRepository.drawPageBackground(canvas,p,zoom)
            UbzRepository.drawPageContent(canvas,p,showComments)
            if (readingTone == ReadingTone.DARK || darkCanvasMode) canvas.drawRect(r,darkCanvasPaint)
            else if (readingTone == ReadingTone.SEPIA) {
                overlayPaint.color = 0x26D4A359
                canvas.drawRect(r,overlayPaint)
            }
            canvas.restore()
        }
        if (indices != visible) {
            visible = indices
            post { onVisiblePages?.invoke(indices) }
        }
    }

    fun screenToPage(sx: Float, sy: Float): PointF {
        val xy = floatArrayOf((sx-panX)/zoom,(sy-panY)/zoom)
        if (page.rotationDeg != 0) Matrix().apply {
            setRotate(-page.rotationDeg.toFloat(),page.width/2,page.height/2)
            mapPoints(xy)
        }
        return PointF(xy[0],xy[1])
    }

    fun pageToScreen(px: Float, py: Float): PointF {
        val xy = floatArrayOf(px,py)
        if (page.rotationDeg != 0) Matrix().apply {
            setRotate(page.rotationDeg.toFloat(),page.width/2,page.height/2)
            mapPoints(xy)
        }
        return PointF(xy[0]*zoom+panX,xy[1]*zoom+panY)
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if(activeTool==ToolKind.ERASER && eraserMode==org.masterboard.nativeapp.model.EraserMode.PARTIAL) {
            erasePoint=if(event.actionMasked==MotionEvent.ACTION_HOVER_EXIT) null else screenToPage(event.x,event.y)
            invalidate()
            return true
        }
        if (spotlightActive || activeTool == ToolKind.SPOTLIGHT) {
            pointerScreenX = event.x
            pointerScreenY = event.y
            invalidate()
            return true
        }
        return super.onHoverEvent(event)
    }

    var usePenPressure = true
    var highlightFitText = false
    private var erasing = false
    var pdfLines:List<org.masterboard.nativeapp.data.PdfLine> = emptyList()
    var voicePick:((RectF)->Unit)? = null
    private var readRect:RectF? = null
    private var erasePoint:PointF? = null
    var measureLabel:String? = null
    private fun underline(pt:PointF):Float {
        val line = pdfLines.map { it.bounds }.filter {
            pt.x in (it.left-40)..(it.right+40) && kotlin.math.abs(pt.y-it.centerY()) < it.height()*.95f
        }.minByOrNull { kotlin.math.abs(pt.y-it.centerY()) }
        val pad = maxOf(3f,penWidth)*.5f + 1f
        if(line!=null) return line.bottom + pad
        if(pdfBitmap!=null) {
            alignHighlight(pt,true)
            return highlightY + highlightWidth*.5f + pad
        }
        return pt.y
    }

    private var highlightY = 0f
    private var highlightWidth = 0f

    private fun alignHighlight(pt: PointF,force:Boolean=false) {
        highlightY = pt.y
        highlightWidth = penWidth.coerceIn(8f, 60f)
        val autoHeight = highlightFitText || force
        for (text in page.texts.asReversed()) {
            val size = text.fontSizeSp * 1.4f
            val row = ((pt.y - text.y + size * .8f) / (size * 1.25f)).toInt()
            val line = text.text.lines().getOrNull(row) ?: continue
            val center = text.y + row * size * 1.25f - size * .32f
            if (kotlin.math.abs(center - pt.y) <= size * .65f &&
                pt.x in (text.x-size)..(text.x + size + Paint().apply { textSize = size }.measureText(line))) {
                if (autoHeight) highlightWidth = size * 1.05f
                highlightY = center
                return
            }
        }
        val line = pdfLines.asSequence().map { it.bounds }.filter {
            pt.x in (it.left - 32f)..(it.right + 32f) && abs(pt.y - it.centerY()) < it.height()
        }.minByOrNull { abs(pt.y - it.centerY()) }
        if (line != null) {
            highlightY = line.centerY()
            if (autoHeight) highlightWidth = line.height() * 1.08f
            return
        }
        val bmp = pdfBitmap ?: return
        val scale = bmp.height / page.height
        val x = (pt.x * bmp.width / page.width).toInt().coerceIn(0, bmp.width-1)
        val y = (pt.y * scale).toInt().coerceIn(0, bmp.height-1)
        fun ink(row: Int) = row in 0 until bmp.height &&
            (maxOf(0,x-40)..minOf(bmp.width-1,x+120) step 2).any { Color.luminance(bmp.getPixel(it,row)) < .45f }
        val seed = (0..16).firstNotNullOfOrNull { d ->
            when { ink(y+d) -> y+d; ink(y-d) -> y-d; else -> null }
        } ?: return
        var top = seed
        var bottom = seed
        while (top > seed-80 && ink(top-1)) top--
        while (bottom < seed+80 && ink(bottom+1)) bottom++
        if (bottom-top in 2..78) {
            highlightY = (top+bottom) / (2f*scale)
            if (autoHeight) highlightWidth = (bottom-top+3) / scale
        }
    }

    private fun currentStroke(): StrokeItem {
        val straight = activeTool == ToolKind.HIGHLIGHT
        val marker = straight || activeTool == ToolKind.MARKER
        return StrokeItem(points = activeStrokePoints.toList(), color = penColor,
            width = if (straight) highlightWidth else if (marker) maxOf(penWidth,16f) else penWidth,
            alpha = if (straight) penAlpha.coerceAtMost(.45f) else penAlpha,
            style = if (marker) PenStyle.MARKER else penStyle, isHighlighter = marker,
            textHighlight = straight, chiselTip = straight || (marker && markerChiselTip))
    }

    var searchMarks: List<RectF> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    fun revealSearchResult(box: RectF) {
        val point = pageToScreen(box.centerX(), box.centerY())
        setTransform(zoom, panX + width/2f - point.x, panY + height/2f - point.y)
        onTransformChanged?.invoke(zoom, panX, panY)
    }

    var onPaneTouch: (() -> Unit)? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) onPaneTouch?.invoke()
        val toolType = event.getToolType(0)
        val isStylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            erasing = false
            tapStart = PointF(event.x,event.y)
            activateAt(event.x,event.y)
        }
        val buttons = MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY
        if (isStylus && (toolType == MotionEvent.TOOL_TYPE_ERASER || event.buttonState and buttons != 0)) {
            erasing = true
            isDrawingStroke = false
            activeStrokePoints.clear()
            activeShape = null
            isPanning = false
        }
        if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL) {
            erasePoint=null
            invalidate()
        }
        val isEraserTip = isStylus && erasing
        if (!isStylus) scaleDetector.onTouchEvent(event)
        fun pressure(raw: Float) = if (usePenPressure && isStylus) raw.coerceIn(.12f,1f) else .5f
        fun point(p: PointF, raw: Float) = if (activeTool == ToolKind.HIGHLIGHT)
            StrokePoint(p.x, highlightY, .5f) else StrokePoint(p.x,p.y,pressure(raw))
        pointerScreenX = event.x
        pointerScreenY = event.y

        if (spotlightActive) {
            invalidate()
        }

        if (isEraserTip || event.pointerCount > 1 || isScaling || canvasLocked) stampEditor.cancel()
        if (!isStylus && (event.pointerCount >= 2 || isScaling)) {
            isDrawingStroke = false
            activeStrokePoints.clear()
            activeShape = null
            if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount >= 2) {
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

        if (!isEraserTip && activeTool == ToolKind.MEASURE && measureMode != MeasureMode.NONE) {
            return handleMeasureTouch(event)
        }

        val shouldPan = activeTool == ToolKind.HAND ||
            (penOnly && !isStylus && activeTool != ToolKind.LASER && activeTool != ToolKind.SPOTLIGHT)

        if (!isEraserTip && !canvasLocked && !shouldPan &&
            (activeTool == ToolKind.STAMP || activeTool == ToolKind.SELECTOR) &&
            stampEditor.touch(event.actionMasked, screenToPage(event.x,event.y), zoom,
                page.stamps, selectedStrokeIds, activeTool == ToolKind.STAMP && stampRemoveMode,
                { onSelectionChanged?.invoke(it) }, { commitStamp?.invoke(it) }, { onRemoveStampId?.invoke(it) })) {
            invalidate()
            return true
        }

        if (!isEraserTip && !canvasLocked && event.actionMasked == MotionEvent.ACTION_UP &&
            kotlin.math.hypot(event.x-tapStart.x,event.y-tapStart.y) <= android.view.ViewConfiguration.get(context).scaledTouchSlop) {
            val p = screenToPage(event.x,event.y)
            val browse = activeTool == ToolKind.HAND || activeTool == ToolKind.SELECTOR
            if(browse || activeTool==ToolKind.SOUND) {
                page.audios.lastOrNull { p.x in it.x..(it.x+170f) && p.y in it.y..(it.y+44f) }?.let {
                    isPanning=false;selectionRect=null;grabbedText=null;previewText=null;onAudio?.invoke(it);return true
                }
            }
            if (browse || activeTool == ToolKind.NOTE) {
                page.notes.lastOrNull { p.x in it.x-6f..it.x+48f && p.y in it.y-6f..it.y+48f }?.let {
                    isPanning = false; selectionRect = null; onNote?.invoke(it); return true
                }
            }
            if (showComments && (browse || activeTool == ToolKind.COMMENT)) {
                page.comments.lastOrNull { kotlin.math.hypot(it.x-p.x,it.y-p.y) < 28f }?.let {
                    isPanning = false; selectionRect = null; onComment?.invoke(it); return true
                }
            }
        }
        if (!isEraserTip && shouldPan) {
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
                    if (event.actionMasked == MotionEvent.ACTION_UP) activateAt(width/2f,height/2f)
                }
            }
            return true
        }

        // Laser pointer works even when canvas is locked, with real Wait + Fade timers
        if (!isEraserTip && activeTool == ToolKind.LASER) {
            val pt = screenToPage(event.x, event.y)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val trail = LaserTrail(
                        points = mutableListOf(PointF(pt.x, pt.y)),
                        color = laserColor,
                        width = laserWidth,
                        alpha = laserAlpha,
                        mode = laserMode,
                        effect = laserEffect,
                        waitMs = (laserWaitSec * 1000f).toLong().coerceAtLeast(0L),
                        fadeMs = (laserFadeSec * 1000f).toLong().coerceAtLeast(100L),
                        releasedAtMs = 0L
                    )
                    activeLaserTrail = trail
                    laserTrails.add(trail)
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    val trail = activeLaserTrail
                    if (trail != null) {
                        if (trail.mode == org.masterboard.nativeapp.model.LaserMode.POINT) {
                            trail.points.clear()
                            trail.points.add(PointF(pt.x, pt.y))
                        } else {
                            for (h in 0 until event.historySize) {
                                val hp = screenToPage(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                                trail.points.add(PointF(hp.x, hp.y))
                            }
                            trail.points.add(PointF(pt.x, pt.y))
                            if (trail.mode == org.masterboard.nativeapp.model.LaserMode.FOLLOW && trail.points.size > 28) {
                                while (trail.points.size > 28) trail.points.removeAt(0)
                            }
                        }
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    activeLaserTrail?.releasedAtMs = android.os.SystemClock.uptimeMillis()
                    activeLaserTrail = null
                    postInvalidateOnAnimation()
                }
            }
            return true
        }

        if (!isEraserTip && activeTool == ToolKind.SPOTLIGHT) {
            invalidate()
            return true
        }

        if (canvasLocked) {
            return true
        }

        val effectiveTool = if (isEraserTip) ToolKind.ERASER else activeTool
        val pt = screenToPage(event.x, event.y)

        if(effectiveTool==ToolKind.VOICE && voicePick!=null) {
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN -> readRect=RectF(pt.x,pt.y,pt.x,pt.y)
                MotionEvent.ACTION_MOVE -> readRect?.apply { right=pt.x; bottom=pt.y }
                MotionEvent.ACTION_UP -> { readRect?.let { it.sort(); voicePick?.invoke(it) }; readRect=null }
                MotionEvent.ACTION_CANCEL -> readRect=null
            }
            invalidate()
            return true
        }
        when (effectiveTool) {
            ToolKind.PEN, ToolKind.MARKER, ToolKind.HIGHLIGHT -> {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activeStrokePoints.clear()
                        if (effectiveTool == ToolKind.HIGHLIGHT) alignHighlight(pt)
                        activeStrokePoints.add(point(pt,event.pressure))
                        isDrawingStroke = true
                        invalidate()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (isDrawingStroke) {
                            for (h in 0 until event.historySize) {
                                val hp = screenToPage(event.getHistoricalX(0, h), event.getHistoricalY(0, h))
                                activeStrokePoints.add(point(hp,event.getHistoricalPressure(0,h)))
                            }
                            activeStrokePoints.add(point(pt,event.pressure))
                            invalidate()
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDrawingStroke && activeStrokePoints.isNotEmpty()) {
                            if (effectiveTool == ToolKind.HIGHLIGHT) {
                                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                                    activeStrokePoints.clear()
                                    isDrawingStroke = false
                                    invalidate()
                                    return true
                                }
                                activeStrokePoints.add(point(pt, event.pressure))
                            }
                            val recognized = if (effectiveTool == ToolKind.PEN && recognizeShapes) {
                                tryRecognizeShape(activeStrokePoints)
                            } else null

                            if (recognized != null) {
                                onShapeCommitted?.invoke(recognized)
                            } else {
                                val stroke = currentStroke()
                                onStrokeCommitted?.invoke(stroke)
                            }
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
                    if (eraserMode==org.masterboard.nativeapp.model.EraserMode.PARTIAL) {
                        erasePoint=pt
                        invalidate()
                    }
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
                        val y=if(effectiveTool==ToolKind.UNDERLINE) underline(pt) else pt.y
                        activeShape = ShapeItem(
                            kind = kind,
                            startX = pt.x,
                            startY = y,
                            endX = pt.x,
                            endY = y,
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
                        if(effectiveTool==ToolKind.UNDERLINE) activeShape=activeShape?.copy(endX=pt.x)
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
                    if (!stampRemoveMode) onTapForStamp?.invoke(pt.x, pt.y)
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
                if(event.actionMasked==MotionEvent.ACTION_DOWN) {
                    val handle=page.texts.lastOrNull { t ->
                        val box=textBounds(t)
                        t.id in selectedStrokeIds && kotlin.math.hypot(pt.x-box.right,pt.y-box.bottom)<34/zoom
                    }
                    resizeText=handle!=null
                    grabbedText=handle ?: page.texts.lastOrNull { textBounds(it).contains(pt.x,pt.y) }
                    grabbedText?.let { onSelectionChanged?.invoke(setOf(it.id)) }
                }
                grabbedText?.let { original ->
                    val start=screenToPage(tapStart.x,tapStart.y)
                    when(event.actionMasked) {
                        MotionEvent.ACTION_MOVE -> {
                            val box=textBounds(original)
                            val ratio=kotlin.math.hypot(pt.x-box.left,pt.y-box.top)/kotlin.math.hypot(box.width(),box.height())
                            val size=(original.fontSizeSp*ratio).coerceIn(4f,400f)
                            previewText=if(resizeText) original.copy(fontSizeSp=size,y=box.top+size*1.4f)
                                else original.copy(x=original.x+pt.x-start.x,y=original.y+pt.y-start.y)
                        }
                        MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL -> {
                            if(event.actionMasked==MotionEvent.ACTION_UP) previewText?.let { commitText?.invoke(it) }
                            grabbedText=null
                            previewText=null
                        }
                    }
                    invalidate()
                    return true
                }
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
                                onSelectionChanged?.invoke(hits+page.texts.filter { RectF.intersects(bounds,textBounds(it)) }.map { it.id })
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
                            onSelectionChanged?.invoke(selected+page.texts.filter { RectF.intersects(norm,textBounds(it)) }.map { it.id })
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
                        grabbedMeasureVertex=measurePoints.lastIndex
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

    private fun tryRecognizeShape(pts: List<StrokePoint>): ShapeItem? {
        if (pts.size < 6) return null
        val first = pts.first()
        val last = pts.last()
        val directDist = hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble())
        var pathLen = 0.0
        for (i in 1 until pts.size) {
            pathLen += hypot((pts[i].x - pts[i - 1].x).toDouble(), (pts[i].y - pts[i - 1].y).toDouble())
        }
        if (pathLen < 24.0) return null

        // Nearly straight line
        if (directDist / pathLen > 0.92) {
            return ShapeItem(
                kind = ShapeKind.LINE,
                startX = first.x, startY = first.y, endX = last.x, endY = last.y,
                strokeColor = penColor, strokeWidth = penWidth, alpha = penAlpha
            )
        }

        // Closed loop -> Ellipse or Rectangle
        val minX = pts.minOf { it.x }
        val maxX = pts.maxOf { it.x }
        val minY = pts.minOf { it.y }
        val maxY = pts.maxOf { it.y }
        val w = (maxX - minX).coerceAtLeast(1f)
        val h = (maxY - minY).coerceAtLeast(1f)
        val diag = hypot(w.toDouble(), h.toDouble())
        if (directDist < diag * 0.25 && diag > 36.0) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = w * 0.5f
            val ry = h * 0.5f
            val avgErr = pts.map {
                val dx = (it.x - cx) / rx
                val dy = (it.y - cy) / ry
                abs(hypot(dx.toDouble(), dy.toDouble()) - 1.0)
            }.average()
            val kind = if (avgErr < 0.22) ShapeKind.ELLIPSE else ShapeKind.RECTANGLE
            return ShapeItem(
                kind = kind,
                startX = minX, startY = minY, endX = maxX, endY = maxY,
                strokeColor = penColor, strokeWidth = penWidth, alpha = penAlpha
            )
        }
        return null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // CRITICAL: Clip strictly to this View's bounds and use drawRect (NEVER canvas.drawColor!)
        // so the top menu bar, tabs bar, and tool options bar above this view are NEVER painted over!
        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())

        val outerBg = when (readingTone) {
            ReadingTone.SEPIA -> 0xFFEDE2CC.toInt()
            ReadingTone.DARK -> 0xFF101318.toInt()
            ReadingTone.NORMAL -> 0xFF282E38.toInt()
        }
        overlayPaint.style = Paint.Style.FILL
        overlayPaint.color = outerBg
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), overlayPaint)

        canvas.save()
        canvas.translate(panX, panY)
        canvas.scale(zoom, zoom)
        if (media.keys.any { key -> page.stamps.none { it.imagePath == key } }) releaseMedia()
        drawNeighbors(canvas)
        if (page.rotationDeg != 0) {
            canvas.rotate(page.rotationDeg.toFloat(), page.width * 0.5f, page.height * 0.5f)
        }

        // Page sheet
        pageRect.set(0f, 0f, page.width, page.height)
        overlayPaint.style = Paint.Style.FILL
        overlayPaint.color = when (readingTone) {
            ReadingTone.SEPIA -> 0xFFF7EEDB.toInt()
            ReadingTone.DARK, ReadingTone.NORMAL -> page.backgroundColor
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
        val textPage=previewText?.let { item -> page.copy(texts=page.texts.map { if(it.id==item.id) item else it }) } ?: page
        val visiblePage = stampEditor.preview?.let { item ->
            textPage.copy(stamps = textPage.stamps.map { if (it.id == item.id) item else it })
        } ?: textPage
        UbzRepository.drawPageContent(canvas, visiblePage, showComments, ::drawMedia)
        if (searchMarks.isNotEmpty()) {
            val mark = Paint(Paint.ANTI_ALIAS_FLAG)
            for (box in searchMarks) {
                mark.color = Color.argb(110,255,214,0)
                mark.style = Paint.Style.FILL
                canvas.drawRect(box, mark)
                mark.color = Color.rgb(255,140,0)
                mark.style = Paint.Style.STROKE
                canvas.drawRect(box, mark)
            }
        }
        if(activeTool==ToolKind.SELECTOR) visiblePage.texts.filter { it.id in selectedStrokeIds }.forEach {
            val rect=textBounds(it)
            val border=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0xff2385ff.toInt();style=Paint.Style.STROKE;strokeWidth=3f/zoom }
            canvas.drawRect(rect,border)
            border.style=Paint.Style.FILL
            canvas.drawCircle(rect.right,rect.bottom,13f/zoom,border)
        }

        erasePoint?.takeIf { eraserMode==org.masterboard.nativeapp.model.EraserMode.PARTIAL }?.let {
            val ring=Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE; strokeWidth=4f/zoom; color=Color.WHITE }
            val radius=maxOf(penWidth*3f,18f)/zoom
            canvas.drawCircle(it.x,it.y,radius,ring)
            ring.color=Color.DKGRAY
            ring.strokeWidth=2f/zoom
            canvas.drawCircle(it.x,it.y,radius,ring)
        }
        readRect?.let { canvas.drawRect(it,Paint().apply {color=0x553b82f6}) }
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
            val live = currentStroke()
            UbzRepository.drawStroke(canvas, live, strokePaint)
        }

        // Live shape preview
        activeShape?.let { UbzRepository.drawShape(canvas, it) }

        // Invert only the rendered page, before drawing interaction overlays.
        val invertPage = readingTone == ReadingTone.DARK ||
            (readingTone == ReadingTone.NORMAL && darkCanvasMode)
        if (invertPage) canvas.drawRect(pageRect, darkCanvasPaint)

        if (!canvasLocked && (activeTool == ToolKind.STAMP || activeTool == ToolKind.SELECTOR)) {
            visiblePage.stamps.filter { it.id in selectedStrokeIds }.forEach { stampEditor.draw(canvas,it,zoom) }
        }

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

        // Smooth continuous Laser trails with real Wait + Fade animation (NO dots!)
        if (laserTrails.isNotEmpty()) {
            val now = android.os.SystemClock.uptimeMillis()
            var needsNextFrame = false
            val iter = laserTrails.iterator()
            while (iter.hasNext()) {
                val trail = iter.next()
                val fadeFactor = if (trail.releasedAtMs == 0L) {
                    1f
                } else {
                    val elapsed = now - trail.releasedAtMs
                    if (elapsed < trail.waitMs) {
                        needsNextFrame = true
                        1f
                    } else {
                        val fadeElapsed = elapsed - trail.waitMs
                        if (fadeElapsed >= trail.fadeMs) {
                            iter.remove()
                            continue
                        }
                        needsNextFrame = true
                        (1f - fadeElapsed.toFloat() / trail.fadeMs.toFloat()).coerceIn(0f, 1f)
                    }
                }

                if (trail.points.isEmpty()) continue
                val maxA = (trail.alpha.coerceIn(0.1f, 1f) * fadeFactor * 255f).roundToInt().coerceIn(0, 255)
                val w = (trail.width.coerceIn(1f, 64f)) / zoom

                if (trail.mode != org.masterboard.nativeapp.model.LaserMode.POINT && trail.points.size >= 2) {
                    // Build ONE smooth continuous quadratic Path (eliminates all segment-junction dots!)
                    val smoothPath = Path().apply {
                        moveTo(trail.points[0].x, trail.points[0].y)
                        for (i in 1 until trail.points.size) {
                            val prev = trail.points[i - 1]
                            val cur = trail.points[i]
                            quadTo(prev.x, prev.y, (prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
                        }
                        lineTo(trail.points.last().x, trail.points.last().y)
                    }

                    val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = w * 1.9f
                        color = trail.color
                        alpha = (maxA * 0.35f).roundToInt()
                    }
                    val mainLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                        strokeWidth = w
                        color = trail.color
                        alpha = maxA
                    }
                    if (trail.effect == org.masterboard.nativeapp.model.LaserEffect.RAINBOW) {
                        val firstPt = trail.points.first()
                        val lastPt = trail.points.last()
                        val dx = if (abs(lastPt.x - firstPt.x) < 1f) 100f else lastPt.x - firstPt.x
                        val dy = if (abs(lastPt.y - firstPt.y) < 1f) 100f else lastPt.y - firstPt.y
                        mainLine.shader = android.graphics.LinearGradient(
                            firstPt.x, firstPt.y, firstPt.x + dx, firstPt.y + dy,
                            intArrayOf(0xFFFF2828.toInt(), 0xFFFF9A1F.toInt(), 0xFFFFEE1F.toInt(), 0xFF2BFF2B.toInt(), 0xFF2F54FF.toInt(), 0xFF9A46F0.toInt()),
                            null, android.graphics.Shader.TileMode.MIRROR
                        )
                    } else {
                        canvas.drawPath(smoothPath, outerGlow)
                    }
                    canvas.drawPath(smoothPath, mainLine)

                    if (trail.effect == org.masterboard.nativeapp.model.LaserEffect.WHITE_BURN) {
                        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                            strokeWidth = w * 0.42f
                            color = Color.WHITE
                            alpha = maxA
                        }
                        canvas.drawPath(smoothPath, core)
                    }
                }

                // Glowing tip dot (only while actively drawing OR in Point mode)
                if (trail.releasedAtMs == 0L || trail.mode == org.masterboard.nativeapp.model.LaserMode.POINT) {
                    val tip = trail.points.last()
                    val tipGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = trail.color
                        alpha = (maxA * 0.45f).roundToInt()
                    }
                    val tipCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = if (trail.effect == org.masterboard.nativeapp.model.LaserEffect.WHITE_BURN) Color.WHITE else trail.color
                        alpha = maxA
                    }
                    canvas.drawCircle(tip.x, tip.y, (w * 1.6f).coerceAtLeast(10f / zoom), tipGlow)
                    canvas.drawCircle(tip.x, tip.y, (w * 0.85f).coerceAtLeast(5f / zoom), tipCore)
                }
            }
            if (needsNextFrame) postInvalidateOnAnimation()
        }

        // Measure overlay (lines + draggable vertices)
        if (measurePoints.isNotEmpty()) {
            if (measureMode == MeasureMode.AREA && measurePoints.size >= 3) {
                val area = Path()
                measurePoints.forEachIndexed { i,p -> if (i == 0) area.moveTo(p.x,p.y) else area.lineTo(p.x,p.y) }
                area.close()
                canvas.drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(77,245,158,11) })
            }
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
            val end=measurePoints.last()
            val mid=measureMode==MeasureMode.CALIBRATE || measureMode==MeasureMode.DISTANCE
            val x=if(mid) (measurePoints.first().x+end.x)/2 else end.x
            val y=if(mid) (measurePoints.first().y+end.y)/2 else end.y
            val unit=mapOf("cm" to "centímetro","mm" to "milímetro","km" to "kilómetro","m" to "metro")[measureUnit]
            val label=if(measureMode==MeasureMode.CALIBRATE) "Dibuja 1 $unit" else measureLabel
            if(label!=null) {
                val p=Paint(Paint.ANTI_ALIAS_FLAG).apply {textSize=32f/zoom;textAlign=Paint.Align.CENTER;color=Color.WHITE;style=Paint.Style.STROKE;strokeWidth=6f/zoom}
                canvas.drawText(label,x,y-22f/zoom,p)
                p.style=Paint.Style.FILL
                p.color=Color.BLACK
                canvas.drawText(label,x,y-22f/zoom,p)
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

        // Spotlight / Magnifier drawn purely inside this View (defaults to center immediately when turned on!)
        if (spotlightActive && width > 0 && height > 0) {
            val sx = if (pointerScreenX >= 0f) pointerScreenX else width * 0.5f
            val sy = if (pointerScreenY >= 0f) pointerScreenY else height * 0.5f

            if (spotlightMode == SpotlightMode.SPOTLIGHT) {
                val shade = Path().apply {
                    addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
                    addCircle(sx, sy, spotlightRadiusPx, Path.Direction.CCW)
                }
                overlayPaint.style = Paint.Style.FILL
                val alphaByte = (spotlightDarkness.coerceIn(0.1f, 0.95f) * 255).roundToInt()
                overlayPaint.color = Color.argb(alphaByte, 0, 0, 0)
                canvas.drawPath(shade, overlayPaint)
            } else {
                val lens = Path().apply { addCircle(sx, sy, spotlightRadiusPx, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(lens)
                overlayPaint.style = Paint.Style.FILL
                overlayPaint.color = outerBg
                canvas.drawRect(sx - spotlightRadiusPx, sy - spotlightRadiusPx, sx + spotlightRadiusPx, sy + spotlightRadiusPx, overlayPaint)

                val magFactor = magnifierZoom.coerceIn(1.5f, 6.0f)
                val magZoom = zoom * magFactor
                val pageCenter = screenToPage(sx, sy)
                canvas.translate(sx - pageCenter.x * magZoom, sy - pageCenter.y * magZoom)
                canvas.scale(magZoom, magZoom)
                if (page.rotationDeg != 0) {
                    canvas.rotate(page.rotationDeg.toFloat(), page.width * 0.5f, page.height * 0.5f)
                }
                overlayPaint.color = page.backgroundColor
                canvas.drawRect(pageRect, overlayPaint)
                pdfBitmap?.let { canvas.drawBitmap(it, null, pageRect, null) }
                    ?: UbzRepository.drawPageBackground(canvas, page, magZoom)
                val visiblePage=previewText?.let { item -> page.copy(texts=page.texts.map { if(it.id==item.id) item else it }) } ?: page
        UbzRepository.drawPageContent(canvas, visiblePage, showComments, ::drawMedia)
        if(activeTool==ToolKind.SELECTOR) visiblePage.texts.filter { it.id in selectedStrokeIds }.forEach {
            val rect=textBounds(it)
            val border=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0xff2385ff.toInt();style=Paint.Style.STROKE;strokeWidth=3f/zoom }
            canvas.drawRect(rect,border)
            border.style=Paint.Style.FILL
            canvas.drawCircle(rect.right,rect.bottom,13f/zoom,border)
        }
                if (invertPage) canvas.drawRect(pageRect, darkCanvasPaint)
                canvas.restore()

                val outerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt(); style = Paint.Style.STROKE; strokeWidth = 7f }
                val innerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3.5f }
                canvas.drawCircle(sx, sy, spotlightRadiusPx, outerRing)
                canvas.drawCircle(sx, sy, spotlightRadiusPx, innerRing)

                // Crisp zoom badge at bottom of magnifier lens
                val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xDD20242B.toInt() }
                val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; isFakeBoldText = true; textAlign = Paint.Align.CENTER }
                val by = sy + spotlightRadiusPx - 14f
                canvas.drawRoundRect(sx - 44f, by - 22f, sx + 44f, by + 12f, 12f, 12f, badgeBg)
                canvas.drawText("${(magFactor * 100f).roundToInt()}%", sx, by + 3f, badgeTxt)
            }
        }

        canvas.restore() // end view clipRect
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

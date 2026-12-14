package org.masterboard.nativeapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import org.masterboard.nativeapp.data.UbzRepository
import org.masterboard.nativeapp.model.*
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.masterboard.nativeapp.model.BorderEdgeStyle
import org.masterboard.nativeapp.model.DashStyle
import org.masterboard.nativeapp.model.EraserMode
import org.masterboard.nativeapp.model.LaserEffect
import org.masterboard.nativeapp.model.LaserMode
import org.masterboard.nativeapp.model.LineEnding
import org.masterboard.nativeapp.model.PenStyle
import org.masterboard.nativeapp.model.SelectorMode
import org.masterboard.nativeapp.model.ShapeKind
import kotlin.math.cos
import kotlin.math.sin

private fun Color.darker(factor: Float = 0.72f): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha
)

/**
 * Exact 1-to-1 port of penStyleIcon() from Master Board's UBToolOptionsWidgets.cpp (lines 1030-1122).
 * Draws all 5 distinct upright pens (Ballpoint, Fountain, Calligraphy, Pencil, Marker) tinted to ink color.
 */
@Composable
fun OriginalPenStyleIcon(color: Color, style: PenStyle, sizeDp: Dp = 32.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val ink = if (color == Color.Transparent) Color(0xFFFF5468) else color
        val body = Color(0xFF5F646C)
        val dark = Color(0xFF3D4148)
        val outline = Color(0xFF1C1D20)
        val stroke = Stroke(width = 0.8f)

        // Map original 34x34 coordinate space to canvas size, rotated 90° so tip points straight UP
        val unit = size.minDimension / 34f
        translate(left = size.width * 0.5f, top = size.height * 0.5f) {
            rotate(degrees = 90f, pivot = Offset.Zero) {
                scale(scaleX = 0.76f * unit, scaleY = 1.35f * unit, pivot = Offset.Zero) {
                    fun poly(fill: Color, pts: List<Offset>) {
                        val p = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                            close()
                        }
                        drawPath(p, color = fill)
                        drawPath(p, color = outline, style = stroke)
                    }

                    when (style) {
                        PenStyle.FOUNTAIN -> {
                            // Fountain pen: dark body, color band, metal nib with slit & breather hole
                            drawRoundRect(dark, Offset(-6f, -4.5f), Size(28f, 9f), CornerRadius(2f, 2f))
                            drawRoundRect(outline, Offset(-6f, -4.5f), Size(28f, 9f), CornerRadius(2f, 2f), style = stroke)
                            drawRect(ink, Offset(-6f, -4.5f), Size(3f, 9f))
                            poly(Color(0xFFE3E7EC), listOf(Offset(-6f, -4f), Offset(-20f, 0f), Offset(-6f, 4f)))
                            drawLine(outline, Offset(-17f, 0f), Offset(-9f, 0f), strokeWidth = 0.8f)
                            drawCircle(ink, radius = 1.1f, center = Offset(-9.5f, 0f))
                        }
                        PenStyle.CALLIGRAPHY -> {
                            // Calligraphy pen: colored body, grey ferrule, darker flat chisel brush tip
                            drawRoundRect(ink, Offset(-4f, -4f), Size(26f, 8f), CornerRadius(2f, 2f))
                            drawRoundRect(outline, Offset(-4f, -4f), Size(26f, 8f), CornerRadius(2f, 2f), style = stroke)
                            poly(body, listOf(Offset(-4f, -4.5f), Offset(-9f, -3.5f), Offset(-9f, 3.5f), Offset(-4f, 4.5f)))
                            poly(ink.darker(0.8f), listOf(Offset(-9f, -3.5f), Offset(-20f, -1.5f), Offset(-20f, 1.5f), Offset(-9f, 3.5f)))
                        }
                        PenStyle.PENCIL -> {
                            // Wooden pencil: colored hex body with center line, pink eraser, beige wood cone, graphite tip
                            drawRect(ink, Offset(-6f, -4f), Size(26f, 8f))
                            drawRect(outline, Offset(-6f, -4f), Size(26f, 8f), style = stroke)
                            drawLine(ink.darker(0.65f), Offset(-6f, 0f), Offset(20f, 0f), strokeWidth = 0.8f)
                            drawRoundRect(Color(0xFFF2A7B8), Offset(20f, -4f), Size(4f, 8f), CornerRadius(1.5f, 1.5f))
                            poly(Color(0xFFE8C58A), listOf(Offset(-6f, -4f), Offset(-17f, -1.2f), Offset(-17f, 1.2f), Offset(-6f, 4f)))
                            poly(Color(0xFF3B3B3B), listOf(Offset(-17f, -1.2f), Offset(-20f, 0f), Offset(-17f, 1.2f)))
                        }
                        PenStyle.MARKER -> {
                            // Felt marker: thick grey body, cap & base rings, grey neck, wide rounded felt tip
                            drawRoundRect(body, Offset(-8f, -5.5f), Size(30f, 11f), CornerRadius(2.5f, 2.5f))
                            drawRoundRect(outline, Offset(-8f, -5.5f), Size(30f, 11f), CornerRadius(2.5f, 2.5f), style = stroke)
                            drawRect(ink, Offset(-8f, -5.5f), Size(4f, 11f))
                            drawRect(ink, Offset(16f, -5.5f), Size(6f, 11f))
                            poly(Color(0xFF8D929A), listOf(Offset(-8f, -4.5f), Offset(-13f, -3.5f), Offset(-13f, 3.5f), Offset(-8f, 4.5f)))
                            drawRoundRect(ink, Offset(-19f, -3f), Size(7f, 6f), CornerRadius(2.5f, 2.5f))
                            drawRoundRect(outline, Offset(-19f, -3f), Size(7f, 6f), CornerRadius(2.5f, 2.5f), style = stroke)
                        }
                        PenStyle.BALLPOINT -> {
                            // Ballpoint pen: grey body, colored bands, cone, and ink ballpoint tip
                            drawRoundRect(body, Offset(-8f, -4f), Size(30f, 8f), CornerRadius(2f, 2f))
                            drawRoundRect(outline, Offset(-8f, -4f), Size(30f, 8f), CornerRadius(2f, 2f), style = stroke)
                            drawRect(ink, Offset(-8f, -4f), Size(4f, 8f))
                            drawRect(ink, Offset(18f, -4f), Size(2f, 8f))
                            poly(Color(0xFF9AA0A8), listOf(Offset(-8f, -4f), Offset(-18f, -1f), Offset(-18f, 1f), Offset(-8f, 4f)))
                            drawCircle(ink, radius = 1.6f, center = Offset(-19f, 0f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact visual outline icon for all 20 Master Board shapes (matching UBShapeChoice).
 */
@Composable
fun ShapeOutlineIcon(kind: ShapeKind, modifier: Modifier = Modifier.size(18.dp), tint: Color = Color(0xFFE8E8E8)) {
    Canvas(modifier = modifier) {
        val pad = size.minDimension * 0.14f
        val l = pad
        val t = pad
        val r = size.width - pad
        val b = size.height - pad
        val w = r - l
        val h = b - t
        val cx = (l + r) * 0.5f
        val cy = (t + b) * 0.5f
        val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path()

        fun regPoly(sides: Int, startDeg: Double = -90.0) {
            for (i in 0 until sides) {
                val rad = Math.toRadians(startDeg + 360.0 * i / sides)
                val x = cx + w * 0.5f * cos(rad).toFloat()
                val y = cy + h * 0.5f * sin(rad).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }

        fun star(pts: Int) {
            for (i in 0 until pts * 2) {
                val rad = Math.toRadians(-90.0 + 180.0 * i / pts)
                val radScale = if (i % 2 == 0) 0.5f else 0.22f
                val x = cx + w * radScale * cos(rad).toFloat()
                val y = cy + h * radScale * sin(rad).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
        }

        when (kind) {
            ShapeKind.LINE -> { p.moveTo(l, b); p.lineTo(r, t) }
            ShapeKind.POLYLINE -> { p.moveTo(l, b); p.lineTo(l + w * 0.35f, t + h * 0.25f); p.lineTo(l + w * 0.65f, b - h * 0.2f); p.lineTo(r, t) }
            ShapeKind.ELLIPSE -> p.addOval(Rect(l, t, r, b))
            ShapeKind.RECTANGLE -> p.addRect(Rect(l, t, r, b))
            ShapeKind.PARALLELOGRAM -> { p.moveTo(l + w * 0.22f, t); p.lineTo(r, t); p.lineTo(r - w * 0.22f, b); p.lineTo(l, b); p.close() }
            ShapeKind.TRIANGLE -> { p.moveTo(cx, t); p.lineTo(r, b); p.lineTo(l, b); p.close() }
            ShapeKind.RIGHT_TRIANGLE -> { p.moveTo(l, t); p.lineTo(r, b); p.lineTo(l, b); p.close() }
            ShapeKind.DIAMOND -> { p.moveTo(cx, t); p.lineTo(r, cy); p.lineTo(cx, b); p.lineTo(l, cy); p.close() }
            ShapeKind.PENTAGON -> regPoly(5)
            ShapeKind.HEXAGON -> regPoly(6, 0.0)
            ShapeKind.ARROW_RIGHT -> {
                p.moveTo(l, t + h * 0.3f); p.lineTo(l + w * 0.55f, t + h * 0.3f); p.lineTo(l + w * 0.55f, t)
                p.lineTo(r, cy); p.lineTo(l + w * 0.55f, b); p.lineTo(l + w * 0.55f, b - h * 0.3f); p.lineTo(l, b - h * 0.3f); p.close()
            }
            ShapeKind.ARROW_LEFT -> {
                p.moveTo(r, t + h * 0.3f); p.lineTo(l + w * 0.45f, t + h * 0.3f); p.lineTo(l + w * 0.45f, t)
                p.lineTo(l, cy); p.lineTo(l + w * 0.45f, b); p.lineTo(l + w * 0.45f, b - h * 0.3f); p.lineTo(r, b - h * 0.3f); p.close()
            }
            ShapeKind.ARROW_UP -> {
                p.moveTo(l + w * 0.3f, b); p.lineTo(l + w * 0.3f, t + h * 0.45f); p.lineTo(l, t + h * 0.45f)
                p.lineTo(cx, t); p.lineTo(r, t + h * 0.45f); p.lineTo(r - w * 0.3f, t + h * 0.45f); p.lineTo(r - w * 0.3f, b); p.close()
            }
            ShapeKind.ARROW_DOWN -> {
                p.moveTo(l + w * 0.3f, t); p.lineTo(l + w * 0.3f, b - h * 0.45f); p.lineTo(l, b - h * 0.45f)
                p.lineTo(cx, b); p.lineTo(r, b - h * 0.45f); p.lineTo(r - w * 0.3f, b - h * 0.45f); p.lineTo(r - w * 0.3f, t); p.close()
            }
            ShapeKind.STAR_4 -> star(4)
            ShapeKind.STAR_5 -> star(5)
            ShapeKind.STAR_6 -> star(6)
            ShapeKind.CALLOUT_RECT -> {
                val bb = t + h * 0.72f
                p.addRect(Rect(l, t, r, bb))
                p.moveTo(l + w * 0.25f, bb); p.lineTo(l + w * 0.15f, b); p.lineTo(l + w * 0.45f, bb)
            }
            ShapeKind.CALLOUT_OVAL -> {
                val bb = t + h * 0.72f
                p.addOval(Rect(l, t, r, bb))
                p.moveTo(l + w * 0.25f, bb); p.lineTo(l + w * 0.15f, b); p.lineTo(l + w * 0.45f, bb)
            }
            ShapeKind.CLOUD -> {
                p.addOval(Rect(l, cy - h * 0.1f, l + w * 0.45f, b))
                p.addOval(Rect(l + w * 0.22f, t, r - w * 0.22f, b - h * 0.15f))
                p.addOval(Rect(r - w * 0.45f, cy - h * 0.1f, r, b))
            }
        }
        drawPath(p, color = tint, style = stroke)
    }
}

@Composable
fun DashStyleIcon(style: DashStyle, modifier: Modifier = Modifier.size(width = 30.dp, height = 14.dp)) {
    Canvas(modifier = modifier) {
        val y = size.height * 0.5f
        val effect = when (style) {
            DashStyle.SOLID -> null
            DashStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2f, 5f), 0f)
            DashStyle.SHORT_DASH -> PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
            DashStyle.LONG_DASH -> PathEffect.dashPathEffect(floatArrayOf(13f, 6f), 0f)
            DashStyle.DASH_DOT -> PathEffect.dashPathEffect(floatArrayOf(10f, 4f, 2f, 4f), 0f)
        }
        drawLine(Color(0xFFE8E8E8), Offset(2f, y), Offset(size.width - 2f, y), strokeWidth = 2.5f, cap = StrokeCap.Round, pathEffect = effect)
    }
}

@Composable
fun LineEndingIcon(ending: LineEnding, isStart: Boolean, modifier: Modifier = Modifier.size(width = 28.dp, height = 16.dp)) {
    Canvas(modifier = modifier) {
        val y = size.height * 0.5f
        val tipX = if (isStart) 6f else size.width - 6f
        val tailX = if (isStart) size.width - 3f else 3f
        val dir = if (isStart) 1f else -1f
        drawLine(Color(0xFFE8E8E8), Offset(tailX, y), Offset(tipX, y), strokeWidth = 2.2f, cap = StrokeCap.Round)
        when (ending) {
            LineEnding.NONE -> Unit
            LineEnding.OPEN_ARROW -> {
                drawLine(Color(0xFFE8E8E8), Offset(tipX, y), Offset(tipX + dir * 6f, y - 5f), strokeWidth = 2f, cap = StrokeCap.Round)
                drawLine(Color(0xFFE8E8E8), Offset(tipX, y), Offset(tipX + dir * 6f, y + 5f), strokeWidth = 2f, cap = StrokeCap.Round)
            }
            LineEnding.CLOSED_ARROW -> {
                val p = Path().apply {
                    moveTo(tipX, y); lineTo(tipX + dir * 8f, y - 5f); lineTo(tipX + dir * 8f, y + 5f); close()
                }
                drawPath(p, Color(0xFFE8E8E8))
            }
            LineEnding.CIRCLE -> drawCircle(Color(0xFFE8E8E8), radius = 4f, center = Offset(tipX, y))
            LineEnding.SQUARE -> drawRect(Color(0xFFE8E8E8), topLeft = Offset(tipX - 4f, y - 4f), size = Size(8f, 8f))
            LineEnding.DIAMOND -> {
                val p = Path().apply {
                    moveTo(tipX, y - 5f); lineTo(tipX + 5f, y); lineTo(tipX, y + 5f); lineTo(tipX - 5f, y); close()
                }
                drawPath(p, Color(0xFFE8E8E8))
            }
        }
    }
}

@Composable
fun BorderEdgeIcon(style: BorderEdgeStyle, modifier: Modifier = Modifier.size(width = 26.dp, height = 16.dp)) {
    Canvas(modifier = modifier) {
        val effect = if (style == BorderEdgeStyle.CLOUD) PathEffect.dashPathEffect(floatArrayOf(6f, 3f), 0f) else null
        drawRect(Color(0xFFE8E8E8), topLeft = Offset(3f, 3f), size = Size(size.width - 6f, size.height - 6f), style = Stroke(width = 2f, pathEffect = effect))
    }
}

@Composable
fun EraserModeIcon(mode: EraserMode, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val y = size.height * 0.5f
        if (mode == EraserMode.WHOLE) {
            drawLine(Color(0xFFF87171), Offset(3f, y), Offset(size.width - 3f, y), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(5f, 4f), Offset(size.width - 5f, size.height - 4f), strokeWidth = 2f)
        } else {
            drawLine(Color(0xFFE8E8E8), Offset(2f, y), Offset(size.width * 0.35f, y), strokeWidth = 3f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFF87171), radius = 4f, center = Offset(size.width * 0.5f, y), style = Stroke(1.8f))
            drawLine(Color(0xFFE8E8E8), Offset(size.width * 0.65f, y), Offset(size.width - 2f, y), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun LaserModeIcon(mode: LaserMode, color: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        when (mode) {
            LaserMode.TRAIL -> {
                val p = Path().apply { moveTo(3f, size.height - 4f); quadraticTo(size.width * 0.4f, 4f, size.width - 3f, 6f) }
                drawPath(p, color, style = Stroke(3f, cap = StrokeCap.Round))
            }
            LaserMode.POINT -> {
                drawCircle(color.copy(alpha = 0.4f), radius = 7f, center = center)
                drawCircle(color, radius = 3.5f, center = center)
            }
            LaserMode.FOLLOW -> {
                drawLine(color.copy(alpha = 0.4f), Offset(3f, size.height - 4f), Offset(size.width - 6f, 6f), strokeWidth = 2.5f, cap = StrokeCap.Round)
                drawCircle(color, radius = 4f, center = Offset(size.width - 5f, 5f))
            }
        }
    }
}

@Composable
fun LaserEffectIcon(effect: LaserEffect, color: Color, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier = modifier) {
        val y = size.height * 0.5f
        when (effect) {
            LaserEffect.STANDARD -> drawLine(color, Offset(2f, y), Offset(size.width - 2f, y), strokeWidth = 4f, cap = StrokeCap.Round)
            LaserEffect.WHITE_BURN -> {
                drawLine(color, Offset(2f, y), Offset(size.width - 2f, y), strokeWidth = 6f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(2f, y), Offset(size.width - 2f, y), strokeWidth = 2.2f, cap = StrokeCap.Round)
            }
            LaserEffect.RAINBOW -> {
                val brush = Brush.horizontalGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta))
                drawLine(brush, Offset(2f, y), Offset(size.width - 2f, y), strokeWidth = 4.5f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SelectorModeIcon(mode: SelectorMode, modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 3f), 0f)
        if (mode == SelectorMode.ARROW) {
            drawRect(Color(0xFFE8E8E8), Offset(2f, 2f), Size(size.width - 4f, size.height - 4f), style = Stroke(1.8f, pathEffect = dash))
        } else {
            drawOval(Color(0xFFE8E8E8), Offset(2f, 3f), Size(size.width - 4f, size.height - 6f), style = Stroke(1.8f, pathEffect = dash))
        }
    }
}

@Composable
fun FlowIcon(flow: PageFlow) {
    Canvas(Modifier.size(48.dp,28.dp)) {
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.clipRect(0f,0f,size.width,size.height)
        canvas.scale(size.width/48f,size.height/28f)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun sheet(x:Float,y:Float,w:Float,h:Float,active:Boolean=false) {
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = if (active) 0xFFF59E5B.toInt() else 0xFFCBD5E1.toInt()
            canvas.drawRoundRect(x,y,x+w,y+h,2f,2f,paint)
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 1.6f
            paint.color = 0xFF4B5563.toInt()
            canvas.drawRoundRect(x,y,x+w,y+h,2f,2f,paint)
        }
        val pair = flow == PageFlow.HORIZONTAL_PAIRS || flow == PageFlow.VERTICAL_PAIRS
        for (x in if (pair) listOf(13f,24f) else listOf(18.5f)) {
            sheet(x,7.5f,11f,13f,true)
            if (flow == PageFlow.VERTICAL || flow == PageFlow.VERTICAL_PAIRS) {
                sheet(x,-5f,11f,8f)
                sheet(x,24.5f,11f,8f)
            }
        }
        if (flow == PageFlow.HORIZONTAL || flow == PageFlow.HORIZONTAL_PAIRS) {
            sheet(if (pair) -6f else -4f,7.5f,9f,13f)
            sheet(if (pair) 45f else 43f,7.5f,9f,13f)
        }
        canvas.restore()
    }
}

@Composable
fun SheetPreview(page: BoardPage, stamp: Boolean = false) {
    Canvas(Modifier.size(if (stamp) 104.dp else 68.dp, if (stamp) 46.dp else 38.dp)) {
        drawRect(Color.White)
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.clipRect(0f,0f,size.width,size.height)
        val zoom = size.width / page.width
        canvas.scale(zoom,size.height/page.height)
        if (stamp) UbzRepository.drawPageContent(canvas,page)
        else UbzRepository.drawPageBackground(canvas,page,zoom)
        canvas.restore()
    }
}

@Composable
fun StampPreview(label: String, color: Int) {
    val pen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 30f
        isFakeBoldText = true
    }
    val width = pen.measureText(label) + 42f
    // Fit the rotated outline and its baseline, including the longest labels.
    val angle = Math.toRadians(8.0)
    val c = kotlin.math.cos(angle).toFloat()
    val s = kotlin.math.sin(angle).toFloat()
    val scale = minOf(99f / (width*c + 60f*s), 42f / (width*s + 60f*c))
    val item = StampItem(x=52f+13f*s*scale, y=23f+13f*c*scale, label=label,
        color=color, size=scale, rotation=-8f)
    SheetPreview(BoardPage(width=104f,height=46f, stamps=listOf(item)), true)
}

// Same ink footprint, nib and barrel as UBOptionIcon on desktop.
@Composable
internal fun MarkerTipPreview(round: Boolean) {
    Canvas(Modifier.size(48.dp,28.dp)) {
        val canvas = drawContext.canvas.nativeCanvas
        val pen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.scale(size.width/50f,size.height/28f)
        pen.color = 0xd9e6d23a.toInt()
        if (round) canvas.drawRoundRect(3f,9f,33f,19f,5f,5f,pen)
        else canvas.drawPath(android.graphics.Path().apply {
            moveTo(5f,7f); lineTo(31f,7f); lineTo(27f,21f); lineTo(1f,21f); close()
        },pen)
        canvas.translate(if (round) 36f else 33f,14f)
        canvas.rotate(-35f)
        val nib = android.graphics.Path().apply {
            if (round) addRoundRect(-3f,-3.5f,5f,3.5f,3.5f,3.5f,android.graphics.Path.Direction.CW)
            else { moveTo(-3f,-1f); lineTo(4f,-4f); lineTo(4f,4f); lineTo(-3f,4f); close() }
        }
        pen.strokeWidth=.8f
        for (outline in listOf(false,true)) {
            pen.style = if (outline) android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
            pen.color = if (outline) 0xff3a3a3a.toInt() else 0xff9a9a9a.toInt()
            canvas.drawPath(nib,pen)
            if (!outline) pen.color=0xffd9c32c.toInt()
            canvas.drawRect(4f,-4.5f,16f,4.5f,pen)
        }
        canvas.restore()
    }
}

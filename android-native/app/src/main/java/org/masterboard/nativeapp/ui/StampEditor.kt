package org.masterboard.nativeapp.ui

import android.graphics.*
import android.view.MotionEvent
import org.masterboard.nativeapp.model.StampItem
import kotlin.math.*

/** All touch coordinates are page coordinates. Only the handles have a fixed screen size. */
internal class StampEditor(private val density: Float) {
    private enum class Action { MOVE, SCALE, ROTATE, DELETE }
    private var action = Action.MOVE
    private var original: StampItem? = null
    private var start = PointF()
    private val ratios = mutableMapOf<String, Float>()
    var preview: StampItem? = null
        private set

    private fun bounds(stamp: StampItem, padding: Float = 0f): RectF {
        val path = stamp.imagePath
        if (path != null) {
            val ratio = ratios.getOrPut(path) {
                val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, info)
                info.outHeight.coerceAtLeast(1).toFloat() / info.outWidth.coerceAtLeast(1)
            }
            val w = stamp.size * 90f + padding
            val h = stamp.size * 90f * ratio + padding
            return RectF(-w, -h, w, h)
        }
        val size = stamp.size
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 30f * size; isFakeBoldText = true }
        val w = ink.measureText(stamp.label) / 2 + 21f * size + padding
        return RectF(-w, -43f * size - padding, w, 17f * size + padding)
    }

    private fun local(st: StampItem, p: PointF): PointF {
        val radians = Math.toRadians(-st.rotation.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        return PointF((p.x-st.x)*c - (p.y-st.y)*s, (p.x-st.x)*s + (p.y-st.y)*c)
    }

    private fun frame(st: StampItem, unit: Float) = bounds(st, 6f*unit).apply {
        inset(min(0f, (width()-60f*unit)/2), min(0f, (height()-54f*unit)/2))
    }

    private fun handle(st: StampItem, p: PointF, unit: Float): Action? {
        val q = local(st,p)
        val box = frame(st,unit)
        fun near(x: Float, y: Float) = hypot(q.x-x, q.y-y) <= 21f*unit
        return when {
            near(box.left, box.top) -> Action.DELETE
            near(box.right, box.top) -> Action.ROTATE
            near(box.right, box.bottom) -> Action.SCALE
            else -> null
        }
    }

    private fun angle(st: StampItem, p: PointF) = atan2(p.y-st.y, p.x-st.x)
    fun cancel() { original = null; preview = null }

    fun touch(event: Int, p: PointF, zoom: Float, stamps: List<StampItem>, selection: Set<String>,
              removeMode: Boolean, select: (Set<String>) -> Unit, edit: (StampItem) -> Unit,
              delete: (String) -> Unit): Boolean {
        val unit = density / zoom
        if (event == MotionEvent.ACTION_DOWN) {
            cancel()
            val chosen = stamps.lastOrNull { it.id in selection }
            val control = chosen?.let { handle(it, p, unit) }
            val hit = if (control != null) chosen else stamps.lastOrNull {
                val q = local(it, p)
                bounds(it, 4f*unit).contains(q.x, q.y)
            }
            if (hit == null) {
                if (chosen != null) select(emptySet())
                return false
            }
            original = hit
            start = p
            action = if (removeMode) Action.DELETE else control ?: Action.MOVE
            select(setOf(hit.id))
            return true
        }
        val st = original ?: return false
        if (event == MotionEvent.ACTION_CANCEL || stamps.none { it == st }) {
            cancel()
            return true
        }
        if (event == MotionEvent.ACTION_MOVE || event == MotionEvent.ACTION_UP) {
            val dx = p.x-start.x
            val dy = p.y-start.y
            if (hypot(dx,dy) >= 3f*unit || preview != null) {
                preview = when (action) {
                    Action.MOVE -> st.copy(x=st.x+dx, y=st.y+dy)
                    Action.SCALE -> {
                        val factor = hypot(p.x-st.x, p.y-st.y) / hypot(start.x-st.x, start.y-st.y).coerceAtLeast(unit)
                        st.copy(size=(factor*st.size).coerceIn(.2f,5f))
                    }
                    Action.ROTATE -> st.copy(rotation=(st.rotation +
                        Math.toDegrees((angle(st,p)-angle(st,start)).toDouble()).toFloat()) % 360f)
                    Action.DELETE -> null
                }
            }
            if (event == MotionEvent.ACTION_UP) {
                if (action == Action.DELETE && hypot(dx,dy) < 14f*unit) {
                    delete(st.id)
                    select(emptySet())
                } else preview?.takeIf { it != st }?.let(edit)
                cancel()
            }
        }
        return true
    }

    fun draw(canvas: Canvas, st: StampItem, zoom: Float) {
        val u = density / zoom
        val b = frame(st,u)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth=2f*u; strokeCap=Paint.Cap.ROUND }
        canvas.save()
        canvas.translate(st.x,st.y)
        canvas.rotate(st.rotation)
        pen.style=Paint.Style.STROKE
        pen.color=0xff1767cc.toInt()
        canvas.drawRect(b,pen)
        fun button(x: Float, y: Float, symbol: String, color: Int = 0xff1767cc.toInt()) {
            pen.style=Paint.Style.FILL
            pen.color=color
            canvas.drawCircle(x,y,14f*u,pen)
            pen.color=Color.WHITE
            pen.textAlign=Paint.Align.CENTER
            pen.textSize=20f*u
            canvas.drawText(symbol,x,y-(pen.ascent()+pen.descent())/2,pen)
        }
        button(b.left,b.top,"×",0xffba2834.toInt())
        button(b.right,b.top,"↻")
        button(b.right,b.bottom,"↘")
        canvas.restore()
    }
}

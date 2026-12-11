package org.masterboard.nativeapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.masterboard.nativeapp.model.PenStyle

/**
 * Upright vertical pen icons (as requested for Android tablet) so all 5 pens
 * fill the toolbar tile height clearly.
 */
@Composable
fun VerticalPenIcon(
    style: PenStyle,
    inkColor: Color,
    modifier: Modifier = Modifier.size(28.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val bodyW = w * 0.34f
        val bodyLeft = cx - bodyW * 0.5f

        when (style) {
            PenStyle.BALLPOINT -> {
                // Grey barrel + color band + pointed tip
                drawRoundRect(
                    color = Color(0xFF6B7280),
                    topLeft = Offset(bodyLeft, h * 0.32f),
                    size = Size(bodyW, h * 0.62f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRect(
                    color = inkColor,
                    topLeft = Offset(bodyLeft, h * 0.36f),
                    size = Size(bodyW, h * 0.14f)
                )
                val tip = Path().apply {
                    moveTo(bodyLeft, h * 0.32f)
                    lineTo(cx, h * 0.06f)
                    lineTo(bodyLeft + bodyW, h * 0.32f)
                    close()
                }
                drawPath(tip, color = Color(0xFFD1D5DB))
                drawCircle(color = inkColor, radius = w * 0.07f, center = Offset(cx, h * 0.08f))
            }

            PenStyle.FOUNTAIN -> {
                drawRoundRect(
                    color = Color(0xFF374151),
                    topLeft = Offset(bodyLeft, h * 0.38f),
                    size = Size(bodyW, h * 0.56f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRect(
                    color = inkColor,
                    topLeft = Offset(bodyLeft, h * 0.38f),
                    size = Size(bodyW, h * 0.10f)
                )
                val nib = Path().apply {
                    moveTo(bodyLeft, h * 0.38f)
                    lineTo(cx - bodyW * 0.35f, h * 0.22f)
                    lineTo(cx, h * 0.05f)
                    lineTo(cx + bodyW * 0.35f, h * 0.22f)
                    lineTo(bodyLeft + bodyW, h * 0.38f)
                    close()
                }
                drawPath(nib, color = Color(0xFFE5E7EB))
                drawLine(Color(0xFF1F2937), Offset(cx, h * 0.08f), Offset(cx, h * 0.26f), strokeWidth = 1.6f)
            }

            PenStyle.CALLIGRAPHY -> {
                drawRoundRect(
                    color = inkColor,
                    topLeft = Offset(bodyLeft, h * 0.30f),
                    size = Size(bodyW, h * 0.64f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                val chisel = Path().apply {
                    moveTo(bodyLeft, h * 0.30f)
                    lineTo(bodyLeft + bodyW * 0.15f, h * 0.12f)
                    lineTo(bodyLeft + bodyW * 0.9f, h * 0.05f)
                    lineTo(bodyLeft + bodyW, h * 0.30f)
                    close()
                }
                drawPath(chisel, color = Color(0xFF9CA3AF))
            }

            PenStyle.PENCIL -> {
                drawRect(
                    color = inkColor,
                    topLeft = Offset(bodyLeft, h * 0.30f),
                    size = Size(bodyW, h * 0.52f)
                )
                drawRoundRect(
                    color = Color(0xFFF4A6B8),
                    topLeft = Offset(bodyLeft, h * 0.82f),
                    size = Size(bodyW, h * 0.12f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                val wood = Path().apply {
                    moveTo(bodyLeft, h * 0.30f)
                    lineTo(cx, h * 0.06f)
                    lineTo(bodyLeft + bodyW, h * 0.30f)
                    close()
                }
                drawPath(wood, color = Color(0xFFE8C58A))
                val lead = Path().apply {
                    moveTo(cx - bodyW * 0.22f, h * 0.15f)
                    lineTo(cx, h * 0.06f)
                    lineTo(cx + bodyW * 0.22f, h * 0.15f)
                    close()
                }
                drawPath(lead, color = Color(0xFF1F2937))
            }

            PenStyle.MARKER -> {
                val wideW = w * 0.44f
                val wideL = cx - wideW * 0.5f
                drawRoundRect(
                    color = Color(0xFF6B7280),
                    topLeft = Offset(wideL, h * 0.30f),
                    size = Size(wideW, h * 0.64f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRect(
                    color = inkColor,
                    topLeft = Offset(wideL, h * 0.30f),
                    size = Size(wideW, h * 0.15f)
                )
                drawRoundRect(
                    color = inkColor,
                    topLeft = Offset(cx - wideW * 0.28f, h * 0.07f),
                    size = Size(wideW * 0.56f, h * 0.23f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

/**
 * Pen-only toggle icon: blue stylus when active, gray stylus with red diagonal slash when inactive.
 */
@Composable
fun PenOnlyStatusIcon(
    enabled: Boolean,
    sizeDp: Dp = 20.dp
) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val penColor = if (enabled) Color(0xFF60A5FA) else Color(0xFF9CA3AF)
        rotate(degrees = -45f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawRoundRect(
                color = penColor,
                topLeft = Offset(w * 0.18f, h * 0.38f),
                size = Size(w * 0.52f, h * 0.24f),
                cornerRadius = CornerRadius(3f, 3f)
            )
            val tip = Path().apply {
                moveTo(w * 0.70f, h * 0.38f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(w * 0.70f, h * 0.62f)
                close()
            }
            drawPath(tip, color = if (enabled) Color(0xFFE0F2FE) else Color(0xFFD1D5DB))
        }
        if (!enabled) {
            drawLine(
                color = Color(0xFFEF4444),
                start = Offset(w * 0.15f, h * 0.15f),
                end = Offset(w * 0.85f, h * 0.85f),
                strokeWidth = w * 0.13f,
                cap = StrokeCap.Round
            )
        }
    }
}

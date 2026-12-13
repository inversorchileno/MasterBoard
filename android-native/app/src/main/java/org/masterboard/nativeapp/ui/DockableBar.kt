package org.masterboard.nativeapp.ui

import androidx.compose.animation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import org.masterboard.nativeapp.model.*

@Composable
internal fun DockableBar(
    style: BarStyleConfig, alignment: Alignment, bottom: Boolean, hidden: Boolean,
    collapsed: Boolean, onCollapse: () -> Unit, onDock: (BarEdge) -> Unit,
    content: @Composable (Boolean) -> Unit
) {
    var touching by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(style, touching, collapsed) {
        if (style.autoHide && !collapsed && !touching) {
            delay(style.hideDelayMs.toLong())
            onCollapse()
        }
    }
    Box(Modifier.fillMaxSize().onGloballyPositioned { bounds = it.size }
        .padding(top = if (bottom || hidden) 80.dp else 152.dp,
            bottom = if (bottom && !hidden) 82.dp else 10.dp, start = 8.dp, end = 8.dp)) {
        Box(Modifier.align(alignment).offset { IntOffset(drag.x.toInt(), drag.y.toInt()) }
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(style.edge) {
                awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    val start = origin
                    touching = true
                    try {
                        val held = withTimeoutOrNull(1000L) {
                            do {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                            } while (change.pressed && (change.position - down.position).getDistance() < viewConfiguration.touchSlop)
                            true
                        } == null
                        if (held) {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.first()
                                val pos = origin + change.position
                                drag = pos - start - down.position
                                change.consume()
                                if (!change.pressed) {
                                    val distances = mapOf(BarEdge.LEFT to pos.x, BarEdge.TOP to pos.y,
                                        BarEdge.RIGHT to bounds.width - pos.x, BarEdge.BOTTOM to bounds.height - pos.y)
                                    if (drag.getDistance() > viewConfiguration.touchSlop) onDock(distances.minBy { it.value }.key)
                                    break
                                }
                            }
                        } else {
                            while (currentEvent.changes.any { it.pressed }) awaitPointerEvent()
                        }
                    } finally {
                        drag = Offset.Zero
                        touching = false
                    }
                }
            }) {
            val outside: (IntSize) -> IntOffset = {
                when (style.edge) {
                    BarEdge.LEFT -> IntOffset(-it.width,0)
                    BarEdge.RIGHT -> IntOffset(it.width,0)
                    BarEdge.TOP -> IntOffset(0,-it.height)
                    BarEdge.BOTTOM -> IntOffset(0,it.height)
                }
            }
            AnimatedContent(collapsed && style.autoHide, transitionSpec = {
                if (style.hideEffect == BarHideEffect.FADE) fadeIn() togetherWith fadeOut()
                else if (targetState) fadeIn() togetherWith slideOut(targetOffset = outside)
                else slideIn(initialOffset = outside) togetherWith fadeOut()
            }, label = "Barra") { state -> content(state) }
        }
    }
}

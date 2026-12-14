package org.masterboard.nativeapp.ui

import androidx.compose.animation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import org.masterboard.nativeapp.model.*

@Composable
internal fun DockableBar(
    style: BarStyleConfig, alignment: Alignment, bottom: Boolean, hidden: Boolean,
    collapsed: Boolean, endInset: Dp, onCollapse: () -> Unit, onDock: (BarEdge,Float,Float) -> Unit,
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
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().padding(end = endInset).clipToBounds()
        .padding(top = if (bottom || hidden) 80.dp else 152.dp,
            bottom = if (bottom && !hidden) 82.dp else 10.dp, start = 8.dp, end = 8.dp).onGloballyPositioned { bounds=it.size }) {
        Box(Modifier.align(if(style.anchorX>=0) Alignment.TopStart else alignment)
            .offset {
                val x=if(style.anchorX<0) 0f else (style.anchorX*bounds.width-barSize.width/2).coerceIn(0f,maxOf(0,bounds.width-barSize.width).toFloat())
                val y=if(style.anchorY<0) 0f else (style.anchorY*bounds.height-barSize.height/2).coerceIn(0f,maxOf(0,bounds.height-barSize.height).toFloat())
                IntOffset((x+drag.x).toInt(),(y+drag.y).toInt())
            }
            .onGloballyPositioned { origin = it.positionInParent(); barSize=it.size }
            .pointerInput(style.edge) {
                awaitEachGesture {
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    val start = origin
                    touching = true
                    try {
                        val held = withTimeoutOrNull(2000L) {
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
                                    if (drag.getDistance() > viewConfiguration.touchSlop) onDock(distances.minBy { it.value }.key,
                                        (pos.x/bounds.width).coerceIn(0f,1f),(pos.y/bounds.height).coerceIn(0f,1f))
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
                    BarEdge.LEFT -> IntOffset(-bounds.width,0)
                    BarEdge.RIGHT -> IntOffset(bounds.width,0)
                    BarEdge.TOP -> IntOffset(0,-bounds.height)
                    BarEdge.BOTTOM -> IntOffset(0,bounds.height)
                }
            }
            AnimatedContent(collapsed && style.autoHide,contentAlignment=alignment, transitionSpec = {
                val enter=androidx.compose.animation.core.tween<Float>(260,240)
                val exit=androidx.compose.animation.core.tween<Float>(240)
                val effect=when(style.hideEffect) {
                    BarHideEffect.FADE -> fadeIn(enter) togetherWith fadeOut(exit)
                    BarHideEffect.SHRINK -> scaleIn(enter) togetherWith scaleOut(exit)
                    BarHideEffect.SLIDE -> slideIn(androidx.compose.animation.core.tween(260,240),outside) togetherWith
                        slideOut(androidx.compose.animation.core.tween(240),outside)
                }
                effect.using(SizeTransform(clip=false) { _,_ -> androidx.compose.animation.core.snap(240) })
            }, label = "Barra") { state -> content(state) }
        }
    }
}

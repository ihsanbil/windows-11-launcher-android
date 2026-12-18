package com.bilhaqtech.win11launcher

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import android.view.PointerIcon as AndroidPointerIcon

/** The edges a resize grip moves. */
enum class ResizeEdge(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean) {
    LEFT(true, false, false, false),
    RIGHT(false, false, true, false),
    TOP(false, true, false, false),
    BOTTOM(false, false, false, true),
    TOP_LEFT(true, true, false, false),
    TOP_RIGHT(false, true, true, false),
    BOTTOM_LEFT(true, false, false, true),
    BOTTOM_RIGHT(false, false, true, true),
}

data class WindowBounds(val x: Dp, val y: Dp, val width: Dp, val height: Dp)

object WindowResize {
    val MIN_WIDTH = 320.dp
    val MIN_HEIGHT = 220.dp
    /** The grip reaches this far outside the window, and as far in. */
    val GRIP = 6.dp
    private val CORNER = 20.dp

    /**
     * Moves the dragged edges by [dx], [dy], keeping the window at least the minimum size, at most
     * [maxWidth] x [maxHeight], and its top edge on screen. The opposite edges stay put.
     */
    fun resize(b: WindowBounds, edge: ResizeEdge, dx: Dp, dy: Dp, maxWidth: Dp, maxHeight: Dp): WindowBounds {
        val minW = MIN_WIDTH.coerceAtMost(maxWidth)
        val minH = MIN_HEIGHT.coerceAtMost(maxHeight)
        var x = b.x
        var y = b.y
        var w = b.width
        var h = b.height
        if (edge.right) w = (w + dx).coerceIn(minW, maxWidth)
        if (edge.bottom) h = (h + dy).coerceIn(minH, maxHeight)
        if (edge.left) {
            val nw = (w - dx).coerceIn(minW, maxWidth)
            x += w - nw
            w = nw
        }
        if (edge.top) {
            // The top edge stops at the top of the screen
            val nh = (h - dy).coerceIn(minH, maxHeight).coerceAtMost(h + y.coerceAtLeast(0.dp))
            y += h - nh
            h = nh
        }
        return WindowBounds(x, y, w, h)
    }

    /** The window's size: the one the user gave it, or the default; never larger than the screen. */
    fun size(window: OpenWindow, screenWidth: Dp, screenHeight: Dp): DpSize {
        val default = defaultWindowSize(screenWidth, screenHeight, window.type)
        return DpSize(
            (window.widthDp ?: default.width).coerceAtMost(screenWidth),
            (window.heightDp ?: default.height).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight)
        )
    }

    private fun icon(edge: ResizeEdge) = PointerIcon(
        when (edge) {
            ResizeEdge.LEFT, ResizeEdge.RIGHT -> AndroidPointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW
            ResizeEdge.TOP, ResizeEdge.BOTTOM -> AndroidPointerIcon.TYPE_VERTICAL_DOUBLE_ARROW
            ResizeEdge.TOP_LEFT, ResizeEdge.BOTTOM_RIGHT -> AndroidPointerIcon.TYPE_TOP_LEFT_DIAGONAL_DOUBLE_ARROW
            ResizeEdge.TOP_RIGHT, ResizeEdge.BOTTOM_LEFT -> AndroidPointerIcon.TYPE_TOP_RIGHT_DIAGONAL_DOUBLE_ARROW
        }
    )

    /** Grips along a window's edges and corners, straddling its border; the mouse shows resize arrows. */
    @Composable
    fun BoxScope.Grips(onStart: () -> Unit, onResize: (ResizeEdge, Dp, Dp) -> Unit) {
        val start by rememberUpdatedState(onStart)
        val resize by rememberUpdatedState(onResize)
        val thick = GRIP * 2
        ResizeEdge.entries.forEach { edge ->
            val (alignment, shape) = when (edge) {
                ResizeEdge.LEFT -> Alignment.CenterStart to Modifier.width(thick).fillMaxHeight().padding(vertical = CORNER)
                ResizeEdge.RIGHT -> Alignment.CenterEnd to Modifier.width(thick).fillMaxHeight().padding(vertical = CORNER)
                ResizeEdge.TOP -> Alignment.TopCenter to Modifier.height(thick).fillMaxWidth().padding(horizontal = CORNER)
                ResizeEdge.BOTTOM -> Alignment.BottomCenter to Modifier.height(thick).fillMaxWidth().padding(horizontal = CORNER)
                ResizeEdge.TOP_LEFT -> Alignment.TopStart to Modifier.size(CORNER)
                ResizeEdge.TOP_RIGHT -> Alignment.TopEnd to Modifier.size(CORNER)
                ResizeEdge.BOTTOM_LEFT -> Alignment.BottomStart to Modifier.size(CORNER)
                ResizeEdge.BOTTOM_RIGHT -> Alignment.BottomEnd to Modifier.size(CORNER)
            }
            Box(
                Modifier
                    .align(alignment)
                    .then(shape)
                    .testTag("resize_${edge.name.lowercase()}")
                    .pointerHoverIcon(icon(edge))
                    .pointerInput(edge) {
                        detectDragGestures(onDragStart = { start() }) { change, amount ->
                            change.consume()
                            resize(edge, amount.x.toDp(), amount.y.toDp())
                        }
                    }
            )
        }
    }
}

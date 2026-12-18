package com.bilhaqtech.win11launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** A snapped window's place, as fractions of the desktop area above the taskbar. */
data class SnapRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun offset(areaW: Dp, areaH: Dp) = DpOffset(areaW * left, areaH * top)
    fun size(areaW: Dp, areaH: Dp) = DpSize(areaW * (right - left), areaH * (bottom - top))

    companion object {
        val LEFT = SnapRect(0f, 0f, 0.5f, 1f)
        val RIGHT = SnapRect(0.5f, 0f, 1f, 1f)
        val TOP_LEFT = SnapRect(0f, 0f, 0.5f, 0.5f)
        val TOP_RIGHT = SnapRect(0.5f, 0f, 1f, 0.5f)
        val BOTTOM_LEFT = SnapRect(0f, 0.5f, 0.5f, 1f)
        val BOTTOM_RIGHT = SnapRect(0.5f, 0.5f, 1f, 1f)
    }
}

/** The layouts the maximize button offers, as Windows 11 does on a wide screen. */
enum class SnapLayout(val zones: List<SnapRect>) {
    HALVES(listOf(SnapRect.LEFT, SnapRect.RIGHT)),
    WIDE_LEFT(listOf(SnapRect(0f, 0f, 2 / 3f, 1f), SnapRect(2 / 3f, 0f, 1f, 1f))),
    THIRDS(listOf(SnapRect(0f, 0f, 1 / 3f, 1f), SnapRect(1 / 3f, 0f, 2 / 3f, 1f), SnapRect(2 / 3f, 0f, 1f, 1f))),
    HALF_AND_QUARTERS(listOf(SnapRect.LEFT, SnapRect.TOP_RIGHT, SnapRect.BOTTOM_RIGHT)),
    QUARTERS(listOf(SnapRect.TOP_LEFT, SnapRect.TOP_RIGHT, SnapRect.BOTTOM_LEFT, SnapRect.BOTTOM_RIGHT)),
    CENTER_WIDE(listOf(SnapRect(0f, 0f, 0.25f, 1f), SnapRect(0.25f, 0f, 0.75f, 1f), SnapRect(0.75f, 0f, 1f, 1f))),
}

/** Where a window goes, as the desktop applies it. */
data class WindowPlace(val snap: SnapRect?, val maximized: Boolean, val minimized: Boolean = false)

object Snap {
    /** How close to a screen edge the pointer must be to snap there. */
    val EDGE = 14.dp
    /** Corners: the height near the top or bottom that makes an edge drop snap a quarter. */
    val CORNER = 90.dp

    /** The zone a title-bar drag dropped at [x], [y] (desktop coordinates) snaps to, or null. */
    fun edgeZone(x: Dp, y: Dp, areaW: Dp, areaH: Dp): WindowPlace? {
        val left = x <= EDGE
        val right = x >= areaW - EDGE
        return when {
            left || right -> {
                val zone = when {
                    y <= CORNER -> if (left) SnapRect.TOP_LEFT else SnapRect.TOP_RIGHT
                    y >= areaH - CORNER -> if (left) SnapRect.BOTTOM_LEFT else SnapRect.BOTTOM_RIGHT
                    else -> if (left) SnapRect.LEFT else SnapRect.RIGHT
                }
                WindowPlace(zone, maximized = false)
            }
            y <= EDGE / 2 -> WindowPlace(null, maximized = true)
            else -> null
        }
    }

    /** Win+arrow, following Windows: halves, then quarters, maximize, restore and minimize. */
    fun keyboard(current: WindowPlace, key: DesktopShortcut): WindowPlace = with(SnapRect) {
        val snap = current.snap
        when (key) {
            DesktopShortcut.SNAP_LEFT -> when {
                snap == RIGHT || snap == TOP_RIGHT || snap == BOTTOM_RIGHT -> WindowPlace(null, false)
                else -> WindowPlace(LEFT, false)
            }
            DesktopShortcut.SNAP_RIGHT -> when {
                snap == LEFT || snap == TOP_LEFT || snap == BOTTOM_LEFT -> WindowPlace(null, false)
                else -> WindowPlace(RIGHT, false)
            }
            DesktopShortcut.SNAP_UP -> when (snap) {
                LEFT -> WindowPlace(TOP_LEFT, false)
                RIGHT -> WindowPlace(TOP_RIGHT, false)
                BOTTOM_LEFT -> WindowPlace(LEFT, false)
                BOTTOM_RIGHT -> WindowPlace(RIGHT, false)
                TOP_LEFT, TOP_RIGHT -> current
                else -> WindowPlace(null, maximized = true)
            }
            DesktopShortcut.SNAP_DOWN -> when {
                current.maximized -> WindowPlace(null, false)
                snap == LEFT -> WindowPlace(BOTTOM_LEFT, false)
                snap == RIGHT -> WindowPlace(BOTTOM_RIGHT, false)
                snap == TOP_LEFT -> WindowPlace(LEFT, false)
                snap == TOP_RIGHT -> WindowPlace(RIGHT, false)
                else -> current.copy(minimized = true)
            }
            else -> current
        }
    }

    /** The zones left to fill once [taken] is used: the rest of its layout, or the other half. */
    fun remaining(layout: SnapLayout?, taken: SnapRect): List<SnapRect> {
        layout?.let { return it.zones - taken }
        return when (taken) {
            SnapRect.LEFT -> listOf(SnapRect.RIGHT)
            SnapRect.RIGHT -> listOf(SnapRect.LEFT)
            else -> emptyList()
        }
    }
}

private val FlyoutBg get() = Color(0xF2202638).tone
private val ZoneIdle get() = Color(0xFF3A4157).tone
private val ZoneHot @Composable get() = Appearance.accent

/**
 * The Snap layouts flyout under the maximize button: every layout drawn small; tapping one of its
 * zones snaps the window there.
 */
@Composable
fun SnapLayoutsFlyout(onPick: (SnapLayout, SnapRect) -> Unit) {
    Column(
        Modifier
            .testTag("snap_flyout")
            .clip(RoundedCornerShape(8.dp))
            .background(FlyoutBg)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SnapLayout.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { layout -> LayoutThumb(layout, onPick) }
            }
        }
    }
}

@Composable
private fun LayoutThumb(layout: SnapLayout, onPick: (SnapLayout, SnapRect) -> Unit) {
    val w = 84.dp
    val h = 52.dp
    val gap = 2.dp
    Box(
        Modifier
            .size(w, h)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(4.dp))
            .padding(3.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            layout.zones.forEachIndexed { index, zone ->
                val source = remember { MutableInteractionSource() }
                val hovered by source.collectIsHoveredAsState()
                val o = zone.offset(maxWidth, maxHeight)
                val s = zone.size(maxWidth, maxHeight)
                Box(
                    Modifier
                        .offset(o.x + gap / 2, o.y + gap / 2)
                        .size(s.width - gap, s.height - gap)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (hovered) ZoneHot else ZoneIdle)
                        .hoverable(source)
                        .clickable { onPick(layout, zone) }
                        .testTag("snap_${layout.name.lowercase()}_$index")
                )
            }
        }
    }
}

/** The desktop area windows live in: below the status bar, above the taskbar. */
@Composable
fun Modifier.desktopArea(): Modifier = this
    .fillMaxSize()
    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    .padding(top = TopBarHeight, bottom = TaskbarHeight)

/** Sizes and places the element on [zone] of the space it is given. */
fun Modifier.snapZone(zone: SnapRect): Modifier = layout { measurable, constraints ->
    val w = (constraints.maxWidth * (zone.right - zone.left)).roundToInt()
    val h = (constraints.maxHeight * (zone.bottom - zone.top)).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place((constraints.maxWidth * zone.left).roundToInt(), (constraints.maxHeight * zone.top).roundToInt())
    }
}

private val FULL = SnapRect(0f, 0f, 1f, 1f)

/** The translucent outline that shows where a dragged window will land. */
@Composable
fun SnapPreview(place: WindowPlace) {
    Box(
        Modifier
            .desktopArea()
            .snapZone(place.snap ?: FULL)
            .padding(6.dp)
            .testTag("snap_preview")
            .clip(RoundedCornerShape(10.dp))
            .background(Appearance.accent.copy(alpha = 0.20f))
            .border(1.dp, Appearance.accent.copy(alpha = 0.60f), RoundedCornerShape(10.dp))
    )
}

/** Snap assist in progress: the zones still empty, and the windows already placed. */
data class SnapAssistState(val zones: List<SnapRect>, val placed: Set<String>)

/** One window Snap assist offers for an empty zone. */
data class SnapCandidate(val id: String, val title: String, val icon: @Composable () -> Unit)

/**
 * Snap assist: after a window is snapped, the zone left empty lists the other windows; picking one
 * fills the zone. Tapping elsewhere dismisses it.
 */
@Composable
fun SnapAssist(
    zone: SnapRect,
    candidates: List<SnapCandidate>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        LazyColumn(
            Modifier
                .desktopArea()
                .snapZone(zone)
                .padding(6.dp)
                .testTag("snap_assist")
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC161B2B).tone)
                .border(1.dp, Appearance.accent.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                .pointerInput(Unit) { detectTapGestures { } } // taps inside don't close it
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(candidates, key = { it.id }) { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF262D42).tone)
                        .clickable { onPick(c.id) }
                        .testTag("snap_assist_${c.id}")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(18.dp)) { c.icon() }
                    Text(
                        c.title,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

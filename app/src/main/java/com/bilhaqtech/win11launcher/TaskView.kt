package com.bilhaqtech.win11launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One card in Task View: a window of the desktop or an Android app open in a window. */
sealed interface TaskViewItem {
    val key: String

    data class Desktop(val window: OpenWindow) : TaskViewItem { override val key get() = "w:" + window.id }
    data class App(val app: InstalledApp) : TaskViewItem { override val key get() = "a:" + app.packageName }
}

/**
 * Windows 11 Task View: every open window as a card; tap one to switch to it, × closes it, tap the
 * background to go back. It replaces Android's Recents screen while the desktop is in use.
 *
 * Android 13 gives a launcher no picture of other apps' windows (that would need screen recording),
 * so app cards show the app's icon on its colour instead of a live preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskView(
    items: List<TaskViewItem>,
    focusedKey: String?,
    onOpen: (TaskViewItem) -> Unit,
    onClose: (TaskViewItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xD9161A24))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .testTag("task_view"),
        contentAlignment = Alignment.Center
    ) {
        if (items.isEmpty()) {
            Text(strings.noOpenWindows, color = Color(0xFFB8C2D4), fontSize = 14.sp)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.widthIn(max = 1100.dp).verticalScroll(rememberScrollState()).padding(32.dp)
            ) {
                items.forEach { item ->
                    TaskCard(item, focused = item.key == focusedKey, onOpen = { onOpen(item) }, onClose = { onClose(item) })
                }
            }
        }
    }
}

@Composable
private fun TaskCard(item: TaskViewItem, focused: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val title = when (item) {
        is TaskViewItem.Desktop -> item.window.title.ifBlank { builtInLabel(item.window.type, strings) }
        is TaskViewItem.App -> item.app.label
    }
    Column(
        Modifier
            .width(260.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF232836))
            .border(
                if (focused || hovered) 2.dp else 1.dp,
                if (focused || hovered) Color(0xFF4CC2FF) else Color(0x22FFFFFF),
                RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = hover, indication = null, onClick = onOpen)
            .semantics { contentDescription = title }
            .testTag("task_card")
    ) {
        Row(Modifier.fillMaxWidth().height(36.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(item, 16.dp)
            Text(
                title, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Box(
                Modifier.size(36.dp).clickable(onClick = onClose).semantics { contentDescription = strings.close }.testTag("task_card_close"),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Close, null, tint = Color(0xFFDDE3EE), modifier = Modifier.size(15.dp)) }
        }
        Box(
            Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF1A1E29)),
            contentAlignment = Alignment.Center
        ) { ItemIcon(item, 56.dp) }
    }
}

@Composable
private fun ItemIcon(item: TaskViewItem, size: Dp) = when (item) {
    is TaskViewItem.Desktop -> {
        val w = item.window
        val private = w.type == WindowType.BROWSER && (w.id.endsWith(":incognito") || w.id.endsWith(":guest"))
        if (private) WinIconBrowser(sizeDp = size, private = true) else BuiltInAppIcon(w.type, size)
    }
    is TaskViewItem.App -> InstalledAppIcon(item.app, size)
}

/** Taskbar Task View button glyph: two overlapping windows. */
@Composable
fun TaskViewGlyph(size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        val r = CornerRadius(s * 0.08f)
        drawRoundRect(Color(0xFF8C96A8), Offset(s * 0.08f, s * 0.2f), Size(s * 0.56f, s * 0.5f), r)
        drawRoundRect(Color(0xFFE8ECF4), Offset(s * 0.36f, s * 0.32f), Size(s * 0.56f, s * 0.5f), r)
        drawRoundRect(Color(0xFF1C2233), Offset(s * 0.36f, s * 0.32f), Size(s * 0.56f, s * 0.5f), r, style = Stroke(s * 0.05f))
    }
}

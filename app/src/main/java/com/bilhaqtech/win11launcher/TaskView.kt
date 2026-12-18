package com.bilhaqtech.win11launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    desktops: List<String> = listOf(FIRST_DESKTOP),
    currentDesktop: String = FIRST_DESKTOP,
    /** The kinds of windows on each desktop, shown small on its card. */
    desktopWindows: Map<String, List<WindowType>> = emptyMap(),
    onSwitchDesktop: (String) -> Unit = {},
    onNewDesktop: () -> Unit = {},
    onCloseDesktop: (String) -> Unit = {},
    onMoveWindow: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    Box(
        modifier
            .fillMaxSize()
            .background(Color(0xD9161A24).tone)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .testTag("task_view"),
        contentAlignment = Alignment.Center
    ) {
        if (items.isEmpty()) {
            Text(strings.noOpenWindows, color = Color(0xFFB8C2D4).tone, fontSize = 14.sp)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.widthIn(max = 1100.dp).verticalScroll(rememberScrollState()).padding(start = 32.dp, end = 32.dp, top = 32.dp, bottom = 140.dp)
            ) {
                items.forEach { item ->
                    val others = desktops.filter { it != currentDesktop }
                    TaskCard(
                        item, focused = item.key == focusedKey, onOpen = { onOpen(item) }, onClose = { onClose(item) },
                        moveTargets = if (item is TaskViewItem.Desktop) others.map { it to strings.desktopName(desktops.indexOf(it) + 1) } else emptyList(),
                        onMove = { target -> (item as? TaskViewItem.Desktop)?.let { onMoveWindow(it.window.id, target) } }
                    )
                }
            }
        }
        DesktopStrip(
            desktops, currentDesktop, desktopWindows, onSwitchDesktop, onNewDesktop, onCloseDesktop,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        )
    }
}

/** The row of desktops at the bottom of Task View, with "New desktop" at its end. */
@Composable
private fun DesktopStrip(
    desktops: List<String>,
    current: String,
    desktopWindows: Map<String, List<WindowType>>,
    onSwitch: (String) -> Unit,
    onNew: () -> Unit,
    onClose: (String) -> Unit,
    modifier: Modifier,
) {
    val strings = LocalStrings.current
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC202638).tone)
            .padding(10.dp)
            .testTag("desktop_strip"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        desktops.forEachIndexed { index, id ->
            val selected = id == current
            Column(
                Modifier
                    .width(150.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Color(0xFF2E3650).tone else Color(0xFF232836).tone)
                    .border(if (selected) 2.dp else 1.dp, if (selected) Appearance.accent else Color(0x22FFFFFF), RoundedCornerShape(8.dp))
                    .clickable { onSwitch(id) }
                    .testTag("desktop_${index + 1}")
            ) {
                Row(Modifier.fillMaxWidth().height(30.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.desktopName(index + 1), color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (desktops.size > 1) {
                        Box(
                            Modifier.size(30.dp).clickable { onClose(id) }
                                .semantics { contentDescription = strings.close }.testTag("desktop_close_${index + 1}"),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Close, null, tint = Color(0xFFDDE3EE).tone, modifier = Modifier.size(13.dp)) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(56.dp).background(Color(0xFF1A1E29).tone),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    desktopWindows[id].orEmpty().take(5).forEach { BuiltInAppIcon(it, 22.dp) }
                }
            }
        }
        Column(
            Modifier
                .width(110.dp)
                .height(86.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                .clickable(onClick = onNew)
                .testTag("desktop_new"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text(strings.newDesktop, color = Color.White, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskCard(
    item: TaskViewItem,
    focused: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    /** Other desktops a desktop window can move to (long-press or right-click the card). */
    moveTargets: List<Pair<String, String>>,
    onMove: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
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
            .background(Color(0xFF232836).tone)
            .border(
                if (focused || hovered) 2.dp else 1.dp,
                if (focused || hovered) Appearance.accent else Color(0x22FFFFFF),
                RoundedCornerShape(8.dp)
            )
            .combinedClickable(
                interactionSource = hover, indication = null, onClick = onOpen,
                onLongClick = if (moveTargets.isNotEmpty()) ({ menu = true }) else null
            )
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
            ) { Icon(Icons.Filled.Close, null, tint = Color(0xFFDDE3EE).tone, modifier = Modifier.size(15.dp)) }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Color(0xFF263048).tone)) {
            moveTargets.forEach { (id, name) ->
                MenuEntry("${strings.moveTo} $name", { menu = false }, tag = "move_to_$id") { onMove(id) }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF1A1E29).tone),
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
        drawRoundRect(Color(0xFF8C96A8).tone, Offset(s * 0.08f, s * 0.2f), Size(s * 0.56f, s * 0.5f), r)
        drawRoundRect(Color(0xFFE8ECF4).tone, Offset(s * 0.36f, s * 0.32f), Size(s * 0.56f, s * 0.5f), r)
        drawRoundRect(Color(0xFF1C2233).tone, Offset(s * 0.36f, s * 0.32f), Size(s * 0.56f, s * 0.5f), r, style = Stroke(s * 0.05f))
    }
}

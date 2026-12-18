package com.bilhaqtech.win11launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Built-in windows that always have a taskbar button (like pinned File Explorer in Windows 11). */
val TaskbarBuiltIns = listOf(WindowType.THIS_PC, WindowType.BROWSER, WindowType.TERMINAL)

@Composable
fun Taskbar(
    openWindows: List<OpenWindow>,
    focusedWindowId: String?,
    pinnedApps: List<InstalledApp>,
    runningApps: List<InstalledApp>,
    activeAppPackage: String?,
    isStartOpen: Boolean,
    isQuickPanelOpen: Boolean,
    isCalendarOpen: Boolean,
    isHiddenIconsOpen: Boolean,
    trayStatus: TrayStatus,
    batteryLevel: Int,
    isCharging: Boolean,
    time: String,
    date: String,
    notificationCount: Int,
    onStart: () -> Unit,
    onSearch: () -> Unit,
    onBuiltIn: (WindowType) -> Unit,
    onWindow: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    /** Pins an unpinned app to the taskbar, or unpins a pinned one. */
    onTogglePinApp: (InstalledApp) -> Unit,
    onRunningApp: (InstalledApp) -> Unit,
    onCloseApp: (InstalledApp) -> Unit,
    onTray: () -> Unit,
    onClock: () -> Unit,
    onHiddenIcons: () -> Unit,
    onChevronPositioned: (centerXPx: Float) -> Unit = {},
    isTaskViewOpen: Boolean = false,
    onTaskView: () -> Unit = {},
    isWidgetsOpen: Boolean = false,
    onWidgets: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    // Windows of built-in types get the pinned button; anything else (Notepad files, Settings…) its own button.
    // Further windows of a built-in app (e.g. another browser profile) get their own button too.
    val extraWindows = openWindows.filter { w -> w.type !in TaskbarBuiltIns || openWindows.first { it.type == w.type } !== w }
    // A phone held upright: the app buttons take the middle and scroll, the ends keep only what fits
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(TaskbarHeight)
            .acrylic(Color(0xB81C2233).tone)
            .border(width = 0.5.dp, color = Color(0x22FFFFFF))
            .padding(horizontal = if (compact) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Widgets sit at the left end of the taskbar, as on Windows 11
        if (!compact) Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isWidgetsOpen) Color(0x22FFFFFF) else Color.Transparent)
                    .clickable(onClickLabel = strings.widgets, onClick = onWidgets)
                    .testTag("taskbar_widgets")
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Widgets, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(20.dp))
                Text(strings.widgets, color = Color(0xFFDCDCE6).tone, fontSize = 12.sp)
            }
        }

        // Centered buttons (scrolls if many apps are pinned on a narrow screen)
        Row(
            modifier = (if (compact) Modifier.weight(1f) else Modifier).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskbarButton(active = isStartOpen, description = "Start", tag = "taskbar_start_button", onClick = onStart) {
                WinIconWindows(sizeDp = 22.dp)
            }
            // Start has search at its top, so a phone keeps the room for apps
            if (!compact) TaskbarButton(active = false, description = strings.search, tag = "taskbar_search_button", onClick = onSearch) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFDCDCE6).tone, modifier = Modifier.size(20.dp))
            }
            TaskbarButton(active = isTaskViewOpen, description = strings.taskView, tag = "taskbar_task_view", onClick = onTaskView) {
                TaskViewGlyph()
            }
            TaskbarBuiltIns.forEach { type ->
                val window = openWindows.firstOrNull { it.type == type }
                TaskbarButton(
                    active = window != null && window.id == focusedWindowId && !window.isMinimized,
                    running = window != null,
                    description = builtInLabel(type, strings),
                    tag = "taskbar_${type.name.lowercase()}",
                    onClick = { onBuiltIn(type) }
                ) { BuiltInAppIcon(type, 22.dp) }
            }
            val runningPackages = runningApps.map { it.packageName }.toSet()
            pinnedApps.forEach { app ->
                AppTaskbarButton(
                    app = app,
                    running = app.packageName in runningPackages,
                    active = app.packageName == activeAppPackage,
                    pinned = true,
                    onClick = { if (app.packageName in runningPackages) onRunningApp(app) else onLaunchApp(app) },
                    onTogglePin = { onTogglePinApp(app) },
                    onClose = { onCloseApp(app) },
                )
            }
            // Android apps open right now (as windows) that are not pinned
            val pinnedPackages = pinnedApps.map { it.packageName }.toSet()
            runningApps.filter { it.packageName !in pinnedPackages }.distinctBy { it.packageName }.forEach { app ->
                AppTaskbarButton(
                    app = app,
                    running = true,
                    active = app.packageName == activeAppPackage,
                    pinned = false,
                    onClick = { onRunningApp(app) },
                    onTogglePin = { onTogglePinApp(app) },
                    onClose = { onCloseApp(app) },
                )
            }
            extraWindows.forEach { window ->
                TaskbarButton(
                    active = window.id == focusedWindowId && !window.isMinimized,
                    running = true,
                    description = window.title,
                    tag = "taskbar_window_${window.id}",
                    onClick = { onWindow(window.id) }
                ) {
                    val private = window.type == WindowType.BROWSER && (window.id.endsWith(":incognito") || window.id.endsWith(":guest"))
                    if (private) WinIconBrowser(sizeDp = 22.dp, private = true) else BuiltInAppIcon(window.type, 22.dp)
                }
            }
        }

        Box(modifier = if (compact) Modifier else Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            // Windows 11 system tray: [^ hidden icons] [Wi-Fi  speaker  battery] [time / date  (badge)]
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!compact) TrayHover(
                    modifier = Modifier.onGloballyPositioned {
                        onChevronPositioned(it.positionInRoot().x + it.size.width / 2f)
                    },
                    selected = isHiddenIconsOpen,
                    description = strings.showHiddenIcons,
                    tag = "taskbar_chevron",
                    onClick = onHiddenIcons,
                    horizontalPadding = 6.dp
                ) { ChevronUpGlyph(size = 16.dp, pointDown = isHiddenIconsOpen) }

                val wifiLabel = when {
                    trayStatus.wifiConnected -> "${strings.wifi}: ${strings.connected}"
                    trayStatus.cellularConnected -> strings.mobileData
                    else -> strings.noInternet
                }
                TrayHover(
                    selected = isQuickPanelOpen,
                    description = "$wifiLabel, ${strings.volume} ${(trayStatus.volume * 100).toInt()}%, ${strings.battery} $batteryLevel%",
                    tag = "taskbar_tray",
                    onClick = onTray,
                    horizontalPadding = if (compact) 6.dp else 10.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
                        Box(Modifier.testTag("tray_wifi")) { WifiGlyph(trayStatus, 16.dp) }
                        if (!compact) Box(Modifier.testTag("tray_volume")) { SpeakerGlyph(trayStatus.volume, trayStatus.muted, 16.dp) }
                        Box(Modifier.testTag("tray_battery")) { BatteryGlyph(batteryLevel, isCharging, 20.dp) }
                    }
                }

                TrayHover(
                    selected = isCalendarOpen,
                    description = "$time, $date",
                    tag = "taskbar_clock",
                    onClick = onClock,
                    horizontalPadding = if (compact) 4.dp else 8.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(time, color = Color.White, fontSize = 11.sp, textAlign = TextAlign.End)
                            if (!compact) Text(date, color = Color.White, fontSize = 11.sp, textAlign = TextAlign.End)
                        }
                        if (notificationCount > 0) {
                            Box(
                                modifier = Modifier.size(20.dp).clip(CircleShape).background(Appearance.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (notificationCount > 9) "9+" else notificationCount.toString(),
                                    color = Color(0xFF0B1220).tone,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTaskbarButton(
    app: InstalledApp,
    running: Boolean,
    active: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalStrings.current
    var menu by remember { mutableStateOf(false) }
    Box {
        TaskbarButton(
            active = active,
            running = running,
            description = app.label,
            tag = "taskbar_app_${app.packageName}",
            onClick = onClick,
            onLongClick = { menu = true }
        ) { InstalledAppIcon(app, 24.dp) }
        DropdownMenu(
            expanded = menu,
            onDismissRequest = { menu = false },
            modifier = Modifier.background(Color(0xFF263048).tone)
        ) {
            JumpListEntries(app.packageName) { menu = false }
            MenuEntry(app.label, { menu = false }, action = onClick)
            MenuEntry(
                if (pinned) strings.unpinFromTaskbar else strings.pinToTaskbar, { menu = false },
                tag = "taskbar_menu_pin", action = onTogglePin
            )
            if (running) MenuEntry(strings.closeWindow, { menu = false }, color = Color(0xFFFF8A80), action = onClose)
        }
    }
}

@Composable
private fun TrayHover(
    selected: Boolean,
    description: String,
    tag: String,
    onClick: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0x26FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(tag)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskbarButton(
    active: Boolean,
    description: String,
    tag: String,
    onClick: () -> Unit,
    running: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) Color(0x26FFFFFF) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = description }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        content()
        if (running || active) {
            // Windows 11 running indicator: short pill under the icon, longer and blue when focused
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .width(if (active) 16.dp else 6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (active) Appearance.accent else Color(0xFF9AA8C0).tone)
            )
        }
    }
}

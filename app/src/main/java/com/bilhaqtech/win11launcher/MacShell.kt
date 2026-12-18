package com.bilhaqtech.win11launcher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MenuColor = Color(0xF02A2A2E)
private val MenuShape = RoundedCornerShape(10.dp)
private val MenuMuted = Color(0xFF9A9AA2)

/** One open BDeck window, as the Window menu lists it. */
class MacWindowEntry(val id: String, val title: String, val focused: Boolean)

/**
 * The Mac-style menu bar across the top: BDeck's menu, the active app's name and its menus on the
 * left, status icons, Control Center, Search and the clock on the right. Every entry does what it says.
 */
@Composable
fun MacMenuBar(
    appName: String,
    windows: List<MacWindowEntry>,
    canCloseActive: Boolean,
    onAbout: () -> Unit,
    onSettings: () -> Unit,
    onStore: () -> Unit,
    onForceQuit: () -> Unit,
    onPower: (PowerAction) -> Unit,
    onSleep: () -> Unit,
    onHide: () -> Unit,
    onQuit: () -> Unit,
    onMinimize: () -> Unit,
    onZoom: () -> Unit,
    onBringAllToFront: () -> Unit,
    onPickWindow: (String) -> Unit,
    onLaunchpad: () -> Unit,
    onMissionControl: () -> Unit,
    onShowDesktop: () -> Unit,
    trayStatus: TrayStatus,
    batteryLevel: Int,
    isCharging: Boolean,
    isControlCenterOpen: Boolean,
    isNotificationsOpen: Boolean,
    onControlCenter: () -> Unit,
    onSpotlight: () -> Unit,
    onNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = macStrings()
    val compact = LocalConfiguration.current.screenWidthDp < 600
    var openMenu by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(5_000)
        }
    }
    val locale = if (m === IndonesianMac) Locale.Builder().setLanguage("in").setRegion("ID").build() else Locale.getDefault()
    val clockPattern = if (compact) "HH.mm" else if (m === IndonesianMac) "EEE d MMM  HH.mm" else "EEE d MMM  HH:mm"

    Row(
        modifier
            .fillMaxWidth()
            .height(MenuBarHeight)
            .acrylic(Color(0x8C16161A))
            .testTag("mac_menu_bar")
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // BDeck menu (where a Mac keeps its system menu)
        MenuTitle("system", openMenu, { openMenu = it }, tag = "mac_menu_system", content = { BDeckMark() }) {
            MacMenuItem(m.about, "mac_about") { openMenu = null; onAbout() }
            MacMenuDivider()
            MacMenuItem(m.systemSettings, "mac_settings") { openMenu = null; onSettings() }
            MacMenuItem(m.appStore, "mac_store") { openMenu = null; onStore() }
            MacMenuDivider()
            MacMenuItem(m.forceQuit, "mac_force_quit") { openMenu = null; onForceQuit() }
            MacMenuDivider()
            MacMenuItem(m.sleep, "mac_sleep") { openMenu = null; onSleep() }
            MacMenuItem(m.restart, "mac_restart") { openMenu = null; onPower(PowerAction.RESTART) }
            MacMenuItem(m.shutDown, "mac_shut_down") { openMenu = null; onPower(PowerAction.SHUT_DOWN) }
            MacMenuDivider()
            MacMenuItem(m.lockScreen, "mac_lock") { openMenu = null; onPower(PowerAction.LOCK) }
            MacMenuItem(m.logOut, "mac_log_out") { openMenu = null; onPower(PowerAction.SIGN_OUT) }
        }
        // The active app's own menu, in bold like a Mac
        MenuTitle("app", openMenu, { openMenu = it }, tag = "mac_menu_app", content = {
            Text(appName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = if (compact) 120.dp else 220.dp))
        }) {
            MacMenuItem(m.about, null) { openMenu = null; onAbout() }
            MacMenuDivider()
            MacMenuItem(m.hide, "mac_hide", enabled = canCloseActive) { openMenu = null; onHide() }
            MacMenuItem(m.quit, "mac_quit", enabled = canCloseActive) { openMenu = null; onQuit() }
        }
        if (!compact) {
            MenuTitle("view", openMenu, { openMenu = it }, tag = "mac_menu_view", content = { MenuLabel(m.view) }) {
                MacMenuItem(m.launchpad, "mac_view_launchpad") { openMenu = null; onLaunchpad() }
                MacMenuItem(m.missionControl, "mac_view_mission") { openMenu = null; onMissionControl() }
                MacMenuItem(m.showDesktop, "mac_view_desktop") { openMenu = null; onShowDesktop() }
            }
            MenuTitle("window", openMenu, { openMenu = it }, tag = "mac_menu_window", content = { MenuLabel(m.window) }) {
                MacMenuItem(m.minimize, "mac_window_minimize", enabled = canCloseActive) { openMenu = null; onMinimize() }
                MacMenuItem(m.zoom, "mac_window_zoom", enabled = canCloseActive) { openMenu = null; onZoom() }
                MacMenuDivider()
                MacMenuItem(m.bringAllToFront, "mac_window_front", enabled = windows.isNotEmpty()) { openMenu = null; onBringAllToFront() }
                MacMenuDivider()
                if (windows.isEmpty()) MacMenuItem(m.noWindows, null, enabled = false) {}
                windows.forEach { w ->
                    MacMenuItem((if (w.focused) "\u2713  " else "     ") + w.title, "mac_window_${w.id}") { openMenu = null; onPickWindow(w.id) }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        // Status items on the right
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            StatusItem(false, "mac_battery", onControlCenter) {
                if (!compact) Text("$batteryLevel%", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(end = 4.dp))
                BatteryGlyph(batteryLevel, isCharging, 18.dp)
            }
            StatusItem(false, "mac_wifi", onControlCenter) { WifiGlyph(trayStatus, 15.dp) }
            StatusItem(false, "mac_spotlight", onSpotlight) {
                Icon(Icons.Outlined.Search, m.search, tint = Color.White, modifier = Modifier.size(15.dp))
            }
            StatusItem(isControlCenterOpen, "mac_control_center", onControlCenter) {
                Icon(Icons.Outlined.ToggleOn, m.controlCenter, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            StatusItem(isNotificationsOpen, "mac_clock", onNotifications) {
                Text(SimpleDateFormat(clockPattern, locale).format(now), color = Color.White, fontSize = 12.5.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MenuLabel(text: String) = Text(text, color = Color.White, fontSize = 13.sp, maxLines = 1)

@Composable
private fun MenuTitle(
    id: String,
    open: String?,
    setOpen: (String?) -> Unit,
    tag: String,
    content: @Composable () -> Unit,
    items: @Composable () -> Unit,
) {
    Box {
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = 3.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (open == id) Color(0x33FFFFFF) else Color.Transparent)
                .clickable { setOpen(if (open == id) null else id) }
                .testTag(tag)
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center
        ) { content() }
        DropdownMenu(
            expanded = open == id,
            onDismissRequest = { setOpen(null) },
            shape = MenuShape,
            containerColor = MenuColor,
            modifier = Modifier.border(0.5.dp, Color(0x33FFFFFF), MenuShape).widthIn(min = 220.dp)
        ) { items() }
    }
}

@Composable
private fun StatusItem(active: Boolean, tag: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) Color(0x33FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
internal fun MacMenuItem(label: String, tag: String?, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = if (enabled) Color.White else MenuMuted,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(5.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
internal fun MacMenuDivider() = HorizontalDivider(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), 0.5.dp, Color(0x33FFFFFF))

/** One thing in the Dock: a built-in app (with or without an open window) or an Android app. */
sealed interface DockItem {
    val key: String
    data class BuiltIn(val type: WindowType, val running: Boolean) : DockItem { override val key get() = "b:" + type.name }
    data class App(val app: InstalledApp, val pinned: Boolean, val running: Boolean) : DockItem { override val key get() = "a:" + app.packageName }
    data class Window(val window: OpenWindow) : DockItem { override val key get() = "w:" + window.id }
}

/** BDeck apps the Dock always keeps, like the apps a Mac's Dock comes with. */
val DockBuiltIns = listOf(WindowType.THIS_PC, WindowType.BROWSER, WindowType.TERMINAL, WindowType.STORE, WindowType.SETTINGS)

/**
 * What the Dock holds, left to right: the built-in apps, pinned apps, running apps that are not
 * pinned, then BDeck windows of other kinds (Calculator, Notepad files…). Launchpad and Trash
 * are drawn around these.
 */
fun dockItems(openWindows: List<OpenWindow>, pinned: List<InstalledApp>, running: List<InstalledApp>): List<DockItem> {
    val openTypes = openWindows.map { it.type }.toSet()
    val runningPackages = running.map { it.packageName }.toSet()
    val pinnedPackages = pinned.map { it.packageName }.toSet()
    return DockBuiltIns.map { DockItem.BuiltIn(it, it in openTypes) } +
        pinned.map { DockItem.App(it, true, it.packageName in runningPackages) } +
        running.filter { it.packageName !in pinnedPackages }.map { DockItem.App(it, false, true) } +
        openWindows.filter { it.type !in DockBuiltIns && it.type != WindowType.RECYCLE_BIN }.map { DockItem.Window(it) }
}

/**
 * The Dock: a floating glass shelf at the bottom with app icons that grow under the pointer (or the
 * finger), a dot under running ones, Launchpad first and Trash last.
 */
@Composable
fun MacDock(
    items: List<DockItem>,
    recycleBinEmpty: Boolean,
    trashOpen: Boolean,
    isLaunchpadOpen: Boolean,
    onLaunchpad: () -> Unit,
    onBuiltIn: (WindowType) -> Unit,
    onWindow: (String) -> Unit,
    onApp: (InstalledApp) -> Unit,
    onTogglePin: (InstalledApp) -> Unit,
    onQuitApp: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = macStrings()
    val strings = LocalStrings.current
    val maxWidth = LocalConfiguration.current.screenWidthDp.dp - 16.dp
    val iconSize = if (LocalConfiguration.current.screenWidthDp < 600) 44.dp else 50.dp
    Row(
        modifier
            .padding(bottom = 8.dp)
            .widthIn(max = maxWidth)
            .clip(RoundedCornerShape(20.dp))
            .acrylic(Color(0x7A2A2A30))
            .border(0.6.dp, Color(0x40FFFFFF), RoundedCornerShape(20.dp))
            .horizontalScroll(rememberScrollState())
            .testTag("mac_dock")
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        DockSlot(m.launchpad, isLaunchpadOpen, iconSize, "dock_launchpad", onClick = onLaunchpad) { LaunchpadIcon(iconSize) }
        items.forEach { item ->
            when (item) {
                is DockItem.BuiltIn -> DockSlot(builtInLabel(item.type, strings), item.running, iconSize, "dock_${item.type.name.lowercase()}",
                    onClick = { onBuiltIn(item.type) }) { DockTile(iconSize) { WindowTypeIcon(item.type, recycleBinEmpty, iconSize * 0.62f) } }
                is DockItem.Window -> DockSlot(windowTitle(item.window, strings), true, iconSize, "dock_window_${item.window.id}",
                    onClick = { onWindow(item.window.id) }) { DockTile(iconSize) { WindowTypeIcon(item.window.type, recycleBinEmpty, iconSize * 0.62f) } }
                is DockItem.App -> {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        DockSlot(item.app.label, item.running, iconSize, "dock_app_${item.app.packageName}",
                            onClick = { onApp(item.app) }, onLongClick = { menu = true }) { InstalledAppIcon(item.app, iconSize) }
                        DropdownMenu(
                            expanded = menu, onDismissRequest = { menu = false }, shape = MenuShape, containerColor = MenuColor,
                            modifier = Modifier.border(0.5.dp, Color(0x33FFFFFF), MenuShape)
                        ) {
                            Text(item.app.label, color = MenuMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                            MacMenuItem(if (item.pinned) m.removeFromDock else m.keepInDock, "dock_pin_${item.app.packageName}") { menu = false; onTogglePin(item.app) }
                            MacMenuItem(m.appInfo, null) { menu = false; onAppInfo(item.app) }
                            if (item.running) {
                                MacMenuDivider()
                                MacMenuItem(m.quit, "dock_quit_${item.app.packageName}") { menu = false; onQuitApp(item.app) }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 6.dp, vertical = 8.dp).width(1.dp).height(iconSize - 8.dp).background(Color(0x40FFFFFF)))
        DockSlot(m.trash, trashOpen, iconSize, "dock_trash", onClick = onTrash) {
            DockTile(iconSize, Color(0x00000000)) { WindowTypeIcon(WindowType.RECYCLE_BIN, recycleBinEmpty, iconSize * 0.8f) }
        }
    }
}

/** A rounded square behind BDeck's own glyphs, so they sit in the Dock like app icons. */
@Composable
internal fun DockTile(size: androidx.compose.ui.unit.Dp, color: Color = Color(0xFF34343A), content: @Composable () -> Unit) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.24f)).background(color),
        contentAlignment = Alignment.Center
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockSlot(
    label: String,
    running: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    tag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (hovered) 1.3f else if (pressed) 1.12f else 1f,
        spring(dampingRatio = 0.6f, stiffness = 600f), label = "dockScale"
    )
    // An app that is not running yet bounces while it opens, as on a Mac
    val bounce = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    Column(
        Modifier
            .padding(horizontal = 3.dp)
            .hoverable(interaction)
            .combinedClickable(interactionSource = interaction, indication = null, onClickLabel = label, onLongClick = onLongClick, onClick = {
                if (!running) scope.launch {
                    repeat(2) {
                        bounce.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                        bounce.animateTo(0f, tween(210, easing = LinearOutSlowInEasing))
                    }
                }
                onClick()
            })
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationY = -bounce.value * with(density) { 16.dp.toPx() }
                }
        ) { icon() }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.size(4.dp).clip(CircleShape).background(if (running) Color(0xE6FFFFFF) else Color.Transparent))
    }
}

/** Launchpad's icon: a grid of coloured dots on a dark rounded square. */
@Composable
fun LaunchpadIcon(size: androidx.compose.ui.unit.Dp) {
    val colors = listOf(
        Color(0xFFFF6B6B), Color(0xFFFFB84D), Color(0xFFFFE066),
        Color(0xFF5CD68A), Color(0xFF4DB8FF), Color(0xFF7C83FD),
        Color(0xFFC77DFF), Color(0xFFFF8FB1), Color(0xFF9AA0A6),
    )
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.24f))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF4A4A52), Color(0xFF2A2A30)))),
        contentAlignment = Alignment.Center
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(size * 0.07f)) {
            colors.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(size * 0.07f)) {
                    row.forEach { c -> Box(Modifier.size(size * 0.16f).clip(RoundedCornerShape(size * 0.05f)).background(c)) }
                }
            }
        }
    }
}

/**
 * Everything the Mac style draws over the desktop: Launchpad, the menu bar, the Dock, Search, and
 * Control Center or Notification Center under the menu bar. The state lives in the desktop, so the
 * keyboard shortcuts (Win = Launchpad, Win+S = Search, Win+A, Win+N) keep working in this style.
 */
@Composable
fun androidx.compose.foundation.layout.BoxScope.MacShellLayer(
    openWindows: List<OpenWindow>,
    currentDesktop: String,
    focusedWindowId: String?,
    installedApps: List<InstalledApp>,
    pinnedApps: List<InstalledApp>,
    runningApps: List<InstalledApp>,
    activeAppPackage: String?,
    recycleBinEmpty: Boolean,
    isLaunchpadOpen: Boolean,
    isSpotlightOpen: Boolean,
    isControlCenterOpen: Boolean,
    isNotificationsOpen: Boolean,
    trayStatus: TrayStatus,
    batteryLevel: Int,
    isCharging: Boolean,
    nightLightEnabled: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    maxPanelHeight: androidx.compose.ui.unit.Dp,
    onLaunchpad: (Boolean) -> Unit,
    onSpotlight: (Boolean) -> Unit,
    onPanel: (TrayPanel) -> Unit,
    onClosePanel: () -> Unit,
    onClipboard: () -> Unit,
    onSettings: () -> Unit,
    onBuiltIn: (WindowType) -> Unit,
    onWindow: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onTogglePinApp: (InstalledApp) -> Unit,
    onQuitApp: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onCloseWindow: (String) -> Unit,
    onMinimizeWindow: (String) -> Unit,
    onZoomWindow: (String) -> Unit,
    onBringAllToFront: () -> Unit,
    onMissionControl: () -> Unit,
    onShowDesktop: () -> Unit,
    onPower: (PowerAction) -> Unit,
    onLockScreen: () -> Unit,
    onWebSearch: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val here = openWindows.filter { it.desktopId == currentDesktop }
    val focusedWindow = here.firstOrNull { it.id == focusedWindowId && !it.isMinimized }
    // An Android app in front wins over BDeck's own windows, as it is drawn above them
    val activeApp = activeAppPackage?.let { pkg -> installedApps.firstOrNull { it.packageName == pkg } }
    val appName = activeApp?.label ?: focusedWindow?.let { windowTitle(it, strings) } ?: "BDeck"
    val openEntry: (LaunchEntry) -> Unit = { e ->
        when (e) {
            is LaunchEntry.BuiltIn -> onBuiltIn(e.type)
            is LaunchEntry.App -> onLaunchApp(e.app)
        }
    }
    val insetsTop = Modifier.windowInsetsPadding(
        androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)
    )

    // Launchpad zooms in from slightly larger, as if the apps fall into place
    AnimatedVisibility(
        visible = isLaunchpadOpen,
        enter = fadeIn(tween(200)) + scaleIn(spring(dampingRatio = 0.9f, stiffness = 380f), initialScale = 1.08f),
        exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 1.08f),
    ) { Launchpad(installedApps, onOpen = openEntry, onDismiss = { onLaunchpad(false) }) }

    // The menu bar drops in and the Dock rises when the style is switched on
    val barsIn = remember { MutableTransitionState(false) }
    barsIn.targetState = !isLaunchpadOpen
    AnimatedVisibility(
        visibleState = barsIn,
        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) { -it } + fadeIn(),
        exit = slideOutVertically(tween(160)) { -it } + fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.TopCenter)
    ) { MacMenuBar(
        appName = appName,
        windows = here.map { MacWindowEntry(it.id, windowTitle(it, strings), it.id == focusedWindow?.id) },
        canCloseActive = activeApp != null || focusedWindow != null,
        onAbout = onSettings,
        onSettings = onSettings,
        onStore = { onBuiltIn(WindowType.STORE) },
        onForceQuit = { onBuiltIn(WindowType.TASK_MANAGER) },
        onPower = { if (it == PowerAction.LOCK) onLockScreen() else onPower(it) },
        onSleep = { onPower(PowerAction.LOCK) },
        onHide = {
            if (activeApp != null) AppWindows.minimize(context) else focusedWindow?.let { onMinimizeWindow(it.id) }
        },
        onQuit = {
            if (activeApp != null) onQuitApp(activeApp) else focusedWindow?.let { onCloseWindow(it.id) }
        },
        onMinimize = {
            if (activeApp != null) AppWindows.minimize(context) else focusedWindow?.let { onMinimizeWindow(it.id) }
        },
        onZoom = { focusedWindow?.let { onZoomWindow(it.id) } },
        onBringAllToFront = onBringAllToFront,
        onPickWindow = onWindow,
        onLaunchpad = { onLaunchpad(true) },
        onMissionControl = onMissionControl,
        onShowDesktop = onShowDesktop,
        trayStatus = trayStatus,
        batteryLevel = batteryLevel,
        isCharging = isCharging,
        isControlCenterOpen = isControlCenterOpen,
        isNotificationsOpen = isNotificationsOpen,
        onControlCenter = { onPanel(TrayPanel.QUICK_SETTINGS) },
        onSpotlight = { onSpotlight(!isSpotlightOpen) },
        onNotifications = { onPanel(TrayPanel.NOTIFICATIONS) },
        modifier = insetsTop
    ) }

    val dockIn = remember { MutableTransitionState(false) }
    dockIn.targetState = true
    AnimatedVisibility(
        visibleState = dockIn,
        enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = 260f)) { it } + fadeIn(),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) { MacDock(
        items = dockItems(here, pinnedApps, runningApps),
        recycleBinEmpty = recycleBinEmpty,
        trashOpen = here.any { it.type == WindowType.RECYCLE_BIN },
        isLaunchpadOpen = isLaunchpadOpen,
        onLaunchpad = { onLaunchpad(!isLaunchpadOpen) },
        onBuiltIn = onBuiltIn,
        onWindow = onWindow,
        onApp = onLaunchApp,
        onTogglePin = onTogglePinApp,
        onQuitApp = onQuitApp,
        onAppInfo = onAppInfo,
        onTrash = { onBuiltIn(WindowType.RECYCLE_BIN) },
    ) }

    AnimatedVisibility(
        visible = isSpotlightOpen,
        enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = 500f), initialScale = 0.94f, transformOrigin = TransformOrigin(0.5f, 0.2f)),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.97f, transformOrigin = TransformOrigin(0.5f, 0.2f)),
    ) { Spotlight(installedApps, onOpen = openEntry, onWebSearch = onWebSearch, onDismiss = { onSpotlight(false) }) }

    // Control Center or Notification Center, under the right end of the menu bar
    if (isControlCenterOpen || isNotificationsOpen) {
        // Below the menu bar, so its other items can still be tapped to switch panels
        Box(Modifier.matchParentSize().then(insetsTop).padding(top = MenuBarHeight).clickable(interactionSource = null, indication = null, onClick = onClosePanel))
    }
    AnimatedVisibility(
        visible = isControlCenterOpen || isNotificationsOpen,
        // Grows out of the menu bar's right end with a little spring, and fades away
        enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 520f), initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.96f, transformOrigin = TransformOrigin(1f, 0f)),
        modifier = Modifier.align(Alignment.TopEnd).then(insetsTop).padding(top = MenuBarHeight + 6.dp, end = 8.dp)
    ) {
        if (isControlCenterOpen) MacControlCenter(
            nightLightEnabled = nightLightEnabled,
            onNightLightToggle = onNightLightToggle,
            batteryPercent = batteryLevel,
            isCharging = isCharging,
            onClipboard = onClipboard,
            onOpenSettings = onSettings,
        ) else ActionCenter(
            mode = TrayPanel.NOTIFICATIONS,
            nightLightEnabled = nightLightEnabled,
            onNightLightToggle = onNightLightToggle,
            batteryPercent = batteryLevel,
            isCharging = isCharging,
            maxHeight = maxPanelHeight,
            onClipboard = onClipboard,
            onOpenSettings = onSettings,
        )
    }
}

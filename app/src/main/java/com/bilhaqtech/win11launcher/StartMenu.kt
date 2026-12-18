package com.bilhaqtech.win11launcher

import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Built-in "Windows" apps that open as windows inside the desktop. */
val BuiltInStartApps = listOf(WindowType.BROWSER, WindowType.THIS_PC, WindowType.CALCULATOR, WindowType.TERMINAL, WindowType.REMOTE_DESKTOP, WindowType.PHONE_LINK, WindowType.SETTINGS, WindowType.STORE, WindowType.TASK_MANAGER, WindowType.RECYCLE_BIN)

fun builtInLabel(type: WindowType, strings: Strings): String = macName(type, strings) ?: when (type) {
    WindowType.THIS_PC -> strings.fileExplorer
    WindowType.RECYCLE_BIN -> strings.recycleBin
    WindowType.NOTEPAD -> strings.notepad
    WindowType.CALCULATOR -> strings.calculator
    WindowType.SETTINGS -> strings.settings
    WindowType.BROWSER -> strings.browser
    WindowType.TERMINAL -> strings.terminal
    WindowType.REMOTE_DESKTOP -> strings.remoteDesktop
    WindowType.PHONE_LINK -> strings.phoneLink
    WindowType.TASK_MANAGER -> TASK_MANAGER_TITLE
    WindowType.STORE -> STORE_TITLE
}

@Composable
fun BuiltInAppIcon(type: WindowType, size: Dp) {
    when (type) {
        WindowType.THIS_PC -> WinIconFolder(sizeDp = size)
        WindowType.RECYCLE_BIN -> WinIconRecycleBin(sizeDp = size)
        WindowType.NOTEPAD -> WinIconNotepad(sizeDp = size)
        WindowType.CALCULATOR -> WinIconCalculator(sizeDp = size)
        WindowType.SETTINGS -> WinIconSettings(sizeDp = size)
        WindowType.BROWSER -> WinIconBrowser(sizeDp = size)
        WindowType.TERMINAL -> WinIconTerminal(sizeDp = size)
        WindowType.REMOTE_DESKTOP -> WinIconRemoteDesktop(sizeDp = size)
        WindowType.PHONE_LINK -> WinIconPhoneLink(sizeDp = size)
        WindowType.TASK_MANAGER -> WinIconTaskManager(sizeDp = size)
        WindowType.STORE -> WinIconStore(sizeDp = size)
    }
}

@Composable
fun InstalledAppIcon(app: InstalledApp, size: Dp) {
    val icon = app.icon
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(size))
    } else {
        Box(
            modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A3550).tone),
            contentAlignment = Alignment.Center
        ) {
            Text(app.label.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.45f).sp)
        }
    }
}

enum class PowerAction { LOCK, SIGN_OUT, RESTART, SHUT_DOWN }

private enum class StartPage { PINNED, ALL_APPS }

/**
 * Windows 11 style Start menu: search, pinned apps, alphabetical "All apps" list and power menu.
 * Long-press an app for pin / desktop / app info / uninstall actions.
 */
@Composable
fun StartMenu(
    apps: List<InstalledApp>,
    pinnedStart: List<String>,
    pinnedTaskbar: List<String>,
    focusSearch: Boolean,
    onOpenBuiltIn: (WindowType) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onTogglePinStart: (InstalledApp) -> Unit,
    onTogglePinTaskbar: (InstalledApp) -> Unit,
    onAddToDesktop: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
    onPower: (PowerAction) -> Unit,
    userName: String,
    onUserClick: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val configuration = LocalConfiguration.current
    val width = 640.dp.coerceAtMost(configuration.screenWidthDp.dp - 16.dp)
    val height = 700.dp.coerceAtMost(configuration.screenHeightDp.dp - TaskbarHeight - 24.dp)

    var query by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(StartPage.PINNED) }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(focusSearch) {
        if (focusSearch) runCatching { searchFocus.requestFocus() }
    }

    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    val pinnedApps = pinnedStart.mapNotNull { appsByKey[it] }

    // Search results: built-in apps first, then installed apps whose name matches.
    val trimmed = query.trim()
    val builtInResults = if (trimmed.isEmpty()) emptyList() else
        BuiltInStartApps.filter { builtInLabel(it, strings).contains(trimmed, ignoreCase = true) }
    val appResults = if (trimmed.isEmpty()) emptyList() else
        apps.filter { it.label.contains(trimmed, ignoreCase = true) }

    androidx.compose.material3.Card(
        modifier = Modifier
            .width(width)
            .height(height)
            .testTag("start_menu")
            .shadow(24.dp, shape = RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .acrylic(Color(0xC4202A3F).tone)
            .border(width = 1.dp, color = Color(0x33FFFFFF), shape = RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 28.dp, end = 28.dp, top = 24.dp)
            ) {
                // Search box
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF131A2B).tone)
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF9AA8C0).tone, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(strings.searchPlaceholder, color = Color(0xFF8C98AE).tone, fontSize = 13.sp, maxLines = 1)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            cursorBrush = SolidColor(Appearance.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = {
                                builtInResults.firstOrNull()?.let(onOpenBuiltIn)
                                    ?: appResults.firstOrNull()?.let(onLaunchApp)
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocus)
                                .testTag("start_search")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                when {
                    trimmed.isNotEmpty() -> {
                        SectionHeader(strings.bestMatch)
                        if (builtInResults.isEmpty() && appResults.isEmpty()) {
                            Text(strings.noResults(trimmed), color = Color(0xFF9AA8C0).tone, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                        }
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                            items(builtInResults) { type ->
                                AppListRow(label = builtInLabel(type, strings), onClick = { onOpenBuiltIn(type) }) {
                                    BuiltInAppIcon(type, 28.dp)
                                }
                            }
                            items(appResults, key = { it.key }) { app ->
                                InstalledAppListRow(app, pinnedStart, pinnedTaskbar, onLaunchApp, onTogglePinStart, onTogglePinTaskbar, onAddToDesktop, onAppInfo, onUninstall)
                            }
                        }
                    }

                    page == StartPage.ALL_APPS -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(strings.allAppsTitle)
                            PillButton(strings.back, Modifier.testTag("start_back")) { page = StartPage.PINNED }
                        }
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                            items(BuiltInStartApps) { type ->
                                AppListRow(label = builtInLabel(type, strings), onClick = { onOpenBuiltIn(type) }) {
                                    BuiltInAppIcon(type, 28.dp)
                                }
                            }
                            var lastLetter: Char? = null
                            apps.forEach { app ->
                                val letter = app.label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'
                                if (letter != lastLetter) {
                                    lastLetter = letter
                                    item(key = "letter_$letter") {
                                        Text(
                                            letter.toString(),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                                item(key = app.key) {
                                    InstalledAppListRow(app, pinnedStart, pinnedTaskbar, onLaunchApp, onTogglePinStart, onTogglePinTaskbar, onAddToDesktop, onAppInfo, onUninstall)
                                }
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(strings.pinned)
                            PillButton(strings.allApps, Modifier.testTag("start_all_apps")) { page = StartPage.ALL_APPS }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 92.dp),
                            modifier = Modifier.fillMaxSize().padding(top = 12.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(BuiltInStartApps) { type ->
                                AppTile(label = builtInLabel(type, strings), onClick = { onOpenBuiltIn(type) }) {
                                    BuiltInAppIcon(type, 32.dp)
                                }
                            }
                            items(pinnedApps, key = { it.key }) { app ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Box {
                                    AppTile(
                                        label = app.label,
                                        onClick = { onLaunchApp(app) },
                                        onLongClick = { menuOpen = true }
                                    ) { InstalledAppIcon(app, 32.dp) }
                                    AppContextMenu(
                                        expanded = menuOpen,
                                        onDismiss = { menuOpen = false },
                                        app = app,
                                        isPinnedStart = true,
                                        isPinnedTaskbar = app.key in pinnedTaskbar,
                                        onTogglePinStart, onTogglePinTaskbar, onAddToDesktop, onAppInfo, onUninstall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Footer: user + power
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(Color(0x66101626).tone)
                    .padding(horizontal = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onUserClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp).testTag("start_user"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF3A6EA5)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(userName.take(1).uppercase(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(userName, color = Color.White, fontSize = 12.sp)
                }

                var powerMenu by remember { mutableStateOf(false) }
                Box {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { powerMenu = true }
                            .testTag("start_power"),
                        contentAlignment = Alignment.Center
                    ) {
                        PowerGlyph(color = Color(0xFFE4E7F0).tone, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(
                        expanded = powerMenu,
                        onDismissRequest = { powerMenu = false },
                        modifier = Modifier.background(Color(0xFF263048).tone)
                    ) {
                        listOf(
                            PowerAction.LOCK to strings.lock,
                            PowerAction.SIGN_OUT to strings.signOut,
                            PowerAction.RESTART to strings.restart,
                            PowerAction.SHUT_DOWN to strings.shutDown,
                        ).forEach { (action, label) ->
                            DropdownMenuItem(
                                text = { Text(label, color = Color.White, fontSize = 13.sp) },
                                onClick = {
                                    powerMenu = false
                                    onPower(action)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun PillButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 11.sp,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0x1FFFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(if (onLongClick != null) Modifier.onRightClick(onLongClick) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(if (onLongClick != null) Modifier.onRightClick(onLongClick) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        icon()
        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InstalledAppListRow(
    app: InstalledApp,
    pinnedStart: List<String>,
    pinnedTaskbar: List<String>,
    onLaunchApp: (InstalledApp) -> Unit,
    onTogglePinStart: (InstalledApp) -> Unit,
    onTogglePinTaskbar: (InstalledApp) -> Unit,
    onAddToDesktop: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        AppListRow(label = app.label, onClick = { onLaunchApp(app) }, onLongClick = { menuOpen = true }) {
            InstalledAppIcon(app, 28.dp)
        }
        AppContextMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            app = app,
            isPinnedStart = app.key in pinnedStart,
            isPinnedTaskbar = app.key in pinnedTaskbar,
            onTogglePinStart, onTogglePinTaskbar, onAddToDesktop, onAppInfo, onUninstall
        )
    }
}

@Composable
fun AppContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    app: InstalledApp,
    isPinnedStart: Boolean,
    isPinnedTaskbar: Boolean,
    onTogglePinStart: (InstalledApp) -> Unit,
    onTogglePinTaskbar: (InstalledApp) -> Unit,
    onAddToDesktop: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onUninstall: (InstalledApp) -> Unit,
) {
    val strings = LocalStrings.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(Color(0xFF263048).tone)
    ) {
        JumpListEntries(app.packageName, onDismiss)
        MenuEntry(
            if (isPinnedStart) strings.unpinFromStart else strings.pinToStart, onDismiss,
            icon = Icons.Outlined.PushPin, tag = "app_menu_pin_start"
        ) { onTogglePinStart(app) }
        MenuEntry(
            if (isPinnedTaskbar) strings.unpinFromTaskbar else strings.pinToTaskbar, onDismiss,
            icon = Icons.Outlined.ViewDay, tag = "app_menu_pin_taskbar"
        ) { onTogglePinTaskbar(app) }
        MenuEntry(strings.addToDesktop, onDismiss, icon = Icons.Outlined.DesktopWindows, tag = "app_menu_desktop") { onAddToDesktop(app) }
        val external by SecondScreen.display.collectAsState()
        if (external != null) {
            val second = secondScreenStrings()
            val context = LocalContext.current
            MenuEntry(second.openThere, onDismiss, icon = Icons.Outlined.Cast, tag = "app_menu_second_screen") {
                if (!SecondScreen.open(context, app)) Toast.makeText(context, second.notAllowed, Toast.LENGTH_SHORT).show()
            }
        }
        HorizontalDivider(color = Color(0x22FFFFFF))
        MenuEntry(strings.appInfo, onDismiss, icon = Icons.Outlined.Info) { onAppInfo(app) }
        val shizuku by ShizukuShell.state.collectAsState()
        if (shizuku == ShizukuShell.State.READY) {
            MenuEntry(
                if (strings === IndonesianStrings) "Paksa berhenti" else "Force stop", onDismiss,
                icon = Icons.Outlined.Block, tag = "app_menu_force_stop"
            ) { ShizukuShell.forceStop(app.packageName); AppWindows.markClosed(app.packageName) }
            MenuEntry(
                if (strings === IndonesianStrings) "Hapus data" else "Clear data", onDismiss,
                icon = Icons.Outlined.CleaningServices, tag = "app_menu_clear_data"
            ) { AppDataClear.pending.value = app }
        }
        MenuEntry(strings.uninstall, onDismiss, color = Color(0xFFFF8A80), icon = Icons.Outlined.Delete) { onUninstall(app) }
    }
}

/** "Clear data" asks first: it cannot be undone. The dialog lives on the desktop, not in the closing menu. */
object AppDataClear {
    val pending = kotlinx.coroutines.flow.MutableStateFlow<InstalledApp?>(null)
}

@Composable
fun ClearDataDialogHost() {
    val app by AppDataClear.pending.collectAsState()
    val target = app ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    val id = LocalStrings.current === IndonesianStrings
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { AppDataClear.pending.value = null },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DialogFrame {
            Text(
                if (id) "Hapus semua data ${target.label}?" else "Clear all data of ${target.label}?",
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
            )
            Text(
                if (id) "Akun, pengaturan, file, dan database aplikasi ini dihapus permanen, seperti baru dipasang. Tindakan ini tidak bisa dibatalkan."
                else "This app's accounts, settings, files and databases are deleted for good, as if freshly installed. This can't be undone.",
                color = Color(0xFFD5DCEA).tone, fontSize = 12.sp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                DialogButton(if (id) "Batal" else "Cancel", primary = false, tag = "clear_data_cancel") { AppDataClear.pending.value = null }
                DialogButton(if (id) "Hapus data" else "Clear data", primary = true, tag = "clear_data_confirm") {
                    AppDataClear.pending.value = null
                    AppWindows.markClosed(target.packageName)
                    ShizukuShell.clearData(target.packageName) { ok ->
                        android.widget.Toast.makeText(
                            context,
                            when {
                                ok && id -> "Data ${target.label} dihapus"
                                ok -> "${target.label} data cleared"
                                id -> "Gagal menghapus data"
                                else -> "Couldn't clear data"
                            },
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }
}

@Composable
fun MenuEntry(
    label: String,
    onDismiss: () -> Unit,
    color: Color = Color.White,
    icon: ImageVector? = null,
    tag: String? = null,
    action: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, color = color, fontSize = 13.sp) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, tint = color, modifier = Modifier.size(16.dp)) } },
        modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        onClick = {
            onDismiss()
            action()
        }
    )
}

/** Default Start pins on first run: common apps matched by name, so it works across OEM skins. */
fun defaultStartPins(apps: List<InstalledApp>): List<String> {
    val wanted = listOf(
        "chrome", "play store", "youtube", "whatsapp", "camera", "kamera", "gallery", "galeri",
        "files", "file manager", "settings", "setelan", "pengaturan", "gmail", "maps", "calendar", "kalender"
    )
    return wanted.flatMap { word -> apps.filter { it.label.lowercase() == word || it.label.lowercase().startsWith("$word ") } }
        .distinctBy { it.key }
        .take(12)
        .map { it.key }
}

/** A mouse or touchpad right-click does what a long press does (the app's menu), and does not also click. */
internal fun Modifier.onRightClick(action: () -> Unit): Modifier = pointerInput(action) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                e.changes.forEach { it.consume() }
                action()
                // Swallow the rest of this press so the item is not opened on release
                while (true) {
                    val next = awaitPointerEvent(PointerEventPass.Initial)
                    next.changes.forEach { it.consume() }
                    if (next.changes.all { !it.pressed }) break
                }
            }
        }
    }
}

package com.bilhaqtech.win11launcher

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Check
import android.app.Activity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.unit.sp
import com.bilhaqtech.win11launcher.browser.BrowserContent
import com.bilhaqtech.win11launcher.browser.BrowserSession
import com.bilhaqtech.win11launcher.browser.BrowserTabStrip
import com.bilhaqtech.win11launcher.browser.BrowserTitleBarColor
import com.bilhaqtech.win11launcher.browser.BrowserProfile
import com.bilhaqtech.win11launcher.browser.BrowserProfilePicker
import com.bilhaqtech.win11launcher.browser.BrowserProfiles
import com.bilhaqtech.win11launcher.browser.PrivateTitleBarColor
import com.bilhaqtech.win11launcher.browser.ProfileKind
import com.bilhaqtech.win11launcher.browser.browserStringsFor
import com.bilhaqtech.win11launcher.terminal.TerminalContent
import com.bilhaqtech.win11launcher.terminal.TerminalSession
import com.bilhaqtech.win11launcher.terminal.terminalStringsFor
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val keyboardGuard by lazy { HardwareKeyboardGuard(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLog.install(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        setContent {
            Win11Theme {
                Windows11SimulatorApp()
            }
        }
        keyboardGuard.attach()
        handleViewIntent(intent)
    }

    /** Links opened from other apps (when this is the default browser) open in the built-in browser. */
    private fun handleViewIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW && (data.scheme == "http" || data.scheme == "https")) {
            HomeEvents.openUrl.tryEmit(data.toString())
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        keyboardGuard.refresh() // Bluetooth keyboard connected / disconnected
        hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        ShadeGuard.desktopVisible = true
    }

    override fun onStop() {
        ShadeGuard.desktopVisible = false
        super.onStop()
    }

    override fun onDestroy() {
        keyboardGuard.detach()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while the desktop is already showing: close menus (like pressing Win+D)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) HomeEvents.homePressed.tryEmit(Unit)
        handleViewIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Some OEM skins (e.g. HiOS on Tecno tablets) bring the bars back after dialogs/toasts.
        if (hasFocus) {
            hideSystemBars()
            keyboardGuard.refresh()
        }
    }

    // Full-screen desktop: the simulated taskbar replaces the system navigation bar.
    // Swiping from the screen edge shows the system bars temporarily.
    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

/** Events from the activity to the Compose desktop. */
object HomeEvents {
    val homePressed = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Replays the last link so one opened before the desktop is ready isn't lost. */
    val openUrl = kotlinx.coroutines.flow.MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 1)
    /** Android's shade was pulled down on the desktop (or the top edge swiped): show ours instead. */
    val openNotifications = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Android's Recents was opened on the desktop: show Task View instead. */
    val openTaskView = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

// Height of the simulated Windows taskbar.
val TaskbarHeight = 48.dp

/** Window id of the first browser window; other profiles open as "BROWSER:<profile id>". */
const val MAIN_BROWSER = "BROWSER"

// Default (non-maximized) window size, scaled to the screen: compact on phones,
// roomy on tablets such as an 11" 2000x1200 panel (~1333x800 dp in landscape).
fun defaultWindowSize(screenWidth: Dp, screenHeight: Dp, type: WindowType? = null): DpSize {
    if (type == WindowType.TERMINAL) {
        return DpSize(
            (screenWidth * 0.6f).coerceIn(360.dp, 900.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.68f).coerceIn(320.dp, 600.dp).coerceAtMost(screenHeight - TaskbarHeight - 16.dp)
        )
    }
    if (type == WindowType.BROWSER) {
        return DpSize(
            (screenWidth * 0.75f).coerceIn(360.dp, 1100.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.85f).coerceAtMost(screenHeight - TaskbarHeight - 16.dp)
        )
    }
    val width = (screenWidth * 0.45f).coerceIn(320.dp, 640.dp).coerceAtMost(screenWidth - 16.dp)
    val height = (screenHeight * 0.72f).coerceIn(400.dp, 620.dp).coerceAtMost(screenHeight - TaskbarHeight - 16.dp)
    return DpSize(width, height)
}

// Keeps at least the title bar of a window reachable so it can never be dragged out of reach.
fun clampWindowPosition(x: Dp, y: Dp, size: DpSize, screenWidth: Dp, screenHeight: Dp): Pair<Dp, Dp> {
    val minVisible = 96.dp
    val clampedX = x.coerceIn(minVisible - size.width, (screenWidth - minVisible).coerceAtLeast(0.dp))
    val clampedY = y.coerceIn(0.dp, (screenHeight - TaskbarHeight - 38.dp).coerceAtLeast(0.dp))
    return clampedX to clampedY
}

@OptIn(ExperimentalAnimationApi::class, FlowPreview::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun Windows11SimulatorApp() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val store = remember { DesktopStore(context) }
    val saved = remember { store.load() }

    // Wallpaper and Personalization state (restored from the previous session if any)
    var wallpaperTheme by remember { mutableStateOf(saved?.wallpaperTheme ?: WallpaperTheme.BLOOM_DARK) }
    var iconSize by remember { mutableStateOf(saved?.iconSize ?: IconSize.MEDIUM) }

    // Installed Android apps and pins (Start menu / taskbar)
    val installedApps = rememberInstalledApps()
    val appsByKey = remember(installedApps) { installedApps.associateBy { it.key } }
    val pinnedStart = remember { (saved?.pinnedStart ?: emptyList()).toMutableStateList() }
    val pinnedTaskbar = remember { (saved?.pinnedTaskbar ?: emptyList()).toMutableStateList() }
    var pinsInitialized by remember { mutableStateOf(saved?.pinsInitialized ?: false) }
    LaunchedEffect(installedApps) {
        if (!pinsInitialized && installedApps.isNotEmpty()) {
            pinnedStart.addAll(defaultStartPins(installedApps))
            pinsInitialized = true
        }
    }
    var startMenuFocusSearch by remember { mutableStateOf(false) }

    // UI language (English / Indonesian), defaults to the device language on first launch
    var language by remember { mutableStateOf(saved?.language ?: AppLanguage.fromSystem()) }
    val strings = stringsFor(language)

    // Desktop virtual file system state
    val desktopFiles = remember {
        saved?.desktopFiles?.toMutableStateList() ?: mutableStateListOf(
            DesktopFile("this_pc", strings.thisPc, "", isSystem = true, type = DesktopFileType.THIS_PC),
            DesktopFile("recycle_bin", strings.recycleBin, "", isSystem = true, type = DesktopFileType.RECYCLE_BIN),
            DesktopFile(README_FILE_ID, strings.readmeFileName, strings.readmeContent, type = DesktopFileType.NOTEPAD)
        )
    }

    // List of deleted files inside Recycle Bin
    val recycleBinFiles = remember {
        saved?.recycleBinFiles?.toMutableStateList() ?: mutableStateListOf<DesktopFile>()
    }

    // Active opened window state
    val openWindows = remember { mutableStateListOf<OpenWindow>() }
    // Built-in browser: created when its window opens, freed when it closes
    // One browser session per window (each profile, Incognito and Guest has its own window)
    val browserSessions = remember { mutableStateMapOf<String, BrowserSession>() }
    val browserProfiles = remember { BrowserProfiles(context) }
    // Filled in once openWindow exists; sessions call it to open another profile's window
    val openProfileHolder = remember { arrayOf<(BrowserProfile, Boolean) -> Unit>({ _, _ -> }) }
    fun newBrowserSession(profile: BrowserProfile, fresh: Boolean) = BrowserSession(context, profile).also { s ->
        s.onOpenProfile = { other -> openProfileHolder[0](other, !other.ephemeral && browserProfiles.account(other) == null) }
        if (fresh) s.showProfilePanel = true
        if (!profile.ephemeral) browserProfiles.lastUsedId = profile.id
    }
    var terminalSession by remember { mutableStateOf<TerminalSession?>(null) }
    // The activity is going away for good: free pages, timers and the shell instead of leaking them
    DisposableEffect(Unit) {
        onDispose {
            browserSessions.values.forEach { it.closeAll() }
            browserSessions.clear()
            terminalSession?.close()
        }
    }
    var focusedWindowId by remember { mutableStateOf<String?>(null) }

    // Overlay indicators
    var isStartMenuOpen by remember { mutableStateOf(false) }
    var isActionCenterOpen by remember { mutableStateOf(false) }
    var isTaskViewOpen by remember { mutableStateOf(false) }
    var isHiddenIconsOpen by remember { mutableStateOf(false) }
    var chevronCenterPx by remember { mutableStateOf(Float.NaN) }
    val trayStatus = rememberTrayStatus()
    val runningAppPackages by AppWindows.running.collectAsState()
    val visibleAppWindows by AppWindows.visible.collectAsState()
    var nightLightEnabled by remember { mutableStateOf(saved?.nightLightEnabled ?: false) }
    var isShuttingDown by remember { mutableStateOf(false) }

    // While another launcher is the home app, Home (and Android after any crash) goes back to it:
    // ask to become the default, and check again each time the desktop comes back
    var isDefaultHome by remember { mutableStateOf(HomeRole.isDefault(context)) }
    var homeBannerHidden by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultHome = HomeRole.isDefault(context)
                // Back on the desktop: forget apps that quit while we were away
                AppWindows.pruneExited(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Desktop interaction
    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedIconId by remember { mutableStateOf<String?>(null) }

    // Device notifications (needs notification access) and the toast banner for new ones
    val deviceNotifications by NotificationHub.notifications.collectAsState()
    var notificationToast by remember { mutableStateOf<WinNotification?>(null) }
    var lastToast by remember { mutableStateOf<WinNotification?>(null) } // kept during the exit animation
    LaunchedEffect(Unit) {
        NotificationHub.posted.collect {
            notificationToast = it
            lastToast = it
        }
    }
    LaunchedEffect(notificationToast) {
        if (notificationToast != null) {
            delay(6000)
            notificationToast = null
        }
    }

    // Keep the lock screen service running if the user turned it on (HiOS may stop it)
    LaunchedEffect(Unit) {
        if (LockScreenPrefs.isEnabled(context)) LockScreenService.start(context)
    }

    // Persist desktop changes (debounced) so files and settings survive closing the app
    LaunchedEffect(store) {
        snapshotFlow {
            DesktopStore.Snapshot(
                desktopFiles = desktopFiles.toList(),
                recycleBinFiles = recycleBinFiles.toList(),
                wallpaperTheme = wallpaperTheme,
                iconSize = iconSize,
                nightLightEnabled = nightLightEnabled,
                language = language,
                pinnedStart = pinnedStart.toList(),
                pinnedTaskbar = pinnedTaskbar.toList(),
                pinsInitialized = pinsInitialized
            )
        }
            .drop(1) // nothing changed yet on first emission
            .distinctUntilChanged()
            .debounce(300)
            .collect { store.save(it) }
    }
    // Final save when the activity goes away (shutdown, back, process going to background)
    DisposableEffect(store) {
        onDispose {
            store.save(
                DesktopStore.Snapshot(
                    desktopFiles.toList(), recycleBinFiles.toList(), wallpaperTheme, iconSize, nightLightEnabled, language,
                    pinnedStart.toList(), pinnedTaskbar.toList(), pinsInitialized
                )
            )
        }
    }

    // Real System Tickers: Time and Battery
    var currentSystemTime by remember { mutableStateOf("00:00") }
    var currentSystemDate by remember { mutableStateOf("") }
    var batteryLevel by remember { mutableStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            // Follows the device's 12/24-hour setting, like the Windows clock follows regional settings
            val pattern = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
            currentSystemTime = SimpleDateFormat(pattern, Locale.getDefault()).format(now)
            currentSystemDate = java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(now)
            // Wake right as the minute changes instead of polling, so the clock is never late
            delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
        }
    }

    // Register active battery receiver
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                batteryLevel = if (level != -1 && scale != -1) (level * 100 / scale.toFloat()).toInt() else 100
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(receiver, filter)
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    val changeLanguage: (AppLanguage) -> Unit = { newLanguage ->
        val old = stringsFor(language)
        val new = stringsFor(newLanguage)
        val index = desktopFiles.indexOfFirst { it.id == README_FILE_ID }
        if (index != -1 && desktopFiles[index].content == old.readmeContent) {
            desktopFiles[index] = desktopFiles[index].copy(name = new.readmeFileName, content = new.readmeContent)
            // keep an open, unedited readme window in sync too
            val w = openWindows.indexOfFirst { it.associatedFileId == README_FILE_ID }
            if (w != -1 && openWindows[w].draftContent == old.readmeContent) {
                openWindows[w] = openWindows[w].copy(title = new.readmeFileName, draftContent = new.readmeContent)
            }
        }
        language = newLanguage
    }

    // Double tap detector
    var lastIconClickTime by remember { mutableStateOf(0L) }
    var lastIconClickId by remember { mutableStateOf<String?>(null) }

    // Functions to interact with windows
    val openWindow: (WindowType, String?, String) -> Unit = { type, associatedId, defaultName ->
        // The first browser window asks who is using it (once someone is signed in), else opens the last profile
        if (type == WindowType.BROWSER && associatedId == null && MAIN_BROWSER !in browserSessions &&
            openWindows.none { it.id == MAIN_BROWSER } && !browserProfiles.shouldShowPicker()
        ) browserSessions[MAIN_BROWSER] = newBrowserSession(browserProfiles.lastUsed(), false)
        if (type == WindowType.TERMINAL && terminalSession == null) terminalSession = TerminalSession(context)
        val windowId = associatedId ?: type.name
        val existingIndex = openWindows.indexOfFirst { win -> win.id == windowId }
        
        if (existingIndex != -1) {
            // Minimize check
            val existing = openWindows[existingIndex]
            if (existing.isMinimized) {
                openWindows[existingIndex] = existing.copy(isMinimized = false)
            }
            focusedWindowId = windowId
        } else {
            // Open new window
            val contentDraft = if (type == WindowType.NOTEPAD && associatedId != null) {
                desktopFiles.find { it.id == associatedId }?.content ?: ""
            } else ""

            openWindows.add(
                OpenWindow(
                    id = windowId,
                    title = defaultName,
                    type = type,
                    associatedFileId = associatedId,
                    draftContent = contentDraft,
                    // The browser starts big, like on Windows
                    isMaximized = type == WindowType.BROWSER,
                    // Start right of the desktop icon column so icons stay reachable; cascade new windows
                    xDp = iconSize.dp + 72.dp + (openWindows.size * 28).dp,
                    yDp = (48 + openWindows.size * 28).dp
                )
            )
            focusedWindowId = windowId
        }
        isStartMenuOpen = false
    }

    val closeWindow: (String) -> Unit = { id ->
        browserSessions.remove(id)?.closeAll()
        if (openWindows.any { it.id == id && it.type == WindowType.TERMINAL }) {
            terminalSession?.close()
            terminalSession = null
        }
        openWindows.removeAll { it.id == id }
        if (focusedWindowId == id) {
            focusedWindowId = openWindows.lastOrNull()?.id
        }
    }

    // Closing Notepad with unsaved text asks first, like Windows
    var pendingClose by remember { mutableStateOf<String?>(null) }
    val requestClose: (String) -> Unit = { id ->
        val w = openWindows.firstOrNull { it.id == id }
        if (w != null && w.isUnsaved(desktopFiles)) {
            val i = openWindows.indexOf(w)
            if (w.isMinimized) openWindows[i] = w.copy(isMinimized = false)
            focusedWindowId = id
            pendingClose = id
        } else closeWindow(id)
    }

    // Opens a profile's own browser window, or focuses it if it is already open
    openProfileHolder[0] = { profile, fresh ->
        val existing = browserSessions.entries.firstOrNull { it.value.profile.id == profile.id }?.key
        val title = when (profile.kind) {
            ProfileKind.INCOGNITO -> "${strings.browser} – Incognito"
            ProfileKind.GUEST -> "${strings.browser} – ${browserStringsFor(language).guest}"
            ProfileKind.NORMAL -> "${strings.browser} – ${browserProfiles.displayName(profile, browserStringsFor(language).person)}"
        }
        if (existing != null) openWindow(WindowType.BROWSER, existing.takeIf { it != MAIN_BROWSER }, title)
        else {
            val id = if (openWindows.none { it.id == MAIN_BROWSER }) MAIN_BROWSER else "$MAIN_BROWSER:${profile.id}"
            browserSessions[id] = newBrowserSession(profile, fresh)
            openWindow(WindowType.BROWSER, id.takeIf { it != MAIN_BROWSER }, title)
        }
    }
    val pickProfile: (String, BrowserProfile, Boolean) -> Unit = { windowId, profile, fresh ->
        val existing = browserSessions.entries.firstOrNull { it.value.profile.id == profile.id }?.key
        if (existing != null) {
            closeWindow(windowId)
            openProfileHolder[0](profile, fresh)
        } else browserSessions[windowId] = newBrowserSession(profile, fresh)
    }

    val focusWindow: (String) -> Unit = { id ->
        focusedWindowId = id
        val index = openWindows.indexOfFirst { it.id == id }
        if (index != -1 && index != openWindows.size - 1) {
            val win = openWindows.removeAt(index)
            openWindows.add(win)
        }
    }

    // Back button closes menus, then the focused window. On the bare desktop it does nothing,
    // like a real home screen (use Start > Power to sign out).
    BackHandler {
        when {
            isTaskViewOpen -> isTaskViewOpen = false
            isStartMenuOpen -> isStartMenuOpen = false
            isActionCenterOpen -> isActionCenterOpen = false
            isHiddenIconsOpen -> isHiddenIconsOpen = false
            showContextMenu -> showContextMenu = false
            focusedWindowId != null -> {
                // Back means "previous page" in the browser; elsewhere it tucks the window away.
                // It never closes a window, so unsaved text and open tabs are not lost by accident.
                val id = focusedWindowId!!
                val session = browserSessions[id]
                val tab = session?.activeTab
                val index = openWindows.indexOfFirst { it.id == id }
                if (session != null && tab != null && !tab.isNewTab) session.back(tab)
                else if (index != -1) {
                    openWindows[index] = openWindows[index].copy(isMinimized = true)
                    focusedWindowId = openWindows.lastOrNull { !it.isMinimized && it.id != id }?.id
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.openTaskView.collect {
            isTaskViewOpen = true
            isStartMenuOpen = false
            isActionCenterOpen = false
            isHiddenIconsOpen = false
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.openNotifications.collect {
            isActionCenterOpen = true
            isStartMenuOpen = false
            isHiddenIconsOpen = false
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.homePressed.collect {
            isTaskViewOpen = false
            isStartMenuOpen = false
            isActionCenterOpen = false
            isHiddenIconsOpen = false
            showContextMenu = false
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.openUrl.collect { url ->
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            HomeEvents.openUrl.resetReplayCache()
            isStartMenuOpen = false
            openWindow(WindowType.BROWSER, null, strings.browser)
            val session = browserSessions[focusedWindowId] ?: browserSessions[MAIN_BROWSER] ?: browserSessions.values.firstOrNull()
                ?: newBrowserSession(browserProfiles.lastUsed(), false).also { browserSessions[MAIN_BROWSER] = it }
            val tab = session.activeTab
            if (tab != null && tab.isNewTab) session.navigate(tab, url) else session.newTab(url)
        }
    }

    // Taskbar button behaviour for a window: restore if minimized, minimize if focused, else focus.
    val toggleWindowFromTaskbar: (String) -> Unit = { id ->
        val index = openWindows.indexOfFirst { it.id == id }
        if (index != -1) {
            val w = openWindows[index]
            when {
                w.isMinimized -> {
                    openWindows[index] = w.copy(isMinimized = false)
                    focusWindow(id)
                }
                focusedWindowId == id -> {
                    openWindows[index] = w.copy(isMinimized = true)
                    focusedWindowId = openWindows.lastOrNull { !it.isMinimized && it.id != id }?.id
                }
                else -> focusWindow(id)
            }
        }
        isStartMenuOpen = false
        isActionCenterOpen = false
    }
    val openBuiltIn: (WindowType) -> Unit = { type ->
        val existing = openWindows.firstOrNull { it.type == type }
        if (existing != null) toggleWindowFromTaskbar(existing.id)
        else openWindow(type, null, builtInLabel(type, strings))
    }
    val launchApp: (InstalledApp) -> Unit = { app ->
        isStartMenuOpen = false
        if (!AppsRepository.launch(context, app)) {
            Toast.makeText(context, strings.appCouldNotOpen(app.label), Toast.LENGTH_SHORT).show()
        }
    }
    // Terminal `start <link | app>` and `exit`
    terminalSession?.let { term ->
        term.onExit = { closeWindow(WindowType.TERMINAL.name) }
        term.onStart = { target ->
            val app = installedApps.firstOrNull { it.packageName == target }
                ?: installedApps.firstOrNull { it.label.equals(target, ignoreCase = true) }
            when {
                app != null -> launchApp(app)
                target.contains("://") || target.contains('.') && !target.contains(' ') ->
                    HomeEvents.openUrl.tryEmit(if (target.contains("://")) target else "https://$target")
                else -> Toast.makeText(context, strings.appCouldNotOpen(target), Toast.LENGTH_SHORT).show()
            }
        }
    }
    val togglePin: (androidx.compose.runtime.snapshots.SnapshotStateList<String>, InstalledApp) -> Unit = { list, app ->
        if (app.key in list) list.remove(app.key) else list.add(app.key)
    }
    val addAppToDesktop: (InstalledApp) -> Unit = { app ->
        if (desktopFiles.none { it.type == DesktopFileType.APP_SHORTCUT && it.content == app.key }) {
            desktopFiles.add(
                DesktopFile(
                    id = "app_${app.key.hashCode()}_${System.currentTimeMillis()}",
                    name = app.label,
                    content = app.key,
                    type = DesktopFileType.APP_SHORTCUT
                )
            )
        }
        Toast.makeText(context, strings.fileAddedToast(app.label), Toast.LENGTH_SHORT).show()
    }

    CompositionLocalProvider(LocalStrings provides strings) {
    // Container filling full screen
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Swipe down from the top edge opens the Windows notification center (Android's shade is replaced)
            .topEdgeSwipe(enabled = remember { ShadeGuard.isEnabled(context) }) {
                isActionCenterOpen = true
                isStartMenuOpen = false
                isHiddenIconsOpen = false
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        selectedIconId = null
                        showContextMenu = false
                        isStartMenuOpen = false
                        isActionCenterOpen = false
                        isHiddenIconsOpen = false
                    },
                    onLongPress = { offset ->
                        showContextMenu = true
                        contextMenuOffset = offset
                    }
                )
            }
    ) {
        // 1. Windows 11 Animated Wallpaper background
        DesktopWallpaper(theme = wallpaperTheme)

        // 2. Desktop Files Grid (Column-based wrap)
        val desktopTopPx = with(LocalDensity.current) { 40.dp.toPx() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp, bottom = 80.dp)
                // Right-click with a mouse or touchpad opens the desktop menu, like on Windows
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                val p = e.changes.first().position
                                contextMenuOffset = Offset(p.x, p.y + desktopTopPx)
                                showContextMenu = true
                                isStartMenuOpen = false
                                isActionCenterOpen = false
                                isHiddenIconsOpen = false
                                e.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
        ) {
            // Icons fill top-to-bottom, then wrap into the next column (like Windows),
            // so many files never run off the bottom of a landscape tablet screen.
            FlowColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                desktopFiles.toList().forEach { file ->
                    val isSelected = selectedIconId == file.id
                    val isRecycleNotEmpty = file.id == "recycle_bin" && recycleBinFiles.isNotEmpty()
                    val shortcutApp = if (file.type == DesktopFileType.APP_SHORTCUT) appsByKey[file.content] else null
                    var iconMenuOpen by remember { mutableStateOf(false) }

                    val openItem: () -> Unit = {
                        when (file.type) {
                            DesktopFileType.THIS_PC -> openWindow(WindowType.THIS_PC, null, strings.thisPc)
                            DesktopFileType.RECYCLE_BIN -> openWindow(WindowType.RECYCLE_BIN, null, strings.recycleBin)
                            DesktopFileType.NOTEPAD -> openWindow(WindowType.NOTEPAD, file.id, file.name)
                            DesktopFileType.FOLDER -> {}
                            DesktopFileType.APP_SHORTCUT ->
                                if (shortcutApp != null) launchApp(shortcutApp)
                                else Toast.makeText(context, strings.appCouldNotOpen(file.name), Toast.LENGTH_SHORT).show()
                        }
                    }

                    Box {
                    Column(
                        modifier = Modifier
                            .width(iconSize.dp + 32.dp) // room for the icon + padding at every icon size
                            .testTag("file_shortcut_${file.id}")
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color(0x33FFFFFF) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color(0x44FFFFFF) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    // Double tap only counts when both taps hit the same icon.
                                    if (lastIconClickId == file.id && now - lastIconClickTime < 400) {
                                        openItem()
                                    } else {
                                        selectedIconId = file.id
                                    }
                                    lastIconClickTime = now
                                    lastIconClickId = file.id
                                },
                                onLongClick = {
                                    selectedIconId = file.id
                                    iconMenuOpen = true
                                }
                            )
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.size(iconSize.dp), contentAlignment = Alignment.Center) {
                            when (file.type) {
                                DesktopFileType.THIS_PC -> WinIconThisPC(sizeDp = iconSize.dp)
                                DesktopFileType.RECYCLE_BIN -> WinIconRecycleBin(sizeDp = iconSize.dp, isEmpty = !isRecycleNotEmpty)
                                DesktopFileType.NOTEPAD -> WinIconNotepad(sizeDp = iconSize.dp)
                                DesktopFileType.FOLDER -> WinIconFolder(sizeDp = iconSize.dp)
                                DesktopFileType.APP_SHORTCUT ->
                                    if (shortcutApp != null) InstalledAppIcon(shortcutApp, iconSize.dp * 0.8f)
                                    else WinIconFolder(sizeDp = iconSize.dp)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = desktopFileDisplayName(file, strings),
                            style = TextStyle(
                                color = Color.White,
                                fontSize = iconSize.fontSize.sp,
                                fontWeight = FontWeight.Normal,
                                shadow = androidx.compose.ui.graphics.Shadow(
                                    color = Color.Black,
                                    offset = Offset(1f, 1f),
                                    blurRadius = 4f
                                )
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    // Long-press menu on a desktop icon
                    DropdownMenu(
                        expanded = iconMenuOpen,
                        onDismissRequest = { iconMenuOpen = false },
                        modifier = Modifier.background(Color(0xFF263048))
                    ) {
                        MenuEntry(strings.open, { iconMenuOpen = false }) { openItem() }
                        if (!file.isSystem) {
                            MenuEntry(strings.delete, { iconMenuOpen = false }, color = Color(0xFFFF8A80)) {
                                desktopFiles.removeAll { it.id == file.id }
                                if (file.type == DesktopFileType.NOTEPAD) {
                                    // Notes go to the Recycle Bin; app shortcuts are simply removed
                                    recycleBinFiles.add(file)
                                    openWindows.removeAll { it.associatedFileId == file.id }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        // 3. Render Windows Overlap on the Desktop Space
        openWindows.forEach { window ->
            if (!window.isMinimized) {
                DesktopWindowLayer(
                    window = window,
                    browserSession = browserSessions[window.id],
                    onPickProfile = { profile, fresh -> pickProfile(window.id, profile, fresh) },
                    terminalSession = terminalSession,
                    isFocused = focusedWindowId == window.id,
                    recycleBinSize = recycleBinFiles.size,
                    onFocus = { focusWindow(window.id) },
                    onClose = { requestClose(window.id) },
                    onMinimize = {
                        openWindows[openWindows.indexOfFirst { it.id == window.id }] = window.copy(isMinimized = true)
                    },
                    onMaximizeToggle = {
                        openWindows[openWindows.indexOfFirst { it.id == window.id }] = window.copy(isMaximized = !window.isMaximized)
                    },
                    onWindowDrag = { dx, dy ->
                        val index = openWindows.indexOfFirst { it.id == window.id }
                        if (index != -1 && !window.isMaximized) {
                            val win = openWindows[index]
                            val (nx, ny) = clampWindowPosition(
                                win.xDp + dx, win.yDp + dy,
                                defaultWindowSize(screenWidth, screenHeight, window.type), screenWidth, screenHeight
                            )
                            openWindows[index] = win.copy(xDp = nx, yDp = ny)
                        }
                    },
                    unsaved = window.isUnsaved(desktopFiles),
                    onDraftChange = { newDraft ->
                        val index = openWindows.indexOfFirst { it.id == window.id }
                        if (index != -1) {
                            openWindows[index] = openWindows[index].copy(draftContent = newDraft)
                        }
                    },
                    onSaveNotepad = { fileId, contentText ->
                        val index = desktopFiles.indexOfFirst { it.id == fileId }
                        if (index != -1) {
                            // The "unsaved" mark going away is the feedback, as in Windows Notepad
                            desktopFiles[index] = desktopFiles[index].copy(content = contentText)
                        }
                    },
                    onDeleteNotepad = { fileId ->
                        val fileIndex = desktopFiles.indexOfFirst { it.id == fileId }
                        if (fileIndex != -1) {
                            val fileObj = desktopFiles[fileIndex]
                            desktopFiles.removeAt(fileIndex)
                            recycleBinFiles.add(fileObj)
                            closeWindow(window.id)
                            Toast.makeText(context, strings.movedToRecycleBinToast(fileObj.name), Toast.LENGTH_SHORT).show()
                        }
                    },
                    recycleBinFiles = recycleBinFiles,
                    onEmptyRecycleBin = {
                        recycleBinFiles.clear()
                        Toast.makeText(context, strings.recycleBinEmptiedToast, Toast.LENGTH_SHORT).show()
                    },
                    language = language,
                    onLanguageChange = changeLanguage,
                    wallpaperTheme = wallpaperTheme,
                    onWallpaperChange = { wallpaperTheme = it },
                    iconSize = iconSize,
                    onIconSizeChange = { iconSize = it },
                    onRestoreRecycleBin = {
                        desktopFiles.addAll(recycleBinFiles)
                        recycleBinFiles.clear()
                        Toast.makeText(context, strings.filesRestoredToast, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Task View (replaces Android's Recents on the desktop); the taskbar stays on top of it
        if (isTaskViewOpen) {
            val runningApps = runningAppPackages.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } }
            val items = openWindows.map { TaskViewItem.Desktop(it) } + runningApps.map { TaskViewItem.App(it) }
            val focusedKey = visibleAppWindows.firstOrNull { it.focused }?.let { "a:" + it.packageName }
                ?: focusedWindowId?.let { "w:$it" }
            TaskView(
                items = items,
                focusedKey = focusedKey,
                onOpen = { item ->
                    isTaskViewOpen = false
                    when (item) {
                        is TaskViewItem.Desktop -> {
                            val i = openWindows.indexOfFirst { it.id == item.window.id }
                            if (i != -1 && openWindows[i].isMinimized) openWindows[i] = openWindows[i].copy(isMinimized = false)
                            focusWindow(item.window.id)
                        }
                        is TaskViewItem.App -> launchApp(item.app)
                    }
                },
                onClose = { item ->
                    when (item) {
                        is TaskViewItem.Desktop -> {
                            // Task View stays open, unless Notepad has to ask about unsaved text
                            if (item.window.isUnsaved(desktopFiles)) isTaskViewOpen = false
                            requestClose(item.window.id)
                        }
                        is TaskViewItem.App -> AppWindows.close(item.app.packageName)
                    }
                },
                onDismiss = { isTaskViewOpen = false },
                modifier = Modifier.padding(bottom = TaskbarHeight)
            )
        }

        // 4. Taskbar (centered buttons, running windows, system tray)
        Taskbar(
            openWindows = openWindows,
            focusedWindowId = focusedWindowId,
            pinnedApps = pinnedTaskbar.mapNotNull { appsByKey[it] },
            runningApps = runningAppPackages.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } },
            activeAppPackage = visibleAppWindows.firstOrNull()?.packageName,
            isStartOpen = isStartMenuOpen,
            isQuickPanelOpen = isActionCenterOpen,
            isHiddenIconsOpen = isHiddenIconsOpen,
            trayStatus = trayStatus,
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            time = currentSystemTime,
            date = currentSystemDate,
            notificationCount = deviceNotifications.size,
            onStart = {
                startMenuFocusSearch = false
                isStartMenuOpen = !isStartMenuOpen
                isActionCenterOpen = false
                isHiddenIconsOpen = false
            },
            onSearch = {
                startMenuFocusSearch = true
                isStartMenuOpen = true
                isActionCenterOpen = false
                isHiddenIconsOpen = false
            },
            onBuiltIn = openBuiltIn,
            onWindow = toggleWindowFromTaskbar,
            onLaunchApp = launchApp,
            onUnpinApp = { pinnedTaskbar.remove(it.key) },
            onRunningApp = { app ->
                // Like Windows: clicking the active app minimizes it, otherwise brings it to the front
                if (visibleAppWindows.firstOrNull()?.packageName == app.packageName) AppWindows.minimize(context)
                else launchApp(app)
            },
            onCloseApp = { app -> AppWindows.close(app.packageName) },
            onTray = {
                isActionCenterOpen = !isActionCenterOpen
                isStartMenuOpen = false
                isHiddenIconsOpen = false
            },
            onChevronPositioned = { chevronCenterPx = it },
            isTaskViewOpen = isTaskViewOpen,
            onTaskView = {
                isTaskViewOpen = !isTaskViewOpen
                isStartMenuOpen = false
                isActionCenterOpen = false
                isHiddenIconsOpen = false
            },
            onHiddenIcons = {
                isHiddenIconsOpen = !isHiddenIconsOpen
                isStartMenuOpen = false
                isActionCenterOpen = false
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // 5. Windows 11 Start menu (centered above the taskbar)
        AnimatedVisibility(
            visible = isStartMenuOpen,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            ) { it / 3 } + fadeIn(),
            exit = slideOutVertically { it / 3 } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = TaskbarHeight + 12.dp)
        ) {
            StartMenu(
                apps = installedApps,
                pinnedStart = pinnedStart,
                pinnedTaskbar = pinnedTaskbar,
                focusSearch = startMenuFocusSearch,
                onOpenBuiltIn = { type ->
                    isStartMenuOpen = false
                    openBuiltIn(type)
                },
                onLaunchApp = launchApp,
                onTogglePinStart = { togglePin(pinnedStart, it) },
                onTogglePinTaskbar = { togglePin(pinnedTaskbar, it) },
                onAddToDesktop = addAppToDesktop,
                onAppInfo = { AppsRepository.openAppInfo(context, it) },
                onUninstall = { AppsRepository.uninstall(context, it) },
                onPower = { action ->
                    isStartMenuOpen = false
                    when (action) {
                        // Real lock (screen off + Android keyguard) when the power service is on;
                        // otherwise show the Windows lock screen.
                        PowerAction.LOCK -> if (!PowerActions.lockDevice()) LockScreenActivity.show(context)
                        PowerAction.SIGN_OUT -> isShuttingDown = true
                        PowerAction.RESTART, PowerAction.SHUT_DOWN -> if (!PowerActions.openPowerMenu()) {
                            Toast.makeText(context, strings.powerNeedsAccessibility, Toast.LENGTH_LONG).show()
                            openWindow(WindowType.SETTINGS, null, strings.settings)
                        }
                    }
                },
                userName = strings.user
            )
        }

        // 6. Action Center System Panel Overlay (Bottom-Right Action Tray)
        AnimatedVisibility(
            visible = isActionCenterOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = TaskbarHeight + 12.dp, end = 12.dp)
        ) {
            ActionCenter(
                nightLightEnabled = nightLightEnabled,
                onNightLightToggle = { nightLightEnabled = it },
                batteryPercent = batteryLevel,
                isCharging = isCharging,
                maxHeight = screenHeight - TaskbarHeight - 24.dp
            )
        }

        // 6a. "Show hidden icons" flyout above the taskbar chevron
        val (hasUsageAccess, recentApps) = rememberRecentApps(isHiddenIconsOpen, installedApps)
        // Centre the flyout over the chevron, like Windows does
        val hiddenIconsEnd = if (chevronCenterPx.isNaN()) 150.dp else with(LocalDensity.current) {
            (screenWidth - chevronCenterPx.toDp() - HiddenIconsFlyoutWidth / 2).coerceAtLeast(8.dp)
        }
        AnimatedVisibility(
            visible = isHiddenIconsOpen,
            enter = slideInVertically { it / 4 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = TaskbarHeight + 8.dp, end = hiddenIconsEnd)
        ) {
            HiddenIconsFlyout(
                hasAccess = hasUsageAccess,
                apps = recentApps,
                onLaunch = { app ->
                    isHiddenIconsOpen = false
                    launchApp(app)
                },
                onAppInfo = { app ->
                    isHiddenIconsOpen = false
                    AppsRepository.openAppInfo(context, app)
                },
                onGrantAccess = { RecentAppsProvider.requestUsageAccess(context) }
            )
        }

        // 6b. Toast banner for new notifications (hidden while the panel itself is open)
        val toast = notificationToast
        AnimatedVisibility(
            visible = toast != null && !isActionCenterOpen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = TaskbarHeight + 12.dp, end = 12.dp)
        ) {
            lastToast?.let { n ->
                NotificationToast(
                    n,
                    onOpen = {
                        notificationToast = null
                        NotificationHub.open(context, n)
                    },
                    onClose = { notificationToast = null }
                )
            }
        }

        // 7. Desktop context menu (right-click / long press)
        if (showContextMenu) {
            DesktopContextMenu(
                offset = contextMenuOffset,
                wallpaperTheme = wallpaperTheme,
                onWallpaperChange = { wallpaperTheme = it },
                iconSize = iconSize,
                onIconSizeChange = { iconSize = it },
                onNewNotepadFile = {
                    // Pick the first free number so names never collide (even after deletes)
                    var number = 1
                    while (desktopFiles.any { it.name == "${strings.newTextFilePrefix}_$number.txt" }) number++
                    val newId = "new_txt_${System.currentTimeMillis()}"
                    val newName = "${strings.newTextFilePrefix}_$number.txt"
                    desktopFiles.add(
                        DesktopFile(
                            id = newId,
                            name = newName,
                            content = strings.newTextFileContent,
                            type = DesktopFileType.NOTEPAD
                        )
                    )
                    showContextMenu = false
                    Toast.makeText(context, strings.fileAddedToast(newName), Toast.LENGTH_SHORT).show()
                },
                onRefreshDesktop = {
                    // Quick flicker effect to represent refresh
                    selectedIconId = null
                    showContextMenu = false
                    Toast.makeText(context, strings.desktopRefreshedToast, Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showContextMenu = false }
            )
        }

        if (!isDefaultHome && !homeBannerHidden && !isShuttingDown) {
            DefaultHomeBanner(
                onSetDefault = { HomeRole.request(context) },
                onLater = { homeBannerHidden = true },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
            )
        }
        PermissionGuideDialog()

        pendingClose?.let { id ->
            val w = openWindows.firstOrNull { it.id == id }
            if (w == null) pendingClose = null
            else SaveChangesDialog(
                fileName = w.title,
                onSave = {
                    w.associatedFileId?.let { fid ->
                        val i = desktopFiles.indexOfFirst { it.id == fid }
                        if (i != -1) desktopFiles[i] = desktopFiles[i].copy(content = w.draftContent)
                    }
                    pendingClose = null
                    closeWindow(id)
                },
                onDontSave = { pendingClose = null; closeWindow(id) },
                onCancel = { pendingClose = null }
            )
        }

        // 8. Night light: warm tint over the desktop
        if (nightLightEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x35E0A124)) // translucent amber filter (purely visual, touches pass through)
            )
        }

        // 10. Sign out: "signing out" screen, then close every window and show the Windows sign-in screen
        if (isShuttingDown) {
            WindowsShutdownScreen(
                onShutdownFinish = {
                    isShuttingDown = false
                    // Close each window properly so browser tabs and the terminal shell are freed too
                    openWindows.map { it.id }.forEach(closeWindow)
                    openWindows.clear()
                    focusedWindowId = null
                    LockScreenActivity.show(context)
                }
            )
        }
    }
    }
}

@Composable
fun DesktopWallpaper(theme: WallpaperTheme) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val maxDim = maxOf(width, height)

        when (theme) {
            WallpaperTheme.BLOOM_DARK -> {
                // Windows 11 signature dark radial bloom
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2A4280), Color(0xFF101832), Color(0xFF060914)),
                        center = Offset(width * 0.5f, height * 0.4f),
                        radius = maxDim * 0.95f
                    )
                )

                // Background bloom ribbons
                val ribbon1 = Path().apply {
                    moveTo(width * 0.1f, height * 0.9f)
                    cubicTo(width * 0.25f, height * 0.35f, width * 0.7f, height * 0.4f, width * 0.9f, height * 0.85f)
                    cubicTo(width * 0.95f, height * 0.95f, width * 0.65f, height * 1.0f, width * 0.2f, height * 1.0f)
                    close()
                }
                drawPath(
                    path = ribbon1,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x5500A2ED), Color(0x187B52F9)),
                        start = Offset(width * 0.3f, height * 0.4f),
                        end = Offset(width * 0.8f, height * 0.9f)
                    )
                )

                val ribbon2 = Path().apply {
                    moveTo(width * 0.25f, height * 0.82f)
                    cubicTo(width * 0.45f, height * 0.42f, width * 0.8f, height * 0.35f, width * 0.95f, height * 0.65f)
                    cubicTo(width * 1.0f, height * 0.8f, width * 0.85f, height * 0.95f, width * 0.4f, height * 0.95f)
                    close()
                }
                drawPath(
                    path = ribbon2,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x3A8F4DFF), Color(0x0CC0392B)),
                        start = Offset(width * 0.4f, height * 0.45f),
                        end = Offset(width * 0.9f, height * 0.85f)
                    )
                )
            }
            WallpaperTheme.BLOOM_LIGHT -> {
                // Windows 11 light blue backdrop
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFD9E9FC), Color(0xFFC7DCF8), Color(0xFFAEC6E8)),
                        center = Offset(width * 0.6f, height * 0.3f),
                        radius = maxDim * 1.05f
                    )
                )

                val lightRibbon = Path().apply {
                    moveTo(width * 0.15f, height * 0.95f)
                    cubicTo(width * 0.35f, height * 0.45f, width * 0.75f, height * 0.4f, width * 0.9f, height * 0.75f)
                    cubicTo(width * 0.95f, height * 0.85f, width * 0.78f, height * 0.95f, width * 0.35f, height * 0.95f)
                    close()
                }
                drawPath(
                    path = lightRibbon,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x6A91D3FF), Color(0x2A6258E2)),
                        start = Offset(width * 0.3f, height * 0.45f),
                        end = Offset(width * 0.85f, height * 0.85f)
                    )
                )
            }
            WallpaperTheme.GLOW_PURPLE -> {
                // Vibrant Aurora Glow Purple
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF5A2578), Color(0xFF1B082E), Color(0xFF0B0314)),
                        center = Offset(width * 0.5f, height * 0.35f),
                        radius = maxDim * 1.0f
                    )
                )

                val purpleRibbon = Path().apply {
                    moveTo(0f, height * 0.65f)
                    cubicTo(width * 0.4f, height * 0.25f, width * 0.7f, height * 0.85f, width, height * 0.55f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(
                    path = purpleRibbon,
                    brush = Brush.verticalGradient(listOf(Color(0x4AE841B8), Color(0x133742FA)))
                )
            }
            WallpaperTheme.WAVES_EMERALD -> {
                // Calm Forest Emerald
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF194236), Color(0xFF091C17), Color(0xFF030A08)),
                        center = Offset(width * 0.4f, height * 0.3f),
                        radius = maxDim * 0.9f
                    )
                )

                val greenRibbon = Path().apply {
                    moveTo(0f, height * 0.7f)
                    cubicTo(width * 0.3f, height * 0.4f, width * 0.65f, height * 0.9f, width, height * 0.45f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(
                    path = greenRibbon,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x444CD137), Color(0x0E0097E6)),
                        start = Offset(0f, height * 0.5f),
                        end = Offset(width, height)
                    )
                )
            }
        }
    }
}

// Window Container Composable (Enables moving, resizing, closing and maximize status)
@Composable
fun DesktopWindowLayer(
    window: OpenWindow,
    browserSession: BrowserSession?,
    onPickProfile: (BrowserProfile, Boolean) -> Unit,
    terminalSession: TerminalSession?,
    isFocused: Boolean,
    recycleBinSize: Int,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximizeToggle: () -> Unit,
    onWindowDrag: (Dp, Dp) -> Unit,
    onDraftChange: (String) -> Unit,
    /** Notepad: the text differs from what is saved in the file. */
    unsaved: Boolean,
    onSaveNotepad: (String, String) -> Unit,
    onDeleteNotepad: (String) -> Unit,
    recycleBinFiles: List<DesktopFile>,
    onEmptyRecycleBin: () -> Unit,
    onRestoreRecycleBin: () -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    wallpaperTheme: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
) {
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val windowSize = defaultWindowSize(screenWidth, screenHeight, window.type)
    // Re-clamp on every layout so windows stay reachable after rotation / split-screen resize.
    val (posX, posY) = clampWindowPosition(window.xDp, window.yDp, windowSize, screenWidth, screenHeight)

    // Position setup adjusting dynamically for maximize mode
    val boxModifier = if (window.isMaximized) {
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(bottom = TaskbarHeight) // leave space for taskbar
    } else {
        Modifier
            .offset(x = posX, y = posY)
            .size(windowSize)
    }

    Card(
        modifier = boxModifier
            .shadow(if (isFocused) 20.dp else 6.dp, shape = RoundedCornerShape(12.dp))
            .clickable(interactionSource = null, indication = null) { onFocus() }
            .border(
                width = 1.3.dp,
                color = if (isFocused) Color(0x55FFFFFF) else Color(0x1BFFFFFF),
                shape = RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xEC151B2E) // modern glassy royal acrylic window
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // TITLE BAR (draggable header)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(
                        when {
                            browserSession?.profile?.ephemeral == true -> PrivateTitleBarColor
                            window.type == WindowType.BROWSER -> BrowserTitleBarColor
                            else -> Color(0xFF0F1524)
                        }
                    )
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { onFocus() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = with(density) { dragAmount.x.toDp() }
                                val dy = with(density) { dragAmount.y.toDp() }
                                onWindowDrag(dx, dy)
                            }
                        )
                    }
                    .padding(start = 10.dp), // caption buttons sit flush with the right edge
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (window.type == WindowType.BROWSER && browserSession != null) {
                    // Browser: tabs live in the title bar
                    BrowserTabStrip(browserSession, browserStringsFor(language), Modifier.weight(1f))
                } else {
                // Left Icon + Text
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(16.dp)) {
                        when (window.type) {
                            WindowType.THIS_PC -> WinIconThisPC(sizeDp = 16.dp)
                            WindowType.RECYCLE_BIN -> WinIconRecycleBin(sizeDp = 16.dp, isEmpty = recycleBinSize == 0)
                            WindowType.NOTEPAD -> WinIconNotepad(sizeDp = 16.dp)
                            WindowType.CALCULATOR -> WinIconCalculator(sizeDp = 16.dp)
                            WindowType.SETTINGS -> WinIconSettings(sizeDp = 16.dp)
                            WindowType.BROWSER -> WinIconBrowser(sizeDp = 16.dp)
                            WindowType.TERMINAL -> WinIconTerminal(sizeDp = 16.dp)
                        }
                    }
                    Text(
                        // System windows follow the current language; Notepad shows the file name.
                        text = when (window.type) {
                            WindowType.THIS_PC -> strings.thisPc
                            WindowType.RECYCLE_BIN -> strings.recycleBin
                            WindowType.CALCULATOR -> strings.calculator
                            WindowType.SETTINGS -> strings.settings
                            // Unsaved changes are marked like Notepad does: "• name"
                            WindowType.NOTEPAD -> if (unsaved) "\u2022 ${window.title}" else window.title
                            WindowType.BROWSER -> strings.browser
                            WindowType.TERMINAL -> strings.terminal
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                }

                // Window caption buttons (Windows 11 style): minimize, maximize/restore, close
                Row(
                    modifier = Modifier.fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WindowCaptionButton(
                        kind = CaptionButtonKind.MINIMIZE,
                        contentDescription = strings.minimize,
                        onClick = onMinimize
                    )
                    WindowCaptionButton(
                        kind = if (window.isMaximized) CaptionButtonKind.RESTORE else CaptionButtonKind.MAXIMIZE,
                        contentDescription = if (window.isMaximized) strings.restore else strings.maximize,
                        onClick = onMaximizeToggle
                    )
                    WindowCaptionButton(
                        kind = CaptionButtonKind.CLOSE,
                        contentDescription = strings.close,
                        onClick = onClose,
                        roundTopEnd = !window.isMaximized
                    )
                }
            }

            // WINDOW CONTENT CONTAINER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1E263E))
            ) {
                when (window.type) {
                    WindowType.THIS_PC -> RealHardwareSpecsWindow()
                    WindowType.RECYCLE_BIN -> RecycleBinWindowContent(
                        deletedFiles = recycleBinFiles,
                        onEmpty = onEmptyRecycleBin,
                        onRestore = onRestoreRecycleBin
                    )
                    WindowType.NOTEPAD -> NotepadWindowContent(
                        window = window,
                        unsaved = unsaved,
                        onDraftTextChange = onDraftChange,
                        onSave = onSaveNotepad,
                        onDelete = onDeleteNotepad
                    )
                    WindowType.CALCULATOR -> CalculationWindowContent()
                    WindowType.SETTINGS -> SettingsWindowContent(
                        language, onLanguageChange, wallpaperTheme, onWallpaperChange, iconSize, onIconSizeChange
                    )
                    WindowType.BROWSER ->
                        if (browserSession != null) BrowserContent(browserSession, browserStringsFor(language))
                        else BrowserProfilePicker(browserStringsFor(language), onPickProfile)
                    WindowType.TERMINAL -> terminalSession?.let { TerminalContent(it, terminalStringsFor(language)) }
                }
            }
        }
    }
}

// 1. This PC Windows Content - Reads ACTUAL real device statistics!
@Composable
fun RealHardwareSpecsWindow() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("Specs") }

    Row(modifier = Modifier.fillMaxSize()) {
        // Sidebar Navigation of files window
        Column(
            modifier = Modifier
                .width(95.dp)
                .fillMaxHeight()
                .background(Color(0xFF0F1524))
                .padding(vertical = 12.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val items = listOf("Specs" to strings.tabHardware, "Drives" to strings.tabDrives, "Folders" to strings.tabFolders)
            items.forEach { (catId, label) ->
                val isSelected = selectedCategory == catId
                Text(
                    text = label,
                    color = if (isSelected) Color(0xFF00ADEF) else Color(0xFF8FA0B2),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSelected) Color(0x1A00ADEF) else Color.Transparent)
                        .clickable { selectedCategory = catId }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    textAlign = TextAlign.Start
                )
            }
        }

        // Main Viewer panel
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedCategory) {
                "Specs" -> { // READS ACCURATE DEVICE DIAGNOSTICS USING SECURE NATIVE APIs!
                    // Read total system RAM securely
                    val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val memInfo = ActivityManager.MemoryInfo()
                    actManager?.getMemoryInfo(memInfo)
                    val totalRamGb = memInfo.totalMem / (1024 * 1024 * 1024.0)
                    val displayRam = if (totalRamGb > 0) String.format(Locale.US, "%.2f GB", totalRamGb) else "-"

                    // Read virtual uptime
                    val rawUptimeMin = SystemClock.elapsedRealtime() / 60000
                    val uptimeFormatted = strings.uptimeValue(rawUptimeMin / 60, rawUptimeMin % 60)

                    Text(strings.deviceSpecs, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = Color(0x228FA0B2))

                    SpecItemRow(strings.deviceName, deviceDisplayName(context))
                    SpecItemRow(strings.model, "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")
                    SpecItemRow(strings.processor, "${socName()} (Architecture: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"})")
                    SpecItemRow(strings.installedRam, displayRam)
                    SpecItemRow(strings.systemType, systemTypeLabel(strings))
                    SpecItemRow(strings.version, "Windows 11 Home (Android OS ${Build.VERSION.RELEASE})")
                    SpecItemRow(strings.build, strings.apiLevel(Build.VERSION.SDK_INT))
                    SpecItemRow(strings.uptime, uptimeFormatted)
                    SpecItemRow(strings.manufacturer, Build.MANUFACTURER.uppercase())
                }

                "Drives" -> {
                    Text(strings.devicesAndDrives, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = Color(0x228FA0B2))

                    // Real internal storage usage of this device
                    val storage = remember { readInternalStorage() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF131824))
                            .padding(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = Color(0xFF4CC2FF), modifier = Modifier.size(28.dp))
                            Column {
                                Text(strings.localDisk, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                // Styled storage progress indicator
                                LinearProgressIndicator(
                                    progress = { storage.usedFraction },
                                    color = Color(0xFF00ADEF),
                                    trackColor = Color(0xFF223650),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    strings.diskFree(String.format(Locale.US, "%.1f", storage.freeGb), String.format(Locale.US, "%.1f", storage.totalGb)),
                                    color = Color(0xFF8FA0B2),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                "Folders" -> {
                    Text(strings.systemFolders, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    HorizontalDivider(color = Color(0x228FA0B2))

                    val folders = listOf(
                        Triple(strings.folderDocuments, Icons.Outlined.Description, DeviceFolder.DOCUMENTS),
                        Triple(strings.folderDownloads, Icons.Outlined.FileDownload, DeviceFolder.DOWNLOADS),
                        Triple(strings.folderPictures, Icons.Outlined.Image, DeviceFolder.PICTURES),
                        Triple(strings.folderSystem, Icons.Outlined.FolderOpen, DeviceFolder.STORAGE),
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(200.dp)
                    ) {
                        items(folders) { (name, iconSymbol, folder) ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF131824))
                                    .clickable {
                                        if (!DeviceFolders.open(context, folder)) {
                                            Toast.makeText(context, strings.folderOpenFailed, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .testTag("folder_${folder.name.lowercase()}")
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(iconSymbol, contentDescription = null, tint = Color(0xFFFFC83D), modifier = Modifier.size(20.dp))
                                Text(name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpecItemRow(label: String, valText: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(label, color = Color(0xFF8FA0B2), fontSize = 11.sp, modifier = Modifier.weight(0.35f))
            Text(valText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.65f))
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

// 2. Recycle Bin Windows Content - Functional emptying and restoring
@Composable
fun RecycleBinWindowContent(
    deletedFiles: List<DesktopFile>,
    onEmpty: () -> Unit,
    onRestore: () -> Unit
) {
    val strings = LocalStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar with action buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131824))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onEmpty,
                enabled = deletedFiles.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC0392B), disabledContainerColor = Color(0xFF321D1D)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.empty, fontSize = 10.sp, color = Color.White)
            }

            Button(
                onClick = onRestore,
                enabled = deletedFiles.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D5A2B), disabledContainerColor = Color(0xFF112317)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.restoreAll, fontSize = 10.sp, color = Color.White)
            }
        }

        // Deleted Grid
        if (deletedFiles.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WinIconRecycleBin(sizeDp = 64.dp, isEmpty = true)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(strings.folderEmpty, color = Color(0xFF8FA0B2), fontSize = 13.sp)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(deletedFiles) { file ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF151B2E))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WinIconNotepad(sizeDp = 30.dp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            file.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// 3. Notepad Windows Content - Working Text editor
@Composable
fun NotepadWindowContent(
    window: OpenWindow,
    unsaved: Boolean,
    onDraftTextChange: (String) -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val focus = remember { FocusRequester() }
    var value by remember(window.id) { mutableStateOf(TextFieldValue(window.draftContent)) }
    // The draft can change from outside (e.g. the read-me follows the language): keep up with it
    LaunchedEffect(window.draftContent) {
        if (window.draftContent != value.text) value = TextFieldValue(window.draftContent)
    }
    val undo = remember(window.id) { NotepadHistory() }
    var zoom by remember { mutableIntStateOf(100) }
    var wordWrap by remember { mutableStateOf(true) }
    var statusBar by remember { mutableStateOf(true) }

    fun edit(next: TextFieldValue) {
        if (next.text != value.text) {
            undo.record(value)
            onDraftTextChange(next.text)
        }
        value = next
    }
    fun replaceSelection(insert: String) {
        val sel = value.selection
        val text = value.text.replaceRange(sel.min, sel.max, insert)
        edit(TextFieldValue(text, TextRange(sel.min + insert.length)))
    }
    val save = { window.associatedFileId?.let { onSave(it, value.text) }; Unit }
    val doUndo = { undo.pop()?.let { prev -> value = prev; onDraftTextChange(prev.text) }; Unit }
    val copy = { if (!value.selection.collapsed) clipboard.setText(AnnotatedString(value.text.substring(value.selection.min, value.selection.max))) }
    val cut = { if (!value.selection.collapsed) { copy(); replaceSelection("") } }
    val paste = { clipboard.getText()?.text?.let { replaceSelection(it) }; Unit }
    val selectAll = { value = value.copy(selection = TextRange(0, value.text.length)) }
    val timeDate = {
        replaceSelection(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(Date()))
    }
    val setZoom = { z: Int -> zoom = z.coerceIn(50, 300) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131824))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NotepadMenu(strings.menuFile, "notepad_menu_file") { close ->
                NotepadMenuItem(strings.save, Icons.Outlined.Save, "Ctrl+S", tag = "notepad_save") { close(); save() }
                HorizontalDivider(color = Color(0x22FFFFFF))
                NotepadMenuItem(strings.deleteFromDesktop, Icons.Outlined.Delete, "", tint = Color(0xFFEF5350)) {
                    close(); window.associatedFileId?.let(onDelete)
                }
            }
            NotepadMenu(strings.menuEdit, "notepad_menu_edit") { close ->
                NotepadMenuItem(strings.undo, Icons.AutoMirrored.Outlined.Undo, "Ctrl+Z", enabled = undo.canUndo, tag = "notepad_undo") { close(); doUndo() }
                HorizontalDivider(color = Color(0x22FFFFFF))
                NotepadMenuItem(strings.cut, Icons.Outlined.ContentCut, "Ctrl+X", enabled = !value.selection.collapsed) { close(); cut() }
                NotepadMenuItem(strings.copy, Icons.Outlined.ContentCopy, "Ctrl+C", enabled = !value.selection.collapsed) { close(); copy() }
                NotepadMenuItem(strings.paste, Icons.Outlined.ContentPaste, "Ctrl+V") { close(); paste() }
                HorizontalDivider(color = Color(0x22FFFFFF))
                NotepadMenuItem(strings.selectAll, Icons.Outlined.SelectAll, "Ctrl+A", tag = "notepad_select_all") { close(); selectAll() }
                NotepadMenuItem(strings.timeDate, Icons.Outlined.Schedule, "F5") { close(); timeDate() }
            }
            NotepadMenu(strings.menuView, "notepad_menu_view") { close ->
                NotepadMenuItem(strings.zoomIn, Icons.Outlined.ZoomIn, "Ctrl++", tag = "notepad_zoom_in") { setZoom(zoom + 10) }
                NotepadMenuItem(strings.zoomOut, Icons.Outlined.ZoomOut, "Ctrl+-") { setZoom(zoom - 10) }
                NotepadMenuItem(strings.restoreZoom, Icons.Outlined.Search, "Ctrl+0") { close(); setZoom(100) }
                HorizontalDivider(color = Color(0x22FFFFFF))
                NotepadMenuItem(strings.wordWrap, Icons.AutoMirrored.Outlined.WrapText, "", checked = wordWrap) { wordWrap = !wordWrap }
                NotepadMenuItem(strings.statusBar, Icons.Outlined.HorizontalRule, "", checked = statusBar) { statusBar = !statusBar }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFFF9F9FA))
                .then(if (wordWrap) Modifier else Modifier.horizontalScroll(rememberScrollState()))
        ) {
            val minWidth = maxWidth
            BasicTextField(
                value = value,
                onValueChange = { edit(it) },
                textStyle = TextStyle(color = Color.Black, fontSize = (13 * zoom / 100f).sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(Color.Black),
                modifier = Modifier
                    .then(if (wordWrap) Modifier.fillMaxSize() else Modifier.widthIn(min = minWidth).fillMaxHeight())
                    .focusRequester(focus)
                    .testTag("notepad_text")
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            e.isCtrlPressed && e.key == Key.S -> { save(); true }
                            e.isCtrlPressed && e.key == Key.Z -> { doUndo(); true }
                            e.isCtrlPressed && (e.key == Key.Equals || e.key == Key.Plus || e.key == Key.NumPadAdd) -> { setZoom(zoom + 10); true }
                            e.isCtrlPressed && (e.key == Key.Minus || e.key == Key.NumPadSubtract) -> { setZoom(zoom - 10); true }
                            e.isCtrlPressed && e.key == Key.Zero -> { setZoom(100); true }
                            e.key == Key.F5 -> { timeDate(); true }
                            else -> false
                        }
                    }
                    .padding(12.dp),
                decorationBox = { innerTextField ->
                    if (value.text.isEmpty()) {
                        Text(strings.startTyping, color = Color.LightGray, fontSize = (13 * zoom / 100f).sp)
                    }
                    innerTextField()
                }
            )
        }

        if (statusBar) {
            val before = value.text.substring(0, value.selection.start.coerceIn(0, value.text.length))
            val line = before.count { it == '\n' } + 1
            val column = before.length - before.lastIndexOf('\n')
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF131824))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("notepad_status"),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.lineColumn(line, column), color = Color(0xFFB4BED0), fontSize = 10.sp)
                Text(strings.characters(value.text.length), color = Color(0xFFB4BED0), fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                if (unsaved) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFB4BED0)))
                Text("$zoom%", color = Color(0xFFB4BED0), fontSize = 10.sp)
                Text("UTF-8", color = Color(0xFFB4BED0), fontSize = 10.sp)
            }
        }
    }
}

/** Undo steps for Notepad: typing in one go is one step, like in Windows. */
private class NotepadHistory {
    private val steps = ArrayList<TextFieldValue>()
    private var lastRecord = 0L
    var canUndo by mutableStateOf(false)
        private set

    fun record(before: TextFieldValue) {
        val now = System.currentTimeMillis()
        if (steps.isEmpty() || now - lastRecord > 800) {
            steps.add(before)
            if (steps.size > 200) steps.removeAt(0)
        }
        lastRecord = now
        canUndo = steps.isNotEmpty()
    }

    fun pop(): TextFieldValue? = (if (steps.isEmpty()) null else steps.removeAt(steps.size - 1)).also { canUndo = steps.isNotEmpty(); lastRecord = 0 }
}

@Composable
private fun NotepadMenu(label: String, tag: String, items: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (open) Color(0x22FFFFFF) else Color.Transparent)
                .clickable { open = !open }
                .testTag(tag)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.background(Color(0xFF1E263E)).widthIn(min = 220.dp)
        ) {
            items { open = false }
        }
    }
}

@Composable
private fun NotepadMenuItem(
    label: String,
    icon: ImageVector,
    shortcut: String,
    enabled: Boolean = true,
    checked: Boolean = false,
    tint: Color = Color.White,
    tag: String? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = if (enabled) tint else Color(0x66FFFFFF), fontSize = 12.sp) },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = { Icon(icon, contentDescription = null, tint = if (enabled) tint else Color(0x66FFFFFF), modifier = Modifier.size(16.dp)) },
        trailingIcon = {
            when {
                checked -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF4CC2FF), modifier = Modifier.size(16.dp))
                shortcut.isNotEmpty() -> Text(shortcut, color = Color(0xFF8FA0B2), fontSize = 11.sp)
            }
        },
        modifier = if (tag != null) Modifier.testTag(tag) else Modifier
    )
}

// 4. Windows 11 Fluent Calculator Content
@Composable
fun CalculationWindowContent() {
    val strings = LocalStrings.current
    var formulaText by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("0") }
    var shouldClearOnNext by remember { mutableStateOf(false) }

    val onKeyPress: (String) -> Unit = { key ->
        val isOperator = key in listOf("+", "-", "*", "/")
        when (key) {
            "C" -> {
                formulaText = ""
                resultText = "0"
                shouldClearOnNext = false
            }
            "=" -> {
                val resultVal = evaluateExpression(formulaText)
                resultText = if (resultVal == null) strings.error else formatCalculatorResult(resultVal)
                shouldClearOnNext = true
            }
            else -> {
                if (shouldClearOnNext) {
                    // An operator continues from the previous result; a digit starts over.
                    formulaText = if (isOperator && resultText != strings.error) resultText else ""
                    shouldClearOnNext = false
                }
                formulaText = if (isOperator && formulaText.lastOrNull()?.let { it in "+-*/" } == true) {
                    formulaText.dropLast(1) + key // replace the previous operator instead of stacking them
                } else {
                    formulaText + key
                }
            }
        }
    }

    val keys = listOf(
        listOf("7", "8", "9", "/"),
        listOf("4", "5", "6", "*"),
        listOf("1", "2", "3", "-"),
        listOf("C", "0", "=", "+")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Display Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF131824))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                formulaText.ifEmpty { "0" },
                color = Color(0xFF8FA0B2),
                fontSize = 12.sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                resultText,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Buttons grid
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            keys.forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowKeys.forEach { keySym ->
                        val isOp = keySym in listOf("/", "*", "-", "+", "=")
                        val btnColor = when {
                            keySym == "=" -> Color(0xFF00ADEF) // signature accent
                            isOp -> Color(0xFF161F32)
                            else -> Color(0xFF131824)
                        }

                        Button(
                            onClick = { onKeyPress(keySym) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                keySym,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

// Math evaluation: standard operator precedence (* and / before + and -).
// Returns null for malformed input or division by zero so the UI can show an error.
internal fun evaluateExpression(eq: String): Double? {
    val input = eq.replace(" ", "")
    if (input.isEmpty()) return 0.0

    // Tokenize into numbers and operators; a leading "-" or one right after an operator is a sign.
    val numbers = mutableListOf<Double>()
    val ops = mutableListOf<Char>()
    var i = 0
    var expectNumber = true
    while (i < input.length) {
        val c = input[i]
        if (expectNumber) {
            var j = i
            if (input[j] == '-' || input[j] == '+') j++
            while (j < input.length && (input[j].isDigit() || input[j] == '.')) j++
            val value = input.substring(i, j).toDoubleOrNull() ?: return null
            numbers += value
            i = j
            expectNumber = false
        } else {
            if (c !in "+-*/") return null
            ops += c
            i++
            expectNumber = true
        }
    }
    if (expectNumber) return null // expression ends with an operator

    // First pass: * and /
    val terms = mutableListOf(numbers[0])
    val addOps = mutableListOf<Char>()
    for (k in ops.indices) {
        val next = numbers[k + 1]
        when (ops[k]) {
            '*' -> terms[terms.lastIndex] = terms.last() * next
            '/' -> {
                if (next == 0.0) return null
                terms[terms.lastIndex] = terms.last() / next
            }
            else -> {
                addOps += ops[k]
                terms += next
            }
        }
    }
    // Second pass: + and -
    var result = terms[0]
    for (k in addOps.indices) {
        result = if (addOps[k] == '+') result + terms[k + 1] else result - terms[k + 1]
    }
    return result
}

internal fun formatCalculatorResult(value: Double): String =
    if (value == Math.rint(value) && kotlin.math.abs(value) < 1e15) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')
    }

// 5. Windows 11 Fluent Settings Content - Dynamic Personalization
@Composable
fun SettingsWindowContent(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    wallpaperTheme: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WinIconSettings(sizeDp = 32.dp)
            Text(strings.settings, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        HorizontalDivider(color = Color(0x1AFFFFFF))

        // Language selection
        Text(strings.language, color = Color(0xFF00ADEF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF131824))
                .padding(4.dp)
        ) {
            AppLanguage.entries.forEach { option ->
                val selected = option == language
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) Color(0x1A00ADEF) else Color.Transparent)
                        .clickable { onLanguageChange(option) }
                        .testTag("language_${option.name.lowercase()}")
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onLanguageChange(option) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = Color(0xFF00ADEF),
                            unselectedColor = Color(0xFF8FA0B2)
                        )
                    )
                    Text(
                        option.nativeName,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        // Last crash, if the desktop closed on its own: shown so it can be copied and reported
        val crashContext = LocalContext.current
        var crash by remember { mutableStateOf(CrashLog.read(crashContext)) }
        crash?.let { report ->
            val clipboard = LocalClipboardManager.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x33EF5350))
                    .testTag("crash_report")
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(strings.crashTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(strings.crashHint, color = Color(0xFFD0D0D0), fontSize = 11.sp)
                Text(report.lineSequence().take(8).joinToString("\n"), color = Color(0xFFB4BED0), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideButton(strings.copyReport, primary = true, tag = "crash_copy") { clipboard.setText(AnnotatedString(report)) }
                    GuideButton(strings.dismiss, primary = false, tag = "crash_dismiss") { CrashLog.clear(crashContext); crash = null }
                }
            }
        }

        // Default home app
        Text(strings.defaultLauncher, color = Color(0xFF00ADEF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(strings.defaultLauncherHint, color = Color(0xFF8FA0B2), fontSize = 11.sp)
        val settingsContext = LocalContext.current
        Button(
            onClick = { requestDefaultHomeApp(settingsContext) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0067C0)),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.testTag("set_default_home")
        ) {
            Text(strings.setAsDefaultLauncher, color = Color.White, fontSize = 12.sp)
        }

        SystemIntegrationSettings()

        // Personalization info
        Text(strings.personalization, color = Color(0xFF00ADEF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(strings.wallpaper, color = Color(0xFF8FA0B2), fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                WallpaperTheme.BLOOM_DARK to strings.wallpaperBloomDark,
                WallpaperTheme.BLOOM_LIGHT to strings.wallpaperBloomLight,
                WallpaperTheme.GLOW_PURPLE to strings.wallpaperAuraPurple,
                WallpaperTheme.WAVES_EMERALD to strings.wallpaperEmerald,
            ).forEach { (theme, label) ->
                SettingsChoiceChip(label, theme == wallpaperTheme) { onWallpaperChange(theme) }
            }
        }
        Text(strings.iconSizeTitle, color = Color(0xFF8FA0B2), fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(IconSize.SMALL to strings.small, IconSize.MEDIUM to strings.medium, IconSize.LARGE to strings.large)
                .forEach { (size, label) -> SettingsChoiceChip(label, size == iconSize) { onIconSizeChange(size) } }
        }

        // Core system info inside settings
        Text(strings.aboutSystem, color = Color(0xFF00ADEF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF131824))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsInfoRow(strings.productVersion, "Windows 11 Desktop ${BuildConfig.VERSION_NAME}")
            SettingsInfoRow(strings.developer, "Bilhaqtech")
            SettingsInfoRow(strings.framework, "Jetpack Compose")
        }
    }
}

@Composable
private fun SettingsChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color(0xFF0B1220) else Color.White,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) Color(0xFF4CC2FF) else Color(0xFF2D3850))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFF8FA0B2), fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DesktopContextMenu(
    offset: Offset,
    wallpaperTheme: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
    onNewNotepadFile: () -> Unit,
    onRefreshDesktop: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var showWallpaperSubMenu by remember { mutableStateOf(false) }
    var showSizesSubMenu by remember { mutableStateOf(false) }

    // Convert the touch position (px) to dp with the real screen density, and keep the menu on screen.
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val menuWidth = 180.dp
    val menuMaxHeight = 360.dp
    val touchX = with(density) { offset.x.toDp() }
    val touchY = with(density) { offset.y.toDp() }
    val menuX = touchX.coerceAtMost(configuration.screenWidthDp.dp - menuWidth - 8.dp).coerceAtLeast(0.dp)
    val menuY = touchY.coerceAtMost(configuration.screenHeightDp.dp - menuMaxHeight - TaskbarHeight).coerceAtLeast(0.dp)

    Box(
        modifier = Modifier.offset(x = menuX, y = menuY)
    ) {
        Card(
            modifier = Modifier
                .width(180.dp)
                .border(width = 0.5.dp, color = Color(0x33FFFFFF), shape = RoundedCornerShape(8.dp))
                .shadow(12.dp, shape = RoundedCornerShape(8.dp)),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xEC121824))
        ) {
            Column(modifier = Modifier.padding(6.dp)) {
                // Refresh
                ContextMenuItem(strings.refresh, Icons.Outlined.Refresh, onClick = onRefreshDesktop)

                HorizontalDivider(color = Color(0x1AFFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                // New text document
                ContextMenuItem(strings.newTextDocument, Icons.Outlined.NoteAdd, onClick = onNewNotepadFile)

                HorizontalDivider(color = Color(0x1AFFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                // Wallpaper
                ContextMenuItem(strings.chooseWallpaper, Icons.Outlined.Wallpaper, onClick = { showWallpaperSubMenu = !showWallpaperSubMenu })
                if (showWallpaperSubMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F1524))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WallpaperSubItem(strings.wallpaperBloomDark, WallpaperTheme.BLOOM_DARK, wallpaperTheme, onWallpaperChange, onDismiss)
                        WallpaperSubItem(strings.wallpaperBloomLight, WallpaperTheme.BLOOM_LIGHT, wallpaperTheme, onWallpaperChange, onDismiss)
                        WallpaperSubItem(strings.wallpaperAuraPurple, WallpaperTheme.GLOW_PURPLE, wallpaperTheme, onWallpaperChange, onDismiss)
                        WallpaperSubItem(strings.wallpaperEmerald, WallpaperTheme.WAVES_EMERALD, wallpaperTheme, onWallpaperChange, onDismiss)
                    }
                }

                // Icon size
                ContextMenuItem(strings.iconSizeMenu, Icons.Outlined.PhotoSizeSelectLarge, onClick = { showSizesSubMenu = !showSizesSubMenu })
                if (showSizesSubMenu) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F1524))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SizeSubItem(strings.small, IconSize.SMALL, iconSize, onIconSizeChange, onDismiss)
                        SizeSubItem(strings.medium, IconSize.MEDIUM, iconSize, onIconSizeChange, onDismiss)
                        SizeSubItem(strings.large, IconSize.LARGE, iconSize, onIconSizeChange, onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
fun ContextMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(text = label, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
fun WallpaperSubItem(
    label: String,
    theme: WallpaperTheme,
    activeTheme: WallpaperTheme,
    onChange: (WallpaperTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val isAct = theme == activeTheme
    Text(
        text = if (isAct) "• $label" else "  $label",
        color = if (isAct) Color(0xFF00ADEF) else Color.LightGray,
        fontSize = 10.sp,
        fontWeight = if (isAct) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onChange(theme)
                onDismiss()
            }
            .padding(vertical = 4.dp)
    )
}

@Composable
fun SizeSubItem(
    label: String,
    size: IconSize,
    activeSize: IconSize,
    onChange: (IconSize) -> Unit,
    onDismiss: () -> Unit
) {
    val isAct = size == activeSize
    Text(
        text = if (isAct) "• $label" else "  $label",
        color = if (isAct) Color(0xFF00ADEF) else Color.LightGray,
        fontSize = 10.sp,
        fontWeight = if (isAct) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onChange(size)
                onDismiss()
            }
            .padding(vertical = 4.dp)
    )
}

// --- Windows 11 Shutdown Animating Sequence Screen Overlay ---
@Composable
fun WindowsShutdownScreen(onShutdownFinish: () -> Unit) {
    val strings = LocalStrings.current
    // Shutdown animations ticker
    var progressAngle by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < 2500) {
            progressAngle = (progressAngle + 12f) % 360f
            delay(30)
        }
        onShutdownFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF001F4D)), // iconic solid startup/shutdown blue screen
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Elegant dots progress spinning loop
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .pointerInput(Unit) {}
            ) {
                for (i in 0 until 5) {
                    val angle = progressAngle + (i * 30f)
                    val rad = Math.toRadians(angle.toDouble())
                    val x = 24.dp + (16.dp * Math.cos(rad).toFloat())
                    val y = 24.dp + (16.dp * Math.sin(rad).toFloat())

                    Box(
                        modifier = Modifier
                            .offset(x = x, y = y)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 1f - (i * 0.15f)))
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                strings.shuttingDown,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                strings.signingOut,
                color = Color(0xFFAEC6E8),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// --- Real device information helpers (used by "This PC" and the Start menu) ---

// User-visible device name (e.g. "TECNO MEGAPAD 11"), falling back to the model.
fun deviceDisplayName(context: Context): String {
    val userName = runCatching {
        android.provider.Settings.Global.getString(context.contentResolver, "device_name")
    }.getOrNull()
    return userName?.takeIf { it.isNotBlank() } ?: "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}"
}

// Chipset name: Build.SOC_MODEL on Android 12+ (e.g. "MT8781" for Helio G99), else the board name.
fun socName(): String {
    val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else null
    return (soc?.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE.ifBlank { Build.BOARD }).uppercase()
}

fun systemTypeLabel(strings: Strings): String {
    val is64 = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
    val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    val arch = when {
        abi.startsWith("arm64") -> "ARM64"
        abi.startsWith("armeabi") -> "ARM"
        abi.startsWith("x86_64") -> "x64"
        abi.startsWith("x86") -> "x86"
        else -> abi
    }
    return strings.systemTypeValue(if (is64) "64" else "32", arch)
}

data class StorageInfo(val totalGb: Double, val freeGb: Double) {
    val usedFraction: Float
        get() = if (totalGb > 0) ((totalGb - freeGb) / totalGb).toFloat().coerceIn(0f, 1f) else 0f
}

fun readInternalStorage(): StorageInfo = runCatching {
    val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
    val gb = 1000.0 * 1000.0 * 1000.0 // storage is marketed in decimal GB
    StorageInfo(stat.totalBytes / gb, stat.availableBytes / gb)
}.getOrDefault(StorageInfo(0.0, 0.0))

@Composable
fun PowerGlyph(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.13f
        val inset = stroke / 2 + size.minDimension * 0.06f
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(size.width / 2, size.height * 0.04f),
            end = Offset(size.width / 2, size.height * 0.48f),
            strokeWidth = stroke,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

const val README_FILE_ID = "readme_txt"

// System icons are named in the current UI language; user files keep their own names.
fun desktopFileDisplayName(file: DesktopFile, strings: Strings): String = when (file.type) {
    DesktopFileType.THIS_PC -> strings.thisPc
    DesktopFileType.RECYCLE_BIN -> strings.recycleBin
    else -> file.name
}

enum class CaptionButtonKind { MINIMIZE, MAXIMIZE, RESTORE, CLOSE }

/**
 * Title bar button drawn with thin vector strokes like Windows 11 (instead of text glyphs such as
 * "—", "❑" and "❐", which render inconsistently between Android fonts). 46x38 dp touch target.
 */
@Composable
fun WindowCaptionButton(
    kind: CaptionButtonKind,
    contentDescription: String,
    onClick: () -> Unit,
    roundTopEnd: Boolean = false
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val isClose = kind == CaptionButtonKind.CLOSE
    val background = when {
        isClose && pressed -> Color(0xFFC42B1C) // Windows 11 close red
        pressed -> Color(0x26FFFFFF)
        else -> Color.Transparent
    }
    val iconColor = if (isClose && pressed) Color.White else Color(0xFFE4E7F0)
    val shape = if (roundTopEnd) RoundedCornerShape(topEnd = 12.dp) else androidx.compose.ui.graphics.RectangleShape

    Box(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag("caption_${kind.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(10.dp)) {
            val stroke = 1.dp.toPx()
            val w = size.width
            val h = size.height
            val half = stroke / 2
            val style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
            when (kind) {
                CaptionButtonKind.MINIMIZE ->
                    drawLine(iconColor, Offset(0f, h / 2), Offset(w, h / 2), strokeWidth = stroke)
                CaptionButtonKind.MAXIMIZE ->
                    drawRoundRect(
                        color = iconColor,
                        topLeft = Offset(half, half),
                        size = androidx.compose.ui.geometry.Size(w - stroke, h - stroke),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
                        style = style
                    )
                CaptionButtonKind.RESTORE -> {
                    val gap = w * 0.22f
                    // front window (bottom-left)
                    drawRoundRect(
                        color = iconColor,
                        topLeft = Offset(half, gap + half),
                        size = androidx.compose.ui.geometry.Size(w - gap - stroke, h - gap - stroke),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
                        style = style
                    )
                    // back window outline (top-right corner peeking out)
                    val path = Path().apply {
                        moveTo(gap + half, gap)
                        lineTo(gap + half, half)
                        lineTo(w - half, half)
                        lineTo(w - half, h - gap - half)
                        lineTo(w - gap, h - gap - half)
                    }
                    drawPath(path, iconColor, style = style)
                }
                CaptionButtonKind.CLOSE -> {
                    drawLine(iconColor, Offset(0f, 0f), Offset(w, h), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(iconColor, Offset(w, 0f), Offset(0f, h), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
        }
    }
}

/** Opens Android's "default home app" chooser (role request on Android 10+, settings page otherwise). */
fun requestDefaultHomeApp(context: Context) = HomeRole.request(context)

/** True for a Notepad window whose text differs from its saved file. */
fun OpenWindow.isUnsaved(files: List<DesktopFile>): Boolean =
    type == WindowType.NOTEPAD && files.firstOrNull { it.id == associatedFileId }?.let { it.content != draftContent } == true

@Composable
fun SaveChangesDialog(fileName: String, onSave: () -> Unit, onDontSave: () -> Unit, onCancel: () -> Unit) {
    val strings = LocalStrings.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF202020))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                .testTag("save_changes_dialog")
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.notepad, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(strings.saveChangesTo(fileName), color = Color(0xFFD0D0D0), fontSize = 13.sp)
            }
            // Windows dialogs keep their buttons on a darker footer strip
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1A1A1A)).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialogButton(strings.save, primary = true, tag = "save_changes_save", modifier = Modifier.weight(1f), onClick = onSave)
                DialogButton(strings.dontSave, primary = false, tag = "save_changes_discard", modifier = Modifier.weight(1f), onClick = onDontSave)
                DialogButton(strings.cancel, primary = false, tag = "save_changes_cancel", modifier = Modifier.weight(1f), onClick = onCancel)
            }
        }
    }
}

@Composable
private fun DialogButton(label: String, primary: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (primary) Color(0xFF4CC2FF) else Color(0xFF2D2D2D))
            .border(1.dp, if (primary) Color.Transparent else Color(0x22FFFFFF), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.Black else Color.White, fontSize = 13.sp)
    }
}

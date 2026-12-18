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
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Check
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.provider.Settings
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.positionInRoot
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
import androidx.core.app.ActivityCompat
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
import java.io.File
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val keyboardGuard by lazy { HardwareKeyboardGuard(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashLog.install(this)
        ShizukuShell.init(this)
        DesktopStyle.load(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        setContent {
            Win11Theme {
                Windows11SimulatorApp()
            }
        }
        keyboardGuard.attach()
        Automation.start(this)
        StartupApps.runIfBooted(this)
        SecondScreen.start(this)
        PhoneLink.startIfPaired(this)
        handleViewIntent(intent)
    }

    // Without the accessibility service, shortcuts still work while the desktop has the keyboard
    private val shortcutKeys = ShortcutDetector()

    // Activity.dispatchKeyEvent is public API; androidx's ComponentActivity only marks its own override restricted
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val result = shortcutKeys.onKey(event)
        result.shortcut?.let { Shortcuts.run(this, it) }
        return result.consume || super.dispatchKeyEvent(event)
    }

    /** Links opened from other apps (when this is the default browser) open in the built-in browser. */
    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Store.ACTION_OPEN_STORE_UPDATES) {
            StoreNav.open(StorePage.LIBRARY)
            return
        }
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
        // App widgets on the Widgets board update while the desktop is showing
        runCatching { WidgetBoard.host(this).startListening() }
        ClipboardHistory.load(this)
        getSystemService(android.content.ClipboardManager::class.java)?.addPrimaryClipChangedListener(clipListener)
    }

    // Text copied on the desktop (Notepad, the browser, the terminal) joins the clipboard history
    private val clipListener = android.content.ClipboardManager.OnPrimaryClipChangedListener { ClipboardHistory.capture(this) }

    override fun onStop() {
        ShadeGuard.desktopVisible = false
        runCatching { WidgetBoard.host(this).stopListening() }
        getSystemService(android.content.ClipboardManager::class.java)?.removePrimaryClipChangedListener(clipListener)
        super.onStop()
    }

    // A widget's own setup screen is started by AppWidgetHost, which reports back here
    @Deprecated("AppWidgetHost starts widget setup screens with startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == WidgetBoard.CONFIGURE_REQUEST) WidgetBoard.onConfigureResult(resultCode == RESULT_OK)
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
            // Back on the desktop: what was copied in the app just left goes into the history
            ClipboardHistory.capture(this)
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

// Height of the simulated Windows taskbar, or the room the Mac-style Dock keeps free.
val TaskbarHeight: Dp get() = if (DesktopStyle.mac) DockReserve else 48.dp

/** Windows open from and minimize into the middle of the taskbar or Dock. */
private val WindowOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)

/** Window id of the first browser window; other profiles open as "BROWSER:<profile id>". */
const val MAIN_BROWSER = "BROWSER"
/** Window id prefix of a site installed as an app (a browser window without tabs). */
const val WEB_APP_PREFIX = "webapp:"

// Default (non-maximized) window size, scaled to the screen: compact on phones,
// roomy on tablets such as an 11" 2000x1200 panel (~1333x800 dp in landscape).
fun defaultWindowSize(screenWidth: Dp, screenHeight: Dp, type: WindowType? = null): DpSize {
    if (type == WindowType.TERMINAL) {
        return DpSize(
            (screenWidth * 0.6f).coerceIn(360.dp, 900.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.68f).coerceIn(320.dp, 600.dp).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight - 16.dp)
        )
    }
    if (type == WindowType.THIS_PC) {
        return DpSize(
            (screenWidth * 0.62f).coerceIn(360.dp, 960.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.78f).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight - 16.dp)
        )
    }
    if (type == WindowType.SETTINGS || type == WindowType.TASK_MANAGER || type == WindowType.STORE) {
        // Room for the navigation pane beside the page, as these open on Windows
        return DpSize(
            (screenWidth * 0.72f).coerceIn(360.dp, 1040.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.84f).coerceIn(400.dp, 720.dp).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight - 16.dp)
        )
    }
    if (type == WindowType.BROWSER) {
        return DpSize(
            (screenWidth * 0.75f).coerceIn(360.dp, 1100.dp).coerceAtMost(screenWidth - 16.dp),
            (screenHeight * 0.85f).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight - 16.dp)
        )
    }
    val width = (screenWidth * 0.45f).coerceIn(320.dp, 640.dp).coerceAtMost(screenWidth - 16.dp)
    val height = (screenHeight * 0.72f).coerceIn(400.dp, 620.dp).coerceAtMost(screenHeight - TaskbarHeight - TopBarHeight - 16.dp)
    return DpSize(width, height)
}

// Keeps at least the title bar of a window reachable so it can never be dragged out of reach.
fun clampWindowPosition(x: Dp, y: Dp, size: DpSize, screenWidth: Dp, screenHeight: Dp): Pair<Dp, Dp> {
    val minVisible = 96.dp
    val clampedX = x.coerceIn(minVisible - size.width, (screenWidth - minVisible).coerceAtLeast(0.dp))
    val clampedY = y.coerceIn(TopBarHeight, (screenHeight - TaskbarHeight - 38.dp).coerceAtLeast(TopBarHeight))
    return clampedX to clampedY
}

@OptIn(ExperimentalAnimationApi::class, FlowPreview::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun Windows11SimulatorApp() {
    val context = LocalContext.current
    val userName by remember { UserProfile.name(context) }.collectAsState()
    RemovableDrives.Watch()
    var renamingUser by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    // Phones (and split-screen halves): windows fill the screen, the taskbar keeps only what fits
    val compactScreen = configuration.screenWidthDp < 600
    val store = remember { DesktopStore(context) }
    val saved = remember { store.load() }

    // Wallpaper and Personalization state (restored from the previous session if any)
    var wallpaperTheme by remember { mutableStateOf(saved?.wallpaperTheme ?: WallpaperTheme.BLOOM_DARK) }
    var iconSize by remember { mutableStateOf(saved?.iconSize ?: IconSize.MEDIUM) }
    val appearance = remember { AppearanceState(saved?.accent ?: Appearance.accents.first(), saved?.transparency ?: true) }
    // Spotlight: show the last picture at once, then fetch today's (again each hour until it arrives)
    val spotlightPhoto by Spotlight.image.collectAsState()
    // Scheduled dark mode swaps the Bloom wallpaper between its light and dark version
    LaunchedEffect(Unit) {
        ThemeSchedule.dark.collect { dark -> if (dark != null) wallpaperTheme = ThemeSchedule.wallpaperFor(wallpaperTheme, dark) }
    }
    LaunchedEffect(wallpaperTheme) {
        if (wallpaperTheme != WallpaperTheme.SPOTLIGHT) return@LaunchedEffect
        val maxWidth = context.resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) }
        if (spotlightPhoto == null) Spotlight.load(context, maxWidth)
        while (true) {
            Spotlight.refresh(context, maxWidth)
            delay(60 * 60 * 1000L)
        }
    }
    // Screen size in px, so acrylic surfaces know which part of the wallpaper is behind them
    var rootSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }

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
    val browserProfiles = remember { BrowserProfiles(context) }
    // Windows left open last time come back, so HiOS killing the launcher in the background loses nothing.
    // A browser window whose profile is gone (or was private) stays closed.
    val restored = remember {
        saved?.windows.orEmpty().filter { w ->
            w.window.type != WindowType.BROWSER || w.profileId?.let(browserProfiles::find)?.ephemeral == false
        }
    }
    val openWindows = remember { restored.map { it.window }.toMutableStateList() }
    // Filled in once openWindow exists; sessions call it to open another profile's window
    val openProfileHolder = remember { arrayOf<(BrowserProfile, Boolean) -> Unit>({ _, _ -> }) }
    val installWebAppHolder = remember { arrayOf<(String, String) -> Unit>({ _, _ -> }) }
    fun newBrowserSession(profile: BrowserProfile, fresh: Boolean) = BrowserSession(context, profile).also { s ->
        s.onOpenProfile = { other -> openProfileHolder[0](other, !other.ephemeral && browserProfiles.account(other) == null) }
        s.onInstallApp = { name, url -> installWebAppHolder[0](name, url) }
        if (fresh) s.showProfilePanel = true
        if (!profile.ephemeral) browserProfiles.lastUsedId = profile.id
    }
    // Built-in browser: created when its window opens, freed when it closes
    // One browser session per window (each profile, Incognito and Guest has its own window).
    // Restored windows get theirs right away, with their tabs, so the first frame is not the profile picker.
    val browserSessions = remember {
        mutableStateMapOf<String, BrowserSession>().apply {
            restored.filter { it.window.type == WindowType.BROWSER }.forEach { w ->
                val profile = browserProfiles.find(w.profileId!!)!!
                put(w.window.id, newBrowserSession(profile, false).also {
                    it.restoreTabs(w.tabs, w.pinnedTabs, w.activeTab)
                    it.appMode = w.window.id.startsWith(WEB_APP_PREFIX)
                })
            }
        }
    }
    var terminalSession by remember {
        mutableStateOf(if (openWindows.any { it.type == WindowType.TERMINAL }) TerminalSession(context) else null)
    }
    // The activity is going away for good: free pages, timers and the shell instead of leaking them
    DisposableEffect(Unit) {
        onDispose {
            browserSessions.values.forEach { it.closeAll() }
            browserSessions.clear()
            terminalSession?.close()
        }
    }
    // The top restored window on the current desktop has the focus again, so Alt+F4 and Back reach it
    var focusedWindowId by remember {
        mutableStateOf(openWindows.lastOrNull { it.desktopId == (saved?.currentDesktop ?: FIRST_DESKTOP) && !it.isMinimized }?.id)
    }
    // Virtual desktops (Task View, Win+Ctrl+D): each window belongs to one; only the current one's show
    val desktops = remember {
        ((saved?.desktops ?: listOf(FIRST_DESKTOP)) + openWindows.map { it.desktopId }).distinct().toMutableStateList()
    }
    var currentDesktop by remember { mutableStateOf(saved?.currentDesktop?.takeIf { it in desktops } ?: desktops.first()) }
    var nextDesktopNumber by remember {
        mutableIntStateOf((desktops.maxOfOrNull { it.drop(1).toIntOrNull() ?: 1 } ?: 1) + 1)
    }
    /** What to write down about the open windows; private browser windows are left out on purpose. */
    fun savedWindows(): List<DesktopStore.SavedWindow> = openWindows.mapNotNull { w ->
        if (w.type != WindowType.BROWSER) return@mapNotNull DesktopStore.SavedWindow(w)
        val session = browserSessions[w.id]?.takeUnless { it.profile.ephemeral } ?: return@mapNotNull null
        DesktopStore.SavedWindow(
            window = w,
            profileId = session.profile.id,
            tabs = session.tabs.map { it.url },
            pinnedTabs = session.tabs.count { it.pinned },
            activeTab = session.activeIndex
        )
    }
    /** "Desktop N" flashes in the middle of the screen after a switch; the time makes each one new. */
    var desktopToast by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    // Snap layouts: where a dragged window would land, Snap assist, and the desktop area on screen (px)
    var snapPreview by remember { mutableStateOf<WindowPlace?>(null) }
    var snapAssist by remember { mutableStateOf<SnapAssistState?>(null) }
    var desktopAreaBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // Windows hidden by Win+D, shown again by the next Win+D
    var restoreAfterShowDesktop by remember { mutableStateOf(emptyList<String>()) }

    // Overlay indicators
    var isStartMenuOpen by remember { mutableStateOf(false) }
    var trayPanel by remember { mutableStateOf(TrayPanel.BOTH) }
    var isActionCenterOpen by remember { mutableStateOf(false) }
    var isWidgetsOpen by remember { mutableStateOf(false) }
    var isClipboardOpen by remember { mutableStateOf(false) }
    var isTaskViewOpen by remember { mutableStateOf(false) }
    var isHiddenIconsOpen by remember { mutableStateOf(false) }
    var chevronCenterPx by remember { mutableStateOf(Float.NaN) }
    val trayStatus = rememberTrayStatus()
    val runningAppPackages by AppWindows.running.collectAsState()
    val visibleAppWindows by AppWindows.visible.collectAsState()
    var nightLightEnabled by remember { mutableStateOf(saved?.nightLightEnabled ?: false) }
    var nightLightStrength by remember { mutableStateOf(NightLight.savedStrength(context)) }
    val nightLightSystemWide by NightLight.systemWide.collectAsState()
    // Over every app when Android allows it; re-checked when the user comes back from granting access
    // Automation rules can switch night light; the request is cleared once applied
    val automationNightLight by Automation.nightLight.collectAsState()
    LaunchedEffect(automationNightLight) {
        automationNightLight?.let { nightLightEnabled = it; Automation.nightLightApplied() }
    }
    LaunchedEffect(nightLightEnabled, nightLightStrength) {
        NightLight.apply(context, nightLightEnabled, nightLightStrength)
    }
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
                // Overlay access may have just been granted in Settings
                NightLight.apply(context, nightLightEnabled, nightLightStrength)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Desktop interaction
    var showContextMenu by remember { mutableStateOf(false) }
    var showDesktopIcons by remember { mutableStateOf(saved?.showDesktopIcons ?: true) }
    val iconPositions = remember { mutableStateMapOf<String, GridCell>().apply { putAll(saved?.iconPositions.orEmpty()) } }
    var autoArrange by remember { mutableStateOf(saved?.autoArrange ?: false) }
    // Refresh hides the icons for a moment, the way Windows redraws the desktop
    var refreshingIcons by remember { mutableStateOf(false) }
    var shortcutPickerOpen by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedIconId by remember { mutableStateOf<String?>(null) }

    // Device notifications (needs notification access) and the toast banner for new ones
    val deviceNotifications by NotificationHub.notifications.collectAsState()
    var notificationToast by remember { mutableStateOf<WinNotification?>(null) }
    var lastToast by remember { mutableStateOf<WinNotification?>(null) } // kept during the exit animation
    LaunchedEffect(Unit) {
        NotificationHub.posted.collect {
            if (FocusAssist.active.value) return@collect // Focus Assist holds banners back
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
                pinsInitialized = pinsInitialized,
                showDesktopIcons = showDesktopIcons,
                iconPositions = iconPositions.toMap(),
                autoArrange = autoArrange,
                accent = appearance.accent,
                transparency = appearance.transparency,
                windows = savedWindows(),
                desktops = desktops.toList(),
                currentDesktop = currentDesktop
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
                    pinnedStart.toList(), pinnedTaskbar.toList(), pinsInitialized, showDesktopIcons,
                    iconPositions.toMap(), autoArrange, appearance.accent, appearance.transparency, savedWindows(), desktops.toList(), currentDesktop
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
            // Already open on another desktop: go there
            if (existing.desktopId != currentDesktop) {
                currentDesktop = existing.desktopId
                desktopToast = desktops.indexOf(existing.desktopId) + 1 to System.currentTimeMillis()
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
                    yDp = (48 + openWindows.size * 28).dp,
                    desktopId = currentDesktop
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
        if (id == WindowType.REMOTE_DESKTOP.name) RemoteDesktops.session.disconnect()
        openWindows.removeAll { it.id == id }
        if (focusedWindowId == id) {
            focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop }?.id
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
    // A site installed as an app opens in its own window, without tabs or address bar
    val openWebApp: (String, String) -> Unit = { name, url ->
        val id = WEB_APP_PREFIX + url.hashCode()
        if (id !in browserSessions) {
            browserSessions[id] = newBrowserSession(browserProfiles.lastUsed(), false).also {
                it.appMode = true
                it.restoreTabs(listOf(url), 0, 0)
            }
        }
        openWindow(WindowType.BROWSER, id, name)
    }
    installWebAppHolder[0] = { name, url ->
        if (desktopFiles.none { it.type == DesktopFileType.WEB_APP && it.content == url }) {
            desktopFiles.add(
                DesktopFile(
                    id = "web_${url.hashCode()}_${System.currentTimeMillis()}",
                    name = name,
                    content = url,
                    type = DesktopFileType.WEB_APP,
                    modified = System.currentTimeMillis()
                )
            )
        }
        Toast.makeText(context, strings.fileAddedToast(name), Toast.LENGTH_SHORT).show()
    }
    val pickProfile: (String, BrowserProfile, Boolean) -> Unit = { windowId, profile, fresh ->
        val existing = browserSessions.entries.firstOrNull { it.value.profile.id == profile.id }?.key
        if (existing != null) {
            closeWindow(windowId)
            openProfileHolder[0](profile, fresh)
        } else browserSessions[windowId] = newBrowserSession(profile, fresh)
    }

    val focusWindow: (String) -> Unit = { id ->
        // A window on another desktop takes you there, as on Windows
        openWindows.firstOrNull { it.id == id }?.let { w ->
            if (w.desktopId != currentDesktop) {
                currentDesktop = w.desktopId
                desktopToast = desktops.indexOf(w.desktopId) + 1 to System.currentTimeMillis()
            }
        }
        focusedWindowId = id
        val index = openWindows.indexOfFirst { it.id == id }
        if (index != -1 && index != openWindows.size - 1) {
            val win = openWindows.removeAt(index)
            openWindows.add(win)
        }
    }

    val switchDesktop: (String) -> Unit = { id ->
        if (id in desktops && id != currentDesktop) {
            currentDesktop = id
            focusedWindowId = openWindows.lastOrNull { it.desktopId == id && !it.isMinimized }?.id
            snapAssist = null
            desktopToast = desktops.indexOf(id) + 1 to System.currentTimeMillis()
        }
    }
    val newDesktop: () -> Unit = {
        val id = "d${nextDesktopNumber++}"
        desktops.add(id)
        switchDesktop(id)
    }
    // Closing a desktop moves its windows to the one on its left (the right one for the first)
    val closeDesktop: (String) -> Unit = { id ->
        val i = desktops.indexOf(id)
        if (i != -1 && desktops.size > 1) {
            val target = desktops[if (i > 0) i - 1 else 1]
            openWindows.replaceAll { if (it.desktopId == id) it.copy(desktopId = target) else it }
            if (currentDesktop == id) switchDesktop(target)
            desktops.remove(id)
        }
    }
    val moveWindowToDesktop: (String, String) -> Unit = { windowId, desktopId ->
        val i = openWindows.indexOfFirst { it.id == windowId }
        if (i != -1) {
            openWindows[i] = openWindows[i].copy(desktopId = desktopId)
            if (focusedWindowId == windowId) focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized }?.id
        }
    }

    val placeWindow: (String, WindowPlace) -> Unit = { id, place ->
        val index = openWindows.indexOfFirst { it.id == id }
        if (index != -1) {
            openWindows[index] = openWindows[index].copy(
                snap = place.snap, isMaximized = place.maximized, isMinimized = place.minimized
            )
            if (place.minimized) {
                if (focusedWindowId == id) focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized }?.id
            } else focusWindow(id)
        }
    }

    // Snapping one window offers the others for the zones its layout leaves empty
    val snapWithAssist: (String, SnapLayout?, SnapRect) -> Unit = { id, layout, zone ->
        placeWindow(id, WindowPlace(zone, maximized = false))
        val zones = Snap.remaining(layout, zone)
        snapAssist = if (zones.isNotEmpty() && openWindows.any { it.id != id }) SnapAssistState(zones, setOf(id)) else null
    }

    // Back button closes menus, then the focused window. On the bare desktop it does nothing,
    // like a real home screen (use Start > Power to sign out).
    BackHandler {
        when {
            isTaskViewOpen -> isTaskViewOpen = false
            isWidgetsOpen -> isWidgetsOpen = false
            isClipboardOpen -> isClipboardOpen = false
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
                    focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized && it.id != id }?.id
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
        Shortcuts.events.collect { shortcut ->
            fun closeMenus() {
                isStartMenuOpen = false
                isActionCenterOpen = false
                isHiddenIconsOpen = false
                isTaskViewOpen = false
                showContextMenu = false
                isWidgetsOpen = false
                isClipboardOpen = false
            }
            when (shortcut) {
                DesktopShortcut.START -> {
                    val open = !isStartMenuOpen
                    closeMenus()
                    startMenuFocusSearch = false
                    isStartMenuOpen = open
                }
                DesktopShortcut.SEARCH -> {
                    closeMenus()
                    startMenuFocusSearch = true
                    isStartMenuOpen = true
                }
                DesktopShortcut.SHOW_DESKTOP -> {
                    // Like Windows: a second Win+D brings the windows back
                    closeMenus()
                    val anyShown = openWindows.any { it.desktopId == currentDesktop && !it.isMinimized }
                    if (anyShown) {
                        restoreAfterShowDesktop = openWindows.filter { it.desktopId == currentDesktop && !it.isMinimized }.map { it.id }
                        openWindows.replaceAll { if (it.desktopId == currentDesktop) it.copy(isMinimized = true) else it }
                        focusedWindowId = null
                    } else {
                        openWindows.replaceAll { if (it.id in restoreAfterShowDesktop) it.copy(isMinimized = false) else it }
                        focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized }?.id
                        restoreAfterShowDesktop = emptyList()
                    }
                }
                DesktopShortcut.FILE_EXPLORER -> { closeMenus(); openWindow(WindowType.THIS_PC, null, strings.fileExplorer) }
                DesktopShortcut.TASK_VIEW -> { val open = !isTaskViewOpen; closeMenus(); isTaskViewOpen = open }
                DesktopShortcut.ACTION_CENTER, DesktopShortcut.NOTIFICATIONS -> {
                    val panel = if (shortcut == DesktopShortcut.ACTION_CENTER) TrayPanel.QUICK_SETTINGS else TrayPanel.NOTIFICATIONS
                    val open = !(isActionCenterOpen && trayPanel == panel)
                    closeMenus()
                    trayPanel = panel
                    isActionCenterOpen = open
                }
                DesktopShortcut.SETTINGS -> { closeMenus(); openWindow(WindowType.SETTINGS, null, strings.settings) }
                DesktopShortcut.TASK_MANAGER -> { closeMenus(); openWindow(WindowType.TASK_MANAGER, null, TASK_MANAGER_TITLE) }
                DesktopShortcut.SCREENSHOT -> Snipping.start(context)
                DesktopShortcut.WIDGETS -> { val open = !isWidgetsOpen; closeMenus(); isWidgetsOpen = open }
                DesktopShortcut.CLIPBOARD -> { val open = !isClipboardOpen; closeMenus(); isClipboardOpen = open }
                DesktopShortcut.TERMINAL -> { closeMenus(); openWindow(WindowType.TERMINAL, null, strings.terminal) }
                DesktopShortcut.CLOSE_WINDOW -> {
                    if (isStartMenuOpen || isActionCenterOpen || isTaskViewOpen) closeMenus()
                    else focusedWindowId?.let(requestClose)
                }
                DesktopShortcut.LOCK -> Unit // handled by the accessibility service; nothing to show without it
                DesktopShortcut.NEW_DESKTOP -> { closeMenus(); newDesktop() }
                DesktopShortcut.PREVIOUS_DESKTOP, DesktopShortcut.NEXT_DESKTOP -> {
                    val i = desktops.indexOf(currentDesktop) + if (shortcut == DesktopShortcut.NEXT_DESKTOP) 1 else -1
                    desktops.getOrNull(i)?.let { closeMenus(); switchDesktop(it) }
                }
                DesktopShortcut.CLOSE_DESKTOP -> { closeMenus(); closeDesktop(currentDesktop) }
                DesktopShortcut.SNAP_LEFT, DesktopShortcut.SNAP_RIGHT, DesktopShortcut.SNAP_UP, DesktopShortcut.SNAP_DOWN -> {
                    val win = openWindows.firstOrNull { it.id == focusedWindowId && !it.isMinimized }
                    if (win != null) {
                        snapAssist = null
                        placeWindow(win.id, Snap.keyboard(WindowPlace(win.snap, win.isMaximized), shortcut))
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.openNotifications.collect {
            trayPanel = TrayPanel.BOTH
            isActionCenterOpen = true
            isStartMenuOpen = false
            isHiddenIconsOpen = false
        }
    }
    LaunchedEffect(Unit) {
        HomeEvents.homePressed.collect {
            isTaskViewOpen = false
            isWidgetsOpen = false
            isClipboardOpen = false
            isStartMenuOpen = false
            isActionCenterOpen = false
            isHiddenIconsOpen = false
            showContextMenu = false
        }
    }
    LaunchedEffect(Unit) {
        StoreNav.requests.collect { _ ->
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            StoreNav.requests.resetReplayCache()
            openWindow(WindowType.STORE, null, STORE_TITLE)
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
                    focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized && it.id != id }?.id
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
    val onPower: (PowerAction) -> Unit = { action ->
        isStartMenuOpen = false
        when (action) {
            // Real lock (screen off + Android keyguard) when the power service is on;
            // otherwise show the lock screen.
            PowerAction.LOCK -> if (!PowerActions.sleep() && !PowerActions.lockDevice()) LockScreenActivity.show(context)
            PowerAction.SIGN_OUT -> isShuttingDown = true
            PowerAction.RESTART, PowerAction.SHUT_DOWN -> if (!PowerActions.reboot(action == PowerAction.SHUT_DOWN) && !PowerActions.openPowerMenu()) {
                Toast.makeText(context, strings.powerNeedsAccessibility, Toast.LENGTH_LONG).show()
                openWindow(WindowType.SETTINGS, null, strings.settings)
            }
        }
    }
    /** Brings a built-in app forward (opening it if needed); unlike the taskbar button it never minimizes. */
    val showBuiltIn: (WindowType) -> Unit = { type ->
        val i = openWindows.indexOfFirst { it.type == type }
        if (i == -1) openWindow(type, null, builtInLabel(type, strings))
        else {
            if (openWindows[i].isMinimized) openWindows[i] = openWindows[i].copy(isMinimized = false)
            focusWindow(openWindows[i].id)
        }
        isStartMenuOpen = false
    }
    val showWindow: (String) -> Unit = { id ->
        val i = openWindows.indexOfFirst { it.id == id }
        if (i != -1) {
            if (openWindows[i].isMinimized) openWindows[i] = openWindows[i].copy(isMinimized = false)
            focusWindow(id)
        }
        isStartMenuOpen = false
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
        term.onRequestPermission = { permission -> (context as? Activity)?.let { ActivityCompat.requestPermissions(it, arrayOf(permission), 0) } }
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
                    type = DesktopFileType.APP_SHORTCUT,
                    modified = System.currentTimeMillis()
                )
            )
        }
        Toast.makeText(context, strings.fileAddedToast(app.label), Toast.LENGTH_SHORT).show()
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalNightLight provides NightLightControl(
            enabled = nightLightEnabled,
            strength = nightLightStrength,
            onEnabledChange = { nightLightEnabled = it },
            onStrengthChange = { nightLightStrength = it; NightLight.saveStrength(context, it) },
        ),
        LocalAppearance provides appearance,
        LocalBackdrop provides Backdrop(wallpaperTheme, rootSize, appearance.transparency, spotlightPhoto),
    ) {
    ClearDataDialogHost()
    ApkInstallDialogHost()
    // Container filling full screen
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it.toSize() }
            // Swipe down from the top edge opens the Windows notification center (Android's shade is replaced)
            .topEdgeSwipe(enabled = remember { ShadeGuard.isEnabled(context) }) {
                trayPanel = TrayPanel.BOTH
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
        // Icons start right under the top edge, like Windows (only the status bar, if shown, is kept clear)
        var desktopIconsOrigin by remember { mutableStateOf(Offset.Zero) }
        Box(
            modifier = Modifier
                .desktopArea()
                .onGloballyPositioned { desktopIconsOrigin = it.positionInRoot() }
                // Right-click with a mouse or touchpad opens the desktop menu, like on Windows
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                val p = e.changes.first().position
                                contextMenuOffset = p + desktopIconsOrigin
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
            // Icons sit on a grid, filling each column top to bottom (like Windows); drag one to move it
            BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
                val cell = DesktopGrid.cellSize(iconSize)
                val rows = DesktopGrid.rows(maxHeight, cell)
                val cols = DesktopGrid.cols(maxWidth, cell)
                // The Mac style keeps Trash in the Dock, not on the desktop, and lines icons up from the right
                val mac = DesktopStyle.mac
                val shownFiles = if (mac) desktopFiles.filter { it.type != DesktopFileType.RECYCLE_BIN } else desktopFiles.toList()
                val gridLayout = DesktopGrid.layout(shownFiles.map { it.id }, iconPositions, rows, cols, autoArrange)
                val dropIcon: (String, GridCell) -> Unit = { id, target ->
                    if (autoArrange) {
                        // Reorder what is shown; anything hidden in this style keeps its place at the end
                        val from = shownFiles.indexOfFirst { it.id == id }
                        val reordered = DesktopGrid.reorder(shownFiles, from, DesktopGrid.indexOf(target, rows))
                        val hidden = desktopFiles.filter { f -> shownFiles.none { it.id == f.id } }
                        desktopFiles.clear()
                        desktopFiles.addAll(reordered + hidden)
                    } else {
                        iconPositions.putAll(DesktopGrid.drop(gridLayout, id, target, rows, cols))
                    }
                }
                if (showDesktopIcons && !refreshingIcons) shownFiles.forEach { file -> key(file.id) {
                    val place = gridLayout[file.id] ?: GridCell(0, 0)
                    var dragOffset by remember { mutableStateOf(Offset.Zero) }
                    val currentPlace by rememberUpdatedState(place)
                    val currentDrop by rememberUpdatedState(dropIcon)
                    val isSelected = selectedIconId == file.id
                    val isRecycleNotEmpty = file.id == "recycle_bin" && recycleBinFiles.isNotEmpty()
                    val shortcutApp = if (file.type == DesktopFileType.APP_SHORTCUT) appsByKey[file.content] else null
                    var iconMenuOpen by remember { mutableStateOf(false) }

                    val openItem: () -> Unit = {
                        when (file.type) {
                            DesktopFileType.THIS_PC -> openWindow(WindowType.THIS_PC, null, strings.thisPc)
                            DesktopFileType.RECYCLE_BIN -> openWindow(WindowType.RECYCLE_BIN, null, strings.recycleBin)
                            DesktopFileType.NOTEPAD -> openWindow(WindowType.NOTEPAD, file.id, file.name)
                            DesktopFileType.FOLDER ->
                                if (File(file.content).isDirectory) openWindow(WindowType.THIS_PC, file.id, file.name)
                                else Toast.makeText(context, strings.folderMissing, Toast.LENGTH_SHORT).show()
                            DesktopFileType.APP_SHORTCUT ->
                                if (shortcutApp != null) launchApp(shortcutApp)
                                else Toast.makeText(context, strings.appCouldNotOpen(file.name), Toast.LENGTH_SHORT).show()
                            DesktopFileType.WEB_APP -> openWebApp(file.name, file.content)
                        }
                    }

                    Box(
                        Modifier
                            .offset(if (mac) maxWidth - cell.width * (place.col + 1) else cell.width * place.col, cell.height * place.row)
                            .zIndex(if (dragOffset != Offset.Zero) 1f else 0f)
                            .graphicsLayer {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                                alpha = if (dragOffset != Offset.Zero) 0.75f else 1f
                            }
                    ) {
                    Column(
                        modifier = Modifier
                            .width(iconSize.dp + 32.dp) // room for the icon + padding at every icon size
                            .testTag("file_shortcut_${file.id}")
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { selectedIconId = file.id },
                                    onDragEnd = {
                                        val p = currentPlace
                                        val target = DesktopGrid.cellAt(
                                            cell.width * p.col + cell.width / 2 + (if (mac) -dragOffset.x else dragOffset.x).toDp(),
                                            cell.height * p.row + cell.height / 2 + dragOffset.y.toDp(),
                                            cell, rows, cols
                                        )
                                        dragOffset = Offset.Zero
                                        currentDrop(file.id, target)
                                    },
                                    onDragCancel = { dragOffset = Offset.Zero },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount
                                    }
                                )
                            }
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
                                DesktopFileType.WEB_APP -> WebAppIcon(file.name, iconSize.dp * 0.8f)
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
                        modifier = Modifier.background(Color(0xFF263048).tone)
                    ) {
                        MenuEntry(strings.open, { iconMenuOpen = false }) { openItem() }
                        if (shortcutApp != null) {
                            MenuEntry(
                                if (shortcutApp.key in pinnedStart) strings.unpinFromStart else strings.pinToStart,
                                { iconMenuOpen = false }, tag = "desktop_icon_pin_start"
                            ) { togglePin(pinnedStart, shortcutApp) }
                            MenuEntry(
                                if (shortcutApp.key in pinnedTaskbar) strings.unpinFromTaskbar else strings.pinToTaskbar,
                                { iconMenuOpen = false }, tag = "desktop_icon_pin_taskbar"
                            ) { togglePin(pinnedTaskbar, shortcutApp) }
                        }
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
                } }
            }
        }

        // Above the icons so it can be tapped, below the windows like on Windows
        if (wallpaperTheme == WallpaperTheme.SPOTLIGHT) SpotlightBadge { url -> HomeEvents.openUrl.tryEmit(url) }
        // 3. Render Windows Overlap on the Desktop Space
        val external by SecondScreen.display.collectAsState()
        val secondScreenIds = remember { mutableStateListOf<String>() }
        // Closed windows leave the second screen too
        LaunchedEffect(openWindows.size) { secondScreenIds.retainAll { id -> openWindows.any { it.id == id } } }
        fun moveScreen(id: String) {
            if (!secondScreenIds.remove(id)) {
                secondScreenIds.add(id)
                val index = openWindows.indexOfFirst { it.id == id }
                if (index != -1) openWindows[index] = openWindows[index].copy(isMinimized = false)
            }
        }
        Box(
            Modifier
                .desktopArea()
                .onGloballyPositioned { desktopAreaBounds = it.boundsInRoot() }
        )
        val windowLayer: @Composable (OpenWindow, Boolean) -> Unit = { window, second ->
            DesktopWindowLayer(
                // On a phone every window fills the screen above the taskbar, like apps do
                window = if (second || compactScreen) window.copy(isMaximized = true, snap = null) else window,
                fixed = second || compactScreen,
                onMoveScreen = if (external == null) null else { { moveScreen(window.id) } },
                browserSession = browserSessions[window.id],
                onPickProfile = { profile, fresh -> pickProfile(window.id, profile, fresh) },
                terminalSession = terminalSession,
                folderPath = desktopFiles.find { it.id == window.associatedFileId && it.type == DesktopFileType.FOLDER }?.content,
                isFocused = second || focusedWindowId == window.id,
                recycleBinSize = recycleBinFiles.size,
                onFocus = { focusWindow(window.id) },
                onClose = { requestClose(window.id) },
                onMinimize = {
                    if (second) moveScreen(window.id)
                    else openWindows[openWindows.indexOfFirst { it.id == window.id }] = window.copy(isMinimized = true)
                },
                onMaximizeToggle = {
                    openWindows[openWindows.indexOfFirst { it.id == window.id }] = window.copy(isMaximized = !window.isMaximized, snap = null)
                },
                onSnap = { layout, zone -> snapWithAssist(window.id, layout, zone) },
                onWindowDragStart = { pointer ->
                    snapAssist = null
                    val index = openWindows.indexOfFirst { it.id == window.id }
                    val win = openWindows.getOrNull(index)
                    if (win != null && (win.isMaximized || win.snap != null)) {
                        // Like Windows: dragging a maximized or snapped window restores it under the pointer
                        val size = WindowResize.size(win, screenWidth, screenHeight)
                        val (nx, ny) = with(density) {
                            clampWindowPosition(
                                (pointer.x - desktopAreaBounds.left).toDp() - size.width / 2,
                                (pointer.y - desktopAreaBounds.top).toDp() - 19.dp,
                                size, screenWidth, screenHeight
                            )
                        }
                        openWindows[index] = win.copy(isMaximized = false, snap = null, xDp = nx, yDp = ny)
                    }
                },
                onWindowDrag = { dx, dy, pointer ->
                    val index = openWindows.indexOfFirst { it.id == window.id }
                    val win = openWindows.getOrNull(index)
                    if (win != null && !win.isMaximized && win.snap == null) {
                        val (nx, ny) = clampWindowPosition(
                            win.xDp + dx, win.yDp + dy,
                            WindowResize.size(win, screenWidth, screenHeight), screenWidth, screenHeight
                        )
                        openWindows[index] = win.copy(xDp = nx, yDp = ny)
                    }
                    snapPreview = with(density) {
                        Snap.edgeZone(
                            (pointer.x - desktopAreaBounds.left).toDp(), (pointer.y - desktopAreaBounds.top).toDp(),
                            desktopAreaBounds.width.toDp(), desktopAreaBounds.height.toDp()
                        )
                    }
                },
                onWindowResize = { edge, dx, dy ->
                    val index = openWindows.indexOfFirst { it.id == window.id }
                    val win = openWindows.getOrNull(index)
                    if (win != null && !win.isMaximized && win.snap == null) {
                        val size = WindowResize.size(win, screenWidth, screenHeight)
                        val (x, y) = clampWindowPosition(win.xDp, win.yDp, size, screenWidth, screenHeight)
                        val b = WindowResize.resize(
                            WindowBounds(x, y, size.width, size.height), edge, dx, dy,
                            screenWidth, screenHeight - TaskbarHeight
                        )
                        openWindows[index] = win.copy(xDp = b.x, yDp = b.y, widthDp = b.width, heightDp = b.height)
                    }
                },
                onWindowDragEnd = { dropped ->
                    val place = snapPreview
                    snapPreview = null
                    if (dropped && place != null) {
                        val zone = place.snap
                        if (zone != null) snapWithAssist(window.id, null, zone) else placeWindow(window.id, place)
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
                        desktopFiles[index] = desktopFiles[index].copy(content = contentText, modified = System.currentTimeMillis())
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
        openWindows.forEach { window ->
            if (window.desktopId == currentDesktop && !(external != null && window.id in secondScreenIds)) key(window.id) {
                // Windows grow out of the bottom of the screen when opened or restored, and shrink back
                // into it when minimized, so it is always clear where a window went
                val shown = remember { MutableTransitionState(false) }
                shown.targetState = !window.isMinimized
                if (shown.currentState || shown.targetState) AnimatedVisibility(
                    visibleState = shown,
                    modifier = Modifier.fillMaxSize(),
                    enter = scaleIn(spring(dampingRatio = 0.78f, stiffness = 420f), initialScale = 0.35f, transformOrigin = WindowOrigin) +
                        fadeIn(tween(160)) + slideInVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) { it / 5 },
                    exit = scaleOut(tween(220, easing = FastOutLinearInEasing), targetScale = 0.25f, transformOrigin = WindowOrigin) +
                        fadeOut(tween(200)) + slideOutVertically(tween(220, easing = FastOutLinearInEasing)) { it / 4 },
                ) {
                    // A Box gives the window loose constraints again, so it keeps its own size
                    Box(Modifier.fillMaxSize()) { windowLayer(window, false) }
                }
            }
        }
        // Windows moved to the second screen, the last one on top
        external?.let { display ->
            val moved = secondScreenIds.mapNotNull { id -> openWindows.find { it.id == id } }
            SecondScreenHost(display) {
                SecondScreenDesktop(wallpaperTheme, moved, onFront = { w -> secondScreenIds.remove(w.id); secondScreenIds.add(w.id) }) { w ->
                    windowLayer(w, true)
                }
            }
        }

        snapPreview?.let { SnapPreview(it) }
        snapAssist?.let { assist ->
            val candidates = openWindows.filter { it.id !in assist.placed && it.desktopId == currentDesktop }.reversed().map { w ->
                SnapCandidate(w.id, windowTitle(w, strings)) { WindowTypeIcon(w.type, recycleBinFiles.isEmpty(), 18.dp) }
            }
            val zone = assist.zones.firstOrNull()
            if (zone == null || candidates.isEmpty()) snapAssist = null
            else SnapAssist(
                zone = zone,
                candidates = candidates,
                onPick = { id ->
                    placeWindow(id, WindowPlace(zone, maximized = false))
                    val rest = assist.zones.drop(1)
                    snapAssist = if (rest.isEmpty()) null else SnapAssistState(rest, assist.placed + id)
                },
                onDismiss = { snapAssist = null }
            )
        }

        // Task View (replaces Android's Recents on the desktop); the taskbar stays on top of it
        if (isTaskViewOpen) {
            val runningApps = runningAppPackages.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } }
            val items = openWindows.filter { it.desktopId == currentDesktop }.map { TaskViewItem.Desktop(it) } +
                runningApps.map { TaskViewItem.App(it) }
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
                desktops = desktops.toList(),
                currentDesktop = currentDesktop,
                desktopWindows = desktops.associateWith { d -> openWindows.filter { it.desktopId == d }.map { it.type } },
                onSwitchDesktop = switchDesktop,
                onNewDesktop = newDesktop,
                onCloseDesktop = closeDesktop,
                onMoveWindow = moveWindowToDesktop,
                modifier = Modifier.padding(bottom = TaskbarHeight)
            )
        }

        // "Desktop 2" after switching desktops
        if (!isTaskViewOpen) desktopToast?.let { (number, time) ->
            LaunchedEffect(time) {
                delay(1100)
                desktopToast = null
            }
            Text(
                strings.desktopName(number),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xE6202638).tone)
                    .testTag("desktop_toast")
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            )
        }

        // 4. Taskbar (centered buttons, running windows, system tray); the Mac style has a menu bar and a Dock instead
        if (DesktopStyle.mac) MacShellLayer(
            openWindows = openWindows,
            currentDesktop = currentDesktop,
            focusedWindowId = focusedWindowId,
            installedApps = installedApps,
            pinnedApps = pinnedTaskbar.mapNotNull { appsByKey[it] },
            runningApps = runningAppPackages.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } },
            activeAppPackage = visibleAppWindows.firstOrNull { it.focused }?.packageName,
            recycleBinEmpty = recycleBinFiles.isEmpty(),
            isLaunchpadOpen = isStartMenuOpen && !startMenuFocusSearch,
            isSpotlightOpen = isStartMenuOpen && startMenuFocusSearch,
            isControlCenterOpen = isActionCenterOpen && trayPanel == TrayPanel.QUICK_SETTINGS,
            isNotificationsOpen = isActionCenterOpen && trayPanel != TrayPanel.QUICK_SETTINGS,
            trayStatus = trayStatus,
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            nightLightEnabled = nightLightEnabled,
            onNightLightToggle = { nightLightEnabled = it },
            maxPanelHeight = screenHeight - MenuBarHeight - TaskbarHeight - 16.dp,
            onLaunchpad = { open ->
                isActionCenterOpen = false
                startMenuFocusSearch = false
                isStartMenuOpen = open
            },
            onSpotlight = { open ->
                isActionCenterOpen = false
                startMenuFocusSearch = true
                isStartMenuOpen = open
            },
            onPanel = { panel ->
                isStartMenuOpen = false
                isActionCenterOpen = !(isActionCenterOpen && (trayPanel == panel || panel == TrayPanel.NOTIFICATIONS && trayPanel == TrayPanel.BOTH))
                trayPanel = panel
            },
            onClosePanel = { isActionCenterOpen = false },
            onClipboard = { isActionCenterOpen = false; isClipboardOpen = true },
            onSettings = { isActionCenterOpen = false; showBuiltIn(WindowType.SETTINGS) },
            onBuiltIn = showBuiltIn,
            onWindow = showWindow,
            onLaunchApp = launchApp,
            onTogglePinApp = { togglePin(pinnedTaskbar, it) },
            onQuitApp = { AppWindows.close(it.packageName) },
            onAppInfo = { AppsRepository.openAppInfo(context, it) },
            onCloseWindow = requestClose,
            onMinimizeWindow = { id ->
                val i = openWindows.indexOfFirst { it.id == id }
                if (i != -1) openWindows[i] = openWindows[i].copy(isMinimized = true)
                focusedWindowId = openWindows.lastOrNull { it.desktopId == currentDesktop && !it.isMinimized && it.id != id }?.id
            },
            onZoomWindow = { id ->
                val i = openWindows.indexOfFirst { it.id == id }
                if (i != -1) openWindows[i] = openWindows[i].copy(isMaximized = !openWindows[i].isMaximized, snap = null)
            },
            onBringAllToFront = {
                openWindows.replaceAll { if (it.desktopId == currentDesktop) it.copy(isMinimized = false) else it }
            },
            onMissionControl = { isStartMenuOpen = false; isActionCenterOpen = false; isTaskViewOpen = !isTaskViewOpen },
            onShowDesktop = {
                openWindows.replaceAll { if (it.desktopId == currentDesktop) it.copy(isMinimized = true) else it }
                focusedWindowId = null
            },
            onPower = onPower,
            onLockScreen = { LockScreenActivity.show(context) },
            onWebSearch = { q -> isStartMenuOpen = false; HomeEvents.openUrl.tryEmit(webSearchUrl(q)) },
        ) else Taskbar(
            openWindows = openWindows.filter { it.desktopId == currentDesktop },
            focusedWindowId = focusedWindowId,
            pinnedApps = pinnedTaskbar.mapNotNull { appsByKey[it] },
            runningApps = runningAppPackages.mapNotNull { pkg -> installedApps.firstOrNull { it.packageName == pkg } },
            activeAppPackage = visibleAppWindows.firstOrNull()?.packageName,
            isStartOpen = isStartMenuOpen,
            isQuickPanelOpen = isActionCenterOpen && trayPanel == TrayPanel.QUICK_SETTINGS,
            isCalendarOpen = isActionCenterOpen && trayPanel == TrayPanel.NOTIFICATIONS,
            isHiddenIconsOpen = isHiddenIconsOpen,
            trayStatus = trayStatus,
            batteryLevel = batteryLevel,
            isCharging = isCharging,
            time = currentSystemTime,
            date = currentSystemDate,
            notificationCount = deviceNotifications.size,
            isWidgetsOpen = isWidgetsOpen,
            onWidgets = {
                val open = !isWidgetsOpen
                isStartMenuOpen = false
                isActionCenterOpen = false
                isHiddenIconsOpen = false
                isWidgetsOpen = open
            },
            onStart = {
                isWidgetsOpen = false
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
            onTogglePinApp = { togglePin(pinnedTaskbar, it) },
            onRunningApp = { app ->
                // Like Windows: clicking the active app minimizes it, otherwise brings it to the front
                if (visibleAppWindows.firstOrNull()?.packageName == app.packageName) AppWindows.minimize(context)
                else launchApp(app)
            },
            onCloseApp = { app -> AppWindows.close(app.packageName) },
            onTray = {
                isActionCenterOpen = !(isActionCenterOpen && trayPanel == TrayPanel.QUICK_SETTINGS)
                trayPanel = TrayPanel.QUICK_SETTINGS
                isStartMenuOpen = false
                isHiddenIconsOpen = false
            },
            onClock = {
                isActionCenterOpen = !(isActionCenterOpen && trayPanel == TrayPanel.NOTIFICATIONS)
                trayPanel = TrayPanel.NOTIFICATIONS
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
        if (!DesktopStyle.mac) AnimatedVisibility(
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
                onPower = onPower,
                userName = userName ?: strings.user,
                onUserClick = { isStartMenuOpen = false; renamingUser = true }
            )
        }

        // 5a. Widgets board, sliding in from the left; tapping outside closes it
        if (isWidgetsOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = TaskbarHeight)
                    .clickable(interactionSource = null, indication = null) { isWidgetsOpen = false }
            )
        }
        AnimatedVisibility(
            visible = isWidgetsOpen,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 12.dp, bottom = TaskbarHeight + 12.dp)
        ) {
            WidgetsBoard(
                onClose = { isWidgetsOpen = false },
                maxHeight = screenHeight - TaskbarHeight - 24.dp
            )
        }

        // 6. Action Center System Panel Overlay (Bottom-Right Action Tray)
        if (!DesktopStyle.mac) AnimatedVisibility(
            visible = isActionCenterOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = TaskbarHeight + 12.dp, end = 12.dp)
        ) {
            ActionCenter(
                mode = trayPanel,
                nightLightEnabled = nightLightEnabled,
                onNightLightToggle = { nightLightEnabled = it },
                batteryPercent = batteryLevel,
                isCharging = isCharging,
                maxHeight = screenHeight - TaskbarHeight - 24.dp,
                onClipboard = {
                    isActionCenterOpen = false
                    isClipboardOpen = true
                },
                onTouchpad = if (external == null) null else { {
                    isActionCenterOpen = false
                    SecondScreen.touchpad = true
                } },
                onOpenSettings = {
                    isActionCenterOpen = false
                    openWindow(WindowType.SETTINGS, null, strings.settings)
                }
            )
        }

        // 6b. Clipboard history (Win+V), above the taskbar; tapping outside closes it
        if (isClipboardOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = TaskbarHeight)
                    .clickable(interactionSource = null, indication = null) { isClipboardOpen = false }
            )
        }
        AnimatedVisibility(
            visible = isClipboardOpen,
            enter = slideInVertically { it / 4 } + fadeIn(),
            exit = slideOutVertically { it / 4 } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = TaskbarHeight + 12.dp)
        ) {
            ClipboardPanel(maxHeight = screenHeight - TaskbarHeight - 24.dp, onClose = { isClipboardOpen = false })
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
            // Mac style: banners come in at the top right, under the menu bar
            modifier = Modifier
                .align(if (DesktopStyle.mac) Alignment.TopEnd else Alignment.BottomEnd)
                .padding(
                    top = if (DesktopStyle.mac) MenuBarHeight + 8.dp else 0.dp,
                    bottom = if (DesktopStyle.mac) 0.dp else TaskbarHeight + 12.dp,
                    end = 12.dp
                )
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
                actions = DesktopMenuActions(
                    iconSize = iconSize,
                    onIconSize = { iconSize = it },
                    showIcons = showDesktopIcons,
                    onShowIcons = { showDesktopIcons = it },
                    autoArrange = autoArrange,
                    onAutoArrange = { on ->
                        autoArrange = on
                        // Turning it on lines every icon up in order again, as on Windows
                        if (on) iconPositions.clear()
                    },
                    onSort = { by ->
                        val sorted = DesktopArrange.sorted(desktopFiles.toList(), by)
                        desktopFiles.clear()
                        desktopFiles.addAll(sorted)
                        iconPositions.clear()
                    },
                    onRefresh = {
                        selectedIconId = null
                        // Folders deleted elsewhere (File Explorer, another app) leave the desktop
                        desktopFiles.removeAll { it.type == DesktopFileType.FOLDER && !File(it.content).isDirectory }
                        refreshingIcons = true
                    },
                    onNewFolder = {
                        if (!StorageAccess.granted(context)) {
                            Toast.makeText(context, strings.folderNeedsAccess, Toast.LENGTH_LONG).show()
                            StorageAccess.request(context)
                        } else {
                            // Desktop folders are real folders in storage, under "Desktop", so every app sees them
                            val home = File(StorageAccess.root, "Desktop").apply { mkdirs() }
                            val dir = ExplorerFs.createFolder(home, strings.newFolderName)
                            if (dir == null) Toast.makeText(context, strings.folderMissing, Toast.LENGTH_SHORT).show()
                            else desktopFiles.add(
                                DesktopFile(
                                    id = "folder_${System.currentTimeMillis()}",
                                    name = dir.name,
                                    content = dir.absolutePath,
                                    type = DesktopFileType.FOLDER,
                                    modified = System.currentTimeMillis()
                                )
                            )
                        }
                    },
                    onNewShortcut = { shortcutPickerOpen = true },
                    onNewText = {
                        // Pick the first free number so names never collide (even after deletes)
                        var number = 1
                        while (desktopFiles.any { it.name == "${strings.newTextFilePrefix}_$number.txt" }) number++
                        val newName = "${strings.newTextFilePrefix}_$number.txt"
                        desktopFiles.add(
                            DesktopFile(
                                id = "new_txt_${System.currentTimeMillis()}",
                                name = newName,
                                content = strings.newTextFileContent,
                                type = DesktopFileType.NOTEPAD,
                                modified = System.currentTimeMillis()
                            )
                        )
                        Toast.makeText(context, strings.fileAddedToast(newName), Toast.LENGTH_SHORT).show()
                    },
                    onDisplaySettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    onPersonalize = { openWindow(WindowType.SETTINGS, null, strings.settings) },
                    onTerminal = { openWindow(WindowType.TERMINAL, null, strings.terminal) },
                    onNextBackground = {
                        val all = WallpaperTheme.entries
                        wallpaperTheme = all[(all.indexOf(wallpaperTheme) + 1) % all.size]
                    },
                ),
                onDismiss = { showContextMenu = false }
            )
        }
        if (shortcutPickerOpen) {
            ShortcutPickerDialog(
                apps = installedApps,
                onPick = { app ->
                    shortcutPickerOpen = false
                    addAppToDesktop(app)
                },
                onDismiss = { shortcutPickerOpen = false }
            )
        }
        LaunchedEffect(refreshingIcons) {
            if (refreshingIcons) {
                delay(150)
                refreshingIcons = false
            }
        }

        if (!isDefaultHome && !homeBannerHidden && !isShuttingDown) {
            DefaultHomeBanner(
                onSetDefault = { HomeRole.request(context) },
                onLater = { homeBannerHidden = true },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 24.dp)
            )
        }
        PermissionGuideDialog()
        // Asked once, like the Windows setup (unit tests start on a desktop that already has a user)
        val firstStart = userName == null && android.os.Build.FINGERPRINT != "robolectric"
        if ((firstStart || renamingUser) && !isShuttingDown) {
            UserNameDialog(
                initial = userName.orEmpty(),
                onDone = { UserProfile.setName(context, it); renamingUser = false },
                onCancel = if (userName == null) null else ({ renamingUser = false })
            )
        }
        // Setup comes right after the name, on every start until every permission is on
        val setupRequested by SetupWizardState.open.collectAsState()
        var setupNeeded by remember { mutableStateOf(android.os.Build.FINGERPRINT != "robolectric" && !SetupWizardState.allDone(context)) }
        if (!firstStart && (setupNeeded || setupRequested) && !isShuttingDown) {
            val close = {
                setupNeeded = false
                SetupWizardState.open.value = false
            }
            SetupWizard(onFinish = close, onSkip = close)
        }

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
        // (only when the system-wide layer can't be shown; otherwise it already covers the desktop)
        if (nightLightEnabled && !nightLightSystemWide) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(NightLight.tintColor(nightLightStrength))) // purely visual, touches pass through
            )
        }

        // 9. The tablet as the second screen's touchpad
        if (external != null && SecondScreen.touchpad) TouchpadOverlay { SecondScreen.touchpad = false }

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

/** A desktop window's name: system windows follow the current language, Notepad shows its file. */
fun windowTitle(window: OpenWindow, strings: Strings): String = macName(window.type, strings) ?: when (window.type) {
    WindowType.THIS_PC -> strings.thisPc
    WindowType.RECYCLE_BIN -> strings.recycleBin
    WindowType.CALCULATOR -> strings.calculator
    WindowType.SETTINGS -> strings.settings
    WindowType.NOTEPAD -> window.title
    WindowType.BROWSER -> strings.browser
    WindowType.TERMINAL -> strings.terminal
    WindowType.REMOTE_DESKTOP -> strings.remoteDesktop
    WindowType.PHONE_LINK -> strings.phoneLink
    WindowType.TASK_MANAGER -> TASK_MANAGER_TITLE
    WindowType.STORE -> STORE_TITLE
}

@Composable
fun WindowTypeIcon(type: WindowType, recycleBinEmpty: Boolean, size: Dp) = when (type) {
    WindowType.THIS_PC -> WinIconThisPC(sizeDp = size)
    WindowType.RECYCLE_BIN -> WinIconRecycleBin(sizeDp = size, isEmpty = recycleBinEmpty)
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

// Window Container Composable (Enables moving, resizing, closing and maximize status)
@Composable
fun DesktopWindowLayer(
    window: OpenWindow,
    browserSession: BrowserSession?,
    onPickProfile: (BrowserProfile, Boolean) -> Unit,
    terminalSession: TerminalSession?,
    /** File Explorer windows opened from a desktop folder start there. */
    folderPath: String?,
    isFocused: Boolean,
    recycleBinSize: Int,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximizeToggle: () -> Unit,
    /** Snap layouts flyout: a zone of a layout was picked. */
    onSnap: (SnapLayout, SnapRect) -> Unit,
    /** Title-bar drags; the pointer is in root coordinates (px). */
    onWindowDragStart: (Offset) -> Unit,
    onWindowDrag: (Dp, Dp, Offset) -> Unit,
    /** A floating window's edge or corner was dragged. */
    onWindowResize: (ResizeEdge, Dp, Dp) -> Unit,
    /** True when the drag ended normally (a drop), false when it was cancelled. */
    onWindowDragEnd: (Boolean) -> Unit,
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
    /** On the second screen: always full, no dragging, resizing or snapping. */
    fixed: Boolean = false,
    /** Set while a second screen is connected: moves the window to the other screen. */
    onMoveScreen: (() -> Unit)? = null,
) {
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val windowSize = WindowResize.size(window, screenWidth, screenHeight)
    // Re-clamp on every layout so windows stay reachable after rotation / split-screen resize.
    val (posX, posY) = clampWindowPosition(window.xDp, window.yDp, windowSize, screenWidth, screenHeight)
    var titleBarOrigin by remember { mutableStateOf(Offset.Zero) }
    var snapFlyoutOpen by remember { mutableStateOf(false) }

    // Maximized and snapped windows fill the desktop area (or their zone of it), above the taskbar.
    // A floating window's box reaches a little past its border on every side, for the resize grips.
    val floating = !window.isMaximized && window.snap == null
    val grip = WindowResize.GRIP
    val boxModifier = if (window.isMaximized) {
        Modifier.desktopArea()
    } else if (window.snap != null) {
        Modifier.desktopArea().snapZone(window.snap)
    } else {
        Modifier
            .offset(x = posX - grip, y = posY - grip)
            .size(windowSize.width + grip * 2, windowSize.height + grip * 2)
    }
    val maximizeToggle by rememberUpdatedState(onMaximizeToggle)

    Box(boxModifier) {
    Card(
        modifier = Modifier
            .fillMaxSize()
            .then(if (floating) Modifier.padding(grip) else Modifier)
            .shadow(if (isFocused) 20.dp else 6.dp, shape = RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            // Mica: the focused window shows the wallpaper through its frame, like Windows 11
            .acrylic(Color(0xD8151B2E).tone, active = isFocused)
            .clickable(interactionSource = null, indication = null) { onFocus() }
            .border(
                width = 1.3.dp,
                color = if (isFocused) Color(0x55FFFFFF) else Color(0x1BFFFFFF),
                shape = RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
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
                            DesktopStyle.mac -> Color(0xFF2A2A2F)
                            else -> Color(0xFF0F1524).tone
                        }
                    )
                    .onGloballyPositioned { titleBarOrigin = it.positionInRoot() }
                    .testTag("title_bar")
                    .then(if (fixed) Modifier else Modifier
                    // Double-click the title bar to maximize or restore, as on Windows
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { maximizeToggle() }) }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { start ->
                                onFocus()
                                onWindowDragStart(titleBarOrigin + start)
                            },
                            onDragEnd = { onWindowDragEnd(true) },
                            onDragCancel = { onWindowDragEnd(false) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = with(density) { dragAmount.x.toDp() }
                                val dy = with(density) { dragAmount.y.toDp() }
                                onWindowDrag(dx, dy, titleBarOrigin + change.position)
                            }
                        )
                    })
                    .padding(start = 10.dp), // caption buttons sit flush with the right edge
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (DesktopStyle.mac) {
                // Mac style: round close / minimize / zoom buttons on the left, the title in the middle
                TrafficLights(
                    focused = isFocused,
                    closeLabel = strings.close,
                    minimizeLabel = strings.minimize,
                    zoomLabel = macStrings().zoom,
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onZoom = if (fixed) null else onMaximizeToggle,
                    modifier = Modifier.padding(start = 3.dp, end = 12.dp)
                )
                if (window.type == WindowType.BROWSER && browserSession != null && !browserSession.appMode) {
                    BrowserTabStrip(browserSession, browserStringsFor(language), Modifier.weight(1f))
                } else {
                    Row(
                        Modifier.weight(1f).padding(end = 60.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WindowTypeIcon(window.type, recycleBinSize == 0, 14.dp)
                        Text(
                            text = if (unsaved) "\u2022 ${windowTitle(window, strings)}" else windowTitle(window, strings),
                            color = if (isFocused) Color.White else Color(0x99FFFFFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                onMoveScreen?.let { move ->
                    Box(
                        Modifier.fillMaxHeight().width(42.dp).clickable(onClick = move).testTag("move_screen"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.DesktopWindows, secondScreenStrings().moveScreen, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
                } else {
                if (window.type == WindowType.BROWSER && browserSession != null && !browserSession.appMode) {
                    // Browser: tabs live in the title bar
                    BrowserTabStrip(browserSession, browserStringsFor(language), Modifier.weight(1f))
                } else {
                // Left Icon + Text
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(16.dp)) {
                        WindowTypeIcon(window.type, recycleBinSize == 0, 16.dp)
                    }
                    Text(
                        // Unsaved changes are marked like Notepad does: "• name"
                        text = if (unsaved) "\u2022 ${windowTitle(window, strings)}" else windowTitle(window, strings),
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
                    onMoveScreen?.let { move ->
                        val label = secondScreenStrings().moveScreen
                        Box(
                            Modifier.fillMaxHeight().width(42.dp).clickable(onClick = move).testTag("move_screen"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.DesktopWindows, label, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                    WindowCaptionButton(
                        kind = CaptionButtonKind.MINIMIZE,
                        contentDescription = strings.minimize,
                        onClick = onMinimize
                    )
                    // Hover or press and hold the maximize button for Snap layouts, as on Windows 11
                    if (!fixed) Box(Modifier.fillMaxHeight()) {
                        WindowCaptionButton(
                            kind = if (window.isMaximized) CaptionButtonKind.RESTORE else CaptionButtonKind.MAXIMIZE,
                            contentDescription = if (window.isMaximized) strings.restore else strings.maximize,
                            onClick = onMaximizeToggle,
                            onHold = { snapFlyoutOpen = true }
                        )
                        if (snapFlyoutOpen) {
                            androidx.compose.ui.window.Popup(
                                alignment = Alignment.TopEnd,
                                offset = with(density) { androidx.compose.ui.unit.IntOffset(0, 40.dp.roundToPx()) },
                                onDismissRequest = { snapFlyoutOpen = false }
                            ) {
                                SnapLayoutsFlyout { layout, zone ->
                                    snapFlyoutOpen = false
                                    onSnap(layout, zone)
                                }
                            }
                        }
                    }
                    WindowCaptionButton(
                        kind = CaptionButtonKind.CLOSE,
                        contentDescription = strings.close,
                        onClick = onClose,
                        roundTopEnd = !window.isMaximized
                    )
                }
                }
            }

            // WINDOW CONTENT CONTAINER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1E263E).tone)
            ) {
                when (window.type) {
                    WindowType.THIS_PC -> FileExplorerTabsWindow(remember(window.id) { ExplorerTabs(folderPath?.let(::File)) })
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
                    WindowType.REMOTE_DESKTOP -> RemoteDesktopContent()
                    WindowType.PHONE_LINK -> PhoneLinkContent()
                    WindowType.TASK_MANAGER -> TaskManagerContent()
                    WindowType.STORE -> StoreWindow(StoreNav.state)
                }
            }
        }
    }
    if (floating) with(WindowResize) { Grips(onStart = onFocus, onResize = onWindowResize) }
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
            Text(label, color = Color(0xFF8FA0B2).tone, fontSize = 11.sp, modifier = Modifier.weight(0.35f))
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
                .background(Color(0xFF131824).tone)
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
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D5A2B).tone, disabledContainerColor = Color(0xFF112317)),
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
                    Text(strings.folderEmpty, color = Color(0xFF8FA0B2).tone, fontSize = 13.sp)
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
                            .background(Color(0xFF151B2E).tone)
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
                .background(Color(0xFF131824).tone)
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
                    .background(Color(0xFF131824).tone)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("notepad_status"),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.lineColumn(line, column), color = Color(0xFFB4BED0).tone, fontSize = 10.sp)
                Text(strings.characters(value.text.length), color = Color(0xFFB4BED0).tone, fontSize = 10.sp)
                Spacer(Modifier.weight(1f))
                if (unsaved) Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFB4BED0).tone))
                Text("$zoom%", color = Color(0xFFB4BED0).tone, fontSize = 10.sp)
                Text("UTF-8", color = Color(0xFFB4BED0).tone, fontSize = 10.sp)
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
            modifier = Modifier.background(Color(0xFF1E263E).tone).widthIn(min = 220.dp)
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
                checked -> Icon(Icons.Outlined.Check, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(16.dp))
                shortcut.isNotEmpty() -> Text(shortcut, color = Color(0xFF8FA0B2).tone, fontSize = 11.sp)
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
                .background(Color(0xFF131824).tone)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                formulaText.ifEmpty { "0" },
                color = Color(0xFF8FA0B2).tone,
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
                            keySym == "=" -> Appearance.accent // signature accent
                            isOp -> Color(0xFF161F32).tone
                            else -> Color(0xFF131824).tone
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
                color = Color(0xFFAEC6E8).tone,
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
    // The Mac style shows the storage itself on the desktop, as a Mac shows its disk
    DesktopFileType.THIS_PC -> if (DesktopStyle.mac) (if (strings === IndonesianStrings) IndonesianMac else EnglishMac).internalStorage else strings.thisPc
    DesktopFileType.RECYCLE_BIN -> strings.recycleBin
    else -> file.name
}

enum class CaptionButtonKind { MINIMIZE, MAXIMIZE, RESTORE, CLOSE }

/**
 * Title bar button drawn with thin vector strokes like Windows 11 (instead of text glyphs such as
 * "—", "❑" and "❐", which render inconsistently between Android fonts). 46x38 dp touch target.
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun WindowCaptionButton(
    kind: CaptionButtonKind,
    contentDescription: String,
    onClick: () -> Unit,
    roundTopEnd: Boolean = false,
    /** Hovering a moment, or a long press, calls this (the maximize button's Snap layouts). */
    onHold: (() -> Unit)? = null
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    if (onHold != null) {
        LaunchedEffect(hovered) {
            if (hovered) {
                delay(450)
                onHold()
            }
        }
    }
    val isClose = kind == CaptionButtonKind.CLOSE
    val background = when {
        isClose && pressed -> Color(0xFFC42B1C) // Windows 11 close red
        pressed -> Color(0x26FFFFFF)
        else -> Color.Transparent
    }
    val iconColor = if (isClose && pressed) Color.White else Color(0xFFE4E7F0).tone
    val shape = if (roundTopEnd) RoundedCornerShape(topEnd = 12.dp) else androidx.compose.ui.graphics.RectangleShape

    Box(
        modifier = Modifier
            .width(46.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(background)
            .hoverable(interaction)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = contentDescription,
                onLongClick = onHold,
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
            .background(if (primary) Appearance.accent else Color(0xFF2D2D2D))
            .border(1.dp, if (primary) Color.Transparent else Color(0x22FFFFFF), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.Black else Color.White, fontSize = 13.sp)
    }
}

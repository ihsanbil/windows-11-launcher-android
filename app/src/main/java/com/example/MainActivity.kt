package com.example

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
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        setContent {
            MyApplicationTheme {
                Windows11SimulatorApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Some OEM skins (e.g. HiOS on Tecno tablets) bring the bars back after dialogs/toasts.
        if (hasFocus) hideSystemBars()
    }

    // Full-screen desktop: the simulated taskbar replaces the system navigation bar.
    // Swiping from the screen edge shows the system bars temporarily.
    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

// Height of the simulated Windows taskbar.
val TaskbarHeight = 48.dp

// Default (non-maximized) window size, scaled to the screen: compact on phones,
// roomy on tablets such as an 11" 2000x1200 panel (~1333x800 dp in landscape).
fun defaultWindowSize(screenWidth: Dp, screenHeight: Dp): DpSize {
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

@OptIn(ExperimentalAnimationApi::class, FlowPreview::class, ExperimentalLayoutApi::class)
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
    var focusedWindowId by remember { mutableStateOf<String?>(null) }

    // Overlay indicators
    var isStartMenuOpen by remember { mutableStateOf(false) }
    var isActionCenterOpen by remember { mutableStateOf(false) }
    var nightLightEnabled by remember { mutableStateOf(saved?.nightLightEnabled ?: false) }
    var isShuttingDown by remember { mutableStateOf(false) }

    // Desktop interaction
    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedIconId by remember { mutableStateOf<String?>(null) }

    // Screen brightness dimension layer alpha
    var screenBrightnessOverlayAlpha by remember { mutableStateOf(0f) }

    // Persist desktop changes (debounced) so files and settings survive closing the app
    LaunchedEffect(store) {
        snapshotFlow {
            DesktopStore.Snapshot(
                desktopFiles = desktopFiles.toList(),
                recycleBinFiles = recycleBinFiles.toList(),
                wallpaperTheme = wallpaperTheme,
                iconSize = iconSize,
                nightLightEnabled = nightLightEnabled,
                language = language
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
                    desktopFiles.toList(), recycleBinFiles.toList(), wallpaperTheme, iconSize, nightLightEnabled, language
                )
            )
        }
    }

    // Real System Tickers: Time and Battery
    var currentSystemTime by remember { mutableStateOf("00:00") }
    var batteryLevel by remember { mutableStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
            currentSystemTime = sdf.format(Date())
            delay(10000) // update every 10s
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
        openWindows.removeAll { it.id == id }
        if (focusedWindowId == id) {
            focusedWindowId = openWindows.lastOrNull()?.id
        }
    }

    val focusWindow: (String) -> Unit = { id ->
        focusedWindowId = id
        val index = openWindows.indexOfFirst { it.id == id }
        if (index != -1 && index != openWindows.size - 1) {
            val win = openWindows.removeAt(index)
            openWindows.add(win)
        }
    }

    // Back button closes active windows or menus
    BackHandler {
        when {
            isStartMenuOpen -> isStartMenuOpen = false
            isActionCenterOpen -> isActionCenterOpen = false
            focusedWindowId != null -> closeWindow(focusedWindowId!!)
            else -> {
                // Exit app warning or shutdown sequence
                isShuttingDown = true
            }
        }
    }

    CompositionLocalProvider(LocalStrings provides strings) {
    // Container filling full screen
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        selectedIconId = null
                        showContextMenu = false
                        isStartMenuOpen = false
                        isActionCenterOpen = false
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp, bottom = 80.dp)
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
                desktopFiles.forEach { file ->
                    val isSelected = selectedIconId == file.id
                    val isRecycleNotEmpty = file.id == "recycle_bin" && recycleBinFiles.isNotEmpty()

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
                            .clickable {
                                val now = System.currentTimeMillis()
                                // Double tap only counts when both taps hit the same icon.
                                if (lastIconClickId == file.id && now - lastIconClickTime < 400) {
                                    // DOUBLE CLICKED!
                                    when (file.type) {
                                        DesktopFileType.THIS_PC -> openWindow(WindowType.THIS_PC, null, strings.thisPc)
                                        DesktopFileType.RECYCLE_BIN -> openWindow(WindowType.RECYCLE_BIN, null, strings.recycleBin)
                                        DesktopFileType.NOTEPAD -> openWindow(WindowType.NOTEPAD, file.id, file.name)
                                        DesktopFileType.FOLDER -> {}
                                    }
                                } else {
                                    // SINGLE CLICKED!
                                    selectedIconId = file.id
                                }
                                lastIconClickTime = now
                                lastIconClickId = file.id
                            }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.size(iconSize.dp)) {
                            when (file.type) {
                                DesktopFileType.THIS_PC -> WinIconThisPC(sizeDp = iconSize.dp)
                                DesktopFileType.RECYCLE_BIN -> WinIconRecycleBin(sizeDp = iconSize.dp, isEmpty = !isRecycleNotEmpty)
                                DesktopFileType.NOTEPAD -> WinIconNotepad(sizeDp = iconSize.dp)
                                DesktopFileType.FOLDER -> WinIconFolder(sizeDp = iconSize.dp)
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
                }
            }
        }

        // 3. Render Windows Overlap on the Desktop Space
        openWindows.forEach { window ->
            if (!window.isMinimized) {
                DesktopWindowLayer(
                    window = window,
                    isFocused = focusedWindowId == window.id,
                    recycleBinSize = recycleBinFiles.size,
                    onFocus = { focusWindow(window.id) },
                    onClose = { closeWindow(window.id) },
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
                                defaultWindowSize(screenWidth, screenHeight), screenWidth, screenHeight
                            )
                            openWindows[index] = win.copy(xDp = nx, yDp = ny)
                        }
                    },
                    onDraftChange = { newDraft ->
                        val index = openWindows.indexOfFirst { it.id == window.id }
                        if (index != -1) {
                            openWindows[index] = openWindows[index].copy(draftContent = newDraft)
                        }
                    },
                    onSaveNotepad = { fileId, contentText ->
                        val index = desktopFiles.indexOfFirst { it.id == fileId }
                        if (index != -1) {
                            desktopFiles[index] = desktopFiles[index].copy(content = contentText)
                            Toast.makeText(context, strings.savedToast(desktopFiles[index].name), Toast.LENGTH_SHORT).show()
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
                    onRestoreRecycleBin = {
                        desktopFiles.addAll(recycleBinFiles)
                        recycleBinFiles.clear()
                        Toast.makeText(context, strings.filesRestoredToast, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // 4. Centered Taskbar (GÖREV ÇUBUĞU - En Altta)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Transparent)
        ) {
            // Taskbar body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(TaskbarHeight)
                    .background(Color(0x991C1C28))
                    .border(width = 0.5.dp, color = Color(0x22FFFFFF))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left spacing or extra layout spacer to keep start centered or empty
                Spacer(modifier = Modifier.width(50.dp))

                // Centered Windows and Pinned shortcuts
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Windows Start Logo Trigger
                    IconButton(
                        onClick = {
                            isStartMenuOpen = !isStartMenuOpen
                            isActionCenterOpen = false
                        },
                        modifier = Modifier
                            .testTag("taskbar_start_button")
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isStartMenuOpen) Color(0x22FFFFFF) else Color.Transparent)
                    ) {
                        WinIconWindows(sizeDp = 22.dp)
                    }

                    // Arama Simgesi (Search Box Trigger)
                    IconButton(
                        onClick = {
                            isStartMenuOpen = true
                            isActionCenterOpen = false
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = strings.search,
                            tint = Color(0xFFDCDCE6),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Dosyalar Simgesi (File Explorer Trigger - Launch This PC)
                    IconButton(
                        onClick = {
                            openWindow(WindowType.THIS_PC, null, strings.thisPc)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        WinIconFolder(sizeDp = 22.dp)
                    }

                    // Calculator Pinned Icon
                    IconButton(
                        onClick = {
                            openWindow(WindowType.CALCULATOR, null, strings.calculator)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        WinIconCalculator(sizeDp = 22.dp)
                    }

                    // Custom text active dots under open apps
                    // (Matches Windows 11 taskbar showing small active line indicator)
                    Spacer(modifier = Modifier.width(2.dp))
                }

                // System Tray indicators (Battery & Clock - Bottom Right)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            isActionCenterOpen = !isActionCenterOpen
                            isStartMenuOpen = false
                        }
                        .background(if (isActionCenterOpen) Color(0x33FFFFFF) else Color.Transparent)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isCharging) "🔌" else "🔋",
                        fontSize = 13.sp
                    )
                    Text(
                        text = "$batteryLevel%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = currentSystemTime,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 5. Beautiful Windows 11 Start Menu Bottom Sheet Popup (Ortalanmış Başlat Menüsü)
        AnimatedVisibility(
            visible = isStartMenuOpen,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            ) { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp)
        ) {
            StartMenuPopup(
                onClose = { isStartMenuOpen = false },
                onLaunchApp = { appType ->
                    launchNativeSystemApp(context, appType, strings) { error ->
                        Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                    }
                    isStartMenuOpen = false
                },
                onOpenCalculator = {
                    openWindow(WindowType.CALCULATOR, null, strings.calculator)
                    isStartMenuOpen = false
                },
                onOpenSettings = {
                    openWindow(WindowType.SETTINGS, null, strings.settings)
                    isStartMenuOpen = false
                },
                onTriggerShutdown = {
                    isStartMenuOpen = false
                    isShuttingDown = true
                }
            )
        }

        // 6. Action Center System Panel Overlay (Bottom-Right Action Tray)
        AnimatedVisibility(
            visible = isActionCenterOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 60.dp, end = 12.dp)
        ) {
            ActionCenterTray(
                nightLightEnabled = nightLightEnabled,
                onNightLightToggle = { nightLightEnabled = it },
                screenBrightness = screenBrightnessOverlayAlpha,
                onBrightnessChange = { screenBrightnessOverlayAlpha = it },
                wallpaperTheme = wallpaperTheme,
                onWallpaperChange = { wallpaperTheme = it },
                iconSize = iconSize,
                onIconSizeChange = { iconSize = it },
                batteryPercent = batteryLevel,
                isCharging = isCharging,
                onClose = { isActionCenterOpen = false }
            )
        }

        // 7. Desktop Context Menu Popup (Masaüstü Sağ tık/Basılı Tutma)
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

        // 8. Custom Virtual Night Light Filter Hue (Göz Koruyucu Turuncu Maske)
        if (nightLightEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x35E0A124)) // translucent amber filter (purely visual, touches pass through)
            )
        }

        // 9. Virtual Screen Brightness Dim Overlay
        if (screenBrightnessOverlayAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = screenBrightnessOverlayAlpha * 0.75f)) // visual only
            )
        }

        // 10. Win11 Shut Down Screen Sequence (Bilgisayar Kapatılıyor)
        if (isShuttingDown) {
            WindowsShutdownScreen(
                onShutdownFinish = {
                    isShuttingDown = false
                    // Real exit trigger
                    (context as? Activity)?.finish()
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
    isFocused: Boolean,
    recycleBinSize: Int,
    onFocus: () -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximizeToggle: () -> Unit,
    onWindowDrag: (Dp, Dp) -> Unit,
    onDraftChange: (String) -> Unit,
    onSaveNotepad: (String, String) -> Unit,
    onDeleteNotepad: (String) -> Unit,
    recycleBinFiles: List<DesktopFile>,
    onEmptyRecycleBin: () -> Unit,
    onRestoreRecycleBin: () -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val windowSize = defaultWindowSize(screenWidth, screenHeight)
    // Re-clamp on every layout so windows stay reachable after rotation / split-screen resize.
    val (posX, posY) = clampWindowPosition(window.xDp, window.yDp, windowSize, screenWidth, screenHeight)

    // Position setup adjusting dynamically for maximize mode
    val boxModifier = if (window.isMaximized) {
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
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
                    .background(Color(0xFF0F1524))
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
                        }
                    }
                    Text(
                        // System windows follow the current language; Notepad shows the file name.
                        text = when (window.type) {
                            WindowType.THIS_PC -> strings.thisPc
                            WindowType.RECYCLE_BIN -> strings.recycleBin
                            WindowType.CALCULATOR -> strings.calculator
                            WindowType.SETTINGS -> strings.settings
                            WindowType.NOTEPAD -> window.title
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                        onDraftTextChange = onDraftChange,
                        onSave = onSaveNotepad,
                        onDelete = onDeleteNotepad
                    )
                    WindowType.CALCULATOR -> CalculationWindowContent()
                    WindowType.SETTINGS -> SettingsWindowContent(language, onLanguageChange)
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
                    Divider(color = Color(0x228FA0B2))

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
                    Divider(color = Color(0x228FA0B2))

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
                            Text("💾", fontSize = 24.sp)
                            Column {
                                Text(strings.localDisk, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                // Styled storage progress indicator
                                LinearProgressIndicator(
                                    progress = storage.usedFraction,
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
                    Divider(color = Color(0x228FA0B2))

                    val folders = listOf(strings.folderDocuments to "📁", strings.folderDownloads to "📥", strings.folderPictures to "🖼️", strings.folderSystem to "🗄️")
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(200.dp)
                    ) {
                        items(folders) { (name, iconSymbol) ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF131824))
                                    .clickable { }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(iconSymbol, fontSize = 20.sp)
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
                    Text("🗑️", fontSize = 52.sp)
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
    onDraftTextChange: (String) -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalStrings.current
    var showNotepadMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Notepad Menu Row (Dosya / Düzen / Görünüm)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131824))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Text(
                    text = strings.menuFile,
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { showNotepadMenu = !showNotepadMenu }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )

                DropdownMenu(
                    expanded = showNotepadMenu,
                    onDismissRequest = { showNotepadMenu = false },
                    modifier = Modifier.background(Color(0xFF1E263E))
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.save, color = Color.White, fontSize = 12.sp) },
                        onClick = {
                            showNotepadMenu = false
                            if (window.associatedFileId != null) {
                                onSave(window.associatedFileId, window.draftContent)
                            }
                        },
                        leadingIcon = { Text("💾", fontSize = 14.sp) }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.deleteFromDesktop, color = Color(0xFFEF5350), fontSize = 12.sp) },
                        onClick = {
                            showNotepadMenu = false
                            if (window.associatedFileId != null) {
                                onDelete(window.associatedFileId)
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF5350), modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            Text(strings.menuEdit, color = Color(0xFF8FA0B2), fontSize = 12.sp)
            Text(strings.menuView, color = Color(0xFF8FA0B2), fontSize = 12.sp)
        }

        // Multi Line Input Pad
        BasicTextField(
            value = window.draftContent,
            onValueChange = onDraftTextChange,
            textStyle = TextStyle(
                color = Color.Black,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            ),
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF9F9FA))
                .padding(12.dp),
            decorationBox = { innerTextField ->
                if (window.draftContent.isEmpty()) {
                    Text(strings.startTyping, color = Color.LightGray, fontSize = 13.sp)
                }
                innerTextField()
            }
        )
    }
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
fun SettingsWindowContent(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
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

        Divider(color = Color(0x1AFFFFFF))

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

        // Personalization info
        Text(strings.personalization, color = Color(0xFF00ADEF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(strings.personalizationHint, color = Color(0xFF8FA0B2), fontSize = 11.sp)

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
            SettingsInfoRow(strings.productVersion, "Windows 11 Simulator v2.5")
            SettingsInfoRow(strings.originalDesign, "Mustafa")
            SettingsInfoRow(strings.framework, "Jetpack Compose")
        }
    }
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFF8FA0B2), fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// --- Windows 11 Start Menu Bottom Popup Drawer ---
@Composable
fun StartMenuPopup(
    onClose: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenSettings: () -> Unit,
    onTriggerShutdown: () -> Unit
) {
    val strings = LocalStrings.current
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val context = LocalContext.current
    val deviceName = remember { deviceDisplayName(context) }
    Card(
        modifier = Modifier
            .width(360.dp)
            .height(480.dp.coerceAtMost(screenHeight - TaskbarHeight - 24.dp))
            .padding(horizontal = 8.dp)
            .border(width = 1.dp, color = Color(0x33FFFFFF), shape = RoundedCornerShape(16.dp))
            .shadow(24.dp, shape = RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFA151B2E)) // Fluent Acrylic
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Upper Search Bar (Non functional search look for authenticity)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(Color(0xFF0F1524))
                    .border(width = 0.5.dp, color = Color(0x22FFFFFF), shape = RoundedCornerShape(19.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF8FA0B2), modifier = Modifier.size(16.dp))
                Text(strings.searchPlaceholder, color = Color(0xFF8FA0B2), fontSize = 11.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sabitlenenler (Pinned Apps Section Header)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.pinned, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    strings.allApps,
                    color = Color(0xFF00ADEF),
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { }
                )
            }

            // Pinned applications grid
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).padding(top = 12.dp)
            ) {
                // Row 1 - Native Shortcuts (Basıldığında gerçek telefondaki sistem uygulamasını açar!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    // Kamera Kısayolu
                    StartMenuItem(
                        symbolSymbol = "📷",
                        title = strings.camera,
                        onTap = { onLaunchApp("camera") }
                    )
                    // Galeri Kısayolu
                    StartMenuItem(
                        symbolSymbol = "🖼️",
                        title = strings.gallery,
                        onTap = { onLaunchApp("gallery") }
                    )
                    // Gerçek Cihaz Ayarları
                    StartMenuItem(
                        symbolSymbol = "⚙️",
                        title = strings.settings,
                        onTap = { onLaunchApp("settings") }
                    )
                }

                // Row 2 - Web Sim shortcuts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    // Calculator Simulation shortcut
                    Column(
                        modifier = Modifier
                            .width(75.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenCalculator() }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WinIconCalculator(sizeDp = 28.dp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(strings.calculatorShort, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center)
                    }

                    // settings trigger shortcut
                    Column(
                        modifier = Modifier
                            .width(75.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenSettings() }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WinIconSettings(sizeDp = 28.dp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(strings.personalize, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center)
                    }

                    // Simulated Web browser
                    StartMenuItem(
                        symbolSymbol = "🌐",
                        title = strings.browser,
                        onTap = { onLaunchApp("browser") }
                    )
                }
            }

            // Footer profile and shut down
            Divider(color = Color(0x1BFFFFFF))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // User Profile info
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00ADEF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            strings.user.first().uppercase(),
                            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(strings.user, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(deviceName, color = Color(0xFF8FA0B2), fontSize = 8.sp)
                    }
                }

                // Shut down system icon (Triggers Shutting down animation)
                IconButton(
                    onClick = onTriggerShutdown,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF))
                ) {
                    // Drawn instead of the "⏻" glyph, which most Android fonts lack (renders as a box).
                    PowerGlyph(color = Color(0xFFEF5350), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun StartMenuItem(symbolSymbol: String, title: String, onTap: () -> Unit) {
    Column(
        modifier = Modifier
            .width(75.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onTap() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbolSymbol, fontSize = 28.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(title, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

// --- Action Center Quick Settings Tray (Bottom Right Click) ---
@Composable
fun ActionCenterTray(
    nightLightEnabled: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    screenBrightness: Float,
    onBrightnessChange: (Float) -> Unit,
    wallpaperTheme: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
    batteryPercent: Int,
    isCharging: Boolean,
    onClose: () -> Unit
) {
    val strings = LocalStrings.current
    Card(
        modifier = Modifier
            .width(300.dp)
            .wrapContentHeight()
            .border(width = 1.dp, color = Color(0x22FFFFFF), shape = RoundedCornerShape(12.dp))
            .shadow(16.dp, shape = RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFA151B2E))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Action Panel Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.quickSettings, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClose, modifier = Modifier.size(20.dp)) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(12.dp))
                }
            }

            // Quick Toggle Grid (Wi-Fi, Bluetooth, Nightlight, Personalize)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Toggle 1: Gece Işığı (Night light)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (nightLightEnabled) Color(0xFF00ADEF) else Color(0xFF1E263E))
                        .clickable { onNightLightToggle(!nightLightEnabled) }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (nightLightEnabled) "☀️" else "🌙", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(strings.nightLight, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                // Toggle 2: Wallpaper theme cycle switcher
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E263E))
                        .clickable {
                            val nextTheme = when (wallpaperTheme) {
                                WallpaperTheme.BLOOM_DARK -> WallpaperTheme.BLOOM_LIGHT
                                WallpaperTheme.BLOOM_LIGHT -> WallpaperTheme.GLOW_PURPLE
                                WallpaperTheme.GLOW_PURPLE -> WallpaperTheme.WAVES_EMERALD
                                WallpaperTheme.WAVES_EMERALD -> WallpaperTheme.BLOOM_DARK
                            }
                            onWallpaperChange(nextTheme)
                        }
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎨", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(strings.wallpaper, color = Color.White, fontSize = 10.sp)
                }
            }

            // Sliders for Brightness (Injected overlay controller)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(strings.dimScreen, color = Color(0xFF8FA0B2), fontSize = 11.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🌘", fontSize = 14.sp)
                    Slider(
                        value = screenBrightness,
                        onValueChange = onBrightnessChange,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF00ADEF),
                            activeTrackColor = Color(0xFF00ADEF)
                        )
                    )
                    Text("🌒", fontSize = 14.sp)
                }
            }

            // Desktop Icon sizes selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(strings.iconSizeTitle, color = Color(0xFF8FA0B2), fontSize = 11.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconSize.values().forEach { sizeVal ->
                        val isSel = iconSize == sizeVal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSel) Color(0xFF00ADEF) else Color(0xFF1E263E))
                                .clickable { onIconSizeChange(sizeVal) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when(sizeVal) {
                                    IconSize.SMALL -> strings.small
                                    IconSize.MEDIUM -> strings.medium
                                    IconSize.LARGE -> strings.large
                                },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Divider(color = Color(0x1BFFFFFF))

            // Footer - Real Battery Info Diagnostic
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isCharging) strings.charging else strings.onBattery,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$batteryPercent%",
                    color = Color(0xFF8FA0B2),
                    fontSize = 11.sp
                )
            }
        }
    }
}

// --- Desktop Long Press Context Menu ---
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
                // Item 1: Yenile (Refresh)
                ContextMenuItem(strings.refresh, onClick = onRefreshDesktop)

                Divider(color = Color(0x1AFFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                // Item 2: Yeni Not Defteri
                ContextMenuItem(strings.newTextDocument, onClick = onNewNotepadFile)

                Divider(color = Color(0x1AFFFFFF), modifier = Modifier.padding(vertical = 4.dp))

                // Item 3: Duvar Kağıdı Değiştir
                ContextMenuItem(strings.chooseWallpaper, onClick = { showWallpaperSubMenu = !showWallpaperSubMenu })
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

                // Item 4: Simge boyutu değiştir
                ContextMenuItem(strings.iconSizeMenu, onClick = { showSizesSubMenu = !showSizesSubMenu })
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
fun ContextMenuItem(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 11.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 10.dp)
    )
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

// --- Native Intent Launcher Helper with Safe Exception Catching ---
// Uses generic category/action intents instead of hard-coded package names: since Android 11,
// package lookups return null without <queries>, and OEM skins (e.g. Tecno HiOS) ship their own
// camera/gallery apps with different package names. Each type has fallbacks tried in order.
fun launchNativeSystemApp(context: Context, type: String, strings: Strings, onError: (String) -> Unit) {
    val candidates: List<Intent> = when (type) {
        "camera" -> listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, "android.intent.category.APP_CAMERA")
        )
        "gallery" -> listOf(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
            Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        )
        "settings" -> listOf(Intent(android.provider.Settings.ACTION_SETTINGS))
        "browser" -> listOf(
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))
                .addCategory(Intent.CATEGORY_BROWSABLE),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
        )
        else -> emptyList()
    }

    if (candidates.isEmpty()) {
        onError(strings.appUnsupported)
        return
    }

    var lastError: Exception? = null
    for (intent in candidates) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (e: Exception) {
            lastError = e
        }
    }
    onError(strings.appNotFound(lastError?.localizedMessage.orEmpty()))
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

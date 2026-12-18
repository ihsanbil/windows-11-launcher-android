package com.bilhaqtech.win11launcher

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Desktop File / Shortcut representation
data class DesktopFile(
    val id: String,
    val name: String,
    val content: String,
    val isSystem: Boolean = false,
    val type: DesktopFileType,
    /** When it was made or last saved (ms); "Sort by > Date modified" uses it. */
    val modified: Long = 0L
)

enum class DesktopFileType {
    THIS_PC, RECYCLE_BIN, NOTEPAD,
    /** A real folder in storage; `content` holds its absolute path. */
    FOLDER,
    /** Shortcut to an installed Android app; `content` holds the app key ("package/activity"). */
    APP_SHORTCUT,
    /** A site installed from Portal as an app; `content` holds its address. */
    WEB_APP
}

// Window state
/** Id of the desktop that always exists at start. */
const val FIRST_DESKTOP = "d1"

data class OpenWindow(
    val id: String,
    val title: String,
    val type: WindowType,
    val isMaximized: Boolean = false,
    val isMinimized: Boolean = false,
    /** Snapped to part of the desktop (Snap layouts); null when floating or maximized. */
    val snap: SnapRect? = null,
    /** Size the user gave it by dragging an edge; null keeps the default for its type. */
    val widthDp: Dp? = null,
    val heightDp: Dp? = null,
    /** The virtual desktop the window is on. */
    val desktopId: String = FIRST_DESKTOP,
    val xDp: Dp = 40.dp,
    val yDp: Dp = 100.dp,
    val associatedFileId: String? = null,
    val draftContent: String = ""
)

enum class WindowType {
    THIS_PC, RECYCLE_BIN, NOTEPAD, CALCULATOR, SETTINGS, BROWSER, TERMINAL, REMOTE_DESKTOP, PHONE_LINK, TASK_MANAGER, STORE
}

enum class WallpaperTheme {
    BLOOM_LIGHT, BLOOM_DARK, GLOW_PURPLE, WAVES_EMERALD,
    /** Layered dunes at dusk, the default of the Mac style. */
    DUNE,
    /** A new photo every day (Windows Spotlight). */
    SPOTLIGHT
}

enum class IconSize(val dp: Dp, val fontSize: Float) {
    SMALL(48.dp, 11f),
    MEDIUM(64.dp, 12f),
    LARGE(80.dp, 14f)
}

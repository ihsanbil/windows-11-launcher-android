package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Which desktop BDeck draws: the Windows-style one (taskbar, Start) or the Mac-style one (menu bar,
 * Dock, Launchpad). Only the shell changes; every app, setting and service stays the same.
 */
object DesktopStyle {
    private const val PREFS = "desktop_style"
    private const val KEY = "mac"

    var mac by mutableStateOf(false)
        private set

    fun load(context: Context) {
        mac = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    }

    fun set(context: Context, mac: Boolean) {
        this.mac = mac
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, mac).apply()
    }
}

/** Height of the Mac-style menu bar at the top of the screen. */
val MenuBarHeight = 28.dp

/** Space kept free at the bottom for the Mac-style Dock (the Dock and its margin). */
val DockReserve = 74.dp

/** Space the shell keeps free at the top of the desktop: the menu bar in the Mac style, nothing in the Windows style. */
val TopBarHeight: Dp get() = if (DesktopStyle.mac) MenuBarHeight else 0.dp

internal val MacClose = Color(0xFFFF5F57)
internal val MacMinimize = Color(0xFFFEBC2E)
internal val MacZoom = Color(0xFF28C840)
internal val MacInactiveLight = Color(0xFF4D4D52)

/**
 * The three round window buttons at the top left: close, minimize and zoom. Their glyphs show
 * while the pointer is over the group (or while pressed), as on a Mac.
 */
@Composable
fun TrafficLights(
    focused: Boolean,
    closeLabel: String,
    minimizeLabel: String,
    zoomLabel: String,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onZoom: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier.hoverable(interaction).testTag("traffic_lights"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrafficLight(if (focused || hovered) MacClose else MacInactiveLight, hovered, 0, closeLabel, "mac_close", onClose)
        TrafficLight(if (focused || hovered) MacMinimize else MacInactiveLight, hovered, 1, minimizeLabel, "mac_minimize", onMinimize)
        TrafficLight(
            if (onZoom == null) MacInactiveLight else if (focused || hovered) MacZoom else MacInactiveLight,
            hovered && onZoom != null, 2, zoomLabel, "mac_zoom", onZoom ?: {}
        )
    }
}

@Composable
private fun TrafficLight(color: Color, showGlyph: Boolean, kind: Int, label: String, tag: String, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(13.dp)
            .clip(CircleShape)
            .background(color)
            .border(0.5.dp, Color(0x33000000), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        if (showGlyph || pressed) Canvas(Modifier.size(7.dp)) {
            val ink = Color(0x99000000)
            val w = size.width
            val stroke = 1.3.dp.toPx()
            when (kind) {
                0 -> {
                    drawLine(ink, Offset(0f, 0f), Offset(w, w), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(0f, w), Offset(w, 0f), stroke, StrokeCap.Round)
                }
                1 -> drawLine(ink, Offset(0f, w / 2), Offset(w, w / 2), stroke, StrokeCap.Round)
                else -> {
                    // Two small triangles pointing apart: the zoom glyph
                    val p1 = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(w * 0.62f, 0f); lineTo(0f, w * 0.62f); close() }
                    val p2 = androidx.compose.ui.graphics.Path().apply { moveTo(w, w); lineTo(w * 0.38f, w); lineTo(w, w * 0.38f); close() }
                    drawPath(p1, ink)
                    drawPath(p2, ink)
                }
            }
        }
    }
}

/** BDeck's own mark for the left of the menu bar: two offset cards, outlined. Not anyone else's logo. */
@Composable
fun BDeckMark(size: Dp = 15.dp, color: Color = Color.White) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.11f)
        val card = androidx.compose.ui.geometry.Size(w * 0.62f, w * 0.62f)
        val r = androidx.compose.ui.geometry.CornerRadius(w * 0.14f)
        drawRoundRect(color.copy(alpha = 0.55f), Offset(w * 0.06f, w * 0.06f), card, r, style = stroke)
        drawRoundRect(color, Offset(w * 0.32f, w * 0.32f), card, r)
    }
}

internal data class MacStrings(
    val desktop: String,
    val about: String,
    val systemSettings: String,
    val appStore: String,
    val forceQuit: String,
    val sleep: String,
    val restart: String,
    val shutDown: String,
    val lockScreen: String,
    val logOut: String,
    val window: String,
    val view: String,
    val minimize: String,
    val zoom: String,
    val close: String,
    val quit: String,
    val hide: String,
    val bringAllToFront: String,
    val noWindows: String,
    val launchpad: String,
    val missionControl: String,
    val showDesktop: String,
    val spotlight: String,
    val spotlightHint: String,
    val searchWeb: (String) -> String,
    val applications: String,
    val calculator: String,
    val noResults: String,
    val search: String,
    val keepInDock: String,
    val removeFromDock: String,
    val appInfo: String,
    val trash: String,
    val controlCenter: String,
    val wifi: String,
    val bluetooth: String,
    val airplane: String,
    val focus: String,
    val nightShift: String,
    val rotationLock: String,
    val flashlight: String,
    val clipboard: String,
    val display: String,
    val sound: String,
    val on: String,
    val off: String,
    val connected: String,
    val notConnected: String,
    val allowBrightness: String,
    val battery: String,
    val charging: String,
    val tapToUnlock: String,
    val style: String,
    val styleHint: String,
    val windows: String,
    val mac: String,
    val files: String,
    val internalStorage: String,
    val settingsTitle: String,
)

internal val EnglishMac = MacStrings(
    desktop = "Desktop", about = "About BDeck", systemSettings = "System Settings…", appStore = "BDeck Store…",
    forceQuit = "Force Quit…", sleep = "Sleep", restart = "Restart…", shutDown = "Shut Down…",
    lockScreen = "Lock Screen", logOut = "Log Out", window = "Window", view = "View", minimize = "Minimize",
    zoom = "Zoom", close = "Close", quit = "Quit", hide = "Hide", bringAllToFront = "Bring All to Front",
    noWindows = "No open windows", launchpad = "Launchpad", missionControl = "Mission Control",
    showDesktop = "Show Desktop", spotlight = "Search", spotlightHint = "Search apps, sums and the web",
    searchWeb = { "Search the web for \"$it\"" }, applications = "Applications", calculator = "Calculator",
    noResults = "No results", search = "Search", keepInDock = "Keep in Dock", removeFromDock = "Remove from Dock",
    appInfo = "App info", trash = "Trash", controlCenter = "Control Center", wifi = "Wi-Fi", bluetooth = "Bluetooth",
    airplane = "Airplane mode", focus = "Do Not Disturb", nightShift = "Night light", rotationLock = "Rotation lock",
    flashlight = "Flashlight", clipboard = "Clipboard", display = "Display", sound = "Sound", on = "On", off = "Off",
    connected = "Connected", notConnected = "Not connected", allowBrightness = "Allow BDeck to change brightness",
    battery = "Battery", charging = "Charging", tapToUnlock = "Tap to unlock", style = "Desktop style",
    styleHint = "Choose how BDeck looks. Your apps, files and settings stay the same.",
    windows = "Windows", mac = "Mac", files = "Files", internalStorage = "Internal storage", settingsTitle = "System Settings",
)

internal val IndonesianMac = MacStrings(
    desktop = "Desktop", about = "Tentang BDeck", systemSettings = "Pengaturan Sistem…", appStore = "BDeck Store…",
    forceQuit = "Paksa Keluar…", sleep = "Tidurkan", restart = "Mulai Ulang…", shutDown = "Matikan…",
    lockScreen = "Kunci Layar", logOut = "Keluar Akun", window = "Jendela", view = "Tampilan", minimize = "Kecilkan",
    zoom = "Perbesar", close = "Tutup", quit = "Keluar", hide = "Sembunyikan", bringAllToFront = "Tampilkan Semua",
    noWindows = "Tidak ada jendela terbuka", launchpad = "Launchpad", missionControl = "Mission Control",
    showDesktop = "Tampilkan Desktop", spotlight = "Cari", spotlightHint = "Cari aplikasi, hitungan dan web",
    searchWeb = { "Cari \"$it\" di web" }, applications = "Aplikasi", calculator = "Kalkulator",
    noResults = "Tidak ada hasil", search = "Cari", keepInDock = "Simpan di Dock", removeFromDock = "Hapus dari Dock",
    appInfo = "Info aplikasi", trash = "Sampah", controlCenter = "Pusat Kontrol", wifi = "Wi-Fi", bluetooth = "Bluetooth",
    airplane = "Mode pesawat", focus = "Jangan Ganggu", nightShift = "Cahaya malam", rotationLock = "Kunci rotasi",
    flashlight = "Senter", clipboard = "Papan klip", display = "Layar", sound = "Suara", on = "Aktif", off = "Mati",
    connected = "Tersambung", notConnected = "Tidak tersambung", allowBrightness = "Izinkan BDeck mengubah kecerahan",
    battery = "Baterai", charging = "Mengisi daya", tapToUnlock = "Ketuk untuk membuka", style = "Gaya desktop",
    styleHint = "Pilih tampilan BDeck. Aplikasi, file dan pengaturan Anda tetap sama.",
    windows = "Windows", mac = "Mac", files = "File", internalStorage = "Penyimpanan internal", settingsTitle = "Pengaturan Sistem",
)

/** The Mac-style words for BDeck's own apps, or null where the Windows name stays. */
internal fun macName(type: WindowType, strings: Strings): String? {
    if (!DesktopStyle.mac) return null
    val m = if (strings === IndonesianStrings) IndonesianMac else EnglishMac
    return when (type) {
        WindowType.THIS_PC -> m.files
        WindowType.RECYCLE_BIN -> m.trash
        WindowType.SETTINGS -> m.settingsTitle
        else -> null
    }
}

@Composable
internal fun macStrings(): MacStrings = if (LocalStrings.current === IndonesianStrings) IndonesianMac else EnglishMac

/**
 * Settings > Personalization: Windows or Mac style, each shown as a small picture of its desktop.
 * Swipe or tap to choose; the wallpaper follows the style unless the person picked their own.
 */
@Composable
fun DesktopStylePicker(wallpaper: WallpaperTheme, onWallpaperChange: (WallpaperTheme) -> Unit) {
    val m = macStrings()
    val context = androidx.compose.ui.platform.LocalContext.current
    val choose: (Boolean) -> Unit = { mac ->
        if (mac != DesktopStyle.mac) {
            DesktopStyle.set(context, mac)
            if (mac && wallpaper in listOf(WallpaperTheme.BLOOM_DARK, WallpaperTheme.BLOOM_LIGHT)) onWallpaperChange(WallpaperTheme.DUNE)
            if (!mac && wallpaper == WallpaperTheme.DUNE) onWallpaperChange(WallpaperTheme.BLOOM_DARK)
        }
    }
    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(bottom = 14.dp)) {
        androidx.compose.material3.Text(m.style, color = Color.White, fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        androidx.compose.material3.Text(m.styleHint, color = Color(0xFF9AA8C0), fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp))
        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.size(10.dp))
        Row(
            Modifier.pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                    if (total < -60f) choose(true) else if (total > 60f) choose(false)
                }) { _, dx -> total += dx }
            },
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StyleCard(false, m.windows, !DesktopStyle.mac, wallpaper) { choose(false) }
            StyleCard(true, m.mac, DesktopStyle.mac, wallpaper) { choose(true) }
        }
    }
}

@Composable
private fun StyleCard(mac: Boolean, label: String, selected: Boolean, wallpaper: WallpaperTheme, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    androidx.compose.foundation.layout.Column(
        Modifier.clip(shape).clickable(onClick = onClick).testTag(if (mac) "style_mac" else "style_windows").padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            Modifier.size(width = 168.dp, height = 104.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .border(2.dp, if (selected) Appearance.accent else Color(0x33FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
        ) {
            val w = size.width
            val h = size.height
            val paper = if (mac && wallpaper in listOf(WallpaperTheme.BLOOM_DARK, WallpaperTheme.BLOOM_LIGHT)) WallpaperTheme.DUNE
                else if (!mac && wallpaper == WallpaperTheme.DUNE) WallpaperTheme.BLOOM_DARK else wallpaper
            drawWallpaper(paper, w, h)
            val window = androidx.compose.ui.geometry.Size(w * 0.5f, h * 0.42f)
            val topLeft = Offset(w * 0.22f, h * 0.2f)
            drawRoundRect(Color(0xE6202024), topLeft, window, androidx.compose.ui.geometry.CornerRadius(5f))
            if (mac) {
                drawRect(Color(0x99151518), size = androidx.compose.ui.geometry.Size(w, h * 0.07f))
                listOf(MacClose, MacMinimize, MacZoom).forEachIndexed { i, c ->
                    drawCircle(c, radius = h * 0.018f, center = Offset(topLeft.x + h * 0.04f + i * h * 0.05f, topLeft.y + h * 0.04f))
                }
                val dockW = w * 0.5f
                drawRoundRect(Color(0x99303036), Offset((w - dockW) / 2, h * 0.82f), androidx.compose.ui.geometry.Size(dockW, h * 0.13f), androidx.compose.ui.geometry.CornerRadius(h * 0.04f))
                for (i in 0 until 6) drawRoundRect(
                    listOf(Color(0xFF4DB8FF), Color(0xFF5CD68A), Color(0xFFFFB84D), Color(0xFFFF6B6B), Color(0xFFC77DFF), Color(0xFF9AA0A6))[i],
                    Offset((w - dockW) / 2 + dockW * 0.07f + i * dockW * 0.145f, h * 0.84f),
                    androidx.compose.ui.geometry.Size(h * 0.09f, h * 0.09f), androidx.compose.ui.geometry.CornerRadius(h * 0.02f)
                )
            } else {
                drawRect(Color(0xE6151B2E), Offset(0f, h * 0.88f), androidx.compose.ui.geometry.Size(w, h * 0.12f))
                for (i in 0 until 5) drawRoundRect(
                    if (i == 0) Color(0xFF4CC2FF) else Color(0x99FFFFFF),
                    Offset(w * 0.36f + i * w * 0.06f, h * 0.905f),
                    androidx.compose.ui.geometry.Size(h * 0.07f, h * 0.07f), androidx.compose.ui.geometry.CornerRadius(h * 0.012f)
                )
                listOf(0, 1, 2).forEach { i ->
                    drawLine(Color.White, Offset(topLeft.x + window.width - h * (0.04f + i * 0.06f), topLeft.y + h * 0.04f),
                        Offset(topLeft.x + window.width - h * (0.07f + i * 0.06f), topLeft.y + h * 0.04f), 1.5f)
                }
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
        androidx.compose.material3.Text(label, color = if (selected) Color.White else Color(0xFFB8C2D6), fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
    }
}

/**
 * BDeck's dark surfaces and grey text have a blue cast in the Windows style. In the Mac style the
 * same colours turn neutral grey of the same lightness, as Mac's dark mode is.
 */
val Color.tone: Color get() = if (DesktopStyle.mac) neutralTone(this) else this

internal fun neutralTone(c: Color): Color {
    val y = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue).coerceIn(0f, 1f)
    return Color(y, y, y, c.alpha)
}

package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** The Settings app's categories, in the order Windows 11 lists them. */
internal enum class SettingsCategory(val tag: String, val icon: ImageVector, val tint: Color) {
    SYSTEM("system", Icons.Outlined.Computer, Color(0xFF4CC2FF)),
    DEVICES("devices", Icons.Outlined.Bluetooth, Color(0xFF4C9AFF)),
    NETWORK("network", Icons.Outlined.Wifi, Color(0xFF60CDFF)),
    PERSONALIZATION("personalization", Icons.Outlined.Brush, Color(0xFFFFA25F)),
    APPS("apps", Icons.Outlined.Apps, Color(0xFFB4A0FF).tone),
    ACCOUNTS("accounts", Icons.Outlined.AccountCircle, Color(0xFF6CCB5F)),
    TIME_LANGUAGE("time_language", Icons.Outlined.Language, Color(0xFF4CC2FF)),
    ACCESSIBILITY("accessibility", Icons.Outlined.Accessibility, Color(0xFF7FB3FF)),
    PRIVACY("privacy", Icons.Outlined.Shield, Color(0xFF9AA8B8).tone),
}

/** Pages one level down, opened from a row in their category (System > About). */
internal enum class SettingsSub(val category: SettingsCategory) {
    DISPLAY(SettingsCategory.SYSTEM),
    STORAGE(SettingsCategory.SYSTEM),
    MULTITASKING(SettingsCategory.SYSTEM),
    ABOUT(SettingsCategory.SYSTEM),
    SHIZUKU(SettingsCategory.SYSTEM),
    SOUND(SettingsCategory.SYSTEM),
    FOCUS(SettingsCategory.SYSTEM),
    POWER(SettingsCategory.SYSTEM),
    NOTIFICATIONS(SettingsCategory.SYSTEM),
    COLORS(SettingsCategory.PERSONALIZATION),
    LOCK_SCREEN(SettingsCategory.PERSONALIZATION),
    INSTALLED_APPS(SettingsCategory.APPS),
    AUTOMATION(SettingsCategory.APPS),
    STARTUP(SettingsCategory.APPS),
    COMPANIONS(SettingsCategory.APPS),
    STORE(SettingsCategory.APPS),
    WIFI(SettingsCategory.NETWORK),
    BLUETOOTH(SettingsCategory.DEVICES),
}

/** The colour of the page being shown: icon tiles and the glow behind the page take it. */
internal val LocalSettingsTint = staticCompositionLocalOf { Color(0xFF4CC2FF) }

/** One searchable setting: where "Find a setting" takes the user. */
internal data class SettingsEntry(val title: String, val category: SettingsCategory, val sub: SettingsSub? = null)

/** Entries whose title or category matches every word of [query], case and accents aside. */
internal fun searchSettings(entries: List<SettingsEntry>, query: String, categoryName: (SettingsCategory) -> String): List<SettingsEntry> {
    val words = query.lowercase(Locale.ROOT).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    return entries.filter { e ->
        val text = "${e.title} ${categoryName(e.category)}".lowercase(Locale.ROOT)
        words.all { it in text }
    }
}

internal class SettingsStrings(
    val category: (SettingsCategory) -> String,
    val sub: (SettingsSub) -> String,
    val localAccount: String,
    val findSetting: String,
    val noResults: String,
    val rename: String,
    val sound: String, val soundHint: String,
    val notifications: String, val notificationsHint: String,
    val power: String, val powerHint: String,
    val displayHint: String, val storageHint: String, val multitaskingHint: String, val aboutHint: String,
    val taskManager: String, val taskManagerHint: String,
    val resolution: String, val scale: String, val refreshRate: String,
    val used: String, val free: String, val total: String,
    val appWindows: String, val systemPanels: String,
    val deviceSpecs: String, val copy: String, val windowsSpecs: String, val reportProblem: String,
    val androidAbout: String, val windowReportHint: String, val copyWindowInfo: String,
    val bluetooth: String, val bluetoothHint: String, val keyboard: String, val keyboardHint: String,
    val cast: String, val castHint: String, val printers: String, val printersHint: String, val nfc: String, val nfcHint: String,
    val wifi: String, val wifiHint: String, val mobile: String, val mobileHint: String,
    val vpn: String, val vpnHint: String, val airplane: String, val airplaneHint: String, val advancedNetwork: String, val advancedNetworkHint: String,
    val background: String, val colorsHint: String, val lockScreenHint: String, val desktopIcons: String,
    val installedAppsHint: String, val appsCount: (Int) -> String, val searchApps: String,
    val defaultApps: String, val defaultAppsHint: String, val automationHint: String,
    val focusHint: String, val startupHint: String, val companionsHint: String, val storeHint: String, val darkMode: String, val on: String, val off: String,
    val signIn: String, val signInHint: String, val emailAccounts: String, val emailAccountsHint: String,
    val otherUsers: String, val otherUsersHint: String, val yourInfo: String,
    val dateTime: String, val region: String, val regionHint: String, val typing: String,
    val desktopService: String, val textSize: String, val textSizeHint: String, val androidAccessibility: String,
    val androidAccessibilityHint: String, val captions: String, val captionsHint: String,
    val appPermissions: String, val notificationAccess: String, val usageAccess: String, val overlayAccess: String,
    val accessibilityAccess: String, val granted: String, val notGranted: String,
    val location: String, val locationHint: String, val permissionManager: String, val permissionManagerHint: String,
    val security: String, val securityHint: String,
    val battery: String, val charging: String, val ram: String, val storage: String,
)

private val EnglishSettingsStrings = SettingsStrings(
    category = {
        when (it) {
            SettingsCategory.SYSTEM -> "System"
            SettingsCategory.DEVICES -> "Bluetooth & devices"
            SettingsCategory.NETWORK -> "Network & internet"
            SettingsCategory.PERSONALIZATION -> "Personalization"
            SettingsCategory.APPS -> "Apps"
            SettingsCategory.ACCOUNTS -> "Accounts"
            SettingsCategory.TIME_LANGUAGE -> "Time & language"
            SettingsCategory.ACCESSIBILITY -> "Accessibility"
            SettingsCategory.PRIVACY -> "Privacy & security"
        }
    },
    sub = {
        when (it) {
            SettingsSub.DISPLAY -> "Display"
            SettingsSub.STORAGE -> "Storage"
            SettingsSub.MULTITASKING -> "Multitasking"
            SettingsSub.ABOUT -> "About"
            SettingsSub.SHIZUKU -> "Shizuku"
            SettingsSub.SOUND -> "Sound"
            SettingsSub.COLORS -> "Colors"
            SettingsSub.LOCK_SCREEN -> "Lock screen"
            SettingsSub.INSTALLED_APPS -> "Installed apps"
            SettingsSub.AUTOMATION -> "Automation"
            SettingsSub.FOCUS -> "Focus assist"
            SettingsSub.POWER -> "Power & battery"
            SettingsSub.NOTIFICATIONS -> "Notifications"
            SettingsSub.STARTUP -> "Startup"
            SettingsSub.COMPANIONS -> "Linux and Windows apps"
            SettingsSub.STORE -> STORE_TITLE
            SettingsSub.WIFI -> "Wi-Fi"
            SettingsSub.BLUETOOTH -> "Bluetooth"
        }
    },
    localAccount = "Local account",
    findSetting = "Find a setting",
    noResults = "No results",
    rename = "Rename",
    sound = "Sound", soundHint = "Volume levels, output, input, sound devices",
    notifications = "Notifications", notificationsHint = "Alerts from apps and system, do not disturb",
    power = "Power & battery", powerHint = "Sleep, battery usage, battery saver",
    displayHint = "Monitors, brightness, night light, display profile",
    storageHint = "Storage space, drives, configuration rules",
    multitaskingHint = "App windows, title bars, desktop panels",
    aboutHint = "Device specifications, rename PC, Windows specifications",
    taskManager = "Task Manager", taskManagerHint = "Memory, storage, CPU speed, network and battery live",
    resolution = "Display resolution", scale = "Scale", refreshRate = "Refresh rate",
    used = "Used", free = "Free", total = "Total",
    appWindows = "App windows", systemPanels = "System panels",
    deviceSpecs = "Device specifications", copy = "Copy", windowsSpecs = "Windows specifications",
    reportProblem = "Problem reports", androidAbout = "Android device info", windowReportHint = "Last window given a title bar, for bug reports",
    copyWindowInfo = "Copy window info",
    bluetooth = "Bluetooth", bluetoothHint = "Discoverable, pair new devices",
    keyboard = "Keyboard", keyboardHint = "Physical keyboard layout and shortcuts",
    cast = "Cast to a display", castHint = "Wireless displays and projection",
    printers = "Printers & scanners", printersHint = "Print services, preferences",
    nfc = "NFC", nfcHint = "Contactless payments and sharing",
    wifi = "Wi-Fi", wifiHint = "Connect, manage known networks, metered network",
    mobile = "Mobile network & hotspot", mobileHint = "SIM, data usage, share your connection",
    vpn = "VPN", vpnHint = "Add, connect, manage",
    airplane = "Airplane mode", airplaneHint = "Stop all wireless communication",
    advancedNetwork = "Advanced network settings", advancedNetworkHint = "All network adapters, private DNS, reset",
    background = "Background", colorsHint = "Accent color, transparency effects",
    lockScreenHint = "Lock screen, sign-in screen, preview",
    desktopIcons = "Desktop icon size",
    installedAppsHint = "Uninstall, app info, permissions", appsCount = { "$it apps found" }, searchApps = "Search apps",
    defaultApps = "Default apps", defaultAppsHint = "Defaults for files, links, home app",
    automationHint = "Rules that act on their own",
    focusHint = "Do not disturb while gaming or in full screen", startupHint = "Apps that open when the tablet starts",
    companionsHint = "Termux and Winlator", storeHint = "GitHub token and update checks", darkMode = "Dark mode", on = "On", off = "Off",
    signIn = "Sign-in options", signInHint = "PIN, password, fingerprint, face",
    emailAccounts = "Email & accounts", emailAccountsHint = "Accounts used by email, calendar and contacts",
    otherUsers = "Other users", otherUsersHint = "Guest and other people on this device",
    yourInfo = "Your info",
    dateTime = "Date & time", region = "Region", regionHint = "Country, regional format",
    typing = "Typing",
    desktopService = "Desktop service", textSize = "Text size", textSizeHint = "Text and display size across Android",
    androidAccessibility = "Android accessibility", androidAccessibilityHint = "Vision, hearing, interaction",
    captions = "Captions", captionsHint = "Caption style and size",
    appPermissions = "App permissions", notificationAccess = "Notification access", usageAccess = "Usage access",
    overlayAccess = "Display over other apps", accessibilityAccess = "Accessibility service",
    granted = "Allowed", notGranted = "Not allowed",
    location = "Location", locationHint = "Location services, app access",
    permissionManager = "Permission manager", permissionManagerHint = "Camera, microphone, files and more",
    security = "Device security", securityHint = "Screen lock, encryption, updates",
    battery = "Battery", charging = "charging", ram = "Memory", storage = "Storage",
)

private val IndonesianSettingsStrings = SettingsStrings(
    category = {
        when (it) {
            SettingsCategory.SYSTEM -> "Sistem"
            SettingsCategory.DEVICES -> "Bluetooth & perangkat"
            SettingsCategory.NETWORK -> "Jaringan & internet"
            SettingsCategory.PERSONALIZATION -> "Personalisasi"
            SettingsCategory.APPS -> "Aplikasi"
            SettingsCategory.ACCOUNTS -> "Akun"
            SettingsCategory.TIME_LANGUAGE -> "Waktu & bahasa"
            SettingsCategory.ACCESSIBILITY -> "Aksesibilitas"
            SettingsCategory.PRIVACY -> "Privasi & keamanan"
        }
    },
    sub = {
        when (it) {
            SettingsSub.DISPLAY -> "Tampilan"
            SettingsSub.STORAGE -> "Penyimpanan"
            SettingsSub.MULTITASKING -> "Multitasking"
            SettingsSub.ABOUT -> "Tentang"
            SettingsSub.SHIZUKU -> "Shizuku"
            SettingsSub.SOUND -> "Suara"
            SettingsSub.COLORS -> "Warna"
            SettingsSub.LOCK_SCREEN -> "Layar kunci"
            SettingsSub.INSTALLED_APPS -> "Aplikasi terinstal"
            SettingsSub.AUTOMATION -> "Otomatisasi"
            SettingsSub.FOCUS -> "Bantuan fokus"
            SettingsSub.POWER -> "Daya & baterai"
            SettingsSub.NOTIFICATIONS -> "Notifikasi"
            SettingsSub.STARTUP -> "Startup"
            SettingsSub.COMPANIONS -> "Aplikasi Linux dan Windows"
            SettingsSub.STORE -> STORE_TITLE
            SettingsSub.WIFI -> "Wi-Fi"
            SettingsSub.BLUETOOTH -> "Bluetooth"
        }
    },
    localAccount = "Akun lokal",
    findSetting = "Temukan pengaturan",
    noResults = "Tidak ada hasil",
    rename = "Ganti nama",
    sound = "Suara", soundHint = "Volume, output, input, perangkat suara",
    notifications = "Notifikasi", notificationsHint = "Peringatan dari aplikasi dan sistem, jangan ganggu",
    power = "Daya & baterai", powerHint = "Tidur, pemakaian baterai, penghemat baterai",
    displayHint = "Monitor, kecerahan, lampu malam, profil tampilan",
    storageHint = "Ruang penyimpanan, drive, aturan konfigurasi",
    multitaskingHint = "Jendela aplikasi, title bar, panel desktop",
    aboutHint = "Spesifikasi perangkat, ganti nama PC, spesifikasi Windows",
    taskManager = "Task Manager", taskManagerHint = "Memori, penyimpanan, kecepatan CPU, jaringan dan baterai secara langsung",
    resolution = "Resolusi layar", scale = "Skala", refreshRate = "Kecepatan refresh",
    used = "Terpakai", free = "Kosong", total = "Total",
    appWindows = "Jendela aplikasi", systemPanels = "Panel sistem",
    deviceSpecs = "Spesifikasi perangkat", copy = "Salin", windowsSpecs = "Spesifikasi Windows",
    reportProblem = "Laporan masalah", androidAbout = "Info perangkat Android", windowReportHint = "Info jendela terakhir yang diberi title bar, untuk laporan bug",
    copyWindowInfo = "Salin info jendela",
    bluetooth = "Bluetooth", bluetoothHint = "Dapat ditemukan, pasangkan perangkat baru",
    keyboard = "Keyboard", keyboardHint = "Tata letak keyboard fisik dan pintasan",
    cast = "Transmisi ke layar", castHint = "Layar nirkabel dan proyeksi",
    printers = "Printer & pemindai", printersHint = "Layanan cetak, preferensi",
    nfc = "NFC", nfcHint = "Pembayaran dan berbagi nirsentuh",
    wifi = "Wi-Fi", wifiHint = "Sambungkan, kelola jaringan dikenal, jaringan terukur",
    mobile = "Jaringan seluler & hotspot", mobileHint = "SIM, pemakaian data, bagikan koneksi",
    vpn = "VPN", vpnHint = "Tambah, sambungkan, kelola",
    airplane = "Mode pesawat", airplaneHint = "Hentikan semua komunikasi nirkabel",
    advancedNetwork = "Pengaturan jaringan lanjutan", advancedNetworkHint = "Semua adaptor jaringan, DNS pribadi, reset",
    background = "Latar belakang", colorsHint = "Warna aksen, efek transparansi",
    lockScreenHint = "Layar kunci, layar masuk, pratinjau",
    desktopIcons = "Ukuran ikon desktop",
    installedAppsHint = "Copot, info aplikasi, izin", appsCount = { "$it aplikasi ditemukan" }, searchApps = "Cari aplikasi",
    defaultApps = "Aplikasi default", defaultAppsHint = "Default untuk file, tautan, aplikasi beranda",
    automationHint = "Aturan yang berjalan sendiri",
    focusHint = "Jangan ganggu saat main game atau layar penuh", startupHint = "Aplikasi yang terbuka saat tablet dinyalakan",
    companionsHint = "Termux dan Winlator", storeHint = "Token GitHub dan cek pembaruan", darkMode = "Mode gelap", on = "Aktif", off = "Mati",
    signIn = "Opsi masuk", signInHint = "PIN, kata sandi, sidik jari, wajah",
    emailAccounts = "Email & akun", emailAccountsHint = "Akun untuk email, kalender dan kontak",
    otherUsers = "Pengguna lain", otherUsersHint = "Tamu dan orang lain di perangkat ini",
    yourInfo = "Info Anda",
    dateTime = "Tanggal & waktu", region = "Wilayah", regionHint = "Negara, format wilayah",
    typing = "Mengetik",
    desktopService = "Layanan desktop", textSize = "Ukuran teks", textSizeHint = "Ukuran teks dan tampilan di Android",
    androidAccessibility = "Aksesibilitas Android", androidAccessibilityHint = "Penglihatan, pendengaran, interaksi",
    captions = "Teks", captionsHint = "Gaya dan ukuran teks",
    appPermissions = "Izin aplikasi", notificationAccess = "Akses notifikasi", usageAccess = "Akses penggunaan",
    overlayAccess = "Tampil di atas aplikasi lain", accessibilityAccess = "Layanan aksesibilitas",
    granted = "Diizinkan", notGranted = "Belum diizinkan",
    location = "Lokasi", locationHint = "Layanan lokasi, akses aplikasi",
    permissionManager = "Pengelola izin", permissionManagerHint = "Kamera, mikrofon, file dan lainnya",
    security = "Keamanan perangkat", securityHint = "Kunci layar, enkripsi, pembaruan",
    battery = "Baterai", charging = "mengisi daya", ram = "Memori", storage = "Penyimpanan",
)

@Composable
internal fun settingsStrings(): SettingsStrings =
    if (LocalStrings.current === IndonesianStrings) IndonesianSettingsStrings else EnglishSettingsStrings

/** Opens an Android settings screen, falling back to the main one where a device lacks it. */
internal fun openSystemSettings(context: Context, action: String) {
    if (!WindowMode.start(context, Intent(action))) WindowMode.start(context, Intent(Settings.ACTION_SETTINGS))
}

private val PageMuted get() = Color(0xFFA9B4C0).tone

// 5. Windows 11 Settings: navigation on the left, a page of cards on the right
@Composable
fun SettingsWindowContent(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    wallpaperTheme: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
) {
    val s = settingsStrings()
    val strings = LocalStrings.current
    val context = LocalContext.current
    var category by rememberSaveable { mutableStateOf(SettingsCategory.SYSTEM) }
    var sub by rememberSaveable { mutableStateOf<SettingsSub?>(null) }
    var query by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }
    var renamingDevice by remember { mutableStateOf(false) }
    val userName by remember { UserProfile.name(context) }.collectAsState()
    val name = userName ?: strings.user
    val go = { c: SettingsCategory, page: SettingsSub? -> category = c; sub = page; query = "" }

    BoxWithConstraints(Modifier.fillMaxSize().testTag("settings_app")) {
        val compact = maxWidth < 640.dp
        Row(Modifier.fillMaxSize()) {
            SettingsNavPane(
                compact = compact, name = name, selected = category, query = query,
                onQuery = { query = it }, onSelect = { go(it, null) }
            )
            val tint by animateColorAsState(category.tint, animationSpec = tween(500), label = "tint")
            Column(
                Modifier.weight(1f).fillMaxHeight().drawBehind {
                    // A soft light of the page's colour from the top corner: the page feels lit, not flat
                    drawRect(Brush.radialGradient(listOf(tint.copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.92f, 0f), radius = size.width * 0.75f))
                }
            ) {
                SettingsHeader(category, sub, query.isNotBlank(), s) { sub = null }
                CompositionLocalProvider(LocalSettingsTint provides category.tint) {
                AnimatedContent(
                    targetState = Triple(category, sub, query.isNotBlank()),
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 40)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120))
                    },
                    label = "page"
                ) { _ ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (query.isNotBlank()) {
                        SearchResults(query, s, go)
                    } else when (sub) {
                        null -> when (category) {
                            SettingsCategory.SYSTEM -> SystemPage(s, wallpaperTheme, { renamingDevice = true }) { sub = it }
                            SettingsCategory.DEVICES -> DevicesPage(s) { sub = it }
                            SettingsCategory.NETWORK -> NetworkPage(s) { sub = it }
                            SettingsCategory.PERSONALIZATION ->
                                PersonalizationPage(s, wallpaperTheme, onWallpaperChange, iconSize, onIconSizeChange) { sub = it }
                            SettingsCategory.APPS -> AppsPage(s) { sub = it }
                            SettingsCategory.ACCOUNTS -> AccountsPage(s, name) { renaming = true }
                            SettingsCategory.TIME_LANGUAGE -> TimeLanguagePage(s, language, onLanguageChange)
                            SettingsCategory.ACCESSIBILITY -> AccessibilityPage(s)
                            SettingsCategory.PRIVACY -> PrivacyPage(s)
                        }
                        SettingsSub.DISPLAY -> DisplayPage(s)
                        SettingsSub.STORAGE -> StoragePage(s)
                        SettingsSub.MULTITASKING -> MultitaskingPage(s)
                        SettingsSub.ABOUT -> AboutPage(s)
                        SettingsSub.SHIZUKU -> ShizukuPage()
                        SettingsSub.SOUND -> SoundPage()
                        SettingsSub.COLORS -> {
                            AppearanceSettings()
                            DarkScheduleSettings()
                        }
                        SettingsSub.LOCK_SCREEN -> LockScreenSettings()
                        SettingsSub.INSTALLED_APPS -> InstalledAppsPage(s)
                        SettingsSub.AUTOMATION -> AutomationSettings(language)
                        SettingsSub.FOCUS -> FocusAssistPage()
                        SettingsSub.POWER -> PowerPage()
                        SettingsSub.NOTIFICATIONS -> NotificationsPage()
                        SettingsSub.STARTUP -> StartupAppsPage()
                        SettingsSub.COMPANIONS -> CompanionAppsPage()
                        SettingsSub.STORE -> StoreSettingsPage()
                        SettingsSub.WIFI -> WifiSettingsPage { sub = SettingsSub.SHIZUKU }
                        SettingsSub.BLUETOOTH -> BluetoothSettingsPage()
                    }
                }
                }
                }
            }
        }
        if (renaming) {
            UserNameDialog(
                initial = userName.orEmpty(),
                onDone = { UserProfile.setName(context, it); renaming = false },
                onCancel = { renaming = false }
            )
        }
        if (renamingDevice) {
            val id = LocalStrings.current === IndonesianStrings
            UserNameDialog(
                initial = deviceDisplayName(context),
                onDone = { name ->
                    renamingDevice = false
                    renameDevice(context, name)
                },
                onCancel = { renamingDevice = false },
                title = if (id) "Ganti nama perangkat" else "Rename this device",
                body = if (id) "Nama ini terlihat di Bluetooth, Phone Link dan jaringan." else "Other devices see this name over Bluetooth, Phone Link and the network.",
            )
        }
    }
}

// --- Navigation pane ---

@Composable
private fun SettingsNavPane(
    compact: Boolean,
    name: String,
    selected: SettingsCategory,
    query: String,
    onQuery: (String) -> Unit,
    onSelect: (SettingsCategory) -> Unit,
) {
    val s = settingsStrings()
    Column(
        Modifier.width(if (compact) 60.dp else 270.dp).fillMaxHeight()
            .verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                .clickable { onSelect(SettingsCategory.ACCOUNTS) }
                .testTag("settings_account_card").padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(name, if (compact) 36.dp else 56.dp)
            if (!compact) {
                Column(Modifier.padding(start = 12.dp)) {
                    Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.localAccount, color = PageMuted, fontSize = 12.sp)
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.height(10.dp))
            SearchBox(query, s.findSetting, "settings_search", onQuery)
            Spacer(Modifier.height(10.dp))
        }
        SettingsCategory.entries.forEach { c ->
            val active = c == selected && query.isBlank()
            // Mac style: a solid accent selection and each icon on its own coloured tile
            val mac = DesktopStyle.mac
            val pill by animateColorAsState(
                if (!active) Color.Transparent else if (mac) Appearance.accent.copy(alpha = 0.8f) else c.tint.copy(alpha = 0.16f), label = "nav"
            )
            val bar by animateDpAsState(if (active && !mac) 18.dp else 0.dp, label = "bar")
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(8.dp))
                    .background(pill)
                    .clickable { onSelect(c) }
                    .testTag("settings_nav_${c.tag}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.width(3.dp).height(bar).clip(RoundedCornerShape(2.dp)).background(c.tint)
                )
                if (mac) Box(
                    Modifier.padding(start = if (compact) 11.dp else 7.dp).size(24.dp).clip(RoundedCornerShape(6.dp)).background(c.tint),
                    contentAlignment = Alignment.Center
                ) { Icon(c.icon, contentDescription = s.category(c), tint = Color.White, modifier = Modifier.size(15.dp)) }
                else Icon(
                    c.icon, contentDescription = s.category(c), tint = c.tint,
                    modifier = Modifier.padding(start = if (compact) 14.dp else 10.dp).size(18.dp)
                )
                if (!compact) {
                    Text(
                        s.category(c), color = if (active) Color.White else Color.White.copy(alpha = 0.82f), fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.padding(start = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Color(0xFF3A6EA5)),
        contentAlignment = Alignment.Center
    ) {
        val initial = name.trim().firstOrNull()?.uppercaseChar()
        if (initial != null) Text(initial.toString(), color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold)
        else Icon(Icons.Outlined.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
internal fun SearchBox(value: String, hint: String, tag: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x0FFFFFFF))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(5.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Color(0xFF8A96A3).tone, fontSize = 13.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Appearance.accent),
                modifier = Modifier.fillMaxWidth().testTag(tag)
            )
        }
        Icon(
            if (value.isEmpty()) Icons.Outlined.Search else Icons.Outlined.Close, contentDescription = null,
            tint = PageMuted,
            modifier = Modifier.size(16.dp).clickable(enabled = value.isNotEmpty()) { onChange("") }
        )
    }
}

@Composable
private fun SettingsHeader(category: SettingsCategory, sub: SettingsSub?, searching: Boolean, s: SettingsStrings, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val title = if (searching) s.findSetting else s.category(category)
        if (!searching) Box(
            Modifier.padding(end = 14.dp).size(40.dp).clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(category.tint, category.tint.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.Center
        ) { Icon(category.icon, contentDescription = null, tint = Color(0xFF0E1420).tone, modifier = Modifier.size(22.dp)) }
        if (sub == null || searching) {
            Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        } else {
            Text(
                title, color = PageMuted, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onBack).testTag("settings_breadcrumb_parent")
            )
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = PageMuted, modifier = Modifier.padding(horizontal = 6.dp).size(22.dp))
            Text(s.sub(sub), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// --- Building blocks ---

@Composable
internal fun SectionLabel(text: String) {
    Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
}

/** A Windows 11 settings row: icon, title, description, and a control or a chevron. */
@Composable
internal fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tag: String? = null,
    external: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val tint = LocalSettingsTint.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when { pressed -> Color(0x1CFFFFFF); hovered -> Color(0x14FFFFFF); else -> SettingsCardColor }, label = "row"
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(8.dp))
            .background(bg).border(1.dp, SettingsCardBorder, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.hoverable(interaction).clickable(interaction, LocalIndication.current, onClick = onClick) else Modifier)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AdaptiveRow(
            head = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp)) }
                    Column(Modifier.padding(start = 14.dp, end = 12.dp)) {
                        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        if (subtitle != null) Text(subtitle, color = PageMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            tail = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    trailing?.invoke(this)
                    if (onClick != null) {
                        Icon(
                            if (external) Icons.AutoMirrored.Outlined.OpenInNew else Icons.Outlined.ChevronRight,
                            contentDescription = null, tint = PageMuted,
                            modifier = Modifier.padding(start = 8.dp).size(if (external) 15.dp else 18.dp)
                        )
                    }
                }
            }
        )
    }
}

/**
 * Title on the left, control on the right; when the control is too wide to leave the title
 * [minHead] of room (choice chips on a phone), it moves under the title instead of crushing it.
 */
@Composable
internal fun AdaptiveRow(head: @Composable () -> Unit, tail: @Composable () -> Unit, minHead: Dp = 200.dp, indent: Dp = 48.dp) {
    androidx.compose.ui.layout.Layout(content = { head(); tail() }, modifier = Modifier.fillMaxWidth()) { measurables, c ->
        val width = c.maxWidth
        val t = measurables[1].measure(androidx.compose.ui.unit.Constraints(maxWidth = (width - indent.roundToPx()).coerceAtLeast(0)))
        if (width - t.width >= minHead.roundToPx()) {
            val h = measurables[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = width - t.width))
            val height = maxOf(h.height, t.height)
            layout(width, height) {
                h.placeRelative(0, (height - h.height) / 2)
                t.placeRelative(width - t.width, (height - t.height) / 2)
            }
        } else {
            val h = measurables[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = width))
            val gap = 8.dp.roundToPx()
            layout(width, h.height + gap + t.height) {
                h.placeRelative(0, 0)
                t.placeRelative(indent.roundToPx(), h.height + gap)
            }
        }
    }
}

@Composable
private fun SystemLink(icon: ImageVector, title: String, subtitle: String, action: String, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val context = LocalContext.current
    SettingsRow(icon, title, subtitle, external = true, onClick = { openSystemSettings(context, action) }, trailing = trailing)
}

@Composable
internal fun TrailingText(text: String) {
    Text(text, color = PageMuted, fontSize = 12.sp)
}

@Composable
private fun StatusChip(ok: Boolean, s: SettingsStrings) {
    val color = if (ok) Color(0xFF6CCB5F) else Color(0xFFFFB454)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(if (ok) s.granted else s.notGranted, color = color, fontSize = 12.sp)
    }
}

@Composable
private fun InfoCard(rows: List<Pair<String, String>>) {
    SettingsCard {
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth()) {
                Text(label, color = PageMuted, fontSize = 12.sp, modifier = Modifier.width(170.dp))
                Text(value, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ChoiceChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color(0xFF0B1220).tone else Color.White,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(4.dp))
            .background(if (selected) Appearance.accent else Color(0x1AFFFFFF))
            .clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// --- Live device state, read cheaply when a page opens ---

private fun gb(value: Double) = String.format(Locale.US, "%.1f GB", value)

// --- Pages ---

@Composable
private fun SystemPage(s: SettingsStrings, wallpaper: WallpaperTheme, onRename: () -> Unit, open: (SettingsSub) -> Unit) {
    val context = LocalContext.current
    // Charge, free space and the name change while the page is open
    val battery = rememberPolled(3000) { readBatteryDetails(context) }
    val storage = rememberPolled(5000) { readInternalStorage() }
    val memory = remember { readMemory(context) }
    val deviceName = rememberPolled(3000) { deviceDisplayName(context) }
    // Device, then its battery, storage and memory: side by side on a wide page, wrapping on a phone
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.widthIn(min = 260.dp).weight(1f), verticalAlignment = Alignment.CenterVertically) {
            DesktopThumbnail(wallpaper, Modifier.width(120.dp).height(76.dp))
            Column(Modifier.padding(start = 14.dp)) {
                Text(deviceName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", color = PageMuted, fontSize = 12.sp)
                Text(
                    s.rename, color = Appearance.accent, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp).clickable(onClick = onRename).testTag("settings_rename_device")
                )
            }
        }
        battery?.let { HeroTile(Icons.Outlined.BatteryStd, s.battery, "${it.percent}%" + if (it.charging) ", ${s.charging}" else "") }
        HeroTile(Icons.Outlined.Storage, s.storage, "${gb(storage.freeGb)} ${s.free.lowercase()}")
        if (memory.totalBytes > 0) HeroTile(Icons.Outlined.Memory, s.ram, formatBytes(memory.totalBytes))
    }
    SettingsRow(Icons.Outlined.Monitor, s.sub(SettingsSub.DISPLAY), s.displayHint, tag = "settings_display", onClick = { open(SettingsSub.DISPLAY) })
    SettingsRow(Icons.AutoMirrored.Outlined.VolumeUp, s.sound, s.soundHint, tag = "settings_sound", onClick = { open(SettingsSub.SOUND) })
    SettingsRow(Icons.Outlined.Notifications, s.notifications, s.notificationsHint, tag = "settings_notifications", onClick = { open(SettingsSub.NOTIFICATIONS) })
    val focusOn by FocusAssist.enabled.collectAsState()
    SettingsRow(
        Icons.Outlined.DoNotDisturbOn, s.sub(SettingsSub.FOCUS), s.focusHint, tag = "settings_focus",
        onClick = { open(SettingsSub.FOCUS) }
    ) { TrailingText(if (focusOn) s.on else s.off) }
    SettingsRow(Icons.Outlined.BatteryChargingFull, s.power, s.powerHint, tag = "settings_power", onClick = { open(SettingsSub.POWER) }) {
        battery?.let { TrailingText("${it.percent}%") }
    }
    SettingsRow(Icons.Outlined.Storage, s.sub(SettingsSub.STORAGE), s.storageHint, tag = "settings_storage", onClick = { open(SettingsSub.STORAGE) })
    SettingsRow(Icons.AutoMirrored.Outlined.ViewQuilt, s.sub(SettingsSub.MULTITASKING), s.multitaskingHint, tag = "settings_multitasking", onClick = { open(SettingsSub.MULTITASKING) })
    SettingsRow(
        Icons.Outlined.Insights, s.taskManager, s.taskManagerHint, tag = "settings_task_manager",
        onClick = { Shortcuts.events.tryEmit(DesktopShortcut.TASK_MANAGER) }
    )
    val setupDone = rememberPolled(2000) { SetupWizardState.allDone(context) }
    SettingsRow(
        Icons.Outlined.Checklist, if (LocalStrings.current === IndonesianStrings) "Penyiapan BDeck" else "BDeck setup",
        if (LocalStrings.current === IndonesianStrings) "Izin yang dibutuhkan, tutorial, dan tur singkat" else "Permissions it needs, tutorials and a short tour",
        tag = "settings_setup", onClick = { SetupWizardState.open.value = true }
    ) { StatusChip(setupDone, s) }
    val shizuku by ShizukuShell.state.collectAsState()
    SettingsRow(
        Icons.Outlined.DeveloperMode, "Shizuku", shizukuStrings().rowHint, tag = "settings_shizuku",
        onClick = { open(SettingsSub.SHIZUKU) }
    ) { StatusChip(shizuku == ShizukuShell.State.READY, s) }
    SettingsRow(Icons.Outlined.Info, s.sub(SettingsSub.ABOUT), s.aboutHint, tag = "settings_about", onClick = { open(SettingsSub.ABOUT) })
}

@Composable
private fun HeroTile(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(SettingsCardColor)
            .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(20.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, color = PageMuted, fontSize = 11.sp)
            Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** The desktop in miniature: the wallpaper with a taskbar, as on Windows' System and Personalization pages. */
@Composable
private fun DesktopThumbnail(theme: WallpaperTheme, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(6.dp)).border(2.dp, Color(0xFF1C1C1C), RoundedCornerShape(6.dp))) {
        drawWallpaper(theme, size.width, size.height)
        val bar = size.height * 0.12f
        drawRect(Color(0xCC1C1C1C), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - bar), size = androidx.compose.ui.geometry.Size(size.width, bar))
        val icon = bar * 0.5f
        for (i in -2..2) {
            drawRoundRect(
                if (i == -2) Color(0xFF4CC2FF) else Color(0x99FFFFFF),
                topLeft = androidx.compose.ui.geometry.Offset(size.width / 2 + i * icon * 1.6f - icon / 2, size.height - bar / 2 - icon / 2),
                size = androidx.compose.ui.geometry.Size(icon, icon),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(icon * 0.2f)
            )
        }
    }
}

@Composable
private fun DisplayPage(s: SettingsStrings) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val metrics = context.resources.displayMetrics
    @Suppress("DEPRECATION") // Display.refreshRate is still the plain way to read it from a context
    val refresh = remember {
        runCatching { (context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.refreshRate }.getOrDefault(0f)
    }
    val id = strings === IndonesianStrings
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SystemSwitchTile(SystemSwitch.AUTO_BRIGHTNESS, Icons.Outlined.BrightnessAuto, if (id) "Kecerahan otomatis" else "Auto brightness", s.on, s.off, Modifier.weight(1f))
        SystemSwitchTile(SystemSwitch.AUTO_ROTATE, Icons.Outlined.ScreenRotation, if (id) "Putar otomatis" else "Auto-rotate", s.on, s.off, Modifier.weight(1f))
        SystemSwitchTile(SystemSwitch.DARK_MODE, Icons.Outlined.DarkMode, if (id) "Tema gelap Android" else "Android dark theme", s.on, s.off, Modifier.weight(1f))
    }
    BrightnessCard()
    SectionLabel(strings.nightLight)
    NightLightSettings()
    SectionLabel(s.sub(SettingsSub.DISPLAY))
    ScreenTimeoutRow()
    SettingsRow(Icons.Outlined.AspectRatio, s.resolution, null) { TrailingText("${metrics.widthPixels} x ${metrics.heightPixels}") }
    DensityRow(s)
    RefreshRateRow()
    if (refresh > 0f) SettingsRow(Icons.Outlined.MonitorHeart, s.refreshRate, null) { TrailingText("${Math.round(refresh)} Hz") }
}

/** Display > Scale: Android's density, lower fits more like a PC. Needs Shizuku to change. */
@Composable
private fun DensityRow(s: SettingsStrings) {
    val t = shizukuStrings()
    val context = LocalContext.current
    val metrics = context.resources.displayMetrics
    val ready = ShizukuShell.state.collectAsState().value == ShizukuShell.State.READY
    var physical by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(ready) { if (ready) physical = ShizukuShell.run("wm density")?.let(::parsePhysicalDensity) }
    val current = metrics.densityDpi
    val base = physical
    SettingsRow(Icons.Outlined.ZoomIn, s.scale, if (base == null) "${(metrics.density * 100).toInt()}% ($current dpi)" else t.densityHint) {
        if (base != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(t.densityDefault to base, t.densityRoomy to base * 85 / 100, t.densityRoomiest to base * 72 / 100).forEach { (label, dpi) ->
                ChoiceChip("$label ($dpi)", current == dpi, "shizuku_density_$dpi") {
                    ShizukuShell.launch(if (dpi == base) "wm density reset" else "wm density $dpi")
                }
            }
        }
    }
}

@Composable
private fun StoragePage(s: SettingsStrings) {
    val storage = rememberPolled(5000) { readInternalStorage() }
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Storage, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            Text("Local Disk (C:)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp).weight(1f))
            Text("${gb(storage.totalGb - storage.freeGb)} / ${gb(storage.totalGb)}", color = PageMuted, fontSize = 12.sp)
        }
        UsageBar(storage.usedFraction, Appearance.accent)
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Legend(Appearance.accent, "${s.used}: ${gb(storage.totalGb - storage.freeGb)}")
            Legend(Color(0x33FFFFFF), "${s.free}: ${gb(storage.freeGb)}")
        }
    }
    StorageCleanup()
}

@Composable
internal fun UsageBar(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x22FFFFFF))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(color))
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text, color = PageMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun MultitaskingPage(s: SettingsStrings) {
    SectionLabel(s.appWindows)
    AppWindowsSettings()
    SectionLabel(s.systemPanels)
    SystemPanelsSettings()
}

@Composable
private fun AboutPage(s: SettingsStrings) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val specs = remember { deviceSpecRows(context, strings) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(s.deviceSpecs)
        Spacer(Modifier.weight(1f))
        GuideButton(s.copy, primary = false, tag = "settings_copy_specs") {
            clipboard.setText(AnnotatedString(specs.joinToString("\n") { "${it.first}: ${it.second}" }))
        }
    }
    InfoCard(specs)
    SectionLabel(s.windowsSpecs)
    InfoCard(
        listOf(
            strings.productVersion to "BDeck ${BuildConfig.VERSION_NAME}",
            strings.developer to "Ihsan Bilhaq (Bilhaqtech)",
            strings.framework to "Jetpack Compose",
        )
    )
    SystemLink(Icons.Outlined.PhoneAndroid, s.androidAbout, "Android ${Build.VERSION.RELEASE}", Settings.ACTION_DEVICE_INFO_SETTINGS)

    // Last crash, if the desktop closed on its own: shown so it can be copied and reported
    var crash by remember { mutableStateOf(CrashLog.read(context)) }
    val report = AppWindows.lastReport
    if (crash != null || report != null) SectionLabel(s.reportProblem)
    crash?.let { text ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0x33EF5350))
                .testTag("crash_report").padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(strings.crashTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(strings.crashHint, color = Color(0xFFD0D0D0), fontSize = 11.sp)
            Text(text.lineSequence().take(8).joinToString("\n"), color = Color(0xFFB4BED0).tone, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GuideButton(strings.copyReport, primary = true, tag = "crash_copy") { clipboard.setText(AnnotatedString(text)) }
                GuideButton(strings.dismiss, primary = false, tag = "crash_dismiss") { CrashLog.clear(context); crash = null }
            }
        }
    }
    // Title bar bugs: what the accessibility service saw, so it can be pasted into a report
    report?.let {
        SettingsRow(Icons.Outlined.BugReport, s.copyWindowInfo, s.windowReportHint) {
            GuideButton(s.copy, primary = false, tag = "copy_window_report") { clipboard.setText(AnnotatedString(it)) }
        }
    }
}

/** The device's real specifications, as Settings > System > About lists them. */
internal fun deviceSpecRows(context: Context, strings: Strings): List<Pair<String, String>> {
    val memory = readMemory(context)
    val cpu = readCpuSpeeds()
    val maxGhz = cpu.maxOfOrNull { it.maxKhz }?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.2f GHz", it / 1_000_000.0) }
    val storage = readInternalStorage()
    val metrics = context.resources.displayMetrics
    val uptimeMin = android.os.SystemClock.elapsedRealtime() / 60000
    return listOfNotNull(
        strings.deviceName to deviceDisplayName(context),
        strings.model to "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
        strings.processor to listOfNotNull(socName(), "${Runtime.getRuntime().availableProcessors()} core", maxGhz).joinToString(", "),
        (strings.installedRam to installedRamLabel(memory.totalBytes, if (strings === IndonesianStrings) "dapat digunakan" else "usable"))
            .takeIf { memory.totalBytes > 0 },
        "Storage" to "${gb(storage.totalGb)} (${gb(storage.freeGb)} free)",
        "Display" to "${metrics.widthPixels} x ${metrics.heightPixels}, ${metrics.densityDpi} dpi",
        strings.systemType to systemTypeLabel(strings),
        strings.version to "Android ${Build.VERSION.RELEASE}",
        strings.build to strings.apiLevel(Build.VERSION.SDK_INT),
        ("Security patch" to Build.VERSION.SECURITY_PATCH).takeIf { Build.VERSION.SECURITY_PATCH.isNotBlank() },
        ("Kernel" to System.getProperty("os.version").orEmpty()).takeIf { !System.getProperty("os.version").isNullOrBlank() },
        strings.uptime to strings.uptimeValue(uptimeMin / 60, uptimeMin % 60),
    )
}

@Composable
private fun DevicesPage(s: SettingsStrings, open: (SettingsSub) -> Unit) {
    val context = LocalContext.current
    val id = LocalStrings.current === IndonesianStrings
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SystemSwitchTile(SystemSwitch.BLUETOOTH, Icons.Outlined.Bluetooth, "Bluetooth", s.on, s.off, Modifier.weight(1f))
        if (SystemSwitch.NFC.available(context)) SystemSwitchTile(SystemSwitch.NFC, Icons.Outlined.Nfc, "NFC", s.on, s.off, Modifier.weight(1f))
        SwitchTile(Icons.Outlined.Cast, s.cast, if (id) "Layar nirkabel" else "Wireless display", false, "tile_cast", Modifier.weight(1f)) {
            openSystemSettings(context, Settings.ACTION_CAST_SETTINGS)
        }
    }
    SettingsRow(Icons.Outlined.Bluetooth, s.bluetooth, s.bluetoothHint, tag = "settings_bluetooth", onClick = { open(SettingsSub.BLUETOOTH) })
    SystemLink(Icons.Outlined.Keyboard, s.keyboard, s.keyboardHint, Settings.ACTION_HARD_KEYBOARD_SETTINGS)
    SystemLink(Icons.Outlined.Cast, s.cast, s.castHint, Settings.ACTION_CAST_SETTINGS)
    SystemLink(Icons.Outlined.Print, s.printers, s.printersHint, Settings.ACTION_PRINT_SETTINGS)
}

@Composable
private fun NetworkPage(s: SettingsStrings, open: (SettingsSub) -> Unit) {
    val context = LocalContext.current
    val wifiOn = rememberPolled(1500) { runCatching { context.getSystemService(android.net.wifi.WifiManager::class.java)?.isWifiEnabled == true }.getOrDefault(false) }
    val id = LocalStrings.current === IndonesianStrings
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchTile(Icons.Outlined.Wifi, "Wi-Fi", if (wifiOn) s.on else s.off, wifiOn, "tile_wifi", Modifier.weight(1f)) { open(SettingsSub.WIFI) }
        SystemSwitchTile(SystemSwitch.AIRPLANE, Icons.Outlined.AirplanemodeActive, s.airplane, s.on, s.off, Modifier.weight(1f))
        if (SystemSwitch.MOBILE_DATA.available(context))
            SystemSwitchTile(SystemSwitch.MOBILE_DATA, Icons.Outlined.SignalCellularAlt, if (id) "Data seluler" else "Mobile data", s.on, s.off, Modifier.weight(1f))
    }
    SettingsRow(Icons.Outlined.Wifi, s.wifi, s.wifiHint, tag = "settings_wifi", onClick = { open(SettingsSub.WIFI) })
    SystemLink(Icons.Outlined.SignalCellularAlt, s.mobile, s.mobileHint, Settings.ACTION_WIRELESS_SETTINGS)
    SystemLink(Icons.Outlined.VpnKey, s.vpn, s.vpnHint, Settings.ACTION_VPN_SETTINGS)
    SystemLink(Icons.Outlined.SettingsEthernet, s.advancedNetwork, s.advancedNetworkHint, Settings.ACTION_WIRELESS_SETTINGS)
}

@Composable
private fun PersonalizationPage(
    s: SettingsStrings,
    wallpaper: WallpaperTheme,
    onWallpaperChange: (WallpaperTheme) -> Unit,
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
    open: (SettingsSub) -> Unit,
) {
    val strings = LocalStrings.current
    DesktopStylePicker(wallpaper, onWallpaperChange)
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
        DesktopThumbnail(wallpaper, Modifier.width(220.dp).height(138.dp))
        Column(Modifier.weight(1f).padding(start = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.background, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val themes = listOf(
                WallpaperTheme.BLOOM_DARK to strings.wallpaperBloomDark,
                WallpaperTheme.BLOOM_LIGHT to strings.wallpaperBloomLight,
                WallpaperTheme.GLOW_PURPLE to strings.wallpaperAuraPurple,
                WallpaperTheme.WAVES_EMERALD to strings.wallpaperEmerald,
                WallpaperTheme.DUNE to "Dune",
                WallpaperTheme.SPOTLIGHT to strings.wallpaperSpotlight,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                themes.forEach { (theme, _) ->
                    val selected = theme == wallpaper
                    Canvas(
                        Modifier.size(width = 64.dp, height = 42.dp).clip(RoundedCornerShape(4.dp))
                            .border(2.dp, if (selected) Appearance.accent else Color.Transparent, RoundedCornerShape(4.dp))
                            .clickable { onWallpaperChange(theme) }
                            .testTag("wallpaper_${theme.name.lowercase()}")
                    ) { drawWallpaper(theme, size.width, size.height) }
                }
            }
            Text(themes.first { it.first == wallpaper }.second, color = PageMuted, fontSize = 12.sp)
        }
    }
    SettingsRow(Icons.Outlined.Palette, s.sub(SettingsSub.COLORS), s.colorsHint, tag = "settings_colors", onClick = { open(SettingsSub.COLORS) })
    SettingsRow(Icons.Outlined.Lock, s.sub(SettingsSub.LOCK_SCREEN), s.lockScreenHint, tag = "settings_lock_screen", onClick = { open(SettingsSub.LOCK_SCREEN) })
    SettingsRow(Icons.Outlined.GridView, s.desktopIcons, null) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(IconSize.SMALL to strings.small, IconSize.MEDIUM to strings.medium, IconSize.LARGE to strings.large).forEach { (size, label) ->
                ChoiceChip(label, size == iconSize, "icon_size_${size.name.lowercase()}") { onIconSizeChange(size) }
            }
        }
    }
}

@Composable
private fun AppsPage(s: SettingsStrings, open: (SettingsSub) -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    SettingsRow(Icons.Outlined.Apps, s.sub(SettingsSub.INSTALLED_APPS), s.installedAppsHint, tag = "settings_installed_apps", onClick = { open(SettingsSub.INSTALLED_APPS) })
    SystemLink(Icons.Outlined.TaskAlt, s.defaultApps, s.defaultAppsHint, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    SettingsRow(Icons.Outlined.Home, strings.defaultLauncher, strings.defaultLauncherHint) {
        GuideButton(strings.setAsDefaultLauncher, primary = true, tag = "set_default_home") { requestDefaultHomeApp(context) }
    }
    SettingsRow(Icons.Outlined.AutoMode, s.sub(SettingsSub.AUTOMATION), s.automationHint, tag = "settings_automation", onClick = { open(SettingsSub.AUTOMATION) })
    SettingsRow(Icons.Outlined.RocketLaunch, s.sub(SettingsSub.STARTUP), s.startupHint, tag = "settings_startup", onClick = { open(SettingsSub.STARTUP) })
    SettingsRow(Icons.Outlined.Terminal, s.sub(SettingsSub.COMPANIONS), s.companionsHint, tag = "settings_companions", onClick = { open(SettingsSub.COMPANIONS) })
    SettingsRow(Icons.Outlined.ShoppingBag, s.sub(SettingsSub.STORE), s.storeHint, tag = "settings_store", onClick = { open(SettingsSub.STORE) })
}

@Composable
private fun InstalledAppsPage(s: SettingsStrings) {
    val context = LocalContext.current
    val apps = rememberInstalledApps()
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) } }
    Box(Modifier.widthIn(max = 360.dp)) { SearchBox(query, s.searchApps, "settings_app_search") { query = it } }
    Text(s.appsCount(shown.size), color = PageMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
    shown.forEach { app ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(6.dp)).background(SettingsCardColor)
                .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp))
                .clickable { AppsRepository.openAppInfo(context, app) }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            app.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(28.dp)) }
                ?: Icon(Icons.Outlined.Android, contentDescription = null, tint = PageMuted, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.packageName, color = PageMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Outlined.MoreHoriz, contentDescription = null, tint = PageMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AccountsPage(s: SettingsStrings, name: String, onRename: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(6.dp)).background(SettingsCardColor)
            .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp)).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(name, 72.dp)
        Column(Modifier.weight(1f).padding(start = 18.dp)) {
            Text(name.uppercase(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(s.localAccount, color = PageMuted, fontSize = 12.sp)
        }
        GuideButton(s.rename, primary = false, tag = "settings_rename_user", onClick = onRename)
    }
    SettingsRow(Icons.Outlined.Badge, s.yourInfo, name, onClick = onRename)
    SystemLink(Icons.Outlined.Key, s.signIn, s.signInHint, Settings.ACTION_SECURITY_SETTINGS)
    SystemLink(Icons.Outlined.Email, s.emailAccounts, s.emailAccountsHint, Settings.ACTION_SYNC_SETTINGS)
    SystemLink(Icons.Outlined.Group, s.otherUsers, s.otherUsersHint, "android.settings.USER_SETTINGS")
    BackupSection()
}

@Composable
private fun TimeLanguagePage(s: SettingsStrings, language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    val strings = LocalStrings.current
    val time = rememberPolled(15_000) {
        java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date())
    }
    val id = strings === IndonesianStrings
    SettingsRow(Icons.Outlined.Schedule, if (id) "Atur waktu otomatis" else "Set time automatically", time) { SystemSwitchControl(SystemSwitch.AUTO_TIME) }
    SettingsRow(Icons.Outlined.Public, if (id) "Atur zona waktu otomatis" else "Set time zone automatically", java.util.TimeZone.getDefault().id) { SystemSwitchControl(SystemSwitch.AUTO_TIME_ZONE) }
    SettingsRow(Icons.Outlined.Schedule, if (id) "Format 24 jam" else "24-hour clock", if (id) "13:00 alih-alih 1:00 PM" else "13:00 instead of 1:00 PM") { SystemSwitchControl(SystemSwitch.CLOCK_24H) }
    SystemLink(Icons.Outlined.Schedule, if (id) "Atur tanggal dan jam manual" else "Set date and time manually", s.dateTime, Settings.ACTION_DATE_SETTINGS)
    SectionLabel(strings.language)
    SettingsCard {
        AppLanguage.entries.forEach { option ->
            val selected = option == language
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp))
                    .clickable { onLanguageChange(option) }
                    .testTag("language_${option.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected, onClick = { onLanguageChange(option) },
                    colors = RadioButtonDefaults.colors(selectedColor = Appearance.accent, unselectedColor = PageMuted)
                )
                Text(option.nativeName, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
    SectionLabel(s.region)
    SystemLink(Icons.Outlined.Public, s.region, s.regionHint, Settings.ACTION_LOCALE_SETTINGS)
    SectionLabel(s.typing)
    KeyboardPicker()
}

@Composable
private fun AccessibilityPage(s: SettingsStrings) {
    SectionLabel(s.desktopService)
    PowerServiceSettings()
    SectionLabel(s.category(SettingsCategory.ACCESSIBILITY))
    FontScalePicker()
    SystemLink(Icons.Outlined.Accessibility, s.androidAccessibility, s.androidAccessibilityHint, Settings.ACTION_ACCESSIBILITY_SETTINGS)
    SystemLink(Icons.Outlined.ClosedCaption, s.captions, s.captionsHint, Settings.ACTION_CAPTIONING_SETTINGS)
}

@Composable
private fun PrivacyPage(s: SettingsStrings) {
    val context = LocalContext.current
    val notifications = rememberPolled { NotificationHub.isAccessGranted(context) }
    val usage = rememberPolled { RecentAppsProvider.hasUsageAccess(context) }
    val overlay = rememberPolled { LockScreenPrefs.canShowOverOtherApps(context) }
    val service = rememberPolled { PowerActions.isAccessibilityEnabled(context) }
    SectionLabel(s.appPermissions)
    SettingsRow(Icons.Outlined.Notifications, s.notificationAccess, null, onClick = { NotificationHub.requestAccess(context) }) { StatusChip(notifications, s) }
    SettingsRow(Icons.Outlined.QueryStats, s.usageAccess, null, onClick = { RecentAppsProvider.requestUsageAccess(context) }) { StatusChip(usage, s) }
    SettingsRow(Icons.Outlined.Layers, s.overlayAccess, null, onClick = { LockScreenPrefs.requestOverlayPermission(context) }) { StatusChip(overlay, s) }
    SettingsRow(Icons.Outlined.Accessibility, s.accessibilityAccess, null, onClick = { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }) { StatusChip(service, s) }
    SectionLabel(s.security)
    SettingsRow(Icons.Outlined.LocationOn, s.location, s.locationHint) { SystemSwitchControl(SystemSwitch.LOCATION) }
    SystemLink(Icons.Outlined.AdminPanelSettings, s.permissionManager, s.permissionManagerHint, Settings.ACTION_PRIVACY_SETTINGS)
    SystemLink(Icons.Outlined.Security, s.security, s.securityHint, Settings.ACTION_SECURITY_SETTINGS)
}

/** Everything "Find a setting" can reach. */
@Composable
private fun settingsIndex(s: SettingsStrings): List<SettingsEntry> {
    val strings = LocalStrings.current
    val sys = SettingsCategory.SYSTEM
    return listOf(
        SettingsEntry(s.sub(SettingsSub.DISPLAY), sys, SettingsSub.DISPLAY),
        SettingsEntry(strings.nightLight, sys, SettingsSub.DISPLAY),
        SettingsEntry(s.sound, sys, SettingsSub.SOUND), SettingsEntry("Volume", sys, SettingsSub.SOUND), SettingsEntry(s.notifications, sys, SettingsSub.NOTIFICATIONS), SettingsEntry(s.power, sys, SettingsSub.POWER),
        SettingsEntry(s.sub(SettingsSub.STORAGE), sys, SettingsSub.STORAGE),
        SettingsEntry(s.sub(SettingsSub.MULTITASKING), sys, SettingsSub.MULTITASKING),
        SettingsEntry(strings.openInWindows, sys, SettingsSub.MULTITASKING),
        SettingsEntry(strings.shadeEnable, sys, SettingsSub.MULTITASKING),
        SettingsEntry(s.taskManager, sys),
        SettingsEntry(s.sub(SettingsSub.ABOUT), sys, SettingsSub.ABOUT),
        SettingsEntry("Shizuku", sys, SettingsSub.SHIZUKU),
        SettingsEntry("DPI", sys, SettingsSub.SHIZUKU),
        SettingsEntry(s.deviceSpecs, sys, SettingsSub.ABOUT),
        SettingsEntry(s.keyboard, SettingsCategory.DEVICES),
        SettingsEntry(s.cast, SettingsCategory.DEVICES), SettingsEntry(s.printers, SettingsCategory.DEVICES),
        SettingsEntry(s.wifi, SettingsCategory.NETWORK, SettingsSub.WIFI), SettingsEntry(s.bluetooth, SettingsCategory.DEVICES, SettingsSub.BLUETOOTH), SettingsEntry(s.vpn, SettingsCategory.NETWORK),
        SettingsEntry(s.airplane, SettingsCategory.NETWORK), SettingsEntry(s.mobile, SettingsCategory.NETWORK),
        SettingsEntry(s.background, SettingsCategory.PERSONALIZATION), SettingsEntry(strings.wallpaper, SettingsCategory.PERSONALIZATION),
        SettingsEntry(s.sub(SettingsSub.COLORS), SettingsCategory.PERSONALIZATION, SettingsSub.COLORS),
        SettingsEntry(strings.accentColor, SettingsCategory.PERSONALIZATION, SettingsSub.COLORS),
        SettingsEntry(strings.transparencyEffects, SettingsCategory.PERSONALIZATION, SettingsSub.COLORS),
        SettingsEntry(s.sub(SettingsSub.LOCK_SCREEN), SettingsCategory.PERSONALIZATION, SettingsSub.LOCK_SCREEN),
        SettingsEntry(s.desktopIcons, SettingsCategory.PERSONALIZATION),
        SettingsEntry(s.sub(SettingsSub.INSTALLED_APPS), SettingsCategory.APPS, SettingsSub.INSTALLED_APPS),
        SettingsEntry(s.defaultApps, SettingsCategory.APPS), SettingsEntry(strings.defaultLauncher, SettingsCategory.APPS),
        SettingsEntry(s.sub(SettingsSub.AUTOMATION), SettingsCategory.APPS, SettingsSub.AUTOMATION),
        SettingsEntry(s.sub(SettingsSub.STARTUP), SettingsCategory.APPS, SettingsSub.STARTUP),
        SettingsEntry(s.sub(SettingsSub.COMPANIONS), SettingsCategory.APPS, SettingsSub.COMPANIONS),
        SettingsEntry("Termux", SettingsCategory.APPS, SettingsSub.COMPANIONS), SettingsEntry("Winlator", SettingsCategory.APPS, SettingsSub.COMPANIONS),
        SettingsEntry(s.sub(SettingsSub.STORE), SettingsCategory.APPS, SettingsSub.STORE), SettingsEntry("GitHub token", SettingsCategory.APPS, SettingsSub.STORE),
        SettingsEntry(s.sub(SettingsSub.FOCUS), SettingsCategory.SYSTEM, SettingsSub.FOCUS),
        SettingsEntry(s.darkMode, SettingsCategory.PERSONALIZATION, SettingsSub.COLORS),
        SettingsEntry(s.yourInfo, SettingsCategory.ACCOUNTS), SettingsEntry(s.signIn, SettingsCategory.ACCOUNTS),
        SettingsEntry(s.dateTime, SettingsCategory.TIME_LANGUAGE), SettingsEntry(strings.language, SettingsCategory.TIME_LANGUAGE),
        SettingsEntry(s.typing, SettingsCategory.TIME_LANGUAGE),
        SettingsEntry(s.desktopService, SettingsCategory.ACCESSIBILITY), SettingsEntry(s.textSize, SettingsCategory.ACCESSIBILITY),
        SettingsEntry(s.notificationAccess, SettingsCategory.PRIVACY), SettingsEntry(s.usageAccess, SettingsCategory.PRIVACY),
        SettingsEntry(s.location, SettingsCategory.PRIVACY), SettingsEntry(s.security, SettingsCategory.PRIVACY),
    )
}

@Composable
private fun SearchResults(query: String, s: SettingsStrings, go: (SettingsCategory, SettingsSub?) -> Unit) {
    val index = settingsIndex(s)
    val results = remember(query, index) { searchSettings(index, query, s.category) }
    if (results.isEmpty()) Text(s.noResults, color = PageMuted, fontSize = 13.sp)
    results.forEach { e ->
        SettingsRow(
            e.category.icon, e.title,
            listOfNotNull(s.category(e.category), e.sub?.let(s.sub)).joinToString("  >  "),
            onClick = { go(e.category, e.sub) }
        )
    }
}

internal class ShizukuStrings(
    val rowHint: String, val intro: String, val status: (ShizukuShell.State) -> String, val action: (ShizukuShell.State) -> String,
    val unlocks: String, val unlockList: String,
    val freeform: String, val freeformHint: String, val apply: String, val freeformDone: String,
    val landscape: String, val landscapeHint: String,
    val densityHint: String, val densityDefault: String, val densityRoomy: String, val densityRoomiest: String,
    val battery: String, val batteryHint: String, val batteryDone: String,
)

private val EnglishShizukuStrings = ShizukuStrings(
    rowHint = "Shell access without root: real End task, CPU usage, sleep, screenshots",
    intro = "Shizuku gives the desktop the same access as a computer connected over ADB, without root. Start it once after each restart with Wireless debugging, then allow this app.",
    status = {
        when (it) {
            ShizukuShell.State.NOT_INSTALLED -> "Shizuku is not installed"
            ShizukuShell.State.NOT_RUNNING -> "Shizuku is installed but not running"
            ShizukuShell.State.NO_PERMISSION -> "Shizuku is running; this app is not allowed yet"
            ShizukuShell.State.READY -> "Connected"
        }
    },
    action = {
        when (it) {
            ShizukuShell.State.NOT_INSTALLED -> "Get Shizuku"
            ShizukuShell.State.NOT_RUNNING -> "Open Shizuku"
            ShizukuShell.State.NO_PERMISSION -> "Allow"
            ShizukuShell.State.READY -> ""
        }
    },
    unlocks = "What it turns on",
    unlockList = "Close (X), End task and Force stop really end apps\nTask Manager shows real CPU usage and every process's memory\nLock in Start turns the screen off like the power key, fingerprint keeps working\nRestart and Shut down act at once\nWin+Shift+S saves a screenshot without asking",
    freeform = "Turn on app windows (freeform)", freeformHint = "Sets enable_freeform_support and force_resizable_activities. Restart the tablet once afterwards.",
    apply = "Apply", freeformDone = "Done. Restart the tablet to finish.",
    landscape = "Keep every app in landscape", landscapeHint = "Apps that lock themselves to portrait follow the desktop instead. Resets when the tablet restarts.",
    densityHint = "A lower density fits more on screen, like a PC. Default puts it back.",
    densityDefault = "Default", densityRoomy = "Roomy", densityRoomiest = "Roomiest",
    battery = "Keep the desktop running", batteryHint = "Leaves the desktop out of battery optimization so Android does not stop it.",
    batteryDone = "The desktop is no longer battery optimized.",
)

private val IndonesianShizukuStrings = ShizukuStrings(
    rowHint = "Akses shell tanpa root: Akhiri tugas sungguhan, pemakaian CPU, tidur, tangkapan layar",
    intro = "Shizuku memberi desktop akses yang sama seperti komputer yang tersambung lewat ADB, tanpa root. Jalankan sekali setiap habis restart lewat Debugging nirkabel, lalu izinkan aplikasi ini.",
    status = {
        when (it) {
            ShizukuShell.State.NOT_INSTALLED -> "Shizuku belum terpasang"
            ShizukuShell.State.NOT_RUNNING -> "Shizuku terpasang tapi belum berjalan"
            ShizukuShell.State.NO_PERMISSION -> "Shizuku berjalan; aplikasi ini belum diizinkan"
            ShizukuShell.State.READY -> "Tersambung"
        }
    },
    action = {
        when (it) {
            ShizukuShell.State.NOT_INSTALLED -> "Unduh Shizuku"
            ShizukuShell.State.NOT_RUNNING -> "Buka Shizuku"
            ShizukuShell.State.NO_PERMISSION -> "Izinkan"
            ShizukuShell.State.READY -> ""
        }
    },
    unlocks = "Yang diaktifkan",
    unlockList = "Tombol tutup (X), Akhiri tugas dan Paksa berhenti benar-benar mematikan aplikasi\nTask Manager menampilkan pemakaian CPU asli dan memori setiap proses\nKunci di Start mematikan layar seperti tombol power, sidik jari tetap berfungsi\nMulai ulang dan Matikan langsung dijalankan\nWin+Shift+S menyimpan tangkapan layar tanpa bertanya",
    freeform = "Aktifkan jendela aplikasi (freeform)", freeformHint = "Mengatur enable_freeform_support dan force_resizable_activities. Restart tablet sekali setelahnya.",
    apply = "Terapkan", freeformDone = "Selesai. Restart tablet untuk menuntaskan.",
    landscape = "Paksa semua aplikasi landscape", landscapeHint = "Aplikasi yang terkunci potret ikut orientasi desktop. Kembali normal setelah tablet restart.",
    densityHint = "Kepadatan lebih rendah memuat lebih banyak di layar, seperti PC. Default mengembalikannya.",
    densityDefault = "Default", densityRoomy = "Lega", densityRoomiest = "Paling lega",
    battery = "Biarkan desktop tetap berjalan", batteryHint = "Mengecualikan desktop dari optimasi baterai agar Android tidak menghentikannya.",
    batteryDone = "Desktop tidak lagi dioptimasi baterai.",
)

@Composable
internal fun shizukuStrings(): ShizukuStrings =
    if (LocalStrings.current === IndonesianStrings) IndonesianShizukuStrings else EnglishShizukuStrings

/** "wm density" prints the panel's own density, and the override when one is set. */
internal fun parsePhysicalDensity(output: String): Int? =
    Regex("""Physical density: (\d+)""").find(output)?.groupValues?.get(1)?.toIntOrNull()

@Composable
private fun ShizukuPage() {
    val t = shizukuStrings()
    val s = settingsStrings()
    val context = LocalContext.current
    val state by ShizukuShell.state.collectAsState()
    val ready = state == ShizukuShell.State.READY
    LaunchedEffect(Unit) { ShizukuShell.refresh() }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(6.dp)).background(SettingsCardColor)
            .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp)).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.DeveloperMode, contentDescription = null,
            tint = if (ready) Color(0xFF6CCB5F) else Color(0xFFFFB454), modifier = Modifier.size(34.dp)
        )
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 12.dp)) {
            Text(t.status(state), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(t.intro, color = PageMuted, fontSize = 11.sp)
        }
        if (!ready) GuideButton(t.action(state), primary = true, tag = "shizuku_action") { ShizukuShell.requestAccess(context) }
    }
    SectionLabel(t.unlocks)
    SettingsCard {
        t.unlockList.lines().forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = if (ready) Color(0xFF6CCB5F) else PageMuted, modifier = Modifier.size(14.dp))
                Text(line, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
    if (!ready) return
    val toast = { text: String -> android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show() }
    SectionLabel(s.sub(SettingsSub.MULTITASKING))
    SettingsRow(Icons.Outlined.Fullscreen, t.freeform, t.freeformHint) {
        GuideButton(t.apply, primary = false, tag = "shizuku_freeform") {
            ShizukuShell.launch(
                "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1; " +
                    "settings put global enable_non_resizable_multi_window 1"
            ) { toast(t.freeformDone) }
        }
    }
    var landscape by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        landscape = ShizukuShell.run("wm get-ignore-orientation-request")?.contains("true") == true
    }
    SettingsRow(Icons.Outlined.ScreenRotation, t.landscape, t.landscapeHint) {
        androidx.compose.material3.Switch(
            checked = landscape,
            onCheckedChange = { on ->
                landscape = on
                ShizukuShell.launch("wm set-ignore-orientation-request $on")
            },
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone),
            modifier = Modifier.testTag("shizuku_landscape")
        )
    }
    SectionLabel(s.power)
    SettingsRow(Icons.Outlined.BatterySaver, t.battery, t.batteryHint) {
        GuideButton(t.apply, primary = false, tag = "shizuku_battery") {
            ShizukuShell.launch("dumpsys deviceidle whitelist +${context.packageName}") { toast(t.batteryDone) }
        }
    }
}

/** Sets the name other devices see: Android's device name with Shizuku, and the Bluetooth name where allowed. */
@android.annotation.SuppressLint("MissingPermission") // BLUETOOTH_CONNECT is checked before
private fun renameDevice(context: Context, name: String) {
    if (ShizukuShell.state.value == ShizukuShell.State.READY) {
        ShizukuShell.launch("settings put global device_name ${shellArg(name)}")
    } else {
        android.widget.Toast.makeText(
            context,
            if (context.resources.configuration.locales[0].language in setOf("in", "id")) "Mengganti nama perangkat butuh Shizuku" else "Renaming the device needs Shizuku",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }
    if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    ) runCatching { context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.name = name }
}

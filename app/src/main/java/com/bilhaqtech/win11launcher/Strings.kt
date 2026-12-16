package com.bilhaqtech.win11launcher

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Languages the launcher UI can be shown in. */
enum class AppLanguage(val nativeName: String) {
    ENGLISH("English"),
    INDONESIAN("Bahasa Indonesia");

    companion object {
        /** First launch follows the device language: Indonesian for "in"/"id", English otherwise. */
        fun fromSystem(locale: Locale = Locale.getDefault()): AppLanguage =
            if (locale.language == "in" || locale.language == "id") INDONESIAN else ENGLISH
    }
}

/**
 * Every user-visible text of the launcher. Kept in code (instead of strings.xml) so the
 * language can be switched instantly inside the app, independent of the system language.
 */
data class Strings(
    // Desktop items
    val thisPc: String,
    val recycleBin: String,
    val readmeFileName: String,
    val readmeContent: String,
    val newTextFilePrefix: String,
    val newTextFileContent: String,
    // Toasts
    val savedToast: (String) -> String,
    val movedToRecycleBinToast: (String) -> String,
    val recycleBinEmptiedToast: String,
    val filesRestoredToast: String,
    val fileAddedToast: (String) -> String,
    val desktopRefreshedToast: String,
    // Taskbar / window titles
    val search: String,
    val calculator: String,
    val settings: String,
    val notepad: String,
    val close: String,
    val minimize: String,
    val maximize: String,
    val restore: String,
    // This PC
    val tabHardware: String,
    val tabDrives: String,
    val tabFolders: String,
    val deviceSpecs: String,
    val deviceName: String,
    val model: String,
    val processor: String,
    val installedRam: String,
    val systemType: String,
    val systemTypeValue: (bits: String, arch: String) -> String,
    val version: String,
    val build: String,
    val apiLevel: (Int) -> String,
    val uptime: String,
    val uptimeValue: (hours: Long, minutes: Long) -> String,
    val manufacturer: String,
    val devicesAndDrives: String,
    val localDisk: String,
    val diskFree: (free: String, total: String) -> String,
    val systemFolders: String,
    val folderDocuments: String,
    val folderDownloads: String,
    val folderPictures: String,
    val folderSystem: String,
    // Recycle bin
    val empty: String,
    val restoreAll: String,
    val folderEmpty: String,
    // Notepad
    val menuFile: String,
    val menuEdit: String,
    val menuView: String,
    val save: String,
    val deleteFromDesktop: String,
    val startTyping: String,
    // Calculator
    val error: String,
    // Settings window
    val personalization: String,
    val language: String,
    val aboutSystem: String,
    val productVersion: String,
    val developer: String,
    val framework: String,
    // Start menu
    val searchPlaceholder: String,
    val pinned: String,
    val allApps: String,
    val browser: String,
    val terminal: String,
    val user: String,
    // Quick settings
    val nightLight: String,
    val wallpaper: String,
    val iconSizeTitle: String,
    val small: String,
    val medium: String,
    val large: String,
    // Context menu
    val refresh: String,
    val newTextDocument: String,
    val chooseWallpaper: String,
    val iconSizeMenu: String,
    val wallpaperBloomDark: String,
    val wallpaperBloomLight: String,
    val wallpaperAuraPurple: String,
    val wallpaperEmerald: String,
    // Shutdown
    val shuttingDown: String,
    val signingOut: String,
    // Launcher / Start menu
    val fileExplorer: String,
    val bestMatch: String,
    val noResults: (String) -> String,
    val allAppsTitle: String,
    val back: String,
    val unpinFromTaskbar: String,
    val appInfo: String,
    val uninstall: String,
    val lock: String,
    val signOut: String,
    val restart: String,
    val shutDown: String,
    val defaultLauncher: String,
    val defaultLauncherHint: String,
    val setAsDefaultLauncher: String,
    val appCouldNotOpen: (String) -> String,
    val open: String,
    val delete: String,
    // Notification center & quick settings
    val notifications: String,
    val clearAll: String,
    val noNotifications: String,
    val notificationAccessHint: String,
    val restrictedSettingsHint: String,
    val allow: String,
    val wifi: String,
    val connected: String,
    val showHiddenIcons: String,
    val runningApps: String,
    val noRunningApps: String,
    val usageAccessHint: String,
    val mobileData: String,
    val noInternet: String,
    val volume: String,
    val brightness: String,
    val battery: String,
    val bluetooth: String,
    val airplaneMode: String,
    val flashlight: String,
    val doNotDisturb: String,
    val rotationLock: String,
    val allowBrightnessHint: String,
    val timeAgo: (Long) -> String,
    // Lock screen & power
    val signIn: String,
    val lockHint: String,
    val lockScreenServiceTitle: String,
    val lockScreenTitle: String,
    val lockScreenEnable: String,
    val lockScreenHint: String,
    val overlayHint: String,
    val previewLockScreen: String,
    val powerButtonTitle: String,
    val shadeTitle: String,
    val taskView: String,
    val noOpenWindows: String,
    val recentsEnable: String,
    val recentsHint: String,
    val shadeEnable: String,
    val shadeHint: String,
    val powerButtonHint: String,
    val powerButtonEnable: String,
    val enabled: String,
    val appWindowsTitle: String,
    val openInWindows: String,
    val openInWindowsHint: String,
    val freeformStatus: String,
    val freeformSteps: String,
    val developerOptions: String,
    val titleBarsStatus: String,
    val titleBarsHint: String,
    val testWindow: String,
    val notActive: String,
    val closeWindow: String,
    val powerNeedsAccessibility: String,
)

val EnglishStrings = Strings(
    thisPc = "This PC",
    recycleBin = "Recycle Bin",
    readmeFileName = "ReadMe.txt",
    readmeContent = """
        Welcome to Windows 11 Desktop by Bilhaqtech!

        This launcher runs fully offline and is built with Jetpack Compose.

        FEATURES:
        1. This PC
           - Double-tap to open.
           - Shows your device's real model, chipset, RAM, storage and Android version.

        2. Notepad
           - Open and edit text files, then use "File > Save" to keep your changes.
           - Long-press the desktop and choose "New text document" to create a file.
           - Your files are kept even after closing the app.

        3. Recycle Bin
           - Deleting a file from Notepad's File menu moves it here.
           - "Empty" deletes everything; "Restore all" puts the files back on the desktop.

        4. Calculator
           - On the taskbar and in the Start menu. Follows normal math order (× and ÷ before + and −).

        5. Quick Settings
           - Tap the clock and battery at the bottom right.
           - Night Light, screen dimming, wallpaper and icon size.

        6. Language
           - Open Settings from the Start menu ("Personalize") to switch between English and Bahasa Indonesia.

        7. Shut down
           - Open Start and tap the power button to close the app.
    """.trimIndent(),
    newTextFilePrefix = "New_Text",
    newTextFileContent = "Start typing...",
    savedToast = { "$it saved." },
    movedToRecycleBinToast = { "$it moved to the Recycle Bin." },
    recycleBinEmptiedToast = "Recycle Bin emptied.",
    filesRestoredToast = "Files restored to the desktop.",
    fileAddedToast = { "\"$it\" added to the desktop." },
    desktopRefreshedToast = "Desktop refreshed.",
    search = "Search",
    calculator = "Calculator",
    settings = "Settings",
    notepad = "Notepad",
    close = "Close",
    minimize = "Minimize",
    maximize = "Maximize",
    restore = "Restore down",
    tabHardware = "Hardware",
    tabDrives = "Drives",
    tabFolders = "Folders",
    deviceSpecs = "Device specifications",
    deviceName = "Device name",
    model = "Model",
    processor = "Processor",
    installedRam = "Installed RAM",
    systemType = "System type",
    systemTypeValue = { bits, arch -> "$bits-bit operating system, $arch-based" },
    version = "Edition",
    build = "Build",
    apiLevel = { "API level: $it" },
    uptime = "Uptime",
    uptimeValue = { h, m -> "$h h $m min" },
    manufacturer = "Manufacturer",
    devicesAndDrives = "Devices and drives",
    localDisk = "Local Disk (C:)",
    diskFree = { free, total -> "$free GB free of $total GB" },
    systemFolders = "System folders",
    folderDocuments = "Documents",
    folderDownloads = "Downloads",
    folderPictures = "Pictures",
    folderSystem = "System",
    empty = "Empty",
    restoreAll = "Restore all",
    folderEmpty = "This folder is empty",
    menuFile = "File",
    menuEdit = "Edit",
    menuView = "View",
    save = "Save",
    deleteFromDesktop = "Delete from desktop",
    startTyping = "Start typing here...",
    error = "Error",
    personalization = "Personalization",
    language = "Language",
    aboutSystem = "About",
    productVersion = "Product version",
    developer = "Developer",
    framework = "Framework",
    searchPlaceholder = "Search for apps, settings and documents...",
    pinned = "Pinned",
    allApps = "All apps  >",
    browser = "Portal",
    terminal = "Terminal",
    user = "User",
    nightLight = "Night light",
    wallpaper = "Wallpaper",
    iconSizeTitle = "Icon size",
    small = "Small",
    medium = "Medium",
    large = "Large",
    refresh = "Refresh",
    newTextDocument = "New text document",
    chooseWallpaper = "Choose wallpaper",
    iconSizeMenu = "Icon size",
    wallpaperBloomDark = "Bloom Dark",
    wallpaperBloomLight = "Bloom Light",
    wallpaperAuraPurple = "Aura Purple",
    wallpaperEmerald = "Emerald Green",
    shuttingDown = "Shutting down",
    signingOut = "Signing out...",
    fileExplorer = "File Explorer",
    bestMatch = "Best match",
    noResults = { "No results for \"$it\"" },
    allAppsTitle = "All apps",
    back = "< Back",
    unpinFromTaskbar = "Unpin from taskbar",
    appInfo = "App info",
    uninstall = "Uninstall",
    lock = "Lock",
    signOut = "Sign out",
    restart = "Restart",
    shutDown = "Shut down",
    defaultLauncher = "Home screen",
    defaultLauncherHint = "Make this desktop your home screen: the Home button then always brings you back here.",
    setAsDefaultLauncher = "Set as default home app",
    appCouldNotOpen = { "$it could not be opened." },
    open = "Open",
    delete = "Delete",
    notifications = "Notifications",
    clearAll = "Clear all",
    noNotifications = "No new notifications",
    notificationAccessHint = "Allow notification access so your phone's notifications appear here.",
    restrictedSettingsHint = "Switch greyed out? Android 13+: open App info › ⋮ › Allow restricted settings, then try again.",
    allow = "Allow",
    wifi = "Wi-Fi",
    connected = "Connected",
    showHiddenIcons = "Show hidden icons",
    runningApps = "Recently running apps",
    noRunningApps = "No other apps running right now.",
    usageAccessHint = "Allow usage access so apps running in the background show up here.",
    mobileData = "Mobile data",
    noInternet = "No internet",
    volume = "Volume",
    brightness = "Brightness",
    battery = "Battery",
    bluetooth = "Bluetooth",
    airplaneMode = "Airplane mode",
    flashlight = "Flashlight",
    doNotDisturb = "Do not disturb",
    rotationLock = "Rotation lock",
    allowBrightnessHint = "Tap to allow changing system brightness",
    timeAgo = { relativeTime(it, "now", "min", "h") },
    signIn = "Sign in",
    lockHint = "Swipe up or tap to unlock",
    lockScreenServiceTitle = "Windows lock screen is active",
    lockScreenTitle = "Lock screen",
    lockScreenEnable = "Windows 11 lock screen",
    lockScreenHint = "Shown every time the screen turns on. Your Android PIN / fingerprint is still asked when you sign in.",
    overlayHint = "Allow \"Display over other apps\" so the lock screen can appear on wake-up.",
    previewLockScreen = "Preview the lock screen",
    powerButtonTitle = "Power button",
    shadeTitle = "Notifications and Task View",
    taskView = "Task View",
    noOpenWindows = "No open windows",
    recentsEnable = "Use Task View instead of Android's Recents",
    recentsHint = "On the desktop, swiping up and holding (or the Recents button) shows Task View. In full-screen apps Android's Recents still works.",
    shadeEnable = "Use the Windows notification center",
    shadeHint = "On the desktop, swiping down from the top opens the Windows 11 notification center instead of Android's panel. Needs the accessibility service below. In full-screen apps Android's panel still works.",
    powerButtonHint = "Lets Start › Power lock the device, restart and shut down. Uses the same accessibility service as the app title bars.",
    powerButtonEnable = "Turn on \"Windows 11 Desktop\" in Accessibility",
    enabled = "Enabled",
    appWindowsTitle = "App windows",
    openInWindows = "Open apps in windows",
    openInWindowsHint = "Android apps open as resizable windows with a Windows 11 title bar. In full screen the title bar hides: move the mouse to the top edge or swipe down from it to show it.",
    freeformStatus = "Freeform windows (Android)",
    freeformSteps = "Open Developer options, turn on \"Enable freeform windows\" and \"Force activities to be resizable\", then restart the tablet.",
    developerOptions = "Developer options",
    titleBarsStatus = "Windows 11 title bars",
    titleBarsHint = "Turn on \"Windows 11 Desktop\" in Accessibility so every app window gets minimize, maximize and close buttons.",
    testWindow = "Test: open Settings in a window",
    notActive = "Not active",
    closeWindow = "Close window",
    powerNeedsAccessibility = "Turn on the power button in Settings first.",
)

val IndonesianStrings = Strings(
    thisPc = "PC Ini",
    recycleBin = "Tempat Sampah",
    readmeFileName = "BacaSaya.txt",
    readmeContent = """
        Selamat datang di Desktop Windows 11 buatan Bilhaqtech!

        Launcher ini berjalan sepenuhnya offline dan dibuat dengan Jetpack Compose.

        FITUR:
        1. PC Ini
           - Ketuk dua kali untuk membuka.
           - Menampilkan model, chipset, RAM, penyimpanan, dan versi Android asli perangkat Anda.

        2. Notepad
           - Buka dan edit file teks, lalu pilih "File > Simpan" untuk menyimpan perubahan.
           - Tekan lama desktop dan pilih "Dokumen teks baru" untuk membuat file.
           - File Anda tetap tersimpan walaupun aplikasi ditutup.

        3. Tempat Sampah
           - File yang dihapus lewat menu File di Notepad dipindahkan ke sini.
           - "Kosongkan" menghapus semuanya; "Pulihkan semua" mengembalikan file ke desktop.

        4. Kalkulator
           - Ada di taskbar dan menu Start. Mengikuti urutan hitung yang benar (× dan ÷ sebelum + dan −).

        5. Pengaturan Cepat
           - Ketuk jam dan baterai di kanan bawah.
           - Lampu Malam, peredup layar, wallpaper, dan ukuran ikon.

        6. Bahasa
           - Buka Pengaturan dari menu Start ("Personalisasi") untuk mengganti antara English dan Bahasa Indonesia.

        7. Matikan
           - Buka Start dan ketuk tombol daya untuk menutup aplikasi.
    """.trimIndent(),
    newTextFilePrefix = "Teks_Baru",
    newTextFileContent = "Mulai mengetik...",
    savedToast = { "$it disimpan." },
    movedToRecycleBinToast = { "$it dipindahkan ke Tempat Sampah." },
    recycleBinEmptiedToast = "Tempat Sampah dikosongkan.",
    filesRestoredToast = "File dikembalikan ke desktop.",
    fileAddedToast = { "\"$it\" ditambahkan ke desktop." },
    desktopRefreshedToast = "Desktop disegarkan.",
    search = "Cari",
    calculator = "Kalkulator",
    settings = "Pengaturan",
    notepad = "Notepad",
    close = "Tutup",
    minimize = "Perkecil",
    maximize = "Perbesar",
    restore = "Kembalikan ukuran",
    tabHardware = "Perangkat Keras",
    tabDrives = "Drive",
    tabFolders = "Folder",
    deviceSpecs = "Spesifikasi perangkat",
    deviceName = "Nama perangkat",
    model = "Model",
    processor = "Prosesor",
    installedRam = "RAM terpasang",
    systemType = "Tipe sistem",
    systemTypeValue = { bits, arch -> "Sistem operasi $bits-bit, berbasis $arch" },
    version = "Edisi",
    build = "Build",
    apiLevel = { "Level API: $it" },
    uptime = "Waktu aktif",
    uptimeValue = { h, m -> "$h jam $m menit" },
    manufacturer = "Produsen",
    devicesAndDrives = "Perangkat dan drive",
    localDisk = "Disk Lokal (C:)",
    diskFree = { free, total -> "$free GB kosong dari $total GB" },
    systemFolders = "Folder sistem",
    folderDocuments = "Dokumen",
    folderDownloads = "Unduhan",
    folderPictures = "Gambar",
    folderSystem = "Sistem",
    empty = "Kosongkan",
    restoreAll = "Pulihkan semua",
    folderEmpty = "Folder ini kosong",
    menuFile = "File",
    menuEdit = "Edit",
    menuView = "Tampilan",
    save = "Simpan",
    deleteFromDesktop = "Hapus dari desktop",
    startTyping = "Mulai mengetik di sini...",
    error = "Galat",
    personalization = "Personalisasi",
    language = "Bahasa",
    aboutSystem = "Tentang",
    productVersion = "Versi produk",
    developer = "Pengembang",
    framework = "Kerangka kerja",
    searchPlaceholder = "Cari aplikasi, pengaturan, dan dokumen...",
    pinned = "Disematkan",
    allApps = "Semua aplikasi >",
    browser = "Portal",
    terminal = "Terminal",
    user = "Pengguna",
    nightLight = "Lampu malam",
    wallpaper = "Wallpaper",
    iconSizeTitle = "Ukuran ikon",
    small = "Kecil",
    medium = "Sedang",
    large = "Besar",
    refresh = "Segarkan",
    newTextDocument = "Dokumen teks baru",
    chooseWallpaper = "Pilih wallpaper",
    iconSizeMenu = "Ukuran ikon",
    wallpaperBloomDark = "Bloom Gelap",
    wallpaperBloomLight = "Bloom Terang",
    wallpaperAuraPurple = "Aura Ungu",
    wallpaperEmerald = "Hijau Zamrud",
    shuttingDown = "Mematikan",
    signingOut = "Keluar dari sesi...",
    fileExplorer = "File Explorer",
    bestMatch = "Paling cocok",
    noResults = { "Tidak ada hasil untuk \"$it\"" },
    allAppsTitle = "Semua aplikasi",
    back = "< Kembali",
    unpinFromTaskbar = "Lepas dari taskbar",
    appInfo = "Info aplikasi",
    uninstall = "Copot pemasangan",
    lock = "Kunci",
    signOut = "Keluar",
    restart = "Mulai ulang",
    shutDown = "Matikan",
    defaultLauncher = "Layar utama",
    defaultLauncherHint = "Jadikan desktop ini layar utama: tombol Home akan selalu kembali ke sini.",
    setAsDefaultLauncher = "Jadikan aplikasi layar utama default",
    appCouldNotOpen = { "$it tidak dapat dibuka." },
    open = "Buka",
    delete = "Hapus",
    notifications = "Notifikasi",
    clearAll = "Hapus semua",
    noNotifications = "Tidak ada notifikasi baru",
    notificationAccessHint = "Izinkan akses notifikasi agar notifikasi HP Anda tampil di sini.",
    restrictedSettingsHint = "Tombol tidak bisa diaktifkan? Android 13+: buka Info aplikasi › ⋮ › Izinkan setelan terbatas, lalu coba lagi.",
    allow = "Izinkan",
    wifi = "Wi-Fi",
    connected = "Terhubung",
    showHiddenIcons = "Tampilkan ikon tersembunyi",
    runningApps = "Aplikasi yang baru berjalan",
    noRunningApps = "Tidak ada aplikasi lain yang berjalan.",
    usageAccessHint = "Izinkan akses penggunaan agar aplikasi yang berjalan di latar belakang tampil di sini.",
    mobileData = "Data seluler",
    noInternet = "Tidak ada internet",
    volume = "Volume",
    brightness = "Kecerahan",
    battery = "Baterai",
    bluetooth = "Bluetooth",
    airplaneMode = "Mode pesawat",
    flashlight = "Senter",
    doNotDisturb = "Jangan ganggu",
    rotationLock = "Kunci rotasi",
    allowBrightnessHint = "Ketuk untuk mengizinkan pengaturan kecerahan sistem",
    timeAgo = { relativeTime(it, "baru saja", "mnt", "j") },
    signIn = "Masuk",
    lockHint = "Geser ke atas atau ketuk untuk membuka",
    lockScreenServiceTitle = "Layar kunci Windows aktif",
    lockScreenTitle = "Layar kunci",
    lockScreenEnable = "Layar kunci Windows 11",
    lockScreenHint = "Tampil setiap kali layar dinyalakan. PIN / sidik jari Android tetap diminta saat Anda masuk.",
    overlayHint = "Izinkan \"Tampilkan di atas aplikasi lain\" agar layar kunci muncul saat layar menyala.",
    previewLockScreen = "Pratinjau layar kunci",
    powerButtonTitle = "Tombol daya",
    shadeTitle = "Notifikasi dan Tampilan Tugas",
    taskView = "Tampilan Tugas",
    noOpenWindows = "Tidak ada jendela yang terbuka",
    recentsEnable = "Pakai Tampilan Tugas, bukan Terbaru Android",
    recentsHint = "Di desktop, geser ke atas lalu tahan (atau tombol Terbaru) membuka Tampilan Tugas. Di aplikasi layar penuh, layar Terbaru Android tetap berfungsi.",
    shadeEnable = "Pakai pusat notifikasi Windows",
    shadeHint = "Di desktop, geser dari atas ke bawah membuka pusat notifikasi Windows 11, bukan panel Android. Butuh layanan aksesibilitas di bawah. Di aplikasi layar penuh, panel Android tetap berfungsi.",
    powerButtonHint = "Membuat Start › Daya bisa mengunci, memulai ulang, dan mematikan perangkat. Memakai layanan aksesibilitas yang sama dengan title bar aplikasi.",
    powerButtonEnable = "Aktifkan \"Desktop Windows 11\" di Aksesibilitas",
    enabled = "Aktif",
    appWindowsTitle = "Jendela aplikasi",
    openInWindows = "Buka aplikasi dalam jendela",
    openInWindowsHint = "Aplikasi Android terbuka sebagai jendela yang bisa diubah ukurannya, dengan title bar Windows 11. Saat layar penuh, title bar disembunyikan: arahkan mouse ke tepi atas atau swipe ke bawah dari tepi atas untuk memunculkannya.",
    freeformStatus = "Jendela bentuk bebas (Android)",
    freeformSteps = "Buka Opsi pengembang, aktifkan \"Aktifkan jendela bentuk bebas\" dan \"Paksa aktivitas agar dapat diubah ukurannya\", lalu mulai ulang tablet.",
    developerOptions = "Opsi pengembang",
    titleBarsStatus = "Title bar Windows 11",
    titleBarsHint = "Aktifkan \"Desktop Windows 11\" di Aksesibilitas agar setiap jendela aplikasi punya tombol minimize, maximize, dan close.",
    testWindow = "Uji: buka Setelan dalam jendela",
    notActive = "Belum aktif",
    closeWindow = "Tutup jendela",
    powerNeedsAccessibility = "Aktifkan tombol daya di Pengaturan terlebih dahulu.",
)

fun stringsFor(language: AppLanguage): Strings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.INDONESIAN -> IndonesianStrings
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }

/** Short relative time like Windows notifications: "now", "5 min", "2 h", then the clock time. */
fun relativeTime(time: Long, now: String, minutes: String, hours: String, current: Long = System.currentTimeMillis()): String {
    val diffMin = (current - time) / 60_000
    return when {
        diffMin < 1 -> now
        diffMin < 60 -> "$diffMin $minutes"
        diffMin < 24 * 60 -> "${diffMin / 60} $hours"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(time))
    }
}

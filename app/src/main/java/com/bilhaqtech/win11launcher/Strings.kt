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
    val localDisk: String,
    val diskFree: (free: String, total: String) -> String,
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
    val undo: String,
    val cut: String,
    val copy: String,
    val paste: String,
    val selectAll: String,
    val timeDate: String,
    val zoomIn: String,
    val zoomOut: String,
    val restoreZoom: String,
    val wordWrap: String,
    val statusBar: String,
    val lineColumn: (Int, Int) -> String,
    val characters: (Int) -> String,
    val saveChangesTo: (String) -> String,
    val dontSave: String,
    val cancel: String,
    val homeBannerTitle: String,
    val homeBannerBody: String,
    val homeBannerSteps: String,
    val setDefault: String,
    val later: String,
    val restrictedTitle: String,
    val restrictedBody: String,
    val restrictedSteps: List<String>,
    val openAppInfo: String,
    val continueLabel: String,
    val crashTitle: String,
    val crashHint: String,
    val copyReport: String,
    val dismiss: String,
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
    val nightLightStrength: String,
    val nightLightCoverage: String,
    val nightLightWholeScreen: String,
    val nightLightDesktopOnly: String,
    val nightLightHowTo: String,
    val allowOverlay: String,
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

        A Windows 11 style home screen for Android tablets.

        DESKTOP
        - Long-press (or right-click) the desktop for a new text document, wallpaper and icon size.
        - Double-tap an icon to open it.
        - Back goes to the previous page in Portal and minimizes other windows. It never closes them.

        START AND TASKBAR
        - Start lists your Android apps; pin them to Start or the taskbar.
        - Task View (next to Search) shows open windows and running apps.
        - Swipe down from the top for notifications and Quick Settings.

        NOTEPAD
        - Edit, View and status bar work like on Windows. Ctrl+S saves, Ctrl+Z undoes.
        - A dot before the file name means unsaved changes; closing asks before discarding them.

        FILE EXPLORER (THIS PC)
        - Browse the tablet's folders; create, rename, delete, cut, copy and paste files.
        - Double-tap a file to open it in its app. Long-press or right-click for more.
        - Asks once for "All files access".

        KEYBOARD SHORTCUTS
        - Win: Start. Win+S: search. Win+D: show desktop. Win+E: File Explorer.
        - Win+Tab or Alt+Tab: Task View. Win+A or Win+N: quick settings and notifications.
        - Win+I: Settings. Win+R: Terminal. Win+L: lock. Alt+F4: close the window.
        - In other apps too once the title bar service (accessibility) is on.

        PORTAL
        - The built-in web browser: tabs, groups, profiles, Google sign-in and sync, translate, Task Manager.

        TERMINAL
        - Run Android shell commands, like PowerShell or CMD.

        LANGUAGE
        - Settings > Personalization switches between English and Bahasa Indonesia.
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
    localDisk = "Local Disk (C:)",
    diskFree = { free, total -> "$free GB free of $total GB" },
    empty = "Empty",
    restoreAll = "Restore all",
    folderEmpty = "This folder is empty",
    menuFile = "File",
    menuEdit = "Edit",
    menuView = "View",
    save = "Save",
    deleteFromDesktop = "Delete from desktop",
    startTyping = "Start typing here...",
    undo = "Undo",
    cut = "Cut",
    copy = "Copy",
    paste = "Paste",
    selectAll = "Select all",
    timeDate = "Time/Date",
    zoomIn = "Zoom in",
    zoomOut = "Zoom out",
    restoreZoom = "Restore default zoom",
    wordWrap = "Word wrap",
    statusBar = "Status bar",
    lineColumn = { l, c -> "Ln $l, Col $c" },
    characters = { "$it characters" },
    saveChangesTo = { "Do you want to save changes to $it?" },
    dontSave = "Don't save",
    cancel = "Cancel",
    homeBannerTitle = "Make Windows 11 Desktop your home screen",
    homeBannerBody = "The Home button still opens the tablet's original launcher, so you keep landing there. Set this desktop as the default home app to always come back here.",
    homeBannerSteps = "No choice appears? Open Settings, then Apps, Default apps, Home app, and pick Windows 11 Desktop.",
    setDefault = "Set as default",
    later = "Later",
    restrictedTitle = "Allow restricted settings first",
    restrictedBody = "Android 13 locks this switch for apps installed from an APK file. Unlock it once:",
    restrictedSteps = listOf(
        "Tap Open app info below.",
        "Tap the three-dot menu at the top right, then Allow restricted settings, and confirm with your PIN.",
        "Come back here, tap Continue and turn the switch on.",
    ),
    openAppInfo = "Open app info",
    continueLabel = "Continue",
    crashTitle = "The desktop closed because of an error",
    crashHint = "Copy the report and send it to the developer so it can be fixed.",
    copyReport = "Copy report",
    dismiss = "Dismiss",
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
    nightLightStrength = "Strength",
    nightLightCoverage = "Covers",
    nightLightWholeScreen = "Whole screen",
    nightLightDesktopOnly = "Desktop only",
    nightLightHowTo = "To warm other apps too, allow \"Display over other apps\" or turn on the title bar service.",
    allowOverlay = "Allow",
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
    restrictedSettingsHint = "Switch greyed out? Android 13 locks it for apps installed from an APK. Tap Allow for the steps.",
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

        Layar utama bergaya Windows 11 untuk tablet Android.

        DESKTOP
        - Tekan lama (atau klik kanan) desktop untuk dokumen teks baru, wallpaper, dan ukuran ikon.
        - Ketuk dua kali ikon untuk membukanya.
        - Tombol Kembali membuka halaman sebelumnya di Portal dan meminimalkan jendela lain. Jendela tidak pernah ditutup.

        START DAN TASKBAR
        - Start berisi aplikasi Android Anda; sematkan ke Start atau taskbar.
        - Tampilan Tugas (di sebelah Cari) menampilkan jendela terbuka dan aplikasi yang berjalan.
        - Usap ke bawah dari atas untuk notifikasi dan Pengaturan Cepat.

        NOTEPAD
        - Menu Edit, Tampilan, dan bilah status berfungsi seperti di Windows. Ctrl+S menyimpan, Ctrl+Z membatalkan.
        - Titik sebelum nama file berarti ada perubahan yang belum disimpan; saat ditutup akan ditanya dulu.

        FILE EXPLORER (PC INI)
        - Jelajahi folder tablet; buat, ganti nama, hapus, potong, salin, dan tempel file.
        - Ketuk dua kali file untuk membukanya di aplikasinya. Tekan lama atau klik kanan untuk menu lain.
        - Meminta "Akses semua file" sekali.

        SHORTCUT KEYBOARD
        - Win: Start. Win+S: cari. Win+D: tampilkan desktop. Win+E: File Explorer.
        - Win+Tab atau Alt+Tab: Tampilan Tugas. Win+A atau Win+N: pengaturan cepat dan notifikasi.
        - Win+I: Pengaturan. Win+R: Terminal. Win+L: kunci. Alt+F4: tutup jendela.
        - Juga di aplikasi lain setelah layanan title bar (aksesibilitas) aktif.

        PORTAL
        - Browser bawaan: tab, grup, profil, masuk dan sinkron Google, terjemahan, Pengelola Tugas.

        TERMINAL
        - Jalankan perintah shell Android, seperti PowerShell atau CMD.

        BAHASA
        - Pengaturan > Personalisasi untuk mengganti antara English dan Bahasa Indonesia.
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
    localDisk = "Disk Lokal (C:)",
    diskFree = { free, total -> "$free GB kosong dari $total GB" },
    empty = "Kosongkan",
    restoreAll = "Pulihkan semua",
    folderEmpty = "Folder ini kosong",
    menuFile = "File",
    menuEdit = "Edit",
    menuView = "Tampilan",
    save = "Simpan",
    deleteFromDesktop = "Hapus dari desktop",
    startTyping = "Mulai mengetik di sini...",
    undo = "Batalkan",
    cut = "Potong",
    copy = "Salin",
    paste = "Tempel",
    selectAll = "Pilih semua",
    timeDate = "Waktu/Tanggal",
    zoomIn = "Perbesar",
    zoomOut = "Perkecil",
    restoreZoom = "Kembalikan zoom bawaan",
    wordWrap = "Bungkus kata",
    statusBar = "Bilah status",
    lineColumn = { l, c -> "Brs $l, Kol $c" },
    characters = { "$it karakter" },
    saveChangesTo = { "Simpan perubahan pada $it?" },
    dontSave = "Jangan simpan",
    cancel = "Batal",
    homeBannerTitle = "Jadikan Desktop Windows 11 layar utama",
    homeBannerBody = "Tombol Home masih membuka launcher bawaan tablet, makanya Anda selalu kembali ke sana. Jadikan desktop ini aplikasi layar utama default agar selalu kembali ke sini.",
    homeBannerSteps = "Pilihan tidak muncul? Buka Pengaturan, lalu Aplikasi, Aplikasi default, Aplikasi layar utama, dan pilih Desktop Windows 11.",
    setDefault = "Jadikan default",
    later = "Nanti",
    restrictedTitle = "Izinkan setelan terbatas dulu",
    restrictedBody = "Android 13 mengunci tombol ini untuk aplikasi yang di-install dari file APK. Buka kuncinya sekali saja:",
    restrictedSteps = listOf(
        "Ketuk Buka info aplikasi di bawah.",
        "Ketuk menu titik tiga di kanan atas, lalu Izinkan setelan terbatas, dan konfirmasi dengan PIN.",
        "Kembali ke sini, ketuk Lanjut, lalu aktifkan tombolnya.",
    ),
    openAppInfo = "Buka info aplikasi",
    continueLabel = "Lanjut",
    crashTitle = "Desktop sempat tertutup karena error",
    crashHint = "Salin laporannya dan kirim ke pengembang agar bisa diperbaiki.",
    copyReport = "Salin laporan",
    dismiss = "Tutup",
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
    nightLightStrength = "Kekuatan",
    nightLightCoverage = "Berlaku di",
    nightLightWholeScreen = "Seluruh layar",
    nightLightDesktopOnly = "Hanya desktop",
    nightLightHowTo = "Agar aplikasi lain ikut hangat, izinkan \"Tampilkan di atas aplikasi lain\" atau aktifkan layanan title bar.",
    allowOverlay = "Izinkan",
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
    restrictedSettingsHint = "Tombol tidak bisa diaktifkan? Android 13 menguncinya untuk aplikasi dari file APK. Ketuk Izinkan untuk langkah-langkahnya.",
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

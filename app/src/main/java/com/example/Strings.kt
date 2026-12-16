package com.example

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/** Languages the simulator UI can be shown in. */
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
 * Every user-visible text of the simulator. Kept in code (instead of strings.xml) so the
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
    val personalizationHint: String,
    val language: String,
    val aboutSystem: String,
    val productVersion: String,
    val originalDesign: String,
    val framework: String,
    // Start menu
    val searchPlaceholder: String,
    val pinned: String,
    val allApps: String,
    val camera: String,
    val gallery: String,
    val calculatorShort: String,
    val personalize: String,
    val browser: String,
    val user: String,
    // Quick settings
    val quickSettings: String,
    val nightLight: String,
    val wallpaper: String,
    val dimScreen: String,
    val iconSizeTitle: String,
    val small: String,
    val medium: String,
    val large: String,
    val charging: String,
    val onBattery: String,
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
    // Native app launching
    val appUnsupported: String,
    val appNotFound: (String) -> String,
)

val EnglishStrings = Strings(
    thisPc = "This PC",
    recycleBin = "Recycle Bin",
    readmeFileName = "ReadMe.txt",
    readmeContent = """
        Welcome to the Windows 11 Desktop Simulator!

        This simulator runs fully offline and is built with Jetpack Compose.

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
    personalizationHint = "To change the wallpaper and icon size, long-press the desktop to open the desktop menu, or use Quick Settings.",
    language = "Language",
    aboutSystem = "About",
    productVersion = "Product version",
    originalDesign = "Original design",
    framework = "Framework",
    searchPlaceholder = "Search for apps, settings and documents...",
    pinned = "Pinned",
    allApps = "All apps >",
    camera = "Camera",
    gallery = "Gallery",
    calculatorShort = "Calculator",
    personalize = "Personalize",
    browser = "Browser",
    user = "User",
    quickSettings = "Quick Settings",
    nightLight = "Night light",
    wallpaper = "Wallpaper",
    dimScreen = "Dim screen",
    iconSizeTitle = "Icon size",
    small = "Small",
    medium = "Medium",
    large = "Large",
    charging = "🔌 Charging",
    onBattery = "🔋 On battery",
    refresh = "🔄 Refresh",
    newTextDocument = "📝 New text document",
    chooseWallpaper = "🎨 Choose wallpaper",
    iconSizeMenu = "📏 Icon size",
    wallpaperBloomDark = "Bloom Dark",
    wallpaperBloomLight = "Bloom Light",
    wallpaperAuraPurple = "Aura Purple",
    wallpaperEmerald = "Emerald Green",
    shuttingDown = "Shutting down",
    signingOut = "Signing out...",
    appUnsupported = "This system app is not supported.",
    appNotFound = { "The system app could not be found or opened on this device: $it" },
)

val IndonesianStrings = Strings(
    thisPc = "PC Ini",
    recycleBin = "Tempat Sampah",
    readmeFileName = "BacaSaya.txt",
    readmeContent = """
        Selamat datang di Simulator Desktop Windows 11!

        Simulator ini berjalan sepenuhnya offline dan dibuat dengan Jetpack Compose.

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
    personalizationHint = "Untuk mengganti wallpaper dan ukuran ikon, tekan lama desktop untuk membuka menu desktop, atau gunakan Pengaturan Cepat.",
    language = "Bahasa",
    aboutSystem = "Tentang",
    productVersion = "Versi produk",
    originalDesign = "Desain asli",
    framework = "Kerangka kerja",
    searchPlaceholder = "Cari aplikasi, pengaturan, dan dokumen...",
    pinned = "Disematkan",
    allApps = "Semua aplikasi >",
    camera = "Kamera",
    gallery = "Galeri",
    calculatorShort = "Kalkulator",
    personalize = "Personalisasi",
    browser = "Browser",
    user = "Pengguna",
    quickSettings = "Pengaturan Cepat",
    nightLight = "Lampu malam",
    wallpaper = "Wallpaper",
    dimScreen = "Redupkan layar",
    iconSizeTitle = "Ukuran ikon",
    small = "Kecil",
    medium = "Sedang",
    large = "Besar",
    charging = "🔌 Mengisi daya",
    onBattery = "🔋 Memakai baterai",
    refresh = "🔄 Segarkan",
    newTextDocument = "📝 Dokumen teks baru",
    chooseWallpaper = "🎨 Pilih wallpaper",
    iconSizeMenu = "📏 Ukuran ikon",
    wallpaperBloomDark = "Bloom Gelap",
    wallpaperBloomLight = "Bloom Terang",
    wallpaperAuraPurple = "Aura Ungu",
    wallpaperEmerald = "Hijau Zamrud",
    shuttingDown = "Mematikan",
    signingOut = "Keluar dari sesi...",
    appUnsupported = "Aplikasi sistem ini tidak didukung.",
    appNotFound = { "Aplikasi sistem tidak ditemukan atau tidak dapat dibuka di perangkat ini: $it" },
)

fun stringsFor(language: AppLanguage): Strings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.INDONESIAN -> IndonesianStrings
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }

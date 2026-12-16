package com.bilhaqtech.win11launcher.browser

import com.bilhaqtech.win11launcher.AppLanguage

/** Texts of the built-in browser (English / Bahasa Indonesia). */
data class BrowserStrings(
    val appName: String,
    val newTab: String,
    val addressHint: String,
    val back: String,
    val forward: String,
    val reload: String,
    val stop: String,
    val addFavorite: String,
    val removeFavorite: String,
    val favorites: String,
    val history: String,
    val extensions: String,
    val settingsAndMore: String,
    val newTabShortcut: String,
    val findOnPage: String,
    val desktopSite: String,
    val inspect: String,
    val viewSource: String,
    val clearHistory: String,
    val noHistory: String,
    val noFavorites: String,
    val searchHistory: String,
    val searchEngine: String,
    val builtInExtensions: String,
    val extensionName: (BuiltInExtension) -> String,
    val extensionHint: (BuiltInExtension) -> String,
    val userscripts: String,
    val userscriptsHint: String,
    val installFromUrl: String,
    val install: String,
    val installScriptTitle: String,
    val installScriptBody: (String) -> String,
    val cancel: String,
    val remove: String,
    val scriptDownloadFailed: String,
    val getUserscripts: String,
    val notSecure: String,
    val noMatches: String,
    val close: String,
    val downloading: (String) -> String,
    val downloadUnsupported: String,
    val today: String,
)

val EnglishBrowserStrings = BrowserStrings(
    appName = "Browser",
    newTab = "New tab",
    addressHint = "Search or enter web address",
    back = "Back",
    forward = "Forward",
    reload = "Refresh",
    stop = "Stop",
    addFavorite = "Add this page to favorites",
    removeFavorite = "Remove from favorites",
    favorites = "Favorites",
    history = "History",
    extensions = "Extensions",
    settingsAndMore = "Settings and more",
    newTabShortcut = "New tab",
    findOnPage = "Find on page",
    desktopSite = "Desktop site",
    inspect = "Inspect",
    viewSource = "View page source",
    clearHistory = "Clear history",
    noHistory = "Pages you visit will show up here.",
    noFavorites = "Use ☆ in the address bar to save pages here.",
    searchHistory = "Search history",
    searchEngine = "Search engine",
    builtInExtensions = "Built-in",
    extensionName = {
        when (it) {
            BuiltInExtension.AD_BLOCKER -> "Ad blocker"
            BuiltInExtension.DARK_MODE -> "Dark mode for every site"
            BuiltInExtension.VIDEO_SPEED -> "Video speed control"
            BuiltInExtension.ALLOW_COPY -> "Allow copy & right-click"
        }
    },
    extensionHint = {
        when (it) {
            BuiltInExtension.AD_BLOCKER -> "Blocks ads and trackers from common ad networks."
            BuiltInExtension.DARK_MODE -> "Darkens pages that have no dark theme."
            BuiltInExtension.VIDEO_SPEED -> "Adds − / + speed buttons to videos."
            BuiltInExtension.ALLOW_COPY -> "Re-enables text selection on sites that block it."
        }
    },
    userscripts = "Userscripts",
    userscriptsHint = "Tampermonkey-style scripts (.user.js). Open one in the browser or paste its link to install it.",
    installFromUrl = "Link to a .user.js file",
    install = "Install",
    installScriptTitle = "Add extension?",
    installScriptBody = { "\"$it\" will run on the sites it lists. Only install scripts you trust." },
    cancel = "Cancel",
    remove = "Remove",
    scriptDownloadFailed = "Couldn't load that script.",
    getUserscripts = "Find userscripts on Greasy Fork",
    notSecure = "Not secure",
    noMatches = "No results",
    close = "Close",
    downloading = { "Downloading $it" },
    downloadUnsupported = "This download can't be saved.",
    today = "Today",
)

val IndonesianBrowserStrings = BrowserStrings(
    appName = "Browser",
    newTab = "Tab baru",
    addressHint = "Cari atau ketik alamat web",
    back = "Kembali",
    forward = "Maju",
    reload = "Muat ulang",
    stop = "Berhenti",
    addFavorite = "Tambahkan halaman ini ke favorit",
    removeFavorite = "Hapus dari favorit",
    favorites = "Favorit",
    history = "Riwayat",
    extensions = "Ekstensi",
    settingsAndMore = "Setelan dan lainnya",
    newTabShortcut = "Tab baru",
    findOnPage = "Cari di halaman",
    desktopSite = "Situs desktop",
    inspect = "Inspeksi",
    viewSource = "Lihat sumber halaman",
    clearHistory = "Hapus riwayat",
    noHistory = "Halaman yang Anda kunjungi akan muncul di sini.",
    noFavorites = "Ketuk ☆ di bilah alamat untuk menyimpan halaman di sini.",
    searchHistory = "Cari riwayat",
    searchEngine = "Mesin pencari",
    builtInExtensions = "Bawaan",
    extensionName = {
        when (it) {
            BuiltInExtension.AD_BLOCKER -> "Pemblokir iklan"
            BuiltInExtension.DARK_MODE -> "Mode gelap untuk semua situs"
            BuiltInExtension.VIDEO_SPEED -> "Kontrol kecepatan video"
            BuiltInExtension.ALLOW_COPY -> "Izinkan salin & klik kanan"
        }
    },
    extensionHint = {
        when (it) {
            BuiltInExtension.AD_BLOCKER -> "Memblokir iklan dan pelacak dari jaringan iklan umum."
            BuiltInExtension.DARK_MODE -> "Menggelapkan halaman yang tidak punya tema gelap."
            BuiltInExtension.VIDEO_SPEED -> "Menambahkan tombol kecepatan − / + di video."
            BuiltInExtension.ALLOW_COPY -> "Mengaktifkan lagi seleksi teks di situs yang memblokirnya."
        }
    },
    userscripts = "Userscript",
    userscriptsHint = "Skrip gaya Tampermonkey (.user.js). Buka skripnya di browser atau tempel tautannya untuk memasang.",
    installFromUrl = "Tautan ke file .user.js",
    install = "Pasang",
    installScriptTitle = "Tambahkan ekstensi?",
    installScriptBody = { "\"$it\" akan berjalan di situs yang tercantum di skripnya. Pasang hanya skrip yang Anda percaya." },
    cancel = "Batal",
    remove = "Hapus",
    scriptDownloadFailed = "Skrip tidak bisa dimuat.",
    getUserscripts = "Cari userscript di Greasy Fork",
    notSecure = "Tidak aman",
    noMatches = "Tidak ada hasil",
    close = "Tutup",
    downloading = { "Mengunduh $it" },
    downloadUnsupported = "Unduhan ini tidak bisa disimpan.",
    today = "Hari ini",
)

fun browserStringsFor(language: AppLanguage) =
    if (language == AppLanguage.INDONESIAN) IndonesianBrowserStrings else EnglishBrowserStrings

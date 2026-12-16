package com.bilhaqtech.win11launcher.browser

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.KeyEvent
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToDrive
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.Closeable

// ---------------------------------------------------------------------------------------------
// Built-in pages, load errors and connectivity
// ---------------------------------------------------------------------------------------------

/** Portal's own pages, opened by typing their address (portal://flags, portal://game). */
object PortalPage {
    const val SCHEME = "portal://"
    const val FLAGS = "portal://flags"
    const val GAME = "portal://game"

    fun icon(url: String): ImageVector = when (url.removeSuffix("/")) {
        FLAGS -> Icons.Outlined.Science
        GAME -> Icons.Outlined.SportsEsports
        else -> Icons.Outlined.Apps
    }

    fun title(url: String, strings: BrowserStrings): String {
        val p = portalStrings(strings)
        return when (url.removeSuffix("/")) {
            FLAGS -> p.experiments
            GAME -> p.gameTitle
            else -> url
        }
    }
}

/** Why a page didn't load, when Portal shows its own page instead of the browser engine's. */
enum class LoadError {
    NO_INTERNET, UNREACHABLE;

    companion object {
        private val NETWORK = setOf(
            WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO, WebViewClient.ERROR_PROXY_AUTHENTICATION,
        )

        /** Only network failures get a page; anything else keeps the engine's own error. */
        fun from(code: Int, description: String, online: Boolean): LoadError? = when {
            code !in NETWORK && !description.contains("INTERNET_DISCONNECTED") -> null
            !online || description.contains("INTERNET_DISCONNECTED") -> NO_INTERNET
            else -> UNREACHABLE
        }
    }
}

object Connectivity {
    fun isOnline(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(true)

    /** Calls [onBack] each time a network becomes available; close the result to stop. */
    fun watch(context: Context, onBack: () -> Unit): Closeable {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = onBack()
        }
        val registered = runCatching { cm.registerDefaultNetworkCallback(callback) }.isSuccess
        return Closeable { if (registered) runCatching { cm.unregisterNetworkCallback(callback) } }
    }
}

/**
 * Experiments on portal://flags. Each one changes a real setting of the page engine; none is a
 * placeholder. Off by default unless [default] says otherwise.
 */
enum class Experiment(
    val id: String,
    val default: Boolean,
    val titleEn: String,
    val descEn: String,
    val titleId: String,
    val descId: String,
) {
    OFFLINE_AUTO_RELOAD(
        "offline-auto-reload", true,
        "Offline auto-reload", "Pages that failed because there was no internet load again as soon as a connection is back.",
        "Muat ulang otomatis saat offline", "Halaman yang gagal karena tidak ada internet dimuat ulang begitu koneksi kembali.",
    ),
    BLOCK_THIRD_PARTY_COOKIES(
        "block-third-party-cookies", false,
        "Block third-party cookies", "Sites embedded in other sites can't store cookies. Some sign-in and comment widgets may stop working.",
        "Blokir cookie pihak ketiga", "Situs yang disematkan di situs lain tidak bisa menyimpan cookie. Beberapa widget login atau komentar mungkin tidak berfungsi.",
    ),
    TEXT_AUTOSIZING(
        "text-autosizing", false,
        "Text autosizing", "Enlarges small text on pages made for desktops so paragraphs are readable without zooming.",
        "Ukuran teks otomatis", "Memperbesar teks kecil di halaman versi desktop agar paragraf terbaca tanpa zoom.",
    ),
    FIT_WIDE_PAGES(
        "fit-wide-pages", false,
        "Fit wide pages to the window", "Pages wider than the window open zoomed out so the whole width fits.",
        "Muatkan halaman lebar ke jendela", "Halaman yang lebih lebar dari jendela dibuka dalam keadaan diperkecil agar seluruh lebarnya muat.",
    ),
    BLOCK_IMAGES(
        "block-images", false,
        "Data saver: don't load images", "Images from the network are not downloaded, which saves data on slow or metered connections.",
        "Hemat data: jangan muat gambar", "Gambar dari internet tidak diunduh, sehingga menghemat kuota di koneksi lambat atau terbatas.",
    ),
    AUTOPLAY_NEEDS_GESTURE(
        "autoplay-needs-gesture", false,
        "Block autoplay", "Videos and sounds only start after you tap or click on the page.",
        "Blokir putar otomatis", "Video dan suara baru diputar setelah Anda mengetuk atau mengklik halaman.",
    ),
}

// ---------------------------------------------------------------------------------------------
// Texts
// ---------------------------------------------------------------------------------------------

class PortalStrings(
    val experiments: String,
    val experimentsWarning: String,
    val searchFlags: String,
    val resetAll: String,
    val flagDefault: String,
    val flagEnabled: String,
    val flagDisabled: String,
    val noMatches: String,
    val reloadNotice: String,
    val reloadPages: String,
    val googleApps: String,
    val gameTitle: String,
    val gameTagline: String,
    val gameStart: String,
    val gameControls: String,
    val gameOver: (Int) -> String,
    val gameAgain: String,
    val score: String,
    val best: String,
    val offlineTitle: String,
    val offlineBody: String,
    val offlineTips: List<String>,
    val unreachableTitle: String,
    val unreachableBody: (String) -> String,
    val tryAgain: String,
    val autoReloadNote: String,
    val playGame: String,
    val pageNotFound: String,
    val availablePages: String,
    val english: Boolean,
)

private val EnglishPortal = PortalStrings(
    experiments = "Experiments",
    experimentsWarning = "These features are experimental. They can change how pages look or work, and they apply to every tab of this profile.",
    searchFlags = "Search experiments",
    resetAll = "Reset all",
    flagDefault = "Default",
    flagEnabled = "Enabled",
    flagDisabled = "Disabled",
    noMatches = "No experiments match your search.",
    reloadNotice = "Your changes apply to pages after they reload.",
    reloadPages = "Reload pages",
    googleApps = "Google apps",
    gameTitle = "Signal Catch",
    gameTagline = "Catch the Wi-Fi signals, dodge the static.",
    gameStart = "Tap or press Space to start",
    gameControls = "Move with the arrow keys, or drag",
    gameOver = { "Game over. Score $it" },
    gameAgain = "Tap or press Space to play again",
    score = "Score",
    best = "Best",
    offlineTitle = "No internet",
    offlineBody = "Portal couldn't load this page because this device isn't connected.",
    offlineTips = listOf("Check that Wi-Fi or mobile data is on", "Turn airplane mode off", "Move closer to the router"),
    unreachableTitle = "Can't reach this page",
    unreachableBody = { "$it took too long to respond or doesn't exist." },
    tryAgain = "Try again",
    autoReloadNote = "This page loads again by itself when you're back online.",
    playGame = "Play Signal Catch",
    pageNotFound = "This Portal page doesn't exist.",
    availablePages = "Portal pages",
    english = true,
)

private val IndonesianPortal = PortalStrings(
    experiments = "Eksperimen",
    experimentsWarning = "Fitur-fitur ini masih percobaan. Bisa mengubah tampilan atau cara kerja halaman, dan berlaku untuk semua tab di profil ini.",
    searchFlags = "Cari eksperimen",
    resetAll = "Atur ulang semua",
    flagDefault = "Bawaan",
    flagEnabled = "Aktif",
    flagDisabled = "Nonaktif",
    noMatches = "Tidak ada eksperimen yang cocok.",
    reloadNotice = "Perubahan berlaku di halaman setelah dimuat ulang.",
    reloadPages = "Muat ulang halaman",
    googleApps = "Aplikasi Google",
    gameTitle = "Signal Catch",
    gameTagline = "Tangkap sinyal Wi-Fi, hindari gangguan statis.",
    gameStart = "Ketuk atau tekan Spasi untuk mulai",
    gameControls = "Gerakkan dengan tombol panah, atau geser",
    gameOver = { "Permainan selesai. Skor $it" },
    gameAgain = "Ketuk atau tekan Spasi untuk main lagi",
    score = "Skor",
    best = "Terbaik",
    offlineTitle = "Tidak ada internet",
    offlineBody = "Portal tidak bisa memuat halaman ini karena perangkat tidak terhubung.",
    offlineTips = listOf("Pastikan Wi-Fi atau data seluler menyala", "Matikan mode pesawat", "Dekatkan perangkat ke router"),
    unreachableTitle = "Halaman tidak dapat dijangkau",
    unreachableBody = { "$it terlalu lama merespons atau tidak ada." },
    tryAgain = "Coba lagi",
    autoReloadNote = "Halaman ini dimuat ulang sendiri saat Anda kembali online.",
    playGame = "Main Signal Catch",
    pageNotFound = "Halaman Portal ini tidak ada.",
    availablePages = "Halaman Portal",
    english = false,
)

fun portalStrings(strings: BrowserStrings): PortalStrings = if (strings.langCode == "id") IndonesianPortal else EnglishPortal

// ---------------------------------------------------------------------------------------------
// Colours (same palette as the rest of Portal)
// ---------------------------------------------------------------------------------------------

private val Page = Color(0xFF202020)
private val Card = Color(0xFF2C2C2C)
private val CardBorder = Color(0xFF3F3F3F)
private val Field = Color(0xFF1D1D1D)
private val Primary = Color(0xFFFFFFFF)
private val Secondary = Color(0xFFCFCFCF)
private val Dim = Color(0xFF9D9D9D)
private val Blue = Color(0xFF4CC2FF)

@Composable
private fun PortalButton(label: String, tag: String, filled: Boolean = true, onClick: () -> Unit) {
    Text(
        label,
        color = if (filled) Color(0xFF1B1B1B) else Primary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (filled) Blue else Color(0x14FFFFFF))
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    )
}

// ---------------------------------------------------------------------------------------------
// portal:// pages
// ---------------------------------------------------------------------------------------------

@Composable
fun PortalInternalPage(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings) {
    val p = portalStrings(strings)
    when (tab.url.removeSuffix("/")) {
        PortalPage.FLAGS -> ExperimentsPage(session, p)
        PortalPage.GAME -> Column(
            Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState()).padding(24.dp).testTag("portal_game_page"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(p.gameTitle, color = Primary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(p.gameTagline, color = Secondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            SignalGameView(p, Modifier.widthIn(max = 760.dp).fillMaxWidth().height(380.dp))
        }
        else -> Column(
            Modifier.fillMaxSize().background(Page).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(p.pageNotFound, color = Primary, fontSize = 18.sp)
            Text(p.availablePages, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            listOf(PortalPage.FLAGS, PortalPage.GAME).forEach { url ->
                Text(url, color = Blue, fontSize = 14.sp, modifier = Modifier.clickable { session.navigate(tab, url) })
            }
        }
    }
}

@Composable
private fun ExperimentsPage(session: BrowserSession, p: PortalStrings) {
    var query by remember { mutableStateOf("") }
    var changed by remember { mutableStateOf(false) }
    val shown = Experiment.entries.filter { e ->
        query.isBlank() || listOf(e.id, e.titleEn, e.descEn, e.titleId, e.descId).any { it.contains(query.trim(), ignoreCase = true) }
    }
    Box(Modifier.fillMaxSize().background(Page).testTag("portal_flags")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 860.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Science, null, tint = Blue, modifier = Modifier.size(26.dp))
                    Text(p.experiments, color = Primary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                    Spacer(Modifier.weight(1f))
                    PortalButton(p.resetAll, "flags_reset", filled = false) {
                        session.resetExperiments()
                        changed = true
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Field)
                        .border(1.dp, CardBorder, RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, null, tint = Dim, modifier = Modifier.size(16.dp))
                    Box(Modifier.weight(1f).padding(start = 10.dp)) {
                        if (query.isEmpty()) Text(p.searchFlags, color = Dim, fontSize = 13.sp)
                        BasicTextField(
                            query, { query = it }, singleLine = true,
                            textStyle = TextStyle(color = Primary, fontSize = 13.sp),
                            cursorBrush = SolidColor(Blue),
                            modifier = Modifier.fillMaxWidth().testTag("flags_search"),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0x1FFFC83D)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = Color(0xFFFFC83D), modifier = Modifier.size(18.dp))
                    Text(p.experimentsWarning, color = Secondary, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
                }
                if (shown.isEmpty()) Text(p.noMatches, color = Dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                shown.forEach { e ->
                    ExperimentRow(e, session.settings.experiments[e.id], p) { value ->
                        session.setExperiment(e, value)
                        changed = true
                    }
                }
                Spacer(Modifier.height(if (changed) 72.dp else 8.dp))
            }
        }
        if (changed) Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Card).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(p.reloadNotice, color = Secondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            PortalButton(p.reloadPages, "flags_reload") {
                session.reloadPages()
                changed = false
            }
        }
    }
}

@Composable
private fun ExperimentRow(e: Experiment, override: Boolean?, p: PortalStrings, onChange: (Boolean?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Card)
            .border(1.dp, if (override != null) Blue.copy(alpha = 0.5f) else CardBorder, RoundedCornerShape(6.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (p.english) e.titleEn else e.titleId, color = Primary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(if (p.english) e.descEn else e.descId, color = Secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Text("#${e.id}", color = Blue, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.width(16.dp))
        Box {
            Row(
                Modifier.width(132.dp).clip(RoundedCornerShape(4.dp)).background(Field)
                    .border(1.dp, CardBorder, RoundedCornerShape(4.dp))
                    .clickable { open = true }
                    .testTag("flag_${e.id}")
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when (override) { null -> p.flagDefault; true -> p.flagEnabled; false -> p.flagDisabled },
                    color = Primary, fontSize = 13.sp, modifier = Modifier.weight(1f),
                )
                Icon(Icons.Outlined.ExpandMore, null, tint = Dim, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(open, { open = false }, Modifier.background(Card)) {
                listOf<Pair<Boolean?, String>>(null to p.flagDefault, true to p.flagEnabled, false to p.flagDisabled).forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(label, color = Primary, fontSize = 13.sp) },
                        onClick = { open = false; onChange(value) },
                        modifier = Modifier.testTag("flag_${e.id}_${label.lowercase()}"),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Google apps
// ---------------------------------------------------------------------------------------------

private class GoogleApp(val name: String, val url: String, val icon: ImageVector, val tint: Long)

private val GoogleApps = listOf(
    GoogleApp("Search", "https://www.google.com", Icons.Outlined.Search, 0xFF4CC2FF),
    GoogleApp("Gmail", "https://mail.google.com", Icons.Outlined.Mail, 0xFFFF99A4),
    GoogleApp("Drive", "https://drive.google.com", Icons.Outlined.AddToDrive, 0xFFFFC83D),
    GoogleApp("Docs", "https://docs.google.com/document/", Icons.Outlined.Description, 0xFF6CA8FF),
    GoogleApp("Sheets", "https://docs.google.com/spreadsheets/", Icons.Outlined.TableChart, 0xFF6CCB5F),
    GoogleApp("Slides", "https://docs.google.com/presentation/", Icons.Outlined.Slideshow, 0xFFFFB454),
    GoogleApp("Calendar", "https://calendar.google.com", Icons.Outlined.CalendarMonth, 0xFF4CC2FF),
    GoogleApp("Meet", "https://meet.google.com", Icons.Outlined.Videocam, 0xFF6CCB5F),
    GoogleApp("YouTube", "https://www.youtube.com", Icons.Outlined.SmartDisplay, 0xFFFF7A7A),
    GoogleApp("Maps", "https://maps.google.com", Icons.Outlined.Map, 0xFF6CCB5F),
    GoogleApp("Photos", "https://photos.google.com", Icons.Outlined.PhotoLibrary, 0xFFE48BD9),
    GoogleApp("Translate", "https://translate.google.com", Icons.Outlined.Translate, 0xFF6CA8FF),
    GoogleApp("Keep", "https://keep.google.com", Icons.Outlined.StickyNote2, 0xFFFFC83D),
    GoogleApp("Gemini", "https://gemini.google.com", Icons.Outlined.AutoAwesome, 0xFFB4A0FF),
    GoogleApp("News", "https://news.google.com", Icons.Outlined.Newspaper, 0xFF4CC2FF),
    GoogleApp("Play", "https://play.google.com", Icons.Outlined.Shop, 0xFF6CCB5F),
    GoogleApp("Contacts", "https://contacts.google.com", Icons.Outlined.Contacts, 0xFF6CA8FF),
    GoogleApp("Account", "https://myaccount.google.com", Icons.Outlined.ManageAccounts, 0xFFB4A0FF),
)

/** The apps launcher (grid button) of the new tab page: Gmail, Drive, Docs and the rest. */
@Composable
fun GoogleAppsButton(strings: BrowserStrings, onOpen: (String) -> Unit) {
    val p = portalStrings(strings)
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Gmail" to "https://mail.google.com", "Images" to "https://images.google.com").forEach { (label, url) ->
            Text(
                label, color = Secondary, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { onOpen(url) }.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        Box {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(if (open) Color(0x1FFFFFFF) else Color.Transparent)
                    .clickable { open = !open }.testTag("google_apps"),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Apps, p.googleApps, tint = Primary, modifier = Modifier.size(22.dp)) }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                offset = DpOffset((-260).dp, 4.dp),
                modifier = Modifier.background(Card).width(300.dp).heightIn(max = 540.dp).testTag("google_apps_menu"),
            ) {
                Text(p.googleApps, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                GoogleApps.chunked(3).forEach { row ->
                    Row(Modifier.padding(horizontal = 8.dp)) {
                        row.forEach { app ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                                    .clickable { open = false; onOpen(app.url) }
                                    .testTag("google_app_${app.name}")
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape).background(Color(app.tint).copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(app.icon, null, tint = Color(app.tint), modifier = Modifier.size(19.dp)) }
                                Text(app.name, color = Primary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Offline / unreachable page
// ---------------------------------------------------------------------------------------------

@Composable
fun LoadErrorPage(session: BrowserSession, tab: BrowserTab, error: LoadError, strings: BrowserStrings) {
    val p = portalStrings(strings)
    var playing by remember(tab.id) { mutableStateOf(false) }
    val offline = error == LoadError.NO_INTERNET
    Column(
        Modifier.fillMaxSize().background(Page).verticalScroll(rememberScrollState()).padding(32.dp).testTag("portal_load_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Icon(if (offline) Icons.Outlined.WifiOff else Icons.Outlined.CloudOff, null, tint = Dim, modifier = Modifier.size(52.dp))
            Text(
                if (offline) p.offlineTitle else p.unreachableTitle,
                color = Primary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                if (offline) p.offlineBody else p.unreachableBody(displayHost(tab.url)),
                color = Secondary, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp),
            )
            if (offline) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.offlineTips.forEach { tip ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(4.dp).clip(CircleShape).background(Dim))
                        Text(tip, color = Secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
            if (offline && session.experiment(Experiment.OFFLINE_AUTO_RELOAD)) {
                Text(p.autoReloadNote, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            }
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PortalButton(p.tryAgain, "offline_retry") { tab.webView?.reload() }
                if (!offline && !playing) PortalButton(p.playGame, "offline_play", filled = false) { playing = true }
            }
            if (offline || playing) {
                Spacer(Modifier.height(28.dp))
                SignalGameView(p, Modifier.fillMaxWidth().height(300.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Signal Catch
// ---------------------------------------------------------------------------------------------

private val GameBg = Color(0xFF171B24)
private val SignalBlue = Color(0xFF4CC2FF)
private val StaticRed = Color(0xFFFF6B6B)
private val BoostGreen = Color(0xFF6CCB5F)

@Composable
fun SignalGameView(p: PortalStrings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("portal_game", Context.MODE_PRIVATE) }
    var best by remember { mutableIntStateOf(prefs.getInt("best", 0)) }
    val focus = remember { FocusRequester() }
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(8.dp)).background(GameBg).border(1.dp, CardBorder, RoundedCornerShape(8.dp)).testTag("signal_game")
    ) {
        val game = remember(maxWidth, maxHeight) { SignalGame(maxWidth.value, maxHeight.value) }
        var running by remember(game) { mutableStateOf(false) }
        var frame by remember { mutableLongStateOf(0L) }
        var shownScore by remember(game) { mutableIntStateOf(0) }
        fun begin() {
            if (game.state != SignalGame.State.PLAYING) {
                game.start()
                running = true
            }
        }
        // Frames run only while a round is on, so an idle page costs nothing
        LaunchedEffect(game, running) {
            if (!running) return@LaunchedEffect
            var last = 0L
            while (game.state == SignalGame.State.PLAYING) {
                withFrameNanos { t ->
                    if (last != 0L) game.step(((t - last) / 1e9f).coerceAtMost(0.05f))
                    last = t
                    frame = t
                    shownScore = game.score
                }
            }
            if (game.score > best) {
                best = game.score
                prefs.edit().putInt("best", best).apply()
            }
            running = false
        }
        Canvas(
            Modifier.fillMaxSize()
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { e ->
                    val down = e.type == KeyEventType.KeyDown
                    when (e.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A ->
                            { game.direction = if (down) -1 else if (game.direction == -1) 0 else game.direction; true }
                        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D ->
                            { game.direction = if (down) 1 else if (game.direction == 1) 0 else game.direction; true }
                        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_UP -> { if (down) begin(); true }
                        else -> false
                    }
                }
                .pointerInput(game) {
                    awaitPointerEventScope {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull() ?: continue
                            if (change.pressed) {
                                focus.requestFocus()
                                begin()
                                game.target = change.position.x / density
                            }
                        }
                    }
                }
        ) {
            frame // redraw on every game frame
            val u = 1.dp.toPx()
            drawLine(Color(0x1FFFFFFF), Offset(0f, (game.height - 6f) * u), Offset(size.width, (game.height - 6f) * u), 1f * u)
            game.drops.forEach { d ->
                val c = Offset(d.x * u, d.y * u)
                when (d.kind) {
                    SignalGame.Kind.SIGNAL -> drawSignal(c, SignalGame.DROP_RADIUS * u)
                    SignalGame.Kind.STATIC -> drawStatic(c, SignalGame.DROP_RADIUS * u)
                    SignalGame.Kind.BOOST -> drawBoost(c, SignalGame.DROP_RADIUS * u)
                }
            }
            drawRouter(Offset(game.playerX * u, game.playerY * u), u)
            repeat(SignalGame.MAX_LIVES) { i ->
                drawCircle(
                    if (i < game.lives) BoostGreen else Color(0x33FFFFFF), 4f * u,
                    Offset((16f + i * 14f) * u, 40f * u),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text("${p.score} $shownScore", color = Primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text("${p.best} $best", color = Dim, fontSize = 13.sp)
        }
        if (!running) Column(
            Modifier.align(Alignment.Center).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (game.state == SignalGame.State.OVER) p.gameOver(game.score) else p.gameTitle,
                color = Primary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (game.state == SignalGame.State.OVER) p.gameAgain else p.gameStart,
                color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
            )
            Text(p.gameControls, color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** Wi-Fi waves: three arcs over a dot. */
private fun DrawScope.drawSignal(c: Offset, r: Float) {
    val base = Offset(c.x, c.y + r * 0.55f)
    for (i in 1..3) {
        val radius = r * 0.42f * i
        drawArc(
            SignalBlue, startAngle = 225f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(base.x - radius, base.y - radius), size = Size(radius * 2, radius * 2),
            style = Stroke(width = r * 0.18f, cap = StrokeCap.Round),
        )
    }
    drawCircle(SignalBlue, r * 0.14f, base)
}

/** Static: a jagged burst of noise. */
private fun DrawScope.drawStatic(c: Offset, r: Float) {
    val path = Path()
    val points = 10
    for (i in 0..points) {
        val x = c.x - r + 2 * r * i / points
        val y = c.y + if (i % 2 == 0) -r * 0.45f else r * 0.45f
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, StaticRed, style = Stroke(width = r * 0.2f, cap = StrokeCap.Round))
    drawCircle(StaticRed.copy(alpha = 0.18f), r, c)
}

/** Boost: a plus in a ring, gives a life back. */
private fun DrawScope.drawBoost(c: Offset, r: Float) {
    drawCircle(BoostGreen.copy(alpha = 0.25f), r, c)
    drawCircle(BoostGreen, r, c, style = Stroke(width = r * 0.15f))
    drawLine(BoostGreen, Offset(c.x - r * 0.5f, c.y), Offset(c.x + r * 0.5f, c.y), r * 0.2f, StrokeCap.Round)
    drawLine(BoostGreen, Offset(c.x, c.y - r * 0.5f), Offset(c.x, c.y + r * 0.5f), r * 0.2f, StrokeCap.Round)
}

/** The player: a router with two antennas and status lights. */
private fun DrawScope.drawRouter(c: Offset, u: Float) {
    val w = SignalGame.PLAYER_WIDTH * u
    val h = SignalGame.PLAYER_HEIGHT * u
    val left = c.x - w / 2
    val top = c.y - h / 2
    val antenna = Color(0xFFB8C2CF)
    drawLine(antenna, Offset(left + 9 * u, top), Offset(left + 4 * u, top - 13 * u), 2.5f * u, StrokeCap.Round)
    drawLine(antenna, Offset(left + w - 9 * u, top), Offset(left + w - 4 * u, top - 13 * u), 2.5f * u, StrokeCap.Round)
    drawRoundRect(Color(0xFFE6EAF0), Offset(left, top), Size(w, h), CornerRadius(4 * u))
    for (i in 0 until 4) drawCircle(if (i == 0) BoostGreen else SignalBlue, 1.8f * u, Offset(left + (14 + i * 9) * u, c.y))
}

package com.bilhaqtech.win11launcher

import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Shop
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StoreBg get() = Color(0xFF1B1F2A).tone
private val StoreCard get() = Color(0xFF242A38).tone
private val StoreBorder = Color(0x1AFFFFFF)
private val StoreMuted get() = Color(0xFF9AA4B2).tone

enum class StorePage { HOME, SEARCH, LIBRARY }

/** The one Store window's navigation, kept while it is closed; [open] brings the window up on a page. */
object StoreNav {
    val state = StoreState()
    val requests = kotlinx.coroutines.flow.MutableSharedFlow<StorePage>(replay = 1, extraBufferCapacity = 1)

    fun open(page: StorePage) {
        state.page = page
        state.opened = null
        requests.tryEmit(page)
    }
}

/** Navigation of one Store window; [opened] is the app page shown over the current page. */
class StoreState(start: StorePage = StorePage.HOME) {
    var page by mutableStateOf(start)
    var query by mutableStateOf("")
    var opened by mutableStateOf<StoreApp?>(null)
    val searchResults = mutableStateListOf<StoreApp>()
    var searching by mutableStateOf(false)
    var searchError by mutableStateOf<String?>(null)
}

internal class StoreText(val id: Boolean) {
    fun t(en: String, idText: String) = if (id) idText else en
    fun summary(app: StoreApp) = (if (id) app.summaryId.ifBlank { app.summaryEn } else app.summaryEn.ifBlank { app.summaryId })
    fun category(c: StoreCategory) = when (c) {
        StoreCategory.WORK -> t("Work and design", "Kerja dan desain")
        StoreCategory.TOOLS -> t("Tools", "Alat")
        StoreCategory.PRODUCTIVITY -> t("Productivity", "Produktivitas")
        StoreCategory.MEDIA -> t("Media", "Media")
        StoreCategory.INTERNET -> t("Internet", "Internet")
        StoreCategory.DEVELOPER -> t("Developer", "Pengembang")
        StoreCategory.GAMES -> t("Games and Windows apps", "Game dan aplikasi Windows")
    }
    fun shortCategory(c: StoreCategory) = when (c) {
        StoreCategory.GAMES -> t("Games", "Game")
        StoreCategory.WORK -> t("Work", "Kerja")
        else -> category(c)
    }
    fun error(code: String): String = when {
        code.startsWith("rate:") -> t(
            "GitHub's limit for this network was reached. Try again in ${code.removePrefix("rate:")} min, or add a GitHub token in Settings > Apps > BDeck Store.",
            "Batas GitHub untuk jaringan ini tercapai. Coba lagi dalam ${code.removePrefix("rate:")} menit, atau pasang token GitHub di Pengaturan > Aplikasi > BDeck Store."
        )
        code == "token" -> t(
            "GitHub rejected the saved token. Replace it in Settings > Apps > BDeck Store.",
            "GitHub menolak token yang tersimpan. Ganti di Pengaturan > Aplikasi > BDeck Store."
        )
        code == "notfound" || code == "norelease" -> t("This project has no release yet.", "Proyek ini belum punya rilis.")
        code == "noapk" -> t("The latest release has no APK for this tablet.", "Rilis terbaru tidak berisi APK untuk tablet ini.")
        code == "badapk" -> t("The downloaded file is not a valid app.", "File yang diunduh bukan aplikasi yang valid.")
        code == "wrongpackage" -> t("The file is not the app listed here, so it was not installed.", "File itu bukan aplikasi yang tercantum di sini, jadi tidak dipasang.")
        code == "unsigned" || code == "signer" -> t(
            "The app's signature does not match the original. It was not installed, to keep you safe.",
            "Tanda tangan aplikasi tidak cocok dengan yang asli. Tidak dipasang demi keamanan."
        )
        code == "permission" -> t("Allow BDeck to install apps, then try again.", "Izinkan BDeck memasang aplikasi, lalu coba lagi.")
        code == "install" -> t("Android could not install the app.", "Android gagal memasang aplikasi.")
        code == "conflict" -> t(
            "It conflicts with the installed version (different signature or an older version). Uninstall the old one first.",
            "Bentrok dengan versi yang terpasang (tanda tangan beda atau versinya lebih lama). Copot versi lama dulu."
        )
        code == "incompatible" -> t("This app does not support this tablet.", "Aplikasi ini tidak mendukung tablet ini.")
        code == "storage" -> t("Not enough storage to install it.", "Penyimpanan tidak cukup untuk memasangnya.")
        else -> t("Connection failed. Check the internet and try again.", "Koneksi gagal. Periksa internet lalu coba lagi.")
    }
}

@Composable
internal fun storeText() = StoreText(LocalStrings.current === IndonesianStrings)

@Composable
fun StoreWindow(state: StoreState) {
    val context = LocalContext.current
    val s = storeText()
    val catalog by CatalogHolder.apps.collectAsState()
    val updates by Store.updates.collectAsState()
    LaunchedEffect(Unit) {
        GitHubToken.load(context)
        CatalogHolder.ensure(context)
        runCatching { CatalogHolder.refresh(context) }
    }
    Row(Modifier.fillMaxSize().background(StoreBg).testTag("store_window")) {
        // Left rail like the Windows store
        Column(
            Modifier.width(76.dp).fillMaxHeight().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RailItem(Icons.Outlined.Home, s.t("Home", "Beranda"), state.page == StorePage.HOME && state.opened == null, "store_nav_home") {
                state.page = StorePage.HOME; state.opened = null
            }
            RailItem(Icons.Outlined.Search, s.t("Search", "Cari"), state.page == StorePage.SEARCH && state.opened == null, "store_nav_search") {
                state.page = StorePage.SEARCH; state.opened = null
            }
            RailItem(
                Icons.AutoMirrored.Outlined.LibraryBooks, s.t("Library", "Pustaka"), state.page == StorePage.LIBRARY && state.opened == null,
                "store_nav_library", badge = updates.size
            ) { state.page = StorePage.LIBRARY; state.opened = null }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            SearchBar(state, s)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val opened = state.opened
                when {
                    opened != null -> AppPage(opened, s) { state.opened = null }
                    state.page == StorePage.SEARCH -> SearchPage(state, catalog, s)
                    state.page == StorePage.LIBRARY -> LibraryPage(state, catalog, s)
                    else -> HomePage(state, catalog, s)
                }
            }
        }
    }
}

@Composable
private fun RailItem(icon: ImageVector, label: String, selected: Boolean, tag: String, badge: Int = 0, onClick: () -> Unit) {
    Column(
        Modifier.width(64.dp).clip(RoundedCornerShape(6.dp)).background(if (selected) Color(0x14FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = 8.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icon(icon, contentDescription = label, tint = if (selected) Appearance.accent else Color.White, modifier = Modifier.size(20.dp))
            if (badge > 0) Box(
                Modifier.align(Alignment.TopEnd).padding(start = 14.dp).size(14.dp).clip(RoundedCornerShape(7.dp)).background(Appearance.accent),
                contentAlignment = Alignment.Center
            ) { Text(badge.toString(), color = Color(0xFF0B1220).tone, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        }
        Text(label, color = if (selected) Color.White else StoreMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun SearchBar(state: StoreState, s: StoreText) {
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().height(34.dp).clip(RoundedCornerShape(17.dp)).background(StoreCard)
                .border(1.dp, StoreBorder, RoundedCornerShape(17.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                if (state.query.isEmpty()) Text(s.t("Search apps, games and GitHub projects", "Cari aplikasi, game, dan proyek GitHub"), color = StoreMuted, fontSize = 12.sp)
                BasicTextField(
                    value = state.query,
                    onValueChange = { state.query = it; state.page = StorePage.SEARCH; state.opened = null },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { scope.launch { searchGitHub(state) } }),
                    modifier = Modifier.fillMaxWidth().testTag("store_search")
                )
            }
            Icon(
                Icons.Outlined.Search, contentDescription = null, tint = StoreMuted,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { scope.launch { searchGitHub(state) } }.padding(4.dp).size(16.dp)
            )
        }
    }
}

private suspend fun searchGitHub(state: StoreState) {
    val q = state.query.trim()
    if (q.length < 2) return
    state.page = StorePage.SEARCH
    state.opened = null
    state.searching = true
    state.searchError = null
    try {
        val found = withContext(Dispatchers.IO) { GitHubStore.search(q) }
        state.searchResults.clear()
        state.searchResults.addAll(found)
    } catch (e: StoreException) {
        state.searchError = e.message
    } catch (e: Exception) {
        state.searchError = "net"
    }
    state.searching = false
}

/** A steady colour per app, so each one is recognisable before its icon loads. */
private val AppPalette = listOf(
    Color(0xFF2D7FF9), Color(0xFF7C4DFF), Color(0xFF00B894), Color(0xFFFF7A45), Color(0xFFE84393),
    Color(0xFF00A8CC), Color(0xFFF4B400), Color(0xFF6C5CE7), Color(0xFF27AE60), Color(0xFFE17055),
)

private fun appColor(app: StoreApp) = AppPalette[(app.repo.hashCode() and 0x7fffffff) % AppPalette.size]

/** "Microsoft Word" -> "W", "Microsoft 365 (Office)" -> "365", "Shattered Pixel Dungeon" -> "SP". */
internal fun initials(name: String, developer: String? = null): String {
    val words = name.replace(Regex("\\(.*?\\)"), " ").split(' ', '-', '_')
        .filter { it.isNotBlank() && !it.equals(developer, ignoreCase = true) }
        .ifEmpty { name.split(' ').filter { it.isNotBlank() } }
    val first = words.firstOrNull() ?: return "?"
    if (first.first().isDigit()) return first.take(3)
    return words.take(2).joinToString("") { it.first().uppercase() }
}

@Composable
private fun HomePage(state: StoreState, catalog: List<StoreApp>, s: StoreText) {
    var filter by remember { mutableStateOf<StoreCategory?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp)) {
        val featured = catalog.filter { it.featured }.sortedBy { it.playStore }
        if (featured.isNotEmpty()) Spotlight(featured, s) { state.opened = it }

        // Category chips filter everything below
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryChip(s.t("All", "Semua"), Icons.Outlined.Apps, filter == null, "store_chip_all") { filter = null }
            StoreCategory.entries.filter { c -> catalog.any { it.category == c } }.forEach { c ->
                CategoryChip(s.shortCategory(c), categoryIcon(c), filter == c, "store_chip_${c.name.lowercase()}") { filter = c }
            }
        }

        AnimatedContent(filter, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "filter") { current ->
            Column {
                if (current == null) {
                    val games = catalog.filter { it.category == StoreCategory.GAMES }
                    if (games.isNotEmpty()) {
                        SectionTitle(s.t("Open-source games", "Game open-source"), Icons.Outlined.SportsEsports, games.size)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            games.forEach { PosterTile(it, s) { state.opened = it } }
                        }
                    }
                    StoreCategory.entries.filter { it != StoreCategory.GAMES }.forEach { category ->
                        val apps = catalog.filter { it.category == category }
                        if (apps.isEmpty()) return@forEach
                        SectionTitle(s.category(category), categoryIcon(category), apps.size)
                        AppGrid(apps, s) { state.opened = it }
                    }
                } else {
                    val apps = catalog.filter { it.category == current }
                    SectionTitle(s.category(current), categoryIcon(current), apps.size)
                    if (current == StoreCategory.GAMES) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            apps.forEach { PosterTile(it, s) { state.opened = it } }
                        }
                    } else AppGrid(apps, s) { state.opened = it }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

/**
 * Auto-playing carousel of featured apps: swipe it, or let it move on its own every few seconds.
 * The next card peeks in from the right so it reads as a carousel.
 */
@Composable
private fun Spotlight(apps: List<StoreApp>, s: StoreText, onOpen: (StoreApp) -> Unit) {
    val pager = rememberPagerState { apps.size }
    val dragging by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager.currentPage, dragging, apps.size) {
        if (dragging || apps.size < 2) return@LaunchedEffect
        delay(5_000)
        pager.animateScrollToPage((pager.currentPage + 1) % apps.size, animationSpec = tween(650))
    }
    Column {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(end = if (apps.size > 1) 72.dp else 0.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().testTag("store_spotlight")
        ) { page -> SpotlightCard(apps[page], s, onOpen) }
        if (apps.size > 1) Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val scope = rememberCoroutineScope()
            apps.indices.forEach { i ->
                val selected = i == pager.currentPage
                val width by animateDpAsState(if (selected) 22.dp else 7.dp, label = "dot")
                Box(
                    Modifier.width(width).height(7.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (selected) Appearance.accent else Color.White.copy(alpha = 0.25f))
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }
                )
            }
        }
    }
}

@Composable
private fun SpotlightCard(app: StoreApp, s: StoreText, onOpen: (StoreApp) -> Unit) {
    val color = appColor(app)
    Box(
        Modifier.fillMaxWidth().height(244.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(lerp(color, Color.Black, 0.15f), lerp(color, StoreBg, 0.8f))))
            .clickable { onOpen(app) }.testTag("store_tile_${app.repo}")
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.07f), radius = size.height * 0.95f, center = Offset(size.width * 0.9f, size.height * 0.1f))
            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.height * 0.6f, center = Offset(size.width * 0.72f, size.height * 1.05f))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(categoryIcon(app.category), contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(s.shortCategory(app.category), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                }
                Text(app.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                Text(
                    s.summary(app), color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp).widthIn(max = 460.dp)
                )
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuickInstall(app, s, onLight = true)
                    Text(s.t("by ", "oleh ") + app.owner, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(start = 14.dp))
                }
            }
            Box(Modifier.padding(start = 16.dp).graphicsLayer { rotationZ = -7f }.shadow(18.dp, RoundedCornerShape(28.dp))) {
                AppIcon(app, 112.dp)
            }
        }
    }
}

/**
 * One tap from any card: Install, then the live download progress, then Open (or Update).
 * A failure turns into Retry, or Allow when Android still needs the install permission.
 */
@Composable
private fun QuickInstall(app: StoreApp, s: StoreText, onLight: Boolean = false) {
    val context = LocalContext.current
    val states by Store.states.collectAsState()
    val updates by Store.updates.collectAsState()
    val installedVersion by Store.installedVersion.collectAsState()
    val state = states[app.repo]
    val installed = remember(app.repo, installedVersion, state) { Store.installedInfo(context, app) != null }
    val tag = "store_quick_${app.repo}"
    if (app.playStore) {
        if (installed) PillButton(s.t("Open", "Buka"), Icons.AutoMirrored.Outlined.OpenInNew, Color.White.copy(alpha = 0.14f), Color.White, tag) {
            Store.open(context, app)
        } else PillButton(
            "Google Play", Icons.Outlined.Shop, if (onLight) Color.White else Color(0xFF34A853), if (onLight) Color(0xFF0B1220).tone else Color.White, tag
        ) { app.packageName?.let { Store.openPlay(context, it) } }
        return
    }
    when (state) {
        is InstallState.Downloading -> Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = 12.dp, vertical = 6.dp).testTag(tag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val progress by animateFloatAsState(state.progress, label = "download")
            CircularProgressIndicator(progress = { progress }, color = Appearance.accent, trackColor = Color.White.copy(alpha = 0.15f), strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
            Text("${(state.progress * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
        }
        InstallState.Verifying, InstallState.Installing, InstallState.WaitingForUser -> Row(
            Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f)).padding(horizontal = 12.dp, vertical = 6.dp).testTag(tag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
            Text(
                if (state == InstallState.WaitingForUser) s.t("Confirm", "Konfirmasi") else s.t("Installing", "Memasang"),
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp)
            )
        }
        is InstallState.Failed -> if (state.reason == "permission") {
            PillButton(s.t("Allow", "Izinkan"), Icons.Outlined.LockOpen, Color(0xFFFFB454), Color(0xFF1B1408), tag) {
                Store.clearFailure(app.repo)
                Store.requestInstallPermission(context)
            }
        } else {
            PillButton(s.t("Retry", "Coba lagi"), Icons.Outlined.Refresh, Color(0xFFFF8A80), Color(0xFF2A0F0D), tag) {
                Store.clearFailure(app.repo)
                Store.install(context, app)
            }
        }
        else -> when {
            installed && app.repo in updates -> PillButton(s.t("Update", "Update"), Icons.Outlined.Download, Appearance.accent, Color(0xFF0B1220).tone, tag) {
                Store.install(context, app)
            }
            installed -> PillButton(s.t("Open", "Buka"), Icons.AutoMirrored.Outlined.OpenInNew, Color.White.copy(alpha = 0.14f), Color.White, tag) {
                Store.open(context, app)
            }
            else -> PillButton(
                s.t("Install", "Pasang"), Icons.Outlined.Download,
                if (onLight) Color.White else Appearance.accent, Color(0xFF0B1220).tone, tag
            ) { Store.install(context, app) }
        }
    }
}

@Composable
private fun PillButton(label: String, icon: ImageVector, bg: Color, fg: Color, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).testTag(tag)
            .padding(start = 12.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun CategoryChip(label: String, icon: ImageVector, selected: Boolean, tag: String, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Color.White else StoreCard, label = "chip")
    val fg = if (selected) Color(0xFF111522).tone else Color.White
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).border(1.dp, if (selected) Color.Transparent else StoreBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
    }
}

private fun categoryIcon(c: StoreCategory) = when (c) {
    StoreCategory.WORK -> Icons.Outlined.BusinessCenter
    StoreCategory.TOOLS -> Icons.Outlined.Build
    StoreCategory.PRODUCTIVITY -> Icons.Outlined.Work
    StoreCategory.MEDIA -> Icons.Outlined.Movie
    StoreCategory.INTERNET -> Icons.Outlined.Language
    StoreCategory.DEVELOPER -> Icons.Outlined.Code
    StoreCategory.GAMES -> Icons.Outlined.SportsEsports
}

@Composable
private fun SectionTitle(text: String, icon: ImageVector? = null, count: Int = 0) {
    Row(Modifier.padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let {
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(Appearance.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(it, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(15.dp))
            }
        }
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = if (icon != null) 10.dp else 0.dp))
        if (count > 0) Text("$count", color = StoreMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun AppGrid(apps: List<StoreApp>, s: StoreText, onOpen: (StoreApp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 300.dp).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            apps.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { app -> Box(Modifier.weight(1f)) { AppRow(app, s) { onOpen(app) } } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The app's icon, or its initials on its own colour until the icon arrives. */
@Composable
private fun AppIcon(app: StoreApp, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState(StoreIcons.cached(app.iconUrl), app.iconUrl) {
        // An installed app shows its real launcher icon
        value = withContext(Dispatchers.IO) {
            runCatching { Store.packageFor(context, app)?.let { context.packageManager.getApplicationIcon(it).toBitmap(96, 96) } }.getOrNull()
        } ?: StoreIcons.load(context, app.iconUrl)
    }
    val c = appColor(app)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.24f))
            .background(Brush.linearGradient(listOf(lerp(c, Color.White, 0.12f), lerp(c, Color.Black, 0.35f)))),
        contentAlignment = Alignment.Center
    ) {
        val b = bitmap
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        else Text(initials(app.name, app.developer), color = Color.White, fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Bold)
    }
}

/** Poster card for the games shelf: colour artwork on top, details below. */
@Composable
private fun PosterTile(app: StoreApp, s: StoreText, onClick: () -> Unit) {
    val c = appColor(app)
    Column(
        Modifier.width(196.dp).clip(RoundedCornerShape(14.dp)).background(StoreCard)
            .clickable(onClick = onClick).testTag("store_tile_${app.repo}")
    ) {
        Box(
            Modifier.fillMaxWidth().height(112.dp).background(Brush.verticalGradient(listOf(c, lerp(c, StoreCard, 0.9f)))),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha = 0.08f), radius = size.height * 0.7f, center = Offset(size.width * 0.85f, 0f))
            }
            Box(Modifier.shadow(12.dp, RoundedCornerShape(16.dp))) { AppIcon(app, 64.dp) }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(app.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(app.owner, color = lerp(c, Color.White, 0.45f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                s.summary(app), color = StoreMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp).height(32.dp)
            )
            Box(Modifier.padding(top = 10.dp)) { QuickInstall(app, s) }
        }
    }
}

@Composable
private fun AppRow(app: StoreApp, s: StoreText, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(StoreCard)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp).testTag("store_app_${app.repo}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app, 46.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(app.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.summary(app).ifBlank { app.repo }, color = StoreMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) trailing() else QuickInstall(app, s)
    }
}

@Composable
private fun SearchPage(state: StoreState, catalog: List<StoreApp>, s: StoreText) {
    val scope = rememberCoroutineScope()
    val q = state.query.trim()
    val local = remember(catalog, q) {
        if (q.isBlank()) emptyList()
        else catalog.filter { a -> listOf(a.name, a.summaryEn, a.summaryId, a.repo).any { it.contains(q, ignoreCase = true) } }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        if (q.isBlank()) {
            Text(
                s.t("Type a name, then press Enter to search all of GitHub too.", "Ketik nama, lalu tekan Enter untuk mencari juga di seluruh GitHub."),
                color = StoreMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
            )
            return@Column
        }
        if (local.isNotEmpty()) {
            SectionTitle(s.t("Checked by BDeck", "Dicek BDeck"), Icons.Outlined.Verified)
            AppGrid(local, s) { state.opened = it }
        }
        SectionTitle(s.t("From GitHub", "Dari GitHub"), Icons.Outlined.Code)
        when {
            state.searching -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = Appearance.accent)
            state.searchError != null -> Text(s.error(state.searchError!!), color = Color(0xFFFFB454), fontSize = 12.sp)
            state.searchResults.isEmpty() -> StoreButton(s.t("Search GitHub for \"$q\"", "Cari \"$q\" di GitHub"), primary = true, tag = "store_search_github") {
                scope.launch { searchGitHub(state) }
            }
            else -> {
                val known = catalog.map { it.repo.lowercase() }.toSet()
                AppGrid(state.searchResults.filter { it.repo.lowercase() !in known }, s) { state.opened = it }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LibraryPage(state: StoreState, catalog: List<StoreApp>, s: StoreText) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updates by Store.updates.collectAsState()
    val installedVersion by Store.installedVersion.collectAsState()
    val states by Store.states.collectAsState()
    var checking by remember { mutableStateOf(false) }
    val installed = remember(catalog, installedVersion, updates) { Store.installedApps(context, catalog) }
    LaunchedEffect(catalog.size) {
        if (catalog.isNotEmpty()) {
            checking = true
            runCatching { Store.checkUpdates(context, catalog) }
            checking = false
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.t("Library", "Pustaka"), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (updates.isNotEmpty()) StoreButton(s.t("Update all", "Update semua"), primary = true, tag = "store_update_all") {
                installed.filter { it.repo in updates }.forEach { Store.install(context, it) }
            }
            Spacer(Modifier.width(8.dp))
            StoreButton(if (checking) s.t("Checking…", "Memeriksa…") else s.t("Check for updates", "Periksa pembaruan"), primary = false, tag = "store_check_updates") {
                if (!checking) scope.launch {
                    checking = true
                    runCatching { Store.checkUpdates(context, catalog) }
                    checking = false
                }
            }
        }
        SectionTitle(s.t("Updates available", "Pembaruan tersedia") + if (updates.isNotEmpty()) " (${updates.size})" else "")
        val withUpdate = installed.filter { it.repo in updates }
        if (withUpdate.isEmpty()) Text(
            if (checking) s.t("Looking for new versions…", "Mencari versi baru…") else s.t("Everything is up to date.", "Semua sudah versi terbaru."),
            color = StoreMuted, fontSize = 12.sp
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            withUpdate.forEach { app ->
                val release = updates.getValue(app.repo)
                val current = Store.installedInfo(context, app)?.versionName.orEmpty()
                AppRow(app.copy(summaryEn = "$current  >  ${release.tag}", summaryId = "$current  >  ${release.tag}"), s, trailing = {
                    InstallButton(app, states[app.repo], s.t("Update", "Update"))
                }) { state.opened = app }
            }
        }
        SectionTitle(s.t("Installed from the Store", "Terpasang dari Store"))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            installed.filter { it.repo !in updates }.forEach { app ->
                AppRow(app, s, trailing = {
                    StoreButton(s.t("Open", "Buka"), primary = false, tag = "store_open_${app.repo}") { Store.open(context, app) }
                }) { state.opened = app }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AppPage(app: StoreApp, s: StoreText, onBack: () -> Unit) {
    val context = LocalContext.current
    val states by Store.states.collectAsState()
    val updates by Store.updates.collectAsState()
    val installedVersion by Store.installedVersion.collectAsState()
    var release by remember(app.repo) { mutableStateOf<StoreRelease?>(null) }
    var info by remember(app.repo) { mutableStateOf<StoreRepoInfo?>(null) }
    var error by remember(app.repo) { mutableStateOf<String?>(null) }
    var loading by remember(app.repo) { mutableStateOf(true) }
    LaunchedEffect(app.repo) {
        if (app.playStore) {
            loading = false
            return@LaunchedEffect
        }
        try {
            info = withContext(Dispatchers.IO) { runCatching { GitHubStore.repoInfo(app.repo) }.getOrNull() }
            release = withContext(Dispatchers.IO) { GitHubStore.latestRelease(app.repo) }
            if (release == null) error = "norelease" else if (release?.apkUrl == null) error = "noapk"
        } catch (e: StoreException) {
            error = e.message
        } catch (e: Exception) {
            error = "net"
        }
        loading = false
    }
    // Read again after an install or uninstall, and whenever the window comes back
    val installed = remember(app.repo, installedVersion, states[app.repo]) { Store.installedInfo(context, app) }
    val fit = remember(installed) { Store.windowFit(context, app) }
    val state = states[app.repo]

    val tint = appColor(app)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.copy(alpha = 0.28f), 0.35f to Color.Transparent))
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp).testTag("store_app_page")
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onBack).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(s.t("Back", "Kembali"), color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.shadow(16.dp, RoundedCornerShape(24.dp))) { AppIcon(app, 96.dp) }
            Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                Text(app.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.owner, color = lerp(tint, Color.White, 0.5f), fontSize = 13.sp)
                    if (app.curated) Row(
                        Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(Appearance.accent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Verified, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(12.dp))
                        Text(s.t("Checked by BDeck", "Dicek BDeck"), color = Appearance.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                    info?.let { i ->
                        Meta(Icons.Outlined.Star, "%,d".format(i.stars))
                        i.license?.let { Meta(Icons.Outlined.Verified, it) }
                    }
                    release?.let { r -> Meta(Icons.Outlined.Code, r.tag) }
                    release?.takeIf { it.apkSize > 0 }?.let { r -> Meta(Icons.Outlined.Apps, formatBytes(r.apkSize)) }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    app.playStore -> QuickInstall(app, s)
                    state != null && state !is InstallState.Failed -> InstallButton(app, state, "")
                    installed != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (app.repo in updates) InstallButton(app, null, s.t("Update", "Update"))
                        StoreButton(s.t("Open", "Buka"), primary = app.repo !in updates, tag = "store_open") { Store.open(context, app) }
                        StoreButton(s.t("Uninstall", "Copot"), primary = false, tag = "store_uninstall") { Store.uninstall(context, app) }
                    }
                    loading -> LinearProgressIndicator(Modifier.width(120.dp), color = Appearance.accent)
                    release?.apkUrl != null -> InstallButton(app, null, s.t("Install", "Pasang"))
                }
            }
        }
        (state as? InstallState.Failed)?.let { f ->
            Notice(s.error(f.reason), warning = true) {
                if (f.reason == "permission") StoreButton(s.t("Allow", "Izinkan"), primary = true, tag = "store_allow_install") {
                    Store.clearFailure(app.repo)
                    Store.requestInstallPermission(context)
                }
            }
        }
        if (state == null && error != null && installed == null) Notice(s.error(error!!), warning = true)
        if (app.playStore) Notice(
            s.t(
                "Not open source: it is installed and updated by Google Play, from its developer. BDeck opens its official page.",
                "Bukan open-source: dipasang dan diperbarui lewat Google Play, langsung dari pembuatnya. BDeck membuka halaman resminya."
            ),
            warning = false
        )
        if (!app.curated) Notice(
            s.t(
                "Not checked by BDeck yet. It comes straight from this GitHub project: install it only if you trust the developer.",
                "Belum dicek BDeck. Aplikasi ini langsung dari proyek GitHub tersebut: pasang hanya jika Anda percaya pembuatnya."
            ),
            warning = true
        )
        fit?.let {
            Notice(
                when (it) {
                    Store.WindowFit.WINDOWED -> s.t("Runs in BDeck windows: resizable.", "Berjalan di jendela BDeck: bisa diubah ukurannya.")
                    Store.WindowFit.FORCED -> s.t(
                        "Runs in BDeck windows: made resizable by BDeck (the app itself prefers one size, so some screens may look stretched).",
                        "Berjalan di jendela BDeck: dibuat bisa diubah ukurannya oleh BDeck (aplikasinya sendiri memilih satu ukuran, jadi beberapa layar bisa tampak melebar)."
                    )
                    Store.WindowFit.NEEDS_SETUP -> s.t(
                        "To open it in a window, turn on app windows in Settings > System > Shizuku.",
                        "Untuk membukanya di jendela, aktifkan jendela aplikasi di Pengaturan > Sistem > Shizuku."
                    )
                },
                warning = it == Store.WindowFit.NEEDS_SETUP
            )
        }
        val description = s.summary(app).ifBlank { info?.description.orEmpty() }
        if (description.isNotBlank()) {
            SectionTitle(s.t("Description", "Deskripsi"))
            Text(description, color = Color(0xFFD5DCEA).tone, fontSize = 13.sp)
            info?.description?.takeIf { it.isNotBlank() && it != description }?.let {
                Text(it, color = StoreMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        release?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            SectionTitle(s.t("What's new in ${release!!.tag}", "Yang baru di ${release!!.tag}"))
            Text(
                notes.lines().take(30).joinToString("\n") { it.trim().removePrefix("#").removePrefix("#").trim() },
                color = Color(0xFFBFC8D6).tone, fontSize = 12.sp
            )
        }
        Row(Modifier.padding(top = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!app.playStore) StoreButton(s.t("View on GitHub", "Lihat di GitHub"), primary = false, tag = "store_github") {
                HomeEvents.openUrl.tryEmit("https://github.com/${app.repo}")
            }
            info?.homepage?.let { home ->
                StoreButton(s.t("Website", "Situs web"), primary = false, tag = "store_homepage") { HomeEvents.openUrl.tryEmit(home) }
            }
        }
    }
}

@Composable
private fun Meta(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = StoreMuted, modifier = Modifier.size(13.dp))
        Text(text, color = StoreMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun Notice(text: String, warning: Boolean, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(6.dp))
            .background(if (warning) Color(0x22FFB454) else Color(0x1A60CDFF)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (warning) Icons.Outlined.WarningAmber else Icons.Outlined.Verified, contentDescription = null,
            tint = if (warning) Color(0xFFFFB454) else Appearance.accent, modifier = Modifier.size(16.dp)
        )
        Text(text, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
        action?.invoke()
    }
}

/** Install / Update button that turns into the download progress. */
@Composable
private fun InstallButton(app: StoreApp, state: InstallState?, label: String) {
    val context = LocalContext.current
    val s = storeText()
    when (state) {
        is InstallState.Downloading -> Column(Modifier.width(140.dp)) {
            Text(s.t("Downloading", "Mengunduh") + " ${(state.progress * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), color = Appearance.accent)
        }
        InstallState.Verifying -> Text(s.t("Checking signature…", "Memeriksa tanda tangan…"), color = Color.White, fontSize = 11.sp)
        InstallState.Installing -> Text(s.t("Installing…", "Memasang…"), color = Color.White, fontSize = 11.sp)
        InstallState.WaitingForUser -> Text(s.t("Confirm in the Android dialog", "Konfirmasi di dialog Android"), color = Color.White, fontSize = 11.sp)
        else -> StoreButton(label, primary = true, tag = "store_install") {
            Store.clearFailure(app.repo)
            Store.install(context, app)
        }
    }
}

@Composable
private fun StoreButton(label: String, primary: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        label,
        color = if (primary) Color(0xFF0B1220).tone else Color.White,
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (primary) Appearance.accent else Color(0x1FFFFFFF))
            .clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 20.dp, vertical = 9.dp)
    )
}

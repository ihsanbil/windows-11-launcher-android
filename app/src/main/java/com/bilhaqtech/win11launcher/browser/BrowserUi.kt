package com.bilhaqtech.win11launcher.browser

import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val StripBg = Color(0xFF0F1524)
private val ToolbarBg = Color(0xFF1F2433)
private val PageBg = Color(0xFF181D2A)
private val FieldBg = Color(0xFF2B3144)
private val Muted = Color(0xFF9AA4B8)
private val Accent = Color(0xFF4CC2FF)
private val Divider = Color(0x1FFFFFFF)

private enum class SidePanel { FAVORITES, HISTORY, EXTENSIONS, SOURCE }

/** Tabs drawn in the window's title bar, like the Windows 11 browser. */
@Composable
fun BrowserTabStrip(session: BrowserSession, strings: BrowserStrings, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val count = session.tabs.size.coerceAtLeast(1)
        val tabWidth = ((maxWidth - 40.dp) / count).coerceIn(56.dp, 220.dp)
        Row(
            modifier = Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            session.tabs.forEachIndexed { index, tab ->
                key(tab.id) {
                    BrowserTabItem(
                        tab = tab,
                        strings = strings,
                        active = index == session.activeIndex,
                        width = tabWidth,
                        onSelect = { session.select(index) },
                        onClose = { session.closeTab(tab) }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(start = 4.dp, bottom = 4.dp)
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { session.newTab() }
                    .semantics { contentDescription = strings.newTab }
                    .testTag("browser_new_tab"),
                contentAlignment = Alignment.Center
            ) { PlusGlyph() }
        }
    }
}

@Composable
private fun BrowserTabItem(
    tab: BrowserTab,
    strings: BrowserStrings,
    active: Boolean,
    width: Dp,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .width(width)
            .height(32.dp)
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .background(if (active) ToolbarBg else if (hovered) Color(0x14FFFFFF) else Color.Transparent)
            .clickable(interactionSource = hover, indication = null, onClick = onSelect)
            .testTag("browser_tab")
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            val icon = tab.favicon
            when {
                tab.isLoading && !tab.isNewTab -> CircularProgressIndicator(color = Accent, strokeWidth = 1.5.dp, modifier = Modifier.size(12.dp))
                icon != null -> Image(icon.asImageBitmap(), null, Modifier.size(16.dp))
                else -> GlobeGlyph(14.dp, if (active) Color.White else Muted)
            }
        }
        Text(
            text = when {
                tab.isNewTab -> strings.newTab
                tab.title.isNotBlank() -> tab.title
                else -> displayHost(tab.url)
            },
            color = if (active) Color.White else Color(0xFFC9D1E0),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        if (active || hovered || width >= 120.dp) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onClose)
                    .semantics { contentDescription = strings.close }
                    .testTag("browser_tab_close"),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Close, null, tint = Color(0xFFC9D1E0), modifier = Modifier.size(14.dp)) }
        }
    }
}

/** Everything below the title bar: toolbar, favorites bar, page, panels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserContent(session: BrowserSession, strings: BrowserStrings) {
    val focusManager = LocalFocusManager.current
    val tab = session.activeTab ?: return
    var panel by remember { mutableStateOf<SidePanel?>(null) }
    var findOpen by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf("") }
    val addressFocus = remember { FocusRequester() }
    session.strings = strings

    // Minimized windows leave the composition: pause the page (video, timers) until restored
    DisposableEffect(session) {
        session.resume()
        onDispose { session.pause() }
    }

    val openSource = {
        session.viewSource(tab) { html -> source = html.take(300_000); panel = SidePanel.SOURCE }
    }

    // Windows browser keyboard shortcuts (physical keyboard)
    val shortcuts: (KeyEvent) -> Boolean = { e ->
        val ctrl = e.isCtrlPressed
        val shift = e.isShiftPressed
        val active = session.activeTab
        when {
            active == null -> false
            ctrl && e.keyCode == KeyEvent.KEYCODE_T -> { session.newTab(); addressFocus.requestFocus(); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_W -> { session.closeTab(active); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_TAB -> { session.nextTab(if (shift) -1 else 1); true }
            (ctrl && e.keyCode == KeyEvent.KEYCODE_L) || e.keyCode == KeyEvent.KEYCODE_F6 -> { addressFocus.requestFocus(); true }
            (ctrl && e.keyCode == KeyEvent.KEYCODE_R) || e.keyCode == KeyEvent.KEYCODE_F5 -> { session.reloadOrStop(active); true }
            e.isAltPressed && e.keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> { session.back(active); true }
            e.isAltPressed && e.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> { session.forward(active); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_F -> { findOpen = true; true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_D -> { session.toggleBookmark(active); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_H -> { panel = SidePanel.HISTORY; true }
            ctrl && shift && e.keyCode == KeyEvent.KEYCODE_O -> { panel = SidePanel.FAVORITES; true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_U -> { openSource(); true }
            e.keyCode == KeyEvent.KEYCODE_F12 || (ctrl && shift && e.keyCode == KeyEvent.KEYCODE_I) -> { session.toggleInspect(active); true }
            e.keyCode == KeyEvent.KEYCODE_ESCAPE && (findOpen || panel != null) -> {
                if (findOpen) { findOpen = false; session.clearFind(active) } else panel = null
                true
            }
            else -> false
        }
    }
    session.onShortcut = shortcuts

    ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) shortcuts(it.nativeKeyEvent) else false }
    ) {
        Toolbar(
            session = session,
            tab = tab,
            strings = strings,
            addressFocus = addressFocus,
            onPanel = { panel = if (panel == it) null else it },
            onFind = { findOpen = true },
            onViewSource = { openSource() },
        )
        if (session.bookmarks.isNotEmpty()) FavoritesBar(session) { url ->
            focusManager.clearFocus()
            session.navigate(tab, url)
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (tab.isNewTab) {
                NewTabPage(session, strings) { input -> session.navigate(tab, input) }
            } else {
                key(tab.id) {
                    AndroidView(
                        factory = { ctx ->
                            session.webViewFor(tab, ctx).also { (it.parent as? ViewGroup)?.removeView(it) }
                        },
                        modifier = Modifier.fillMaxSize().testTag("browser_page")
                    )
                }
            }
            if (findOpen) FindBar(session, tab, strings, Modifier.align(Alignment.TopEnd)) {
                findOpen = false
                session.clearFind(tab)
            }
            panel?.let { p ->
                SidePanelFrame(
                    title = when (p) {
                        SidePanel.FAVORITES -> strings.favorites
                        SidePanel.HISTORY -> strings.history
                        SidePanel.EXTENSIONS -> strings.extensions
                        SidePanel.SOURCE -> strings.viewSource
                    },
                    wide = p == SidePanel.SOURCE,
                    strings = strings,
                    onClose = { panel = null },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    when (p) {
                        SidePanel.FAVORITES -> FavoritesPanel(session, strings) { session.navigate(tab, it); panel = null }
                        SidePanel.HISTORY -> HistoryPanel(session, strings) { session.navigate(tab, it); panel = null }
                        SidePanel.EXTENSIONS -> ExtensionsPanel(session, strings) { url -> session.newTab(url); panel = null }
                        SidePanel.SOURCE -> SourcePanel(source)
                    }
                }
            }
        }
    }

    }

    BrowserPrompts(session, strings)

    session.fullscreenView?.let { view ->
        Dialog(
            onDismissRequest = { session.exitFullscreen() },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            AndroidView(
                factory = { view.also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize().background(Color.Black)
            )
        }
    }
}

@Composable
private fun Toolbar(
    session: BrowserSession,
    tab: BrowserTab,
    strings: BrowserStrings,
    addressFocus: FocusRequester,
    onPanel: (SidePanel) -> Unit,
    onFind: () -> Unit,
    onViewSource: () -> Unit,
) {
    Box {
        Row(
            modifier = Modifier.fillMaxWidth().height(42.dp).background(ToolbarBg).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ToolbarButton(strings.back, enabled = tab.canGoBack || !tab.isNewTab, tag = "browser_back", onClick = { session.back(tab) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp), tint = it)
            }
            ToolbarButton(strings.forward, enabled = tab.canGoForward, tag = "browser_forward", onClick = { session.forward(tab) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp), tint = it)
            }
            ToolbarButton(
                if (tab.isLoading) strings.stop else strings.reload,
                enabled = !tab.isNewTab,
                tag = "browser_reload",
                onClick = { session.reloadOrStop(tab) }
            ) { Icon(if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh, null, Modifier.size(18.dp), tint = it) }
            AddressBar(session, tab, strings, addressFocus, Modifier.weight(1f).padding(horizontal = 6.dp))
            ToolbarButton(strings.extensions, tag = "browser_extensions", onClick = { onPanel(SidePanel.EXTENSIONS) }) { PuzzleGlyph(it) }
            ToolbarButton(strings.favorites, tag = "browser_favorites", onClick = { onPanel(SidePanel.FAVORITES) }) {
                Icon(Icons.Default.Star, null, Modifier.size(18.dp), tint = it)
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                ToolbarButton(strings.settingsAndMore, tag = "browser_menu", onClick = { menu = true }) { DotsGlyph(it) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Color(0xFF263048)).widthIn(min = 240.dp)) {
                    MenuRow(strings.newTabShortcut, "Ctrl+T") { menu = false; session.newTab(); addressFocus.requestFocus() }
                    MenuRow(strings.favorites, "Ctrl+Shift+O") { menu = false; onPanel(SidePanel.FAVORITES) }
                    MenuRow(strings.history, "Ctrl+H") { menu = false; onPanel(SidePanel.HISTORY) }
                    MenuRow(strings.extensions, "") { menu = false; onPanel(SidePanel.EXTENSIONS) }
                    HorizontalDivider(color = Divider)
                    MenuRow(strings.findOnPage, "Ctrl+F", enabled = !tab.isNewTab) { menu = false; onFind() }
                    MenuRow((if (tab.desktopMode) "✓  " else "") + strings.desktopSite, "") {
                        menu = false
                        session.setDesktopMode(tab, !tab.desktopMode)
                    }
                    HorizontalDivider(color = Divider)
                    MenuRow(strings.inspect, "F12", enabled = !tab.isNewTab) { menu = false; session.toggleInspect(tab) }
                    MenuRow(strings.viewSource, "Ctrl+U", enabled = !tab.isNewTab) { menu = false; onViewSource() }
                    HorizontalDivider(color = Divider)
                    Text(strings.searchEngine, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp))
                    SearchEngine.entries.forEach { engine ->
                        MenuRow((if (session.settings.searchEngine == engine) "✓  " else "     ") + engine.label, "") {
                            menu = false
                            session.updateSettings { it.copy(searchEngine = engine) }
                        }
                    }
                }
            }
        }
        if (tab.isLoading && !tab.isNewTab) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(tab.progress.coerceIn(5, 100) / 100f)
                    .height(2.dp)
                    .background(Accent)
            )
        }
    }
}

@Composable
private fun AddressBar(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings, focus: FocusRequester, modifier: Modifier) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf(TextFieldValue("")) }
    LaunchedEffect(tab.id, tab.url, focused) {
        if (!focused) value = TextFieldValue(if (tab.isNewTab) "" else prettyUrl(tab.url))
    }
    val secure = tab.url.startsWith("https://")
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(FieldBg)
            .border(1.dp, if (focused) Accent else Color.Transparent, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            tab.isNewTab || focused -> Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(15.dp))
            secure -> Icon(Icons.Default.Lock, null, tint = Muted, modifier = Modifier.size(14.dp))
            else -> Text(strings.notSecure, color = Color(0xFFFFB454), fontSize = 11.sp)
        }
        Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
            if (value.text.isEmpty()) Text(strings.addressHint, color = Muted, fontSize = 13.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = {
                    session.navigate(tab, value.text)
                    focusManager.clearFocus()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged { state ->
                        if (state.isFocused && !focused) {
                            val full = if (tab.isNewTab) "" else tab.url
                            value = TextFieldValue(full, TextRange(0, full.length))
                        }
                        focused = state.isFocused
                    }
                    .onPreviewKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) {
                            session.navigate(tab, value.text)
                            focusManager.clearFocus()
                            true
                        } else false
                    }
                    .testTag("browser_address")
            )
        }
        if (!tab.isNewTab) {
            val saved = session.isBookmarked(tab.url)
            ToolbarButton(if (saved) strings.removeFavorite else strings.addFavorite, size = 26.dp, tag = "browser_star", onClick = { session.toggleBookmark(tab) }) {
                Icon(if (saved) Icons.Default.Star else Icons.Outlined.Star, null, Modifier.size(16.dp), tint = if (saved) Accent else it)
            }
        }
    }
}

private fun prettyUrl(url: String) = url.removePrefix("https://").removeSuffix("/")

@Composable
private fun FavoritesBar(session: BrowserSession, onOpen: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(30.dp).background(ToolbarBg).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(session.bookmarks) { b ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onOpen(b.url) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SiteBadge(b.url, 14.dp)
                Text(
                    b.title, color = Color(0xFFDCE2EE), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp).padding(start = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewTabPage(session: BrowserSession, strings: BrowserStrings, onGo: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val tiles = session.bookmarks.take(8).ifEmpty {
        listOf(
            Bookmark("Google", "https://www.google.com"),
            Bookmark("YouTube", "https://www.youtube.com"),
            Bookmark("Wikipedia", "https://www.wikipedia.org"),
            Bookmark("GitHub", "https://github.com"),
        )
    }
    Column(
        modifier = Modifier.fillMaxSize().background(PageBg).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))
        Row(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(FieldBg)
                .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(23.dp))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text(strings.addressHint, color = Muted, fontSize = 14.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onGo(query) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { e ->
                            if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) { onGo(query); true } else false
                        }
                        .testTag("ntp_search")
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 600.dp)
        ) {
            tiles.forEach { b ->
                Column(
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onGo(b.url) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF262C3D)),
                        contentAlignment = Alignment.Center
                    ) { SiteBadge(b.url, 26.dp) }
                    Text(
                        b.title, color = Color(0xFFDCE2EE), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                    )
                }
            }
        }
    }
}

/** Letter badge for a site, coloured from its host so each site keeps its colour. */
@Composable
private fun SiteBadge(url: String, size: Dp) {
    val host = displayHost(url)
    val palette = listOf(0xFF3B82F6, 0xFFEF4444, 0xFF10B981, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6, 0xFF6366F1)
    val color = Color(palette[(host.hashCode() and 0x7fffffff) % palette.size])
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(host.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FindBar(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings, modifier: Modifier, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = modifier
            .padding(8.dp)
            .width(340.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF262C3D))
            .border(1.dp, Divider, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("browser_find"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(strings.findOnPage, color = Muted, fontSize = 13.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it; session.find(tab, it) },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                cursorBrush = SolidColor(Accent),
                keyboardActions = KeyboardActions(onDone = { session.findNext(tab, true) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
        Text(
            if (query.isEmpty()) "" else if (tab.findMatches == 0) strings.noMatches else "${tab.findActive}/${tab.findMatches}",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)
        )
        ToolbarButton("↑", size = 28.dp, onClick = { session.findNext(tab, false) }) { Icon(Icons.Default.KeyboardArrowUp, null, tint = it) }
        ToolbarButton("↓", size = 28.dp, onClick = { session.findNext(tab, true) }) { Icon(Icons.Default.KeyboardArrowDown, null, tint = it) }
        ToolbarButton(strings.close, size = 28.dp, onClick = onClose) { Icon(Icons.Default.Close, null, Modifier.size(16.dp), tint = it) }
    }
}

@Composable
private fun SidePanelFrame(
    title: String,
    wide: Boolean,
    strings: BrowserStrings,
    onClose: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val width = if (wide) (maxWidth * 0.7f).coerceAtLeast(360.dp) else 340.dp.coerceAtMost(maxWidth)
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .background(Color(0xFF1B2030))
                .border(1.dp, Divider)
                .testTag("browser_panel")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                ToolbarButton(strings.close, onClick = onClose) { Icon(Icons.Default.Close, null, Modifier.size(16.dp), tint = it) }
            }
            HorizontalDivider(color = Divider)
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
private fun FavoritesPanel(session: BrowserSession, strings: BrowserStrings, onOpen: (String) -> Unit) {
    if (session.bookmarks.isEmpty()) {
        Text(strings.noFavorites, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(vertical = 4.dp)) {
        items(session.bookmarks) { b ->
            PanelRow(b.title, displayHost(b.url), b.url, onOpen) { session.removeBookmark(b) }
        }
    }
}

@Composable
private fun HistoryPanel(session: BrowserSession, strings: BrowserStrings, onOpen: (String) -> Unit) {
    var filter by remember { mutableStateOf("") }
    val items = session.history.filter {
        filter.isBlank() || it.title.contains(filter, true) || it.url.contains(filter, true)
    }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(15.dp)).background(FieldBg).padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (filter.isEmpty()) Text(strings.searchHistory, color = Muted, fontSize = 12.sp)
                BasicTextField(
                    value = filter, onValueChange = { filter = it }, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 12.sp), cursorBrush = SolidColor(Accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (session.history.isNotEmpty()) {
                TextButton(onClick = { session.clearHistory() }) { Text(strings.clearHistory, color = Accent, fontSize = 12.sp) }
            }
        }
        if (items.isEmpty()) {
            Text(strings.noHistory, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            return
        }
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) to Calendar.getInstance().get(Calendar.YEAR)
        LazyColumn(Modifier.fillMaxSize()) {
            var lastHeader = ""
            items.forEach { entry ->
                val cal = Calendar.getInstance().apply { timeInMillis = entry.time }
                val header = if ((cal.get(Calendar.DAY_OF_YEAR) to cal.get(Calendar.YEAR)) == today) strings.today else dateFormat.format(Date(entry.time))
                if (header != lastHeader) {
                    lastHeader = header
                    item(key = "h_${header}_${entry.time}") {
                        Text(header, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp))
                    }
                }
                item(key = "e_${entry.time}_${entry.url.hashCode()}") {
                    PanelRow(entry.title, timeFormat.format(Date(entry.time)) + "  ·  " + displayHost(entry.url), entry.url, onOpen, null)
                }
            }
        }
    }
}

@Composable
private fun PanelRow(title: String, subtitle: String, url: String, onOpen: (String) -> Unit, onDelete: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpen(url) }.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SiteBadge(url, 20.dp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) {
            ToolbarButton("", size = 28.dp, onClick = onDelete) { Icon(Icons.Outlined.Delete, null, Modifier.size(16.dp), tint = it) }
        }
    }
}

@Composable
private fun ExtensionsPanel(session: BrowserSession, strings: BrowserStrings, onOpenUrl: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().padding(vertical = 6.dp)) {
        item { SectionLabel(strings.builtInExtensions) }
        items(BuiltInExtension.entries) { ext ->
            ToggleRow(
                title = strings.extensionName(ext),
                subtitle = strings.extensionHint(ext),
                checked = ext in session.settings.enabledExtensions,
                tag = "ext_${ext.name.lowercase()}",
                onToggle = { session.toggleExtension(ext) }
            )
        }
        item {
            SectionLabel(strings.userscripts)
            Text(strings.userscriptsHint, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(6.dp)).background(FieldBg).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (url.isEmpty()) Text(strings.installFromUrl, color = Muted, fontSize = 12.sp)
                    BasicTextField(
                        value = url, onValueChange = { url = it; error = false }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp), cursorBrush = SolidColor(Accent),
                        modifier = Modifier.fillMaxWidth().testTag("userscript_url")
                    )
                }
                TextButton(onClick = { if (url.isNotBlank()) session.fetchScript(url.trim()) { error = true } }) {
                    Text(strings.install, color = Accent, fontSize = 12.sp)
                }
            }
            if (error) Text(strings.scriptDownloadFailed, color = Color(0xFFFF8A80), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
            Text(
                strings.getUserscripts,
                color = Accent,
                fontSize = 12.sp,
                modifier = Modifier.clickable { onOpenUrl("https://greasyfork.org") }.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
        items(session.scripts, key = { it.id }) { script ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ToggleRow(
                        title = script.name + if (script.version.isNotBlank()) "  ${script.version}" else "",
                        subtitle = script.description.ifBlank { (script.matches + script.includes).take(2).joinToString() },
                        checked = script.enabled,
                        tag = "script_${script.id}",
                        onToggle = { session.setScriptEnabled(script, !script.enabled) }
                    )
                }
                ToolbarButton(strings.remove, size = 28.dp, onClick = { session.removeScript(script) }) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(16.dp), tint = it)
                }
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, tag: String, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp)
            if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = Accent),
            modifier = Modifier.padding(start = 8.dp).testTag(tag)
        )
    }
}

@Composable
private fun SourcePanel(source: String) {
    SelectionContainer {
        Text(
            source,
            color = Color(0xFFD6DCE8),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp,
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp)
        )
    }
}

@Composable
private fun BrowserPrompts(session: BrowserSession, strings: BrowserStrings) {
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val p = session.prompt as? BrowserPrompt.FileChooser
        p?.callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        session.prompt = null
    }
    when (val p = session.prompt) {
        is BrowserPrompt.FileChooser -> LaunchedEffect(p) {
            runCatching { chooser.launch(p.intent) }.onFailure {
                p.callback.onReceiveValue(null)
                session.prompt = null
            }
        }
        is BrowserPrompt.InstallScript -> AlertDialog(
            onDismissRequest = { session.prompt = null },
            containerColor = Color(0xFF232A3B),
            title = { Text(strings.installScriptTitle, color = Color.White, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.script.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (p.script.description.isNotBlank()) Text(p.script.description, color = Muted, fontSize = 12.sp)
                    Text(strings.installScriptBody(p.script.name), color = Color(0xFFDCE2EE), fontSize = 12.sp)
                    val sites = (p.script.matches + p.script.includes).take(4)
                    if (sites.isNotEmpty()) Text(sites.joinToString("\n"), color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = { session.installScript(p.script); session.prompt = null }, modifier = Modifier.testTag("install_script")) {
                    Text(strings.install, color = Accent)
                }
            },
            dismissButton = { TextButton(onClick = { session.prompt = null }) { Text(strings.cancel, color = Muted) } }
        )
        null -> Unit
    }
}

@Composable
private fun MenuRow(label: String, shortcut: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        enabled = enabled,
        text = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = if (enabled) Color.White else Color(0x66FFFFFF), fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (shortcut.isNotEmpty()) Text(shortcut, color = Muted, fontSize = 11.sp)
            }
        },
        onClick = onClick
    )
}

@Composable
private fun ToolbarButton(
    description: String,
    enabled: Boolean = true,
    size: Dp = 32.dp,
    tag: String? = null,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(if (hovered && enabled) Color(0x1AFFFFFF) else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = hover, indication = null, onClick = onClick)
            .semantics { contentDescription = description }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center
    ) { content(if (enabled) Color(0xFFE6EAF2) else Color(0x55FFFFFF)) }
}

// ---- Small drawn glyphs (icons not in the core icon set) ----

@Composable
private fun PlusGlyph() {
    Canvas(Modifier.size(14.dp)) {
        val s = 1.4.dp.toPx()
        drawLine(Color(0xFFE6EAF2), Offset(size.width / 2, 1f), Offset(size.width / 2, size.height - 1f), s)
        drawLine(Color(0xFFE6EAF2), Offset(1f, size.height / 2), Offset(size.width - 1f, size.height / 2), s)
    }
}

@Composable
private fun DotsGlyph(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val r = 1.3.dp.toPx()
        for (i in -1..1) drawCircle(tint, r, Offset(size.width / 2 + i * 5.dp.toPx(), size.height / 2))
    }
}

/** Extensions button: a puzzle piece outline. */
@Composable
private fun PuzzleGlyph(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.15f, h * 0.3f)
            lineTo(w * 0.38f, h * 0.3f)
            cubicTo(w * 0.3f, h * 0.05f, w * 0.62f, h * 0.05f, w * 0.54f, h * 0.3f)
            lineTo(w * 0.76f, h * 0.3f)
            lineTo(w * 0.76f, h * 0.5f)
            cubicTo(w * 1.0f, h * 0.42f, w * 1.0f, h * 0.74f, w * 0.76f, h * 0.66f)
            lineTo(w * 0.76f, h * 0.88f)
            lineTo(w * 0.15f, h * 0.88f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = 1.4.dp.toPx()))
    }
}

/** Default site icon: a globe. */
@Composable
fun GlobeGlyph(size: Dp, tint: Color) {
    Canvas(Modifier.size(size)) {
        val s = 1.1.dp.toPx()
        val r = this.size.minDimension / 2 - s
        val c = center
        drawCircle(tint, r, c, style = Stroke(s))
        drawLine(tint, Offset(c.x - r, c.y), Offset(c.x + r, c.y), s)
        drawOval(tint, Offset(c.x - r * 0.45f, c.y - r), androidx.compose.ui.geometry.Size(r * 0.9f, r * 2), style = Stroke(s))
    }
}

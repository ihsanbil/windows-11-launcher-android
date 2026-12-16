package com.bilhaqtech.win11launcher.browser

import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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

// Windows 11 dark (Mica) neutrals: no tinted navy, so pages and favicons carry the colour.
/** Title bar behind the tabs; the window frame uses it for the browser. */
val BrowserTitleBarColor = Color(0xFF1C1C1C)
private val ToolbarBg = Color(0xFF2B2B2B)
private val PageBg = Color(0xFF202020)
private val FieldBg = Color(0xFF1D1D1D)
private val FieldBorder = Color(0xFF3B3B3B)
private val Surface = Color(0xFF2C2C2C)
private val SurfaceBorder = Color(0xFF3F3F3F)
private val Hover = Color(0x0FFFFFFF)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFFCFCFCF)
private val Muted = Color(0xFF9D9D9D)
private val Accent = Color(0xFF4CC2FF)
private val Line = Color(0x14FFFFFF)

private enum class SidePanel { FAVORITES, HISTORY, EXTENSIONS, SOURCE, PROFILE }

// ---------------------------------------------------------------------------------------------
// Tabs (in the window title bar)
// ---------------------------------------------------------------------------------------------

@Composable
fun BrowserTabStrip(session: BrowserSession, strings: BrowserStrings, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val count = session.tabs.size.coerceAtLeast(1)
        val tabWidth = ((maxWidth - 44.dp) / count).coerceIn(64.dp, 240.dp)
        Row(
            modifier = Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            session.tabs.forEachIndexed { index, tab ->
                key(tab.id) {
                    val active = index == session.activeIndex
                    val nextActive = index + 1 == session.activeIndex
                    BrowserTabItem(
                        tab = tab,
                        session = session,
                        strings = strings,
                        active = active,
                        // Windows draws a hairline between inactive neighbours only
                        separator = !active && !nextActive && index != session.tabs.lastIndex,
                        width = tabWidth,
                        onSelect = { session.select(index) },
                        onClose = { session.closeTab(tab) }
                    )
                }
            }
            IconButtonSmall(
                icon = Icons.Outlined.Add,
                description = strings.newTab,
                size = 30.dp,
                iconSize = 16.dp,
                tag = "browser_new_tab",
                modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
            ) { session.newTab() }
        }
    }
}

@Composable
private fun BrowserTabItem(
    tab: BrowserTab,
    session: BrowserSession,
    strings: BrowserStrings,
    active: Boolean,
    separator: Boolean,
    width: Dp,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val bg by animateColorAsState(
        when {
            active -> ToolbarBg
            hovered -> Color(0xFF262626)
            else -> Color.Transparent
        }, label = "tabBg"
    )
    Box(Modifier.width(width).height(34.dp)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(bg)
                .clickable(interactionSource = hover, indication = null, onClick = onSelect)
                .testTag("browser_tab")
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                when {
                    tab.isLoading && !tab.isNewTab ->
                        CircularProgressIndicator(color = Accent, strokeWidth = 1.6.dp, modifier = Modifier.size(13.dp))
                    tab.isNewTab -> Icon(Icons.Outlined.Public, null, tint = if (active) TextPrimary else Muted, modifier = Modifier.size(15.dp))
                    else -> SiteIcon(session, tab.url, 16.dp, tab.favicon)
                }
            }
            Text(
                text = when {
                    tab.isNewTab -> strings.newTab
                    tab.title.isNotBlank() -> tab.title
                    else -> displayHost(tab.url)
                },
                color = if (active) TextPrimary else TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            if (active || hovered || width >= 120.dp) {
                IconButtonSmall(Icons.Outlined.Close, strings.close, size = 22.dp, iconSize = 13.dp, tag = "browser_tab_close", onClick = onClose)
            }
        }
        if (separator) {
            Box(Modifier.align(Alignment.CenterEnd).width(1.dp).height(16.dp).background(Color(0x22FFFFFF)))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Window content
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserContent(session: BrowserSession, strings: BrowserStrings) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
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
    val openDownloads = {
        runCatching { context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        Unit
    }

    // Desktop browser keyboard shortcuts (physical keyboard)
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
            e.isAltPressed && e.keyCode == KeyEvent.KEYCODE_HOME -> { session.navigate(active, ""); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_F -> { findOpen = true; true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_D -> { session.toggleBookmark(active); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_H -> { panel = SidePanel.HISTORY; true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_J -> { openDownloads(); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_P -> { session.print(active, context); true }
            ctrl && shift && e.keyCode == KeyEvent.KEYCODE_O -> { panel = SidePanel.FAVORITES; true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_U -> { openSource(); true }
            ctrl && (e.keyCode == KeyEvent.KEYCODE_EQUALS || e.keyCode == KeyEvent.KEYCODE_PLUS) -> { session.setZoom(active, active.zoom + 10); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_MINUS -> { session.setZoom(active, active.zoom - 10); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_0 -> { session.setZoom(active, 100); true }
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
                openPanel = panel,
                onPanel = { panel = if (panel == it) null else it },
                onFind = { findOpen = true },
                onViewSource = { openSource() },
                onDownloads = openDownloads,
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
                            SidePanel.PROFILE -> strings.profile
                        },
                        icon = when (p) {
                            SidePanel.FAVORITES -> Icons.Outlined.CollectionsBookmark
                            SidePanel.HISTORY -> Icons.Outlined.History
                            SidePanel.EXTENSIONS -> Icons.Outlined.Extension
                            SidePanel.SOURCE -> Icons.Outlined.Code
                            SidePanel.PROFILE -> Icons.Outlined.Person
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
                            SidePanel.PROFILE -> ProfilePanel(session, strings)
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

// ---------------------------------------------------------------------------------------------
// Toolbar
// ---------------------------------------------------------------------------------------------

@Composable
private fun Toolbar(
    session: BrowserSession,
    tab: BrowserTab,
    strings: BrowserStrings,
    addressFocus: FocusRequester,
    openPanel: SidePanel?,
    onPanel: (SidePanel) -> Unit,
    onFind: () -> Unit,
    onViewSource: () -> Unit,
    onDownloads: () -> Unit,
) {
    val context = LocalContext.current
    Box {
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).background(ToolbarBg).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ToolButton(Icons.AutoMirrored.Outlined.ArrowBack, strings.back, enabled = tab.canGoBack || !tab.isNewTab, tag = "browser_back") { session.back(tab) }
            ToolButton(Icons.AutoMirrored.Outlined.ArrowForward, strings.forward, enabled = tab.canGoForward, tag = "browser_forward") { session.forward(tab) }
            ToolButton(
                if (tab.isLoading && !tab.isNewTab) Icons.Outlined.Close else Icons.Outlined.Refresh,
                if (tab.isLoading) strings.stop else strings.reload,
                enabled = !tab.isNewTab,
                tag = "browser_reload"
            ) { session.reloadOrStop(tab) }
            ToolButton(Icons.Outlined.Home, strings.home, tag = "browser_home") { session.navigate(tab, "") }

            AddressBar(session, tab, strings, addressFocus, Modifier.weight(1f).padding(horizontal = 6.dp))

            ToolButton(Icons.Outlined.Extension, strings.extensions, selected = openPanel == SidePanel.EXTENSIONS, tag = "browser_extensions") { onPanel(SidePanel.EXTENSIONS) }
            ToolButton(Icons.Outlined.CollectionsBookmark, strings.favorites, selected = openPanel == SidePanel.FAVORITES, tag = "browser_favorites") { onPanel(SidePanel.FAVORITES) }
            ToolButton(Icons.Outlined.FileDownload, strings.downloads, tag = "browser_downloads", onClick = onDownloads)
            Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(Line))
            ProfileButton(session, strings, selected = openPanel == SidePanel.PROFILE) { onPanel(SidePanel.PROFILE) }

            var menu by remember { mutableStateOf(false) }
            Box {
                ToolButton(Icons.Outlined.MoreHoriz, strings.settingsAndMore, selected = menu, tag = "browser_menu") { menu = true }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = RoundedCornerShape(8.dp),
                    containerColor = Surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
                    modifier = Modifier.widthIn(min = 280.dp)
                ) {
                    MenuRow(Icons.Outlined.Add, strings.newTabShortcut, "Ctrl+T") { menu = false; session.newTab(); addressFocus.requestFocus() }
                    MenuDivider()
                    ZoomRow(strings, tab.zoom, enabled = !tab.isNewTab) { session.setZoom(tab, it) }
                    MenuDivider()
                    MenuRow(Icons.Outlined.CollectionsBookmark, strings.favorites, "Ctrl+Shift+O") { menu = false; onPanel(SidePanel.FAVORITES) }
                    MenuRow(Icons.Outlined.History, strings.history, "Ctrl+H") { menu = false; onPanel(SidePanel.HISTORY) }
                    MenuRow(Icons.Outlined.FileDownload, strings.downloads, "Ctrl+J") { menu = false; onDownloads() }
                    MenuRow(Icons.Outlined.Extension, strings.extensions, "") { menu = false; onPanel(SidePanel.EXTENSIONS) }
                    MenuDivider()
                    MenuRow(Icons.Outlined.Print, strings.print, "Ctrl+P", enabled = !tab.isNewTab) { menu = false; session.print(tab, context) }
                    MenuRow(Icons.Outlined.FindInPage, strings.findOnPage, "Ctrl+F", enabled = !tab.isNewTab) { menu = false; onFind() }
                    MenuRow(Icons.Outlined.DesktopWindows, strings.desktopSite, "", checked = tab.desktopMode) {
                        menu = false
                        session.setDesktopMode(tab, !tab.desktopMode)
                    }
                    MenuDivider()
                    MenuLabel(strings.developerTools)
                    MenuRow(Icons.Outlined.BugReport, strings.inspect, "F12", enabled = !tab.isNewTab) { menu = false; session.toggleInspect(tab) }
                    MenuRow(Icons.Outlined.Code, strings.viewSource, "Ctrl+U", enabled = !tab.isNewTab) { menu = false; onViewSource() }
                    MenuDivider()
                    MenuLabel(strings.searchEngine)
                    SearchEngine.entries.forEach { engine ->
                        MenuRow(Icons.Outlined.Search, engine.label, "", checked = session.settings.searchEngine == engine) {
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
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(Color(0x0DFFFFFF)))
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
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color(0xFF1A1A1A) else if (hovered) Color(0xFF232323) else FieldBg)
            .border(1.dp, if (focused) Accent else FieldBorder, RoundedCornerShape(16.dp))
            .clickable(interactionSource = hover, indication = null) { focus.requestFocus() }
    ) {
        Row(Modifier.fillMaxSize().padding(start = 4.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            // Site information chip, like the desktop browsers
            Box(
                Modifier.size(28.dp).clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                when {
                    tab.isNewTab || focused -> Icon(Icons.Outlined.Search, null, tint = Muted, modifier = Modifier.size(16.dp))
                    secure -> Icon(Icons.Outlined.Lock, null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    else -> Icon(Icons.Outlined.Info, strings.notSecure, tint = Color(0xFFFFB454), modifier = Modifier.size(15.dp))
                }
            }
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty()) Text(strings.addressHint, color = Muted, fontSize = 13.sp, maxLines = 1)
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    textStyle = TextStyle(color = if (focused) TextPrimary else TextSecondary, fontSize = 13.sp),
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
            if (!tab.isNewTab && tab.zoom != 100) {
                Text("${tab.zoom}%", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
            if (!tab.isNewTab) {
                val saved = session.isBookmarked(tab.url)
                IconButtonSmall(
                    icon = if (saved) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    description = if (saved) strings.removeFavorite else strings.addFavorite,
                    tint = if (saved) Accent else TextSecondary,
                    size = 28.dp,
                    iconSize = 17.dp,
                    tag = "browser_star"
                ) { session.toggleBookmark(tab) }
            }
        }
    }
}

private fun prettyUrl(url: String) = url.removePrefix("https://").removeSuffix("/")

@Composable
private fun ProfileButton(session: BrowserSession, strings: BrowserStrings, selected: Boolean, onClick: () -> Unit) {
    HoverBox(selected = selected, onClick = onClick, modifier = Modifier.size(34.dp).semantics { contentDescription = strings.profile }.testTag("browser_profile")) {
        AccountAvatar(session, 22.dp)
        // Small sync status dot, like desktop browsers show on the profile button
        val dot = when {
            session.account == null -> null
            session.syncState == BrowserSession.SyncState.ERROR || session.syncState == BrowserSession.SyncState.NEEDS_SIGN_IN -> Color(0xFFFFB454)
            else -> null
        }
        if (dot != null) Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(7.dp).clip(CircleShape).background(dot))
    }
}

@Composable
private fun AccountAvatar(session: BrowserSession, size: Dp) {
    val account = session.account
    val photo = session.accountPhoto
    when {
        account != null && photo != null ->
            Image(photo.asImageBitmap(), null, Modifier.size(size).clip(CircleShape))
        account != null -> Box(Modifier.size(size).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Text(account.initial, color = Color(0xFF111111), fontSize = (size.value * 0.48f).sp, fontWeight = FontWeight.SemiBold)
        }
        else -> Box(Modifier.size(size).clip(CircleShape).border(1.dp, Muted, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Person, null, tint = TextSecondary, modifier = Modifier.size(size * 0.7f))
        }
    }
}

@Composable
private fun FavoritesBar(session: BrowserSession, onOpen: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().height(32.dp).background(ToolbarBg).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(session.bookmarks) { b ->
            HoverBox(onClick = { onOpen(b.url) }, modifier = Modifier.height(26.dp)) {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SiteIcon(session, b.url, 14.dp)
                    Text(
                        b.title, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp).padding(start = 7.dp)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// New tab page
// ---------------------------------------------------------------------------------------------

private val DefaultTiles = listOf(
    Bookmark("Google", "https://www.google.com"),
    Bookmark("YouTube", "https://www.youtube.com"),
    Bookmark("Wikipedia", "https://www.wikipedia.org"),
    Bookmark("GitHub", "https://github.com"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewTabPage(session: BrowserSession, strings: BrowserStrings, onGo: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val tiles = remember(session.bookmarks.size, session.history.size) {
        (session.bookmarks + session.topSites() + DefaultTiles)
            .distinctBy { displayHost(it.url) }
            .take(8)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(PageBg)) {
        val top = (maxHeight * 0.22f).coerceIn(24.dp, 160.dp)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(top))
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .shadow(if (focused) 10.dp else 4.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF2D2D2D))
                    .border(1.dp, if (focused) Accent else Color(0xFF3A3A3A), RoundedCornerShape(24.dp))
                    .padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(strings.addressHint, color = Muted, fontSize = 14.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(Accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onGo(query) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { e ->
                                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER) { onGo(query); true } else false
                            }
                            .testTag("ntp_search")
                    )
                }
                // Which engine answers, so it's never a surprise
                Text(
                    session.settings.searchEngine.label,
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x14FFFFFF)).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(36.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 640.dp)
            ) {
                tiles.forEach { b -> ShortcutTile(session, b) { onGo(b.url) } }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShortcutTile(session: BrowserSession, b: Bookmark, onClick: () -> Unit) {
    LaunchedEffect(b.url) { session.prefetchIcon(b.url) }
    HoverBox(onClick = onClick, modifier = Modifier.width(104.dp).height(100.dp).testTag("ntp_tile")) {
        Column(Modifier.fillMaxSize().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2E2E2E)).border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { SiteIcon(session, b.url, 26.dp) }
            Text(
                b.title, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp, start = 6.dp, end = 6.dp)
            )
        }
    }
}

/**
 * A site's real favicon when the browser has seen it; otherwise a quiet monogram,
 * so lists don't turn into a wall of coloured circles.
 */
@Composable
private fun SiteIcon(session: BrowserSession, url: String, size: Dp, live: Bitmap? = null) {
    val bitmap = live ?: session.siteIcon(url)
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), null, Modifier.size(size).clip(RoundedCornerShape(size * 0.18f)))
    } else {
        val letter = displayHost(url).firstOrNull()?.uppercase() ?: ""
        if (letter.isEmpty()) {
            Icon(Icons.Outlined.Public, null, tint = Muted, modifier = Modifier.size(size))
        } else Box(
            Modifier.size(size).clip(RoundedCornerShape(size * 0.25f)).background(Color(0xFF3A3A3A)),
            contentAlignment = Alignment.Center
        ) {
            Text(letter, color = TextPrimary, fontSize = (size.value * 0.55f).sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Find bar and side panels
// ---------------------------------------------------------------------------------------------

@Composable
private fun FindBar(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings, modifier: Modifier, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier = modifier
            .padding(10.dp)
            .width(360.dp)
            .shadow(12.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(Surface)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(8.dp))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("browser_find"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.FindInPage, null, tint = Muted, modifier = Modifier.size(16.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(strings.findOnPage, color = Muted, fontSize = 13.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it; session.find(tab, it) },
                singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp),
                cursorBrush = SolidColor(Accent),
                keyboardActions = KeyboardActions(onDone = { session.findNext(tab, true) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
        Text(
            if (query.isEmpty()) "" else if (tab.findMatches == 0) strings.noMatches else "${tab.findActive}/${tab.findMatches}",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp)
        )
        IconButtonSmall(Icons.Outlined.KeyboardArrowUp, "Previous", size = 28.dp, iconSize = 18.dp) { session.findNext(tab, false) }
        IconButtonSmall(Icons.Outlined.KeyboardArrowDown, "Next", size = 28.dp, iconSize = 18.dp) { session.findNext(tab, true) }
        IconButtonSmall(Icons.Outlined.Close, strings.close, size = 28.dp, iconSize = 15.dp, onClick = onClose)
    }
}

@Composable
private fun SidePanelFrame(
    title: String,
    icon: ImageVector,
    wide: Boolean,
    strings: BrowserStrings,
    onClose: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxHeight().padding(8.dp)) {
        val width = if (wide) (maxWidth * 0.7f).coerceAtLeast(360.dp) else 360.dp.coerceAtMost(maxWidth)
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .shadow(16.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(Surface)
                .border(1.dp, SurfaceBorder, RoundedCornerShape(8.dp))
                .testTag("browser_panel")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
                IconButtonSmall(Icons.Outlined.Close, strings.close, size = 30.dp, iconSize = 16.dp, onClick = onClose)
            }
            HorizontalDivider(color = Line)
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
private fun EmptyState(icon: ImageVector, text: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color(0xFF5A5A5A), modifier = Modifier.size(36.dp))
        Text(text, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun FavoritesPanel(session: BrowserSession, strings: BrowserStrings, onOpen: (String) -> Unit) {
    if (session.bookmarks.isEmpty()) {
        EmptyState(Icons.Outlined.StarOutline, strings.noFavorites)
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(4.dp)) {
        items(session.bookmarks) { b ->
            PanelRow(session, b.title, displayHost(b.url), b.url, onOpen, onDelete = { session.removeBookmark(b) })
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
            SearchField(filter, strings.searchHistory, Modifier.weight(1f)) { filter = it }
            if (session.history.isNotEmpty()) {
                IconButtonSmall(Icons.Outlined.Delete, strings.clearHistory, size = 32.dp, iconSize = 17.dp, modifier = Modifier.padding(start = 6.dp)) {
                    session.clearHistory()
                }
            }
        }
        if (items.isEmpty()) {
            EmptyState(Icons.Outlined.History, strings.noHistory)
            return
        }
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) to Calendar.getInstance().get(Calendar.YEAR)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            var lastHeader = ""
            items.forEach { entry ->
                val cal = Calendar.getInstance().apply { timeInMillis = entry.time }
                val header = if ((cal.get(Calendar.DAY_OF_YEAR) to cal.get(Calendar.YEAR)) == today) strings.today else dateFormat.format(Date(entry.time))
                if (header != lastHeader) {
                    lastHeader = header
                    item(key = "h_${header}_${entry.time}") { SectionLabel(header) }
                }
                item(key = "e_${entry.time}_${entry.url.hashCode()}") {
                    PanelRow(session, entry.title, displayHost(entry.url), entry.url, onOpen, null, trailing = timeFormat.format(Date(entry.time)))
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, hint: String, modifier: Modifier, onChange: (String) -> Unit) {
    Row(
        modifier.height(32.dp).clip(RoundedCornerShape(6.dp)).background(FieldBg).border(1.dp, FieldBorder, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, tint = Muted, modifier = Modifier.size(15.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, color = Muted, fontSize = 12.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp), cursorBrush = SolidColor(Accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PanelRow(
    session: BrowserSession,
    title: String,
    subtitle: String,
    url: String,
    onOpen: (String) -> Unit,
    onDelete: (() -> Unit)?,
    trailing: String = "",
) {
    HoverBox(onClick = { onOpen(url) }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            SiteIcon(session, url, 18.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailing.isNotEmpty()) Text(trailing, color = Muted, fontSize = 11.sp)
            if (onDelete != null) IconButtonSmall(Icons.Outlined.Delete, "", size = 28.dp, iconSize = 16.dp, onClick = onDelete)
        }
    }
}

private fun BuiltInExtension.icon(): ImageVector = when (this) {
    BuiltInExtension.AD_BLOCKER -> Icons.Outlined.Block
    BuiltInExtension.DARK_MODE -> Icons.Outlined.DarkMode
    BuiltInExtension.VIDEO_SPEED -> Icons.Outlined.Speed
    BuiltInExtension.ALLOW_COPY -> Icons.Outlined.ContentCopy
}

@Composable
private fun ExtensionsPanel(session: BrowserSession, strings: BrowserStrings, onOpenUrl: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().padding(vertical = 4.dp)) {
        item { SectionLabel(strings.builtInExtensions) }
        items(BuiltInExtension.entries) { ext ->
            ExtensionRow(
                icon = ext.icon(),
                title = strings.extensionName(ext),
                subtitle = strings.extensionHint(ext),
                checked = ext in session.settings.enabledExtensions,
                tag = "ext_${ext.name.lowercase()}",
                onToggle = { session.toggleExtension(ext) }
            )
        }
        item {
            SectionLabel(strings.userscripts)
            Text(strings.userscriptsHint, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(6.dp)).background(FieldBg)
                        .border(1.dp, FieldBorder, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (url.isEmpty()) Text(strings.installFromUrl, color = Muted, fontSize = 12.sp)
                    BasicTextField(
                        value = url, onValueChange = { url = it; error = false }, singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp), cursorBrush = SolidColor(Accent),
                        modifier = Modifier.fillMaxWidth().testTag("userscript_url")
                    )
                }
                AccentButton(strings.install, Modifier.padding(start = 8.dp)) {
                    if (url.isNotBlank()) session.fetchScript(url.trim()) { error = true }
                }
            }
            if (error) Text(strings.scriptDownloadFailed, color = Color(0xFFFF99A4), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
            HoverBox(onClick = { onOpenUrl("https://greasyfork.org") }, modifier = Modifier.padding(horizontal = 6.dp)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.getUserscripts, color = Accent, fontSize = 12.sp)
                    Icon(Icons.Outlined.OpenInNew, null, tint = Accent, modifier = Modifier.padding(start = 6.dp).size(13.dp))
                }
            }
        }
        items(session.scripts, key = { it.id }) { script ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ExtensionRow(
                        icon = Icons.Outlined.Code,
                        title = script.name + if (script.version.isNotBlank()) "  ${script.version}" else "",
                        subtitle = script.description.ifBlank { (script.matches + script.includes).take(2).joinToString() },
                        checked = script.enabled,
                        tag = "script_${script.id}",
                        onToggle = { session.setScriptEnabled(script, !script.enabled) }
                    )
                }
                IconButtonSmall(Icons.Outlined.Delete, strings.remove, size = 28.dp, iconSize = 16.dp, modifier = Modifier.padding(end = 6.dp)) {
                    session.removeScript(script)
                }
            }
        }
    }
}

@Composable
private fun ExtensionRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, tag: String, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).background(if (checked) Accent.copy(alpha = 0.14f) else Color(0x0FFFFFFF)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = if (checked) Accent else TextSecondary, modifier = Modifier.size(17.dp)) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.sp)
            if (subtitle.isNotBlank()) Text(subtitle, color = Muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        FluentToggle(checked, tag, onToggle)
    }
}

/** Windows 11 toggle switch: outlined when off, accent-filled with a dark knob when on. */
@Composable
private fun FluentToggle(checked: Boolean, tag: String, onToggle: () -> Unit) {
    val knob by animateDpAsState(if (checked) 22.dp else 4.dp, label = "knob")
    Box(
        Modifier
            .size(40.dp, 20.dp)
            .clip(CircleShape)
            .background(if (checked) Accent else Color.Transparent)
            .border(1.dp, if (checked) Accent else Color(0xFFA0A0A0), CircleShape)
            .clickable(onClick = onToggle)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .testTag(tag)
    ) {
        Box(
            Modifier
                .offset(x = knob)
                .align(Alignment.CenterStart)
                .size(if (checked) 14.dp else 12.dp)
                .clip(CircleShape)
                .background(if (checked) Color(0xFF101010) else Color(0xFFCFCFCF))
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp))
}

@Composable
private fun SourcePanel(source: String) {
    SelectionContainer {
        Text(
            source,
            color = Color(0xFFD6D6D6),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 15.sp,
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Google account, sync, backup / restore
// ---------------------------------------------------------------------------------------------

@Composable
private fun ProfilePanel(session: BrowserSession, strings: BrowserStrings) {
    val context = LocalContext.current
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        when (val outcome = GoogleAuth.resultFromIntent(context, result.data)) {
            is GoogleAuth.Outcome.Token -> session.onSignedIn(outcome.accessToken)
            is GoogleAuth.Outcome.Failed ->
                if (result.resultCode != android.app.Activity.RESULT_CANCELED) Toast.makeText(context, strings.signInFailed, Toast.LENGTH_SHORT).show()
            else -> Unit
        }
    }
    val signIn = {
        GoogleAuth.authorize(context, session.account?.email) { outcome ->
            when (outcome) {
                is GoogleAuth.Outcome.Token -> session.onSignedIn(outcome.accessToken)
                is GoogleAuth.Outcome.NeedsUser -> runCatching {
                    consent.launch(IntentSenderRequest.Builder(outcome.intent.intentSender).build())
                }
                is GoogleAuth.Outcome.Failed ->
                    Toast.makeText(context, strings.signInFailed + ": " + outcome.message, Toast.LENGTH_LONG).show()
            }
        }
    }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(session.exportData().toByteArray()) } != null
        }.getOrDefault(false)
        if (ok) Toast.makeText(context, strings.backupDone, Toast.LENGTH_SHORT).show()
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
        val ok = text != null && session.importData(text)
        Toast.makeText(context, if (ok) strings.restoreDone else strings.restoreFailed, Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        val account = session.account
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(session, 52.dp)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    account?.name?.ifBlank { null } ?: account?.email ?: strings.profileGuest,
                    color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (account != null) Text(account.email, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (account == null) {
            Text(strings.signInPitch, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(14.dp))
            AccentButton(strings.signInWithGoogle, Modifier.fillMaxWidth().testTag("google_sign_in")) { signIn() }
            Text(strings.syncScope, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 10.dp))
        } else {
            SyncStatusCard(session, strings, onSignInAgain = { signIn() })
            Spacer(Modifier.height(8.dp))
            ActionRow(Icons.AutoMirrored.Outlined.Logout, strings.signOut, "google_sign_out") { session.signOut() }
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Line)
        Text(strings.profileLocalNote, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        ActionRow(Icons.Outlined.FileUpload, strings.backupData, "profile_backup") { backup.launch("browser-backup.json") }
        ActionRow(Icons.Outlined.FileDownload, strings.restoreData, "profile_restore") { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
    }
}

@Composable
private fun SyncStatusCard(session: BrowserSession, strings: BrowserStrings, onSignInAgain: () -> Unit) {
    val state = session.syncState
    val last = session.account?.lastSync ?: 0L
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0x0AFFFFFF)).border(1.dp, Line, RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val (icon, tint) = when (state) {
            BrowserSession.SyncState.SYNCING -> Icons.Outlined.Sync to Accent
            BrowserSession.SyncState.IDLE -> (if (last > 0) Icons.Outlined.CloudDone else Icons.Outlined.Cloud) to (if (last > 0) Color(0xFF6CCB5F) else Muted)
            else -> Icons.Outlined.CloudOff to Color(0xFFFFB454)
        }
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                when (state) {
                    BrowserSession.SyncState.SYNCING -> strings.syncing
                    BrowserSession.SyncState.NEEDS_SIGN_IN -> strings.signInAgain
                    BrowserSession.SyncState.ERROR -> strings.syncFailed
                    BrowserSession.SyncState.IDLE -> if (last > 0) strings.syncedAt(timeFormat.format(Date(last))) else strings.notSyncedYet
                },
                color = TextPrimary, fontSize = 13.sp
            )
            if (state == BrowserSession.SyncState.ERROR && session.syncError.isNotBlank()) {
                Text(session.syncError, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (state == BrowserSession.SyncState.NEEDS_SIGN_IN) {
            AccentButton(strings.signInWithGoogle, onClick = onSignInAgain)
        } else {
            IconButtonSmall(Icons.Outlined.Sync, strings.syncNow, enabled = state != BrowserSession.SyncState.SYNCING, size = 30.dp, iconSize = 18.dp, tag = "sync_now") {
                session.syncNow()
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    HoverBox(onClick = onClick, modifier = Modifier.fillMaxWidth().height(40.dp).testTag(tag)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            Text(label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------------------------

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
            containerColor = Surface,
            shape = RoundedCornerShape(8.dp),
            icon = { Icon(Icons.Outlined.Extension, null, tint = Accent) },
            title = { Text(strings.installScriptTitle, color = TextPrimary, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.script.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (p.script.description.isNotBlank()) Text(p.script.description, color = Muted, fontSize = 12.sp)
                    Text(strings.installScriptBody(p.script.name), color = TextSecondary, fontSize = 12.sp)
                    val sites = (p.script.matches + p.script.includes).take(4)
                    if (sites.isNotEmpty()) Text(sites.joinToString("\n"), color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                AccentButton(strings.install, Modifier.testTag("install_script")) { session.installScript(p.script); session.prompt = null }
            },
            dismissButton = { TextButton(onClick = { session.prompt = null }) { Text(strings.cancel, color = TextSecondary) } }
        )
        null -> Unit
    }
}

// ---------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    shortcut: String,
    enabled: Boolean = true,
    checked: Boolean = false,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier
            .padding(horizontal = 4.dp)
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (hovered && enabled) Hover else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = hover, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tint = if (enabled) TextSecondary else Color(0x55FFFFFF)
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            label,
            color = if (enabled) TextPrimary else Color(0x66FFFFFF),
            fontSize = 13.sp,
            modifier = Modifier.weight(1f).padding(start = 12.dp)
        )
        if (checked) Icon(Icons.Outlined.Check, null, tint = Accent, modifier = Modifier.size(16.dp))
        if (shortcut.isNotEmpty()) Text(shortcut, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun MenuDivider() = HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 4.dp))

@Composable
private fun MenuLabel(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(start = 14.dp, top = 2.dp, bottom = 4.dp))
}

@Composable
private fun ZoomRow(strings: BrowserStrings, zoom: Int, enabled: Boolean, onZoom: (Int) -> Unit) {
    Row(
        Modifier.padding(horizontal = 4.dp).fillMaxWidth().height(36.dp).padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(16.dp))
        Text(strings.zoom, color = if (enabled) TextPrimary else Color(0x66FFFFFF), fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
        IconButtonSmall(Icons.Outlined.Remove, strings.zoomOut, enabled = enabled, size = 28.dp, iconSize = 16.dp) { onZoom(zoom - 10) }
        Text("$zoom%", color = TextPrimary, fontSize = 12.sp, modifier = Modifier.width(44.dp).padding(horizontal = 4.dp), maxLines = 1)
        IconButtonSmall(Icons.Outlined.Add, strings.zoomIn, enabled = enabled, size = 28.dp, iconSize = 16.dp) { onZoom(zoom + 10) }
    }
}

@Composable
private fun AccentButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier
            .height(32.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (hovered) Color(0xFF47B1E8) else Accent)
            .clickable(interactionSource = hover, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color(0xFF0A0A0A), fontSize = 13.sp, fontWeight = FontWeight.Medium) }
}

/** Subtle Windows-style hover / pressed background for any clickable area. */
@Composable
private fun HoverBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                when {
                    selected -> Color(0x14FFFFFF)
                    hovered && enabled -> Hover
                    else -> Color.Transparent
                }
            )
            .clickable(enabled = enabled, interactionSource = hover, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    tag: String? = null,
    onClick: () -> Unit,
) {
    HoverBox(
        onClick = onClick,
        selected = selected,
        enabled = enabled,
        modifier = Modifier
            .size(34.dp)
            .semantics { contentDescription = description }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Icon(icon, null, tint = if (enabled) TextSecondary else Color(0x4DFFFFFF), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun IconButtonSmall(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = TextSecondary,
    size: Dp = 28.dp,
    iconSize: Dp = 16.dp,
    tag: String? = null,
    onClick: () -> Unit,
) {
    HoverBox(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Icon(icon, null, tint = if (enabled) tint else Color(0x4DFFFFFF), modifier = Modifier.size(iconSize))
    }
}

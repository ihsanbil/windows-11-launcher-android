package com.bilhaqtech.win11launcher.browser

import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.Toast
import com.bilhaqtech.win11launcher.HomeEvents
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.material.icons.outlined.CheckCircle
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
import androidx.compose.material.icons.outlined.InstallDesktop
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
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.OndemandVideo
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
import androidx.compose.ui.zIndex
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
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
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

private enum class SidePanel { FAVORITES, READING_LIST, HISTORY, EXTENSIONS, SOURCE, PROFILE, READING_MODE, ACCESSIBILITY }

// ---------------------------------------------------------------------------------------------
// Tabs (in the window title bar)
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserTabStrip(session: BrowserSession, strings: BrowserStrings, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Links, text and files dropped on the tab strip open in a new tab
    val dropTarget = remember(session) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val e = event.toAndroidDragEvent()
                val item = e.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return false
                if (item.uri != null) context.findActivity()?.requestDragAndDropPermissions(e)
                session.openDropped(item.uri, item.text)
                return true
            }
        }
    }
    BoxWithConstraints(
        modifier
            .fillMaxHeight()
            .dragAndDropTarget(shouldStartDragAndDrop = { it.mimeTypes().isNotEmpty() }, target = dropTarget)
    ) {
        val visible = session.tabs.count { !it.pinned && session.groupOf(it)?.collapsed != true }.coerceAtLeast(1)
        val pinnedWidth = 40.dp * session.tabs.count { it.pinned }
        val chipsWidth = 56.dp * session.groups.size
        val tabWidth = ((maxWidth - 44.dp - pinnedWidth - chipsWidth) / visible).coerceIn(64.dp, 240.dp)
        Row(
            modifier = Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            var shownGroup: Long? = null
            session.tabs.forEachIndexed { index, tab ->
                val group = session.groupOf(tab)
                if (group != null && group.id != shownGroup) {
                    shownGroup = group.id
                    key("g${group.id}") { GroupChip(session, group, strings) }
                }
                if (group?.collapsed == true) return@forEachIndexed
                key(tab.id) {
                    val active = index == session.activeIndex
                    val nextActive = index + 1 == session.activeIndex
                    BrowserTabItem(
                        tab = tab,
                        session = session,
                        strings = strings,
                        active = active,
                        group = group,
                        // Windows draws a hairline between inactive neighbours only
                        separator = !active && !nextActive && index != session.tabs.lastIndex,
                        width = if (tab.pinned) 40.dp else tabWidth,
                        onSelect = { session.select(tab) },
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

/** Opens [onMenu] on a right click (mouse / touchpad) as well as on long press. */
private fun Modifier.onSecondaryClick(onMenu: () -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent()
            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                e.changes.forEach { it.consume() }
                onMenu()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrowserTabItem(
    tab: BrowserTab,
    session: BrowserSession,
    strings: BrowserStrings,
    active: Boolean,
    group: TabGroup?,
    separator: Boolean,
    width: Dp,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    var menu by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when {
            active -> ToolbarBg
            hovered -> Color(0xFF262626)
            else -> Color.Transparent
        }, label = "tabBg"
    )
    val groupColor = group?.let { Color(it.color.argb) }
    Box(Modifier.width(width).height(34.dp)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(bg)
                .onSecondaryClick { menu = true }
                .combinedClickable(interactionSource = hover, indication = null, onLongClick = { menu = true }, onClick = onSelect)
                .testTag(if (tab.pinned) "browser_tab_pinned" else "browser_tab")
                .padding(start = if (tab.pinned) 0.dp else 12.dp, end = if (tab.pinned) 0.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (tab.pinned) Arrangement.Center else Arrangement.Start
        ) {
            // Tabs asleep under Memory Saver look faded until they are opened again
            Box(Modifier.size(16.dp).alpha(if (tab.sleeping) 0.4f else 1f), contentAlignment = Alignment.Center) {
                when {
                    tab.isLoading && !tab.isNewTab ->
                        CircularProgressIndicator(color = Accent, strokeWidth = 1.6.dp, modifier = Modifier.size(13.dp))
                    tab.isNewTab -> Icon(Icons.Outlined.Public, null, tint = if (active) TextPrimary else Muted, modifier = Modifier.size(15.dp))
                    tab.isInternal -> Icon(PortalPage.icon(tab.url), null, tint = Accent, modifier = Modifier.size(15.dp))
                    else -> SiteIcon(session, tab.url, 16.dp, tab.favicon)
                }
            }
            if (!tab.pinned) {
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
                if (tab.audible || tab.muted) {
                    IconButtonSmall(
                        if (tab.muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                        if (tab.muted) strings.unmuteSite else strings.muteSite,
                        size = 22.dp, iconSize = 14.dp, tag = "browser_tab_audio"
                    ) { session.toggleMute(tab) }
                }
                if (active || hovered || width >= 120.dp) {
                    IconButtonSmall(Icons.Outlined.Close, strings.close, size = 22.dp, iconSize = 13.dp, tag = "browser_tab_close", onClick = onClose)
                }
            }
        }
        if (tab.pinned && (tab.audible || tab.muted)) {
            Icon(
                if (tab.muted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp, null,
                tint = TextSecondary,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(10.dp)
            )
        }
        if (groupColor != null) {
            // Group colour runs under its tabs, as in desktop browsers
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(groupColor))
        }
        if (separator) {
            Box(Modifier.align(Alignment.CenterEnd).width(1.dp).height(16.dp).background(Color(0x22FFFFFF)))
        }
        TabMenu(session, tab, strings, expanded = menu) { menu = false }
    }
}

@Composable
private fun TabMenu(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings, expanded: Boolean, onDismiss: () -> Unit) {
    FluentMenu(expanded = expanded, onDismiss = onDismiss) {
        val act = { f: () -> Unit -> { onDismiss(); f() } }
        MenuRow(Icons.Outlined.Add, strings.newTabRight, "", onClick = act { session.newTab(after = tab) })
        MenuRow(Icons.Outlined.Refresh, strings.reload, "", enabled = !tab.isNewTab, onClick = act { session.select(tab); session.reloadOrStop(tab) })
        MenuRow(Icons.Outlined.ContentCopy, strings.duplicateTab, "", enabled = !tab.isNewTab, onClick = act { session.duplicate(tab) })
        MenuRow(Icons.Outlined.PushPin, if (tab.pinned) strings.unpinTab else strings.pinTab, "", onClick = act { session.setPinned(tab, !tab.pinned) })
        MenuRow(
            if (tab.muted) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
            if (tab.muted) strings.unmuteSite else strings.muteSite, "",
            onClick = act { session.toggleMute(tab) }
        )
        MenuDivider()
        MenuRow(Icons.Outlined.Tab, strings.addToNewGroup, "", onClick = act { session.addToNewGroup(tab) })
        session.groups.filter { it.id != tab.groupId }.forEach { g ->
            MenuRow(Icons.Outlined.Circle, "${strings.addToGroup}: ${g.name.ifBlank { strings.unnamedGroup }}", "", tint = Color(g.color.argb), onClick = act { session.addToGroup(tab, g) })
        }
        if (tab.groupId != null) MenuRow(Icons.Outlined.Remove, strings.removeFromGroup, "", onClick = act { session.removeFromGroup(tab) })
        MenuDivider()
        MenuRow(Icons.AutoMirrored.Outlined.PlaylistAdd, strings.addToReadingList, "", enabled = !tab.isNewTab && !session.isInReadingList(tab.url), onClick = act { session.addToReadingList(tab) })
        MenuDivider()
        MenuRow(Icons.Outlined.Close, strings.close, "Ctrl+W", onClick = act { session.closeTab(tab) })
        MenuRow(Icons.Outlined.Close, strings.closeOtherTabs, "", enabled = session.tabs.size > 1, onClick = act { session.closeOtherTabs(tab) })
        MenuRow(Icons.Outlined.Close, strings.closeTabsRight, "", enabled = session.tabs.last() !== tab, onClick = act { session.closeTabsToRight(tab) })
        MenuRow(Icons.Outlined.Restore, strings.reopenClosedTab, "Ctrl+Shift+T", enabled = session.canReopenClosedTab, onClick = act { session.reopenClosedTab() })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupChip(session: BrowserSession, group: TabGroup, strings: BrowserStrings) {
    var menu by remember { mutableStateOf(false) }
    val color = Color(group.color.argb)
    Box(Modifier.height(34.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .padding(bottom = 2.dp)
                .height(22.dp)
                .widthIn(min = 22.dp, max = 160.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color)
                .onSecondaryClick { menu = true }
                .combinedClickable(onLongClick = { menu = true }) { session.toggleCollapsed(group) }
                .semantics { contentDescription = group.name.ifBlank { strings.unnamedGroup } }
                .testTag("browser_group")
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (group.name.isNotBlank()) {
                Text(group.name, color = Color(0xFF111111), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (group.collapsed) {
                Text(
                    session.tabsIn(group).size.toString(),
                    color = Color(0xFF111111), fontSize = 11.sp,
                    modifier = Modifier.padding(start = if (group.name.isNotBlank()) 6.dp else 0.dp)
                )
            }
        }
        FluentMenu(expanded = menu, onDismiss = { menu = false }) {
            var name by remember(group.id) { mutableStateOf(group.name) }
            Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).width(220.dp)) {
                SearchField(name, strings.groupName, Modifier.fillMaxWidth().testTag("group_name"), icon = null) {
                    name = it.take(40)
                    group.name = name
                }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GroupColor.entries.forEach { c ->
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(c.argb))
                            .border(2.dp, if (c == group.color) TextPrimary else Color.Transparent, CircleShape)
                            .clickable { group.color = c }
                    )
                }
            }
            MenuDivider()
            MenuRow(Icons.Outlined.Add, strings.newTabRight, "") { menu = false; session.newTab(after = session.tabsIn(group).last()) }
            MenuRow(Icons.Outlined.LayersClear, strings.ungroup, "") { menu = false; session.ungroup(group) }
            MenuRow(Icons.Outlined.Close, strings.closeGroup, "") { menu = false; session.closeGroup(group) }
        }
    }
}

/** Windows 11 style context / overflow menu surface. */
@Composable
private fun FluentMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        containerColor = Surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, SurfaceBorder),
        modifier = Modifier.widthIn(min = 240.dp),
        content = content
    )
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
            ctrl && shift && e.keyCode == KeyEvent.KEYCODE_T -> { session.reopenClosedTab(); true }
            ctrl && shift && e.keyCode == KeyEvent.KEYCODE_N -> { if (session.profile.kind != ProfileKind.GUEST) session.onOpenProfile(BrowserProfile.Incognito); true }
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
            shift && e.keyCode == KeyEvent.KEYCODE_ESCAPE -> { session.showTaskManager = true; true }
            e.keyCode == KeyEvent.KEYCODE_ESCAPE && (findOpen || panel != null) -> {
                if (findOpen) { findOpen = false; session.clearFind(active) } else panel = null
                true
            }
            else -> false
        }
    }
    session.onShortcut = shortcuts
    LaunchedEffect(session.showProfilePanel) {
        if (session.showProfilePanel) { panel = SidePanel.PROFILE; session.showProfilePanel = false }
    }

    ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PageBg)
                .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) shortcuts(it.nativeKeyEvent) else false }
        ) {
            if (session.appMode) WebAppBar(session, tab, strings) else Toolbar(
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
            if (session.bookmarks.isNotEmpty() && !session.appMode) FavoritesBar(session) { url ->
                focusManager.clearFocus()
                session.navigate(tab, url)
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (tab.isNewTab) {
                    NewTabPage(session, strings) { input -> session.navigate(tab, input) }
                } else if (tab.isInternal) {
                    PortalInternalPage(session, tab, strings)
                } else {
                    key(tab.id, tab.renderer) {
                        AndroidView(
                            factory = { ctx ->
                                session.webViewFor(tab, ctx).also { (it.parent as? ViewGroup)?.removeView(it) }
                            },
                            modifier = Modifier.fillMaxSize().testTag("browser_page")
                        )
                    }
                    tab.loadError?.let { LoadErrorPage(session, tab, it, strings) }
                }
                if (findOpen) FindBar(session, tab, strings, Modifier.align(Alignment.TopEnd)) {
                    findOpen = false
                    session.clearFind(tab)
                }
                panel?.let { p ->
                    SidePanelFrame(
                        title = when (p) {
                            SidePanel.FAVORITES -> strings.favorites
                            SidePanel.READING_LIST -> strings.readingList
                            SidePanel.HISTORY -> strings.history
                            SidePanel.EXTENSIONS -> strings.extensions
                            SidePanel.SOURCE -> strings.viewSource
                            SidePanel.PROFILE -> strings.profile
                            SidePanel.READING_MODE -> a11yStrings(strings).readingMode
                            SidePanel.ACCESSIBILITY -> a11yStrings(strings).accessibility
                        },
                        icon = when (p) {
                            SidePanel.FAVORITES -> Icons.Outlined.CollectionsBookmark
                            SidePanel.READING_LIST -> Icons.AutoMirrored.Outlined.ChromeReaderMode
                            SidePanel.HISTORY -> Icons.Outlined.History
                            SidePanel.EXTENSIONS -> Icons.Outlined.Extension
                            SidePanel.SOURCE -> Icons.Outlined.Code
                            SidePanel.PROFILE -> Icons.Outlined.Person
                            SidePanel.READING_MODE -> Icons.AutoMirrored.Outlined.MenuBook
                            SidePanel.ACCESSIBILITY -> Icons.Outlined.AccessibilityNew
                        },
                        wide = p == SidePanel.SOURCE,
                        strings = strings,
                        onClose = { panel = null },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        when (p) {
                            SidePanel.FAVORITES -> FavoritesPanel(session, strings) { session.navigate(tab, it); panel = null }
                            SidePanel.READING_LIST -> ReadingListPanel(session, strings) { session.navigate(tab, it); panel = null }
                            SidePanel.HISTORY -> HistoryPanel(session, strings) { session.navigate(tab, it); panel = null }
                            SidePanel.EXTENSIONS -> ExtensionsPanel(session, strings) { url -> session.newTab(url); panel = null }
                            SidePanel.SOURCE -> SourcePanel(source)
                            SidePanel.PROFILE -> ProfilePanel(session, strings)
                            SidePanel.READING_MODE -> ReadingModePanel(session, tab, strings)
                            SidePanel.ACCESSIBILITY -> AccessibilityPanel(session, strings) { panel = SidePanel.READING_MODE }
                        }
                    }
                }
            }
        }
    }

    BrowserPrompts(session, strings)
    if (session.showCast) CastDialog(session, tab, strings) { session.showCast = false }
    if (session.showTaskManager) TaskManagerDialog(session, strings) { session.showTaskManager = false }

    session.fullscreenView?.let { view ->
        Dialog(
            onDismissRequest = { session.exitFullscreen() },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            FullscreenDialogWindow()
            AndroidView(
                factory = { view.also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize().background(Color.Black)
            )
        }
    }
}

/** The host name of a site, as the name of an app made from it. */
fun webAppName(url: String): String =
    runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() } ?: url

/** An installed site's slim bar: back, reload, and a way out to the full browser. */
@Composable
private fun WebAppBar(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings) {
    Row(
        Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 6.dp).testTag("web_app_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AppBarButton(Icons.AutoMirrored.Outlined.ArrowBack, strings.back, tab.canGoBack) { session.back(tab) }
        AppBarButton(Icons.Outlined.Refresh, strings.reload, true) { session.reloadOrStop(tab) }
        Text(
            webAppName(tab.url), color = Color(0xFF9AA4B2), fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
        )
        AppBarButton(Icons.Outlined.OpenInNew, strings.openInPortal, true) { HomeEvents.openUrl.tryEmit(tab.url) }
    }
}

@Composable
private fun AppBarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Icon(
        icon, contentDescription = label, tint = if (enabled) Color.White else Color(0x55FFFFFF),
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).padding(6.dp).size(16.dp)
    )
}

/**
 * A dialog window stops at the status and navigation bar areas even while they are hidden, which
 * left the tab strip and the taskbar showing around a full-screen video: cover the whole display.
 */
@Composable
private fun FullscreenDialogWindow() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.setBackgroundDrawable(android.graphics.Color.BLACK.toDrawable())
        window.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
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
                    if (session.profile.kind != ProfileKind.GUEST) {
                        MenuRow(Icons.Outlined.VisibilityOff, strings.newIncognitoWindow, "Ctrl+Shift+N") { menu = false; session.onOpenProfile(BrowserProfile.Incognito) }
                    }
                    MenuDivider()
                    ZoomRow(strings, tab.zoom, enabled = !tab.isNewTab) { session.setZoom(tab, it) }
                    MenuDivider()
                    MenuRow(Icons.Outlined.CollectionsBookmark, strings.favorites, "Ctrl+Shift+O") { menu = false; onPanel(SidePanel.FAVORITES) }
                    MenuRow(Icons.AutoMirrored.Outlined.ChromeReaderMode, strings.readingList, "") { menu = false; onPanel(SidePanel.READING_LIST) }
                    MenuRow(Icons.Outlined.History, strings.history, "Ctrl+H") { menu = false; onPanel(SidePanel.HISTORY) }
                    MenuRow(Icons.Outlined.Restore, strings.reopenClosedTab, "Ctrl+Shift+T", enabled = session.canReopenClosedTab) { menu = false; session.reopenClosedTab() }
                    MenuRow(Icons.Outlined.FileDownload, strings.downloads, "Ctrl+J") { menu = false; onDownloads() }
                    MenuRow(Icons.Outlined.Extension, strings.extensions, "") { menu = false; onPanel(SidePanel.EXTENSIONS) }
                    MenuDivider()
                    MenuRow(Icons.AutoMirrored.Outlined.PlaylistAdd, strings.addToReadingList, "", enabled = !tab.isNewTab && !session.isInReadingList(tab.url)) {
                        menu = false
                        session.addToReadingList(tab)
                    }
                    MenuRow(Icons.Outlined.Print, strings.print, "Ctrl+P", enabled = !tab.isNewTab) { menu = false; session.print(tab, context) }
                    MenuRow(Icons.Outlined.FindInPage, strings.findOnPage, "Ctrl+F", enabled = !tab.isNewTab) { menu = false; onFind() }
                    if (PageTranslate.isTranslated(tab.url)) {
                        MenuRow(Icons.Outlined.Translate, strings.showOriginal, "") { menu = false; session.showOriginal(tab) }
                    } else {
                        MenuRow(Icons.Outlined.Translate, strings.translate, "", enabled = PageTranslate.canTranslate(tab.url)) { menu = false; session.translate(tab) }
                    }
                    MenuRow(Icons.Outlined.Cast, strings.cast, "") { menu = false; session.showCast = true }
                    MenuRow(Icons.Outlined.InstallDesktop, strings.installApp, "", enabled = !tab.isNewTab && !tab.isInternal && !session.isIncognito) {
                        menu = false
                        session.onInstallApp(tab.title.ifBlank { webAppName(tab.url) }, tab.url)
                    }
                    MenuRow(Icons.AutoMirrored.Outlined.MenuBook, a11yStrings(strings).readingMode, "", enabled = !tab.isNewTab && !tab.isInternal) {
                        menu = false
                        onPanel(SidePanel.READING_MODE)
                    }
                    MenuRow(Icons.Outlined.AccessibilityNew, a11yStrings(strings).accessibility, "") { menu = false; onPanel(SidePanel.ACCESSIBILITY) }
                    MenuRow(Icons.Outlined.DesktopWindows, strings.desktopSite, "", checked = tab.desktopMode) {
                        menu = false
                        session.setDesktopMode(tab, !tab.desktopMode)
                    }
                    MenuDivider()
                    MenuLabel(strings.developerTools)
                    MenuRow(Icons.Outlined.Memory, strings.taskManager, "Shift+Esc") { menu = false; session.showTaskManager = true }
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
                    MenuRow(Icons.Outlined.Lightbulb, strings.searchSuggestionsLabel, "", checked = session.settings.searchSuggestions) {
                        session.updateSettings { it.copy(searchSuggestions = !it.searchSuggestions) }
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
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var selected by remember { mutableIntStateOf(-1) }
    var remote by remember { mutableStateOf<List<String>>(emptyList()) }
    var barWidth by remember { mutableIntStateOf(0) }
    LaunchedEffect(tab.id, tab.url, focused) {
        if (!focused) value = TextFieldValue(if (tab.isNewTab) "" else prettyUrl(tab.url))
    }
    // Typed text, not the page address shown when the field gets focus
    val typing = focused && value.text != tab.url && value.text.isNotBlank()
    LaunchedEffect(value.text, typing) {
        remote = emptyList()
        selected = -1
        if (!typing) return@LaunchedEffect
        kotlinx.coroutines.delay(180)
        session.fetchSuggestions(value.text.trim()) { remote = it }
    }
    val suggestions = if (!typing) emptyList() else {
        val local = Omnibox.suggest(value.text, session.tabs, session.bookmarks, session.readingList, session.history, session.settings.searchEngine, strings)
        val engine = session.settings.searchEngine
        val searchRows = remote.map { Suggestion(Suggestion.Kind.SEARCH, it, strings.searchWith(engine.label), addressToUrl(it, engine)) }
        val firstLocal = local.indexOfFirst { it.kind != Suggestion.Kind.SEARCH && it.kind != Suggestion.Kind.ANSWER }
        val at = if (firstLocal == -1) local.size else firstLocal
        (local.take(at) + searchRows + local.drop(at)).distinctBy { it.kind to it.url + it.title }.take(10)
    }
    val scope = OmniboxScope.parse(value.text)?.first

    fun done() { focusManager.clearFocus(); remote = emptyList() }
    fun activate(s: Suggestion) {
        when {
            s.url.startsWith("@") -> value = TextFieldValue(s.url, TextRange(s.url.length))
            s.kind == Suggestion.Kind.ANSWER -> {
                val result = s.title.removePrefix("= ")
                (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                    .setPrimaryClip(android.content.ClipData.newPlainText("result", result))
                Toast.makeText(context, strings.copied, Toast.LENGTH_SHORT).show()
                value = TextFieldValue(result, TextRange(result.length))
            }
            s.kind == Suggestion.Kind.TAB -> { session.tabs.firstOrNull { it.id == s.tabId }?.let { session.select(it) }; done() }
            else -> { session.navigate(tab, s.url); done() }
        }
    }
    fun go() {
        val pick = suggestions.getOrNull(selected)
            ?: suggestions.firstOrNull { scope != null && it.kind != Suggestion.Kind.ANSWER }
        if (pick != null) activate(pick) else if (scope == null) { session.navigate(tab, value.text); done() }
    }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            session.navigate(tab, it)
            done()
        }
    }
    val startVoice = {
        runCatching {
            voice.launch(
                Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, strings.voiceSearch)
            )
        }.onFailure { Toast.makeText(context, strings.voiceUnavailable, Toast.LENGTH_SHORT).show() }
        Unit
    }

    val secure = tab.url.startsWith("https://")
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val open = suggestions.isNotEmpty()
    val shape = if (open) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(32.dp)
            .onGloballyPositioned { barWidth = it.size.width }
            .clip(shape)
            .background(if (focused) Color(0xFF1A1A1A) else if (hovered) Color(0xFF232323) else FieldBg)
            .border(1.dp, if (focused) Accent else FieldBorder, shape)
            .clickable(interactionSource = hover, indication = null) { focus.requestFocus() }
    ) {
        Row(Modifier.fillMaxSize().padding(start = 4.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            // Site information chip, like the desktop browsers
            Box(
                Modifier.size(28.dp).clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                when {
                    scope != null -> Icon(scope.icon(), null, tint = Accent, modifier = Modifier.size(16.dp))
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
                    keyboardActions = KeyboardActions(onGo = { go() }),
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
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (e.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> { go(); true }
                                KeyEvent.KEYCODE_DPAD_DOWN -> { if (open) selected = (selected + 1).coerceAtMost(suggestions.lastIndex); open }
                                KeyEvent.KEYCODE_DPAD_UP -> { if (open) selected = (selected - 1).coerceAtLeast(-1); open }
                                KeyEvent.KEYCODE_TAB -> {
                                    // Completes an @ shortcut
                                    val s = suggestions.firstOrNull { it.url.startsWith("@") }
                                    if (s != null) activate(s)
                                    s != null
                                }
                                KeyEvent.KEYCODE_ESCAPE -> { done(); true }
                                else -> false
                            }
                        }
                        .testTag("browser_address")
                )
            }
            if (!tab.isNewTab && tab.zoom != session.settings.defaultZoom && !focused) {
                Text("${tab.zoom}%", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
            val translated = PageTranslate.isTranslated(tab.url)
            if (!focused && (translated || PageTranslate.shouldOffer(tab.url, tab.pageLanguage, strings.langCode))) {
                IconButtonSmall(
                    icon = Icons.Outlined.Translate,
                    description = if (translated) strings.showOriginal
                        else strings.translatePage(PageTranslate.displayName(strings.langCode, strings.langCode)),
                    tint = if (translated) Accent else TextSecondary,
                    size = 28.dp,
                    iconSize = 17.dp,
                    tag = "browser_translate"
                ) { if (translated) session.showOriginal(tab) else session.translate(tab) }
            }
            if (tab.isNewTab || focused) {
                IconButtonSmall(Icons.Outlined.Mic, strings.voiceSearch, size = 28.dp, iconSize = 17.dp, tag = "browser_voice", onClick = startVoice)
            } else {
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
        if (open) {
            val density = LocalDensity.current
            Popup(
                offset = IntOffset(0, with(density) { 31.dp.roundToPx() }),
                properties = PopupProperties(focusable = false)
            ) {
                Column(
                    Modifier
                        .width(with(density) { barWidth.toDp() })
                        .shadow(12.dp, RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .background(Color(0xFF1A1A1A))
                        .border(1.dp, Accent, RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .padding(vertical = 4.dp)
                        .testTag("omnibox_suggestions")
                ) {
                    suggestions.forEachIndexed { i, s -> SuggestionRow(session, s, i == selected) { activate(s) } }
                }
            }
        }
    }
}

private fun OmniboxScope.icon(): ImageVector = when (this) {
    OmniboxScope.TABS -> Icons.Outlined.Tab
    OmniboxScope.FAVORITES -> Icons.Outlined.StarOutline
    OmniboxScope.HISTORY -> Icons.Outlined.History
    OmniboxScope.READING -> Icons.AutoMirrored.Outlined.ChromeReaderMode
    OmniboxScope.GEMINI, OmniboxScope.CLAUDE -> Icons.Outlined.AutoAwesome
}

@Composable
private fun SuggestionRow(session: BrowserSession, s: Suggestion, selected: Boolean, onClick: () -> Unit) {
    HoverBox(onClick = onClick, selected = selected, modifier = Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 4.dp).testTag("omnibox_row")) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                val icon = when (s.kind) {
                    Suggestion.Kind.ANSWER -> Icons.Outlined.Calculate
                    Suggestion.Kind.TAB -> Icons.Outlined.Tab
                    Suggestion.Kind.FAVORITE -> Icons.Outlined.StarOutline
                    Suggestion.Kind.READING -> Icons.AutoMirrored.Outlined.ChromeReaderMode
                    Suggestion.Kind.AI -> Icons.Outlined.AutoAwesome
                    Suggestion.Kind.SEARCH -> if (s.url.startsWith("@")) OmniboxScope.parse(s.url)?.first?.icon() ?: Icons.Outlined.Search else Icons.Outlined.Search
                    Suggestion.Kind.HISTORY -> null
                }
                if (icon != null) Icon(icon, null, tint = if (s.kind == Suggestion.Kind.AI || s.kind == Suggestion.Kind.ANSWER) Accent else Muted, modifier = Modifier.size(16.dp))
                else SiteIcon(session, s.url, 16.dp)
            }
            Text(
                s.title,
                color = TextPrimary,
                fontSize = if (s.kind == Suggestion.Kind.ANSWER) 15.sp else 13.sp,
                fontWeight = if (s.kind == Suggestion.Kind.ANSWER) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp).weight(1f, fill = false)
            )
            if (s.subtitle.isNotEmpty()) {
                Text(
                    " – ${s.subtitle}",
                    color = if (s.kind == Suggestion.Kind.TAB) Accent else Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun prettyUrl(url: String) = url.removePrefix("https://").removeSuffix("/")

@Composable
private fun ProfileButton(session: BrowserSession, strings: BrowserStrings, selected: Boolean, onClick: () -> Unit) {
    if (session.profile.ephemeral) {
        HoverBox(selected = selected, onClick = onClick, modifier = Modifier.height(30.dp).testTag("browser_profile")) {
            Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (session.isIncognito) Icons.Outlined.VisibilityOff else Icons.Outlined.PersonOutline, null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                Text(if (session.isIncognito) strings.incognito else strings.guest, color = TextPrimary, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        return
    }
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
        if (!session.profile.ephemeral) Box(Modifier.align(Alignment.TopEnd).padding(12.dp).zIndex(1f)) {
            GoogleAppsButton(strings, onGo)
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height((top - 96.dp).coerceAtLeast(16.dp)))
            Image(painterResource(com.bilhaqtech.win11launcher.R.drawable.portal_logo), null, Modifier.size(88.dp))
            Spacer(Modifier.height(20.dp))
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
            if (session.profile.ephemeral) PrivateNotice(session, strings)
            else FlowRow(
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
private fun ReadingListPanel(session: BrowserSession, strings: BrowserStrings, onOpen: (String) -> Unit) {
    if (session.readingList.isEmpty()) {
        EmptyState(Icons.AutoMirrored.Outlined.ChromeReaderMode, strings.noReadingList)
        return
    }
    val (read, unread) = session.readingList.partition { it.read }
    LazyColumn(Modifier.fillMaxSize().padding(4.dp).testTag("reading_list")) {
        listOf(strings.unread to unread, strings.readItems to read).forEach { (label, list) ->
            if (list.isEmpty()) return@forEach
            item(key = "h_$label") { SectionLabel(label) }
            items(list, key = { it.url }) { item ->
                HoverBox(
                    onClick = { session.setRead(item, true); onOpen(item.url) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SiteIcon(session, item.url, 18.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(item.title, color = if (item.read) TextSecondary else TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(displayHost(item.url), color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButtonSmall(
                            if (item.read) Icons.Outlined.MarkEmailUnread else Icons.Outlined.DoneAll,
                            if (item.read) strings.markUnread else strings.markRead,
                            size = 28.dp, iconSize = 16.dp, tag = "reading_toggle"
                        ) { session.setRead(item, !item.read) }
                        IconButtonSmall(Icons.Outlined.Delete, strings.remove, size = 28.dp, iconSize = 16.dp) { session.removeFromReadingList(item) }
                    }
                }
            }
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
private fun SearchField(value: String, hint: String, modifier: Modifier, icon: ImageVector? = Icons.Outlined.Search, onChange: (String) -> Unit) {
    Row(
        modifier.height(32.dp).clip(RoundedCornerShape(6.dp)).background(FieldBg).border(1.dp, FieldBorder, RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, null, tint = Muted, modifier = Modifier.size(15.dp))
        Box(Modifier.weight(1f).padding(start = if (icon != null) 8.dp else 0.dp), contentAlignment = Alignment.CenterStart) {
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
                if (outcome.notConfigured || result.resultCode != android.app.Activity.RESULT_CANCELED) session.startWebSignIn()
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
                // Play services can't sign this build in (no OAuth client, or no Play services):
                // sign in on Google's own page instead, like Chrome
                is GoogleAuth.Outcome.Failed -> session.startWebSignIn()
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

    if (session.profile.ephemeral) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            PrivateNotice(session, strings)
            Spacer(Modifier.height(16.dp))
            OtherProfiles(session, strings)
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        val account = session.account
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(session, 52.dp)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    account?.name?.ifBlank { null } ?: account?.email ?: session.profiles.displayName(session.profile, strings.person),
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
            if (session.webSignInPending) {
                Text(strings.webSignInWaiting, color = Accent, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 10.dp))
            }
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
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Line)
        OtherProfiles(session, strings)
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
            BrowserSession.SyncState.LOCAL_ONLY -> Icons.Outlined.CheckCircle to Color(0xFF6CCB5F)
            else -> Icons.Outlined.CloudOff to Color(0xFFFFB454)
        }
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                when (state) {
                    BrowserSession.SyncState.SYNCING -> strings.syncing
                    BrowserSession.SyncState.NEEDS_SIGN_IN -> strings.signInAgain
                    BrowserSession.SyncState.ERROR -> strings.syncFailed
                    BrowserSession.SyncState.LOCAL_ONLY -> strings.signedInLocal
                    BrowserSession.SyncState.IDLE -> if (last > 0) strings.syncedAt(timeFormat.format(Date(last))) else strings.notSyncedYet
                },
                color = TextPrimary, fontSize = 13.sp
            )
            if (state == BrowserSession.SyncState.LOCAL_ONLY) {
                Text(strings.signedInLocalHint, color = Muted, fontSize = 11.sp, maxLines = 3, modifier = Modifier.testTag("sync_local_only"))
            }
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
// Profiles: "who's using the browser?" picker, avatars, private windows
// ---------------------------------------------------------------------------------------------

/** Window colour behind the tabs of an Incognito / Guest window. */
val PrivateTitleBarColor = Color(0xFF141216)

/**
 * Shown when the browser opens and someone is signed in (or there are several profiles):
 * pick a profile, add one, or browse as a guest. [onOpen]'s flag is true for a profile just added.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserProfilePicker(strings: BrowserStrings, onOpen: (BrowserProfile, Boolean) -> Unit) {
    val context = LocalContext.current
    val profiles = remember { BrowserProfiles(context) }
    var version by remember { mutableIntStateOf(0) }
    val list = remember(version) { profiles.list() }
    var showOnStartup by remember { mutableStateOf(profiles.showOnStartup) }
    ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) {
        Column(
            Modifier.testTag("profile_picker").fillMaxSize().background(PageBg).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Image(
                painterResource(com.bilhaqtech.win11launcher.R.drawable.portal_logo), null,
                Modifier.size(132.dp).testTag("portal_logo")
            )
            Spacer(Modifier.height(18.dp))
            Text(strings.whoIsUsing, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text(strings.whoIsUsingHint, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(32.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 860.dp)
            ) {
                list.forEach { p ->
                    key(p.id) {
                        val account = remember(version) { profiles.account(p) }
                        ProfileCard(
                            title = profiles.displayName(p, strings.person),
                            subtitle = account?.email.orEmpty(),
                            removable = p.id != BrowserProfile.DEFAULT_ID,
                            strings = strings,
                            avatar = { ProfileAvatar(profiles, p, account, 76.dp) },
                            onRemove = { profiles.remove(p); version++ },
                        ) { onOpen(p, false) }
                    }
                }
                ProfileCard(
                    title = strings.addProfile,
                    subtitle = "",
                    removable = false,
                    strings = strings,
                    tag = "profile_add",
                    avatar = {
                        Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0x14FFFFFF)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, null, tint = TextSecondary, modifier = Modifier.size(32.dp))
                        }
                    },
                    onRemove = {},
                ) { onOpen(profiles.add(""), true) }
            }
            Spacer(Modifier.height(36.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HoverBox(onClick = { onOpen(BrowserProfile.Guest, false) }, modifier = Modifier.height(36.dp).testTag("profile_guest")) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PersonOutline, null, tint = Accent, modifier = Modifier.size(18.dp))
                        Text(strings.guestMode, color = Accent, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                Spacer(Modifier.width(24.dp))
                HoverBox(
                    onClick = { showOnStartup = !showOnStartup; profiles.showOnStartup = showOnStartup },
                    modifier = Modifier.height(36.dp).semantics { role = Role.Checkbox; toggleableState = ToggleableState(showOnStartup) }.testTag("profile_show_on_startup")
                ) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                                .background(if (showOnStartup) Accent else Color.Transparent)
                                .border(1.dp, if (showOnStartup) Accent else Muted, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) { if (showOnStartup) Icon(Icons.Outlined.Check, null, tint = Color(0xFF111111), modifier = Modifier.size(14.dp)) }
                        Text(strings.showOnStartup, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileCard(
    title: String,
    subtitle: String,
    removable: Boolean,
    strings: BrowserStrings,
    tag: String = "profile_card",
    avatar: @Composable () -> Unit,
    onRemove: () -> Unit,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier
                .width(168.dp)
                .height(196.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (hovered) Color(0xFF333333) else Surface)
                .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
                .onSecondaryClick { if (removable) menu = true }
                .combinedClickable(interactionSource = hover, indication = null, onLongClick = { if (removable) menu = true }, onClick = onClick)
                .testTag(tag)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            avatar()
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 16.dp))
            if (subtitle.isNotEmpty()) Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        if (removable && hovered) {
            IconButtonSmall(Icons.Outlined.MoreVert, strings.removeProfile, size = 26.dp, iconSize = 16.dp, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) { menu = true }
        }
        FluentMenu(expanded = menu, onDismiss = { menu = false }) {
            MenuRow(Icons.Outlined.Delete, strings.removeProfile, "") { menu = false; onRemove() }
        }
    }
}

/** A profile's picture: Google photo, else its initial on the profile colour, else a person outline. */
@Composable
private fun ProfileAvatar(profiles: BrowserProfiles, profile: BrowserProfile, account: GoogleAccount?, size: Dp) {
    val photo = remember(profile.id, account?.email) { profiles.photo(profile) }
    val initial = account?.initial ?: profile.name.take(1).uppercase()
    when {
        photo != null && account != null -> Image(photo.asImageBitmap(), null, Modifier.size(size).clip(CircleShape))
        initial.isNotBlank() -> Box(Modifier.size(size).clip(CircleShape).background(Color(profile.color.argb)), contentAlignment = Alignment.Center) {
            Text(initial, color = Color(0xFF111111), fontSize = (size.value * 0.44f).sp, fontWeight = FontWeight.SemiBold)
        }
        else -> Box(Modifier.size(size).clip(CircleShape).background(Color(profile.color.argb).copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Person, null, tint = Color(profile.color.argb), modifier = Modifier.size(size * 0.6f))
        }
    }
}

/** Profiles section of the account panel: switch to another profile, add one, browse as a guest. */
@Composable
private fun OtherProfiles(session: BrowserSession, strings: BrowserStrings) {
    val profiles = session.profiles
    SectionLabel(strings.profilesLabel)
    profiles.list().filter { it.id != session.profile.id }.forEach { p ->
        val account = remember(p.id) { profiles.account(p) }
        HoverBox(onClick = { session.onOpenProfile(p) }, modifier = Modifier.fillMaxWidth().height(44.dp).testTag("profile_switch")) {
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(profiles, p, account, 26.dp)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(profiles.displayName(p, strings.person), color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (account != null) Text(account.email, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Outlined.OpenInNew, null, tint = Muted, modifier = Modifier.size(15.dp))
            }
        }
    }
    ActionRow(Icons.Outlined.PersonAdd, strings.addProfileLong, "profile_add_panel") {
        session.onOpenProfile(profiles.add("").also { profiles.lastUsedId = it.id })
    }
    if (session.profile.kind != ProfileKind.GUEST) {
        ActionRow(Icons.Outlined.PersonOutline, strings.guestMode, "profile_guest_panel") { session.onOpenProfile(BrowserProfile.Guest) }
    }
    if (!BrowserProfiles.separateSiteData) {
        Text(strings.sharedSiteDataNote, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Shown on the new tab page of Incognito and Guest windows. */
@Composable
private fun PrivateNotice(session: BrowserSession, strings: BrowserStrings) {
    val incognito = session.isIncognito
    Column(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Surface)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp)).padding(20.dp).testTag("private_notice")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (incognito) Icons.Outlined.VisibilityOff else Icons.Outlined.PersonOutline, null, tint = TextPrimary, modifier = Modifier.size(22.dp))
            Text(
                if (incognito) strings.incognitoTitle else strings.guestTitle,
                color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp)
            )
        }
        Text(
            if (incognito) strings.incognitoBody else strings.guestBody,
            color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp)
        )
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
    tint: Color? = null,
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
        Icon(icon, null, tint = if (enabled) tint ?: TextSecondary else Color(0x55FFFFFF), modifier = Modifier.size(16.dp))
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

// ---------------------------------------------------------------------------------------------
// Cast and task manager
// ---------------------------------------------------------------------------------------------

@Composable
private fun BrowserDialogFrame(
    title: String,
    icon: ImageVector,
    width: Dp,
    tag: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        ProvideTextStyle(LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) {
        Column(
            Modifier
                .width(width)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface)
                .border(1.dp, SurfaceBorder, RoundedCornerShape(8.dp))
                .testTag(tag)
                .padding(bottom = 12.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(18.dp))
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
                IconButtonSmall(Icons.Outlined.Close, title, size = 32.dp, iconSize = 15.dp, onClick = onDismiss)
            }
            content()
        }
        }
    }
}

@Composable
private fun CastDialog(session: BrowserSession, tab: BrowserTab, strings: BrowserStrings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    BrowserDialogFrame(strings.cast.trimEnd('…'), Icons.Outlined.Cast, 400.dp, "cast_dialog", onDismiss) {
        Spacer(Modifier.height(6.dp))
        CastOption(Icons.Outlined.ScreenShare, strings.castScreen, strings.castScreenHint, "cast_screen") {
            onDismiss(); session.castScreen(context)
        }
        CastOption(Icons.Outlined.OndemandVideo, strings.castMedia, strings.castMediaHint, "cast_media", enabled = !tab.isNewTab) {
            onDismiss(); session.castMedia(tab, context)
        }
    }
}

@Composable
private fun CastOption(icon: ImageVector, title: String, hint: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Row(
        Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (hovered && enabled) Hover else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = hover, indication = null, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f)
            .testTag(tag)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = TextSecondary, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.sp)
            Text(hint, color = Muted, fontSize = 11.sp)
        }
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 0 -> "–"
    bytes < 1024 * 1024 -> "${(bytes + 1023) / 1024} KB"
    else -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
private fun TaskManagerDialog(session: BrowserSession, strings: BrowserStrings, onDismiss: () -> Unit) {
    var appMemory by remember { mutableStateOf(-1L) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    // Live figures while the window is open, like a desktop task manager
    LaunchedEffect(Unit) {
        while (true) {
            session.sampleMemory()
            appMemory = withContext(Dispatchers.Default) { runCatching { session.appMemory() }.getOrDefault(-1L) }
            delay(2000)
        }
    }
    BrowserDialogFrame(strings.taskManager, Icons.Outlined.Memory, 560.dp, "task_manager", onDismiss) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(strings.taskColumn, color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text(strings.statusColumn, color = Muted, fontSize = 11.sp, modifier = Modifier.width(96.dp))
            Text(strings.memoryColumn, color = Muted, fontSize = 11.sp, modifier = Modifier.width(80.dp), textAlign = TextAlign.End)
        }
        HorizontalDivider(color = Line)
        TaskRow(Icons.Outlined.Public, strings.browserProcess, "", formatBytes(appMemory), selected = false, tag = "task_row_app") {}
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
            items(session.tabs.filter { !it.isNewTab }, key = { it.id }) { t ->
                val status = when {
                    t === session.activeTab -> strings.tabActive
                    t.sleeping -> strings.tabSleeping
                    else -> strings.tabBackground
                }
                TaskRow(
                    icon = null,
                    title = t.title.ifBlank { displayHost(t.url) },
                    status = status,
                    memory = if (t.sleeping) "0 KB" else formatBytes(t.jsMemory),
                    selected = selectedId == t.id,
                    tag = "task_row",
                    leading = { SiteIcon(session, t.url, 16.dp, t.favicon) },
                ) { selectedId = t.id }
            }
        }
        HorizontalDivider(color = Line)
        // Memory Saver: how long a background tab may stay idle before it sleeps
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Bedtime, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                Text(strings.memorySaver, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
            }
            Text(strings.memorySaverHint, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 5, 10, 30, 60).forEach { m ->
                    val on = session.settings.memorySaverMinutes == m
                    Box(
                        Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) Accent else FieldBg)
                            .border(1.dp, if (on) Accent else FieldBorder, RoundedCornerShape(14.dp))
                            .clickable { session.updateSettings { it.copy(memorySaverMinutes = m) } }
                            .testTag("memory_saver_$m")
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (m == 0) strings.off else strings.minutes(m), color = if (on) Color.Black else TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
        val selected = session.tabs.firstOrNull { it.id == selectedId }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { selected?.let { session.sleep(it) } },
                enabled = selected != null && session.canSleep(selected),
                modifier = Modifier.testTag("task_sleep")
            ) { Text(strings.sleepTab, color = if (selected != null && session.canSleep(selected)) TextSecondary else Muted) }
            AccentButton(strings.endProcess, Modifier.testTag("task_end").alpha(if (selected != null) 1f else 0.4f)) {
                selected?.let { session.closeTab(it); selectedId = null }
            }
        }
    }
}

@Composable
private fun TaskRow(
    icon: ImageVector?,
    title: String,
    status: String,
    memory: String,
    selected: Boolean,
    tag: String,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Color(0x264CC2FF) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (leading != null) leading() else if (icon != null) Icon(icon, null, tint = Accent, modifier = Modifier.size(16.dp))
        }
        Text(title, color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 10.dp, end = 8.dp))
        Text(status, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(96.dp))
        Text(memory, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(80.dp), textAlign = TextAlign.End)
    }
}

package com.bilhaqtech.win11launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** How "Sort by" orders the desktop. System icons (This PC, Recycle Bin) always stay first, as on Windows. */
enum class DesktopSort { NAME, SIZE, TYPE, DATE }

object DesktopArrange {
    fun sorted(files: List<DesktopFile>, by: DesktopSort): List<DesktopFile> {
        val (system, rest) = files.partition { it.isSystem }
        val byName = compareBy(String.CASE_INSENSITIVE_ORDER, DesktopFile::name)
        val order = when (by) {
            DesktopSort.NAME -> byName
            DesktopSort.SIZE -> compareBy<DesktopFile> { it.content.length }.then(byName)
            DesktopSort.TYPE -> compareBy<DesktopFile> { it.type.ordinal }.then(byName)
            DesktopSort.DATE -> compareByDescending<DesktopFile> { it.modified }.then(byName)
        }
        return system + rest.sortedWith(order)
    }
}

/** Everything the desktop menu can do; MainActivity wires each one to the real desktop state. */
class DesktopMenuActions(
    val iconSize: IconSize,
    val onIconSize: (IconSize) -> Unit,
    val showIcons: Boolean,
    val onShowIcons: (Boolean) -> Unit,
    val autoArrange: Boolean,
    val onAutoArrange: (Boolean) -> Unit,
    val onSort: (DesktopSort) -> Unit,
    val onRefresh: () -> Unit,
    val onNewFolder: () -> Unit,
    val onNewShortcut: () -> Unit,
    val onNewText: () -> Unit,
    val onDisplaySettings: () -> Unit,
    val onPersonalize: () -> Unit,
    val onTerminal: () -> Unit,
    val onNextBackground: () -> Unit,
)

private enum class SubMenu { VIEW, SORT, NEW }

private val MenuWidth = 236.dp
private val SubWidth = 210.dp
private val MenuColor get() = Color(0xF2202838).tone
private val Hover = Color(0x14FFFFFF)

/**
 * The Windows 11 desktop menu: View, Sort by, Refresh, New, Display settings, Personalize,
 * Open in Terminal and Show more options. Sub menus open beside the menu on tap or hover.
 */
@Composable
fun DesktopContextMenu(offset: Offset, actions: DesktopMenuActions, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenW = configuration.screenWidthDp.dp
    val screenH = configuration.screenHeightDp.dp
    var open by remember { mutableStateOf<SubMenu?>(null) }
    var more by remember { mutableStateOf(false) }
    var menuHeight by remember { mutableFloatStateOf(0f) }
    val rowY = remember { mutableStateMapOf<SubMenu, Float>() }

    val x = with(density) { offset.x.toDp() }.coerceAtMost(screenW - MenuWidth - 8.dp).coerceAtLeast(0.dp)
    val heightDp = with(density) { menuHeight.toDp() }
    val y = with(density) { offset.y.toDp() }.coerceAtMost(screenH - heightDp - TaskbarHeight - 8.dp).coerceAtLeast(0.dp)
    // Sub menus open to the right, or to the left when the right edge is too close
    val subX = if (x + MenuWidth + SubWidth < screenW) x + MenuWidth - 4.dp else x - SubWidth + 4.dp

    fun run(action: () -> Unit) {
        onDismiss()
        action()
    }

    Box(Modifier.fillMaxSize()) {
        MenuCard(
            Modifier
                .offset(x, y)
                .width(MenuWidth)
                .testTag("desktop_menu")
                .onGloballyPositioned { menuHeight = it.size.height.toFloat() }
        ) {
            @Composable
            fun Parent(sub: SubMenu, label: String, icon: ImageVector, tag: String) = MenuRow(
                label, icon, tag,
                highlighted = open == sub,
                trailing = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                onHover = { open = sub },
                modifier = Modifier.onGloballyPositioned { rowY[sub] = it.positionInParent().y },
            ) { open = if (open == sub) null else sub }

            Parent(SubMenu.VIEW, strings.menuView, Icons.Outlined.GridView, "desktop_menu_view")
            Parent(SubMenu.SORT, strings.menuSortBy, Icons.AutoMirrored.Outlined.Sort, "desktop_menu_sort")
            MenuRow(strings.refresh, Icons.Outlined.Refresh, "desktop_menu_refresh", onHover = { open = null }) { run(actions.onRefresh) }
            Divider()
            Parent(SubMenu.NEW, strings.menuNew, Icons.Outlined.AddCircleOutline, "desktop_menu_new")
            Divider()
            MenuRow(strings.displaySettings, Icons.Outlined.DesktopWindows, "desktop_menu_display", onHover = { open = null }) { run(actions.onDisplaySettings) }
            MenuRow(strings.personalize, Icons.Outlined.Brush, "desktop_menu_personalize", onHover = { open = null }) { run(actions.onPersonalize) }
            Divider()
            MenuRow(strings.openInTerminal, Icons.Outlined.Terminal, "desktop_menu_terminal", onHover = { open = null }) { run(actions.onTerminal) }
            Divider()
            if (more) {
                MenuRow(strings.nextBackground, Icons.Outlined.Wallpaper, "desktop_menu_next_background", onHover = { open = null }) { run(actions.onNextBackground) }
            } else {
                MenuRow(strings.showMoreOptions, Icons.Outlined.MoreHoriz, "desktop_menu_more", onHover = { open = null }) {
                    open = null
                    more = true
                }
            }
        }

        val sub = open
        if (sub != null) {
            val subY = y + with(density) { (rowY[sub] ?: 0f).toDp() }
            MenuCard(Modifier.offset(subX, subY.coerceAtMost(screenH - 200.dp)).width(SubWidth).testTag("desktop_submenu")) {
                when (sub) {
                    SubMenu.VIEW -> {
                        listOf(
                            IconSize.LARGE to strings.largeIcons,
                            IconSize.MEDIUM to strings.mediumIcons,
                            IconSize.SMALL to strings.smallIcons,
                        ).forEach { (size, label) ->
                            ChoiceRow(label, selected = actions.iconSize == size, tag = "view_${size.name.lowercase()}") { run { actions.onIconSize(size) } }
                        }
                        Divider()
                        CheckRow(strings.autoArrange, actions.autoArrange, "view_auto_arrange") { run { actions.onAutoArrange(!actions.autoArrange) } }
                        CheckRow(strings.showDesktopIcons, actions.showIcons, "view_show_icons") { run { actions.onShowIcons(!actions.showIcons) } }
                    }
                    SubMenu.SORT -> listOf(
                        DesktopSort.NAME to strings.sortName,
                        DesktopSort.SIZE to strings.sortSize,
                        DesktopSort.TYPE to strings.sortType,
                        DesktopSort.DATE to strings.sortDate,
                    ).forEach { (sort, label) ->
                        ChoiceRow(label, selected = false, tag = "sort_${sort.name.lowercase()}") { run { actions.onSort(sort) } }
                    }
                    SubMenu.NEW -> {
                        MenuRow(strings.newFolder, Icons.Outlined.CreateNewFolder, "new_folder") { run(actions.onNewFolder) }
                        MenuRow(strings.newShortcut, Icons.Outlined.Link, "new_shortcut") { run(actions.onNewShortcut) }
                        Divider()
                        MenuRow(strings.newTextDocument, Icons.Outlined.NoteAdd, "new_text") { run(actions.onNewText) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuCard(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .shadow(16.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(MenuColor)
            .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            // Taps on the menu itself must not reach the desktop behind it
            .clickable(interactionSource = null, indication = null) {}
            .padding(4.dp)
    ) { content() }
}

@Composable
private fun Divider() = HorizontalDivider(color = Color(0x1FFFFFFF), modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp))

@Composable
private fun MenuRow(
    label: String,
    icon: ImageVector?,
    tag: String,
    highlighted: Boolean = false,
    trailing: ImageVector? = null,
    onHover: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    if (onHover != null) LaunchedEffect(hovered) { if (hovered) onHover() }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(if (highlighted || hovered) Hover else Color.Transparent)
            .hoverable(hover)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Text(
            label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp).weight(1f),
        )
        if (trailing != null) Icon(trailing, null, tint = Color(0xFFB8C2CF).tone, modifier = Modifier.size(14.dp))
    }
}

/** A choice in a group (icon size, sort order): a dot marks the current one, as on Windows. */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, tag: String, onClick: () -> Unit) =
    MenuRow(label, null, tag, onClick = onClick, modifier = Modifier.dotIf(selected))

@Composable
private fun CheckRow(label: String, checked: Boolean, tag: String, onClick: () -> Unit) =
    MenuRow(label, if (checked) Icons.Outlined.Check else null, tag, onClick = onClick)

private fun Modifier.dotIf(selected: Boolean): Modifier =
    if (!selected) this else drawWithContent {
        drawContent()
        // Where a row's icon sits: 10dp padding + half of the 16dp icon box
        drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(18.dp.toPx(), size.height / 2))
    }

/** "New > Shortcut": pick one of the installed apps to put on the desktop. */
@Composable
fun ShortcutPickerDialog(apps: List<InstalledApp>, onPick: (InstalledApp) -> Unit, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) { apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) } }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF202838).tone)
                .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                .testTag("shortcut_picker")
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(strings.createShortcut, color = Color.White, fontSize = 15.sp)
            Text(strings.createShortcutHint, color = Color(0xFFB8C2CF).tone, fontSize = 12.sp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF151B27).tone)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = Color(0xFFB8C2CF).tone, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.weight(1f).testTag("shortcut_search"),
                )
            }
            LazyColumn(Modifier.heightIn(max = 340.dp)) {
                items(shown, key = { it.key }) { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onPick(app) }
                            .testTag("shortcut_app_${app.label}")
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InstalledAppIcon(app, 24.dp)
                        Text(app.label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
}

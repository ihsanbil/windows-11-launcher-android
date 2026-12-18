package com.bilhaqtech.win11launcher

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PanelShape = RoundedCornerShape(16.dp)
private val PanelTint = Color(0xB0242428)
private val Muted = Color(0xFFA0A0A8)

private fun Modifier.macPanel(): Modifier = this
    .clip(PanelShape)
    .acrylic(PanelTint)
    .border(0.6.dp, Color(0x40FFFFFF), PanelShape)

/** An entry of Launchpad or Search: one of BDeck's apps or an Android app. */
sealed interface LaunchEntry {
    val label: String
    data class BuiltIn(val type: WindowType, override val label: String) : LaunchEntry
    data class App(val app: InstalledApp) : LaunchEntry { override val label get() = app.label }
}

fun launchEntries(apps: List<InstalledApp>, strings: Strings): List<LaunchEntry> =
    (BuiltInStartApps.filter { it != WindowType.RECYCLE_BIN }.map { LaunchEntry.BuiltIn(it, builtInLabel(it, strings)) } +
        apps.map { LaunchEntry.App(it) }).sortedBy { it.label.lowercase() }

@Composable
private fun LaunchEntryIcon(entry: LaunchEntry, size: Dp) = when (entry) {
    is LaunchEntry.BuiltIn -> DockTile(size) { WindowTypeIcon(entry.type, true, size * 0.62f) }
    is LaunchEntry.App -> InstalledAppIcon(entry.app, size)
}

/**
 * Launchpad: every app on a dimmed, blurred desktop, in pages that swipe sideways, with a search
 * field on top. A tap on empty space or Back closes it.
 */
@Composable
fun Launchpad(
    apps: List<InstalledApp>,
    onOpen: (LaunchEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val m = macStrings()
    val strings = LocalStrings.current
    var query by remember { mutableStateOf("") }
    val all = remember(apps, strings) { launchEntries(apps, strings) }
    val shown = if (query.isBlank()) all else all.filter { it.label.contains(query.trim(), ignoreCase = true) }
    BackHandler(onBack = onDismiss)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .acrylic(Color(0x99101014), blurRadius = 60f)
            .clickable(interactionSource = null, indication = null, onClick = onDismiss)
            .testTag("launchpad")
    ) {
        val compact = maxWidth < 600.dp
        val cell = if (compact) 84.dp else 118.dp
        val icon = if (compact) 54.dp else 68.dp
        val columns = ((maxWidth - 32.dp) / cell).toInt().coerceIn(3, 7)
        val rows = ((maxHeight - 190.dp) / (cell + 10.dp)).toInt().coerceIn(2, 5)
        val perPage = columns * rows
        val pages = shown.chunked(perPage).ifEmpty { listOf(emptyList()) }
        val pager = rememberPagerState(pageCount = { pages.size })
        LaunchedEffect(query) { pager.scrollToPage(0) }
        Column(Modifier.fillMaxSize().padding(top = 28.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MacSearchField(query, m.search, Modifier.width(240.dp), tag = "launchpad_search", focus = false) { query = it }
            Spacer(Modifier.height(24.dp))
            if (shown.isEmpty()) {
                Text(m.noResults, color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 40.dp))
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    pages[page].chunked(columns).forEach { row ->
                        Row {
                            row.forEach { entry ->
                                Column(
                                    Modifier.width(cell).padding(vertical = 5.dp).clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpen(entry) }
                                        .testTag("launchpad_${entry.label}")
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    LaunchEntryIcon(entry, icon)
                                    Spacer(Modifier.height(6.dp))
                                    Text(entry.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 4.dp))
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.width(cell)) }
                        }
                    }
                }
            }
            if (pages.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                repeat(pages.size) { i ->
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (i == pager.currentPage) Color.White else Color(0x59FFFFFF)))
                }
            }
        }
    }
}

@Composable
private fun MacSearchField(
    value: String,
    hint: String,
    modifier: Modifier,
    tag: String,
    focus: Boolean,
    large: Boolean = false,
    onKey: ((Key) -> Boolean)? = null,
    onDone: () -> Unit = {},
    onChange: (String) -> Unit,
) {
    val requester = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    val size = if (large) 22.sp else 13.sp
    Row(
        modifier
            .clip(RoundedCornerShape(if (large) 0.dp else 8.dp))
            .background(if (large) Color.Transparent else Color(0x33FFFFFF))
            .border(if (large) 0.dp else 0.5.dp, if (large) Color.Transparent else Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            .padding(horizontal = if (large) 16.dp else 8.dp, vertical = if (large) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, tint = Muted, modifier = Modifier.size(if (large) 24.dp else 15.dp))
        Spacer(Modifier.width(if (large) 12.dp else 6.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = Muted, fontSize = size, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = size),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onDone() }),
                modifier = Modifier.fillMaxWidth().focusRequester(requester).testTag(tag)
                    .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && onKey?.invoke(e.key) == true }
            )
        }
    }
}

/** A Search result line. */
class SpotlightResult(val title: String, val subtitle: String, val tag: String, val icon: @Composable () -> Unit, val run: () -> Unit)

/** Formats a calculator result without a trailing ".0". */
internal fun formatCalc(value: Double): String =
    if (value == Math.floor(value) && !value.isInfinite() && kotlin.math.abs(value) < 1e15) value.toLong().toString()
    else String.format(Locale.US, "%.8f", value).trimEnd('0').trimEnd('.')

/** True for input that looks like a sum ("12*4", "3.5 + 2") rather than a name. */
internal fun looksLikeMath(q: String): Boolean =
    q.any { it.isDigit() } && q.any { it in "+-*/x×÷" } && q.all { it.isDigit() || it in "+-*/x×÷.,() " }

/**
 * Search (Spotlight on a Mac): a floating field in the upper middle of the screen. It finds BDeck's
 * and Android's apps as you type, works out sums, and offers a web search; Enter runs the selection.
 */
@Composable
fun Spotlight(
    apps: List<InstalledApp>,
    onOpen: (LaunchEntry) -> Unit,
    onWebSearch: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val m = macStrings()
    val strings = LocalStrings.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableIntStateOf(0) }
    val all = remember(apps, strings) { launchEntries(apps, strings) }
    val q = query.trim()
    val results = buildList {
        if (looksLikeMath(q)) {
            evaluateExpression(q.replace('x', '*').replace('×', '*').replace('÷', '/').replace(',', '.'))?.let { v ->
                val text = formatCalc(v)
                add(SpotlightResult("= $text", m.calculator, "spotlight_calc", {
                    Icon(Icons.Outlined.Calculate, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }) {
                    val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                    clip?.setPrimaryClip(android.content.ClipData.newPlainText(m.calculator, text))
                })
            }
        }
        if (q.isNotEmpty()) {
            all.filter { it.label.contains(q, ignoreCase = true) }
                .sortedBy { if (it.label.startsWith(q, ignoreCase = true)) 0 else 1 }
                .take(8)
                .forEach { e ->
                    add(SpotlightResult(e.label, m.applications, "spotlight_${e.label}", { LaunchEntryIcon(e, 28.dp) }) { onOpen(e) })
                }
            add(SpotlightResult(m.searchWeb(q), "Portal", "spotlight_web", {
                Icon(Icons.Outlined.Public, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }) { onWebSearch(q) })
        }
    }
    LaunchedEffect(q) { selected = 0 }
    val run = { results.getOrNull(selected)?.let { it.run(); onDismiss() } }
    BackHandler(onBack = onDismiss)
    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onDismiss).testTag("spotlight")
    ) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = maxHeight * 0.18f)
                .width(minOf(640.dp, maxWidth - 24.dp))
                .shadow(24.dp, PanelShape)
                .macPanel()
                .clickable(interactionSource = null, indication = null) {}
        ) {
            MacSearchField(
                query, m.spotlightHint, Modifier.fillMaxWidth(), tag = "spotlight_field", focus = true, large = true,
                onKey = { key ->
                    when (key) {
                        Key.DirectionDown -> { selected = (selected + 1).coerceAtMost(results.lastIndex.coerceAtLeast(0)); true }
                        Key.DirectionUp -> { selected = (selected - 1).coerceAtLeast(0); true }
                        Key.Escape -> { onDismiss(); true }
                        Key.Enter -> { run(); true }
                        else -> false
                    }
                },
                onDone = { run() }
            ) { query = it }
            if (results.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color(0x33FFFFFF)))
                LazyColumn(Modifier.heightIn(max = 380.dp).padding(6.dp)) {
                    itemsIndexed(results) { i, r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (i == selected) Appearance.accent.copy(alpha = 0.85f) else Color.Transparent)
                                .clickable { r.run(); onDismiss() }
                                .testTag(r.tag)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { r.icon() }
                            Spacer(Modifier.width(12.dp))
                            Text(r.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(r.subtitle, color = if (i == selected) Color(0xDDFFFFFF) else Muted, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

fun webSearchUrl(query: String): String = "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")

/**
 * Control Center: the switches and sliders under the menu bar, in Mac-style modules. Every control
 * changes the real setting (directly, or through Shizuku), the same way the Windows-style panel does.
 */
@Composable
fun MacControlCenter(
    nightLightEnabled: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    batteryPercent: Int,
    isCharging: Boolean,
    onClipboard: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val m = macStrings()
    val context = LocalContext.current
    val activity = context as? Activity
    val controls = remember { SystemControls(context) }
    val scope = rememberCoroutineScope()
    val (bluetoothOn, setBluetooth) = rememberSystemSwitch(SystemSwitch.BLUETOOTH)
    val (airplaneOn, setAirplane) = rememberSystemSwitch(SystemSwitch.AIRPLANE)
    val (dndOn, setDnd) = rememberSystemSwitch(SystemSwitch.DO_NOT_DISTURB)
    val (autoRotate, setAutoRotate) = rememberSystemSwitch(SystemSwitch.AUTO_ROTATE)
    var state by remember { mutableStateOf(controls.readState()) }
    var torchOn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            state = controls.readState()
            delay(1000)
        }
    }
    LaunchedEffect(Unit) { if (!state.canWriteSettings && SystemWrite.ensure(context)) state = controls.readState() }
    DisposableEffect(Unit) {
        val stop = controls.observeTorch { torchOn = it }
        onDispose { stop() }
    }
    val toggleWifi: () -> Unit = {
        if (ShizukuShell.state.value != ShizukuShell.State.READY) controls.openWifi(activity)
        else {
            val on = !state.wifiEnabled
            state = state.copy(wifiEnabled = on, wifiConnected = on && state.wifiConnected)
            scope.launch { WifiControl.setEnabled(on)?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() } }
        }
        Unit
    }

    Column(
        Modifier.width(330.dp).shadow(18.dp, PanelShape).macPanel().padding(10.dp).testTag("mac_control_center"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Connectivity module
            Column(Modifier.weight(1f).module().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleSwitch(if (state.wifiEnabled) Icons.Outlined.Wifi else Icons.Outlined.WifiOff, m.wifi,
                    if (!state.wifiEnabled) m.off else if (state.wifiConnected) m.connected else m.notConnected,
                    state.wifiEnabled, "cc_wifi", toggleWifi)
                ModuleSwitch(Icons.Outlined.Bluetooth, m.bluetooth, if (bluetoothOn) m.on else m.off, bluetoothOn, "cc_bluetooth") { setBluetooth(!bluetoothOn) }
                ModuleSwitch(Icons.Outlined.AirplanemodeActive, m.airplane, if (airplaneOn) m.on else m.off, airplaneOn, "cc_airplane") { setAirplane(!airplaneOn) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().module().padding(10.dp)) {
                    ModuleSwitch(Icons.Outlined.DarkMode, m.focus, if (dndOn) m.on else m.off, dndOn, "cc_focus") { setDnd(!dndOn) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallModule(Icons.Outlined.ScreenLockRotation, m.rotationLock, !autoRotate, "cc_rotation") { setAutoRotate(!autoRotate) }
                    SmallModule(Icons.Outlined.LightMode, m.nightShift, nightLightEnabled, "cc_night") { onNightLightToggle(!nightLightEnabled) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.hasFlashlight) SmallModule(Icons.Outlined.FlashlightOn, m.flashlight, torchOn, "cc_flashlight") { controls.setFlashlight(!torchOn) }
                    SmallModule(Icons.Outlined.ContentPaste, m.clipboard, false, "cc_clipboard", onClipboard)
                }
            }
        }
        // Display
        var brightness by remember { mutableFloatStateOf(state.brightness) }
        var brightnessTouchedAt by remember { mutableLongStateOf(0L) }
        LaunchedEffect(state.brightness) { if (System.currentTimeMillis() - brightnessTouchedAt > 1500) brightness = state.brightness }
        SliderModule(m.display, Icons.Outlined.WbSunny, brightness, "cc_brightness") {
            brightness = it
            brightnessTouchedAt = System.currentTimeMillis()
            controls.setBrightness(activity, it)
        }
        if (!state.canWriteSettings) Text(
            m.allowBrightness, color = Appearance.accent, fontSize = 11.sp,
            modifier = Modifier.clickable { controls.requestWriteSettings(activity) }.padding(horizontal = 6.dp)
        )
        // Sound
        var volume by remember { mutableFloatStateOf(state.volume) }
        var volumeTouchedAt by remember { mutableLongStateOf(0L) }
        LaunchedEffect(state.volume) { if (System.currentTimeMillis() - volumeTouchedAt > 1500) volume = state.volume }
        SliderModule(m.sound, Icons.AutoMirrored.Outlined.VolumeUp, volume, "cc_volume") {
            volume = it
            volumeTouchedAt = System.currentTimeMillis()
            controls.setVolume(it)
        }
        Row(
            Modifier.fillMaxWidth().module().clickable(onClick = onOpenSettings).testTag("cc_battery").padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BatteryGlyph(batteryPercent, isCharging)
            Spacer(Modifier.width(10.dp))
            Text(m.battery, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (isCharging) "$batteryPercent%  ·  ${m.charging}" else "$batteryPercent%", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.width(10.dp))
            Icon(Icons.Outlined.Settings, m.systemSettings, tint = Muted, modifier = Modifier.size(16.dp))
        }
    }
}

private fun Modifier.module(): Modifier = this.clip(RoundedCornerShape(12.dp)).background(Color(0x1FFFFFFF))

@Composable
private fun ModuleSwitch(icon: ImageVector, title: String, status: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(if (on) Appearance.accent else Color(0x33FFFFFF)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SmallModule(icon: ImageVector, label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).module().clickable(onClick = onClick).testTag(tag).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (on) Appearance.accent else Color(0x33FFFFFF)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(15.dp)) }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun SliderModule(title: String, icon: ImageVector, value: Float, tag: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().module().padding(horizontal = 12.dp, vertical = 9.dp)) {
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Muted, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            WinSlider(value, onChange, Modifier.weight(1f).testTag(tag))
        }
    }
}

/**
 * The Mac-style lock screen: date and a large clock at the top, the user's picture and name near
 * the bottom with the PIN field (or a tap to unlock).
 */
@Composable
fun MacLockScreen(userName: String, onSignIn: () -> Unit, pinSignIn: Boolean, onPin: (String) -> Unit) {
    val m = macStrings()
    var now by remember { mutableStateOf(Date()) }
    var signingIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(5_000)
        }
    }
    val locale = if (m === IndonesianMac) Locale.Builder().setLanguage("in").setRegion("ID").build() else Locale.getDefault()
    Box(
        Modifier.fillMaxSize().background(Color(0x33000000))
            .clickable(interactionSource = null, indication = null) { if (!pinSignIn) onSignIn() else signingIn = true }
            .testTag("mac_lock_screen")
    ) {
        Column(Modifier.align(Alignment.TopCenter).padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("EEEE, d MMMM", locale).format(now), color = Color(0xE6FFFFFF), fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Text(SimpleDateFormat("HH.mm", Locale.getDefault()).format(now), color = Color(0xF2FFFFFF), fontSize = 104.sp, fontWeight = FontWeight.Bold)
        }
        val percent = rememberBatteryPercent()
        Row(Modifier.align(Alignment.TopEnd).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$percent%", color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.width(6.dp))
            BatteryGlyph(percent, charging = false)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color(0x66FFFFFF)),
                contentAlignment = Alignment.Center
            ) { Text(userName.take(1).uppercase(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(10.dp))
            Text(userName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            if (pinSignIn && signingIn) PinBox(onPin)
            else Text(
                m.tapToUnlock, color = Color.White, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x40FFFFFF))
                    .clickable { if (pinSignIn) signingIn = true else onSignIn() }
                    .testTag("mac_unlock").padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
    }
}

package com.bilhaqtech.win11launcher

import android.app.Activity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PanelColor get() = Color(0xC4202A3F).tone
private val TileOff get() = Color(0xFF2D3850).tone
private val TileOn @Composable get() = Appearance.accent
private val Muted get() = Color(0xFF9AA8C0).tone

private fun Modifier.panel(): Modifier {
    // The Mac style rounds its panels more and tints them neutral grey
    val shape = RoundedCornerShape(if (DesktopStyle.mac) 16.dp else 10.dp)
    return this
        .shadow(16.dp, shape)
        .clip(shape)
        .acrylic(if (DesktopStyle.mac) Color(0xB0242428) else PanelColor)
        .border(1.dp, Color(0x26FFFFFF), shape)
}

/** What the right-side flyout shows: the tray icons open quick settings, the clock opens notifications. */
enum class TrayPanel {
    /** Wi-Fi / volume / battery, or Win+A. */
    QUICK_SETTINGS,
    /** Date and time, or Win+N: notifications over the calendar. */
    NOTIFICATIONS,
    /** Swiping down from the top edge (instead of Android's shade): notifications and quick settings. */
    BOTH,
}

/**
 * Right-side panel stack, as in Windows 11: notification center on top, quick settings or the
 * calendar below.
 */
@Composable
fun ActionCenter(
    mode: TrayPanel,
    nightLightEnabled: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    batteryPercent: Int,
    isCharging: Boolean,
    maxHeight: Dp,
    onClipboard: () -> Unit = {},
    /** Set while a second screen is connected: the tablet becomes its touchpad. */
    onTouchpad: (() -> Unit)? = null,
    /** BDeck's own Settings window: the gear and the battery open it, not Android's. */
    onOpenSettings: () -> Unit = {},
) {
    val strings = LocalStrings.current
    val touchpadLabel = secondScreenStrings().touchpad
    val context = LocalContext.current
    val activity = context as? Activity
    val controls = remember { SystemControls(context) }
    val scope = rememberCoroutineScope()
    // Tiles flip the real switch (directly, or through Shizuku); Android's page only when neither can
    val (bluetoothOn, setBluetooth) = rememberSystemSwitch(SystemSwitch.BLUETOOTH)
    val (airplaneOn, setAirplane) = rememberSystemSwitch(SystemSwitch.AIRPLANE)
    val (dndOn, setDnd) = rememberSystemSwitch(SystemSwitch.DO_NOT_DISTURB)
    val (autoRotate, setAutoRotate) = rememberSystemSwitch(SystemSwitch.AUTO_ROTATE)
    val notifications by NotificationHub.notifications.collectAsState()
    var accessGranted by remember { mutableStateOf(NotificationHub.isAccessGranted(context)) }

    // Live device state while the panel is open (settings may change from the status bar too)
    var state by remember { mutableStateOf(controls.readState()) }
    var torchOn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            state = controls.readState()
            accessGranted = NotificationHub.isAccessGranted(context)
            delay(1000)
        }
    }
    // With Shizuku, brightness works system-wide without asking
    LaunchedEffect(Unit) { if (!state.canWriteSettings && SystemWrite.ensure(context)) state = controls.readState() }
    DisposableEffect(Unit) {
        val stop = controls.observeTorch { torchOn = it }
        onDispose { stop() }
    }

    Column(
        modifier = Modifier.width(360.dp).heightIn(max = maxHeight).testTag("action_center"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ---------- Notification center ----------
        if (mode != TrayPanel.QUICK_SETTINGS) Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).panel().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.notifications, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (notifications.any { it.clearable }) {
                    Text(
                        strings.clearAll,
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x1FFFFFFF))
                            .clickable { NotificationHub.clearAll() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                !accessGranted -> {
                    Text(strings.notificationAccessHint, color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3).tone, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    AccentButton(strings.allow, Modifier.testTag("grant_notifications")) {
                        PermissionGuide.request(context, SystemAccess.NOTIFICATIONS)
                    }
                }
                notifications.isEmpty() -> Text(
                    strings.noNotifications, color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 18.dp).align(Alignment.CenterHorizontally)
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(notifications, key = { it.key }) { n ->
                        NotificationCard(
                            n,
                            onOpen = { NotificationHub.open(context, n) },
                            onDismiss = { NotificationHub.dismiss(n) }
                        )
                    }
                }
            }
        }

        if (mode == TrayPanel.NOTIFICATIONS) CalendarPanel(Modifier.fillMaxWidth())

        // ---------- Quick settings ----------
        if (mode != TrayPanel.NOTIFICATIONS) Column(modifier = Modifier.fillMaxWidth().panel().padding(14.dp)) {
            val tiles = buildList {
                add(QuickTile(strings.wifi, if (state.wifiEnabled) Icons.Outlined.Wifi else Icons.Outlined.WifiOff, state.wifiEnabled, sub = if (state.wifiConnected) strings.connected else null) {
                    if (ShizukuShell.state.value != ShizukuShell.State.READY) controls.openWifi(activity)
                    else {
                        val on = !state.wifiEnabled
                        state = state.copy(wifiEnabled = on, wifiConnected = on && state.wifiConnected)
                        scope.launch { WifiControl.setEnabled(on)?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() } }
                    }
                })
                add(QuickTile(strings.bluetooth, Icons.Outlined.Bluetooth, bluetoothOn) { setBluetooth(!bluetoothOn) })
                add(QuickTile(strings.airplaneMode, Icons.Outlined.AirplanemodeActive, airplaneOn) { setAirplane(!airplaneOn) })
                if (state.hasFlashlight) add(QuickTile(strings.flashlight, Icons.Outlined.FlashlightOn, torchOn) { controls.setFlashlight(!torchOn) })
                add(QuickTile(strings.doNotDisturb, Icons.Outlined.DarkMode, dndOn) { setDnd(!dndOn) })
                add(QuickTile(strings.rotationLock, Icons.Outlined.ScreenLockRotation, !autoRotate) { setAutoRotate(!autoRotate) })
                add(QuickTile(strings.nightLight, Icons.Outlined.LightMode, nightLightEnabled) { onNightLightToggle(!nightLightEnabled) })
                add(QuickTile(strings.clipboard, Icons.Outlined.ContentPaste, false) { onClipboard() })
                if (onTouchpad != null) add(QuickTile(touchpadLabel, Icons.Outlined.TouchApp, false) { onTouchpad() })
            }
            tiles.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { tile -> QuickTileView(tile, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // Brightness
            // Both sliders follow Android (hardware keys, the status bar) except while being dragged
            var brightness by remember { mutableFloatStateOf(state.brightness) }
            var brightnessTouchedAt by remember { mutableLongStateOf(0L) }
            LaunchedEffect(state.brightness) {
                if (System.currentTimeMillis() - brightnessTouchedAt > 1500) brightness = state.brightness
            }
            SliderRow(Icons.Outlined.BrightnessMedium, strings.brightness, brightness, tag = "brightness_slider") {
                brightness = it
                brightnessTouchedAt = System.currentTimeMillis()
                controls.setBrightness(activity, it)
            }
            if (!state.canWriteSettings) {
                Text(
                    strings.allowBrightnessHint,
                    color = Appearance.accent,
                    fontSize = 10.sp,
                    modifier = Modifier.clickable { controls.requestWriteSettings(activity) }.padding(start = 34.dp, bottom = 4.dp)
                )
            }
            // Volume
            var volume by remember { mutableFloatStateOf(state.volume) }
            var volumeTouchedAt by remember { mutableLongStateOf(0L) }
            LaunchedEffect(state.volume) {
                if (System.currentTimeMillis() - volumeTouchedAt > 1500) volume = state.volume
            }
            SliderRow(Icons.AutoMirrored.Outlined.VolumeUp, strings.volume, volume, tag = "volume_slider") {
                volume = it
                volumeTouchedAt = System.currentTimeMillis()
                controls.setVolume(it)
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onOpenSettings).testTag("quick_battery").padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatteryGlyph(batteryPercent, isCharging)
                    Text("$batteryPercent%", color = Color.White, fontSize = 12.sp)
                }
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = strings.settings,
                    tint = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onOpenSettings).testTag("quick_settings_gear").padding(6.dp).size(18.dp)
                )
            }
        }
    }
}

private class QuickTile(
    val label: String,
    val icon: ImageVector,
    val on: Boolean,
    val sub: String? = null,
    val onClick: () -> Unit,
)

@Composable
private fun QuickTileView(tile: QuickTile, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (tile.on) TileOn else TileOff)
                .clickable(onClick = tile.onClick)
                .testTag("tile_${tile.label}"),
            contentAlignment = Alignment.Center
        ) {
            // Like Windows: a dark glyph on the accent colour when on, a white one when off
            Icon(tile.icon, contentDescription = null, tint = if (tile.on) Color(0xFF0B1220).tone else Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(tile.label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (tile.sub != null) Text(tile.sub, color = Muted, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun SliderRow(icon: ImageVector, label: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.padding(end = 10.dp).size(18.dp))
        WinSlider(value = value, onValueChange = onChange, modifier = Modifier.weight(1f).testTag(tag))
    }
}

/** Thin Windows 11 style slider: 4dp track, round thumb with an accent centre; tap or drag anywhere. */
@Composable
fun WinSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val update: (Float) -> Unit = { x -> onValueChange((x / widthPx).coerceIn(0f, 1f)) }
    val accent = TileOn
    androidx.compose.foundation.Canvas(
        modifier = modifier
            .height(32.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) { detectTapGestures { update(it.x) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragStart = { update(it.x) }) { change, _ ->
                    change.consume()
                    update(change.position.x)
                }
            }
    ) {
        val track = 4.dp.toPx()
        val radius = 9.dp.toPx()
        val cy = size.height / 2
        val x = radius + (size.width - radius * 2) * value.coerceIn(0f, 1f)
        drawLine(Color(0xFF5A6680).tone, androidx.compose.ui.geometry.Offset(radius, cy), androidx.compose.ui.geometry.Offset(size.width - radius, cy), track, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(accent, androidx.compose.ui.geometry.Offset(radius, cy), androidx.compose.ui.geometry.Offset(x, cy), track, androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(Color(0xFF454F66).tone, radius, androidx.compose.ui.geometry.Offset(x, cy))
        drawCircle(accent, radius * 0.55f, androidx.compose.ui.geometry.Offset(x, cy))
    }
}

@Composable
private fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = Color(0xFF0B1220).tone,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(TileOn)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun NotificationCard(n: WinNotification, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled && n.clearable) {
                onDismiss()
                true
            } else false
        }
    )
    SwipeToDismissBox(state = dismissState, backgroundContent = {}, enableDismissFromEndToStart = n.clearable, enableDismissFromStartToEnd = n.clearable) {
        NotificationBody(n, onOpen, onDismiss, Modifier.background(Color(0xFF2A3550).tone, RoundedCornerShape(8.dp)))
    }
}

@Composable
private fun NotificationBody(n: WinNotification, onOpen: () -> Unit, onDismiss: (() -> Unit)?, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            n.appIcon?.let { Image(it, contentDescription = null, modifier = Modifier.size(16.dp)) }
            Text(n.appLabel, color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f), maxLines = 1)
            Text(strings.timeAgo(n.postTime), color = Muted, fontSize = 10.sp)
            if (onDismiss != null && n.clearable) {
                Icon(
                    Icons.Outlined.Close, contentDescription = strings.close, tint = Muted,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onDismiss).padding(2.dp).size(14.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (n.title.isNotBlank()) Text(n.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (n.text.isNotBlank()) Text(n.text, color = Color(0xFFD5DCEA).tone, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (n.reply != null) QuickReply(n)
    }
}

/** Inline reply box for messaging notifications, sent through the app's own reply action. */
@Composable
private fun QuickReply(n: WinNotification) {
    val context = LocalContext.current
    val indonesian = LocalStrings.current === IndonesianStrings
    var text by remember(n.key) { mutableStateOf("") }
    val send = {
        val message = text.trim()
        if (message.isNotEmpty() && NotificationHub.reply(context, n, message)) {
            text = ""
            android.widget.Toast.makeText(context, if (indonesian) "Balasan terkirim" else "Reply sent", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    Row(
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .background(Color(0x1FFFFFFF), RoundedCornerShape(6.dp))
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
            if (text.isEmpty()) Text(if (indonesian) "Balas" else "Reply", color = Muted, fontSize = 11.sp)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.fillMaxWidth().testTag("notification_reply_field")
            )
        }
        Icon(
            Icons.AutoMirrored.Outlined.Send, contentDescription = if (indonesian) "Kirim" else "Send",
            tint = if (text.isBlank()) Muted else Color(0xFF60CDFF),
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = text.isNotBlank()) { send() }
                .padding(6.dp).size(16.dp).testTag("notification_reply_send")
        )
    }
}

/** Windows-style toast banner for a new notification (bottom-right, above the taskbar). */
@Composable
fun NotificationToast(n: WinNotification, onOpen: () -> Unit, onClose: () -> Unit) {
    Box(modifier = Modifier.width(360.dp).panel().testTag("notification_toast")) {
        NotificationBody(n, onOpen, onClose)
    }
}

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val PanelColor = Color(0xF2202A3F)
private val TileOff = Color(0xFF2D3850)
private val TileOn = Color(0xFF4CC2FF)
private val Muted = Color(0xFF9AA8C0)

private fun Modifier.panel() = this
    .shadow(16.dp, RoundedCornerShape(10.dp))
    .clip(RoundedCornerShape(10.dp))
    .background(PanelColor)
    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(10.dp))

/**
 * Right-side panel stack, as in Windows 11: notification center on top, quick settings below.
 */
@Composable
fun ActionCenter(
    nightLightEnabled: Boolean,
    onNightLightToggle: (Boolean) -> Unit,
    batteryPercent: Int,
    isCharging: Boolean,
    maxHeight: Dp,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val activity = context as? Activity
    val controls = remember { SystemControls(context) }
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
    DisposableEffect(Unit) {
        val stop = controls.observeTorch { torchOn = it }
        onDispose { stop() }
    }

    Column(
        modifier = Modifier.width(360.dp).heightIn(max = maxHeight).testTag("action_center"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ---------- Notification center ----------
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).panel().padding(14.dp)) {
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
                    Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3), fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    AccentButton(strings.allow, Modifier.testTag("grant_notifications")) {
                        NotificationHub.requestAccess(context)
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

        // ---------- Quick settings ----------
        Column(modifier = Modifier.fillMaxWidth().panel().padding(14.dp)) {
            val tiles = buildList {
                add(QuickTile(strings.wifi, "📶", state.wifiEnabled, sub = if (state.wifiConnected) strings.connected else null) {
                    controls.openWifi(activity)
                })
                add(QuickTile(strings.bluetooth, "🅱️", state.bluetoothEnabled) { controls.openBluetooth(activity) })
                add(QuickTile(strings.airplaneMode, "✈️", state.airplaneMode) { controls.openAirplane(activity) })
                if (state.hasFlashlight) add(QuickTile(strings.flashlight, "🔦", torchOn) { controls.setFlashlight(!torchOn) })
                add(QuickTile(strings.doNotDisturb, "🌙", state.doNotDisturb) { controls.toggleDoNotDisturb(activity) })
                add(QuickTile(strings.rotationLock, "🔒", state.rotationLocked) { controls.toggleRotationLock(activity) })
                add(QuickTile(strings.nightLight, "☀️", nightLightEnabled) { onNightLightToggle(!nightLightEnabled) })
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
            var brightness by remember { mutableFloatStateOf(state.brightness) }
            SliderRow("🔆", brightness, tag = "brightness_slider") {
                brightness = it
                controls.setBrightness(activity, it)
            }
            if (!state.canWriteSettings) {
                Text(
                    strings.allowBrightnessHint,
                    color = Color(0xFF4CC2FF),
                    fontSize = 10.sp,
                    modifier = Modifier.clickable { controls.requestWriteSettings(activity) }.padding(start = 34.dp, bottom = 4.dp)
                )
            }
            // Volume
            var volume by remember { mutableFloatStateOf(state.volume) }
            SliderRow("🔊", volume, tag = "volume_slider") {
                volume = it
                controls.setVolume(it)
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${if (isCharging) "🔌" else "🔋"} $batteryPercent%",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { controls.openBattery(activity) }.padding(6.dp)
                )
                Text(
                    "⚙️",
                    fontSize = 16.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { controls.openSystemSettings(activity) }.padding(6.dp)
                )
            }
        }
    }
}

private class QuickTile(
    val label: String,
    val symbol: String,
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
            Text(tile.symbol, fontSize = 16.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(tile.label, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (tile.sub != null) Text(tile.sub, color = Muted, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
private fun SliderRow(symbol: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(symbol, fontSize = 14.sp, modifier = Modifier.width(28.dp))
        WinSlider(value = value, onValueChange = onChange, modifier = Modifier.weight(1f).testTag(tag))
    }
}

/** Thin Windows 11 style slider: 4dp track, round thumb with an accent centre; tap or drag anywhere. */
@Composable
fun WinSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val update: (Float) -> Unit = { x -> onValueChange((x / widthPx).coerceIn(0f, 1f)) }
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
        drawLine(Color(0xFF5A6680), androidx.compose.ui.geometry.Offset(radius, cy), androidx.compose.ui.geometry.Offset(size.width - radius, cy), track, androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(TileOn, androidx.compose.ui.geometry.Offset(radius, cy), androidx.compose.ui.geometry.Offset(x, cy), track, androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(Color(0xFF454F66), radius, androidx.compose.ui.geometry.Offset(x, cy))
        drawCircle(TileOn, radius * 0.55f, androidx.compose.ui.geometry.Offset(x, cy))
    }
}

@Composable
private fun AccentButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = Color(0xFF0B1220),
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
        NotificationBody(n, onOpen, onDismiss, Modifier.background(Color(0xFF2A3550), RoundedCornerShape(8.dp)))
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
                Text(
                    "✕", color = Muted, fontSize = 11.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onDismiss).padding(horizontal = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (n.title.isNotBlank()) Text(n.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (n.text.isNotBlank()) Text(n.text, color = Color(0xFFD5DCEA), fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Windows-style toast banner for a new notification (bottom-right, above the taskbar). */
@Composable
fun NotificationToast(n: WinNotification, onOpen: () -> Unit, onClose: () -> Unit) {
    Box(modifier = Modifier.width(360.dp).panel().testTag("notification_toast")) {
        NotificationBody(n, onOpen, onClose)
    }
}

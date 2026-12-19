package com.bilhaqtech.win11launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tablet
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.InetAddress
import java.text.DateFormat
import java.util.Date
import kotlin.concurrent.thread

class PhoneLinkStrings(
    val title: String,
    val hint: String,
    val thisDevice: (String) -> String,
    val refresh: String,
    val addByIp: String,
    val ipHint: String,
    val noDevices: String,
    val pair: String,
    val accept: String,
    val reject: String,
    val wantsToPair: (String) -> String,
    val waiting: (String) -> String,
    val notConnected: String,
    val notPaired: String,
    val connected: String,
    val ping: String,
    val ring: String,
    val sendFiles: String,
    val sendClipboard: String,
    val unpair: String,
    val clipboardSync: String,
    val notifications: String,
    val noNotifications: String,
    val received: String,
    val copy: String,
    val pingFrom: (String) -> String,
    val sent: String,
    val starting: String,
)

private val EnglishLink = PhoneLinkStrings(
    title = "Phone Link",
    hint = "Install KDE Connect on your phone (Play Store or F-Droid) or PC, be on the same Wi-Fi, and the device shows up here. Pair once to share the clipboard and files, see the phone's notifications and ring it.",
    thisDevice = { "This tablet: $it" },
    refresh = "Refresh",
    addByIp = "Add by IP address",
    ipHint = "192.168.1.20",
    noDevices = "No devices yet. Open KDE Connect on the other device.",
    pair = "Pair",
    accept = "Accept",
    reject = "Reject",
    wantsToPair = { "$it wants to pair with this tablet." },
    waiting = { "Accept the request on $it." },
    notConnected = "Not connected",
    notPaired = "Not paired",
    connected = "Connected",
    ping = "Ping",
    ring = "Ring",
    sendFiles = "Send files",
    sendClipboard = "Send clipboard",
    unpair = "Unpair",
    clipboardSync = "Share what I copy with paired devices",
    notifications = "Notifications",
    noNotifications = "No notifications. On the phone, turn on Notification sync in KDE Connect.",
    received = "Received",
    copy = "Copy",
    pingFrom = { "Ping from $it" },
    sent = "Sent",
    starting = "Starting...",
)

private val IndonesianLink = PhoneLinkStrings(
    title = "Phone Link",
    hint = "Pasang KDE Connect di ponsel (Play Store atau F-Droid) atau PC, sambungkan ke Wi-Fi yang sama, dan perangkat akan muncul di sini. Pasangkan sekali untuk berbagi papan klip dan file, melihat notifikasi ponsel, dan membunyikannya.",
    thisDevice = { "Tablet ini: $it" },
    refresh = "Segarkan",
    addByIp = "Tambah lewat alamat IP",
    ipHint = "192.168.1.20",
    noDevices = "Belum ada perangkat. Buka KDE Connect di perangkat lain.",
    pair = "Pasangkan",
    accept = "Terima",
    reject = "Tolak",
    wantsToPair = { "$it ingin dipasangkan dengan tablet ini." },
    waiting = { "Terima permintaan di $it." },
    notConnected = "Tidak tersambung",
    notPaired = "Belum dipasangkan",
    connected = "Tersambung",
    ping = "Ping",
    ring = "Bunyikan",
    sendFiles = "Kirim file",
    sendClipboard = "Kirim papan klip",
    unpair = "Lepas pasangan",
    clipboardSync = "Bagikan yang saya salin ke perangkat berpasangan",
    notifications = "Notifikasi",
    noNotifications = "Tidak ada notifikasi. Di ponsel, aktifkan Notification sync di KDE Connect.",
    received = "Diterima",
    copy = "Salin",
    pingFrom = { "Ping dari $it" },
    sent = "Terkirim",
    starting = "Memulai...",
)

@Composable
private fun phoneLinkStrings() = if (LocalStrings.current === IndonesianStrings) IndonesianLink else EnglishLink

private val Panel get() = Color(0xFF131824).tone
private val Muted get() = Color(0xFF8FA0B2).tone

@Composable
fun PhoneLinkContent() {
    val context = LocalContext.current
    val engine by PhoneLink.engine.collectAsState()
    LaunchedEffect(Unit) { PhoneLink.start(context) }
    val e = engine
    if (e == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(phoneLinkStrings().starting, color = Muted, fontSize = 13.sp) }
    } else PhoneLinkPane(e)
}

@Composable
fun PhoneLinkPane(engine: PhoneLinkEngine) {
    val s = phoneLinkStrings()
    val context = LocalContext.current
    val devices by engine.devices.collectAsState()
    val events by engine.events.collectAsState()
    var selected by remember { mutableStateOf<String?>(null) }
    // The list puts paired devices first; with nothing picked, the detail shows a pair request, else
    // the top of the list. Taking whichever device was found first instead let the detail jump to
    // another, unpaired device the moment a pair request was accepted.
    val listed = devices.values.sortedWith(compareByDescending<LinkDevice> { it.paired }.thenBy { it.name.lowercase() })
    val current = devices[selected] ?: listed.firstOrNull { it.incomingPair } ?: listed.firstOrNull()

    // A ping shows as a toast, like on other devices
    LaunchedEffect(events) {
        events.filterIsInstance<LinkEvent.Ping>().forEach { p ->
            Toast.makeText(context, s.pingFrom(devices[p.device]?.name ?: p.device), Toast.LENGTH_SHORT).show()
            engine.dismissEvent(p)
        }
    }
    // Looking for devices whenever the window opens
    LaunchedEffect(Unit) { engine.announce() }

    Row(Modifier.fillMaxSize().testTag("phone_link")) {
        // Devices
        Column(
            Modifier.width(280.dp).fillMaxHeight().background(Color(0xFF0F1524).tone).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(s.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(s.thisDevice(engine.identity.name), color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Action(Icons.Outlined.Refresh, s.refresh, "link_refresh") { engine.announce() }
            if (devices.isEmpty()) Text(s.noDevices, color = Muted, fontSize = 12.sp)
            listed.forEach { d ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                        .background(if (d.id == current?.id) Color(0x22FFFFFF) else Color.Transparent)
                        .clickable { selected = d.id }.testTag("link_device_${d.id}").padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(deviceIcon(d.type), null, tint = if (d.connected) Appearance.accent else Muted, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when { !d.paired -> s.notPaired; d.connected -> s.connected; else -> s.notConnected },
                            color = Muted, fontSize = 11.sp,
                        )
                    }
                    if (d.incomingPair) Icon(Icons.Outlined.NotificationsActive, null, tint = Appearance.accent, modifier = Modifier.size(16.dp))
                }
            }
            Box(Modifier.weight(1f))
            AddByIp(s) { address -> thread(isDaemon = true) { runCatching { engine.announce(InetAddress.getByName(address)) } } }
        }
        // The chosen device
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (current == null) {
                Text(s.hint, color = Muted, fontSize = 13.sp)
            } else {
                DeviceDetail(engine, current, s)
            }
            Received(engine, events, devices, s)
            ClipboardSwitch(s)
        }
    }
}

private fun deviceIcon(type: String): ImageVector = when (type) {
    "desktop", "laptop" -> Icons.Outlined.Computer
    "tablet" -> Icons.Outlined.Tablet
    else -> Icons.Outlined.Smartphone
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceDetail(engine: PhoneLinkEngine, d: LinkDevice, s: PhoneLinkStrings) {
    val context = LocalContext.current
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri -> sendUri(engine, d.id, uri, context) }
        if (uris.isNotEmpty()) Toast.makeText(context, s.sent, Toast.LENGTH_SHORT).show()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(deviceIcon(d.type), null, tint = Appearance.accent, modifier = Modifier.size(40.dp))
        Column {
            Text(d.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(when { !d.paired -> s.notPaired; d.connected -> s.connected; else -> s.notConnected }, color = Muted, fontSize = 12.sp)
                d.battery?.let { b ->
                    Icon(if (d.charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd, null, tint = Muted, modifier = Modifier.size(14.dp))
                    Text("$b%", color = Muted, fontSize = 12.sp, modifier = Modifier.testTag("link_battery"))
                }
            }
        }
    }
    when {
        d.incomingPair -> {
            Text(s.wantsToPair(d.name), color = Color.White, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(Icons.Outlined.Check, s.accept, "link_accept", primary = true) { engine.answerPair(d.id, true) }
                Action(Icons.Outlined.Close, s.reject, "link_reject") { engine.answerPair(d.id, false) }
            }
        }
        d.outgoingPair -> Text(s.waiting(d.name), color = Color.White, fontSize = 13.sp)
        !d.paired && d.connected -> Action(Icons.Outlined.Link, s.pair, "link_pair", primary = true) { engine.requestPair(d.id) }
        d.paired -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (d.connected) {
                    Action(Icons.Outlined.TouchApp, s.ping, "link_ping") { engine.ping(d.id) }
                    Action(Icons.Outlined.NotificationsActive, s.ring, "link_ring") { engine.ring(d.id) }
                    Action(Icons.Outlined.UploadFile, s.sendFiles, "link_send_files") { pickFiles.launch(arrayOf("*/*")) }
                    Action(Icons.Outlined.ContentPaste, s.sendClipboard, "link_send_clipboard") {
                        val text = context.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!text.isNullOrEmpty()) thread(isDaemon = true) { engine.sendText(d.id, text) }
                    }
                }
                Action(Icons.Outlined.LinkOff, s.unpair, "link_unpair") { engine.unpair(d.id) }
            }
            Text(s.notifications, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (d.notifications.isEmpty()) Text(s.noNotifications, color = Muted, fontSize = 12.sp)
            val format = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
            d.notifications.reversed().forEach { n ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Panel).padding(10.dp).testTag("link_notification_${n.id}"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.Notifications, null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(n.app, color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Text(format.format(Date(n.time)), color = Muted, fontSize = 11.sp)
                        }
                        if (n.title.isNotBlank()) Text(n.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (n.text.isNotBlank()) Text(n.text, color = Color(0xFFD6DEE8).tone, fontSize = 12.sp)
                    }
                }
            }
        }
        else -> Text(s.notConnected, color = Muted, fontSize = 13.sp)
    }
}

private fun sendUri(engine: PhoneLinkEngine, id: String, uri: Uri, context: android.content.Context) = thread(isDaemon = true) {
    runCatching {
        var name = uri.lastPathSegment ?: "file"
        var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0) ?: name
                size = c.getLong(1)
            }
        }
        if (size >= 0) engine.sendFile(id, name, size) { context.contentResolver.openInputStream(uri)!! }
    }
}

@Composable
private fun Received(engine: PhoneLinkEngine, events: List<LinkEvent>, devices: Map<String, LinkDevice>, s: PhoneLinkStrings) {
    val context = LocalContext.current
    val items = events.filter { it is LinkEvent.FileReceived || it is LinkEvent.TextReceived }
    if (items.isEmpty()) return
    Text(s.received, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    items.reversed().forEach { e ->
        val (from, label) = when (e) {
            is LinkEvent.FileReceived -> e.device to e.file.name
            is LinkEvent.TextReceived -> e.device to e.text
            else -> return@forEach
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Panel)
                .clickable {
                    when (e) {
                        is LinkEvent.FileReceived -> openFile(context, e.file)
                        is LinkEvent.TextReceived -> context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("Phone Link", e.text))
                        else -> Unit
                    }
                }
                .testTag("link_received_$label").padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(if (e is LinkEvent.FileReceived) Icons.Outlined.Description else Icons.Outlined.ContentPaste, null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = Color.White, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(devices[from]?.name ?: from, color = Muted, fontSize = 11.sp)
            }
            if (e is LinkEvent.TextReceived) Text(s.copy, color = Appearance.accent, fontSize = 11.sp)
            Icon(Icons.Outlined.Close, null, tint = Muted, modifier = Modifier.size(16.dp).clickable { engine.dismissEvent(e) })
        }
    }
}

@Composable
private fun ClipboardSwitch(s: PhoneLinkStrings) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(PhoneLink.clipboardSync(context)) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Switch(
            on, { on = it; PhoneLink.setClipboardSync(context, it) },
            modifier = Modifier.testTag("link_clipboard_sync"),
            colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent),
        )
        Text(s.clipboardSync, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun AddByIp(s: PhoneLinkStrings, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Text(s.addByIp, color = Muted, fontSize = 11.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
            cursorBrush = SolidColor(Appearance.accent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(4.dp)).background(Panel)
                .border(1.dp, Color(0x338FA0B2).tone, RoundedCornerShape(4.dp)).padding(8.dp).testTag("link_ip"),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text(s.ipHint, color = Color(0x668FA0B2).tone, fontSize = 12.sp)
                    inner()
                }
            },
        )
        Icon(
            Icons.Outlined.Link, s.addByIp, tint = Appearance.accent,
            modifier = Modifier.size(20.dp).clickable { if (text.isNotBlank()) onAdd(text.trim()) }.testTag("link_ip_add"),
        )
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, tag: String, primary: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(4.dp)).background(if (primary) Appearance.accent else Color(0x1FFFFFFF))
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (primary) Color.Black else Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = if (primary) Color.Black else Color.White, fontSize = 12.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal)
    }
}

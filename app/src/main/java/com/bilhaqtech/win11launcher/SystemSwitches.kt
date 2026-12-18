package com.bilhaqtech.win11launcher

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.nfc.NfcAdapter
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Android switches BDeck flips itself: anyone can read them, Shizuku (the shell user) can set them.
 * Without Shizuku a switch opens Android's own screen for it ([fallback]).
 */
internal enum class SystemSwitch(val fallback: String) {
    AIRPLANE(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
    MOBILE_DATA(Settings.ACTION_WIRELESS_SETTINGS),
    BLUETOOTH(Settings.ACTION_BLUETOOTH_SETTINGS),
    NFC(Settings.ACTION_NFC_SETTINGS),
    LOCATION(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    AUTO_TIME(Settings.ACTION_DATE_SETTINGS),
    AUTO_TIME_ZONE(Settings.ACTION_DATE_SETTINGS),
    CLOCK_24H(Settings.ACTION_DATE_SETTINGS),
    AUTO_BRIGHTNESS(Settings.ACTION_DISPLAY_SETTINGS),
    AUTO_ROTATE(Settings.ACTION_DISPLAY_SETTINGS),
    DARK_MODE(Settings.ACTION_DISPLAY_SETTINGS),
    DO_NOT_DISTURB(Settings.ACTION_SOUND_SETTINGS),
    TOUCH_SOUNDS(Settings.ACTION_SOUND_SETTINGS),
    TOUCH_VIBRATION(Settings.ACTION_SOUND_SETTINGS),
    BATTERY_SAVER(Settings.ACTION_BATTERY_SAVER_SETTINGS),
    LOCK_SCREEN_NOTIFICATIONS("android.settings.NOTIFICATION_SETTINGS");

    /** The public Settings.System key BDeck can write itself once it may modify system settings. */
    val systemKey: String? get() = when (this) {
        CLOCK_24H -> Settings.System.TIME_12_24
        AUTO_BRIGHTNESS -> Settings.System.SCREEN_BRIGHTNESS_MODE
        AUTO_ROTATE -> Settings.System.ACCELEROMETER_ROTATION
        TOUCH_SOUNDS -> Settings.System.SOUND_EFFECTS_ENABLED
        TOUCH_VIBRATION -> Settings.System.HAPTIC_FEEDBACK_ENABLED
        else -> null
    }

    fun systemValue(on: Boolean): String = if (this == CLOCK_24H) (if (on) "24" else "12") else (if (on) "1" else "0")

    /** Whether this device has the hardware at all. */
    fun available(context: Context): Boolean = when (this) {
        MOBILE_DATA -> context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        NFC -> runCatching { NfcAdapter.getDefaultAdapter(context) != null }.getOrDefault(false)
        BLUETOOTH -> context.getSystemService(BluetoothManager::class.java)?.adapter != null
        else -> true
    }

    fun read(context: Context): Boolean = runCatching {
        val r = context.contentResolver
        when (this) {
            AIRPLANE -> Settings.Global.getInt(r, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            MOBILE_DATA -> Settings.Global.getInt(r, "mobile_data", 0) == 1
            BLUETOOTH -> context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
            NFC -> NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
            LOCATION -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) context.getSystemService(LocationManager::class.java).isLocationEnabled
                else @Suppress("DEPRECATION") Settings.Secure.getInt(r, Settings.Secure.LOCATION_MODE, 0) != 0
            AUTO_TIME -> Settings.Global.getInt(r, Settings.Global.AUTO_TIME, 1) == 1
            AUTO_TIME_ZONE -> Settings.Global.getInt(r, Settings.Global.AUTO_TIME_ZONE, 1) == 1
            CLOCK_24H -> android.text.format.DateFormat.is24HourFormat(context)
            AUTO_BRIGHTNESS -> Settings.System.getInt(r, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            AUTO_ROTATE -> Settings.System.getInt(r, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            DARK_MODE -> context.getSystemService(android.app.UiModeManager::class.java)?.nightMode == android.app.UiModeManager.MODE_NIGHT_YES
            DO_NOT_DISTURB -> context.getSystemService(android.app.NotificationManager::class.java)
                ?.currentInterruptionFilter.let { it != null && it != android.app.NotificationManager.INTERRUPTION_FILTER_ALL }
            TOUCH_SOUNDS -> Settings.System.getInt(r, Settings.System.SOUND_EFFECTS_ENABLED, 1) == 1
            TOUCH_VIBRATION -> Settings.System.getInt(r, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1
            BATTERY_SAVER -> context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
            LOCK_SCREEN_NOTIFICATIONS -> Settings.Secure.getInt(r, "lock_screen_show_notifications", 1) == 1
        }
    }.getOrDefault(false)

    /** The shell command that sets it. */
    fun command(on: Boolean): String = when (this) {
        AIRPLANE -> "cmd connectivity airplane-mode ${if (on) "enable" else "disable"}"
        MOBILE_DATA -> "svc data ${if (on) "enable" else "disable"}"
        BLUETOOTH -> if (on) "cmd bluetooth_manager enable || svc bluetooth enable" else "cmd bluetooth_manager disable || svc bluetooth disable"
        NFC -> "svc nfc ${if (on) "enable" else "disable"}"
        LOCATION -> "cmd location set-location-enabled $on"
        AUTO_TIME -> "settings put global auto_time ${if (on) 1 else 0}"
        AUTO_TIME_ZONE -> "settings put global auto_time_zone ${if (on) 1 else 0}"
        DARK_MODE -> "cmd uimode night ${if (on) "yes" else "no"}"
        DO_NOT_DISTURB -> "cmd notification set_dnd ${if (on) "priority" else "off"}"
        LOCK_SCREEN_NOTIFICATIONS -> "settings put secure lock_screen_show_notifications ${if (on) 1 else 0}"
        BATTERY_SAVER -> "cmd power set-mode ${if (on) 1 else 0} || settings put global low_power ${if (on) 1 else 0}"
        else -> "settings put system $systemKey ${systemValue(on)}"
    }

    /** Sets it without the shell where Android lets BDeck: system settings, and Do Not Disturb once BDeck has its access. */
    fun writeDirect(context: Context, on: Boolean): Boolean = runCatching {
        val key = systemKey
        when {
            key != null -> Settings.System.canWrite(context) && Settings.System.putString(context.contentResolver, key, systemValue(on))
            this == DO_NOT_DISTURB -> {
                val nm = context.getSystemService(android.app.NotificationManager::class.java)
                nm.isNotificationPolicyAccessGranted.also {
                    if (it) nm.setInterruptionFilter(
                        if (on) android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY else android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                    )
                }
            }
            else -> false
        }
    }.getOrDefault(false)
}

/** "Modify system settings": BDeck writes brightness, timeout and the like itself once it has it; Shizuku grants it silently. */
internal object SystemWrite {
    fun allowed(context: Context) = Settings.System.canWrite(context)

    suspend fun ensure(context: Context): Boolean {
        if (allowed(context)) return true
        if (ShizukuShell.state.value == ShizukuShell.State.READY) ShizukuShell.run("appops set ${context.packageName} WRITE_SETTINGS allow")
        return allowed(context)
    }

    /** Android's one-time page for the permission, when there is no Shizuku. */
    fun ask(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun putInt(context: Context, key: String, value: Int) =
        runCatching { Settings.System.putInt(context.contentResolver, key, value) }.getOrDefault(false)
}

private fun shizukuNeeded(context: Context) =
    if (context.resources.configuration.locales[0].language == "in" || context.resources.configuration.locales[0].language == "id")
        "Shizuku belum terhubung: dibuka di pengaturan Android" else "Shizuku is not connected: opening Android's settings"

/** Text size across Android (Settings > Accessibility). */
internal object FontScale {
    val steps = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f)
    fun read(context: Context): Float = Settings.System.getFloat(context.contentResolver, Settings.System.FONT_SCALE, 1f)
    fun command(scale: Float) = "settings put system font_scale $scale"
}

/** A switch row's state: flips at once, then follows what Android reports. */
@Composable
internal fun rememberSystemSwitch(switch: SystemSwitch): Pair<Boolean, (Boolean) -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var value by remember { mutableStateOf(switch.read(context)) }
    var pendingUntil by remember { mutableStateOf(0L) }
    LaunchedEffect(switch) {
        while (true) {
            if (System.currentTimeMillis() > pendingUntil) value = switch.read(context)
            delay(1500)
        }
    }
    return value to set@{ on: Boolean ->
        if (switch.writeDirect(context, on)) {
            value = on
            return@set
        }
        if (ShizukuShell.state.value != ShizukuShell.State.READY) {
            android.widget.Toast.makeText(context, shizukuNeeded(context), android.widget.Toast.LENGTH_LONG).show()
            openSystemSettings(context, switch.fallback)
        } else {
            value = on
            pendingUntil = System.currentTimeMillis() + 4000
            scope.launch {
                val error = shellError(ShizukuShell.run(switch.command(on)))
                delay(1200)
                pendingUntil = 0
                value = switch.read(context)
                if (error != null) android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
internal fun SystemSwitchControl(switch: SystemSwitch) {
    val (on, set) = rememberSystemSwitch(switch)
    Switch(
        checked = on, onCheckedChange = set,
        colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone),
        modifier = Modifier.testTag("switch_${switch.name.lowercase()}")
    )
}

private val BtMuted get() = Color(0xFFA9B4C0).tone
private val BtCard get() = Color(0xFF262A33).tone

private fun bluetoothAllowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

/** Settings > Bluetooth & devices > Bluetooth: on or off, paired devices, pairing new ones. */
@SuppressLint("MissingPermission") // every call below runs only once bluetoothAllowed() is true
@Composable
internal fun BluetoothSettingsPage() {
    val context = LocalContext.current
    val id = LocalStrings.current === IndonesianStrings
    val adapter = remember { context.getSystemService(BluetoothManager::class.java)?.adapter }
    val (on, set) = rememberSystemSwitch(SystemSwitch.BLUETOOTH)
    var allowed by remember { mutableStateOf(bluetoothAllowed(context)) }
    var round by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { allowed = bluetoothAllowed(context) }
    val found = remember { mutableStateListOf<BluetoothDevice>() }
    var searching by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf<String?>(null) }

    DisposableEffect(allowed) {
        if (!allowed) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        @Suppress("DEPRECATION") val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                        if (device.bondState != BluetoothDevice.BOND_BONDED && found.none { it.address == device.address } && !device.name.isNullOrBlank()) found += device
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> searching = false
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        if (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, 0) != BluetoothDevice.BOND_BONDING) pairing = null
                        found.removeAll { it.bondState == BluetoothDevice.BOND_BONDED }
                        round++
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { adapter?.cancelDiscovery() }
        }
    }

    BtHero(on, id, set)
    if (adapter == null) return
    if (!allowed) {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).background(BtCard).padding(16.dp)) {
            Text(if (id) "Izinkan BDeck melihat perangkat Bluetooth" else "Let BDeck see Bluetooth devices", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (id) "Diperlukan untuk menampilkan perangkat yang sudah dipasangkan dan memasangkan yang baru." else "Needed to list paired devices and pair new ones.",
                color = BtMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
            )
            BtPill(if (id) "Izinkan" else "Allow", Appearance.accent, Color(0xFF0B1220).tone, "bt_allow") {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ask.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
            }
        }
        return
    }
    if (!on) return

    val paired = remember(round, on) { runCatching { adapter.bondedDevices.toList() }.getOrDefault(emptyList()).sortedBy { it.name.orEmpty() } }
    Text(if (id) "Perangkat dipasangkan" else "Paired devices", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    if (paired.isEmpty()) Text(if (id) "Belum ada perangkat" else "No devices yet", color = BtMuted, fontSize = 12.sp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        paired.forEach { d ->
            BtRow(deviceIcon(d), d.name ?: d.address, if (id) "Dipasangkan" else "Paired") {
                BtPill(if (id) "Lepas" else "Remove", Color.White.copy(alpha = 0.08f), Color.White, "bt_remove_${d.address}") {
                    // Unpairing is not open to apps on every Android version: Android's screen does it there
                    val removed = runCatching { d.javaClass.getMethod("removeBond").invoke(d) as Boolean }.getOrDefault(false)
                    if (removed) round++ else openSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (id) "Tambah perangkat" else "Add a device", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (searching) CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        else BtPill(if (id) "Cari" else "Search", Appearance.accent, Color(0xFF0B1220).tone, "bt_search") {
            found.clear()
            searching = runCatching { adapter.startDiscovery() }.getOrDefault(false)
        }
    }
    if (searching && found.isEmpty()) Text(
        if (id) "Pastikan perangkat dalam mode berpasangan..." else "Make sure the device is in pairing mode...", color = BtMuted, fontSize = 12.sp
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        found.forEach { d ->
            val busy = pairing == d.address
            BtRow(deviceIcon(d), d.name ?: d.address, if (busy) (if (id) "Memasangkan..." else "Pairing...") else d.address) {
                if (busy) CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                else BtPill(if (id) "Pasangkan" else "Pair", Appearance.accent, Color(0xFF0B1220).tone, "bt_pair_${d.address}") {
                    runCatching { adapter.cancelDiscovery() }
                    searching = false
                    if (runCatching { d.createBond() }.getOrDefault(false)) pairing = d.address
                }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(8.dp)).background(BtCard)
            .clickable { openSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS) }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (id) "Profil audio dan opsi perangkat" else "Audio profiles and device options", color = Color.White, fontSize = 13.sp)
            Text(if (id) "Hanya bisa diubah di pengaturan Android" else "Only Android's settings can change these", color = BtMuted, fontSize = 11.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = BtMuted, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun BtHero(on: Boolean, id: Boolean, set: (Boolean) -> Unit) {
    val accent = Appearance.accent
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = if (on) 0.5f else 0.18f), Color(0xFF26305A).tone, Color(0xFF1B1F2E).tone)))
            .padding(18.dp).testTag("bluetooth_page"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(if (on) Icons.Outlined.BluetoothSearching else Icons.Outlined.Bluetooth, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Bluetooth", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (on) (if (id) "Aktif, bisa ditemukan saat halaman ini terbuka" else "On, discoverable while this page is open") else (if (id) "Mati" else "Off"),
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp
            )
        }
        Switch(
            checked = on, onCheckedChange = set,
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color(0xFF0B1220).tone),
            modifier = Modifier.testTag("switch_bluetooth")
        )
    }
}

@Composable
private fun BtRow(icon: ImageVector, title: String, subtitle: String, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(BtCard).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = BtMuted, fontSize = 11.sp)
        }
        trailing()
    }
}

@Composable
private fun BtPill(label: String, bg: Color, fg: Color, tag: String, onClick: () -> Unit) {
    Text(
        label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@SuppressLint("MissingPermission")
private fun deviceIcon(d: BluetoothDevice): ImageVector = when (runCatching { d.bluetoothClass?.majorDeviceClass }.getOrNull()) {
    BluetoothClass.Device.Major.AUDIO_VIDEO -> Icons.Outlined.Headphones
    BluetoothClass.Device.Major.PHONE -> Icons.Outlined.PhoneAndroid
    BluetoothClass.Device.Major.COMPUTER -> Icons.Outlined.Computer
    BluetoothClass.Device.Major.WEARABLE -> Icons.Outlined.Watch
    BluetoothClass.Device.Major.PERIPHERAL ->
        if ((runCatching { d.bluetoothClass.deviceClass }.getOrDefault(0) and 0x40) != 0) Icons.Outlined.Keyboard else Icons.Outlined.Mouse
    else -> Icons.Outlined.Bluetooth
}

/** Big on/off tile at the top of a settings page, like Windows quick settings: tap flips it, the arrow opens more. */
@Composable
internal fun SwitchTile(icon: ImageVector, label: String, status: String, on: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val accent = Appearance.accent
    val top by androidx.compose.animation.animateColorAsState(if (on) accent else Color.White.copy(alpha = 0.07f), label = "tile")
    val bottom by androidx.compose.animation.animateColorAsState(if (on) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.04f), label = "tile2")
    val fg = if (on) Color(0xFF0B1220).tone else Color.White
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(Brush.verticalGradient(listOf(top, bottom)))
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
        Text(status, color = fg.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A tile bound to an Android switch. */
@Composable
internal fun SystemSwitchTile(switch: SystemSwitch, icon: ImageVector, label: String, onText: String, offText: String, modifier: Modifier) {
    val (on, set) = rememberSystemSwitch(switch)
    SwitchTile(icon, label, if (on) onText else offText, on, "tile_${switch.name.lowercase()}", modifier) { set(!on) }
}

/** Text size across Android: five sizes shown as they will look. */
@Composable
internal fun FontScalePicker() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val id = LocalStrings.current === IndonesianStrings
    var current by remember { mutableStateOf(FontScale.read(context)) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.05f)).padding(16.dp)) {
        Text(if (id) "Ukuran teks" else "Text size", color = Color.White, fontSize = 13.sp)
        Text(
            if (id) "Berlaku untuk semua aplikasi Android" else "Applies to every Android app",
            color = BtMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 12.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            FontScale.steps.forEach { step ->
                val selected = kotlin.math.abs(step - current) < 0.04f
                val border by androidx.compose.animation.animateColorAsState(if (selected) Appearance.accent else Color.Transparent, label = "scale")
                Box(
                    Modifier.size(width = 64.dp, height = 56.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Appearance.accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
                        .border(1.5.dp, border, RoundedCornerShape(8.dp))
                        .clickable {
                            if (ShizukuShell.state.value != ShizukuShell.State.READY) openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS)
                            else {
                                current = step
                                scope.launch { ShizukuShell.run(FontScale.command(step)) }
                            }
                        }.testTag("font_scale_$step"),
                    contentAlignment = Alignment.Center
                ) { Text("Aa", color = Color.White, fontSize = (13 * step).sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }
    }
}

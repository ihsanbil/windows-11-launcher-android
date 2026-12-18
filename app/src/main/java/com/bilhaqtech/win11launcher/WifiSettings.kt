package com.bilhaqtech.win11launcher

import android.content.Context
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.wifi.WifiManager
import android.provider.Settings
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A network in range, strongest reading per name. */
internal data class WifiNetwork(val ssid: String, val rssi: Int, val frequency: Int, val security: String)

/** A network Android remembers. */
internal data class SavedWifi(val id: Int, val ssid: String, val security: String)

internal data class WifiState(val enabled: Boolean, val connected: String?, val networks: List<WifiNetwork>, val saved: List<SavedWifi>)

private val SCAN_LINE = Regex("""^\s*([0-9a-fA-F]{2}(?::[0-9a-fA-F]{2}){5})\s+(\d+)\s+(-?\d+)\s+\S+\s+(.*?)\s*((?:\[[^\]]*])*)\s*$""")
private val SAVED_LINE = Regex("""^\s*(\d+)\s+(.*?)\s+(\S+)\s*$""")
private val CONNECTED = Regex("""connected to "?(.*?)"?\s*$""", RegexOption.IGNORE_CASE)

/** `cmd wifi list-scan-results`: hidden networks left out, one entry per name, strongest first. */
internal fun parseScanResults(text: String): List<WifiNetwork> = text.lineSequence().mapNotNull { line ->
    val m = SCAN_LINE.find(line) ?: return@mapNotNull null
    val ssid = m.groupValues[4].removeSurrounding("\"")
    if (ssid.isBlank()) null else WifiNetwork(ssid, m.groupValues[3].toInt(), m.groupValues[2].toInt(), wifiSecurity(m.groupValues[5]))
}.groupBy { it.ssid }.values.map { same -> same.maxBy { it.rssi } }.sortedByDescending { it.rssi }

/** `cmd wifi list-networks`. */
internal fun parseSavedNetworks(text: String): List<SavedWifi> = text.lineSequence().drop(1).mapNotNull { line ->
    val m = SAVED_LINE.find(line) ?: return@mapNotNull null
    SavedWifi(m.groupValues[1].toInt(), m.groupValues[2].removeSurrounding("\""), m.groupValues[3])
}.toList()

/** `cmd wifi status`: on or off, null when it does not say. */
internal fun parseWifiEnabled(status: String): Boolean? = when {
    status.contains("Wifi is enabled", ignoreCase = true) -> true
    status.contains("Wifi is disabled", ignoreCase = true) -> false
    else -> null
}

/** `cmd wifi status`: the network it is connected to. */
internal fun parseConnectedSsid(status: String): String? = status.lineSequence()
    .firstNotNullOfOrNull { line -> CONNECTED.find(line.trim())?.groupValues?.get(1) }
    ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }

/** The security word `cmd wifi connect-network` takes, from a scan result's flags. */
internal fun wifiSecurity(flags: String): String = when {
    flags.contains("EAP") -> "eap"
    flags.contains("PSK") -> "wpa2"
    flags.contains("SAE") -> "wpa3"
    flags.contains("OWE") -> "owe"
    flags.contains("WEP") -> "wep"
    else -> "open"
}

/** 0 to 4 bars, as the status bar shows them. */
internal fun signalLevel(rssi: Int): Int = when {
    rssi >= -55 -> 4
    rssi >= -66 -> 3
    rssi >= -77 -> 2
    rssi >= -88 -> 1
    else -> 0
}

/** Null when a shell command went through, else its message (or that Shizuku did not answer). */
internal fun shellError(out: String?): String? = when {
    out == null -> "Shizuku tidak menjawab / did not answer"
    Regex("(?i)exception|error|unknown command|not allowed|permission denial|failed").containsMatchIn(out) ->
        out.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(160)
    else -> null
}

internal fun shellArg(text: String) = "'" + text.replace("'", "'\\''") + "'"

internal fun wifiConnectCommand(ssid: String, security: String, password: String?) =
    "cmd wifi connect-network ${shellArg(ssid)} $security" + (password?.let { " " + shellArg(it) } ?: "")

/** Wi-Fi through Android's own `cmd wifi`, run as the shell user with Shizuku. */
internal object WifiControl {
    private const val SPLIT = "--bdeck--"
    private const val KEY_ALIAS = "bdeck_wifi"

    /**
     * What Android itself reports: on/off and the connection come from its public API, so the page
     * always matches Android's own settings. Networks nearby come from the API when BDeck may see
     * them, else from the shell; saved networks only from the shell (Shizuku).
     */
    @Suppress("DEPRECATION") // connectionInfo and scanResults are still how an app reads them
    @SuppressLint("MissingPermission")
    suspend fun read(context: Context): WifiState? = withContext(Dispatchers.IO) {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java) ?: return@withContext null
        val enabled = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val onWifi = runCatching { cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }.getOrDefault(false)
        var ssid = runCatching { wm.connectionInfo?.ssid?.removeSurrounding("\"") }.getOrNull()?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        var networks = if (canSeeNetworks(context)) runCatching {
            wm.scanResults.mapNotNull { r ->
                val name = r.SSID?.removeSurrounding("\"").orEmpty()
                if (name.isBlank()) null else WifiNetwork(name, r.level, r.frequency, wifiSecurity(r.capabilities.orEmpty()))
            }.groupBy { it.ssid }.values.map { same -> same.maxBy { it.rssi } }.sortedByDescending { it.rssi }
        }.getOrDefault(emptyList()) else emptyList()
        var saved = emptyList<SavedWifi>()
        if (ShizukuShell.state.value == ShizukuShell.State.READY) {
            val out = ShizukuShell.run("cmd wifi status; echo $SPLIT; cmd wifi list-networks; echo $SPLIT; cmd wifi list-scan-results")
            val parts = out?.split(SPLIT).orEmpty()
            if (parts.size >= 3) {
                if (ssid == null && onWifi) ssid = parseConnectedSsid(parts[0])
                saved = parseSavedNetworks(parts[1])
                if (networks.isEmpty()) networks = parseScanResults(parts[2])
            }
        }
        // Connected but the name is hidden from BDeck: still show that it is connected
        val connected = if (onWifi) ssid ?: CONNECTED_UNNAMED else null
        WifiState(enabled, connected, networks, saved)
    }

    const val CONNECTED_UNNAMED = "\u0000wifi"

    /** BDeck may read networks nearby (location, or nearby devices on Android 13+). */
    fun canSeeNetworks(context: Context): Boolean {
        fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
        return granted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            (Build.VERSION.SDK_INT >= 33 && granted(Manifest.permission.NEARBY_WIFI_DEVICES))
    }

    /** With Shizuku the permissions are granted without asking (they are BDeck's own, declared ones). */
    suspend fun grantWithShell(context: Context): Boolean {
        val pkg = context.packageName
        ShizukuShell.run("pm grant $pkg android.permission.ACCESS_FINE_LOCATION; pm grant $pkg android.permission.ACCESS_COARSE_LOCATION" +
            if (Build.VERSION.SDK_INT >= 33) "; pm grant $pkg android.permission.NEARBY_WIFI_DEVICES" else "")
        return canSeeNetworks(context)
    }

    /** Starts a scan; an error message from Android when it refused. */
    @Suppress("DEPRECATION")
    suspend fun scan(context: Context) {
        val viaApi = runCatching { context.applicationContext.getSystemService(WifiManager::class.java)?.startScan() == true }.getOrDefault(false)
        if (!viaApi && ShizukuShell.state.value == ShizukuShell.State.READY) ShizukuShell.run("cmd wifi start-scan")
    }

    /** Null when done, else what went wrong. */
    suspend fun setEnabled(on: Boolean): String? = shellError(ShizukuShell.run("cmd wifi set-wifi-enabled ${if (on) "enabled" else "disabled"}"))


    /** Connects and waits for it; a wrong password leaves nothing saved behind. */
    suspend fun connect(context: Context, network: WifiNetwork, password: String?): Boolean {
        val wasSaved = parseSavedNetworks(ShizukuShell.run("cmd wifi list-networks").orEmpty()).any { it.ssid == network.ssid }
        val out = ShizukuShell.run(wifiConnectCommand(network.ssid, network.security, password)) ?: return false
        if (out.contains("Unknown command", true) || out.contains("Exception") || out.contains("failed", true)) return false
        repeat(20) {
            delay(1000)
            if (parseConnectedSsid(ShizukuShell.run("cmd wifi status").orEmpty()) == network.ssid) {
                if (password != null) rememberPassword(context, network.ssid, password)
                return true
            }
        }
        if (!wasSaved) parseSavedNetworks(ShizukuShell.run("cmd wifi list-networks").orEmpty())
            .filter { it.ssid == network.ssid }.forEach { ShizukuShell.run("cmd wifi forget-network ${it.id}") }
        return false
    }

    suspend fun forget(context: Context, ssid: String, saved: List<SavedWifi>) {
        saved.filter { it.ssid == ssid }.forEach { ShizukuShell.run("cmd wifi forget-network ${it.id}") }
        prefs(context).edit().remove(key(ssid)).apply()
    }

    fun password(context: Context, ssid: String): String? =
        prefs(context).getString(key(ssid), null)?.let { Secrets.open(KEY_ALIAS, it) }

    private fun rememberPassword(context: Context, ssid: String, password: String) {
        Secrets.seal(KEY_ALIAS, password)?.let { prefs(context).edit().putString(key(ssid), it).apply() }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("wifi", Context.MODE_PRIVATE)
    private fun key(ssid: String) = "pw_" + Base64.encodeToString(ssid.toByteArray(), Base64.NO_WRAP)
}

private val WifiMuted get() = Color(0xFFA9B4C0).tone
private val WifiCard get() = Color(0xFF262A33).tone
private val Good = Color(0xFF6CCB5F)
private val Warn = Color(0xFFFFB454)

/** Settings > Network > Wi-Fi: everything here, with Shizuku; without it, Android's own Wi-Fi panel. */
@Composable
internal fun WifiSettingsPage(openShizuku: () -> Unit) {
    val context = LocalContext.current
    val shizuku by ShizukuShell.state.collectAsState()
    val ready = shizuku == ShizukuShell.State.READY
    var state by remember { mutableStateOf<WifiState?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var canSee by remember { mutableStateOf(WifiControl.canSeeNetworks(context)) }
    val scope = rememberCoroutineScope()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        canSee = WifiControl.canSeeNetworks(context); round++
    }
    LaunchedEffect(ready) { if (ready && !canSee) canSee = WifiControl.grantWithShell(context) }
    LaunchedEffect(ready, round, canSee) {
        state = WifiControl.read(context) ?: state
        while (true) {
            if (state?.enabled == true) {
                scanning = true
                WifiControl.scan(context)
                delay(3500)
            }
            state = WifiControl.read(context) ?: state
            scanning = false
            delay(10_000)
        }
    }
    WifiPageContent(
        state = state, ready = ready, scanning = scanning, busy = busy, failed = failed, notice = notice,
        canSeeNetworks = canSee,
        onAllowNetworks = {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.NEARBY_WIFI_DEVICES
            ask.launch(perms.toTypedArray())
        },
        storedPassword = { WifiControl.password(context, it) },
        onToggle = { on ->
            if (!ready) openWifiPanel(context)
            else scope.launch {
                state = state?.copy(enabled = on)
                notice = WifiControl.setEnabled(on)
                delay(1500)
                round++
            }
        },
        onRescan = { round++ },
        onConnect = { network, password ->
            if (!ready) openWifiPanel(context)
            else scope.launch {
                busy = network.ssid
                failed = null
                val ok = WifiControl.connect(context, network, password)
                busy = null
                if (!ok) failed = network.ssid
                round++
            }
        },
        onForget = { ssid ->
            scope.launch {
                WifiControl.forget(context, ssid, state?.saved.orEmpty())
                round++
            }
        },
        openShizuku = openShizuku,
        openAdvanced = { openSystemSettings(context, Settings.ACTION_WIFI_SETTINGS) },
    )
}

private fun openWifiPanel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) openSystemSettings(context, Settings.Panel.ACTION_WIFI)
    else openSystemSettings(context, Settings.ACTION_WIFI_SETTINGS)
}

@Composable
internal fun WifiPageContent(
    state: WifiState?,
    ready: Boolean,
    scanning: Boolean,
    busy: String?,
    failed: String?,
    storedPassword: (String) -> String?,
    onToggle: (Boolean) -> Unit,
    notice: String? = null,
    canSeeNetworks: Boolean = true,
    onAllowNetworks: () -> Unit = {},
    onRescan: () -> Unit,
    onConnect: (WifiNetwork, String?) -> Unit,
    onForget: (String) -> Unit,
    openShizuku: () -> Unit,
    openAdvanced: () -> Unit,
) {
    val id = LocalStrings.current === IndonesianStrings
    val accent = Appearance.accent
    val enabled = state?.enabled ?: false
    val connected = state?.connected
    val strength = state?.networks?.firstOrNull { it.ssid == connected }?.let { signalLevel(it.rssi) } ?: if (connected != null) 4 else 0

    // Hero: the connection at a glance, with the switch
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = if (enabled) 0.5f else 0.18f), Color(0xFF1E3550).tone, Color(0xFF1B1F2E).tone)))
            .padding(18.dp).testTag("wifi_page"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            SignalArcs(if (enabled) strength else 0, Color.White, Modifier.size(30.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Wi-Fi", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    state == null -> if (id) "Membaca status..." else "Reading status..."
                    !enabled -> if (id) "Wi-Fi mati" else "Wi-Fi is off"
                    connected == WifiControl.CONNECTED_UNNAMED -> if (id) "Terhubung ke Wi-Fi" else "Connected to Wi-Fi"
                    connected != null -> (if (id) "Terhubung ke " else "Connected to ") + connected
                    else -> if (id) "Belum terhubung" else "Not connected"
                },
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = enabled, onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color(0xFF0B1220).tone),
            modifier = Modifier.testTag("wifi_toggle")
        )
    }

    if (notice != null) Text(
        (if (id) "Android menolak: " else "Android refused: ") + notice,
        color = Color(0xFFFF8A80), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp).testTag("wifi_notice")
    )
    if (!canSeeNetworks && enabled) Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).background(WifiCard).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(if (id) "Izinkan BDeck melihat jaringan di sekitar" else "Let BDeck see networks nearby", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (id) "Android meminta izin lokasi untuk menampilkan nama Wi-Fi. BDeck tidak menyimpan atau mengirim lokasi Anda."
                else "Android asks for location access to show Wi-Fi names. BDeck does not keep or send your location.",
                color = WifiMuted, fontSize = 12.sp
            )
        }
        PillAction(if (id) "Izinkan" else "Allow", accent, Color(0xFF0B1220).tone, "wifi_allow", onAllowNetworks)
    }
    if (!ready) {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(10.dp)).background(WifiCard).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Bolt, contentDescription = null, tint = Warn, modifier = Modifier.size(20.dp))
                Text(
                    if (id) "Aktifkan Shizuku untuk mengatur Wi-Fi di sini" else "Turn on Shizuku to manage Wi-Fi here",
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp)
                )
            }
            Text(
                if (id) "Android tidak mengizinkan aplikasi biasa memindai dan menyambung Wi-Fi. Dengan Shizuku, BDeck memakai perintah Wi-Fi milik Android sendiri. Tanpa Shizuku, panel Wi-Fi Android muncul di atas desktop."
                else "Android does not let ordinary apps scan for and join Wi-Fi. With Shizuku, BDeck uses Android's own Wi-Fi commands. Without it, Android's Wi-Fi panel opens over the desktop.",
                color = WifiMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillAction(if (id) "Siapkan Shizuku" else "Set up Shizuku", accent, Color(0xFF0B1220).tone, "wifi_setup_shizuku", openShizuku)
                PillAction(if (id) "Panel Wi-Fi Android" else "Android Wi-Fi panel", Color.White.copy(alpha = 0.1f), Color.White, "wifi_panel") { onToggle(!enabled) }
            }
        }
        return
    }

    if (enabled) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (id) "Jaringan tersedia" else "Available networks", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (scanning) {
                val turn by rememberInfiniteTransition(label = "scan").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "turn")
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp).rotate(turn))
                Text(if (id) "Memindai" else "Scanning", color = WifiMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
            } else IconButton(onClick = onRescan, modifier = Modifier.testTag("wifi_rescan")) {
                Icon(Icons.Outlined.Refresh, contentDescription = if (id) "Pindai ulang" else "Scan again", tint = WifiMuted)
            }
        }
        val networks = state?.networks.orEmpty().sortedByDescending { it.ssid == connected }
        if (networks.isEmpty()) Text(
            if (state == null || scanning) (if (id) "Mencari jaringan di sekitar..." else "Looking for networks nearby...")
            else (if (id) "Tidak ada jaringan terdeteksi" else "No networks found"),
            color = WifiMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
        )
        val savedNames = state?.saved.orEmpty().map { it.ssid }.toSet()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            networks.forEach { n ->
                NetworkRow(
                    n, connected = n.ssid == connected, saved = n.ssid in savedNames, busy = busy == n.ssid, failed = failed == n.ssid,
                    storedPassword = storedPassword, onConnect = onConnect, onForget = onForget, id = id
                )
            }
        }
        val away = state?.saved.orEmpty().filter { s -> networks.none { it.ssid == s.ssid } }
        if (away.isNotEmpty()) {
            Text(if (id) "Jaringan tersimpan" else "Known networks", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                away.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(WifiCard).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SignalArcs(0, WifiMuted, Modifier.size(20.dp))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(s.ssid, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (id) "Di luar jangkauan" else "Out of range", color = WifiMuted, fontSize = 11.sp)
                        }
                        PillAction(if (id) "Lupakan" else "Forget", Color.White.copy(alpha = 0.08f), Color.White, "wifi_forget_${s.ssid}") { onForget(s.ssid) }
                    }
                }
            }
        }
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(8.dp)).background(WifiCard).clickable(onClick = openAdvanced)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (id) "IP statis, proxy, dan opsi lanjutan" else "Static IP, proxy and advanced options", color = Color.White, fontSize = 13.sp)
            Text(if (id) "Hanya bisa diubah di pengaturan Android" else "Only Android's settings can change these", color = WifiMuted, fontSize = 11.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = WifiMuted, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun NetworkRow(
    n: WifiNetwork,
    connected: Boolean,
    saved: Boolean,
    busy: Boolean,
    failed: Boolean,
    storedPassword: (String) -> String?,
    onConnect: (WifiNetwork, String?) -> Unit,
    onForget: (String) -> Unit,
    id: Boolean,
) {
    val accent = Appearance.accent
    var open by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    val secure = n.security !in setOf("open", "owe")
    val supported = n.security != "eap" && n.security != "wep"
    val known = remember(n.ssid, saved) { storedPassword(n.ssid) }
    val bg by animateColorAsState(if (open || connected) Color(0xFF2E3440).tone else WifiCard, label = "row")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg)
            .clickable { open = !open }.testTag("wifi_net_${n.ssid}").padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                SignalArcs(signalLevel(n.rssi), if (connected) accent else Color.White, Modifier.size(22.dp))
                if (secure) Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp).align(Alignment.BottomEnd))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(n.ssid, color = Color.White, fontSize = 13.sp, fontWeight = if (connected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val band = when { n.frequency > 5900 -> "6 GHz"; n.frequency > 4900 -> "5 GHz"; else -> "2.4 GHz" }
                val what = when {
                    connected -> if (id) "Terhubung, aman" else "Connected, secured"
                    busy -> if (id) "Menyambungkan..." else "Connecting..."
                    saved -> if (id) "Tersimpan" else "Saved"
                    !secure -> if (id) "Terbuka" else "Open"
                    else -> if (id) "Aman" else "Secured"
                }
                Text("$what  ·  $band", color = if (connected) Good else WifiMuted, fontSize = 11.sp)
            }
            if (busy) CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            else if (connected) Box(Modifier.size(8.dp).clip(CircleShape).background(Good))
        }
        AnimatedVisibility(open && !busy) {
            Column(Modifier.padding(top = 10.dp)) {
                when {
                    !supported -> Text(
                        if (id) "Jaringan kantor (EAP) dan WEP hanya bisa disambungkan dari pengaturan Android." else "Enterprise (EAP) and WEP networks can only be joined in Android's settings.",
                        color = WifiMuted, fontSize = 12.sp
                    )
                    connected -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillAction(if (id) "Lupakan jaringan" else "Forget network", Color.White.copy(alpha = 0.08f), Color.White, "wifi_forget_${n.ssid}") { onForget(n.ssid) }
                    }
                    else -> {
                        val needsPassword = secure && known == null
                        if (needsPassword) OutlinedTextField(
                            value = password, onValueChange = { password = it }, singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            placeholder = { Text(if (id) "Kata sandi jaringan" else "Network password", color = WifiMuted) },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, tint = accent) },
                            trailingIcon = {
                                IconButton(onClick = { shown = !shown }) {
                                    Icon(if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = null, tint = WifiMuted)
                                }
                            },
                            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                            keyboardActions = KeyboardActions(onGo = { if (password.length >= 8) onConnect(n, password) }),
                            modifier = Modifier.fillMaxWidth().testTag("wifi_password")
                        )
                        if (failed) Text(
                            if (id) "Tidak bisa tersambung. Periksa kata sandi, lalu coba lagi." else "Could not connect. Check the password and try again.",
                            color = Color(0xFFFF8A80), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)
                        )
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val canGo = !needsPassword || password.length >= 8
                            PillAction(
                                if (id) "Sambungkan" else "Connect", if (canGo) accent else accent.copy(alpha = 0.35f), Color(0xFF0B1220).tone, "wifi_connect"
                            ) { if (canGo) onConnect(n, if (secure) (known ?: password) else null) }
                            if (saved) PillAction(if (id) "Lupakan" else "Forget", Color.White.copy(alpha = 0.08f), Color.White, "wifi_forget_${n.ssid}") { onForget(n.ssid) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PillAction(label: String, bg: Color, fg: Color, tag: String, onClick: () -> Unit) {
    Text(
        label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/** Wi-Fi arcs, as on the Windows taskbar: [level] of 4 lit. */
@Composable
internal fun SignalArcs(level: Int, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.1f
        val cx = size.width / 2
        val base = size.height * 0.88f
        drawCircle(if (level > 0) color else color.copy(alpha = 0.25f), radius = stroke * 0.9f, center = Offset(cx, base - stroke * 0.4f))
        for (i in 1..3) {
            val r = size.minDimension * (0.22f + 0.24f * (i - 1))
            drawArc(
                color = if (level > i) color else color.copy(alpha = 0.25f),
                startAngle = 225f, sweepAngle = 90f, useCenter = false,
                topLeft = Offset(cx - r, base - r), size = Size(r * 2, r * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

package com.bilhaqtech.win11launcher

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private val DsMuted = Color(0xFFA9B4C0)

@Composable
private fun indo() = LocalStrings.current === IndonesianStrings

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

/** Brightness 0..255 shown on a square-root scale, so the slider's middle looks like the middle. */
internal fun brightnessToSlider(raw: Int) = sqrt(raw.coerceIn(0, 255) / 255f)
internal fun sliderToBrightness(v: Float) = Math.round(v.coerceIn(0f, 1f) * v.coerceIn(0f, 1f) * 255).coerceIn(1, 255)

/** Runs [write] once BDeck may modify system settings, asking Shizuku or Android's one-time page otherwise. */
@Composable
private fun rememberSystemWriter(): (() -> Unit) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val id = indo()
    return { write ->
        if (SystemWrite.allowed(context)) write()
        else scope.launch {
            if (SystemWrite.ensure(context)) write()
            else {
                toast(context, if (id) "Izinkan BDeck mengubah setelan sistem, lalu coba lagi" else "Allow BDeck to modify system settings, then try again")
                SystemWrite.ask(context)
            }
        }
    }
}

/** Display > Brightness: follows Android, and changes it as the slider moves. */
@Composable
internal fun BrightnessCard() {
    val context = LocalContext.current
    val id = indo()
    val writer = rememberSystemWriter()
    fun read() = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    var value by remember { mutableFloatStateOf(brightnessToSlider(read())) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            if (!dragging) value = brightnessToSlider(read())
        }
    }
    SettingsCard {
        Text(if (id) "Kecerahan" else "Brightness", color = Color.White, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.BrightnessLow, contentDescription = null, tint = DsMuted, modifier = Modifier.size(18.dp))
            Slider(
                value = value,
                onValueChange = { v ->
                    dragging = true
                    value = v
                    val raw = sliderToBrightness(v)
                    writer { SystemWrite.putInt(context, Settings.System.SCREEN_BRIGHTNESS, raw) }
                },
                onValueChangeFinished = { dragging = false },
                colors = SliderDefaults.colors(thumbColor = Appearance.accent, activeTrackColor = Appearance.accent),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp).testTag("display_brightness")
            )
            Icon(Icons.Outlined.BrightnessHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text("${(value * 100).toInt()}", color = DsMuted, fontSize = 12.sp, modifier = Modifier.width(36.dp).padding(start = 8.dp))
        }
    }
}

internal val ScreenTimeouts = listOf(15_000, 30_000, 60_000, 120_000, 300_000, 600_000, 1_800_000)

internal fun timeoutLabel(ms: Int, id: Boolean) =
    if (ms < 60_000) "${ms / 1000} ${if (id) "dtk" else "sec"}" else "${ms / 60_000} ${if (id) "mnt" else "min"}"

/** Display > Screen timeout. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal fun ScreenTimeoutRow() {
    val context = LocalContext.current
    val id = indo()
    val writer = rememberSystemWriter()
    var current by remember { mutableIntStateOf(Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)) }
    SettingsRow(Icons.Outlined.Timer, if (id) "Matikan layar setelah" else "Turn off screen after", null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ScreenTimeouts.forEach { ms ->
                ChoiceChip(timeoutLabel(ms, id), current == ms, "timeout_$ms") {
                    writer { if (SystemWrite.putInt(context, Settings.System.SCREEN_OFF_TIMEOUT, ms)) current = ms }
                }
            }
        }
    }
}

/** Rates the panel offers at its current resolution. */
@Suppress("DEPRECATION") // defaultDisplay is the plain way to reach the display from any context
internal fun supportedRefreshRates(context: Context): List<Int> = runCatching {
    val display = context.getSystemService(WindowManager::class.java).defaultDisplay
    val mode = display.mode
    display.supportedModes.filter { it.physicalWidth == mode.physicalWidth && it.physicalHeight == mode.physicalHeight }
        .map { Math.round(it.refreshRate) }.distinct().sorted()
}.getOrDefault(emptyList())

/** Display > Refresh rate: a fixed rate, or "Dynamic" (up to the highest, lower when idle). Needs Shizuku. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
internal fun RefreshRateRow() {
    val context = LocalContext.current
    val id = indo()
    val rates = remember { supportedRefreshRates(context) }
    if (rates.size < 2) return
    fun read(key: String) = Settings.System.getFloat(context.contentResolver, key, 0f)
    var peak by remember { mutableIntStateOf(Math.round(read("peak_refresh_rate"))) }
    var min by remember { mutableIntStateOf(Math.round(read("min_refresh_rate"))) }
    val dynamic = min == 0 || min < peak
    val choose = { p: Int, m: Int ->
        if (ShizukuShell.state.value != ShizukuShell.State.READY) {
            toast(context, if (id) "Mengganti refresh rate butuh Shizuku" else "Changing the refresh rate needs Shizuku")
        } else {
            peak = p
            min = m
            ShizukuShell.launch("settings put system peak_refresh_rate $p.0; settings put system min_refresh_rate $m.0")
        }
    }
    SettingsRow(Icons.Outlined.Speed, "Refresh rate", if (id) "Lebih tinggi lebih mulus, lebih boros baterai" else "Higher is smoother and uses more battery") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChoiceChip(if (id) "Dinamis" else "Dynamic", dynamic, "refresh_dynamic") { choose(rates.last(), 0) }
            rates.forEach { r -> ChoiceChip("$r Hz", !dynamic && peak == r, "refresh_$r") { choose(r, r) } }
        }
    }
}

/** Gives BDeck Do Not Disturb access with Shizuku: Android requires it to change the ringer to silent. */
private suspend fun ensurePolicyAccess(context: Context): Boolean {
    val nm = context.getSystemService(NotificationManager::class.java) ?: return false
    if (nm.isNotificationPolicyAccessGranted) return true
    if (ShizukuShell.state.value == ShizukuShell.State.READY) ShizukuShell.run("cmd notification allow_dnd ${context.packageName}")
    return nm.isNotificationPolicyAccessGranted
}

/** Sound > Ring mode: ring, vibrate or silent, following Android. */
@Composable
internal fun RingerModeRow() {
    val context = LocalContext.current
    val id = indo()
    val scope = rememberCoroutineScope()
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    var mode by remember { mutableIntStateOf(audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            mode = audio?.ringerMode ?: mode
        }
    }
    val set = { m: Int ->
        scope.launch {
            val ok = runCatching { audio?.ringerMode = m }.isSuccess ||
                (ensurePolicyAccess(context) && runCatching { audio?.ringerMode = m }.isSuccess)
            if (ok) mode = audio?.ringerMode ?: m
            else {
                toast(context, if (id) "Izinkan akses Jangan Ganggu untuk BDeck" else "Allow Do Not Disturb access for BDeck")
                openSystemSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            }
        }
    }
    SettingsRow(Icons.Outlined.NotificationsActive, if (id) "Mode dering" else "Ring mode", null) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChoiceChip(if (id) "Berdering" else "Ring", mode == AudioManager.RINGER_MODE_NORMAL, "ringer_normal") { set(AudioManager.RINGER_MODE_NORMAL) }
            ChoiceChip(if (id) "Getar" else "Vibrate", mode == AudioManager.RINGER_MODE_VIBRATE, "ringer_vibrate") { set(AudioManager.RINGER_MODE_VIBRATE) }
            ChoiceChip(if (id) "Senyap" else "Silent", mode == AudioManager.RINGER_MODE_SILENT, "ringer_silent") { set(AudioManager.RINGER_MODE_SILENT) }
        }
    }
}

private fun ringtoneTitle(context: Context, type: Int, id: Boolean): String = runCatching {
    val uri = RingtoneManager.getActualDefaultRingtoneUri(context, type) ?: return if (id) "Tidak ada" else "None"
    RingtoneManager.getRingtone(context, uri)?.getTitle(context)
}.getOrNull() ?: "-"

/** Sound > Ringtone, notification and alarm sound: Android's picker, then BDeck sets the default. */
@Composable
internal fun RingtoneRows() {
    val context = LocalContext.current
    val id = indo()
    val writer = rememberSystemWriter()
    var version by remember { mutableIntStateOf(0) }
    var picking by remember { mutableIntStateOf(RingtoneManager.TYPE_RINGTONE) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        val type = picking
        writer {
            runCatching { RingtoneManager.setActualDefaultRingtoneUri(context, type, uri) }
            version++
        }
    }
    listOf(
        Triple(RingtoneManager.TYPE_RINGTONE, Icons.Outlined.LibraryMusic, if (id) "Nada dering" else "Ringtone"),
        Triple(RingtoneManager.TYPE_NOTIFICATION, Icons.Outlined.Notifications, if (id) "Suara notifikasi" else "Notification sound"),
        Triple(RingtoneManager.TYPE_ALARM, Icons.Outlined.Alarm, if (id) "Suara alarm" else "Alarm sound"),
    ).forEach { (type, icon, label) ->
        val title = remember(version) { ringtoneTitle(context, type, id) }
        SettingsRow(icon, label, title, tag = "ringtone_$type", onClick = {
            picking = type
            runCatching {
                picker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, label)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, RingtoneManager.getActualDefaultRingtoneUri(context, type))
                )
            }
        })
    }
}

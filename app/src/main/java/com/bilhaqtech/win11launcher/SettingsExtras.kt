package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ExtraMuted get() = Color(0xFFA9B4C0).tone

@Composable
private fun indonesian() = LocalStrings.current === IndonesianStrings

/** One output Android can play to, as Settings > System > Sound > Output lists them. */
internal data class AudioOutput(val name: String, val kind: Int, val active: Boolean)

internal fun audioOutputs(context: Context): List<AudioOutput> {
    val audio = context.getSystemService(AudioManager::class.java) ?: return emptyList()
    val active = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            audio.getAudioDevicesForAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()).map { it.id }.toSet()
        }.getOrDefault(emptySet())
    } else emptySet()
    val shown = setOf(
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_HDMI,
    )
    return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in shown }.map { d ->
        val name = if (d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) "Speaker" else d.productName?.toString().orEmpty().ifBlank { "Audio" }
        AudioOutput(name, d.type, d.id in active)
    }.distinctBy { it.name to it.kind }
}

/** Settings > System > Sound: a volume for each kind of sound, and where it plays. */
@Composable
internal fun SoundPage() {
    val context = LocalContext.current
    val id = indonesian()
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val on = if (id) "Aktif" else "On"
        val off = if (id) "Nonaktif" else "Off"
        SystemSwitchTile(SystemSwitch.DO_NOT_DISTURB, Icons.Outlined.DoNotDisturbOn, if (id) "Jangan Ganggu" else "Do not disturb", on, off, Modifier.weight(1f))
        SystemSwitchTile(SystemSwitch.TOUCH_SOUNDS, Icons.Outlined.TouchApp, if (id) "Suara sentuh" else "Touch sounds", on, off, Modifier.weight(1f))
        SystemSwitchTile(SystemSwitch.TOUCH_VIBRATION, Icons.Outlined.Vibration, if (id) "Getar sentuh" else "Touch vibration", on, off, Modifier.weight(1f))
    }
    RingerModeRow()
    Text("Volume", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    SettingsCard {
        VolumeLine(audio, AudioManager.STREAM_MUSIC, Icons.AutoMirrored.Outlined.VolumeUp, "Media", "volume_media")
        VolumeLine(audio, AudioManager.STREAM_RING, Icons.Outlined.PhoneInTalk, if (id) "Nada dering" else "Ring", "volume_ring")
        VolumeLine(audio, AudioManager.STREAM_NOTIFICATION, Icons.Outlined.Notifications, if (id) "Notifikasi" else "Notifications", "volume_notification")
        VolumeLine(audio, AudioManager.STREAM_ALARM, Icons.Outlined.Alarm, "Alarm", "volume_alarm")
    }
    Text("Output", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    var outputs by remember { mutableStateOf(audioOutputs(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            outputs = audioOutputs(context)
        }
    }
    SettingsCard {
        outputs.forEach { o ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (o.kind) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> Icons.Outlined.Bluetooth
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> Icons.Outlined.Usb
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> Icons.Outlined.Headphones
                    else -> Icons.Outlined.Speaker
                }
                Icon(icon, contentDescription = null, tint = if (o.active) Appearance.accent else Color.White, modifier = Modifier.size(18.dp))
                Text(o.name, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp).weight(1f))
                if (o.active) Text(if (id) "Sedang dipakai" else "In use", color = Appearance.accent, fontSize = 12.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GuideButton(if (id) "Pilih output" else "Choose output", primary = true, tag = "sound_output_switcher") { openOutputSwitcher(context) }
        }
    }
    Text(if (id) "Nada" else "Sounds", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    RingtoneRows()
}

@Composable
private fun VolumeLine(audio: AudioManager?, stream: Int, icon: ImageVector, label: String, tag: String) {
    val max = remember { audio?.getStreamMaxVolume(stream)?.coerceAtLeast(1) ?: 1 }
    fun read() = (audio?.getStreamVolume(stream) ?: 0).toFloat() / max
    var value by remember { mutableFloatStateOf(read()) }
    var dragging by remember { mutableStateOf(false) }
    // Follows the hardware keys and other apps
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            if (!dragging) value = read()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (value == 0f) Icons.AutoMirrored.Outlined.VolumeOff else icon, contentDescription = null, tint = Color.White,
            modifier = Modifier.size(18.dp).clickable {
                runCatching { audio?.adjustStreamVolume(stream, AudioManager.ADJUST_TOGGLE_MUTE, 0) }
                value = read()
            }.testTag("${tag}_mute")
        )
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp).width(110.dp))
        Slider(
            value = value,
            onValueChange = { v ->
                dragging = true
                value = v
                // Ring and notification volume are refused while Do Not Disturb holds them
                runCatching { audio?.setStreamVolume(stream, (v * max).toInt(), 0) }
            },
            onValueChangeFinished = { dragging = false },
            colors = SliderDefaults.colors(thumbColor = Appearance.accent, activeTrackColor = Appearance.accent),
            modifier = Modifier.weight(1f).testTag(tag)
        )
        Text("${(value * 100).toInt()}", color = ExtraMuted, fontSize = 12.sp, modifier = Modifier.width(36.dp).padding(start = 8.dp))
    }
}

/** Android's "Play media to" panel; the sound settings where a device does not offer it. */
private fun openOutputSwitcher(context: Context) {
    val sent = runCatching {
        context.sendBroadcast(
            Intent("com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG").setPackage("com.android.systemui")
        )
    }.isSuccess
    if (!sent || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) openSystemSettings(context, Settings.ACTION_SOUND_SETTINGS)
}

/** Settings > Accounts > Backup: the desktop's layout, pins and settings to a file and back. */
@Composable
internal fun BackupSection() {
    val context = LocalContext.current
    val id = indonesian()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = DesktopStore(context).exportJson()
        val ok = json != null && runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } != null
        }.getOrDefault(false)
        Toast.makeText(context, if (ok) (if (id) "Cadangan disimpan" else "Backup saved") else (if (id) "Gagal menyimpan cadangan" else "Backup failed"), Toast.LENGTH_SHORT).show()
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
        if (raw != null && DesktopStore(context).importJson(raw)) {
            Toast.makeText(context, if (id) "Cadangan dipulihkan, desktop dimuat ulang" else "Backup restored, reloading the desktop", Toast.LENGTH_SHORT).show()
            restartDesktop(context)
        } else {
            Toast.makeText(context, if (id) "File ini bukan cadangan desktop" else "This file is not a desktop backup", Toast.LENGTH_LONG).show()
        }
    }
    Text(if (id) "Cadangan" else "Backup", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
    SettingsCard {
        Text(
            if (id) "Menyimpan ikon desktop, pin Start dan taskbar, wallpaper, warna, bahasa dan jendela ke satu file JSON."
            else "Saves desktop icons, Start and taskbar pins, wallpaper, colors, language and windows to one JSON file.",
            color = ExtraMuted, fontSize = 11.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val name = "windows11-desktop-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}.json"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Backup, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(18.dp).padding(end = 4.dp))
                GuideButton(if (id) "Ekspor" else "Export", primary = true, tag = "backup_export") { export.launch(name) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Restore, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(18.dp).padding(end = 4.dp))
                GuideButton(if (id) "Impor" else "Import", primary = false, tag = "backup_import") {
                    import.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }
            }
        }
    }
}

/**
 * Starts the desktop again so a restored backup is read from scratch. The process ends at once:
 * closing the desktop normally would save the old layout over the backup on its way out.
 */
private fun restartDesktop(context: Context) {
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    android.os.Process.killProcess(android.os.Process.myPid())
}


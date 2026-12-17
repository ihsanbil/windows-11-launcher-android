package com.bilhaqtech.win11launcher

import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ModesMuted = Color(0xFFA9B4C0)

@Composable
private fun indonesian() = LocalStrings.current === IndonesianStrings

@Composable
private fun Heading(text: String) =
    Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))

/** Settings > System > Focus. */
@Composable
internal fun FocusAssistPage() {
    val context = LocalContext.current
    val id = indonesian()
    val enabled by FocusAssist.enabled.collectAsState()
    val active by FocusAssist.active.collectAsState()
    val policy = rememberPolled { context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true }
    val service = rememberPolled { WinPowerService.instance != null }
    SettingsCard {
        SwitchLine(
            if (id) "Bantuan fokus otomatis" else "Automatic focus assist",
            if (id) "Mode jangan ganggu (prioritas saja) saat main game atau saat aplikasi layar penuh menyembunyikan status bar. Kembali normal setelah keluar."
            else "Do not disturb (priority only) while playing a game or while a full-screen app hides the status bar. Back to normal afterwards.",
            enabled, "focus_assist_switch"
        ) { FocusAssist.setEnabled(context, it) }
        StatusLine(if (id) "Izin jangan ganggu" else "Do not disturb access", policy, if (policy) "OK" else if (id) "Belum" else "Not yet")
        StatusLine(if (id) "Layanan desktop (deteksi layar penuh)" else "Desktop service (full-screen detection)", service, if (service) "OK" else if (id) "Mati" else "Off")
        if (enabled) StatusLine(if (id) "Sekarang" else "Now", active, if (active) (if (id) "Fokus aktif" else "Focusing") else (if (id) "Normal" else "Off"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!policy) GuideButton(if (id) "Izinkan jangan ganggu" else "Allow do not disturb", primary = true, tag = "focus_policy") {
                openSystemSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            }
            if (!service) GuideButton(if (id) "Aktifkan layanan" else "Turn on service", primary = policy, tag = "focus_service") {
                openSystemSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
        }
        Text(
            if (id) "Selama fokus, banner notifikasi desktop juga ditahan. Notifikasi tetap masuk ke Pusat Notifikasi."
            else "While focusing, desktop notification banners are held too. Notifications still reach the notification center.",
            color = ModesMuted, fontSize = 11.sp
        )
    }
}

/** Personalization > Colors: dark mode on a schedule. */
@Composable
internal fun DarkScheduleSettings() {
    val context = LocalContext.current
    val id = indonesian()
    val settings by ThemeSchedule.settings.collectAsState()
    val shizuku by ShizukuShell.state.collectAsState()
    Heading(if (id) "Mode gelap terjadwal" else "Scheduled dark mode")
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(if (id) "Gelap di malam hari" else "Dark at night", color = Color.White, fontSize = 13.sp)
                Text(
                    if (id) "Tema gelap Android dan wallpaper Bloom berganti terang/gelap sesuai jam."
                    else "Android's dark theme and the Bloom wallpaper switch light/dark by the clock.",
                    color = ModesMuted, fontSize = 11.sp
                )
            }
            Switch(
                checked = settings.enabled,
                onCheckedChange = { ThemeSchedule.update(context, settings.copy(enabled = it)) },
                modifier = Modifier.testTag("dark_schedule_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220))
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (id) "Gelap mulai" else "Dark from", color = ModesMuted, fontSize = 12.sp)
            GuideButton(ThemeSchedule.format(settings.from), primary = false, tag = "dark_from") {
                pickTime(context, settings.from) { ThemeSchedule.update(context, settings.copy(from = it)) }
            }
            Text(if (id) "sampai" else "to", color = ModesMuted, fontSize = 12.sp)
            GuideButton(ThemeSchedule.format(settings.to), primary = false, tag = "dark_to") {
                pickTime(context, settings.to) { ThemeSchedule.update(context, settings.copy(to = it)) }
            }
        }
        if (shizuku != ShizukuShell.State.READY) Text(
            if (id) "Tanpa Shizuku hanya wallpaper desktop yang berganti; tema gelap Android butuh Shizuku."
            else "Without Shizuku only the desktop wallpaper changes; Android's dark theme needs Shizuku.",
            color = Color(0xFFFFB454), fontSize = 11.sp
        )
    }
}

private fun pickTime(context: Context, minute: Int, onPicked: (Int) -> Unit) {
    runCatching {
        TimePickerDialog(context, { _, h, m -> onPicked(h * 60 + m) }, minute / 60, minute % 60, true).show()
    }
}

/** Apps > Startup. */
@Composable
internal fun StartupAppsPage() {
    val context = LocalContext.current
    val id = indonesian()
    val apps = rememberInstalledApps()
    val chosen by StartupApps.apps.collectAsState()
    var query by remember { mutableStateOf("") }
    Text(
        if (id) "Aplikasi yang dipilih terbuka otomatis sekali setelah tablet dinyalakan."
        else "Chosen apps open automatically once after the tablet starts.",
        color = ModesMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp)
    )
    Box(Modifier.widthIn(max = 360.dp)) {
        SearchBox(query, if (id) "Cari aplikasi" else "Search apps", "startup_search") { query = it }
    }
    // Chosen apps first, then the rest by name
    val shown = remember(apps, query, chosen) {
        apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
            .sortedWith(compareBy({ it.key !in chosen }, { it.label.lowercase() }))
    }
    SettingsCard {
        shown.forEach { app ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                app.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
                    ?: Icon(Icons.Outlined.Android, contentDescription = null, tint = ModesMuted, modifier = Modifier.size(24.dp))
                Text(
                    app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                Switch(
                    checked = app.key in chosen,
                    onCheckedChange = { StartupApps.set(context, app.key, it) },
                    modifier = Modifier.testTag("startup_${app.packageName}"),
                    colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220))
                )
            }
        }
    }
}

/** A companion app the desktop works with: Termux (Linux) or Winlator (Windows programs). */
internal data class CompanionApp(val name: String, val packages: List<String>, val releases: String, val icon: ImageVector)

internal val CompanionApps = listOf(
    CompanionApp("Termux", listOf("com.termux"), "https://github.com/termux/termux-app/releases", Icons.Outlined.Terminal),
    CompanionApp("Winlator", listOf("com.winlator", "com.winlator.cmod"), "https://github.com/brunodev85/winlator/releases", Icons.Outlined.SportsEsports),
)

internal fun installedPackage(context: Context, app: CompanionApp): String? =
    app.packages.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

/** Apps > Linux and Windows apps. */
@Composable
internal fun CompanionAppsPage() {
    val context = LocalContext.current
    val id = indonesian()
    CompanionApps.forEach { app ->
        val pkg = rememberPolled { installedPackage(context, app) }
        Heading(app.name)
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(app.icon, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        when (app.name) {
                            "Termux" -> if (id) "Terminal Linux lengkap (apt, git, python, ssh)." else "A full Linux terminal (apt, git, python, ssh)."
                            else -> if (id) "Menjalankan program dan game Windows (.exe) lewat Wine dan Box64." else "Runs Windows programs and games (.exe) through Wine and Box64."
                        },
                        color = Color.White, fontSize = 13.sp
                    )
                    Text(
                        if (pkg != null) (if (id) "Terpasang" else "Installed") else (if (id) "Belum terpasang" else "Not installed"),
                        color = if (pkg != null) Color(0xFF6CCB5F) else ModesMuted, fontSize = 11.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pkg != null) {
                    GuideButton(if (id) "Buka" else "Open", primary = true, tag = "companion_open_${app.name}") {
                        context.packageManager.getLaunchIntentForPackage(pkg)?.let { WindowMode.start(context, it) }
                    }
                } else {
                    GuideButton(if (id) "Unduh dari GitHub" else "Get it on GitHub", primary = true, tag = "companion_get_${app.name}") {
                        HomeEvents.openUrl.tryEmit(app.releases)
                    }
                }
            }
        }
    }
    Text(
        if (id) "Di Terminal desktop, ketik \"termux\" atau \"winlator\" untuk membukanya."
        else "In the desktop Terminal, type \"termux\" or \"winlator\" to open them.",
        color = ModesMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)
    )
}

/** Opens Termux or Winlator by name; false when it is not one of them or not installed. */
internal fun openCompanion(context: Context, name: String): Boolean {
    val app = CompanionApps.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: return false
    val pkg = installedPackage(context, app) ?: return false
    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    return WindowMode.start(context, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

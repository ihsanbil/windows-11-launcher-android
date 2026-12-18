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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ModesMuted get() = Color(0xFFA9B4C0).tone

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
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone)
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
                    colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone)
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

/** Settings > Apps > BDeck Store: the user's own GitHub token, so the Store is not cut off at 60 requests an hour. */
@Composable
internal fun StoreSettingsPage() {
    val context = LocalContext.current
    val id = indonesian()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { GitHubToken.load(context) }
    val token by GitHubToken.value.collectAsState()
    var input by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var limit by remember { mutableStateOf<RateLimit?>(null) }
    var message by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    LaunchedEffect(token) {
        limit = runCatching { withContext(Dispatchers.IO) { GitHubStore.rateLimit(token) } }.getOrNull()
    }
    val connected = token != null
    val accent = Appearance.accent

    // Hero: what the token does, with a live status chip
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), Color(0xFF3B2E7E), Color(0xFF1B1F2E).tone)))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.ShoppingBag, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp)) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(STORE_TITLE, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (id) "Hubungkan ke GitHub dengan token pribadi agar pencarian dan cek pembaruan tidak cepat terbatas."
                    else "Connect to GitHub with your own token so search and update checks are not cut off.",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                )
            }
            StatusChip(connected, id)
        }
    }

    // Quota meter, animated
    val used = limit?.let { if (it.limit > 0) it.remaining.toFloat() / it.limit else 0f } ?: 0f
    val fill by animateFloatAsState(used, animationSpec = tween(900), label = "quota")
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(
            Icons.Outlined.Speed, if (id) "Kuota per jam" else "Hourly quota",
            limit?.let { "${it.remaining} / ${it.limit}" } ?: (if (connected) "5000" else "60") + (if (id) " / jam" else " / hour"), Modifier.weight(1f)
        ) {
            if (limit != null) LinearProgressIndicator(
                progress = { fill }, color = if (connected) Color(0xFF6CCB5F) else Color(0xFFFFB454),
                trackColor = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
            )
        }
        StatTile(
            Icons.Outlined.Update, if (id) "Cek pembaruan" else "Update checks",
            if (connected) (if (id) "Tiap 1 jam" else "Every hour") else (if (id) "Tiap 6 jam" else "Every 6 hours"), Modifier.weight(1f)
        )
        StatTile(
            Icons.Outlined.Lock, if (id) "Penyimpanan" else "Storage",
            if (id) "Terenkripsi" else "Encrypted", Modifier.weight(1f)
        )
    }

    // Token field
    Heading(if (connected) (if (id) "Ganti token" else "Replace token") else (if (id) "Pasang token" else "Add a token"))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF262A33).tone).padding(14.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it.trim(); message = null },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null, tint = accent) },
            placeholder = { Text("github_pat_...", color = ModesMuted) },
            visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            trailingIcon = {
                IconButton(onClick = { shown = !shown }) {
                    Icon(if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = null, tint = ModesMuted)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = accent, unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                focusedContainerColor = Color(0xFF1E2129).tone, unfocusedContainerColor = Color(0xFF1E2129).tone
            ),
            modifier = Modifier.fillMaxWidth().testTag("store_token_input")
        )
        AnimatedVisibility(message != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            val (ok, text) = message ?: (true to "")
            val tint = if (ok) Color(0xFF6CCB5F) else Color(0xFFFF8A80)
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 8.dp).testTag("store_token_message"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Text(text, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            GuideButton(
                if (busy) (if (id) "Memeriksa..." else "Checking...") else (if (id) "Simpan dan hubungkan" else "Save and connect"),
                primary = true, tag = "store_token_save"
            ) {
                val candidate = input
                if (candidate.isBlank() || busy) return@GuideButton
                busy = true
                scope.launch {
                    val checked = runCatching { withContext(Dispatchers.IO) { GitHubStore.rateLimit(candidate) } }
                    busy = false
                    message = checked.fold(
                        onSuccess = { rl ->
                            if (GitHubToken.save(context, candidate)) {
                                input = ""
                                limit = rl
                                true to (if (id) "Terhubung. Kuota sekarang ${rl.limit} per jam." else "Connected. Your quota is now ${rl.limit} an hour.")
                            } else false to (if (id) "Penyimpanan aman perangkat tidak tersedia, token tidak disimpan." else "Secure storage is unavailable, so the token was not saved.")
                        },
                        onFailure = { e ->
                            false to (
                                if ((e as? StoreException)?.message == "token") (if (id) "GitHub menolak token ini. Periksa lagi." else "GitHub rejected this token. Check it again.")
                                else if (id) "Tidak bisa menghubungi GitHub. Periksa internet." else "Could not reach GitHub. Check the internet."
                            )
                        }
                    )
                }
            }
            if (connected) {
                GuideButton(if (id) "Hapus token" else "Remove token", primary = false, tag = "store_token_remove") {
                    GitHubToken.clear(context)
                    message = true to (if (id) "Token dihapus dari tablet ini." else "Token removed from this tablet.")
                }
            }
        }
    }

    // How to get one, in three steps
    Heading(if (id) "Cara membuat token" else "How to create a token")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StepCard(1, Icons.Outlined.OpenInBrowser, if (id) "Buka GitHub" else "Open GitHub",
            if (id) "Login, lalu buat Fine-grained token baru." else "Sign in and create a new fine-grained token.", Modifier.weight(1f)) {
            GuideButton(if (id) "Buka halaman token" else "Open token page", primary = false, tag = "store_token_create") {
                HomeEvents.openUrl.tryEmit("https://github.com/settings/personal-access-tokens/new")
            }
        }
        StepCard(2, Icons.Outlined.Shield, if (id) "Hanya baca" else "Read-only",
            if (id) "Pilih \"Public repositories (read-only)\". Jangan beri izin lain." else "Pick \"Public repositories (read-only)\". Grant nothing else.", Modifier.weight(1f))
        StepCard(3, Icons.Outlined.ContentPaste, if (id) "Tempel di sini" else "Paste it here",
            if (id) "Salin token, tempel di kolom di atas, lalu simpan." else "Copy the token, paste it above, then save.", Modifier.weight(1f))
    }
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = ModesMuted, modifier = Modifier.size(14.dp))
        Text(
            if (id) "Token disimpan terenkripsi di tablet ini dan hanya dikirim ke api.github.com."
            else "The token is stored encrypted on this tablet and sent only to api.github.com.",
            color = ModesMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp)
        )
    }
}

@Composable
private fun StatusChip(connected: Boolean, id: Boolean) {
    val color by animateColorAsState(if (connected) Color(0xFF6CCB5F) else Color(0xFFFFB454), label = "chip")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = 12.dp, vertical = 6.dp).testTag("store_token_status"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            if (connected) (if (id) "Token aktif" else "Token active") else (if (id) "Mode terbatas" else "Limited mode"),
            color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun StatTile(icon: ImageVector, label: String, value: String, modifier: Modifier, extra: @Composable () -> Unit = {}) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF262A33).tone).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(16.dp))
            Text(label, color = ModesMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        extra()
    }
}

@Composable
private fun StepCard(number: Int, icon: ImageVector, title: String, body: String, modifier: Modifier, action: @Composable () -> Unit = {}) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF262A33).tone).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Appearance.accent.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Text("$number", color = Appearance.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.padding(start = 10.dp).size(18.dp))
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
        }
        Text(body, color = ModesMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        action()
    }
}

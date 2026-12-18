package com.bilhaqtech.win11launcher

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Runtime permissions behind Wi-Fi, Bluetooth and BDeck's own notifications. */
internal fun devicePermissions(): List<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.BLUETOOTH_SCAN)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.NEARBY_WIFI_DEVICES)
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/**
 * Everything BDeck needs from Android to work as intended. Each step reads the real state,
 * knows Android's page for it, and the shell command that grants it once Shizuku is connected.
 */
internal enum class SetupStep(val icon: ImageVector) {
    SHIZUKU(Icons.Outlined.DeveloperMode),
    HOME(Icons.Outlined.Home),
    NOTIFICATIONS(Icons.Outlined.Notifications),
    ACCESSIBILITY(Icons.Outlined.Accessibility),
    OVERLAY(Icons.Outlined.Layers),
    USAGE(Icons.Outlined.QueryStats),
    FILES(Icons.Outlined.Folder),
    SYSTEM_SETTINGS(Icons.Outlined.Tune),
    DO_NOT_DISTURB(Icons.Outlined.DoNotDisturbOn),
    INSTALL_APPS(Icons.Outlined.InstallMobile),
    DEVICE(Icons.Outlined.Wifi);

    fun done(context: Context): Boolean = runCatching {
        when (this) {
            SHIZUKU -> ShizukuShell.state.value == ShizukuShell.State.READY
            HOME -> HomeRole.isDefault(context)
            NOTIFICATIONS -> NotificationHub.isAccessGranted(context)
            ACCESSIBILITY -> PowerActions.isAccessibilityEnabled(context)
            OVERLAY -> Settings.canDrawOverlays(context)
            USAGE -> RecentAppsProvider.hasUsageAccess(context)
            FILES -> StorageAccess.granted(context)
            SYSTEM_SETTINGS -> Settings.System.canWrite(context)
            DO_NOT_DISTURB -> context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
            // Before Android 8 one "unknown sources" switch covered every app, and it was not per app
            INSTALL_APPS -> Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
            DEVICE -> devicePermissions().all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        }
    }.getOrDefault(false)

    /** The shell command that grants this step, or null for Shizuku itself. */
    fun grantCommand(context: Context): String? {
        val p = context.packageName
        return when (this) {
            SHIZUKU -> null
            HOME -> "cmd role add-role-holder android.app.role.HOME $p"
            NOTIFICATIONS -> "cmd notification allow_listener ${ComponentName(context, WinNotificationListener::class.java).flattenToString()}"
            ACCESSIBILITY -> {
                val me = ComponentName(context, WinPowerService::class.java).flattenToString()
                val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val list = (current.split(':').filter { it.isNotBlank() && it != me } + me).joinToString(":")
                "settings put secure enabled_accessibility_services ${shellArg(list)}; settings put secure accessibility_enabled 1"
            }
            OVERLAY -> "appops set $p SYSTEM_ALERT_WINDOW allow"
            USAGE -> "appops set $p GET_USAGE_STATS allow"
            FILES -> "appops set $p MANAGE_EXTERNAL_STORAGE allow"
            SYSTEM_SETTINGS -> "appops set $p WRITE_SETTINGS allow"
            DO_NOT_DISTURB -> "cmd notification allow_dnd $p"
            INSTALL_APPS -> "appops set $p REQUEST_INSTALL_PACKAGES allow"
            DEVICE -> devicePermissions().joinToString("; ") { "pm grant $p $it" }
        }
    }

    /** Opens Android's own page or prompt for this step. [DEVICE] is asked by the wizard itself. */
    fun openManually(context: Context) {
        val pkg = Uri.parse("package:${context.packageName}")
        fun open(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        when (this) {
            SHIZUKU -> ShizukuShell.requestAccess(context)
            HOME -> HomeRole.request(context)
            NOTIFICATIONS -> PermissionGuide.request(context, SystemAccess.NOTIFICATIONS)
            ACCESSIBILITY -> PermissionGuide.request(context, SystemAccess.ACCESSIBILITY)
            OVERLAY -> LockScreenPrefs.requestOverlayPermission(context)
            USAGE -> RecentAppsProvider.requestUsageAccess(context)
            FILES -> StorageAccess.request(context)
            SYSTEM_SETTINGS -> SystemWrite.ask(context)
            DO_NOT_DISTURB -> open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            INSTALL_APPS -> open(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkg))
            DEVICE -> Unit
        }
    }
}

/** Titles, reasons and step-by-step help for each step, in the desktop's language. */
internal class SetupText(val title: String, val why: String, val steps: List<String>)

internal fun setupText(step: SetupStep, id: Boolean): SetupText = when (step) {
    SetupStep.SHIZUKU -> if (id) SetupText(
        "Hubungkan Shizuku",
        "Kunci utama: dengan Shizuku, BDeck bisa menyalakan Wi-Fi, Bluetooth, menutup aplikasi, dan mengaktifkan semua izin di bawah ini sekaligus. Tanpa root.",
        listOf(
            "Pasang Shizuku dari BDeck Store atau tombol Aktifkan di bawah.",
            "Buka Pengaturan Android > Tentang tablet, ketuk Nomor build 7 kali sampai Opsi pengembang aktif.",
            "Buka Opsi pengembang, nyalakan Debugging nirkabel.",
            "Di aplikasi Shizuku, pilih Pairing, lalu di Debugging nirkabel ketuk Sambungkan perangkat dengan kode pairing dan masukkan kodenya lewat notifikasi Shizuku.",
            "Di Shizuku ketuk Mulai. Kembali ke sini, ketuk Aktifkan, lalu pilih Izinkan sepanjang waktu.",
            "Setelah tablet dinyalakan ulang, buka Shizuku dan ketuk Mulai lagi.",
        )
    ) else SetupText(
        "Connect Shizuku",
        "The master key: with Shizuku, BDeck switches Wi-Fi and Bluetooth, really closes apps, and turns on every permission below at once. No root.",
        listOf(
            "Install Shizuku from the BDeck Store or with Turn on below.",
            "Open Android Settings > About tablet and tap Build number 7 times until Developer options are on.",
            "Open Developer options and turn on Wireless debugging.",
            "In Shizuku choose Pairing, then in Wireless debugging tap Pair device with pairing code and type the code in Shizuku's notification.",
            "Tap Start in Shizuku. Come back here, tap Turn on and choose Allow all the time.",
            "After the tablet restarts, open Shizuku and tap Start again.",
        )
    )
    SetupStep.HOME -> if (id) SetupText(
        "Jadikan BDeck layar utama",
        "Tombol Home membuka desktop BDeck, bukan launcher bawaan.",
        listOf("Ketuk Aktifkan.", "Pilih BDeck, lalu Selalu (atau Jadikan default).")
    ) else SetupText(
        "Make BDeck the home screen",
        "The Home button opens the BDeck desktop instead of the built-in launcher.",
        listOf("Tap Turn on.", "Choose BDeck, then Always (or Set as default).")
    )
    SetupStep.NOTIFICATIONS -> if (id) SetupText(
        "Akses notifikasi",
        "Notifikasi aplikasi tampil di Pusat notifikasi BDeck dan bisa dibuka atau dihapus dari sana.",
        listOf(
            "Ketuk Aktifkan, cari BDeck, nyalakan sakelarnya.",
            "Kalau sakelarnya abu-abu: buka Info aplikasi BDeck, ketuk titik tiga di kanan atas, pilih Izinkan setelan terbatas, lalu ulangi.",
        )
    ) else SetupText(
        "Notification access",
        "App notifications show in BDeck's notification center and can be opened or cleared there.",
        listOf(
            "Tap Turn on, find BDeck and switch it on.",
            "If the switch is greyed out: open BDeck's App info, tap the three dots at the top right, choose Allow restricted settings, then try again.",
        )
    )
    SetupStep.ACCESSIBILITY -> if (id) SetupText(
        "Layanan aksesibilitas",
        "Untuk bilah judul jendela di atas aplikasi, tombol daya di Start, dan tombol keyboard Windows.",
        listOf(
            "Ketuk Aktifkan, buka Aplikasi terinstal (atau Layanan terdownload), pilih BDeck, nyalakan.",
            "Kalau sakelarnya abu-abu: izinkan setelan terbatas di Info aplikasi BDeck seperti di langkah notifikasi.",
        )
    ) else SetupText(
        "Accessibility service",
        "For window title bars over apps, the Start power button and Windows keyboard keys.",
        listOf(
            "Tap Turn on, open Installed apps (or Downloaded services), choose BDeck and switch it on.",
            "If the switch is greyed out: allow restricted settings in BDeck's App info as in the notification step.",
        )
    )
    SetupStep.OVERLAY -> if (id) SetupText(
        "Tampil di atas aplikasi lain",
        "Untuk layar kunci, Lampu malam di semua aplikasi, dan taskbar di atas aplikasi.",
        listOf("Ketuk Aktifkan.", "Nyalakan Izinkan tampil di atas aplikasi lain, lalu kembali.")
    ) else SetupText(
        "Display over other apps",
        "For the lock screen, Night light over every app and the taskbar above apps.",
        listOf("Tap Turn on.", "Switch on Allow display over other apps, then come back.")
    )
    SetupStep.USAGE -> if (id) SetupText(
        "Akses penggunaan",
        "Untuk aplikasi terbaru di taskbar, Task Manager, dan ukuran aplikasi di Penyimpanan.",
        listOf("Ketuk Aktifkan.", "Pilih BDeck, nyalakan Izinkan akses penggunaan.")
    ) else SetupText(
        "Usage access",
        "For recent apps on the taskbar, Task Manager and app sizes in Storage.",
        listOf("Tap Turn on.", "Choose BDeck and switch on Permit usage access.")
    )
    SetupStep.FILES -> if (id) SetupText(
        "Akses semua file",
        "Agar File Explorer bisa membuka, memindah, dan menghapus file di seluruh penyimpanan.",
        listOf("Ketuk Aktifkan.", "Nyalakan Izinkan akses untuk mengelola semua file.")
    ) else SetupText(
        "All files access",
        "So File Explorer can open, move and delete files anywhere in storage.",
        listOf("Tap Turn on.", "Switch on Allow access to manage all files.")
    )
    SetupStep.SYSTEM_SETTINGS -> if (id) SetupText(
        "Ubah setelan sistem",
        "Untuk kecerahan, batas waktu layar, rotasi, dan nada dering dari BDeck.",
        listOf("Ketuk Aktifkan.", "Nyalakan Izinkan mengubah setelan sistem.")
    ) else SetupText(
        "Modify system settings",
        "For brightness, screen timeout, rotation and ringtones from BDeck.",
        listOf("Tap Turn on.", "Switch on Allow modifying system settings.")
    )
    SetupStep.DO_NOT_DISTURB -> if (id) SetupText(
        "Akses Jangan Ganggu",
        "Untuk Jangan Ganggu dan mode senyap dari Quick Settings dan Pengaturan.",
        listOf("Ketuk Aktifkan.", "Pilih BDeck, nyalakan Izinkan Jangan Ganggu.")
    ) else SetupText(
        "Do Not Disturb access",
        "For Do Not Disturb and silent mode from Quick Settings and Settings.",
        listOf("Tap Turn on.", "Choose BDeck and switch on Allow Do Not Disturb.")
    )
    SetupStep.INSTALL_APPS -> if (id) SetupText(
        "Pasang aplikasi",
        "Agar BDeck Store dan File Explorer bisa memasang APK.",
        listOf("Ketuk Aktifkan.", "Nyalakan Izinkan dari sumber ini.")
    ) else SetupText(
        "Install apps",
        "So the BDeck Store and File Explorer can install APKs.",
        listOf("Tap Turn on.", "Switch on Allow from this source.")
    )
    SetupStep.DEVICE -> if (id) SetupText(
        "Wi-Fi, Bluetooth dan notifikasi BDeck",
        "Untuk daftar jaringan Wi-Fi, perangkat Bluetooth, dan notifikasi dari BDeck sendiri.",
        listOf("Ketuk Aktifkan.", "Pilih Izinkan di setiap pertanyaan yang muncul.")
    ) else SetupText(
        "Wi-Fi, Bluetooth and BDeck notifications",
        "For the Wi-Fi network list, Bluetooth devices and BDeck's own notifications.",
        listOf("Tap Turn on.", "Choose Allow on every prompt.")
    )
}

/** When the wizard shows: on start until every step is done, and whenever Settings asks for it. */
object SetupWizardState {
    val open = MutableStateFlow(false)
    private const val PREFS = "setup"
    private const val TOUR_SEEN = "tour_seen"

    fun allDone(context: Context) = SetupStep.entries.all { it.done(context) }
    fun tourSeen(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(TOUR_SEEN, false)
    fun markTourSeen(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(TOUR_SEEN, true).apply()
}

private val WizardCard get() = Color(0xFF1C2130).tone
private val WizardBorder = Color(0x26FFFFFF)
private val WizardMuted get() = Color(0xFFA9B4C0).tone
private val WizardOk = Color(0xFF6CCB5F)

/**
 * The first screen: every permission with its live state, a tutorial for each, one tap to turn
 * everything on through Shizuku, then a short tour. The desktop behind stays blocked until done.
 */
@Composable
fun SetupWizard(onFinish: () -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val id = LocalStrings.current === IndonesianStrings
    val scope = rememberCoroutineScope()
    val done = rememberPolled(1000) { SetupStep.entries.associateWith { it.done(context) } }
    val ready = done[SetupStep.SHIZUKU] == true
    val count = done.count { it.value }
    val all = count == SetupStep.entries.size
    var expanded by remember { mutableStateOf<SetupStep?>(null) }
    var granting by remember { mutableStateOf(false) }
    var tour by remember { mutableStateOf(false) }
    val askDevice = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    val progress by animateFloatAsState(count.toFloat() / SetupStep.entries.size, label = "setup")

    fun turnOn(step: SetupStep) {
        val cmd = step.grantCommand(context)
        when {
            ready && cmd != null -> scope.launch {
                shellError(ShizukuShell.run(cmd))?.let { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_LONG).show() }
                if (!step.done(context)) step.manualFallback(context, askDevice::launch)
            }
            else -> step.manualFallback(context, askDevice::launch)
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(0xE6070A12).tone)
            // Swallows every touch: the desktop behind waits until setup is done
            .clickable(MutableInteractionSource(), null) {}
            .testTag("setup_wizard"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.widthIn(max = 820.dp).fillMaxWidth(0.94f).heightIn(max = 760.dp).padding(vertical = 16.dp)
                .clip(RoundedCornerShape(14.dp)).background(WizardCard).border(1.dp, WizardBorder, RoundedCornerShape(14.dp))
        ) {
            if (tour) {
                Tour(id) {
                    SetupWizardState.markTourSeen(context)
                    onFinish()
                }
                return@Column
            }
            // Header with live progress
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Appearance.accent.copy(alpha = 0.22f), Color.Transparent)))
                    .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                Text(if (id) "Siapkan BDeck" else "Set up BDeck", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (id) "Aktifkan semua izin di bawah agar semua fitur berjalan semestinya. Ketuk sebuah langkah untuk melihat caranya."
                    else "Turn on every permission below so every feature works as it should. Tap a step to see how.",
                    color = WizardMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)
                )
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { UsageBar(progress, if (all) WizardOk else Appearance.accent) }
                    Text(
                        if (id) "$count dari ${SetupStep.entries.size} aktif" else "$count of ${SetupStep.entries.size} on",
                        color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 12.dp).testTag("setup_progress")
                    )
                }
                if (ready && !all) GuideButton(
                    if (granting) (if (id) "Mengaktifkan..." else "Turning on...") else (if (id) "Aktifkan semua otomatis" else "Turn everything on"),
                    primary = true, tag = "setup_grant_all", modifier = Modifier.padding(top = 14.dp)
                ) {
                    if (!granting) scope.launch {
                        granting = true
                        SetupStep.entries.filter { !it.done(context) }.forEach { s -> s.grantCommand(context)?.let { ShizukuShell.run(it) } }
                        granting = false
                    }
                }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                SetupStep.entries.forEachIndexed { i, step ->
                    StepRow(i + 1, step, setupText(step, id), done[step] == true, expanded == step, id, granting,
                        onToggle = { expanded = if (expanded == step) null else step },
                        onTurnOn = { turnOn(step) })
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color(0x14000000)).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (id) "Lewati dulu (sebagian fitur tidak berjalan)" else "Skip for now (some features won't work)",
                    color = WizardMuted, fontSize = 12.sp,
                    modifier = Modifier.weight(1f).clickable(onClick = onSkip).padding(vertical = 6.dp).testTag("setup_skip")
                )
                GuideButton(
                    if (id) "Mulai pakai BDeck" else "Start using BDeck", primary = all, tag = "setup_finish"
                ) {
                    if (!all) {
                        expanded = SetupStep.entries.firstOrNull { done[it] != true }
                        android.widget.Toast.makeText(
                            context, if (id) "Masih ada langkah yang belum aktif" else "Some steps are still off", android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else if (SetupWizardState.tourSeen(context)) onFinish() else tour = true
                }
            }
        }
    }
}

/** Opens Android's page for a step; [DEVICE] asks its runtime permissions here. */
private fun SetupStep.manualFallback(context: Context, ask: (Array<String>) -> Unit) {
    if (this == SetupStep.DEVICE) ask(devicePermissions().toTypedArray()) else openManually(context)
}

@Composable
private fun StepRow(
    number: Int, step: SetupStep, text: SetupText, done: Boolean, expanded: Boolean, id: Boolean, busy: Boolean,
    onToggle: () -> Unit, onTurnOn: () -> Unit,
) {
    val border by animateColorAsState(if (expanded) Appearance.accent.copy(alpha = 0.6f) else Color.Transparent, label = "step")
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = if (expanded) 0.07f else 0.035f)).border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle).testTag("setup_step_${step.name.lowercase()}").padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // The button moves under the text on a narrow phone instead of squeezing it
        AdaptiveRow(minHead = 180.dp, indent = 50.dp, head = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background((if (done) WizardOk else Appearance.accent).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) { Icon(step.icon, contentDescription = null, tint = if (done) WizardOk else Appearance.accent, modifier = Modifier.size(20.dp)) }
                Column(Modifier.padding(horizontal = 14.dp)) {
                    Text("$number. ${text.title}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(text.why, color = WizardMuted, fontSize = 11.sp, maxLines = if (expanded) 4 else 1)
                }
            }
        }, tail = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (done) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = WizardOk, modifier = Modifier.size(18.dp))
                    Text(if (id) "Aktif" else "On", color = WizardOk, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                } else if (busy) CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                else Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.RadioButtonUnchecked, contentDescription = null, tint = WizardMuted, modifier = Modifier.size(16.dp))
                    GuideButton(if (id) "Aktifkan" else "Turn on", primary = true, tag = "setup_on_${step.name.lowercase()}", modifier = Modifier.padding(start = 10.dp), onClick = onTurnOn)
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = WizardMuted,
                    modifier = Modifier.padding(start = 8.dp).size(20.dp)
                )
            }
        })
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = if (narrow) 4.dp else 50.dp, top = 10.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                text.steps.forEachIndexed { i, line ->
                    Row {
                        Box(
                            Modifier.size(20.dp).clip(CircleShape).background(Appearance.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) { Text("${i + 1}", color = Appearance.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                        Text(line, color = Color(0xFFD5DCE4).tone, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp).weight(1f))
                    }
                }
            }
        }
    }
}

private class TourPage(val icon: ImageVector, val title: String, val body: String)

private fun tourPages(id: Boolean) = if (id) listOf(
    TourPage(Icons.Outlined.Window, "Menu Start", "Ketuk logo di taskbar atau tekan tombol Windows. Cari aplikasi, pengaturan, dan file dari kotak pencarian di atas."),
    TourPage(Icons.Outlined.Mouse, "Klik kanan dan tahan", "Klik kanan dengan mouse, atau tahan dengan jari, pada aplikasi, file, desktop, dan taskbar untuk menu lainnya, misalnya Tambahkan ke desktop atau Sematkan."),
    TourPage(Icons.Outlined.ViewQuilt, "Jendela", "Aplikasi terbuka sebagai jendela. Seret bilah judul untuk memindah, tarik ke tepi layar untuk membagi layar, tombol X untuk menutup."),
    TourPage(Icons.Outlined.SettingsSuggest, "Quick Settings dan notifikasi", "Ketuk jam atau ikon baterai di kanan bawah. Wi-Fi, Bluetooth, kecerahan, volume, dan notifikasi ada di sana."),
    TourPage(Icons.Outlined.Keyboard, "Pintasan keyboard", "Win+E File Explorer, Win+I Pengaturan, Win+D desktop, Alt+Tab ganti jendela, Alt+F4 tutup, Win+Shift+S tangkapan layar."),
    TourPage(Icons.AutoMirrored.Outlined.ExitToApp, "Kapan saja", "Semua langkah penyiapan ini bisa dibuka lagi dari Pengaturan > Sistem > Penyiapan BDeck."),
) else listOf(
    TourPage(Icons.Outlined.Window, "Start menu", "Tap the logo on the taskbar or press the Windows key. Search apps, settings and files from the box at the top."),
    TourPage(Icons.Outlined.Mouse, "Right-click and hold", "Right-click with a mouse, or hold with a finger, on apps, files, the desktop and the taskbar for more, such as Add to desktop or Pin."),
    TourPage(Icons.Outlined.ViewQuilt, "Windows", "Apps open as windows. Drag the title bar to move, drag to a screen edge to snap, X to close."),
    TourPage(Icons.Outlined.SettingsSuggest, "Quick Settings and notifications", "Tap the clock or battery at the bottom right. Wi-Fi, Bluetooth, brightness, volume and notifications are there."),
    TourPage(Icons.Outlined.Keyboard, "Keyboard shortcuts", "Win+E File Explorer, Win+I Settings, Win+D desktop, Alt+Tab switch windows, Alt+F4 close, Win+Shift+S screenshot."),
    TourPage(Icons.AutoMirrored.Outlined.ExitToApp, "Any time", "This setup opens again from Settings > System > BDeck setup."),
)

/** A short walk through the desktop, one card at a time. */
@Composable
private fun Tour(id: Boolean, onDone: () -> Unit) {
    val pages = remember(id) { tourPages(id) }
    var page by remember { mutableStateOf(0) }
    val p = pages[page]
    Column(Modifier.fillMaxWidth().padding(32.dp).testTag("setup_tour"), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(22.dp))
        Text(if (id) "Selesai! Kenalan dulu dengan BDeck" else "Done! Meet BDeck", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        Box(
            Modifier.padding(vertical = 24.dp).size(84.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Appearance.accent, Appearance.accent.copy(alpha = 0.45f)))),
            contentAlignment = Alignment.Center
        ) { Icon(p.icon, contentDescription = null, tint = Color(0xFF0B1220).tone, modifier = Modifier.size(40.dp)) }
        Text(p.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(p.body, color = Color(0xFFD5DCE4).tone, fontSize = 13.sp, modifier = Modifier.widthIn(max = 520.dp).padding(top = 8.dp).height(60.dp))
        Row(Modifier.padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pages.indices.forEach { i ->
                Box(Modifier.size(width = if (i == page) 18.dp else 7.dp, height = 7.dp).clip(CircleShape).background(if (i == page) Appearance.accent else Color(0x40FFFFFF)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (page > 0) GuideButton(if (id) "Kembali" else "Back", primary = false, tag = "tour_back") { page-- }
            if (page < pages.lastIndex) GuideButton(if (id) "Berikutnya" else "Next", primary = true, tag = "tour_next") { page++ }
            else GuideButton(if (id) "Mulai pakai BDeck" else "Start using BDeck", primary = true, tag = "tour_done", onClick = onDone)
        }
        Text(
            if (id) "Lewati tur" else "Skip the tour", color = WizardMuted, fontSize = 12.sp,
            modifier = Modifier.padding(top = 10.dp).width(120.dp).clickable(onClick = onDone).padding(6.dp)
        )
    }
}

package com.bilhaqtech.win11launcher

import android.Manifest
import android.app.usage.StorageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val SnMuted get() = Color(0xFFA9B4C0).tone

@Composable
private fun indonesianUi() = LocalStrings.current === IndonesianStrings

private fun say(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

private fun shizukuReady() = ShizukuShell.state.value == ShizukuShell.State.READY

// ---------------- Notifications per app ----------------

/** Whether an app may post notifications, and whether it asks for that at all (Android 13+). */
internal enum class NotifyState { ALLOWED, BLOCKED, NOT_USED }

internal fun notifyState(pm: PackageManager, pkg: String): NotifyState = runCatching {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return NotifyState.ALLOWED
    val requested = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
    when {
        Manifest.permission.POST_NOTIFICATIONS !in requested -> NotifyState.NOT_USED
        pm.checkPermission(Manifest.permission.POST_NOTIFICATIONS, pkg) == PackageManager.PERMISSION_GRANTED -> NotifyState.ALLOWED
        else -> NotifyState.BLOCKED
    }
}.getOrDefault(NotifyState.NOT_USED)

/** Shell commands that allow or block an app's notifications; "user-fixed" stops the app asking again. */
internal fun notifyCommand(pkg: String, allow: Boolean): String {
    val p = Manifest.permission.POST_NOTIFICATIONS
    return if (allow) "pm grant $pkg $p; pm clear-permission-flags $pkg $p user-fixed"
    else "pm revoke $pkg $p; pm set-permission-flags $pkg $p user-set user-fixed"
}

private fun openAppNotifications(context: Context, pkg: String) = runCatching {
    context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** System > Notifications: Do Not Disturb, lock screen, and every app's notifications on or off. */
@Composable
internal fun NotificationsPage() {
    val context = LocalContext.current
    val id = indonesianUi()
    val scope = rememberCoroutineScope()
    val apps = rememberInstalledApps().distinctBy { it.packageName }
    val states = remember { mutableStateMapOf<String, NotifyState>() }
    var query by remember { mutableStateOf("") }
    val active by NotificationHub.notifications.collectAsState()
    LaunchedEffect(apps) {
        while (true) {
            val read = withContext(Dispatchers.IO) { apps.associate { it.packageName to notifyState(context.packageManager, it.packageName) } }
            states.putAll(read)
            delay(4000)
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val on = if (id) "Aktif" else "On"
        val off = if (id) "Nonaktif" else "Off"
        SystemSwitchTile(SystemSwitch.DO_NOT_DISTURB, Icons.Outlined.DoNotDisturbOn, if (id) "Jangan Ganggu" else "Do not disturb", on, off, Modifier.weight(1f))
        SystemSwitchTile(SystemSwitch.LOCK_SCREEN_NOTIFICATIONS, Icons.Outlined.Lock, if (id) "Di layar kunci" else "On the lock screen", on, off, Modifier.weight(1f))
    }
    SectionLabel(if (id) "Notifikasi dari aplikasi" else "Notifications from apps")
    Box(Modifier.widthIn(max = 360.dp).padding(bottom = 6.dp)) {
        SearchBox(query, if (id) "Cari aplikasi" else "Search apps", "notify_search") { query = it }
    }
    val counts = active.groupingBy { it.packageName }.eachCount()
    apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
        // Apps with notifications showing now come first, then by name
        .sortedWith(compareBy({ -(counts[it.packageName] ?: 0) }, { it.label.lowercase() }))
        .forEach { app ->
            val state = states[app.packageName]
            val count = counts[app.packageName] ?: 0
            val sub = when {
                state == NotifyState.NOT_USED -> if (id) "Tidak mengirim notifikasi" else "Sends no notifications"
                count > 0 -> if (id) "$count notifikasi sekarang" else "$count showing now"
                state == NotifyState.BLOCKED -> if (id) "Diblokir" else "Blocked"
                else -> null
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                app.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(28.dp)) }
                    ?: Icon(Icons.Outlined.Android, contentDescription = null, tint = SnMuted, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(app.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub != null) Text(sub, color = SnMuted, fontSize = 11.sp)
                }
                if (state != null && state != NotifyState.NOT_USED) Switch(
                    checked = state == NotifyState.ALLOWED,
                    onCheckedChange = { allow ->
                        if (!shizukuReady() || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            say(context, if (id) "Shizuku belum terhubung: dibuka di pengaturan Android" else "Shizuku is not connected: opening Android's settings")
                            openAppNotifications(context, app.packageName)
                        } else {
                            states[app.packageName] = if (allow) NotifyState.ALLOWED else NotifyState.BLOCKED
                            scope.launch {
                                shellError(ShizukuShell.run(notifyCommand(app.packageName, allow)))?.let { say(context, it) }
                                states[app.packageName] = notifyState(context.packageManager, app.packageName)
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone),
                    modifier = Modifier.testTag("notify_${app.packageName}")
                )
            }
        }
}

// ---------------- Storage ----------------

/** What fills shared storage, by kind, as the media index counts it. */
internal data class StorageBreakdown(val images: Long, val videos: Long, val audio: Long, val documents: Long, val other: Long)

internal data class BigFile(val id: Long, val name: String, val path: String, val size: Long)

internal data class AppSize(val packageName: String, val label: String, val total: Long, val cache: Long)

/** Sorts a media type and MIME type into a storage category: 0 images, 1 video, 2 audio, 3 documents, 4 other. */
internal fun storageCategory(mediaType: Int, mime: String?): Int = when (mediaType) {
    MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> 0
    MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> 1
    MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> 2
    else -> if (mime != null && (mime.startsWith("application/") || mime.startsWith("text/"))) 3 else 4
}

private val filesUri get() = MediaStore.Files.getContentUri("external")

internal fun readBreakdown(context: Context): StorageBreakdown {
    val sums = LongArray(5)
    runCatching {
        context.contentResolver.query(
            filesUri,
            arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.Files.FileColumns.MIME_TYPE, MediaStore.Files.FileColumns.SIZE),
            null, null, null
        )?.use { c ->
            while (c.moveToNext()) sums[storageCategory(c.getInt(0), c.getString(1))] += c.getLong(2)
        }
    }
    return StorageBreakdown(sums[0], sums[1], sums[2], sums[3], sums[4])
}

internal fun readBigFiles(context: Context, limit: Int = 8): List<BigFile> = runCatching {
    val list = mutableListOf<BigFile>()
    context.contentResolver.query(
        filesUri,
        arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.DATA, MediaStore.Files.FileColumns.SIZE),
        "${MediaStore.Files.FileColumns.SIZE} > 0", null, "${MediaStore.Files.FileColumns.SIZE} DESC"
    )?.use { c ->
        while (c.moveToNext() && list.size < limit) {
            list += BigFile(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getLong(3))
        }
    }
    list
}.getOrDefault(emptyList())

/** Every app's size (app, data and cache), biggest first. Needs usage access. */
internal fun readAppSizes(context: Context): List<AppSize> = runCatching {
    // Per-app sizes arrived in Android 8
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
    val stats = context.getSystemService(StorageStatsManager::class.java)
    val pm = context.packageManager
    pm.getInstalledApplications(0).mapNotNull { info ->
        runCatching {
            val s = stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, info.packageName, Process.myUserHandle())
            AppSize(info.packageName, info.loadLabel(pm).toString(), s.appBytes + s.dataBytes + s.cacheBytes, s.cacheBytes)
        }.getOrNull()
    }.sortedByDescending { it.total }
}.getOrDefault(emptyList())

private fun freeBytes(): Long = runCatching { android.os.Environment.getDataDirectory().usableSpace }.getOrDefault(0L)

/** System > Storage > what uses the space, and ways to free it, all inside BDeck. */
@Composable
internal fun StorageCleanup() {
    val context = LocalContext.current
    val id = indonesianUi()
    val scope = rememberCoroutineScope()
    val fileAccess = rememberPolled(2000) { StorageAccess.granted(context) }
    val usageAccess = rememberPolled(2000) { RecentAppsProvider.hasUsageAccess(context) }
    var reload by remember { mutableIntStateOf(0) }
    var breakdown by remember { mutableStateOf<StorageBreakdown?>(null) }
    var bigFiles by remember { mutableStateOf(emptyList<BigFile>()) }
    var appSizes by remember { mutableStateOf<List<AppSize>?>(null) }
    var cleaning by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Long?>(null) }
    // With Shizuku, both kinds of access are granted without leaving BDeck
    LaunchedEffect(Unit) {
        if (shizukuReady()) {
            if (!RecentAppsProvider.hasUsageAccess(context)) ShizukuShell.run("appops set ${context.packageName} GET_USAGE_STATS allow")
            if (!StorageAccess.granted(context)) ShizukuShell.run("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
        }
    }
    LaunchedEffect(fileAccess, usageAccess, reload) {
        withContext(Dispatchers.IO) {
            breakdown = readBreakdown(context)
            bigFiles = if (fileAccess) readBigFiles(context) else emptyList()
            appSizes = if (usageAccess) readAppSizes(context) else null
        }
    }

    SectionLabel(if (id) "Yang memakai ruang" else "What's using space")
    SettingsCard {
        val apps = appSizes
        val b = breakdown
        val rows = buildList {
            if (apps != null) add(Triple(Icons.Outlined.Apps, if (id) "Aplikasi" else "Apps", apps.sumOf { it.total }))
            if (b != null) {
                add(Triple(Icons.Outlined.Image, if (id) "Gambar" else "Pictures", b.images))
                add(Triple(Icons.Outlined.VideoFile, "Video", b.videos))
                add(Triple(Icons.Outlined.AudioFile, "Audio", b.audio))
                add(Triple(Icons.Outlined.Description, if (id) "Dokumen" else "Documents", b.documents))
                add(Triple(Icons.AutoMirrored.Outlined.InsertDriveFile, if (id) "Lainnya" else "Other", b.other))
            }
        }
        if (rows.isEmpty()) CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        val max = rows.maxOfOrNull { it.third }?.coerceAtLeast(1L) ?: 1L
        rows.forEach { (icon, label, bytes) -> CategoryLine(icon, label, bytes, bytes.toFloat() / max) }
        if (!fileAccess) AccessLine(if (id) "Izinkan akses file untuk menghitung semua file" else "Allow file access to count every file", "storage_allow_files") {
            StorageAccess.request(context)
        }
        if (!usageAccess) AccessLine(if (id) "Izinkan akses penggunaan untuk ukuran aplikasi" else "Allow usage access for app sizes", "storage_allow_usage") {
            RecentAppsProvider.requestUsageAccess(context)
        }
    }

    SectionLabel(if (id) "Kosongkan ruang" else "Free up space")
    SettingsRow(
        Icons.Outlined.CleaningServices, if (id) "Hapus cache semua aplikasi" else "Clear every app's cache",
        if (id) "File sementara, aplikasi membuatnya lagi bila perlu" else "Temporary files; apps make them again when needed",
        tag = "storage_trim_caches"
    ) {
        if (cleaning) CircularProgressIndicator(color = Appearance.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        else ChoiceChip(if (id) "Bersihkan" else "Clean", false, "storage_trim") {
            if (!shizukuReady()) say(context, if (id) "Membersihkan cache butuh Shizuku" else "Clearing caches needs Shizuku")
            else scope.launch {
                cleaning = true
                val before = freeBytes()
                ShizukuShell.run("pm trim-caches 999G")
                val freed = (freeBytes() - before).coerceAtLeast(0L)
                cleaning = false
                say(context, if (id) "${formatBytes(freed)} dikosongkan" else "${formatBytes(freed)} freed")
                reload++
            }
        }
    }

    appSizes?.take(10)?.let { top ->
        SectionLabel(if (id) "Aplikasi terbesar" else "Largest apps")
        top.forEach { app ->
            SettingsRow(
                Icons.Outlined.Apps, app.label,
                formatBytes(app.total) + if (app.cache > 0) ", cache ${formatBytes(app.cache)}" else "",
                tag = "storage_app_${app.packageName}"
            ) {
                if (app.cache > 0) ChoiceChip(if (id) "Hapus cache" else "Clear cache", false, "clear_cache_${app.packageName}") {
                    if (!shizukuReady()) say(context, if (id) "Menghapus cache butuh Shizuku" else "Clearing a cache needs Shizuku")
                    else scope.launch {
                        shellError(ShizukuShell.run("pm clear --cache-only ${app.packageName}"))?.let { say(context, it) }
                        reload++
                    }
                }
            }
        }
    }

    if (bigFiles.isNotEmpty()) {
        SectionLabel(if (id) "File terbesar" else "Largest files")
        bigFiles.forEach { f ->
            val confirming = confirmDelete == f.id
            SettingsRow(Icons.AutoMirrored.Outlined.InsertDriveFile, f.name, "${formatBytes(f.size)}  ${f.path.substringBeforeLast('/')}", tag = "big_file_${f.id}") {
                ChoiceChip(
                    if (confirming) (if (id) "Yakin hapus?" else "Delete for sure?") else (if (id) "Hapus" else "Delete"),
                    confirming, "delete_file_${f.id}"
                ) {
                    if (!confirming) confirmDelete = f.id
                    else scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { context.contentResolver.delete(ContentUris.withAppendedId(filesUri, f.id), null, null) > 0 }.getOrDefault(false) ||
                                runCatching { File(f.path).delete() }.getOrDefault(false)
                        }
                        confirmDelete = null
                        say(context, if (ok) (if (id) "${f.name} dihapus" else "${f.name} deleted") else (if (id) "Gagal menghapus ${f.name}" else "Could not delete ${f.name}"))
                        reload++
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryLine(icon: ImageVector, label: String, bytes: Long, fraction: Float) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp).width(110.dp))
        Box(Modifier.weight(1f)) { UsageBar(fraction, Appearance.accent) }
        Text(formatBytes(bytes), color = SnMuted, fontSize = 12.sp, modifier = Modifier.width(80.dp).padding(start = 10.dp))
    }
}

@Composable
private fun AccessLine(text: String, tag: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFFB454)))
        Text(text, color = SnMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
        GuideButton(if (indonesianUi()) "Izinkan" else "Allow", primary = false, tag = tag, onClick = onClick)
    }
}

package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** What an APK file holds, read before it is installed. */
internal data class ApkDetails(
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val icon: Bitmap?,
    val sizeBytes: Long,
    /** Version already on the tablet, or null for a new app. */
    val installedVersion: String?,
    val installedCode: Long?,
    /** Signed by someone else than the installed app: Android will refuse the update. */
    val signerMismatch: Boolean,
    /** Needs a newer Android than this tablet has. */
    val tooNew: Boolean,
) {
    val isUpdate get() = installedCode != null
    val isDowngrade get() = installedCode != null && versionCode < installedCode
}

/** APKs opened from File Explorer, Phone Link or a network share are installed by BDeck itself. */
object ApkInstall {
    val pending = MutableStateFlow<File?>(null)

    fun isApk(file: File) = file.extension.equals("apk", ignoreCase = true)

    internal fun inspect(context: Context, file: File): ApkDetails? {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val archive: PackageInfo = pm.getPackageArchiveInfo(file.path, Store.signingFlag()) ?: return null
        val info = archive.applicationInfo ?: return null
        // Point the info at the file so its label and icon can be read
        info.sourceDir = file.path
        info.publicSourceDir = file.path
        val installed = runCatching { pm.getPackageInfo(archive.packageName, Store.signingFlag()) }.getOrNull()
        val archiveSigners = Store.signerSha256(archive).toSet()
        val installedSigners = installed?.let { Store.signerSha256(it).toSet() }.orEmpty()
        return ApkDetails(
            label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(file.nameWithoutExtension),
            packageName = archive.packageName,
            versionName = archive.versionName ?: "?",
            versionCode = versionCode(archive),
            icon = runCatching { info.loadIcon(pm).toBitmap(96, 96) }.getOrNull(),
            sizeBytes = file.length(),
            installedVersion = installed?.versionName,
            installedCode = installed?.let { versionCode(it) },
            signerMismatch = installed != null && archiveSigners.isNotEmpty() && installedSigners.isNotEmpty() &&
                archiveSigners.intersect(installedSigners).isEmpty(),
            tooNew = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && info.minSdkVersion > Build.VERSION.SDK_INT,
        )
    }

    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
}

/** The install dialog, shown over the desktop when an APK is opened. */
@Composable
fun ApkInstallDialogHost() {
    val file by ApkInstall.pending.collectAsState()
    val target = file ?: return
    val context = LocalContext.current
    val s = storeText()
    var details by remember(target) { mutableStateOf<ApkDetails?>(null) }
    var checked by remember(target) { mutableStateOf(false) }
    LaunchedEffect(target) {
        details = withContext(Dispatchers.IO) { runCatching { ApkInstall.inspect(context, target) }.getOrNull() }
        checked = true
    }
    val states by Store.states.collectAsState()
    val key = Store.fileKey(target)
    val state = states[key]
    var started by remember(target) { mutableStateOf(false) }
    val done = started && state == null
    val close = { Store.clearFailure(key); ApkInstall.pending.value = null }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogFrame {
            val d = details
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("apk_install_dialog")) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF2B3140).tone),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = d?.icon
                    if (icon != null) Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(48.dp))
                    else Icon(Icons.Outlined.Android, contentDescription = null, tint = Color(0xFF6CCB5F), modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(d?.label ?: target.nameWithoutExtension, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            d == null -> target.name
                            d.isUpdate -> "${d.installedVersion} \u2192 ${d.versionName}"
                            else -> s.t("Version ", "Versi ") + d.versionName
                        },
                        color = Color(0xFF9AA4B2).tone, fontSize = 12.sp
                    )
                    d?.let { Text("${it.packageName} \u00b7 ${formatBytes(it.sizeBytes)}", color = Color(0xFF9AA4B2).tone, fontSize = 11.sp) }
                }
            }

            when {
                d == null && checked -> ApkNotice(s.t("This file is not a valid app or is damaged.", "File ini bukan aplikasi yang valid atau rusak."), bad = true)
                d == null -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = Appearance.accent)
                d.tooNew -> ApkNotice(s.t("It needs a newer Android than this tablet has.", "Butuh Android yang lebih baru dari tablet ini."), bad = true)
                d.signerMismatch -> ApkNotice(
                    s.t(
                        "Signed by a different developer than the installed ${d.label}, so Android will refuse the update. Uninstall the old one first.",
                        "Ditandatangani pembuat yang berbeda dari ${d.label} yang terpasang, jadi Android akan menolak update ini. Copot versi lama dulu."
                    ),
                    bad = true
                )
                d.isDowngrade -> ApkNotice(s.t("This is an older version than the installed one.", "Ini versi yang lebih lama dari yang terpasang."), bad = false)
                d.packageName == context.packageName -> ApkNotice(
                    s.t("BDeck updates itself and restarts when it is done.", "BDeck akan memperbarui dirinya sendiri lalu memulai ulang."), bad = false
                )
            }

            when (state) {
                is InstallState.Failed -> ApkNotice(s.error(state.reason), bad = true)
                InstallState.Installing, InstallState.Verifying, is InstallState.Downloading -> Column {
                    Text(s.t("Installing\u2026", "Memasang\u2026"), color = Color.White, fontSize = 12.sp)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp), color = Appearance.accent)
                }
                InstallState.WaitingForUser -> Text(s.t("Confirm in the Android dialog", "Konfirmasi di dialog Android"), color = Color.White, fontSize = 12.sp)
                null -> AnimatedVisibility(done) {
                    ApkNotice(
                        if (d?.isUpdate == true) s.t("Updated.", "Berhasil diperbarui.") else s.t("Installed.", "Berhasil dipasang."),
                        bad = false, ok = true
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                val busy = state != null && state !is InstallState.Failed
                DialogButton(if (done) s.t("Close", "Tutup") else s.t("Cancel", "Batal"), primary = false, tag = "apk_install_cancel") { close() }
                when {
                    done && d != null -> DialogButton(s.t("Open", "Buka"), primary = true, tag = "apk_install_open") {
                        close()
                        context.packageManager.getLaunchIntentForPackage(d.packageName)?.let { WindowMode.start(context, it, forceWindow = true) }
                    }
                    (state as? InstallState.Failed)?.reason == "permission" -> DialogButton(s.t("Allow", "Izinkan"), primary = true, tag = "apk_install_allow") {
                        Store.clearFailure(key)
                        Store.requestInstallPermission(context)
                    }
                    d != null && !d.tooNew && !busy -> DialogButton(
                        when {
                            state is InstallState.Failed -> s.t("Try again", "Coba lagi")
                            d.isUpdate -> s.t("Update", "Perbarui")
                            else -> s.t("Install", "Pasang")
                        },
                        primary = true, tag = "apk_install_confirm"
                    ) {
                        Store.clearFailure(key)
                        started = true
                        Store.installFile(context, target)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkNotice(text: String, bad: Boolean, ok: Boolean = false) {
    val tint = when {
        ok -> Color(0xFF6CCB5F)
        bad -> Color(0xFFFF8A80)
        else -> Color(0xFFFFB454)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = 0.12f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            when {
                ok -> Icons.Outlined.CheckCircle
                bad -> Icons.Outlined.ErrorOutline
                else -> Icons.Outlined.WarningAmber
            },
            contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)
        )
        Text(text, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

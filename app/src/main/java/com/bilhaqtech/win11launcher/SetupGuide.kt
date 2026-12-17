package com.bilhaqtech.win11launcher

import com.bilhaqtech.win11launcher.browser.findActivity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Is this desktop the home app, and asking Android to make it so. */
object HomeRole {

    fun isDefault(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = context.getSystemService(android.app.role.RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME)) {
                return roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
            }
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == context.packageName
    }

    /**
     * Shows Android's "choose home app" prompt. Some skins (HiOS among them) answer the request
     * without showing anything, so the home-app settings page is the fallback.
     */
    fun request(context: Context) {
        val activity = context.findActivity()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && activity != null) {
            val roles = context.getSystemService(android.app.role.RoleManager::class.java)
            if (roles != null && roles.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) &&
                !roles.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)
            ) {
                val ok = runCatching {
                    activity.startActivityForResult(roles.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME), REQUEST_HOME)
                }.isSuccess
                if (ok) return
            }
        }
        openHomeSettings(context)
    }

    fun openHomeSettings(context: Context) {
        val pages = listOf(Settings.ACTION_HOME_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_SETTINGS)
        for (action in pages) {
            if (runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    const val REQUEST_HOME = 1001
}

/** The Android permissions the desktop asks for in system settings. */
enum class SystemAccess { NOTIFICATIONS, ACCESSIBILITY }

/**
 * Android 13 greys out the notification-access and accessibility switches for apps installed from
 * an APK file until "Allow restricted settings" is turned on in App info. This walks the user through it.
 */
object PermissionGuide {
    /** The access the guide is currently explaining, or null. */
    val pending = MutableStateFlow<SystemAccess?>(null)

    fun request(context: Context, access: SystemAccess) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isSideloaded(context)) pending.value = access
        else open(context, access)
    }

    fun open(context: Context, access: SystemAccess) = when (access) {
        SystemAccess.NOTIFICATIONS -> NotificationHub.requestAccess(context)
        SystemAccess.ACCESSIBILITY -> PowerActions.openAccessibilitySettings(context)
    }

    fun openAppInfo(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Restricted settings only apply to apps that did not come from an app store. */
    private fun isSideloaded(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val source = context.packageManager.getInstallSourceInfo(context.packageName).packageSource
            source != android.content.pm.PackageInstaller.PACKAGE_SOURCE_STORE
        } else false
    }.getOrDefault(true)
}

/**
 * Keeps the last crash on disk so it can be shown (and copied) on the next start: a home screen
 * that closes on its own is otherwise impossible to diagnose without a computer.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val report = buildString {
                    appendLine("Time: ${DateFormat.getDateTimeInstance().format(Date())}")
                    appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    append(error.stackTraceToString().take(12_000))
                }
                File(app.filesDir, FILE).writeText(report)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE).delete() }
    }
}

private val CardBg = Color(0xFF202020)
private val CardBorder = Color(0x33FFFFFF)
private val Accent @Composable get() = Appearance.accent
private val Body = Color(0xFFD0D0D0)
private val Hint = Color(0xFF9D9D9D)

/** Shown on the desktop while another launcher is the home app. */
@Composable
fun DefaultHomeBanner(onSetDefault: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .width(460.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CardBg)
            .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
            .testTag("default_home_banner")
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WinIconWindows(28.dp)
            Text(strings.homeBannerTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(
                Icons.Outlined.Close, contentDescription = strings.later, tint = Hint,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onLater).padding(4.dp).size(16.dp)
            )
        }
        Text(strings.homeBannerBody, color = Body, fontSize = 12.sp)
        Text(strings.homeBannerSteps, color = Hint, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            GuideButton(strings.later, primary = false, tag = "default_home_later", onClick = onLater)
            GuideButton(strings.setDefault, primary = true, tag = "default_home_set", onClick = onSetDefault)
        }
    }
}

/** Step-by-step help for Android 13's "restricted settings" lock. */
@Composable
fun PermissionGuideDialog() {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val access by PermissionGuide.pending.collectAsState()
    val current = access ?: return
    Dialog(onDismissRequest = { PermissionGuide.pending.value = null }) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CardBg)
                .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
                .testTag("permission_guide")
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
                    Text(strings.restrictedTitle, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(strings.restrictedBody, color = Body, fontSize = 13.sp)
                strings.restrictedSteps.forEachIndexed { i, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.size(20.dp).clip(CircleShape).background(Appearance.accent.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) { Text("${i + 1}", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        Text(step, color = Body, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1A1A1A)).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideButton(strings.openAppInfo, primary = false, tag = "guide_app_info", modifier = Modifier.weight(1f)) {
                    PermissionGuide.openAppInfo(context)
                }
                GuideButton(strings.continueLabel, primary = true, tag = "guide_continue", modifier = Modifier.weight(1f)) {
                    PermissionGuide.pending.value = null
                    PermissionGuide.open(context, current)
                }
            }
        }
    }
}

@Composable
fun GuideButton(label: String, primary: Boolean, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (primary) Accent else Color(0xFF2D2D2D))
            .border(1.dp, if (primary) Color.Transparent else Color(0x22FFFFFF), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (primary) Color.Black else Color.White, fontSize = 13.sp)
    }
}

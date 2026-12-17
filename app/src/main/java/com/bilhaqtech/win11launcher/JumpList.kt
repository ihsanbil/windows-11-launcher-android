package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One of an app's own shortcuts ("New tab", "Compose"), shown in its jump list. */
class JumpTask(val id: String, val label: String, val icon: ImageBitmap?, internal val info: ShortcutInfo)

/**
 * Jump lists: the shortcuts apps publish for launchers, shown when an app is right-clicked or held on
 * the taskbar and in Start. Android only gives them to the default home app.
 */
object JumpList {
    private const val MAX = 5
    private const val ICON_PX = 64

    private fun launcherApps(context: Context) = context.getSystemService(LauncherApps::class.java)

    /** The app's shortcuts, static ones first, each kind in the app's own order. Empty if not allowed. */
    suspend fun load(context: Context, packageName: String): List<JumpTask> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) emptyList() else query(context, packageName)
    }

    @RequiresApi(Build.VERSION_CODES.N_MR1)
    private fun query(context: Context, packageName: String): List<JumpTask> {
        val apps = launcherApps(context) ?: return emptyList()
        val shortcuts = runCatching {
            if (!apps.hasShortcutHostPermission()) return emptyList()
            val query = LauncherApps.ShortcutQuery()
                .setPackage(packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            apps.getShortcuts(query, Process.myUserHandle())
        }.getOrNull().orEmpty()
        val density = context.resources.displayMetrics.densityDpi
        return shortcuts
            .filter { it.isEnabled }
            .sortedWith(compareBy<ShortcutInfo> { it.isDynamic }.thenBy { it.rank })
            .take(MAX)
            .map { info ->
                val label = (info.shortLabel ?: info.longLabel ?: info.id).toString()
                val icon = runCatching {
                    apps.getShortcutIconDrawable(info, density)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
                }.getOrNull()
                JumpTask(info.id, label, icon, info)
            }
    }

    /** Opens the shortcut, in a window when apps open in windows. False if the app refused. */
    fun open(context: Context, task: JumpTask): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val apps = launcherApps(context) ?: return false
        val options = WindowMode.launchOptions(context)
        return runCatching { apps.startShortcut(task.info, null, options) }.isSuccess ||
            runCatching { apps.startShortcut(task.info, null, null) }.isSuccess
    }
}

/** The jump list's tasks at the top of an app menu, then a divider; nothing when the app has none. */
@Composable
fun JumpListEntries(packageName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tasks by produceState(emptyList<JumpTask>(), packageName) { value = JumpList.load(context, packageName) }
    if (tasks.isEmpty()) return
    tasks.forEach { task ->
        DropdownMenuItem(
            text = { Text(task.label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = task.icon?.let { { Image(it, contentDescription = null, modifier = Modifier.size(18.dp)) } },
            modifier = Modifier.testTag("jump_${task.id}"),
            onClick = {
                onDismiss()
                JumpList.open(context, task)
            }
        )
    }
    HorizontalDivider(color = Color(0x22FFFFFF))
}

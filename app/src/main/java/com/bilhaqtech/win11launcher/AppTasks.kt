package com.bilhaqtech.win11launcher

import android.content.Context
import android.graphics.Rect
import androidx.core.content.edit

/** Where a window goes when snapped, as Win+arrows and dragging to an edge do on Windows. */
enum class SnapTarget { LEFT, RIGHT, MAXIMIZE }

/** The bounds of a snapped window on a screen whose bottom [reservedBottom] pixels hold the taskbar. */
internal fun snapBounds(target: SnapTarget, screenWidth: Int, screenHeight: Int, reservedBottom: Int, reservedTop: Int = 0): Rect {
    val bottom = screenHeight - reservedBottom
    return when (target) {
        SnapTarget.LEFT -> Rect(0, reservedTop, screenWidth / 2, bottom)
        SnapTarget.RIGHT -> Rect(screenWidth / 2, reservedTop, screenWidth, bottom)
        SnapTarget.MAXIMIZE -> Rect(0, reservedTop, screenWidth, bottom)
    }
}

/** Which edge a title bar was dropped on, if any: left or right edge, or the top. */
internal fun snapTargetForDrop(x: Float, y: Float, screenWidth: Int, edge: Float): SnapTarget? = when {
    x <= edge -> SnapTarget.LEFT
    x >= screenWidth - edge -> SnapTarget.RIGHT
    y <= edge -> SnapTarget.MAXIMIZE
    else -> null
}

/**
 * Each app's task id from "dumpsys activity activities": every activity is listed as
 * "ActivityRecord{hash u0 package/activity tNN}". The first one listed is the top task.
 */
internal fun parseTaskIds(dumpsys: String): Map<String, Int> {
    val record = Regex("""ActivityRecord\{[0-9a-f]+ u\d+ ([A-Za-z0-9_.]+)/\S+ t(\d+)""")
    val tasks = LinkedHashMap<String, Int>()
    record.findAll(dumpsys).forEach { m -> tasks.putIfAbsent(m.groupValues[1], m.groupValues[2].toInt()) }
    return tasks
}

/** Resizes Android apps' windows through Shizuku ("am task resize"); nothing happens without it. */
object AppTasks {
    /** Puts [packageName]'s window at [bounds]. False when Shizuku is off. */
    fun resize(packageName: String, bounds: Rect, done: (Boolean) -> Unit = {}): Boolean {
        if (!ShizukuShell.isReady || !packageName.matches(Regex("[A-Za-z0-9_.]+"))) return false
        ShizukuShell.launch(
            // Only the activity lines are needed; grep keeps a large dumpsys from crossing the binder
            "dumpsys activity activities | grep 'ActivityRecord{' | head -200"
        ) { out ->
            val task = out?.let(::parseTaskIds)?.get(packageName)
            if (task == null) done(false)
            else ShizukuShell.launch("am task resize $task ${bounds.left} ${bounds.top} ${bounds.right} ${bounds.bottom}") { result ->
                done(result != null && !result.contains("Error", ignoreCase = true) && !result.contains("Exception"))
            }
        }
        return true
    }

    fun snap(context: Context, packageName: String, target: SnapTarget): Boolean {
        val metrics = context.resources.displayMetrics
        val bounds = snapBounds(target, metrics.widthPixels, metrics.heightPixels, (TaskbarHeight.value * metrics.density).toInt(), (TopBarHeight.value * metrics.density).toInt())
        return resize(packageName, bounds)
    }
}

/**
 * Window memory: the last size and place of each app's window, used the next time it opens in a
 * window, as Windows reopens apps where they were.
 */
object WindowBoundsStore {
    private const val PREFS = "window_bounds"
    private val last = mutableMapOf<String, String>()

    fun remember(context: Context, packageName: String, bounds: Rect) {
        if (bounds.width() < 200 || bounds.height() < 200) return
        val value = bounds.flattenToString()
        if (last[packageName] == value) return
        last[packageName] = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(packageName, value) }
    }

    /** The remembered bounds, if they still fit on this screen (it may have rotated since). */
    fun recall(context: Context, packageName: String, screenWidth: Int, screenHeight: Int): Rect? {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(packageName, null) ?: return null
        val rect = Rect.unflattenFromString(value) ?: return null
        return rect.takeIf { it.left >= 0 && it.top >= 0 && it.right <= screenWidth && it.bottom <= screenHeight }
    }
}

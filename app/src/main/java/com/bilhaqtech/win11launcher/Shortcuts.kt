package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow

/** Windows keyboard shortcuts the desktop understands. */
enum class DesktopShortcut {
    /** Win pressed and released alone */
    START,
    /** Win+S, Win+Q */
    SEARCH,
    /** Win+D, Win+M */
    SHOW_DESKTOP,
    /** Win+E */
    FILE_EXPLORER,
    /** Win+Tab, Alt+Tab */
    TASK_VIEW,
    /** Win+A (quick settings), Win+N (notifications): one panel here */
    ACTION_CENTER,
    NOTIFICATIONS,
    /** Win+I */
    SETTINGS,
    /** Win+R, Win+X: the terminal stands in for Run and the power-user menu */
    TERMINAL,
    /** Win+L */
    LOCK,
    /** Alt+F4 */
    CLOSE_WINDOW,
}

/**
 * Turns raw key events into [DesktopShortcut]s, the way Windows reads them: Win alone opens Start
 * when released without another key; Win+letter and Alt+F4 / Alt+Tab fire on key down. Every key
 * event that belongs to a shortcut (including its key up) is reported as consumed, so the app
 * underneath never sees half of it. Keys that are no shortcut pass through untouched.
 */
class ShortcutDetector {
    /** What to do with one key event. */
    data class Result(val consume: Boolean, val shortcut: DesktopShortcut? = null)

    private var winDown = false
    private var winUsed = false
    private val swallowedUps = mutableSetOf<Int>()

    fun onKey(keyCode: Int, action: Int, metaState: Int, repeatCount: Int = 0): Result {
        val down = action == KeyEvent.ACTION_DOWN
        if (keyCode == KeyEvent.KEYCODE_META_LEFT || keyCode == KeyEvent.KEYCODE_META_RIGHT) {
            if (down) {
                if (repeatCount == 0) { winDown = true; winUsed = false }
                return Result(consume = true)
            }
            val tapped = winDown && !winUsed
            winDown = false
            return Result(consume = true, shortcut = if (tapped) DesktopShortcut.START else null)
        }
        if (!down) return Result(consume = swallowedUps.remove(keyCode))

        val win = winDown || metaState and KeyEvent.META_META_ON != 0
        val alt = metaState and KeyEvent.META_ALT_ON != 0
        val shortcut = when {
            win -> {
                winUsed = true
                winShortcut(keyCode)
            }
            alt && keyCode == KeyEvent.KEYCODE_F4 -> DesktopShortcut.CLOSE_WINDOW
            alt && keyCode == KeyEvent.KEYCODE_TAB -> DesktopShortcut.TASK_VIEW
            else -> null
        } ?: return Result(consume = false)
        swallowedUps += keyCode
        // Holding the keys down fires once, like Windows
        return Result(consume = true, shortcut = shortcut.takeIf { repeatCount == 0 })
    }

    private fun winShortcut(keyCode: Int): DesktopShortcut? = when (keyCode) {
        KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_M -> DesktopShortcut.SHOW_DESKTOP
        KeyEvent.KEYCODE_E -> DesktopShortcut.FILE_EXPLORER
        KeyEvent.KEYCODE_TAB -> DesktopShortcut.TASK_VIEW
        KeyEvent.KEYCODE_A -> DesktopShortcut.ACTION_CENTER
        KeyEvent.KEYCODE_N -> DesktopShortcut.NOTIFICATIONS
        KeyEvent.KEYCODE_I -> DesktopShortcut.SETTINGS
        KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_X -> DesktopShortcut.TERMINAL
        KeyEvent.KEYCODE_L -> DesktopShortcut.LOCK
        KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_Q -> DesktopShortcut.SEARCH
        else -> null
    }

    fun onKey(event: KeyEvent): Result = onKey(event.keyCode, event.action, event.metaState, event.repeatCount)
}

/** Carries shortcuts to the desktop, and brings the desktop forward when one needs it. */
object Shortcuts {
    val events = MutableSharedFlow<DesktopShortcut>(extraBufferCapacity = 8)

    fun run(context: Context, shortcut: DesktopShortcut) {
        when (shortcut) {
            DesktopShortcut.LOCK -> {
                if (!PowerActions.lockDevice()) toDesktop(context, shortcut)
            }
            DesktopShortcut.CLOSE_WINDOW -> {
                // An Android app in front closes like its title bar's X; the desktop closes its own window
                val app = AppWindows.visible.value.firstOrNull { it.focused }
                if (app != null) AppWindows.close(app.packageName) else events.tryEmit(shortcut)
            }
            else -> toDesktop(context, shortcut)
        }
    }

    private fun toDesktop(context: Context, shortcut: DesktopShortcut) {
        // Already in front this does nothing visible; over an app it brings the desktop up
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        runCatching { context.startActivity(intent) }
        events.tryEmit(shortcut)
    }
}

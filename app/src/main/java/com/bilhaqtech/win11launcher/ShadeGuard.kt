package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.dp

/**
 * While the Windows desktop is on screen, Android's notification shade is replaced by the Windows 11
 * notification center: if the shade is pulled down, it is closed again at once and our panel opens.
 *
 * Without root an app can't switch the shade off, so this uses the launcher's accessibility service
 * (the one that already draws the app title bars). It only acts while the desktop is visible: in a
 * full-screen app, or on the lock screen, Android's shade works as usual.
 */
object ShadeGuard {
    private const val PREFS = "win11_shade"
    private const val KEY_ENABLED = "replace_shade"

    /** Set by the desktop activity (onStart / onStop). */
    @Volatile
    var desktopVisible = false

    /** The power menu (opened from Start › Power) is a System UI window too: leave it alone. */
    @Volatile
    private var powerMenuAt = 0L
    private var lastClosedAt = 0L

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, on).apply()

    fun onPowerMenuOpened() { powerMenuAt = SystemClock.uptimeMillis() }

    fun onEvent(service: AccessibilityService, event: AccessibilityEvent) {
        if (!desktopVisible || !isEnabled(service)) return
        // Window list changes carry no package; state changes must come from System UI
        val pkg = event.packageName?.toString().orEmpty()
        if (event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED && !pkg.contains("systemui")) return
        val now = SystemClock.uptimeMillis()
        if (now - powerMenuAt < 15_000 || now - lastClosedAt < 600) return
        val cls = event.className?.toString().orEmpty()
        if (IGNORED_CLASSES.any { cls.contains(it, ignoreCase = true) }) return
        if (!shadeIsOpen(service)) return
        lastClosedAt = now
        closeShade(service)
        HomeEvents.openNotifications.tryEmit(Unit)
    }

    /** A System UI window reaching from the top edge down over a good part of the screen. */
    private fun shadeIsOpen(service: AccessibilityService): Boolean {
        val dm = service.resources.displayMetrics
        val rect = Rect()
        return runCatching {
            service.windows.any { w ->
                if (w.type != AccessibilityWindowInfo.TYPE_SYSTEM) return@any false
                val root = w.root
                val fromSystemUi = root?.packageName?.toString()?.contains("systemui") == true
                if (!fromSystemUi) return@any false
                w.getBoundsInScreen(rect)
                rect.top <= 0 && rect.height() >= dm.heightPixels * 0.35f && rect.width() >= dm.widthPixels * 0.3f
            }
        }.getOrDefault(false)
    }

    private fun closeShade(service: AccessibilityService) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }
    }

    // System UI windows that are not the shade
    private val IGNORED_CLASSES = listOf("Volume", "GlobalActions", "Recents", "Screenshot", "Toast", "Keyguard", "Dialog", "PowerMenu")
}

/**
 * Calls [onSwipe] for a drag that starts at the very top of the screen and goes down. Only watches
 * touches no one else used: dragging a maximized window's title bar still moves the window.
 */
fun Modifier.topEdgeSwipe(enabled: Boolean, onSwipe: () -> Unit): Modifier = if (!enabled) this else pointerInput(Unit) {
    val edge = 24.dp.toPx()
    val distance = 56.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        if (down.position.y > edge) return@awaitEachGesture
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || change.isConsumed) break
            if (change.position.y - down.position.y > distance) {
                // Used up, so the desktop doesn't also read it as a tap (which closes panels)
                change.consume()
                onSwipe()
                break
            }
        }
    }
}

package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.net.toUri

/** A control on Android's App info screen, as the accessibility service reads it. */
internal data class ScreenNode(val text: String?, val viewId: String?, val description: String?, val enabled: Boolean = true)

private val FORCE_STOP_WORDS = listOf("force stop", "paksa berhenti", "hentikan paksa", "paksa henti", "berhenti paksa", "paksa tutup")
private val CONFIRM_WORDS = listOf("ok", "oke", "ya", "yes") + FORCE_STOP_WORDS

private fun ScreenNode.label() = (text ?: description)?.trim()?.lowercase().orEmpty()

/** The "Force stop" button on App info; null when it is not on screen (yet). */
internal fun forceStopButton(nodes: List<ScreenNode>): Int? =
    nodes.indexOfFirst { n -> n.viewId?.endsWith("/force_stop_button") == true || n.label() in FORCE_STOP_WORDS }.takeIf { it >= 0 }

/** The confirming button of the "Force stop?" dialog. */
internal fun forceStopConfirm(nodes: List<ScreenNode>): Int? =
    nodes.indexOfFirst { n -> n.enabled && (n.viewId == "android:id/button1" || n.label() in CONFIRM_WORDS) }.takeIf { it >= 0 }

/**
 * The title bar's close button ends the app, as on Windows. Android lets no app end another one
 * (since Android 14 not even in the background), but its App info screen has "Force stop": the
 * accessibility service opens it, presses the button and its confirmation, and goes back to the
 * desktop. The screen shows for a moment while that happens.
 */
object AppKiller {
    private val handler = Handler(Looper.getMainLooper())

    private enum class Step { BUTTON, CONFIRM }

    fun kill(service: AccessibilityService, packageName: String) {
        if (packageName == service.packageName) return
        val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        if (runCatching { service.startActivity(info) }.isFailure) return
        val deadline = SystemClock.uptimeMillis() + 5000
        var step = Step.BUTTON
        val pressed = Rect()
        lateinit var poll: Runnable
        poll = Runnable {
            if (SystemClock.uptimeMillis() > deadline) { home(service); return@Runnable }
            val nodes = mutableListOf<AccessibilityNodeInfo>()
            runCatching { service.windows }.getOrNull().orEmpty().forEach { w -> w.root?.let { collect(it, nodes) } }
            val screen = nodes.map { it.toScreenNode() }
            when (step) {
                Step.BUTTON -> forceStopButton(screen)?.let { i ->
                    // Greyed out: the app is not running any more
                    if (!screen[i].enabled) { home(service); return@Runnable }
                    nodes[i].getBoundsInScreen(pressed)
                    nodes[i].performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    step = Step.CONFIRM
                }
                Step.CONFIRM -> forceStopConfirm(screen.withoutPageButton(nodes, pressed))?.let { i ->
                    nodes[i].performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    handler.postDelayed({ home(service) }, 250)
                    return@Runnable
                }
            }
            handler.postDelayed(poll, 150)
        }
        handler.postDelayed(poll, 300)
    }

    /** In the dialog step the page's own "Force stop" button is still there: skip it. */
    private fun List<ScreenNode>.withoutPageButton(nodes: List<AccessibilityNodeInfo>, pressed: Rect): List<ScreenNode> {
        val bounds = Rect()
        return mapIndexed { i, n ->
            nodes[i].getBoundsInScreen(bounds)
            if (bounds == pressed) n.copy(enabled = false) else n
        }
    }

    private fun home(service: AccessibilityService) {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    }

    private fun collect(root: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        val queue = ArrayDeque(listOf(root))
        while (queue.isNotEmpty() && out.size < 400) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && node.isClickable) out += node
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
    }

    private fun AccessibilityNodeInfo.toScreenNode(): ScreenNode {
        // Buttons often carry their label on a child text view
        val label = text?.toString() ?: (0 until childCount).firstNotNullOfOrNull { getChild(it)?.text?.toString() }
        return ScreenNode(label, viewIdResourceName, contentDescription?.toString(), isEnabled)
    }
}

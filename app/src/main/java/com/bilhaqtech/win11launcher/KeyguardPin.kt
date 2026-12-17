package com.bilhaqtech.win11launcher

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo

/** What the accessibility service sees of one control on Android's own PIN / password screen. */
internal data class BouncerNode(
    val text: String?,
    val viewId: String?,
    val description: String?,
    val passwordField: Boolean = false,
)

internal sealed interface PinPlan {
    /** Number keys to press in order, then the enter key when there is one. */
    data class Keys(val clicks: List<Int>) : PinPlan
    /** A password box to fill in. */
    data class Field(val index: Int) : PinPlan
}

private val ENTER_WORDS = setOf("enter", "ok", "done", "masuk", "selesai", "oke")

/** How to type [pin] on the screen made of [nodes], or null when that screen is not there (yet). */
internal fun pinPlan(nodes: List<BouncerNode>, pin: String): PinPlan? {
    if (pin.isEmpty()) return null
    if (pin.all { it.isDigit() }) {
        fun key(d: Char) = nodes.indexOfFirst { n ->
            n.viewId?.endsWith("/key$d") == true ||
                n.description?.trim() == d.toString() ||
                n.text?.trim()?.let { it == d.toString() || (it.length > 1 && it[0] == d && !it[1].isDigit()) } == true
        }
        val digits = pin.map(::key)
        if (digits.none { it < 0 }) {
            val enter = nodes.indexOfFirst { n ->
                n.viewId?.endsWith("/key_enter") == true ||
                    n.description?.trim()?.lowercase() in ENTER_WORDS ||
                    n.text?.trim()?.lowercase() in ENTER_WORDS
            }
            return PinPlan.Keys(if (enter >= 0) digits + enter else digits)
        }
    }
    val field = nodes.indexOfFirst { it.passwordField }
    return if (field >= 0) PinPlan.Field(field) else null
}

/**
 * Lets the Windows lock screen take the PIN: the PIN typed there is handed to Android's own
 * PIN screen by the accessibility service, which presses its keys. The PIN is only kept in
 * memory for a few seconds and never written anywhere.
 */
object KeyguardPin {
    private val handler = Handler(Looper.getMainLooper())
    private var pin: String? = null
    private var deadline = 0L

    /** True when the accessibility service is on, so the PIN can be passed on. */
    val canRelay: Boolean get() = WinPowerService.instance != null

    fun submit(pin: String) {
        this.pin = pin
        deadline = SystemClock.uptimeMillis() + 6000
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, 150)
    }

    private fun clear() {
        pin = null
        handler.removeCallbacks(poll)
    }

    private val poll: Runnable = Runnable {
        val code = pin
        val service = WinPowerService.instance
        if (code == null || service == null || SystemClock.uptimeMillis() > deadline) { clear(); return@Runnable }
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        runCatching { service.windows }.getOrNull().orEmpty().forEach { w ->
            val root = runCatching { w.root }.getOrNull() ?: return@forEach
            if (root.packageName == "com.android.systemui") collect(root, nodes)
        }
        val plan = pinPlan(nodes.map { it.toBouncerNode() }, code)
        if (plan == null) { handler.postDelayed(poll, 200); return@Runnable }
        clear()
        when (plan) {
            is PinPlan.Keys -> plan.clicks.forEachIndexed { i, index ->
                handler.postDelayed({ nodes[index].performAction(AccessibilityNodeInfo.ACTION_CLICK) }, i * 45L)
            }
            is PinPlan.Field -> {
                val field = nodes[plan.index]
                field.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT,
                    Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, code) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    field.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                }
            }
        }
    }

    private fun collect(root: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>) {
        val queue = ArrayDeque(listOf(root))
        while (queue.isNotEmpty() && out.size < 400) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && (node.isClickable || (node.isPassword && node.isEditable))) out += node
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
    }

    private fun AccessibilityNodeInfo.toBouncerNode() = BouncerNode(
        text = text?.toString(),
        viewId = viewIdResourceName,
        description = contentDescription?.toString(),
        passwordField = isPassword && isEditable,
    )
}

package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextPaint
import android.text.format.DateFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toBitmap
import java.util.Date
import kotlin.math.abs

/** An app button on the taskbar drawn over full-screen apps. */
internal data class OverlayTaskbarEntry(
    val packageName: String,
    val activity: String?,
    val running: Boolean,
    val active: Boolean,
)

/** Pinned apps first, in pin order, then running apps that are not pinned: the same order as the desktop taskbar. */
internal fun overlayTaskbarEntries(pinnedKeys: List<String>, running: List<String>, focusedPackage: String?): List<OverlayTaskbarEntry> {
    val pinned = pinnedKeys
        .filter { '/' in it && it.substringBefore('/').isNotEmpty() }
        .map { it.substringBefore('/') to it.substringAfter('/') }
        .distinctBy { it.first }
    val pinnedPackages = pinned.map { it.first }.toSet()
    return pinned.map { (pkg, activity) -> OverlayTaskbarEntry(pkg, activity, pkg in running, pkg == focusedPackage) } +
        running.distinct().filter { it !in pinnedPackages }.map { OverlayTaskbarEntry(it, null, true, it == focusedPackage) }
}

/** Only an app filling the screen hides the desktop's taskbar; over a window the desktop's own still shows. */
internal fun wantsOverlayTaskbar(windows: List<AppWindowInfo>): Boolean = windows.any { it.fullscreen && it.focused }

/**
 * The taskbar over a full-screen Android app. Android cannot make another app smaller, so it hides
 * like Windows' auto-hide taskbar: a swipe up from just above the bottom edge (or the mouse at the
 * bottom edge) brings it up, and it goes away after a few seconds or a touch elsewhere.
 */
class OverlayTaskbar(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val density = service.resources.displayMetrics.density
    private val barHeight get() = ((if (DesktopStyle.mac) 58 else 48) * density).toInt()
    private val triggerHeight = (12 * density).toInt()
    private val bar = OverlayTaskbarView(service, ::onAction)
    private val trigger = View(service)
    private var barAdded = false
    private var triggerAdded = false
    private var enabled = false
    private var revealed = false
    private var focusedPackage: String? = null

    init { setupTrigger() }

    /** Called with the app windows on screen after every window change. */
    fun update(windows: List<AppWindowInfo>, imeShown: Boolean) {
        enabled = wantsOverlayTaskbar(windows) && !imeShown
        focusedPackage = windows.firstOrNull { it.focused }?.packageName
        if (!enabled) revealed = false
        layout()
    }

    fun destroy() {
        handler.removeCallbacks(autoHide)
        handler.removeCallbacks(tick)
        enabled = false
        revealed = false
        layout()
    }

    /** Bottom insets: the gesture area (or the navigation buttons) and the navigation bar alone. */
    private fun bottomInsets(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return (24 * density).toInt() to 0
        val insets = wm.currentWindowMetrics.windowInsets
        val nav = insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom
        val gestures = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom
        return maxOf(nav, gestures) to nav
    }

    private fun params(height: Int, y: Int, flags: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.START
        this.y = y
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun layout() {
        val (edge, nav) = bottomInsets()
        // Navigation buttons stay usable under the bar; a gesture line is simply covered
        val barY = if (nav >= 40 * density) nav else 0
        val showBar = enabled && revealed
        val showTrigger = enabled && !revealed
        if (showBar) {
            bar.refresh(entries(), accent())
            val p = params(barHeight, barY, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
            if (!barAdded) barAdded = runCatching { wm.addView(bar, p) }.isSuccess
            else if ((bar.layoutParams as? WindowManager.LayoutParams)?.y != barY) runCatching { wm.updateViewLayout(bar, p) }
        } else if (barAdded) {
            runCatching { wm.removeView(bar) }
            barAdded = false
        }
        if (showTrigger) {
            val p = params(triggerHeight, edge, 0)
            if (!triggerAdded) triggerAdded = runCatching { wm.addView(trigger, p) }.isSuccess
            else if ((trigger.layoutParams as? WindowManager.LayoutParams)?.y != edge) runCatching { wm.updateViewLayout(trigger, p) }
        } else if (triggerAdded) {
            runCatching { wm.removeView(trigger) }
            triggerAdded = false
        }
    }

    private fun entries(): List<OverlayTaskbarEntry> {
        val pins = runCatching { DesktopStore(service).load()?.pinnedTaskbar }.getOrNull().orEmpty()
        return overlayTaskbarEntries(pins, AppWindows.running.value, focusedPackage)
    }

    private fun accent(): Int =
        (runCatching { DesktopStore(service).load()?.accent }.getOrNull() ?: Appearance.accents.first()).toArgb()

    private fun reveal() {
        if (!enabled || revealed) return
        revealed = true
        layout()
        scheduleHide()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 30_000)
    }

    private fun hide() {
        if (!revealed) return
        revealed = false
        handler.removeCallbacks(autoHide)
        handler.removeCallbacks(tick)
        layout()
    }

    private val autoHide = Runnable { if (bar.isHovered) scheduleHide() else hide() }

    /** Keeps the clock right while the bar stays up under the mouse. */
    private val tick: Runnable = Runnable {
        if (revealed) { bar.invalidate(); handler.postDelayed(tick, 30_000) }
    }

    private fun scheduleHide() {
        handler.removeCallbacks(autoHide)
        handler.postDelayed(autoHide, 5000)
    }

    private fun onAction(action: OverlayTaskbarView.Action) {
        when (action) {
            OverlayTaskbarView.Action.Interaction -> { scheduleHide(); return }
            OverlayTaskbarView.Action.Outside -> { hide(); return }
            OverlayTaskbarView.Action.Start -> Shortcuts.run(service, DesktopShortcut.START)
            OverlayTaskbarView.Action.Search -> Shortcuts.run(service, DesktopShortcut.SEARCH)
            OverlayTaskbarView.Action.TaskView -> Shortcuts.run(service, DesktopShortcut.TASK_VIEW)
            is OverlayTaskbarView.Action.App -> openApp(action.entry)
        }
        hide()
    }

    private fun openApp(entry: OverlayTaskbarEntry) {
        // Like Windows: the app in front goes to the background when its button is tapped
        if (entry.active) { AppWindows.minimize(service); return }
        val pm = service.packageManager
        val intent = if (entry.activity != null && !entry.running) {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(entry.packageName, entry.activity))
        } else pm.getLaunchIntentForPackage(entry.packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        WindowMode.start(service, intent)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTrigger() {
        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var downAt = 0L
        trigger.setOnHoverListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_HOVER_ENTER || e.actionMasked == MotionEvent.ACTION_HOVER_MOVE) reveal()
            true
        }
        trigger.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; downAt = SystemClock.uptimeMillis() }
                MotionEvent.ACTION_MOVE -> if (downY - e.rawY > slop) reveal()
                MotionEvent.ACTION_UP -> when {
                    e.isFromSource(android.view.InputDevice.SOURCE_MOUSE) -> reveal()
                    // A plain tap on the strip was meant for the app under it
                    abs(e.rawX - downX) < slop && abs(e.rawY - downY) < slop &&
                        SystemClock.uptimeMillis() - downAt < ViewConfiguration.getLongPressTimeout() -> passTap(e.rawX, e.rawY)
                }
            }
            true
        }
    }

    private fun passTap(x: Float, y: Float) {
        if (!triggerAdded) return
        val p = trigger.layoutParams as? WindowManager.LayoutParams ?: return
        p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { wm.updateViewLayout(trigger, p) }
        val restore = Runnable {
            p.flags = p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            if (triggerAdded) runCatching { wm.updateViewLayout(trigger, p) }
        }
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 50)).build()
        val ok = service.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { handler.post(restore) }
            override fun onCancelled(gestureDescription: GestureDescription?) { handler.post(restore) }
        }, handler)
        if (!ok) restore.run()
    }
}

/** The bar itself, drawn by hand: it lives in the accessibility service, without Compose. */
@SuppressLint("ViewConstructor")
internal class OverlayTaskbarView(context: Context, private val onAction: (Action) -> Unit) : View(context) {
    sealed interface Action {
        data object Start : Action
        data object Search : Action
        data object TaskView : Action
        data class App(val entry: OverlayTaskbarEntry) : Action
        data object Interaction : Action
        data object Outside : Action
    }

    private val d = resources.displayMetrics.density
    private val slot = 44 * d
    private val iconSize = (24 * d).toInt()
    private var entries: List<OverlayTaskbarEntry> = emptyList()
    private var accent = Color.rgb(0x4C, 0xC2, 0xFF)
    private val icons = mutableMapOf<String, Bitmap?>()
    private var hover = -1
    private var pressed = -1

    private val background = Paint().apply { color = Color.argb(0xF2, 0x1C, 0x1C, 0x1C) }
    private val topLine = Paint().apply { color = Color.argb(0x1F, 0xFF, 0xFF, 0xFF) }
    private val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(0x1A, 0xFF, 0xFF, 0xFF) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11.5f * d
        textAlign = Paint.Align.RIGHT
    }
    private val rect = RectF()
    private val now = Date()

    init {
        isClickable = true
        contentDescription = "Taskbar"
    }

    fun refresh(entries: List<OverlayTaskbarEntry>, accent: Int) {
        this.entries = entries
        this.accent = accent
        hover = -1
        pressed = -1
        invalidate()
    }

    private val count get() = 3 + entries.size

    private fun slotLeft(i: Int): Float {
        // Centered as a group, like the Windows 11 taskbar, but never under the clock
        val start = ((width - count * slot) / 2f).coerceAtLeast(8 * d)
        return start + i * slot
    }

    private fun slotAt(x: Float): Int {
        val i = ((x - slotLeft(0)) / slot).toInt()
        return if (x >= slotLeft(0) && i in 0 until count) i else -1
    }

    private fun icon(entry: OverlayTaskbarEntry): Bitmap? = icons.getOrPut(entry.packageName) {
        val pm = context.packageManager
        runCatching {
            val drawable = entry.activity?.let { pm.getActivityIcon(ComponentName(entry.packageName, it)) }
                ?: pm.getApplicationIcon(entry.packageName)
            drawable.toBitmap(iconSize, iconSize)
        }.getOrNull()
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val mac = DesktopStyle.mac
        if (mac) {
            // Mac style: a floating Dock with the same buttons, no clock
            rect.set(slotLeft(0) - 6 * d, 2 * d, slotLeft(count) + 6 * d, h - 2 * d)
            dockFill.color = Color.argb(0xE6, 0x2A, 0x2A, 0x30)
            canvas.drawRoundRect(rect, 14 * d, 14 * d, dockFill)
        } else {
            canvas.drawRect(0f, 0f, width.toFloat(), h, background)
            canvas.drawRect(0f, 0f, width.toFloat(), d, topLine)
        }
        for (i in 0 until count) {
            val left = slotLeft(i)
            val cx = left + slot / 2
            val cy = h / 2
            if (i == hover || i == pressed) {
                rect.set(left + 2 * d, 4 * d, left + slot - 2 * d, h - 4 * d)
                canvas.drawRoundRect(rect, 4 * d, 4 * d, highlight)
            }
            when (i) {
                0 -> if (mac) drawLaunchpad(canvas, cx, cy) else drawStart(canvas, cx, cy)
                1 -> drawSearch(canvas, cx, cy)
                2 -> drawTaskView(canvas, cx, cy)
                else -> drawApp(canvas, entries[i - 3], cx, cy, h)
            }
        }
        if (mac) return
        now.time = System.currentTimeMillis()
        val right = width - 12 * d
        canvas.drawText(DateFormat.getTimeFormat(context).format(now), right, h / 2 - 2 * d, text)
        canvas.drawText(DateFormat.getDateFormat(context).format(now), right, h / 2 + 13 * d, text)
    }

    private fun drawStart(canvas: Canvas, cx: Float, cy: Float) {
        val s = 9 * d
        val gap = 1.2f * d
        fill.color = accent
        for (row in 0..1) for (col in 0..1) {
            val x = cx - s - gap / 2 + col * (s + gap)
            val y = cy - s - gap / 2 + row * (s + gap)
            rect.set(x, y, x + s, y + s)
            canvas.drawRoundRect(rect, 1.2f * d, 1.2f * d, fill)
        }
    }

    private val dockFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val launchpadColors = intArrayOf(
        Color.rgb(0xFF, 0x6B, 0x6B), Color.rgb(0xFF, 0xB8, 0x4D), Color.rgb(0xFF, 0xE0, 0x66),
        Color.rgb(0x5C, 0xD6, 0x8A), Color.rgb(0x4D, 0xB8, 0xFF), Color.rgb(0x7C, 0x83, 0xFD),
        Color.rgb(0xC7, 0x7D, 0xFF), Color.rgb(0xFF, 0x8F, 0xB1), Color.rgb(0x9A, 0xA0, 0xA6),
    )

    /** Launchpad's grid of coloured squares, in place of the Start logo. */
    private fun drawLaunchpad(canvas: Canvas, cx: Float, cy: Float) {
        val s = 4.6f * d
        val gap = 1.8f * d
        for (row in 0..2) for (col in 0..2) {
            fill.color = launchpadColors[row * 3 + col]
            val x = cx - 1.5f * s - gap + col * (s + gap)
            val y = cy - 1.5f * s - gap + row * (s + gap)
            rect.set(x, y, x + s, y + s)
            canvas.drawRoundRect(rect, 1.2f * d, 1.2f * d, fill)
        }
    }

    private fun drawSearch(canvas: Canvas, cx: Float, cy: Float) {
        val r = 6 * d
        canvas.drawCircle(cx - 1.5f * d, cy - 1.5f * d, r, stroke)
        canvas.drawLine(cx + 2.8f * d, cy + 2.8f * d, cx + 7 * d, cy + 7 * d, stroke)
    }

    private fun drawTaskView(canvas: Canvas, cx: Float, cy: Float) {
        rect.set(cx - 9 * d, cy - 5 * d, cx + 3 * d, cy + 7 * d)
        canvas.drawRoundRect(rect, 2 * d, 2 * d, stroke)
        rect.set(cx - 3 * d, cy - 8 * d, cx + 9 * d, cy + 4 * d)
        canvas.drawRoundRect(rect, 2 * d, 2 * d, stroke)
    }

    private fun drawApp(canvas: Canvas, entry: OverlayTaskbarEntry, cx: Float, cy: Float, h: Float) {
        icon(entry)?.let { canvas.drawBitmap(it, cx - iconSize / 2f, cy - iconSize / 2f - 1 * d, null) }
        if (!entry.running) return
        val w = if (entry.active) 16 * d else 6 * d
        fill.color = if (entry.active) accent else Color.argb(0x99, 0xFF, 0xFF, 0xFF)
        rect.set(cx - w / 2, h - 5 * d, cx + w / 2, h - 2 * d)
        canvas.drawRoundRect(rect, 1.5f * d, 1.5f * d, fill)
    }

    private fun actionAt(i: Int): Action? = when (i) {
        0 -> Action.Start
        1 -> Action.Search
        2 -> Action.TaskView
        in 3 until count -> Action.App(entries[i - 3])
        else -> null
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        val i = if (event.actionMasked == MotionEvent.ACTION_HOVER_EXIT) -1 else slotAt(event.x)
        if (i != hover) { hover = i; invalidate() }
        onAction(Action.Interaction)
        return super.onHoverEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> onAction(Action.Outside)
            MotionEvent.ACTION_DOWN -> { pressed = slotAt(event.x); invalidate(); onAction(Action.Interaction) }
            MotionEvent.ACTION_UP -> {
                val i = slotAt(event.x)
                val hit = if (i == pressed) i else -1
                pressed = -1
                invalidate()
                actionAt(hit)?.let(onAction) ?: onAction(Action.Interaction)
            }
            MotionEvent.ACTION_CANCEL -> { pressed = -1; invalidate() }
        }
        return true
    }
}

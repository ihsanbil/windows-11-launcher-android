package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.graphics.drawable.toBitmap
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/** An Android app window currently on screen. */
data class AppWindowInfo(
    val windowId: Int,
    val packageName: String,
    val title: String,
    val bounds: Rect,
    val focused: Boolean,
    val fullscreen: Boolean,
)

/** Shared state between the accessibility service (which sees other apps' windows) and the taskbar. */
object AppWindows {
    private val _visible = MutableStateFlow<List<AppWindowInfo>>(emptyList())
    private val _running = MutableStateFlow<List<String>>(emptyList())

    /** App windows on screen right now, topmost first. */
    val visible: StateFlow<List<AppWindowInfo>> = _visible

    /** Apps opened this session that were not closed: shown on the taskbar, also while minimized. */
    val running: StateFlow<List<String>> = _running

    /** The windows the service saw the last time it put a title bar on a window that is not full screen. */
    @Volatile
    var lastReport: String? = null

    internal fun update(windows: List<AppWindowInfo>) {
        _visible.value = windows
        val known = _running.value
        val added = windows.map { it.packageName }.filter { it !in known }.distinct()
        if (added.isNotEmpty()) _running.value = known + added
    }

    fun markClosed(packageName: String) {
        _running.value = _running.value - packageName
        _visible.value = _visible.value.filterNot { it.packageName == packageName }
    }

    private var lastPrune = 0L

    /**
     * Drops taskbar entries of apps that quit on their own (their last activity was destroyed).
     * Needs usage access; without it a quit app stays on the taskbar until closed there.
     */
    fun pruneExited(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val background = _running.value.filter { pkg -> _visible.value.none { it.packageName == pkg } }
        if (background.isEmpty()) return
        val now = System.currentTimeMillis()
        if (now - lastPrune < 2000) return
        lastPrune = now
        if (!RecentAppsProvider.hasUsageAccess(context)) return
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return
        val events = runCatching { usm.queryEvents(now - 6 * 3600_000L, now) }.getOrNull() ?: return
        val last = mutableMapOf<String, Int>()
        val e = UsageEvents.Event()
        while (events.getNextEvent(e)) {
            if (e.packageName in background && e.eventType in LIFECYCLE) last[e.packageName] = e.eventType
        }
        last.filterValues { it == ACTIVITY_DESTROYED }.keys.forEach { markClosed(it) }
    }

    private val LIFECYCLE = setOf(
        UsageEvents.Event.ACTIVITY_RESUMED, UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.ACTIVITY_STOPPED, ACTIVITY_DESTROYED,
    )

    /** UsageEvents.Event.ACTIVITY_DESTROYED: reported to apps with usage access, but not in the public SDK. */
    private const val ACTIVITY_DESTROYED = 24

    /** Clears everything (service stopped). */
    internal fun reset() {
        _visible.value = emptyList()
    }

    fun isFocused(packageName: String) = _visible.value.any { it.packageName == packageName && it.focused }

    /** Minimizes [packageName] by showing the desktop on top of it (Android has no per-window minimize). */
    fun minimize(context: Context) {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        runCatching { context.startActivity(home) }
    }

    /** Taskbar "close window": asks the service to close it; otherwise just forgets it. */
    fun close(packageName: String) {
        val service = WinPowerService.instance
        if (service != null) service.captions.close(packageName) else { ShizukuShell.forceStop(packageName); markClosed(packageName) }
    }

    fun isFullscreen(bounds: Rect, displayWidth: Int, displayHeight: Int): Boolean =
        bounds.width() >= displayWidth * 0.97f && bounds.height() >= displayHeight * 0.85f
}

/**
 * One entry per app, spanning all its windows: two-pane apps (Settings on tablets, mail, chat)
 * report each pane as its own window, and the title bar has to cover the whole app, not one pane.
 * Keeps the topmost-first order; the id stays the same whichever pane has focus.
 */
internal fun mergeAppPanes(apps: List<AppWindowInfo>, displayWidth: Int, displayHeight: Int): List<AppWindowInfo> =
    apps.groupBy { it.packageName }.values.map { group ->
        if (group.size == 1) return@map group.first()
        val bounds = Rect(group.first().bounds).apply { group.forEach { union(it.bounds) } }
        group.first().copy(
            windowId = group.minOf { it.windowId },
            bounds = bounds,
            focused = group.any { it.focused },
            fullscreen = AppWindows.isFullscreen(bounds, displayWidth, displayHeight),
        )
    }

/** An app window as the caption logic sees it, topmost first. */
/** Stands for a full-screen window whose app could not be read; the desktop itself has no package. */
internal const val UNREADABLE_PACKAGE = "?"

/** Popup menus and lists: Android and Compose name these windows, apps' own windows are named after the app. */
internal fun isPopupTitle(title: CharSequence?): Boolean {
    val t = title?.toString()?.trim()?.lowercase() ?: return false
    return t.startsWith("popupwindow") || t.startsWith("pop-up window") || t.startsWith("popup window")
}

internal data class WindowCandidate(
    val info: AppWindowInfo,
    /** A child window (popup menu, dropdown) of another window. */
    val hasParent: Boolean,
)

/**
 * Which app windows get a title bar. Popups, menus and dialogs are windows of their own to Android
 * but not to the user, and a full-screen app the user is not in (behind the desktop, say) is not on
 * screen at all:
 * - nothing under a full-screen window is seen;
 * - a full-screen app gets a bar only while it is the one in front;
 * - child windows, and windows of an app that is full screen anyway, are its popups;
 * - so are windows lying inside a bigger window of the same app.
 * [fullscreenPackages]: apps with a full-screen window anywhere in the list.
 */
internal fun captionedWindows(candidates: List<WindowCandidate>, fullscreenPackages: Set<String>): List<AppWindowInfo> {
    val visible = mutableListOf<WindowCandidate>()
    for (c in candidates) {
        visible += c
        if (c.info.fullscreen) break
    }
    // A full-screen app we could not read (it is busy showing a menu) still owns what lies on it
    val unreadable = visible.lastOrNull()?.info?.takeIf { it.fullscreen && it.packageName == UNREADABLE_PACKAGE }
    return visible.filter { c ->
        val info = c.info
        when {
            c.hasParent -> false
            info.packageName == UNREADABLE_PACKAGE -> false
            unreadable != null && unreadable.bounds.contains(info.bounds) -> false
            info.fullscreen -> info.focused
            info.packageName in fullscreenPackages -> false
            else -> candidates.none { o ->
                o !== c && o.info.packageName == info.packageName && o.info.bounds.contains(info.bounds) &&
                    o.info.bounds.width() * o.info.bounds.height() > info.bounds.width() * info.bounds.height()
            }
        }
    }.map { it.info }
}

/** Buttons on Android's own freeform caption we drive from our Windows-style one. */
internal enum class SystemCaptionButton(val idSuffixes: List<String>, val labels: List<String>) {
    MINIMIZE(listOf("/minimize_window", "/minimize_button"), listOf("minimize", "minimise", "perkecil", "minimalkan")),
    MAXIMIZE(listOf("/maximize_window", "/maximize_button", "/fullscreen_button"), listOf("maximize", "maximise", "fullscreen", "layar penuh", "maksimalkan", "perbesar")),
    CLOSE(listOf("/close_window", "/close_button"), listOf("close", "tutup"));

    fun matches(viewId: String?, description: CharSequence?): Boolean {
        if (viewId != null && idSuffixes.any { viewId.endsWith(it) }) return true
        val d = description?.toString()?.lowercase()?.trim() ?: return false
        return labels.any { d == it || d.startsWith("$it ") }
    }
}

/**
 * Draws a Windows 11 title bar (minimize / maximize-restore / close) over every app window.
 * In full screen the bar hides; hovering the mouse at the top edge or swiping down from it shows it.
 */
class WindowCaptionController(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val density = service.resources.displayMetrics.density
    private val captionHeight = (32 * density).toInt()
    private val triggerHeight = (10 * density).toInt()
    private val captions = mutableMapOf<Int, CaptionWindow>()
    private var refreshQueued = false
    private val taskbar = OverlayTaskbar(service)

    private inner class CaptionWindow(var info: AppWindowInfo) {
        val view = Win11CaptionView(service)
        val trigger = View(service)
        var viewAdded = false
        var triggerAdded = false
        var revealed = false
        var overSystemCaption = false
    }

    fun onWindowsChanged() {
        if (refreshQueued) return
        refreshQueued = true
        handler.postDelayed({ refreshQueued = false; refresh() }, 120)
    }

    fun destroy() {
        handler.removeCallbacks(recheck)
        captions.values.toList().forEach { removeCaption(it) }
        captions.clear()
        taskbar.destroy()
        AppWindows.reset()
    }

    private fun displaySize(): Pair<Int, Int> {
        val m = service.resources.displayMetrics
        return m.widthPixels to m.heightPixels
    }

    private val recheck = Runnable { refresh() }

    private fun refresh() {
        val (dw, dh) = displaySize()
        val all = runCatching { service.windows }.getOrNull().orEmpty()
        val imeShown = all.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        val windows = all.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { it.layer }
        val candidates = mutableListOf<WindowCandidate>()
        val fullscreenPackages = mutableSetOf<String>()
        for (w in windows) {
            val b = Rect().also { w.getBoundsInScreen(it) }
            val info = toAppWindow(w, dw, dh)
            if (info != null) {
                if (info.fullscreen) fullscreenPackages += info.packageName
                val popup = runCatching { w.parent }.getOrNull() != null || isPopupTitle(w.title)
                candidates += WindowCandidate(info, hasParent = popup)
            } else if (AppWindows.isFullscreen(b, dw, dh)) {
                // The desktop, or an app we could not read: still hides what is under it
                val ours = runCatching { w.root?.packageName }.getOrNull() == service.packageName
                val pkg = if (ours) "" else UNREADABLE_PACKAGE
                candidates += WindowCandidate(AppWindowInfo(w.id, pkg, "", b, focused = false, fullscreen = true), hasParent = false)
            }
        }
        updateFocusAssist(all, candidates.firstOrNull()?.info, dw, dh)
        val apps = captionedWindows(candidates, fullscreenPackages).filter { it.packageName.isNotEmpty() }
        val merged = mergeAppPanes(apps, dw, dh)
        if (merged.any { !it.fullscreen }) AppWindows.lastReport = windowReport(all, dw, dh, merged)
        AppWindows.update(merged)
        merged.filter { !it.fullscreen }.forEach { WindowBoundsStore.remember(service, it.packageName, it.bounds) }
        AppWindows.pruneExited(service)
        taskbar.update(merged, imeShown)
        val ids = merged.map { it.windowId }.toSet()
        captions.keys.filter { it !in ids }.forEach { id -> captions.remove(id)?.let { removeCaption(it) } }
        merged.forEach { info ->
            val caption = captions.getOrPut(info.windowId) { CaptionWindow(info) }
            caption.info = info
            layoutCaption(caption)
        }
        // Apps that quit on their own may not send a last window event: look again while a bar is up
        handler.removeCallbacks(recheck)
        if (captions.isNotEmpty()) handler.postDelayed(recheck, 1500)
    }

    /** A game, or an app that hid the status bar, filling the screen in front: Focus Assist turns on. */
    private fun updateFocusAssist(all: List<AccessibilityWindowInfo>, top: AppWindowInfo?, dw: Int, dh: Int) {
        if (!FocusAssist.enabled.value) return
        val statusBarShown = all.any { w ->
            val b = Rect().also { w.getBoundsInScreen(it) }
            w.type == AccessibilityWindowInfo.TYPE_SYSTEM && b.top == 0 && b.height() in 1..dh / 10 && b.width() >= dw / 2
        }
        val immersive = top != null && top.fullscreen && top.packageName.isNotEmpty() &&
            (!statusBarShown || (top.packageName != UNREADABLE_PACKAGE && FocusAssist.isGame(service, top.packageName)))
        FocusAssist.onForeground(service, immersive)
    }

    /** What the service saw when it gave a window a title bar, for bug reports (Settings, copy). */
    private fun windowReport(all: List<AccessibilityWindowInfo>, dw: Int, dh: Int, captioned: List<AppWindowInfo>): String = buildString {
        appendLine("Display ${dw}x$dh, captioned ${captioned.map { "${it.windowId}:${it.packageName}" }}")
        all.sortedByDescending { it.layer }.forEach { w ->
            val b = Rect().also { w.getBoundsInScreen(it) }
            val pkg = runCatching { w.root?.packageName }.getOrNull() ?: "(unreadable)"
            appendLine(
                "#${w.id} type=${w.type} layer=${w.layer} $pkg title=\"${w.title}\" $b " +
                    "focused=${w.isFocused} active=${w.isActive} parent=${runCatching { w.parent?.id }.getOrNull()}"
            )
        }
    }

    private fun toAppWindow(w: AccessibilityWindowInfo, dw: Int, dh: Int): AppWindowInfo? {
        if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && w.isInPictureInPictureMode) return null
        val root = runCatching { w.root }.getOrNull() ?: return null
        val pkg = root.packageName?.toString() ?: return null
        if (pkg == service.packageName || pkg == "com.android.systemui") return null
        val bounds = Rect().also { w.getBoundsInScreen(it) }
        if (bounds.width() < 120 * density || bounds.height() < 120 * density) return null
        // The app's own name, not Android's window title (often an activity class name)
        return AppWindowInfo(w.id, pkg, appIdentity(pkg).label, bounds, w.isFocused || w.isActive, AppWindows.isFullscreen(bounds, dw, dh))
    }

    private class AppIdentity(val label: String, val icon: Bitmap?, val accent: Int?)

    private val identities = mutableMapOf<String, AppIdentity>()

    /** Name, launcher icon and icon colour of an app, as the user sees it in the Start menu. */
    private fun appIdentity(pkg: String): AppIdentity = identities.getOrPut(pkg) {
        val pm = service.packageManager
        runCatching {
            val launcher = pm.getLaunchIntentForPackage(pkg)?.let { pm.resolveActivity(it, 0) }
            val label = launcher?.loadLabel(pm)?.toString() ?: pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            val drawable: Drawable = launcher?.loadIcon(pm) ?: pm.getApplicationIcon(pkg)
            val px = (16 * density).toInt()
            val icon = drawable.toBitmap(px, px)
            AppIdentity(label, icon, iconAccent(drawable.toBitmap(48, 48)))
        }.getOrDefault(AppIdentity(pkg, null, null))
    }

    private fun overlayParams(x: Int, y: Int, w: Int, h: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        this.x = x
        this.y = y
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    /** Where our bar goes: over Android's own caption if there is one, else just above the window. */
    private fun captionRect(c: CaptionWindow): Rect {
        val info = c.info
        val system = if (info.fullscreen) null else findSystemCaption(info)
        c.overSystemCaption = system != null
        if (system != null) return Rect(info.bounds.left, system.top, info.bounds.right, system.top + captionHeight)
        if (info.fullscreen) return Rect(info.bounds.left, info.bounds.top, info.bounds.right, info.bounds.top + captionHeight)
        val top = if (info.bounds.top >= captionHeight) info.bounds.top - captionHeight else info.bounds.top
        return Rect(info.bounds.left, top, info.bounds.right, top + captionHeight)
    }

    private fun layoutCaption(c: CaptionWindow) {
        val info = c.info
        val app = appIdentity(info.packageName)
        c.view.bind(
            title = app.label,
            icon = app.icon,
            accent = app.accent,
            maximized = info.fullscreen,
            focused = info.focused,
            listener = captionListener(c)
        )
        val rect = captionRect(c)
        val params = overlayParams(rect.left, rect.top, rect.width(), rect.height())
        if (info.fullscreen) {
            // Hidden until the user reaches for the top edge
            val triggerParams = overlayParams(info.bounds.left, info.bounds.top, info.bounds.width(), triggerHeight)
            setupTrigger(c)
            if (!c.triggerAdded) {
                if (runCatching { wm.addView(c.trigger, triggerParams) }.isSuccess) c.triggerAdded = true
            } else runCatching { wm.updateViewLayout(c.trigger, triggerParams) }
            if (c.revealed) showView(c, params) else hideView(c)
        } else {
            if (c.triggerAdded) { runCatching { wm.removeView(c.trigger) }; c.triggerAdded = false }
            c.revealed = false
            showView(c, params)
        }
    }

    private fun showView(c: CaptionWindow, params: WindowManager.LayoutParams) {
        if (!c.viewAdded) {
            if (runCatching { wm.addView(c.view, params) }.isSuccess) c.viewAdded = true
        } else runCatching { wm.updateViewLayout(c.view, params) }
    }

    private fun hideView(c: CaptionWindow) {
        if (c.viewAdded) { runCatching { wm.removeView(c.view) }; c.viewAdded = false }
    }

    private fun removeCaption(c: CaptionWindow) {
        hideView(c)
        if (c.triggerAdded) { runCatching { wm.removeView(c.trigger) }; c.triggerAdded = false }
    }

    private val autoHide = mutableMapOf<Int, Runnable>()

    private fun reveal(c: CaptionWindow) {
        if (!c.info.fullscreen) return
        c.revealed = true
        layoutCaption(c)
        scheduleHide(c)
    }

    private fun scheduleHide(c: CaptionWindow) {
        autoHide.remove(c.info.windowId)?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (c.view.isHovered || c.view.isPressed) scheduleHide(c)
            else { c.revealed = false; layoutCaption(c) }
        }
        autoHide[c.info.windowId] = r
        handler.postDelayed(r, 2500)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTrigger(c: CaptionWindow) {
        if (c.trigger.tag == "ready") return
        c.trigger.tag = "ready"
        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var downY = 0f
        c.trigger.setOnHoverListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_HOVER_ENTER || e.actionMasked == MotionEvent.ACTION_HOVER_MOVE) reveal(c)
            true
        }
        c.trigger.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> downY = e.rawY
                MotionEvent.ACTION_MOVE -> if (e.rawY - downY > slop) reveal(c)
                MotionEvent.ACTION_UP -> if (e.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) reveal(c)
            }
            true
        }
    }

    private fun captionListener(c: CaptionWindow) = object : Win11CaptionView.Listener {
        override fun onMinimize() {
            if (!clickSystemButton(c.info, SystemCaptionButton.MINIMIZE)) AppWindows.minimize(service)
        }

        override fun onMaximize() = toggleMaximize(c.info)
        override fun onClose() = closeWindow(c.info)
        override fun onInteraction() { if (c.info.fullscreen) scheduleHide(c) }
        override fun onDrag(fromX: Float, fromY: Float, toX: Float, toY: Float) {
            // Dropped on an edge: snap there, as on Windows (needs Shizuku to set the bounds)
            val target = snapTargetForDrop(toX, toY, displaySize().first, 24 * density)
            if (target != null && AppTasks.snap(service, c.info.packageName, target)) {
                handler.postDelayed({ onWindowsChanged() }, 600)
                return
            }
            moveWindow(c, fromX, fromY, toX, toY)
        }
    }

    private fun toggleMaximize(info: AppWindowInfo) {
        // With Shizuku: fill the space above the taskbar, and back to the last size the window had
        if (ShizukuShell.isReady) {
            val (dw, dh) = displaySize()
            val restore = WindowBoundsStore.recall(service, info.packageName, dw, dh)
            val started = if (info.fullscreen && restore != null) AppTasks.resize(info.packageName, restore) { ok -> afterResize(info, ok) }
            else if (!info.fullscreen) AppTasks.resize(
                info.packageName, snapBounds(SnapTarget.MAXIMIZE, dw, dh, (TaskbarHeight.value * density).toInt())
            ) { ok -> afterResize(info, ok) }
            else false
            if (started) return
        }
        toggleMaximizeWithoutShell(info)
    }

    private fun afterResize(info: AppWindowInfo, ok: Boolean) {
        if (ok) handler.postDelayed({ onWindowsChanged() }, 400) else toggleMaximizeWithoutShell(info)
    }

    private fun toggleMaximizeWithoutShell(info: AppWindowInfo) {
        if (clickSystemButton(info, SystemCaptionButton.MAXIMIZE)) return
        // No system button: re-open the app in the other mode
        val launch = service.packageManager.getLaunchIntentForPackage(info.packageName) ?: return
        if (info.fullscreen) WindowMode.start(service, launch, forceWindow = true)
        else runCatching {
            service.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), WindowMode.freeformOptions(null).toBundle())
        }
    }

    fun close(packageName: String) {
        val info = AppWindows.visible.value.firstOrNull { it.packageName == packageName }
        if (info == null) { ShizukuShell.forceStop(packageName); AppWindows.markClosed(packageName); return }
        closeWindow(info)
    }

    private fun closeWindow(info: AppWindowInfo) {
        // Gone at once, as on Windows: Android's own close button where the window has one, otherwise
        // the app goes behind the desktop. Either way it leaves the taskbar (like closing it there).
        if (!clickSystemButton(info, SystemCaptionButton.CLOSE)) AppWindows.minimize(service)
        // With Shizuku the app really ends (am force-stop), as End task does on Windows
        ShizukuShell.forceStop(info.packageName)
        AppWindows.markClosed(info.packageName)
        captions.remove(info.windowId)?.let { removeCaption(it) }
        handler.postDelayed({ onWindowsChanged() }, 1200)
    }

    /** Moves a freeform window: replays the drag on Android's caption underneath ours. */
    private fun moveWindow(c: CaptionWindow, fromX: Float, fromY: Float, toX: Float, toY: Float) {
        // Only when Android's caption is under ours: otherwise the replayed drag would hit another app
        if (c.info.fullscreen || !c.overSystemCaption || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val params = c.view.layoutParams as? WindowManager.LayoutParams ?: return
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { wm.updateViewLayout(c.view, params) }
        val path = Path().apply { moveTo(fromX, fromY); lineTo(toX, toY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350))
            .build()
        val restore = {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            runCatching { wm.updateViewLayout(c.view, params) }
            onWindowsChanged()
        }
        val ok = service.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { handler.post { restore() } }
            override fun onCancelled(gestureDescription: GestureDescription?) { handler.post { restore() } }
        }, handler)
        if (!ok) restore()
    }

    // ---- Android's own caption (freeform windows): find it so we can sit on it and drive its buttons ----

    private fun captionNodes(info: AppWindowInfo, kind: SystemCaptionButton?): List<AccessibilityNodeInfo> {
        val maxDistance = 64 * density
        val found = mutableListOf<AccessibilityNodeInfo>()
        val windows = runCatching { service.windows }.getOrNull().orEmpty()
        for (w in windows) {
            // Only windows reaching the window's top edge can hold its caption
            val wb = Rect().also { w.getBoundsInScreen(it) }
            if (wb.bottom < info.bounds.top - maxDistance || wb.top > info.bounds.top + maxDistance) continue
            val root = runCatching { w.root }.getOrNull() ?: continue
            val pkg = root.packageName?.toString()
            val ownWindow = pkg == info.packageName
            if (!ownWindow && pkg != "com.android.systemui" && pkg != "android" && pkg?.contains("wm.shell") != true) continue
            // Android 7-11 draw the caption at the top of the app's own view tree: no need to walk the whole app
            collect(root, 0, maxDepth = if (ownWindow) 4 else 10) { node ->
                val r = Rect().also { node.getBoundsInScreen(it) }
                val near = abs(r.top - info.bounds.top) < maxDistance || abs(r.bottom - info.bounds.top) < maxDistance
                val inside = r.centerX() in info.bounds.left..info.bounds.right
                val kinds = if (kind == null) SystemCaptionButton.entries else listOf(kind)
                if (near && inside && kinds.any { it.matches(node.viewIdResourceName, node.contentDescription ?: node.text) }) {
                    found += node
                }
            }
        }
        return found
    }

    private fun collect(node: AccessibilityNodeInfo, depth: Int, maxDepth: Int, visit: (AccessibilityNodeInfo) -> Unit) {
        if (depth > maxDepth) return
        visit(node)
        for (i in 0 until node.childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            collect(child, depth + 1, maxDepth, visit)
        }
    }

    private fun findSystemCaption(info: AppWindowInfo): Rect? {
        val node = captionNodes(info, null).firstOrNull() ?: return null
        val r = Rect().also { node.getBoundsInScreen(it) }
        // Caption row: same vertical band as its buttons
        return Rect(info.bounds.left, r.centerY() - captionHeight / 2, info.bounds.right, r.centerY() + captionHeight / 2)
    }

    private fun clickSystemButton(info: AppWindowInfo, kind: SystemCaptionButton): Boolean {
        val node = captionNodes(info, kind).firstOrNull() ?: return false
        var target: AccessibilityNodeInfo? = node
        while (target != null && !target.isClickable) target = target.parent
        return (target ?: node).performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }
}

private val CaptionBase = Color.rgb(0x20, 0x24, 0x2E)

/**
 * Main colour of an app icon: the most common saturated hue, ignoring transparent, grey, black and
 * white pixels. Null for monochrome icons (they keep the neutral bar).
 */
internal fun iconAccent(icon: Bitmap): Int? {
    val sums = Array(12) { FloatArray(4) } // per 30° hue bucket: weight, r, g, b
    val hsv = FloatArray(3)
    for (y in 0 until icon.height step 2) for (x in 0 until icon.width step 2) {
        val c = icon.getPixel(x, y)
        if (Color.alpha(c) < 200) continue
        Color.colorToHSV(c, hsv)
        if (hsv[1] < 0.3f || hsv[2] < 0.25f) continue
        val bucket = (hsv[0] / 30f).toInt().coerceIn(0, 11)
        val wgt = hsv[1] * hsv[2]
        sums[bucket][0] += wgt
        sums[bucket][1] += Color.red(c) * wgt
        sums[bucket][2] += Color.green(c) * wgt
        sums[bucket][3] += Color.blue(c) * wgt
    }
    val best = sums.maxBy { it[0] }
    if (best[0] < 1.5f) return null
    return Color.rgb((best[1] / best[0]).toInt(), (best[2] / best[0]).toInt(), (best[3] / best[0]).toInt())
}

/** Dark title bar with a hint of the app's colour (stronger on the focused window), white text stays readable. */
internal fun captionBackground(accent: Int?, focused: Boolean): Int {
    if (accent == null) return CaptionBase
    val t = if (focused) 0.14f else 0.06f
    fun mix(a: Int, b: Int) = (a + (b - a) * t).toInt()
    return Color.rgb(
        mix(Color.red(CaptionBase), Color.red(accent)),
        mix(Color.green(CaptionBase), Color.green(accent)),
        mix(Color.blue(CaptionBase), Color.blue(accent)),
    )
}

/** The Windows 11 title bar itself: icon, title and the three caption buttons. Plain View: light and fast. */
@SuppressLint("ViewConstructor")
class Win11CaptionView(context: Context) : View(context) {
    interface Listener {
        fun onMinimize()
        fun onMaximize()
        fun onClose()
        fun onInteraction()
        fun onDrag(fromX: Float, fromY: Float, toX: Float, toY: Float)
    }

    private val d = resources.displayMetrics.density
    private val buttonWidth = 46 * d
    private var title = ""
    private var icon: Bitmap? = null
    private var maximized = false
    private var focused = true
    private var listener: Listener? = null
    private var hoverButton = -1
    private var pressedButton = -1

    private val bg = Paint().apply { color = CaptionBase }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 1f * d
    }
    private val hoverPaint = Paint().apply { color = Color.argb(0x26, 0xFF, 0xFF, 0xFF) }
    private val closeHover = Paint().apply { color = Color.rgb(0xC4, 0x2B, 0x1C) }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12 * d
    }

    fun bind(title: String, icon: Bitmap?, accent: Int?, maximized: Boolean, focused: Boolean, listener: Listener) {
        this.title = title
        this.icon = icon
        bg.color = captionBackground(accent, focused)
        this.maximized = maximized
        this.focused = focused
        this.listener = listener
        contentDescription = title
        invalidate()
    }

    /** 0 = minimize, 1 = maximize/restore, 2 = close, -1 = title area. */
    private fun buttonAt(x: Float): Int {
        val fromRight = width - x
        if (fromRight < 0) return -1
        val index = (fromRight / buttonWidth).toInt()
        return when (index) { 0 -> 2; 1 -> 1; 2 -> 0; else -> -1 }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, bg)
        var x = 10 * d
        icon?.let {
            canvas.drawBitmap(it, x, (h - it.height) / 2f, null)
            x += it.width + 8 * d
        }
        text.alpha = if (focused) 255 else 150
        val available = (w - x - 3 * buttonWidth - 8 * d).coerceAtLeast(0f)
        val shown = TextUtils.ellipsize(title, text, available, TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, x, h / 2f - (text.descent() + text.ascent()) / 2f, text)

        for (i in 0..2) {
            val left = w - (3 - i) * buttonWidth
            val rect = RectF(left, 0f, left + buttonWidth, h)
            val active = hoverButton == i || pressedButton == i
            if (active) canvas.drawRect(rect, if (i == 2) closeHover else hoverPaint)
            glyph.alpha = if (focused || active) 255 else 160
            val cx = rect.centerX()
            val cy = rect.centerY()
            val s = 5 * d
            when (i) {
                0 -> canvas.drawLine(cx - s, cy, cx + s, cy, glyph)
                1 -> if (maximized) {
                    canvas.drawRect(cx - s, cy - s + 2 * d, cx + s - 2 * d, cy + s, glyph)
                    canvas.drawLine(cx - s + 2 * d, cy - s, cx + s, cy - s, glyph)
                    canvas.drawLine(cx + s, cy - s, cx + s, cy + s - 2 * d, glyph)
                } else canvas.drawRect(cx - s, cy - s, cx + s, cy + s, glyph)
                2 -> {
                    canvas.drawLine(cx - s, cy - s, cx + s, cy + s, glyph)
                    canvas.drawLine(cx - s, cy + s, cx + s, cy - s, glyph)
                }
            }
        }
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        hoverButton = if (event.actionMasked == MotionEvent.ACTION_HOVER_EXIT) -1 else buttonAt(event.x)
        isHovered = event.actionMasked != MotionEvent.ACTION_HOVER_EXIT
        listener?.onInteraction()
        invalidate()
        return true
    }

    private var downX = 0f
    private var downY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var dragging = false
    private var lastTap = 0L

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y
                downRawX = event.rawX; downRawY = event.rawY
                dragging = false
                pressedButton = buttonAt(event.x)
                isPressed = true
                listener?.onInteraction()
            }
            MotionEvent.ACTION_MOVE -> {
                if (pressedButton == -1 && (abs(event.x - downX) > slop || abs(event.y - downY) > slop)) dragging = true
            }
            MotionEvent.ACTION_UP -> {
                isPressed = false
                val button = buttonAt(event.x)
                when {
                    dragging -> listener?.onDrag(downRawX, downRawY, event.rawX, event.rawY)
                    button != -1 && button == pressedButton -> when (button) {
                        0 -> listener?.onMinimize()
                        1 -> listener?.onMaximize()
                        2 -> listener?.onClose()
                    }
                    button == -1 -> {
                        // Double-tap the title bar = maximize / restore, like Windows
                        val now = System.currentTimeMillis()
                        if (now - lastTap < ViewConfiguration.getDoubleTapTimeout()) listener?.onMaximize()
                        lastTap = now
                    }
                }
                pressedButton = -1
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> { isPressed = false; pressedButton = -1; dragging = false }
        }
        invalidate()
        return true
    }
}

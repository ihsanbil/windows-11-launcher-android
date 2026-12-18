package com.bilhaqtech.win11launcher

import android.app.ActivityOptions
import android.app.Presentation
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

/** A monitor on HDMI / USB-C (or a wireless display) that apps can draw on. */
data class ExternalDisplay(val id: Int, val name: String)

/**
 * The second screen: Windows' "Extend these displays". Windows moved there fill it, the tablet can
 * act as its touchpad, and apps can be started on it.
 */
object SecondScreen {
    private val _display = MutableStateFlow<ExternalDisplay?>(null)
    val display: StateFlow<ExternalDisplay?> = _display

    /** The tablet is a touchpad for the second screen. */
    var touchpad by mutableStateOf(false)

    /** Where the pointer is on the second screen, in its pixels. */
    var cursor by mutableStateOf(Offset.Zero)

    /** What the second screen shows; touchpad taps are sent here. */
    internal var surface: View? = null

    private var watched: DisplayManager? = null

    fun start(context: Context) {
        val manager = context.getSystemService(DisplayManager::class.java) ?: return
        fun pick() {
            val d = manager.displays.firstOrNull {
                it.displayId != Display.DEFAULT_DISPLAY && it.flags and Display.FLAG_PRESENTATION != 0 && it.state != Display.STATE_OFF
            }
            _display.value = d?.let { ExternalDisplay(it.displayId, it.name) }
            if (d == null) touchpad = false
        }
        pick()
        if (watched !== manager) {
            watched = manager
            manager.registerDisplayListener(object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = pick()
                override fun onDisplayRemoved(displayId: Int) = pick()
                override fun onDisplayChanged(displayId: Int) = pick()
            }, Handler(Looper.getMainLooper()))
        }
    }

    /** Options that start an activity on the second screen, or null without one. */
    fun launchOptions(): Bundle? {
        val d = _display.value ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return ActivityOptions.makeBasic().setLaunchDisplayId(d.id).toBundle()
    }

    /** Opens [app] on the second screen; false when the device does not allow it. */
    fun open(context: Context, app: InstalledApp): Boolean {
        val options = launchOptions() ?: return false
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        return runCatching { context.startActivity(intent, options) }.isSuccess
    }
}

/**
 * Turns touchpad gestures into touches on the second screen: one finger moves the pointer, a tap
 * clicks, two fingers drag (scroll) where the pointer is.
 */
class TouchpadInput(private val send: (action: Int, x: Float, y: Float) -> Unit) {
    var speed = 1.8f
    private var dragging = false

    fun move(cursor: Offset, dx: Float, dy: Float, bounds: IntSize): Offset = Offset(
        (cursor.x + dx * speed).coerceIn(0f, (bounds.width - 1).coerceAtLeast(0).toFloat()),
        (cursor.y + dy * speed).coerceIn(0f, (bounds.height - 1).coerceAtLeast(0).toFloat()),
    )

    fun click(at: Offset) {
        send(MotionEvent.ACTION_DOWN, at.x, at.y)
        send(MotionEvent.ACTION_UP, at.x, at.y)
    }

    /** Two-finger drag: the content under the pointer follows the fingers. */
    fun scroll(at: Offset, dx: Float, dy: Float) {
        if (!dragging) {
            dragging = true
            scrollAt = at
            send(MotionEvent.ACTION_DOWN, at.x, at.y)
        }
        scrollAt = Offset(scrollAt.x + dx * speed, scrollAt.y + dy * speed)
        send(MotionEvent.ACTION_MOVE, scrollAt.x, scrollAt.y)
    }

    fun endScroll() {
        if (!dragging) return
        dragging = false
        send(MotionEvent.ACTION_UP, scrollAt.x, scrollAt.y)
    }

    private var scrollAt = Offset.Zero
}

/** Sends a synthetic touch to the second screen's view, as if it had been touched there. */
private class ViewTouches {
    private var downTime = 0L
    fun send(action: Int, x: Float, y: Float) {
        val view = SecondScreen.surface ?: return
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val event = MotionEvent.obtain(downTime, now, action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        view.dispatchTouchEvent(event)
        event.recycle()
    }
}

private tailrec fun Context.activity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/**
 * Shows [content] on [display] for as long as it is in the composition. It is part of the launcher's
 * composition, so language, accent and the rest carry over.
 */
@Composable
fun SecondScreenHost(display: ExternalDisplay, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val parent = rememberCompositionContext()
    val latest by rememberUpdatedState(content)
    DisposableEffect(display.id) {
        val activity = context.activity()
        val target = context.getSystemService(DisplayManager::class.java)?.getDisplay(display.id)
        if (activity == null || target == null) return@DisposableEffect onDispose {}
        val presentation = Presentation(activity, target)
        val view = ComposeView(presentation.context).apply {
            setViewTreeLifecycleOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setParentCompositionContext(parent)
            setContent { latest() }
        }
        presentation.setContentView(view)
        // The display can go away between the check and now
        val shown = runCatching { presentation.show() }.isSuccess
        if (shown) SecondScreen.surface = view
        onDispose {
            if (SecondScreen.surface === view) SecondScreen.surface = null
            runCatching { presentation.dismiss() }
        }
    }
}

class SecondScreenStrings(val empty: String, val openThere: String, val notAllowed: String, val touchpad: String, val touchpadHint: String, val exit: String, val moveScreen: String)

private val EnglishSecond = SecondScreenStrings(
    openThere = "Open on the second screen",
    notAllowed = "This device does not let apps open on the second screen.",
    empty = "Second screen. Move a window here with the screen button in its title bar.",
    touchpad = "Touchpad",
    touchpadHint = "One finger moves the pointer, tap to click, two fingers scroll.",
    exit = "Done",
    moveScreen = "Move to the other screen",
)
private val IndonesianSecond = SecondScreenStrings(
    openThere = "Buka di layar kedua",
    notAllowed = "Perangkat ini tidak mengizinkan aplikasi dibuka di layar kedua.",
    empty = "Layar kedua. Pindahkan jendela ke sini dengan tombol layar di bilah judulnya.",
    touchpad = "Touchpad",
    touchpadHint = "Satu jari menggerakkan penunjuk, ketuk untuk klik, dua jari untuk menggulir.",
    exit = "Selesai",
    moveScreen = "Pindahkan ke layar lain",
)

@Composable
fun secondScreenStrings() = if (LocalStrings.current === IndonesianStrings) IndonesianSecond else EnglishSecond

/**
 * The second screen's desktop: wallpaper, the windows moved there (the last one on top), a slim
 * taskbar to switch between them, and the touchpad pointer.
 */
@Composable
fun SecondScreenDesktop(
    theme: WallpaperTheme,
    windows: List<OpenWindow>,
    onFront: (OpenWindow) -> Unit,
    window: @Composable (OpenWindow) -> Unit,
) {
    val s = secondScreenStrings()
    val strings = LocalStrings.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { size = it }
            .testTag("second_screen"),
    ) {
        DesktopWallpaper(theme)
        if (windows.isEmpty()) {
            Text(
                s.empty, color = Color(0xCCFFFFFF), fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000)).padding(16.dp),
            )
        }
        windows.lastOrNull()?.let { top -> window(top) }
        // Taskbar of this screen
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(TaskbarHeight)
                .background(Color(0xE61C2233).tone).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            windows.forEach { w ->
                val front = w === windows.last()
                Row(
                    Modifier.widthIn(max = 200.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (front) Color(0x22FFFFFF) else Color.Transparent)
                        .clickable { onFront(w) }.testTag("second_task_${w.id}")
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WindowTypeIcon(w.type, true, 16.dp)
                    Text(windowTitle(w, strings), color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.weight(1f))
            SecondScreenClock()
        }
        if (SecondScreen.touchpad) Pointer(SecondScreen.cursor)
    }
    // A fresh touchpad starts in the middle of the screen
    LaunchedEffect(size) {
        if (size != IntSize.Zero && SecondScreen.cursor == Offset.Zero) {
            SecondScreen.cursor = Offset(size.width / 2f, size.height / 2f)
        }
        secondScreenSize = size
    }
}

/** The second screen's size in pixels, for the touchpad. */
private var secondScreenSize by mutableStateOf(IntSize.Zero)

@Composable
private fun SecondScreenClock() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); now = Date() } }
    val format = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    Text(format.format(now), color = Color.White, fontSize = 12.sp)
}

/** The arrow pointer, like Windows'. */
@Composable
private fun Pointer(at: Offset) {
    Canvas(Modifier.fillMaxSize()) {
        val u = 1.dp.toPx()
        val p = Path().apply {
            moveTo(at.x, at.y)
            lineTo(at.x, at.y + 18 * u)
            lineTo(at.x + 4.5f * u, at.y + 13.5f * u)
            lineTo(at.x + 8 * u, at.y + 20.5f * u)
            lineTo(at.x + 10.5f * u, at.y + 19.5f * u)
            lineTo(at.x + 7 * u, at.y + 12.5f * u)
            lineTo(at.x + 13 * u, at.y + 12.5f * u)
            close()
        }
        drawPath(p, Color.White)
        drawPath(p, Color.Black, style = Stroke(1.2f * u))
    }
}

/** The tablet as a touchpad for the second screen. */
@Composable
fun TouchpadOverlay(onExit: () -> Unit) {
    val s = secondScreenStrings()
    val touches = remember { ViewTouches() }
    val input = remember { TouchpadInput(touches::send) }
    Box(
        Modifier.fillMaxSize().background(Color(0xF00E1320).tone).testTag("touchpad")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var moved = 0f
                    var fingers = 1
                    val start = down.uptimeMillis
                    var last = start
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        fingers = maxOf(fingers, pressed.size)
                        val delta = pressed.fold(Offset.Zero) { acc, c -> acc + c.positionChange() } / pressed.size.toFloat()
                        moved += abs(delta.x) + abs(delta.y)
                        last = event.changes.first().uptimeMillis
                        if (pressed.size >= 2) {
                            input.scroll(SecondScreen.cursor, delta.x, delta.y)
                        } else if (fingers == 1) {
                            SecondScreen.cursor = input.move(SecondScreen.cursor, delta.x, delta.y, secondScreenSize)
                        }
                        event.changes.forEach { it.consume() }
                    }
                    input.endScroll()
                    if (fingers == 1 && moved < 12f && last - start < 300) input.click(SecondScreen.cursor)
                }
            },
    ) {
        Column(Modifier.align(Alignment.TopCenter).padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.TouchApp, null, tint = Appearance.accent, modifier = Modifier.size(36.dp))
            Text(s.touchpad, color = Color.White, fontSize = 18.sp)
            Text(s.touchpadHint, color = Color(0xFF8FA0B2).tone, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(24.dp).clip(RoundedCornerShape(6.dp))
                .background(Color(0x33FFFFFF)).clickable(onClick = onExit).testTag("touchpad_exit")
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(s.exit, color = Color.White, fontSize = 13.sp)
        }
    }
}

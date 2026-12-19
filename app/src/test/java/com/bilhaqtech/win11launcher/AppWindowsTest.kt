package com.bilhaqtech.win11launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class AppWindowsTest {

  @After fun clear() {
    AppWindows.running.value.forEach { AppWindows.markClosed(it) }
  }

  @Test
  fun cascade_keeps_windows_on_screen_above_taskbar() {
    val step = 48
    val first = WindowMode.cascadeBounds(2000, 1200, 72, index = 0, step = step)
    val second = WindowMode.cascadeBounds(2000, 1200, 72, index = 1, step = step)
    assertEquals(1200, first.width())
    assertEquals(first.left + step, second.left)
    assertEquals(first.top + step, second.top)
    for (i in 0 until 40) {
      val r = WindowMode.cascadeBounds(2000, 1200, 72, index = i, step = step)
      assertTrue("window $i: $r", r.left >= 0 && r.top >= 0 && r.right <= 2000 && r.bottom <= 1200 - 72)
    }
  }

  @Test
  fun recognises_android_caption_buttons() {
    assertTrue(SystemCaptionButton.CLOSE.matches("com.android.systemui:id/close_window", null))
    assertTrue(SystemCaptionButton.MAXIMIZE.matches("android:id/maximize_window", null))
    assertTrue(SystemCaptionButton.MAXIMIZE.matches(null, "Maximize"))
    assertTrue(SystemCaptionButton.CLOSE.matches(null, "Tutup"))
    assertFalse(SystemCaptionButton.CLOSE.matches("com.app:id/closed_captions", "Closed captions"))
    assertFalse(SystemCaptionButton.MINIMIZE.matches(null, "Close"))
  }

  @Test
  fun running_apps_stay_until_closed() {
    val w = AppWindowInfo(1, "com.fake.youtube", "YouTube", Rect(100, 100, 900, 700), focused = true, fullscreen = false)
    AppWindows.update(listOf(w))
    AppWindows.update(emptyList()) // minimized: off screen but still running
    assertEquals(listOf("com.fake.youtube"), AppWindows.running.value)
    AppWindows.markClosed("com.fake.youtube")
    assertTrue(AppWindows.running.value.isEmpty())
    assertTrue(AppWindows.isFullscreen(Rect(0, 0, 2000, 1200), 2000, 1200))
    assertFalse(AppWindows.isFullscreen(Rect(400, 100, 1600, 900), 2000, 1200))
  }

  /** Stand-in for a real app icon: red rounded square with a white play triangle. */
  private fun fakeIcon(size: Int, color: Int): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    c.drawRoundRect(0f, size * 0.15f, size.toFloat(), size * 0.85f, size * 0.2f, size * 0.2f, p)
    p.color = android.graphics.Color.WHITE
    c.drawPath(android.graphics.Path().apply {
      moveTo(size * 0.4f, size * 0.33f); lineTo(size * 0.68f, size * 0.5f); lineTo(size * 0.4f, size * 0.67f); close()
    }, p)
    return bmp
  }

  @Test
  fun icon_colour_tints_the_title_bar() {
    val red = iconAccent(fakeIcon(48, android.graphics.Color.rgb(0xFF, 0x00, 0x33)))!!
    assertTrue(android.graphics.Color.red(red) > 200 && android.graphics.Color.green(red) < 60)
    val mono = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
    assertEquals(null, iconAccent(mono))
    val bg = captionBackground(red, focused = true)
    // Stays dark enough for white text
    assertTrue(androidx.core.graphics.ColorUtils.calculateLuminance(bg) < 0.12)
  }

  private fun captionView(maximized: Boolean, calls: MutableList<String>): Win11CaptionView {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val view = Win11CaptionView(context)
    val d = context.resources.displayMetrics.density
    val accent = android.graphics.Color.rgb(0xFF, 0x00, 0x33)
    view.bind("YouTube", fakeIcon((16 * d).toInt(), accent), iconAccent(fakeIcon(48, accent)), maximized, true, object : Win11CaptionView.Listener {
      override fun onMinimize() { calls += "min" }
      override fun onMaximize() { calls += "max" }
      override fun onClose() { calls += "close" }
      override fun onInteraction() = Unit
      override fun onDrag(fromX: Float, fromY: Float, toX: Float, toY: Float) { calls += "drag" }
    })
    view.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(48, View.MeasureSpec.EXACTLY))
    view.layout(0, 0, 1200, 48)
    return view
  }

  private fun tap(view: View, x: Float) {
    val t = SystemClock.uptimeMillis()
    view.onTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, 20f, 0))
    view.onTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, x, 20f, 0))
  }

  @Test
  fun caption_buttons_and_rendering() {
    val calls = mutableListOf<String>()
    val view = captionView(maximized = false, calls)
    val button = 46 * view.resources.displayMetrics.density
    tap(view, 1200 - button / 2) // close
    tap(view, 1200 - button * 1.5f) // maximize
    tap(view, 1200 - button * 2.5f) // minimize
    assertEquals(listOf("close", "max", "min"), calls)

    for (max in listOf(false, true)) {
      val v = captionView(max, mutableListOf())
      val bmp = Bitmap.createBitmap(1200, 48, Bitmap.Config.ARGB_8888)
      v.draw(Canvas(bmp))
      File("build/screenshots").mkdirs()
      File("build/screenshots/caption_${if (max) "maximized" else "window"}.png").outputStream().use {
        bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
      }
    }
  }

  @Test
  fun two_pane_app_gets_one_title_bar_across_both_panes() {
    // Settings on a tablet: the list and the page are separate windows side by side
    val detail = AppWindowInfo(7, "com.android.settings", "Settings", Rect(698, 0, 1920, 1130), focused = true, fullscreen = false)
    val list = AppWindowInfo(5, "com.android.settings", "Settings", Rect(0, 0, 698, 1130), focused = false, fullscreen = false)
    val other = AppWindowInfo(9, "com.example.notes", "Notes", Rect(100, 100, 600, 600), focused = false, fullscreen = false)
    val merged = mergeAppPanes(listOf(detail, list, other), 1920, 1200)
    assertEquals(2, merged.size)
    val settings = merged.first()
    assertEquals(Rect(0, 0, 1920, 1130), settings.bounds)
    assertEquals(5, settings.windowId)
    assertTrue(settings.focused)
    assertTrue(settings.fullscreen)
    assertEquals(other, merged[1])
  }

  private fun win(id: Int, pkg: String, bounds: Rect, focused: Boolean = false, parent: Boolean = false) =
    WindowCandidate(AppWindowInfo(id, pkg, pkg, bounds, focused, AppWindows.isFullscreen(bounds, 2000, 1200)), parent)

  @Test
  fun popups_and_hidden_full_screen_apps_get_no_title_bar() {
    val full = Rect(0, 0, 2000, 1200)
    // Claude full screen behind the desktop (Portal playing a video): no bar, no top-edge trigger
    val desktop = win(1, "", full)
    val claude = win(2, "com.anthropic.claude", full)
    assertEquals(emptyList<AppWindowInfo>(), captionedWindows(listOf(desktop, claude), emptySet()))
    // Claude full screen in front: its bar (shown from the top edge)
    assertEquals(listOf(3), captionedWindows(listOf(win(3, "com.anthropic.claude", full, focused = true)), setOf("com.anthropic.claude")).map { it.windowId })
    // Claude's attach menu over Claude full screen: a popup, no bar of its own
    val menu = win(4, "com.anthropic.claude", Rect(730, 630, 1060, 1050))
    val claudeFront = win(5, "com.anthropic.claude", full, focused = true)
    assertEquals(listOf(5), captionedWindows(listOf(menu, claudeFront), setOf("com.anthropic.claude")).map { it.windowId })
    // A child window, and a dialog inside its freeform app window
    val app = win(6, "com.example.notes", Rect(100, 100, 1100, 900), focused = true)
    val dialog = win(7, "com.example.notes", Rect(300, 300, 800, 600))
    val dropdown = win(8, "com.example.mail", Rect(1200, 200, 1500, 500), parent = true)
    val mail = win(9, "com.example.mail", Rect(1150, 100, 1900, 1000))
    assertEquals(listOf(6, 9), captionedWindows(listOf(dialog, dropdown, app, mail, desktop), emptySet()).map { it.windowId })
  }

  @Test
  fun an_app_keeps_its_own_bar_while_its_menu_or_dialog_is_open() {
    val full = Rect(0, 0, 2000, 1200)
    val claudeWindow = win(10, "com.anthropic.claude", Rect(200, 120, 1400, 1000), focused = true)
    val before = captionedWindows(listOf(claudeWindow, win(1, "", full)), emptySet())
    assertEquals(listOf(10), before.map { it.windowId })

    // The attach menu opens: Android now reports only the menu (a Compose popup), not Claude under it
    val menu = win(11, "com.anthropic.claude", Rect(260, 640, 700, 980), focused = true, parent = true)
    val during = captionedWindows(listOf(menu, win(1, "", full)), emptySet(), previous = before)
    assertEquals(listOf(10), during.map { it.windowId })
    assertEquals(Rect(200, 120, 1400, 1000), during.single().bounds)

    // A dialog or sheet (a new window inside the app's last one) does the same
    val sheet = win(12, "com.anthropic.claude", Rect(200, 600, 1400, 1000), focused = true)
    assertEquals(listOf(10), captionedWindows(listOf(sheet, win(1, "", full)), emptySet(), previous = during).map { it.windowId })

    // Any app: an old-style dropdown (Spinner) hanging below the window, not marked as a popup
    val mail = win(30, "com.example.mail", Rect(300, 200, 1300, 900), focused = true)
    val mailBefore = captionedWindows(listOf(mail), emptySet())
    val spinner = win(31, "com.example.mail", Rect(900, 700, 1250, 1150), focused = true)
    assertEquals(listOf(30), captionedWindows(listOf(spinner, win(1, "", full)), emptySet(), previous = mailBefore).map { it.windowId })
    // A new window of the same size (next screen of the app) gets the bar itself
    val next = win(32, "com.example.mail", Rect(300, 200, 1300, 900), focused = true)
    assertEquals(listOf(32), captionedWindows(listOf(next), emptySet(), previous = mailBefore).map { it.windowId })

    // Over Claude full screen, its menu keeps Claude's hidden full-screen bar instead of getting one
    val claudeFull = captionedWindows(listOf(win(20, "com.anthropic.claude", full, focused = true)), emptySet())
    val overFull = captionedWindows(listOf(menu), emptySet(), previous = claudeFull)
    assertEquals(listOf(20), overFull.map { it.windowId })
    assertTrue(overFull.single().fullscreen)

    // The same window made smaller by the user follows its new size
    val smaller = win(10, "com.anthropic.claude", Rect(200, 120, 900, 700), focused = true)
    assertEquals(Rect(200, 120, 900, 700), captionedWindows(listOf(smaller), emptySet(), previous = before).single().bounds)
    // Once the app has no window left, its bar goes
    assertEquals(emptyList<Int>(), captionedWindows(listOf(win(1, "", full)), emptySet(), previous = before).map { it.windowId })

    assertTrue(isPopupRoot("android.view.ViewGroup"))
    assertTrue(isPopupRoot("android.widget.PopupWindow\$PopupDecorView"))
    assertFalse(isPopupRoot("android.widget.FrameLayout"))
    assertFalse(isPopupRoot(null))
  }

  @Test
  fun two_panes_of_one_app_keep_one_steady_bar() {
    val full = Rect(0, 0, 2000, 1200)
    val list = win(40, "com.android.settings", Rect(0, 60, 700, 1160), focused = true)
    val detail = win(41, "com.android.settings", Rect(700, 60, 2000, 1160))
    var previous = emptyList<AppWindowInfo>()
    repeat(4) {
      val shown = mergeAppPanes(captionedWindows(listOf(detail, list, win(1, "", full)), emptySet(), previous = previous), 2000, 1200)
      assertEquals(1, shown.size)
      assertEquals(Rect(0, 60, 2000, 1160), shown.single().bounds)
      previous = shown
    }
  }

  @Test
  fun android_task_list_drops_windows_of_apps_it_no_longer_shows() {
    val dump = """
      * Task{a1b2c3 #12 type=home I=com.bilhaqtech.win11launcher/.MainActivity U=0 visible=true visibleRequested=true mode=fullscreen translucent=false sz=1}
        * Hist  #0: ActivityRecord{9f8e7d u0 com.bilhaqtech.win11launcher/.MainActivity t12}
      * Task{d4e5f6 #45 type=standard A=10234:com.anthropic.claude U=0 visible=false visibleRequested=false mode=fullscreen translucent=false sz=1}
        * Hist  #0: ActivityRecord{1a2b3c u0 com.anthropic.claude/.MainActivity t45}
      * Task{0badf0 #46 type=standard A=10301:com.example.notes U=0 visible=true visibleRequested=true mode=freeform translucent=false sz=1}
        mResumedActivity: ActivityRecord{4d5e6f u0 com.example.notes/.Editor t46 f}
    """.trimIndent()
    val tasks = parseTaskSnapshot(dump)!!
    assertEquals(setOf("com.bilhaqtech.win11launcher", "com.example.notes"), tasks.visible)
    assertEquals(setOf("com.anthropic.claude"), tasks.hidden)
    assertEquals(null, parseTaskSnapshot("no tasks here"))

    // Claude went behind the desktop but its window lingers on top of the list: no bar, and it hides nothing
    val full = Rect(0, 0, 2000, 1200)
    val stale = win(2, "com.anthropic.claude", full, focused = true)
    val notes = win(3, "com.example.notes", Rect(100, 100, 900, 800))
    val list = listOf(stale, notes, win(1, "", full))
    assertEquals(listOf(2), captionedWindows(list, setOf("com.anthropic.claude")).map { it.windowId })
    assertEquals(listOf(3), captionedWindows(list, setOf("com.anthropic.claude"), tasks).map { it.windowId })
  }

  @Test
  fun taskbar_over_full_screen_apps_lists_pins_then_running_apps() {
    val entries = overlayTaskbarEntries(
      listOf("com.example.mail/.Main", "com.example.music/.Player", "bad", "com.example.mail/.Other"),
      listOf("com.example.chat", "com.example.mail", "com.example.chat"),
      focusedPackage = "com.example.chat",
    )
    assertEquals(listOf("com.example.mail", "com.example.music", "com.example.chat"), entries.map { it.packageName })
    assertEquals(listOf(true, false, true), entries.map { it.running })
    assertEquals(listOf(false, false, true), entries.map { it.active })
    assertEquals(".Main", entries[0].activity)

    val full = AppWindowInfo(1, "com.example.chat", "Chat", Rect(0, 0, 2000, 1200), focused = true, fullscreen = true)
    val window = AppWindowInfo(2, "com.example.notes", "Notes", Rect(100, 100, 600, 600), focused = true, fullscreen = false)
    assertTrue(wantsOverlayTaskbar(listOf(full)))
    assertFalse(wantsOverlayTaskbar(listOf(window)))
    assertFalse(wantsOverlayTaskbar(emptyList()))
  }

  @Test
  fun overlay_taskbar_buttons_report_what_was_tapped() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val actions = mutableListOf<OverlayTaskbarView.Action>()
    val view = OverlayTaskbarView(context) { actions += it }
    val entry = OverlayTaskbarEntry("com.example.chat", null, running = true, active = true)
    view.refresh(listOf(entry), 0xFF4CC2FF.toInt())
    view.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(72, View.MeasureSpec.EXACTLY))
    view.layout(0, 0, 2000, 72)
    view.draw(Canvas(Bitmap.createBitmap(2000, 72, Bitmap.Config.ARGB_8888)))

    val slot = 44 * context.resources.displayMetrics.density
    val first = (2000 - 4 * slot) / 2
    fun tap(i: Int) {
      val x = first + slot * i + slot / 2
      val t = SystemClock.uptimeMillis()
      view.onTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, 36f, 0))
      view.onTouchEvent(MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, x, 36f, 0))
    }
    tap(0); tap(1); tap(2); tap(3)
    val taps = actions.filterNot { it == OverlayTaskbarView.Action.Interaction }
    assertEquals(
      listOf(OverlayTaskbarView.Action.Start, OverlayTaskbarView.Action.Search, OverlayTaskbarView.Action.TaskView, OverlayTaskbarView.Action.App(entry)),
      taps,
    )
    view.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_OUTSIDE, 10f, 500f, 0))
    assertEquals(OverlayTaskbarView.Action.Outside, actions.last())
  }

  @Test
  fun menu_over_an_unreadable_full_screen_app_gets_no_title_bar() {
    val menu = win(4, "com.example.chat", Rect(700, 600, 1100, 1100), focused = true)
    val app = WindowCandidate(AppWindowInfo(3, UNREADABLE_PACKAGE, "", Rect(0, 0, 2000, 1200), focused = false, fullscreen = true), false)
    assertEquals(emptyList<Int>(), captionedWindows(listOf(menu, app), emptySet()).map { it.windowId })

    // Over the desktop (our own window) a floating app keeps its title bar
    val desktop = WindowCandidate(AppWindowInfo(1, "", "", Rect(0, 0, 2000, 1200), focused = false, fullscreen = true), false)
    assertEquals(listOf(4), captionedWindows(listOf(menu, desktop), emptySet()).map { it.windowId })

    assertTrue(isPopupTitle("PopupWindow:8d1e2f"))
    assertTrue(isPopupTitle("Pop-Up Window"))
    assertFalse(isPopupTitle("Claude"))
    assertFalse(isPopupTitle(null))
  }

  @Test
  fun android_own_dialogs_get_no_title_bar() {
    // The package installer, permission requests and app pickers, from Google and from phone makers
    listOf(
      "com.google.android.packageinstaller", "com.android.packageinstaller", "com.transsion.packageinstaller",
      "com.google.android.permissioncontroller", "com.android.permissioncontroller",
      "android", "com.android.intentresolver",
    ).forEach { assertTrue(it, isSystemDialogPackage(it)) }
    // Ordinary apps, also ones whose name merely mentions an installer
    listOf("com.android.settings", "com.anthropic.claude", "com.example.packageinstallerpro", "com.android.chrome", null)
      .forEach { assertFalse(it.toString(), isSystemDialogPackage(it)) }
  }
}

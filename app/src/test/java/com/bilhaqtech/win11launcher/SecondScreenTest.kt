package com.bilhaqtech.win11launcher

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Looper
import android.view.Display
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDisplayManager

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class SecondScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @After fun tearDown() {
        SecondScreen.touchpad = false
        SecondScreen.cursor = Offset.Zero
        SecondScreen.surface = null
    }

    private fun plugMonitor(): Int {
        val id = ShadowDisplayManager.addDisplay("w960dp-h540dp")
        // An HDMI monitor is a display for presentations
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(id)
        shadowOf(display).setFlags(Display.FLAG_PRESENTATION)
        shadowOf(Looper.getMainLooper()).idle()
        return id
    }

    @Test fun finds_the_monitor_and_notices_when_it_goes() {
        SecondScreen.start(context)
        assertNull(SecondScreen.display.value)
        // A display that is not for presentations (a virtual one, say) is not a monitor
        ShadowDisplayManager.addDisplay("w400dp-h300dp")
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(SecondScreen.display.value)
        val id = plugMonitor()
        assertEquals(id, SecondScreen.display.value?.id)
        assertNotNull(SecondScreen.launchOptions())
        SecondScreen.touchpad = true
        ShadowDisplayManager.removeDisplay(id)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(SecondScreen.display.value)
        assertEquals(false, SecondScreen.touchpad)
    }

    @Test fun touchpad_moves_clicks_and_scrolls() {
        val sent = mutableListOf<Triple<Int, Float, Float>>()
        val input = TouchpadInput { a, x, y -> sent += Triple(a, x, y) }
        val bounds = IntSize(1920, 1080)
        assertEquals(Offset(118f, 100f), input.move(Offset(100f, 100f), 10f, 0f, bounds))
        // The pointer stays on the screen
        assertEquals(Offset(1919f, 0f), input.move(Offset(1900f, 10f), 100f, -100f, bounds))

        input.click(Offset(50f, 60f))
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), sent.map { it.first })
        assertEquals(50f, sent[0].second)

        sent.clear()
        input.scroll(Offset(500f, 500f), 0f, -10f)
        input.scroll(Offset(500f, 500f), 0f, -10f)
        input.endScroll()
        input.endScroll()
        assertEquals(
            listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP),
            sent.map { it.first },
        )
        assertEquals(500f, sent[0].third)
        assertEquals(464f, sent.last().third)
    }

    @Test fun windows_go_to_the_monitor_and_the_tablet_drives_it() {
        val id = plugMonitor()
        SecondScreen.start(context)
        val display = SecondScreen.display.value!!
        assertEquals(id, display.id)
        val notepad = OpenWindow("n1", "Notes", WindowType.NOTEPAD)
        val calc = OpenWindow("c1", "Calculator", WindowType.CALCULATOR)
        var windows by mutableStateOf(listOf(notepad, calc))
        compose.setContent {
            Win11Theme {
                SecondScreenHost(display) {
                    SecondScreenDesktop(WallpaperTheme.BLOOM_DARK, windows, onFront = { w -> windows = windows - w + w }) { w ->
                        Box(Modifier.fillMaxSize().testTag("shown_${w.id}")) { Text(w.title) }
                    }
                }
                if (SecondScreen.touchpad) TouchpadOverlay { SecondScreen.touchpad = false }
            }
        }
        compose.waitForIdle()
        // The host put its own view on the monitor
        assertNotNull(SecondScreen.surface)

        // Taps from the touchpad reach the monitor's view
        val got = mutableListOf<Int>()
        SecondScreen.surface = object : View(context) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean { got += event.actionMasked; return true }
        }
        SecondScreen.touchpad = true
        compose.onNodeWithTag("touchpad").assertIsDisplayed()
        compose.onNodeWithTag("touchpad").performTouchInput { click(center) }
        compose.waitForIdle()
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), got)
        compose.onNodeWithTag("touchpad_exit").performClick()
        compose.waitForIdle()
        assertEquals(false, SecondScreen.touchpad)
        // The monitor's own taskbar brings a window to the front
        compose.onNodeWithTag("shown_c1").assertIsDisplayed()
        compose.onNodeWithTag("second_task_n1").performClick()
        compose.waitForIdle()
        assertEquals("n1", windows.last().id)
        compose.onNodeWithText("Touchpad").assertDoesNotExist()
    }
}

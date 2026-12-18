package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Mac-style desktop: menu bar, Dock, Launchpad, Search, Control Center and windows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class MacStyleTest {
  @get:Rule val compose = createComposeRule()
  private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

  @Before fun mac() = DesktopStyle.set(context, true)
  @After fun windows() = DesktopStyle.set(context, false)

  @Test fun the_style_is_remembered() {
    DesktopStyle.set(context, false)
    DesktopStyle.load(context)
    assertFalse(DesktopStyle.mac)
    DesktopStyle.set(context, true)
    DesktopStyle.load(context)
    assertTrue(DesktopStyle.mac)
    assertEquals(MenuBarHeight, TopBarHeight)
    assertEquals(DockReserve, TaskbarHeight)
  }

  @Test fun dock_keeps_built_ins_pins_running_apps_and_other_windows() {
    val pinned = InstalledApp("a.pinned", "Main", "Pinned", null)
    val running = InstalledApp("b.running", "Main", "Running", null)
    val windows = listOf(
      OpenWindow(id = "THIS_PC", type = WindowType.THIS_PC, title = "Explorer"),
      OpenWindow(id = "CALCULATOR", type = WindowType.CALCULATOR, title = "Calculator"),
    )
    val items = dockItems(windows, listOf(pinned), listOf(pinned, running))
    assertEquals(DockBuiltIns.size + 3, items.size)
    assertTrue((items.first() as DockItem.BuiltIn).running)
    assertTrue(items.any { it is DockItem.App && it.app == pinned && it.pinned && it.running })
    assertTrue(items.any { it is DockItem.App && it.app == running && !it.pinned })
    assertTrue(items.last() is DockItem.Window)
  }

  @Test fun search_does_sums() {
    assertTrue(looksLikeMath("12*4"))
    assertFalse(looksLikeMath("Portal"))
    assertEquals("48", formatCalc(evaluateExpression("12*4")!!))
    assertEquals("2.5", formatCalc(evaluateExpression("5/2")!!))
  }

  @Test fun mac_desktop() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("mac_menu_bar").assertIsDisplayed()
    compose.onNodeWithTag("mac_dock").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_desktop.png")

    compose.onNodeWithTag("dock_this_pc").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_window.png")
    compose.onNodeWithTag("mac_close").assertIsDisplayed()

    compose.onNodeWithTag("mac_menu_system").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_menu.png")
    compose.onNodeWithTag("mac_settings").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_nav_personalization").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("style_mac").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_settings.png")

    repeat(2) {
      compose.onAllNodesWithTag("mac_close").onFirst().performClick()
      compose.waitForIdle()
    }
    compose.onNodeWithTag("dock_launchpad").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("launchpad").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_launchpad.png")
    compose.onNodeWithTag("dock_launchpad").performClick()

    compose.onNodeWithTag("mac_spotlight").performClick()
    compose.onNodeWithTag("spotlight_field").performTextInput("12*4")
    compose.waitForIdle()
    compose.onNodeWithTag("spotlight_calc").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_spotlight.png")
    compose.onNodeWithTag("mac_spotlight").performClick()

    compose.onNodeWithTag("mac_control_center").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_control_center.png")
    compose.onNodeWithTag("mac_clock").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_notifications.png")
  }

  @Test fun switching_back_to_windows() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("dock_settings").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_nav_personalization").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("style_windows").performClick()
    compose.waitForIdle()
    assertFalse(DesktopStyle.mac)
    compose.onNodeWithTag("taskbar_start_button").assertIsDisplayed()
  }

  @Test fun mac_lock_screen() {
    compose.setContent { Win11Theme { WindowsLockScreen(WallpaperTheme.DUNE, "Ihsan", onSignIn = {}) } }
    compose.onNodeWithTag("mac_lock_screen").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_lock.png")
  }
}

/** The same desktop on a phone held upright. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-port-xxhdpi", sdk = [36])
class MacPhoneTest {
  @get:Rule val compose = createComposeRule()
  private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

  @Before fun mac() = DesktopStyle.set(context, true)
  @After fun windows() = DesktopStyle.set(context, false)

  @Test fun mac_phone() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_phone_desktop.png")
    compose.onNodeWithTag("dock_launchpad").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_phone_launchpad.png")
    compose.onNodeWithTag("dock_launchpad").performClick()
    compose.onNodeWithTag("dock_browser").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_phone_window.png")
    compose.onNodeWithTag("mac_control_center").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/mac_phone_control.png")
  }
}

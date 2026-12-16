package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class AppPinMenuTest {
  @get:Rule val compose = createComposeRule()
  private val app = InstalledApp("com.example.maps", "com.example.maps.Main", "Maps", null)

  @Test fun app_menu_pins_to_start_taskbar_and_adds_to_desktop() {
    val calls = mutableListOf<String>()
    compose.setContent {
      Win11Theme {
        AppContextMenu(
          expanded = true, onDismiss = {}, app = app,
          isPinnedStart = true, isPinnedTaskbar = false,
          onTogglePinStart = { calls += "start" },
          onTogglePinTaskbar = { calls += "taskbar" },
          onAddToDesktop = { calls += "desktop" },
          onAppInfo = {}, onUninstall = {}
        )
      }
    }
    compose.onNodeWithTag("app_menu_pin_start").assertTextContains("Unpin from Start")
    compose.onNodeWithTag("app_menu_pin_taskbar").assertTextContains("Pin to taskbar")
    compose.onNodeWithTag("app_menu_pin_taskbar").performClick()
    compose.onNodeWithTag("app_menu_desktop").performClick()
    compose.onNodeWithTag("app_menu_pin_start").performClick()
    assertEquals(listOf("taskbar", "desktop", "start"), calls)
  }

  @Test fun desktop_icons_start_near_the_top_like_windows() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    val bounds = compose.onNodeWithTag("file_shortcut_this_pc").getUnclippedBoundsInRoot()
    assertTrue("top was ${bounds.top}", bounds.top < 12.dp)
    assertTrue("left was ${bounds.left}", bounds.left < 12.dp)
  }
}

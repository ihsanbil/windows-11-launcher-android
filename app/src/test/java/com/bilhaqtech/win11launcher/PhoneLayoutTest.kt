package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the desktop on an ordinary phone held upright (411x891 dp). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-port-xxhdpi", sdk = [36])
class PhoneLayoutTest {
  @get:Rule val compose = createComposeRule()

  @Test fun phone_screens() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_desktop.png")
    compose.onNodeWithTag("taskbar_start_button").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_start.png")
    compose.onNodeWithText("Settings").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_settings.png")
    compose.onNodeWithTag("settings_display").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_settings_display.png")
    compose.onNodeWithTag("taskbar_tray").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_quick_settings.png")
    compose.onNodeWithTag("taskbar_tray").performClick()
    compose.onNodeWithTag("taskbar_this_pc").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_explorer.png")
  }

  @Test fun phone_built_in_apps() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    listOf("Portal", "Terminal", "Calculator", "Remote Desktop", "Phone Link", "BDeck Store", "Task Manager").forEach { name ->
      compose.onNodeWithTag("taskbar_start_button").performClick()
      compose.waitForIdle()
      compose.onNodeWithText(name).performClick()
      compose.waitForIdle()
      compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_app_${name.replace(' ', '_').lowercase()}.png")
    }
  }

  @Test fun phone_setup() {
    compose.setContent { Win11Theme { SetupWizard({}, {}) } }
    compose.onNodeWithTag("setup_step_shizuku").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/phone_setup.png")
  }
}

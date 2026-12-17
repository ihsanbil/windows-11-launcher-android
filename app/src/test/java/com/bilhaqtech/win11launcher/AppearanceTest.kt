package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class AppearanceTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun emit(s: DesktopShortcut) {
    compose.runOnIdle { Shortcuts.events.tryEmit(s) }
    compose.waitForIdle()
  }

  @Test fun accent_and_transparency_are_saved() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    emit(DesktopShortcut.SETTINGS)
    compose.onNodeWithTag("settings_nav_personalization").performClick()
    compose.onNodeWithTag("settings_colors").performClick()
    compose.onNodeWithTag("accent_7", useUnmergedTree = true).performScrollTo().performClick()
    compose.onNodeWithTag("transparency_switch", useUnmergedTree = true).performScrollTo().performClick()
    compose.mainClock.advanceTimeBy(1_000)
    compose.waitForIdle()
    val saved = DesktopStore(context).load()!!
    assertEquals(Appearance.accents[7], saved.accent)
    assertFalse(saved.transparency)
  }

  @Test fun start_menu_is_acrylic() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    emit(DesktopShortcut.START)
    compose.onRoot().captureRoboImage("build/screenshots/acrylic_start.png")
  }
}

package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the desktop at Tecno Megapad 11 size (2000x1200 px, hdpi, landscape). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class TabletDesktopTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun desktop_on_megapad11() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_desktop.png")
  }

  @Test
  fun night_light_does_not_block_touches() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    DesktopStore(context)
      .save(
        DesktopStore.Snapshot(
          desktopFiles = emptyList(),
          recycleBinFiles = emptyList(),
          wallpaperTheme = WallpaperTheme.BLOOM_DARK,
          iconSize = IconSize.MEDIUM,
          nightLightEnabled = true,
          language = AppLanguage.ENGLISH,
        )
      )
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }

    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pinned").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_startmenu_nightlight.png")
  }

  @Test
  fun windows_on_megapad11() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    // Double tap opens desktop items
    composeTestRule.onNodeWithTag("file_shortcut_this_pc").performClick()
    composeTestRule.onNodeWithTag("file_shortcut_this_pc").performClick()
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Device specifications").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_windows.png")
  }

  @Test
  fun indonesian_maximized_settings_on_megapad11() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.onNodeWithText("Personalize").performClick()
    composeTestRule.onNodeWithTag("language_indonesian").performClick()
    composeTestRule.waitForIdle()
    // UI switched instantly, including the window title and the desktop icons
    composeTestRule.onNodeWithText("Bahasa").assertIsDisplayed()
    composeTestRule.onNodeWithText("PC Ini").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_id.png")
    composeTestRule.onNodeWithTag("caption_maximize").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("caption_restore").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_id_max.png")
    composeTestRule.onNodeWithTag("caption_close").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Bahasa").assertDoesNotExist()
  }
}

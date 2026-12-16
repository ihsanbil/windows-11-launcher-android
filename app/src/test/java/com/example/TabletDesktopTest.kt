package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
    composeTestRule
      .onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("start_menu")))
      .performClick()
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

  @Test
  fun taskbar_minimizes_and_restores_windows() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    val explorer = composeTestRule.onNodeWithTag("taskbar_this_pc")
    explorer.performClick() // open
    composeTestRule.onNodeWithText("Device specifications").assertIsDisplayed()
    explorer.performClick() // focused -> minimize
    composeTestRule.onNodeWithText("Device specifications").assertDoesNotExist()
    explorer.performClick() // minimized -> restore
    composeTestRule.onNodeWithText("Device specifications").assertIsDisplayed()
  }

  @Test
  fun start_menu_search_and_all_apps() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_search_button").performClick()
    composeTestRule.onNodeWithTag("start_search").performTextInput("calc")
    composeTestRule.onNodeWithText("Best match").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_start_search.png")
    composeTestRule.onNodeWithText("Calculator", useUnmergedTree = true).assertExists()
  }

  private fun installFakeApps(vararg labels: String) {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pm = org.robolectric.Shadows.shadowOf(context.packageManager)
    val launcherIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
    labels.forEach { label ->
      val pkg = "com.fake." + label.lowercase().replace(" ", "")
      val info = android.content.pm.ResolveInfo().apply {
        activityInfo = android.content.pm.ActivityInfo().apply {
          packageName = pkg
          name = "$pkg.MainActivity"
          nonLocalizedLabel = label
          applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
        }
        nonLocalizedLabel = label
      }
      pm.addResolveInfoForIntent(launcherIntent, info)
    }
  }

  @Test
  fun start_menu_with_installed_apps() {
    installFakeApps("Chrome", "Play Store", "YouTube", "WhatsApp", "Kamera", "Galeri", "Files", "Gmail", "Spotify", "Zoom")
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.waitUntil(5_000) {
      composeTestRule.onAllNodesWithTag("taskbar_start_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.waitUntil(5_000) {
      composeTestRule.onAllNodesWithText("YouTube").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_start_pinned.png")
    composeTestRule.onNodeWithTag("start_all_apps").performClick()
    composeTestRule.onNodeWithText("Chrome").assertExists()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_start_allapps.png")
  }

  private fun grantNotificationAccess() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    android.provider.Settings.Secure.putString(
      context.contentResolver,
      "enabled_notification_listeners",
      android.content.ComponentName(context, WinNotificationListener::class.java).flattenToString(),
    )
  }

  private fun fakeNotification(key: String, app: String, title: String, text: String, minutesAgo: Long) =
    WinNotification(key, "com.fake.$app", app, title, text, System.currentTimeMillis() - minutesAgo * 60_000, null, true, null)

  @Test
  fun action_center_with_notifications() {
    grantNotificationAccess()
    NotificationHub.replaceAll(
      listOf(
        fakeNotification("1", "WhatsApp", "Budi", "Nanti malam jadi main futsal?", 2),
        fakeNotification("2", "Gmail", "Tagihan internet", "Tagihan bulan Desember sudah tersedia.", 45),
      )
    )
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_tray").performClick()
    composeTestRule.onNodeWithText("Budi").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_action_center.png")
    NotificationHub.replaceAll(emptyList())
  }

  @Test
  fun new_notification_shows_toast() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.waitForIdle()
    NotificationHub.upsert(fakeNotification("t1", "Telegram", "Sinta", "Sudah sampai?", 0), isNew = true)
    composeTestRule.waitUntil(3_000) { composeTestRule.onAllNodesWithTag("notification_toast").fetchSemanticsNodes().isNotEmpty() }
    composeTestRule.onNodeWithText("Sinta").assertIsDisplayed()
    NotificationHub.replaceAll(emptyList())
  }

  @Test
  fun windows_lock_screen() {
    composeTestRule.setContent {
      MyApplicationTheme { WindowsLockScreen(WallpaperTheme.BLOOM_DARK, userName = "User", onSignIn = {}) }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_lock.png")
    composeTestRule.onNodeWithTag("lock_screen").performClick() // tap -> sign-in
    composeTestRule.onNodeWithTag("lock_sign_in").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_signin.png")
  }

  @Test
  fun settings_shows_lock_and_power_sections() {
    composeTestRule.setContent { MyApplicationTheme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("start_menu"))).performClick()
    composeTestRule.onNodeWithTag("caption_maximize").performClick()
    composeTestRule.onNodeWithTag("lockscreen_switch").assertExists()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_full.png")
  }
}

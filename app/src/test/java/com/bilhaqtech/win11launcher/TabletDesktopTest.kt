package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Assert.assertEquals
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_desktop.png")
  }

  @Test
  fun swipe_down_from_top_opens_windows_notifications() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onAllNodesWithTag("action_center").assertCountEquals(0)
    composeTestRule.onRoot().performTouchInput {
      swipe(Offset(centerX, 2f), Offset(centerX, 400f), durationMillis = 250)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("action_center").assertIsDisplayed()

    // Switched off in Settings: the top edge does nothing
    ShadeGuard.setEnabled(ApplicationProvider.getApplicationContext(), false)
    org.junit.Assert.assertFalse(ShadeGuard.isEnabled(ApplicationProvider.getApplicationContext()))
  }

  @Test
  fun task_view_lists_windows_and_switches() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_this_pc").performClick()
    composeTestRule.onNodeWithTag("taskbar_terminal").performClick()
    composeTestRule.onNodeWithTag("taskbar_task_view").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("task_view").assertIsDisplayed()
    composeTestRule.onAllNodesWithTag("task_card").assertCountEquals(2)
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_task_view.png")

    // × closes a window, tapping a card switches to it and leaves Task View
    composeTestRule.onAllNodesWithTag("task_card_close")[1].performClick()
    composeTestRule.onAllNodesWithTag("task_card").assertCountEquals(1)
    composeTestRule.onAllNodesWithTag("task_card")[0].performClick()
    composeTestRule.onAllNodesWithTag("task_view").assertCountEquals(0)
  }

  @Test
  fun back_minimizes_a_window_instead_of_closing_it() {
    var back: androidx.activity.OnBackPressedDispatcher? = null
    composeTestRule.setContent {
      back = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
      Win11Theme { Windows11SimulatorApp() }
    }
    composeTestRule.onNodeWithTag("taskbar_terminal").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("terminal", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.runOnIdle { back!!.onBackPressed() }
    composeTestRule.onAllNodesWithTag("terminal", useUnmergedTree = true).assertCountEquals(0)

    // Still running: the taskbar brings it back
    composeTestRule.onNodeWithTag("taskbar_terminal").performClick()
    composeTestRule.onNodeWithTag("terminal", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun notepad_edits_undoes_and_asks_before_closing_unsaved_text() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.waitForIdle()
    val text = composeTestRule.onNodeWithTag("notepad_text", useUnmergedTree = true)
    composeTestRule.onNodeWithTag("notepad_status", useUnmergedTree = true).assertIsDisplayed()

    // Typing marks the window as unsaved; Edit > Undo takes the typing back
    text.performTextInput("Hello ")
    composeTestRule.onAllNodesWithText("\u2022 ReadMe.txt", useUnmergedTree = true).assertCountEquals(1)
    composeTestRule.onNodeWithTag("notepad_menu_edit", useUnmergedTree = true).performClick()
    captureScreenRoboImage(filePath = "build/screenshots/megapad11_notepad_edit_menu.png")
    composeTestRule.onNodeWithTag("notepad_undo").performClick()
    composeTestRule.onAllNodesWithText("\u2022 ReadMe.txt", useUnmergedTree = true).assertCountEquals(0)

    // Closing with unsaved text asks first; Cancel keeps the window open
    text.performTextInput("draft ")
    composeTestRule.onNodeWithTag("caption_close", useUnmergedTree = true).performClick()
    composeTestRule.onNodeWithTag("save_changes_dialog").assertExists()
    composeTestRule.onNodeWithTag("save_changes_dialog").captureRoboImage(filePath = "build/screenshots/megapad11_notepad_save_prompt.png")
    composeTestRule.onNodeWithTag("save_changes_cancel").performClick()
    composeTestRule.onAllNodesWithTag("notepad_text", useUnmergedTree = true).assertCountEquals(1)

    // Save keeps the text in the file and closes
    composeTestRule.onNodeWithTag("caption_close", useUnmergedTree = true).performClick()
    composeTestRule.onNodeWithTag("save_changes_save").performClick()
    composeTestRule.onAllNodesWithTag("notepad_text", useUnmergedTree = true).assertCountEquals(0)
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.onNodeWithTag("file_shortcut_readme_txt").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("\u2022 ReadMe.txt", useUnmergedTree = true).assertCountEquals(0)
    composeTestRule.onNodeWithTag("notepad_text", useUnmergedTree = true).assert(hasText("draft", substring = true))
  }

  @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
  @Test
  fun right_click_opens_desktop_menu() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onAllNodesWithText("Refresh").assertCountEquals(0)
    composeTestRule.onRoot().performMouseInput { rightClick(Offset(800f, 500f)) }
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("Refresh").assertCountEquals(1)
  }

  @Test
  fun desktop_asks_to_become_the_default_home_app() {
    var asked = false
    var hidden by androidx.compose.runtime.mutableStateOf(false)
    composeTestRule.setContent {
      Win11Theme {
        if (!hidden) DefaultHomeBanner(onSetDefault = { asked = true }, onLater = { hidden = true })
      }
    }
    composeTestRule.onNodeWithTag("default_home_banner").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage("build/screenshots/default_home_banner.png")
    composeTestRule.onNodeWithTag("default_home_set", useUnmergedTree = true).performClick()
    composeTestRule.runOnIdle { assert(asked) }
    composeTestRule.onNodeWithTag("default_home_later", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("default_home_banner").assertCountEquals(0)
  }

  @Test
  fun sideloaded_install_explains_restricted_settings_before_opening_them() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.runOnIdle { PermissionGuide.request(context, SystemAccess.NOTIFICATIONS) }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("permission_guide").assertIsDisplayed()
    composeTestRule.onNodeWithTag("guide_app_info").assertIsDisplayed()
    captureScreenRoboImage("build/screenshots/permission_guide.png")
    composeTestRule.onNodeWithTag("guide_continue").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("permission_guide").assertCountEquals(0)
    PermissionGuide.pending.value = null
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }

    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pinned").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_startmenu_nightlight.png")
  }

  @Test
  fun windows_on_megapad11() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule
      .onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("start_menu")))
      .performClick()
    composeTestRule.onNodeWithTag("settings_nav_time_language").performClick()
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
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
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    // As on Windows 11, the clock opens the notification center
    composeTestRule.onNodeWithTag("taskbar_clock").performClick()
    composeTestRule.onNodeWithText("Budi").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_action_center.png")
    NotificationHub.replaceAll(emptyList())
  }

  @Test
  fun notification_quick_reply_sends_text() {
    grantNotificationAccess()
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val pending = android.app.PendingIntent.getBroadcast(
      context, 7, android.content.Intent("test.REPLY").setPackage(context.packageName), android.app.PendingIntent.FLAG_MUTABLE
    )
    val input = android.app.RemoteInput.Builder("reply_text").setLabel("Balas").build()
    val action = android.app.Notification.Action.Builder(null, "Balas", pending).addRemoteInput(input).build()
    NotificationHub.replaceAll(listOf(fakeNotification("r1", "WhatsApp", "Budi", "Jadi futsal?", 1).copy(reply = action)))
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_clock").performClick()
    composeTestRule.onNodeWithTag("notification_reply_field").performTextInput("Jadi, jam 8")
    composeTestRule.onNodeWithTag("notification_reply_send").performClick()
    composeTestRule.waitForIdle()
    val sent = org.robolectric.Shadows.shadowOf(context as android.app.Application).broadcastIntents.last()
    assertEquals("Jadi, jam 8", android.app.RemoteInput.getResultsFromIntent(sent)?.getCharSequence("reply_text")?.toString())
    NotificationHub.replaceAll(emptyList())
  }

  @Test
  fun new_notification_shows_toast() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.waitForIdle()
    NotificationHub.upsert(fakeNotification("t1", "Telegram", "Sinta", "Sudah sampai?", 0), isNew = true)
    composeTestRule.waitUntil(3_000) { composeTestRule.onAllNodesWithTag("notification_toast").fetchSemanticsNodes().isNotEmpty() }
    composeTestRule.onNodeWithText("Sinta").assertIsDisplayed()
    NotificationHub.replaceAll(emptyList())
  }

  @Test
  fun windows_lock_screen() {
    composeTestRule.setContent {
      Win11Theme { WindowsLockScreen(WallpaperTheme.BLOOM_DARK, userName = "User", onSignIn = {}) }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_lock.png")
    composeTestRule.onNodeWithTag("lock_screen").performClick() // tap -> sign-in
    composeTestRule.onNodeWithTag("lock_sign_in").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_signin.png")
  }

  @Test
  fun settings_shows_lock_and_power_sections() {
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("taskbar_start_button").performClick()
    composeTestRule.onNode(hasText("Settings") and hasAnyAncestor(hasTestTag("start_menu"))).performClick()
    composeTestRule.onNodeWithTag("caption_maximize").performClick()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_full.png")
    composeTestRule.onNodeWithTag("settings_multitasking").performClick()
    composeTestRule.onNodeWithTag("window_mode_switch").assertExists()
    composeTestRule.onNodeWithText("App windows").assertExists()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_multitasking.png")
    composeTestRule.onNodeWithTag("settings_nav_personalization").performClick()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_personalization.png")
    composeTestRule.onNodeWithTag("settings_lock_screen").performClick()
    composeTestRule.onNodeWithTag("lockscreen_switch").assertExists()
  }

  @Test
  fun taskbar_tray_icons_and_hidden_icons_flyout() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    org.robolectric.Shadows.shadowOf(context.getSystemService(android.app.AppOpsManager::class.java)).setMode(
      android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName,
      android.app.AppOpsManager.MODE_IGNORED,
    )
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.onNodeWithTag("tray_wifi", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("tray_volume", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("tray_battery", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("taskbar_chevron").performClick()
    composeTestRule.onNodeWithTag("hidden_icons_flyout").assertIsDisplayed()
    // No usage access yet in a fresh install: the flyout explains and offers the permission
    composeTestRule.onNodeWithTag("grant_usage_access").assertIsDisplayed()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_tray_hidden_icons.png")
    // Opening quick settings from the tray closes the flyout
    composeTestRule.onNodeWithTag("taskbar_tray").performClick()
    composeTestRule.onNodeWithTag("action_center").assertIsDisplayed()
    composeTestRule.onAllNodesWithTag("hidden_icons_flyout").assertCountEquals(0)
  }

  @Test
  fun hidden_icons_flyout_lists_running_apps() {
    val apps = listOf("WhatsApp", "YouTube", "Spotify", "Chrome", "Gmail", "Zoom").map {
      InstalledApp("com.fake.${it.lowercase()}", "Main", it, null)
    }
    var launched: String? = null
    composeTestRule.setContent {
      Win11Theme {
        androidx.compose.runtime.CompositionLocalProvider(LocalStrings provides IndonesianStrings) {
          HiddenIconsFlyout(hasAccess = true, apps = apps, onLaunch = { launched = it.label }, onAppInfo = {}, onGrantAccess = {})
        }
      }
    }
    composeTestRule.onNodeWithText("Aplikasi yang baru berjalan").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hidden_app_com.fake.spotify").performClick()
    assert(launched == "Spotify")
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/hidden_icons_flyout.png")
  }

  @Test
  fun tray_glyph_states() {
    composeTestRule.setContent {
      Win11Theme {
        androidx.compose.foundation.layout.Row(
          androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color(0xFF1C2233)).padding(12.dp),
          horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
        ) {
          WifiGlyph(TrayStatus(wifiConnected = true, wifiLevel = 3), 32.dp)
          WifiGlyph(TrayStatus(wifiConnected = true, wifiLevel = 1), 32.dp)
          WifiGlyph(TrayStatus(), 32.dp)
          SpeakerGlyph(0.9f, false, 32.dp)
          SpeakerGlyph(0.2f, false, 32.dp)
          SpeakerGlyph(0f, true, 32.dp)
          BatteryGlyph(80, false, 36.dp)
          BatteryGlyph(45, true, 36.dp)
          BatteryGlyph(10, false, 36.dp)
          ChevronUpGlyph(32.dp)
        }
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/tray_glyphs.png")
  }

  @Test
  fun running_android_apps_appear_on_taskbar() {
    installFakeApps("YouTube", "WhatsApp")
    composeTestRule.setContent { Win11Theme { Windows11SimulatorApp() } }
    composeTestRule.waitForIdle()
    AppWindows.update(
      listOf(
        AppWindowInfo(7, "com.fake.youtube", "YouTube", android.graphics.Rect(300, 150, 1500, 900), focused = true, fullscreen = false),
        AppWindowInfo(8, "com.fake.whatsapp", "WhatsApp", android.graphics.Rect(400, 200, 1600, 950), focused = false, fullscreen = false),
      )
    )
    composeTestRule.waitUntil(5_000) {
      composeTestRule.onAllNodesWithTag("taskbar_app_com.fake.youtube").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("taskbar_app_com.fake.whatsapp").assertExists()
    composeTestRule.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_taskbar_running.png")
    AppWindows.markClosed("com.fake.youtube")
    AppWindows.markClosed("com.fake.whatsapp")
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("taskbar_app_com.fake.youtube").assertCountEquals(0)
  }
}

package com.bilhaqtech.win11launcher

import android.app.NotificationManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.browser.webAppName
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class SystemModesTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Test fun dark_period_wraps_past_midnight() {
    val from = 19 * 60
    val to = 6 * 60
    assertTrue(ThemeSchedule.isDark(22 * 60, from, to))
    assertTrue(ThemeSchedule.isDark(2 * 60, from, to))
    assertFalse(ThemeSchedule.isDark(12 * 60, from, to))
    assertFalse(ThemeSchedule.isDark(6 * 60, from, to))
    assertTrue(ThemeSchedule.isDark(10 * 60, 9 * 60, 17 * 60))
    assertFalse(ThemeSchedule.isDark(10 * 60, 9 * 60, 9 * 60))
    assertEquals("07:05", ThemeSchedule.format(7 * 60 + 5))
  }

  @Test fun schedule_switches_only_the_bloom_wallpaper() {
    assertEquals(WallpaperTheme.BLOOM_DARK, ThemeSchedule.wallpaperFor(WallpaperTheme.BLOOM_LIGHT, dark = true))
    assertEquals(WallpaperTheme.BLOOM_LIGHT, ThemeSchedule.wallpaperFor(WallpaperTheme.BLOOM_DARK, dark = false))
    assertEquals(WallpaperTheme.GLOW_PURPLE, ThemeSchedule.wallpaperFor(WallpaperTheme.GLOW_PURPLE, dark = true))

    ThemeSchedule.update(context, ThemeSchedule.Settings(enabled = true, from = 19 * 60, to = 6 * 60))
    ThemeSchedule.tick(Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 0) })
    assertEquals(true, ThemeSchedule.dark.value)
    ThemeSchedule.update(context, ThemeSchedule.Settings(enabled = false))
    assertNull(ThemeSchedule.dark.value)
  }

  @Test fun startup_apps_run_once_per_boot() {
    assertTrue(StartupApps.isFirstStartSinceBoot(context, boot = 1_000))
    assertFalse(StartupApps.isFirstStartSinceBoot(context, boot = 1_000))
    assertFalse(StartupApps.isFirstStartSinceBoot(context, boot = 1_001)) // clock drift
    assertTrue(StartupApps.isFirstStartSinceBoot(context, boot = 5_000))
    StartupApps.set(context, "com.fake/.Main", true)
    StartupApps.load(context)
    assertEquals(setOf("com.fake/.Main"), StartupApps.apps.value)
    StartupApps.set(context, "com.fake/.Main", false)
  }

  @Test fun focus_assist_turns_dnd_on_and_back_off() {
    val nm = context.getSystemService(NotificationManager::class.java)
    shadowOf(nm).setNotificationPolicyAccessGranted(true)
    FocusAssist.setEnabled(context, true)
    FocusAssist.onForeground(context, immersive = true)
    assertTrue(FocusAssist.active.value)
    assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, nm.currentInterruptionFilter)
    FocusAssist.onForeground(context, immersive = false)
    assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, nm.currentInterruptionFilter)
    // DND the user turned on themselves is left alone
    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    FocusAssist.onForeground(context, immersive = true)
    FocusAssist.onForeground(context, immersive = false)
    assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, nm.currentInterruptionFilter)
    FocusAssist.setEnabled(context, false)
  }

  @Test fun snip_selection_is_clamped_and_ignores_taps() {
    assertEquals(android.graphics.Rect(10, 20, 110, 220), Snipping.selection(110f, 220f, 10f, 20f, 1920, 1200))
    assertEquals(android.graphics.Rect(1800, 0, 1920, 50), Snipping.selection(1800f, -30f, 2500f, 50f, 1920, 1200))
    assertNull(Snipping.selection(5f, 5f, 7f, 7f, 1920, 1200))
  }

  @Test fun web_app_is_named_after_its_site() {
    assertEquals("youtube.com", webAppName("https://www.youtube.com/watch?v=1"))
    assertEquals("music.example.org", webAppName("https://music.example.org/"))
  }

  @Test fun explorer_tabs_open_and_close() {
    val tabs = ExplorerTabs()
    tabs.open(File("/sdcard/Download"))
    assertEquals(2, tabs.tabs.size)
    assertEquals(1, tabs.current)
    tabs.close(1)
    assertEquals(0, tabs.current)
    tabs.close(0) // the last tab stays
    assertEquals(1, tabs.tabs.size)

    compose.setContent {
      Win11Theme { Box(Modifier.fillMaxSize().background(Color(0xFF1C1C1C))) { FileExplorerTabsWindow(tabs) } }
    }
    compose.onNodeWithTag("explorer_new_tab").performClick()
    compose.onNodeWithTag("explorer_new_tab").performClick()
    compose.onAllNodesWithTag("explorer_tab_2").assertCountEquals(1)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_explorer_tabs.png")
    compose.onNodeWithTag("explorer_tab_close_2").performClick()
    compose.onAllNodesWithTag("explorer_tab_2").assertCountEquals(0)
  }

  @Test fun clear_data_asks_first() {
    compose.setContent { Win11Theme { ClearDataDialogHost() } }
    compose.onAllNodesWithTag("clear_data_confirm").assertCountEquals(0)
    compose.runOnIdle {
      AppDataClear.pending.value = InstalledApp(packageName = "com.fake.app", activityName = "com.fake.app.Main", label = "Fake", icon = null)
    }
    compose.onNodeWithTag("clear_data_confirm").assertExists()
    compose.onNodeWithTag("clear_data_cancel").performClick()
    compose.onAllNodesWithTag("clear_data_confirm").assertCountEquals(0)
    compose.runOnIdle { assertNull(AppDataClear.pending.value) }
  }

  @Test fun new_settings_pages_open() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SETTINGS) }
    compose.waitForIdle()
    compose.onNodeWithTag("settings_focus").performClick()
    compose.onNodeWithTag("focus_assist_switch").performClick()
    compose.runOnIdle { assertTrue(FocusAssist.enabled.value) }
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_focus.png")
    compose.runOnIdle { FocusAssist.setEnabled(context, false) }

    compose.onNodeWithTag("settings_nav_apps").performClick()
    compose.onNodeWithTag("settings_companions").performClick()
    compose.onNodeWithTag("companion_get_Termux").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_companions.png")

    compose.onNodeWithTag("settings_nav_personalization").performClick()
    compose.onNodeWithTag("settings_colors").performClick()
    compose.onNodeWithTag("dark_schedule_switch").assertExists()
  }
}

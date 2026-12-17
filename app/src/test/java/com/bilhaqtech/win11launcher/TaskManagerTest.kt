package com.bilhaqtech.win11launcher

import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class TaskManagerTest {
  @get:Rule val compose = createComposeRule()

  @Test fun history_keeps_the_last_minute_oldest_first() {
    val h = History(capacity = 3)
    listOf(1f, 2f, 3f, 4f, 5f).forEach(h::add)
    assertArrayEquals(floatArrayOf(3f, 4f, 5f), h.values(), 0f)
    assertEquals(5f, h.last())
  }

  @Test fun cpu_speed_is_the_share_of_top_clock_with_offline_cores_idle() {
    val cores = listOf(CpuCore(0, 1_000_000, 2_000_000), CpuCore(1, 0, 2_000_000))
    assertEquals(0.25f, cpuSpeedFraction(cores))
    assertEquals(0f, cpuSpeedFraction(emptyList()))
  }

  @Test fun rates_and_sizes_read_like_windows() {
    assertEquals("8 Kbps", formatRate(1_000f))
    assertEquals("1.6 Mbps", formatRate(200_000f))
    assertEquals("512 MB", formatBytes(512L * 1024 * 1024))
    assertEquals("8.0 GB", formatBytes(8L * 1024 * 1024 * 1024))
  }

  @Test fun ctrl_shift_esc_opens_task_manager() {
    val d = ShortcutDetector()
    val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON
    assertEquals(DesktopShortcut.TASK_MANAGER, d.onKey(KeyEvent.KEYCODE_ESCAPE, KeyEvent.ACTION_DOWN, meta).shortcut)

    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.TASK_MANAGER) }
    compose.mainClock.advanceTimeBy(1_500)
    compose.onNodeWithTag("task_manager", useUnmergedTree = true).assertExists()
    compose.onNodeWithTag("task_resource_memory").performClick()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_task_manager.png")
    compose.onNodeWithTag("task_page_specs").performClick()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_task_manager_specs.png")
  }

  @Test fun settings_search_finds_a_setting_and_goes_there() {
    val entries = listOf(
      SettingsEntry("Night light", SettingsCategory.SYSTEM, SettingsSub.DISPLAY),
      SettingsEntry("Wi-Fi", SettingsCategory.NETWORK),
    )
    assertEquals(listOf(entries[0]), searchSettings(entries, "night", { it.name }))
    assertEquals(listOf(entries[1]), searchSettings(entries, "wi network", { it.name }))

    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SETTINGS) }
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_settings_system.png")
    compose.onNodeWithTag("settings_search").performTextInput("night")
    compose.onNodeWithText("Night light").performClick()
    compose.onNodeWithTag("night_light_switch").assertIsDisplayed()
  }

  @Test fun shizuku_readings_parse_like_the_shell_prints_them() {
    val a = parseProcStat("cpu  100 0 100 700 100 0 0 0 0 0\ncpu0 1 2 3 4")!!
    val b = parseProcStat("cpu  200 0 200 800 100 0 0 0 0 0\n")!!
    assertEquals(2f / 3, cpuUsage(a, b), 0.001f)
    assertEquals(null, parseProcStat("garbage"))

    val meminfo = """
      Applications Memory Usage (in Kilobytes):

      Total PSS by process:
          312,345K: system (pid 1234)
          123,456K: com.example.app (pid 5678 / activities)
           12,000K: com.example.app:remote (pid 91)

      Total PSS by OOM adjustment:
    """.trimIndent()
    val list = parseMeminfo(meminfo)
    assertEquals(3, list.size)
    assertEquals(ProcessMemory("com.example.app", 5678, 123456), list[1])
    assertEquals("com.example.app", list[2].packageName)

    assertEquals(240, parsePhysicalDensity("Physical density: 240\nOverride density: 200"))
  }

  @Test fun win_shift_s_is_the_snipping_shortcut() {
    val d = ShortcutDetector()
    val meta = KeyEvent.META_META_ON or KeyEvent.META_SHIFT_ON
    assertEquals(DesktopShortcut.SCREENSHOT, d.onKey(KeyEvent.KEYCODE_S, KeyEvent.ACTION_DOWN, meta).shortcut)
    assertEquals(DesktopShortcut.SEARCH, ShortcutDetector().onKey(KeyEvent.KEYCODE_S, KeyEvent.ACTION_DOWN, KeyEvent.META_META_ON).shortcut)
  }
}

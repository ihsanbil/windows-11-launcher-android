package com.bilhaqtech.win11launcher

import android.view.KeyEvent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class ShortcutsTest {
  @get:Rule val compose = createComposeRule()

  private val down = KeyEvent.ACTION_DOWN
  private val up = KeyEvent.ACTION_UP
  private val meta = KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON

  @Test fun win_alone_opens_start_on_release() {
    val d = ShortcutDetector()
    val press = d.onKey(KeyEvent.KEYCODE_META_LEFT, down, meta)
    assertTrue(press.consume)
    assertNull(press.shortcut)
    assertEquals(DesktopShortcut.START, d.onKey(KeyEvent.KEYCODE_META_LEFT, up, 0).shortcut)
  }

  @Test fun win_letter_fires_once_and_start_stays_shut() {
    val d = ShortcutDetector()
    d.onKey(KeyEvent.KEYCODE_META_LEFT, down, meta)
    val e = d.onKey(KeyEvent.KEYCODE_E, down, meta)
    assertEquals(DesktopShortcut.FILE_EXPLORER, e.shortcut)
    assertTrue(e.consume)
    // Auto-repeat while held does not open a second window
    assertNull(d.onKey(KeyEvent.KEYCODE_E, down, meta, repeatCount = 1).shortcut)
    // The key up of a shortcut is swallowed too
    assertTrue(d.onKey(KeyEvent.KEYCODE_E, up, meta).consume)
    // Releasing Win after a shortcut is not a Start press
    assertNull(d.onKey(KeyEvent.KEYCODE_META_LEFT, up, 0).shortcut)
  }

  @Test fun windows_combinations_map_like_windows() {
    val expected = mapOf(
      KeyEvent.KEYCODE_D to DesktopShortcut.SHOW_DESKTOP,
      KeyEvent.KEYCODE_TAB to DesktopShortcut.TASK_VIEW,
      KeyEvent.KEYCODE_A to DesktopShortcut.ACTION_CENTER,
      KeyEvent.KEYCODE_N to DesktopShortcut.ACTION_CENTER,
      KeyEvent.KEYCODE_I to DesktopShortcut.SETTINGS,
      KeyEvent.KEYCODE_R to DesktopShortcut.TERMINAL,
      KeyEvent.KEYCODE_L to DesktopShortcut.LOCK,
      KeyEvent.KEYCODE_S to DesktopShortcut.SEARCH,
    )
    expected.forEach { (key, shortcut) ->
      val d = ShortcutDetector()
      d.onKey(KeyEvent.KEYCODE_META_LEFT, down, meta)
      assertEquals(shortcut, d.onKey(key, down, meta).shortcut)
    }
    val alt = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
    assertEquals(DesktopShortcut.CLOSE_WINDOW, ShortcutDetector().onKey(KeyEvent.KEYCODE_F4, down, alt).shortcut)
    assertEquals(DesktopShortcut.TASK_VIEW, ShortcutDetector().onKey(KeyEvent.KEYCODE_TAB, down, alt).shortcut)
  }

  @Test fun ordinary_typing_passes_through() {
    val d = ShortcutDetector()
    assertFalse(d.onKey(KeyEvent.KEYCODE_E, down, 0).consume)
    assertFalse(d.onKey(KeyEvent.KEYCODE_E, up, 0).consume)
    assertFalse(d.onKey(KeyEvent.KEYCODE_S, down, KeyEvent.META_CTRL_ON).consume)
    // An unknown Win combination goes to the app, and Start does not open afterwards
    d.onKey(KeyEvent.KEYCODE_META_LEFT, down, meta)
    assertFalse(d.onKey(KeyEvent.KEYCODE_B, down, meta).consume)
    assertNull(d.onKey(KeyEvent.KEYCODE_META_LEFT, up, 0).shortcut)
  }

  @Test fun desktop_answers_shortcuts() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.waitForIdle()

    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.FILE_EXPLORER) }
    compose.waitForIdle()
    compose.onNodeWithTag("file_explorer", useUnmergedTree = true).assertIsDisplayed()

    // Win+D hides every window, the next Win+D brings them back
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SHOW_DESKTOP) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(0)
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SHOW_DESKTOP) }
    compose.waitForIdle()
    compose.onNodeWithTag("file_explorer", useUnmergedTree = true).assertIsDisplayed()

    // Alt+F4 closes the focused window
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.CLOSE_WINDOW) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(0)

    // Win opens Start, Win again closes it
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.START) }
    compose.waitForIdle()
    compose.onNodeWithTag("start_menu", useUnmergedTree = true).assertIsDisplayed()
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.START) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("start_menu", useUnmergedTree = true).assertCountEquals(0)
  }
}

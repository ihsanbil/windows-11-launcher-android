package com.bilhaqtech.win11launcher

import android.view.KeyEvent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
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
class VirtualDesktopsTest {
  @get:Rule val compose = createComposeRule()

  @Test fun win_ctrl_keys_map_to_desktop_shortcuts() {
    val d = ShortcutDetector()
    val meta = KeyEvent.META_META_ON or KeyEvent.META_CTRL_ON
    assertEquals(DesktopShortcut.NEW_DESKTOP, d.onKey(KeyEvent.KEYCODE_D, KeyEvent.ACTION_DOWN, meta).shortcut)
    assertEquals(DesktopShortcut.NEXT_DESKTOP, d.onKey(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.ACTION_DOWN, meta).shortcut)
    assertEquals(DesktopShortcut.PREVIOUS_DESKTOP, d.onKey(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.ACTION_DOWN, meta).shortcut)
    assertEquals(DesktopShortcut.CLOSE_DESKTOP, d.onKey(KeyEvent.KEYCODE_F4, KeyEvent.ACTION_DOWN, meta).shortcut)
    // Without Ctrl, Win+D is still Show desktop
    assertEquals(DesktopShortcut.SHOW_DESKTOP, d.onKey(KeyEvent.KEYCODE_D, KeyEvent.ACTION_DOWN, KeyEvent.META_META_ON).shortcut)
  }

  private fun emit(s: DesktopShortcut) {
    compose.runOnIdle { Shortcuts.events.tryEmit(s) }
    compose.waitForIdle()
  }

  @Test fun windows_stay_on_their_desktop() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    emit(DesktopShortcut.FILE_EXPLORER)
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(1)

    // Desktop 2 starts empty; Settings opens there
    emit(DesktopShortcut.NEW_DESKTOP)
    compose.onNodeWithTag("desktop_toast").assertIsDisplayed()
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(0)
    emit(DesktopShortcut.SETTINGS)
    compose.onAllNodesWithTag("caption_close", useUnmergedTree = true).assertCountEquals(1)

    // Back to desktop 1: File Explorer again, Settings is not there
    emit(DesktopShortcut.PREVIOUS_DESKTOP)
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(1)
    compose.onAllNodesWithTag("caption_close", useUnmergedTree = true).assertCountEquals(1)

    // Task View lists the desktops; move File Explorer to desktop 2
    emit(DesktopShortcut.TASK_VIEW)
    compose.onNodeWithTag("desktop_strip", useUnmergedTree = true).assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_virtual_desktops.png")
    compose.onNodeWithTag("task_card", useUnmergedTree = true).performTouchInput { longClick() }
    compose.waitForIdle()
    compose.onNodeWithTag("move_to_d2", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("task_card", useUnmergedTree = true).assertCountEquals(0)

    // Closing desktop 2 brings both windows to desktop 1
    compose.onNodeWithTag("desktop_close_2", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("task_card", useUnmergedTree = true).assertCountEquals(2)
    compose.onAllNodesWithTag("desktop_2", useUnmergedTree = true).assertCountEquals(0)
  }
}

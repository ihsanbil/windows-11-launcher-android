package com.bilhaqtech.win11launcher

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class ClipboardHistoryTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Before fun reset() {
    ClipboardHistory.setEnabled(context, true)
    ClipboardHistory.entries.value.forEach { ClipboardHistory.delete(context, it) }
  }

  @Test fun newest_first_no_duplicates_and_a_limit() {
    ClipboardHistory.add("one", 1)
    ClipboardHistory.add("two", 2)
    ClipboardHistory.add("one", 3)
    assertEquals(listOf("one", "two"), ClipboardHistory.entries.value.map { it.text })
    repeat(40) { ClipboardHistory.add("x$it", 10L + it) }
    assertEquals(ClipboardHistory.MAX, ClipboardHistory.entries.value.size)
  }

  @Test fun pinned_clips_survive_clear_all() {
    ClipboardHistory.add("keep", 1)
    ClipboardHistory.add("drop", 2)
    ClipboardHistory.togglePin(context, ClipboardHistory.entries.value.first { it.text == "keep" })
    ClipboardHistory.clear()
    assertEquals(listOf("keep"), ClipboardHistory.entries.value.map { it.text })
  }

  @Test fun sensitive_clips_are_not_kept() {
    val cm = context.getSystemService(ClipboardManager::class.java)
    val secret = ClipData.newPlainText("pw", "hunter2").apply {
      description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    cm.setPrimaryClip(secret)
    ClipboardHistory.capture(context)
    assertTrue(ClipboardHistory.entries.value.none { it.text == "hunter2" })
    cm.setPrimaryClip(ClipData.newPlainText("t", "hello"))
    ClipboardHistory.capture(context)
    assertEquals("hello", ClipboardHistory.entries.value.first().text)
  }

  @Test fun win_v_panel_copies_a_clip_again() {
    ClipboardHistory.add("first copy", 1)
    ClipboardHistory.add("second copy", 2)
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.CLIPBOARD) }
    compose.waitForIdle()
    compose.onNodeWithTag("clipboard_panel").assertIsDisplayed()
    compose.onNodeWithTag("clip_0").assertTextContains("second copy")
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_clipboard.png")
    compose.onNodeWithTag("clip_1").performClick()
    compose.waitForIdle()
    val cm = context.getSystemService(ClipboardManager::class.java)
    assertEquals("first copy", cm.primaryClip?.getItemAt(0)?.text.toString())
    compose.onAllNodesWithTag("clipboard_panel").assertCountEquals(0)
  }
}

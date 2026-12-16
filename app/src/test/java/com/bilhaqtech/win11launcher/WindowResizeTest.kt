package com.bilhaqtech.win11launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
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
class WindowResizeTest {
  @get:Rule val compose = createComposeRule()

  private val start = WindowBounds(100.dp, 100.dp, 500.dp, 400.dp)

  @Test fun edges_move_and_the_opposite_side_stays() {
    val wider = WindowResize.resize(start, ResizeEdge.BOTTOM_RIGHT, 50.dp, 30.dp, 1333.dp, 752.dp)
    assertEquals(WindowBounds(100.dp, 100.dp, 550.dp, 430.dp), wider)
    val left = WindowResize.resize(start, ResizeEdge.LEFT, (-40).dp, 0.dp, 1333.dp, 752.dp)
    assertEquals(WindowBounds(60.dp, 100.dp, 540.dp, 400.dp), left)
  }

  @Test fun limits_hold() {
    // Never smaller than the minimum; the right edge stays where it was
    val tiny = WindowResize.resize(start, ResizeEdge.LEFT, 400.dp, 0.dp, 1333.dp, 752.dp)
    assertEquals(WindowResize.MIN_WIDTH, tiny.width)
    assertEquals(start.x + start.width, tiny.x + tiny.width)
    // The top edge stops at the top of the screen
    val tall = WindowResize.resize(start, ResizeEdge.TOP, 0.dp, (-500).dp, 1333.dp, 752.dp)
    assertEquals(0.dp, tall.y)
    assertEquals(500.dp, tall.height)
  }

  @Test fun drag_a_corner_and_double_click_the_title_bar() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.FILE_EXPLORER) }
    compose.waitForIdle()
    val before = compose.onNodeWithTag("file_explorer", useUnmergedTree = true).getUnclippedBoundsInRoot()
    compose.onNodeWithTag("resize_bottom_right", useUnmergedTree = true).performTouchInput {
      swipe(center, center + Offset(-200f, -150f), durationMillis = 300)
    }
    compose.waitForIdle()
    val after = compose.onNodeWithTag("file_explorer", useUnmergedTree = true).getUnclippedBoundsInRoot()
    assertTrue("width ${before.width} -> ${after.width}", after.width < before.width - 50.dp)
    assertTrue("height ${before.height} -> ${after.height}", after.height < before.height - 40.dp)
    assertEquals(before.left, after.left)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_window_resized.png")

    compose.onNodeWithTag("title_bar", useUnmergedTree = true).performTouchInput { doubleClick(Offset(200f, centerY)) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("caption_restore", useUnmergedTree = true).assertCountEquals(1)
    compose.onAllNodesWithTag("resize_bottom_right", useUnmergedTree = true).assertCountEquals(0)
  }
}

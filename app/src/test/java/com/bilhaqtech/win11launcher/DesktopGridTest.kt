package com.bilhaqtech.win11launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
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
@OptIn(ExperimentalTestApi::class)
class DesktopGridTest {
  @get:Rule val compose = createComposeRule()

  @Test fun icons_fill_columns_and_keep_saved_places() {
    val ids = listOf("a", "b", "c", "d")
    val auto = DesktopGrid.layout(ids, emptyMap(), rows = 3, cols = 5, auto = false)
    assertEquals(listOf(GridCell(0, 0), GridCell(0, 1), GridCell(0, 2), GridCell(1, 0)), ids.map { auto[it] })
    // "b" was dragged to (4,2): the others close up around it
    val moved = DesktopGrid.layout(ids, mapOf("b" to GridCell(4, 2)), rows = 3, cols = 5, auto = false)
    assertEquals(GridCell(4, 2), moved["b"])
    assertEquals(GridCell(0, 1), moved["c"])
    // Off-screen places (after a rotation) are dropped
    val off = DesktopGrid.layout(ids, mapOf("a" to GridCell(9, 9)), rows = 3, cols = 5, auto = false)
    assertEquals(GridCell(0, 0), off["a"])
  }

  @Test fun a_drop_on_a_taken_cell_lands_on_the_nearest_free_one() {
    val layout = mapOf("a" to GridCell(0, 0), "b" to GridCell(0, 1), "c" to GridCell(1, 0))
    // (0,1) is b's: c goes to the closest free cell, below it
    assertEquals(GridCell(0, 2), DesktopGrid.drop(layout, "c", GridCell(0, 1), rows = 3, cols = 3)["c"])
    // A free cell is taken as is
    assertEquals(GridCell(2, 2), DesktopGrid.drop(layout, "c", GridCell(2, 2), rows = 3, cols = 3)["c"])
  }

  @Test fun reorder_moves_one_item() {
    assertEquals(listOf("b", "c", "a"), DesktopGrid.reorder(listOf("a", "b", "c"), 0, 2))
  }

  @Test fun drag_an_icon_and_auto_arrange_brings_it_back() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    val icon = "file_shortcut_this_pc"
    val start = compose.onNodeWithTag(icon).getUnclippedBoundsInRoot()
    compose.onNodeWithTag(icon).performTouchInput { swipe(center, center + Offset(600f, 300f), durationMillis = 400) }
    compose.waitForIdle()
    val moved = compose.onNodeWithTag(icon).getUnclippedBoundsInRoot()
    assertTrue("moved to ${moved.left}", moved.left > start.left + 300.dp)
    assertTrue("moved to ${moved.top}", moved.top > start.top + 150.dp)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_icon_dragged.png")

    compose.onRoot().performMouseInput { rightClick(Offset(1500f, 900f)) }
    compose.waitForIdle()
    compose.onNodeWithTag("desktop_menu_view", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("view_auto_arrange", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    assertEquals(start, compose.onNodeWithTag(icon).getUnclippedBoundsInRoot())
  }
}

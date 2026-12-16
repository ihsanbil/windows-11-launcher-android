package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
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
class SnapLayoutsTest {
  @get:Rule val compose = createComposeRule()

  @Test fun edge_drops_snap_halves_quarters_and_maximize() {
    val w = 1333.dp
    val h = 752.dp
    assertEquals(SnapRect.LEFT, Snap.edgeZone(2.dp, 400.dp, w, h)?.snap)
    assertEquals(SnapRect.RIGHT, Snap.edgeZone(1330.dp, 400.dp, w, h)?.snap)
    assertEquals(SnapRect.TOP_LEFT, Snap.edgeZone(0.dp, 20.dp, w, h)?.snap)
    assertEquals(SnapRect.BOTTOM_RIGHT, Snap.edgeZone(1333.dp, 740.dp, w, h)?.snap)
    assertTrue(Snap.edgeZone(600.dp, 0.dp, w, h)!!.maximized)
    assertNull(Snap.edgeZone(600.dp, 300.dp, w, h))
  }

  @Test fun win_arrows_follow_windows() {
    val floating = WindowPlace(null, false)
    val left = Snap.keyboard(floating, DesktopShortcut.SNAP_LEFT)
    assertEquals(SnapRect.LEFT, left.snap)
    assertEquals(SnapRect.TOP_LEFT, Snap.keyboard(left, DesktopShortcut.SNAP_UP).snap)
    assertEquals(SnapRect.BOTTOM_LEFT, Snap.keyboard(left, DesktopShortcut.SNAP_DOWN).snap)
    // From the left half, Win+Right restores the window
    assertEquals(floating, Snap.keyboard(left, DesktopShortcut.SNAP_RIGHT))
    val max = Snap.keyboard(floating, DesktopShortcut.SNAP_UP)
    assertTrue(max.maximized)
    assertEquals(floating, Snap.keyboard(max, DesktopShortcut.SNAP_DOWN))
    assertTrue(Snap.keyboard(floating, DesktopShortcut.SNAP_DOWN).minimized)
  }

  @Test fun remaining_zones_of_a_layout() {
    assertEquals(listOf(SnapRect.RIGHT), Snap.remaining(null, SnapRect.LEFT))
    assertEquals(emptyList<SnapRect>(), Snap.remaining(null, SnapRect.TOP_LEFT))
    assertEquals(3, Snap.remaining(SnapLayout.QUARTERS, SnapRect.TOP_RIGHT).size)
  }

  @Test fun flyout_snaps_and_assist_fills_the_other_half() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SETTINGS) }
    compose.waitForIdle()
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.FILE_EXPLORER) }
    compose.waitForIdle()

    // Press and hold maximize on the focused (top) window: File Explorer
    compose.onAllNodesWithTag("caption_maximize", useUnmergedTree = true).onLast()
      .performTouchInput { longClick() }
    compose.waitForIdle()
    compose.onNodeWithTag("snap_flyout").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_snap_flyout.png")
    compose.onNodeWithTag("snap_halves_0").performClick()
    compose.waitForIdle()

    val explorer = compose.onNodeWithTag("file_explorer", useUnmergedTree = true).getUnclippedBoundsInRoot()
    assertTrue(explorer.left < 4.dp)
    assertTrue(explorer.right in 650.dp..670.dp)

    // Snap assist offers Settings for the right half
    compose.onNodeWithTag("snap_assist").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_snap_assist.png")
    compose.onNodeWithTag("snap_assist_SETTINGS").performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("snap_assist").assertCountEquals(0)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_snapped.png")

    // Settings (focused, right half): Win+Left restores it, Win+Up maximizes, Win+Down restores
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SNAP_LEFT) }
    compose.waitForIdle()
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SNAP_UP) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("caption_restore", useUnmergedTree = true).assertCountEquals(1)
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SNAP_DOWN) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("caption_restore", useUnmergedTree = true).assertCountEquals(0)
  }
}

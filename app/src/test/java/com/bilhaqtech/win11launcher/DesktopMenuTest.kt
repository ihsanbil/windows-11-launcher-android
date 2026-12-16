package com.bilhaqtech.win11launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import android.app.AppOpsManager
import android.os.Environment
import android.os.Process
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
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
class DesktopMenuTest {
  @get:Rule val compose = createComposeRule()

  private fun openMenu() {
    compose.onRoot().performMouseInput { rightClick(Offset(800f, 400f)) }
    compose.waitForIdle()
  }

  @Test fun sort_keeps_system_icons_first_and_orders_the_rest() {
    val pc = DesktopFile("this_pc", "This PC", "", isSystem = true, type = DesktopFileType.THIS_PC)
    val big = DesktopFile("a", "zeta.txt", "x".repeat(50), type = DesktopFileType.NOTEPAD, modified = 1)
    val small = DesktopFile("b", "Alpha.txt", "x", type = DesktopFileType.NOTEPAD, modified = 3)
    val app = DesktopFile("c", "Maps", "pkg/act", type = DesktopFileType.APP_SHORTCUT, modified = 2)
    val files = listOf(big, pc, app, small)
    assertEquals(listOf(pc, small, app, big), DesktopArrange.sorted(files, DesktopSort.NAME))
    assertEquals(listOf(pc, small, app, big), DesktopArrange.sorted(files, DesktopSort.SIZE))
    assertEquals(listOf(pc, small, big, app), DesktopArrange.sorted(files, DesktopSort.TYPE))
    assertEquals(listOf(pc, small, app, big), DesktopArrange.sorted(files, DesktopSort.DATE))
  }

  @Test fun menu_has_the_windows_entries_and_view_flyout() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    openMenu()
    listOf("view", "sort", "refresh", "new", "display", "personalize", "terminal", "more").forEach {
      compose.onNodeWithTag("desktop_menu_$it", useUnmergedTree = true).assertIsDisplayed()
    }
    compose.onNodeWithTag("desktop_menu_view", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("view_large", useUnmergedTree = true).assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_desktop_menu_view.png")

    // Show desktop icons off hides every icon, on brings them back
    compose.onNodeWithTag("view_show_icons", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("file_shortcut_this_pc").assertCountEquals(0)
    openMenu()
    compose.onNodeWithTag("desktop_menu_view", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("view_show_icons", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("file_shortcut_this_pc").assertCountEquals(1)
  }

  @Test fun new_text_document_and_terminal_from_the_menu() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    openMenu()
    compose.onNodeWithTag("desktop_menu_new", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_desktop_menu_new.png")
    compose.onNodeWithTag("new_text", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("desktop_menu").assertCountEquals(0)

    openMenu()
    compose.onNodeWithTag("desktop_menu_terminal", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("desktop_menu").assertCountEquals(0)
  }

  @Test fun new_shortcut_opens_the_app_picker() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    openMenu()
    compose.onNodeWithTag("desktop_menu_new", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("new_shortcut", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("shortcut_picker").assertIsDisplayed()
  }

  @Test fun new_folder_is_a_real_folder_that_opens_in_file_explorer() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    shadowOf(context.getSystemService(AppOpsManager::class.java)).setMode(
      "android:manage_external_storage", Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED,
    )
    val desktop = File(Environment.getExternalStorageDirectory(), "Desktop")
    desktop.deleteRecursively()
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    openMenu()
    compose.onNodeWithTag("desktop_menu_new", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("new_folder", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    assertTrue(File(desktop, "New folder").isDirectory)

    val icon = compose.onNode(hasText("New folder") and hasAnyAncestor(hasTestTag("desktop_menu")).not() , useUnmergedTree = true)
    icon.assertIsDisplayed()
    // Double tap opens it in File Explorer, inside that folder
    icon.performClick()
    icon.performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("file_explorer", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test fun show_more_options_offers_the_next_background() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    openMenu()
    compose.onNodeWithTag("desktop_menu_more", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("desktop_menu_next_background", useUnmergedTree = true).assertIsDisplayed().performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("desktop_menu").assertCountEquals(0)
  }
}

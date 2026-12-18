package com.bilhaqtech.win11launcher

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.doubleClick
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.app.AppOpsManager
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class FileExplorerTest {
  @get:Rule val compose = createComposeRule()

  private lateinit var root: File

  /** "All files access" on or off, as Settings would set it. */
  private fun allowAllFiles(on: Boolean) {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    shadowOf(context.getSystemService(AppOpsManager::class.java)).setMode(
      "android:manage_external_storage", Process.myUid(), context.packageName,
      if (on) AppOpsManager.MODE_ALLOWED else AppOpsManager.MODE_ERRORED,
    )
  }

  @Before fun setUp() {
    allowAllFiles(true)
    root = Environment.getExternalStorageDirectory().apply { mkdirs() }
    root.listFiles()?.forEach { it.deleteRecursively() }
    File(root, "Download").mkdirs()
    File(root, "Documents").mkdirs()
    File(root, "Pictures").mkdirs()
    File(root, "Download/report.pdf").writeText("pdf")
    File(root, "Download/notes.txt").writeText("hello")
    File(root, "Download/.hidden").writeText("x")
    File(root, "Download/Archive").mkdirs()
  }

  @After fun tearDown() {
    ExplorerClipboard.files = emptyList()
  }

  @Test fun lists_folders_first_and_hides_dot_files() {
    val names = ExplorerFs.list(File(root, "Download")).map { it.name }
    assertEquals(listOf("Archive", "notes.txt", "report.pdf"), names)
    assertEquals(listOf("notes.txt"), ExplorerFs.list(File(root, "Download"), "NOTE").map { it.name })
  }

  @Test fun new_names_never_overwrite() {
    val dir = File(root, "Download")
    assertEquals("notes (2).txt", ExplorerFs.uniqueName(dir, "notes.txt"))
    assertEquals("New folder", ExplorerFs.createFolder(dir, "New folder")!!.name)
    assertEquals("New folder (2)", ExplorerFs.createFolder(dir, "New folder")!!.name)
  }

  @Test fun rename_rejects_bad_or_taken_names() {
    val notes = File(root, "Download/notes.txt")
    assertNull(ExplorerFs.rename(notes, "a/b.txt"))
    assertNull(ExplorerFs.rename(notes, "report.pdf"))
    val renamed = ExplorerFs.rename(notes, "todo.txt")!!
    assertTrue(renamed.exists())
    assertFalse(notes.exists())
  }

  @Test fun copy_move_and_never_into_itself() {
    val download = File(root, "Download")
    val docs = File(root, "Documents")
    assertEquals(1, ExplorerFs.paste(listOf(File(download, "notes.txt")), docs, move = false))
    assertTrue(File(download, "notes.txt").exists())
    assertEquals("hello", File(docs, "notes.txt").readText())
    // A second copy gets its own name
    assertEquals(1, ExplorerFs.paste(listOf(File(download, "notes.txt")), docs, move = false))
    assertTrue(File(docs, "notes (2).txt").exists())
    // Move
    assertEquals(1, ExplorerFs.paste(listOf(File(download, "report.pdf")), docs, move = true))
    assertFalse(File(download, "report.pdf").exists())
    assertTrue(File(docs, "report.pdf").exists())
    // A folder can't go inside itself
    assertEquals(0, ExplorerFs.paste(listOf(download), File(download, "Archive"), move = true))
    assertTrue(download.exists())
  }

  @Test fun sizes_read_like_windows() {
    assertEquals("512 B", ExplorerFs.formatSize(512))
    assertEquals("2 KB", ExplorerFs.formatSize(1025))
    assertEquals("1.5 MB", ExplorerFs.formatSize(1024L * 1536))
  }

  private fun show(state: ExplorerState) {
    compose.setContent {
      Win11Theme {
        Box(Modifier.fillMaxSize().background(Color(0xFF1C1C1C))) { FileExplorerWindow(state) }
      }
    }
  }

  @Test fun this_pc_page_opens_folders_and_goes_back() {
    val state = ExplorerState()
    show(state)
    compose.onNodeWithTag("explorer_drive").assertIsDisplayed()
    compose.onRoot().captureRoboImage("build/screenshots/explorer_this_pc.png")
    compose.onNodeWithTag("explorer_folder_download").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_item_report.pdf").assertIsDisplayed()
    compose.onNodeWithTag("explorer_status").assertIsDisplayed()
    compose.onRoot().captureRoboImage("build/screenshots/explorer_folder.png")
    compose.onNodeWithTag("explorer_back").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_drive").assertIsDisplayed()
    compose.onNodeWithTag("explorer_forward").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_item_notes.txt").assertIsDisplayed()
  }

  @Test fun double_click_opens_a_folder_and_up_returns() {
    val state = ExplorerState(File(root, "Download"))
    show(state)
    compose.onNodeWithTag("explorer_item_Archive").performTouchInput { doubleClick() }
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_empty").assertIsDisplayed()
    compose.onNodeWithTag("explorer_up").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_item_Archive").assertIsDisplayed()
  }

  @Test fun new_folder_is_named_right_away_and_delete_asks_first() {
    val state = ExplorerState(File(root, "Download"))
    show(state)
    compose.onNodeWithTag("explorer_delete").assertIsNotEnabled()
    compose.onNodeWithTag("explorer_new_folder").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_rename_field").performTextReplacement("Projects")
    compose.onNodeWithTag("explorer_dialog_confirm").performClick()
    compose.waitForIdle()
    assertTrue(File(root, "Download/Projects").isDirectory)
    compose.onNodeWithTag("explorer_item_Projects").assertIsDisplayed()

    // Projects is selected after naming it: delete asks, then removes it from the disk
    compose.onNodeWithTag("explorer_delete").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage("build/screenshots/explorer_delete.png")
    compose.onNodeWithTag("explorer_dialog_confirm").performClick()
    compose.waitForIdle()
    assertFalse(File(root, "Download/Projects").exists())
    compose.onAllNodesWithTag("explorer_item_Projects").assertCountEquals(0)
  }

  @Test fun copy_and_paste_between_folders() {
    val state = ExplorerState(File(root, "Download"))
    show(state)
    compose.onNodeWithTag("explorer_item_notes.txt").performClick()
    // A single click waits out the double-click window before it selects
    compose.mainClock.advanceTimeBy(500)
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_copy").performClick()
    compose.onNodeWithTag("explorer_nav_documents").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_paste").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_item_notes.txt").assertIsDisplayed()
    assertTrue(File(root, "Documents/notes.txt").exists())
  }

  @Test fun ctrl_and_shift_pick_several_items() {
    val state = ExplorerState(File(root, "Download"))
    val items = listOf("a", "b", "c", "d", "e").map { File(root, it) }
    state.click(items[1], items, ctrl = false, shift = false)
    assertEquals(setOf(items[1]), state.selection)
    // Shift: everything from the last click
    state.click(items[3], items, ctrl = false, shift = true)
    assertEquals(items.subList(1, 4).toSet(), state.selection)
    // Shift again keeps the same start
    state.click(items[0], items, ctrl = false, shift = true)
    assertEquals(items.subList(0, 2).toSet(), state.selection)
    // Ctrl adds and removes one at a time
    state.click(items[4], items, ctrl = true, shift = false)
    assertEquals(setOf(items[0], items[1], items[4]), state.selection)
    state.click(items[0], items, ctrl = true, shift = false)
    assertEquals(setOf(items[1], items[4]), state.selection)
    // A plain click starts over
    state.click(items[2], items, ctrl = false, shift = false)
    assertEquals(setOf(items[2]), state.selection)
    state.selectAll(items)
    assertEquals(items.toSet(), state.selection)
  }

  @Test fun tick_boxes_select_several_files_and_delete_them_together() {
    val state = ExplorerState(File(root, "Download"))
    show(state)
    compose.onAllNodesWithTag("explorer_check_report.pdf").assertCountEquals(0)
    compose.onNodeWithTag("explorer_item_notes.txt").performClick()
    compose.mainClock.advanceTimeBy(500)
    compose.waitForIdle()
    // With something selected every item has a tick box
    compose.onNodeWithTag("explorer_check_report.pdf").performClick()
    compose.waitForIdle()
    compose.onNodeWithText("2 items selected").assertIsDisplayed()
    compose.onRoot().captureRoboImage("build/screenshots/explorer_multi_select.png")
    compose.onNodeWithTag("explorer_delete").performClick()
    compose.waitForIdle()
    compose.onNodeWithText("Delete these 2 items permanently?").assertIsDisplayed()
    compose.onNodeWithTag("explorer_dialog_confirm").performClick()
    compose.waitForIdle()
    assertFalse(File(root, "Download/notes.txt").exists())
    assertFalse(File(root, "Download/report.pdf").exists())
    assertTrue(File(root, "Download/Archive").exists())
  }

  @Test fun zip_round_trip_and_unsafe_entries_are_skipped() {
    val download = File(root, "Download")
    val zip = ExplorerFs.compress(listOf(File(download, "notes.txt"), File(download, "Archive")), download)!!
    assertEquals("Download.zip", zip.name)
    val out = ExplorerFs.extract(zip)!!
    assertEquals("Download", out.name)
    assertEquals("hello", File(out, "notes.txt").readText())
    assertTrue(File(out, "Archive").isDirectory)
    // A name that climbs out of the folder is not written
    val evil = File(download, "evil.zip")
    java.util.zip.ZipOutputStream(evil.outputStream()).use { z ->
      z.putNextEntry(java.util.zip.ZipEntry("../escaped.txt")); z.write("x".toByteArray()); z.closeEntry()
      z.putNextEntry(java.util.zip.ZipEntry("ok.txt")); z.write("y".toByteArray()); z.closeEntry()
    }
    val dir = ExplorerFs.extract(evil)!!
    assertFalse(File(download, "escaped.txt").exists())
    assertEquals("y", File(dir, "ok.txt").readText())
    // Not a ZIP at all
    assertEquals(null, ExplorerFs.extract(File(download, "report.pdf")))
  }

  @Test fun extract_all_from_the_menu() {
    val download = File(root, "Download")
    ExplorerFs.compress(listOf(File(download, "notes.txt")), download)!!.renameTo(File(download, "pack.zip"))
    File(download, "notes.txt").delete()
    show(ExplorerState(download))
    compose.onNodeWithTag("explorer_item_pack.zip").performTouchInput { longClick() }
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_open_with").assertIsDisplayed()
    compose.onRoot().captureRoboImage("build/screenshots/explorer_zip_menu.png")
    compose.onNodeWithTag("explorer_extract").performClick()
    compose.waitUntil(5000) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      File(download, "pack/notes.txt").exists() && compose.onAllNodesWithTag("explorer_working").fetchSemanticsNodes().isEmpty() }
    compose.waitUntil(5000) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      compose.onAllNodesWithTag("explorer_item_pack").fetchSemanticsNodes().isNotEmpty() }
    assertEquals("hello", File(download, "pack/notes.txt").readText())
  }

  @Test fun search_filters_the_folder() {
    val state = ExplorerState(File(root, "Download"))
    show(state)
    compose.onNodeWithTag("explorer_search").performTextInput("rep")
    compose.waitForIdle()
    compose.onNodeWithTag("explorer_item_report.pdf").assertIsDisplayed()
    compose.onAllNodesWithTag("explorer_item_notes.txt").assertCountEquals(0)
  }

  @Test fun without_access_it_asks_for_it() {
    allowAllFiles(false)
    show(ExplorerState(File(root, "Download")))
    compose.onNodeWithTag("explorer_allow").assertIsDisplayed()
    compose.onNodeWithText("Allow access to your files").assertIsDisplayed()
  }
}

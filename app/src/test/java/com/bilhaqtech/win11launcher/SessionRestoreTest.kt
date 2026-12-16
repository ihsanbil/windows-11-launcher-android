package com.bilhaqtech.win11launcher

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class SessionRestoreTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun snapshot(windows: List<DesktopStore.SavedWindow>, desktops: List<String>, current: String) =
    DesktopStore.Snapshot(
      desktopFiles = emptyList(), recycleBinFiles = emptyList(), wallpaperTheme = WallpaperTheme.BLOOM_DARK,
      iconSize = IconSize.MEDIUM, nightLightEnabled = false, language = AppLanguage.ENGLISH,
      windows = windows, desktops = desktops, currentDesktop = current,
    )

  @Test fun windows_and_unsaved_text_come_back() {
    DesktopStore(context).save(
      snapshot(
        listOf(
          DesktopStore.SavedWindow(
            OpenWindow("n1", "Draft.txt", WindowType.NOTEPAD, xDp = 200.dp, yDp = 120.dp, draftContent = "belum disimpan", desktopId = "d2")
          ),
          DesktopStore.SavedWindow(OpenWindow(WindowType.THIS_PC.name, "This PC", WindowType.THIS_PC)),
        ),
        desktops = listOf(FIRST_DESKTOP, "d2"),
        current = "d2",
      )
    )
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.waitForIdle()

    // Desktop 2 was the current one: the Notepad draft is there, File Explorer stays on desktop 1
    compose.onNodeWithTag("notepad_text", useUnmergedTree = true).assertTextContains("belum disimpan")
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(0)
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.PREVIOUS_DESKTOP) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("file_explorer", useUnmergedTree = true).assertCountEquals(1)
  }

  @Test fun private_browser_windows_are_not_restored() {
    DesktopStore(context).save(
      snapshot(
        listOf(
          DesktopStore.SavedWindow(OpenWindow("BROWSER_x", "Portal", WindowType.BROWSER), profileId = "no_such_profile")
        ),
        desktops = listOf(FIRST_DESKTOP),
        current = FIRST_DESKTOP,
      )
    )
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.waitForIdle()
    compose.onAllNodesWithTag("caption_close", useUnmergedTree = true).assertCountEquals(0)
  }

  @Test fun portal_window_comes_back_with_its_tabs() {
    DesktopStore(context).save(
      snapshot(
        listOf(
          DesktopStore.SavedWindow(
            OpenWindow(MAIN_BROWSER, "Portal", WindowType.BROWSER), profileId = "default",
            tabs = listOf("https://example.com/", "https://example.org/"), pinnedTabs = 1, activeTab = 1,
          )
        ),
        desktops = listOf(FIRST_DESKTOP),
        current = FIRST_DESKTOP,
      )
    )
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.waitForIdle()
    compose.onAllNodesWithTag("caption_close", useUnmergedTree = true).assertCountEquals(1)
    compose.onAllNodesWithTag("profile_picker", useUnmergedTree = true).assertCountEquals(0)
  }
}

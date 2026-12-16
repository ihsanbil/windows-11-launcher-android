package com.bilhaqtech.win11launcher.browser

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.Windows11SimulatorApp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class BrowserTest {

  @get:Rule val compose = createComposeRule()

  private fun openBrowser() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
  }

  @Test
  fun new_tab_page_and_navigation() {
    openBrowser()
    compose.onNodeWithTag("ntp_search").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_new_tab.png")

    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()
    compose.onNodeWithTag("browser_page").assertExists()
    compose.onAllNodesWithTag("ntp_search").assertCountEquals(0)
  }

  @Test
  fun tabs_open_and_close() {
    openBrowser()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.onNodeWithTag("browser_new_tab").performClick()
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(3)
    compose.onAllNodesWithTag("browser_tab_close")[0].performClick()
    compose.onAllNodesWithTag("browser_tab").assertCountEquals(2)
  }

  @Test
  fun menu_lists_developer_tools() {
    openBrowser()
    compose.onNodeWithTag("browser_menu").performClick()
    compose.onNodeWithText("Inspect").assertExists()
    compose.onNodeWithText("View page source").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_menu.png")
  }

  @Test
  fun extensions_panel() {
    openBrowser()
    compose.onNodeWithTag("browser_extensions").performClick()
    compose.onNodeWithTag("browser_panel", useUnmergedTree = true).assertExists()
    compose.onNodeWithText("Ad blocker").assertIsDisplayed()
    compose.onNodeWithTag("ext_ad_blocker").assertExists()
    compose.onNodeWithTag("ext_dark_mode").performClick()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_extensions.png")
    val saved = BrowserStore(ApplicationProvider.getApplicationContext()).loadSettings()
    assertTrue(BuiltInExtension.DARK_MODE in saved.enabledExtensions)
  }

  @Test
  fun profile_panel_and_backup() {
    openBrowser()
    compose.onNodeWithTag("browser_profile").performClick()
    compose.onNodeWithTag("profile_name").performTextInput("Ihsan")
    compose.onNodeWithTag("profile_save").performClick()
    compose.waitForIdle()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_profile.png")
    val store = BrowserStore(ApplicationProvider.getApplicationContext())
    assertEquals("Ihsan", store.loadProfile().name)

    // A backup restores into a fresh profile; foreign JSON is refused
    store.saveBookmarks(listOf(Bookmark("Wiki", "https://www.wikipedia.org")))
    val backup = store.exportAll()
    store.saveBookmarks(emptyList())
    store.saveProfile(BrowserProfile())
    assertFalse(store.importAll("{\"hello\": 1}"))
    assertTrue(store.importAll(backup))
    assertEquals("Ihsan", store.loadProfile().name)
    assertEquals("Wiki", store.loadBookmarks().single().title)
  }

  @Test
  fun store_round_trip() {
    val store = BrowserStore(ApplicationProvider.getApplicationContext<Context>())
    store.saveBookmarks(listOf(Bookmark("Wiki", "https://www.wikipedia.org")))
    store.saveHistory(listOf(HistoryEntry("A", "https://a.com", 1L)))
    val script = UserScript.parse("// ==UserScript==\n// @name Demo\n// @match https://*.example.com/*\n// ==/UserScript==\nconsole.log(1)", "https://x/demo.user.js", "id1")!!
    store.saveScripts(listOf(script.copy(enabled = false)))
    store.saveSettings(BrowserSettings(SearchEngine.DUCKDUCKGO, desktopMode = true, enabledExtensions = emptySet()))

    assertEquals("Wiki", store.loadBookmarks().single().title)
    assertEquals("https://a.com", store.loadHistory().single().url)
    val loaded = store.loadScripts().single()
    assertEquals("Demo", loaded.name)
    assertFalse(loaded.enabled)
    val settings = store.loadSettings()
    assertEquals(SearchEngine.DUCKDUCKGO, settings.searchEngine)
    assertTrue(settings.desktopMode)
    assertTrue(settings.enabledExtensions.isEmpty())
  }

  @Test
  fun ad_hosts_and_userscript_wrapping() {
    assertTrue(BrowserScripts.isAdHost("securepubads.g.doubleclick.net"))
    assertTrue(BrowserScripts.isAdHost("cdn.taboola.com"))
    assertFalse(BrowserScripts.isAdHost("www.youtube.com"))
    assertFalse(BrowserScripts.isAdHost("notdoubleclick.net"))
    val script = UserScript.parse("// ==UserScript==\n// @name Demo\n// ==/UserScript==\nalert(GM_getValue('x', 1))", null, "my-id")!!
    val js = BrowserScripts.wrapUserScript(script)
    assertTrue(js.contains("window.__w11us_my_id"))
    assertTrue(js.contains("alert(GM_getValue('x', 1))"))
    assertTrue(BrowserScripts.desktopUserAgent("Mozilla/5.0 (Linux; Android 13) Chrome/120.0.1 Mobile Safari/537.36").contains("Windows NT 10.0"))
  }
}

package com.bilhaqtech.win11launcher.browser

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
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
import org.json.JSONObject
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
@Config(qualifiers = "w1333dp-h800dp-land-hdpi", sdk = [36])
class PortalReadingTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Test fun reading_mode_parses_what_the_page_script_returns() {
    val page = JSONObject()
      .put("title", "Kopi Nusantara")
      .put("blocks", org.json.JSONArray()
        .put(JSONObject().put("k", "h").put("t", "Sejarah"))
        .put(JSONObject().put("k", "p").put("t", "Kopi masuk ke Jawa pada abad ke-17."))
        .put(JSONObject().put("k", "li").put("t", "Arabika"))
        .put(JSONObject().put("k", "q").put("t", "  "))
      ).toString()
    // evaluateJavascript hands the JSON back as a quoted JSON string
    val article = ReadableArticle.parse(JSONObject.quote(page))!!
    assertEquals("Kopi Nusantara", article.title)
    assertEquals(
      listOf(ReadableArticle.Kind.HEADING, ReadableArticle.Kind.PARAGRAPH, ReadableArticle.Kind.ITEM),
      article.blocks.map { it.kind },
    )
    assertNull(ReadableArticle.parse("null"))
    assertNull(ReadableArticle.parse("\"not json\""))
  }

  @Test fun accessibility_settings_reach_the_pages() {
    val session = BrowserSession(context)
    val tab = session.activeTab!!
    session.navigate(tab, "example.com")
    val wv = session.webViewFor(tab, context)
    session.setDefaultZoom(150)
    assertEquals(150, tab.zoom)
    assertEquals(150, wv.settings.textZoom)
    assertEquals(150, session.newTab().zoom)
    session.setMinFontSize(18)
    assertEquals(18, wv.settings.minimumFontSize)
    session.setFocusHighlight(true)
    val saved = BrowserStore(context).loadSettings()
    assertEquals(150, saved.defaultZoom)
    assertEquals(18, saved.minFontSize)
    assertTrue(saved.focusHighlight)
    session.closeAll()
  }

  @Test fun accessibility_panel_and_reading_mode_open_from_the_menu() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("ntp_search").performTextInput("example.com")
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()
    compose.onNodeWithTag("browser_menu", useUnmergedTree = true).performClick()
    compose.onNodeWithText("Accessibility").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("a11y_panel", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("a11y_zoom_125", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("a11y_focus", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("a11y_focus", useUnmergedTree = true).assertIsOn()
    assertEquals(125, BrowserStore(context).loadSettings().defaultZoom)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_accessibility.png")

    compose.onNodeWithTag("a11y_reading", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("reading_panel", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("reading_play", useUnmergedTree = true).assertIsDisplayed()
  }
}

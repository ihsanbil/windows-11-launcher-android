package com.bilhaqtech.win11launcher.browser

import android.content.Context
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.Windows11SimulatorApp
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class PortalPagesTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  private fun openBrowserAt(address: String) {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("ntp_search").performTextInput(address)
    compose.onNodeWithTag("ntp_search").performImeAction()
    compose.waitForIdle()
  }

  // ---- Signal Catch ----

  @Test fun game_scores_signals_loses_lives_to_static_and_ends() {
    val game = SignalGame(400f, 300f)
    game.start()
    fun dropOnPlayer(kind: SignalGame.Kind) {
      game.drops.clear()
      game.drops += SignalGame.Drop(kind, game.playerX, game.playerY - 20f, 200f)
      game.step(0.1f)
    }
    dropOnPlayer(SignalGame.Kind.SIGNAL)
    assertEquals(1, game.score)
    dropOnPlayer(SignalGame.Kind.STATIC)
    assertEquals(2, game.lives)
    dropOnPlayer(SignalGame.Kind.BOOST)
    assertEquals(3, game.lives)
    repeat(3) { dropOnPlayer(SignalGame.Kind.STATIC) }
    assertEquals(SignalGame.State.OVER, game.state)
    // Nothing moves once the round is over
    val before = game.drops.size
    game.step(1f)
    assertEquals(before, game.drops.size)
  }

  @Test fun game_router_follows_input_and_stays_on_screen() {
    val game = SignalGame(400f, 300f)
    game.start()
    game.direction = 1
    repeat(60) { game.step(0.05f) }
    assertEquals(400f - SignalGame.PLAYER_WIDTH / 2, game.playerX, 0.01f)
    game.direction = 0
    game.target = 100f
    repeat(60) { game.step(0.05f) }
    assertEquals(100f, game.playerX, 0.01f)
    // Drops keep coming and fall off the bottom when missed
    assertTrue(game.drops.all { it.y < 300f + SignalGame.DROP_RADIUS * 2 })
  }

  // ---- Load errors ----

  @Test fun only_network_failures_get_the_offline_page() {
    assertEquals(LoadError.NO_INTERNET, LoadError.from(WebViewClient.ERROR_HOST_LOOKUP, "net::ERR_NAME_NOT_RESOLVED", online = false))
    assertEquals(LoadError.NO_INTERNET, LoadError.from(-1, "net::ERR_INTERNET_DISCONNECTED", online = true))
    assertEquals(LoadError.UNREACHABLE, LoadError.from(WebViewClient.ERROR_HOST_LOOKUP, "net::ERR_NAME_NOT_RESOLVED", online = true))
    assertNull(LoadError.from(WebViewClient.ERROR_UNSUPPORTED_SCHEME, "", online = false))
    assertNull(LoadError.from(-1, "net::ERR_ABORTED", online = true))
  }

  @Test fun offline_page_offers_retry_and_the_game() {
    val session = BrowserSession(context)
    val tab = session.activeTab!!
    session.navigate(tab, "example.com")
    tab.loadError = LoadError.NO_INTERNET
    compose.setContent { Win11Theme { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) { BrowserContent(session, EnglishBrowserStrings) } } }
    compose.waitForIdle()
    compose.onNodeWithTag("portal_load_error").assertIsDisplayed()
    compose.onNodeWithTag("offline_retry").assertIsDisplayed()
    compose.onNodeWithTag("signal_game").assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_offline.png")
    session.closeAll()
  }

  // ---- Experiments ----

  @Test fun experiments_change_the_page_engine_and_are_saved() {
    val session = BrowserSession(context)
    val tab = session.activeTab!!
    session.navigate(tab, "example.com")
    val wv = session.webViewFor(tab, context)
    assertFalse(wv.settings.blockNetworkImage)
    session.setExperiment(Experiment.BLOCK_IMAGES, true)
    assertTrue(wv.settings.blockNetworkImage)
    session.setExperiment(Experiment.AUTOPLAY_NEEDS_GESTURE, true)
    assertTrue(wv.settings.mediaPlaybackRequiresUserGesture)
    assertEquals(mapOf("block-images" to true, "autoplay-needs-gesture" to true), BrowserStore(context).loadSettings().experiments)
    session.resetExperiments()
    assertFalse(wv.settings.blockNetworkImage)
    assertTrue(session.experiment(Experiment.OFFLINE_AUTO_RELOAD))
    session.closeAll()
  }

  @Test fun flags_page_opens_from_the_address_bar() {
    openBrowserAt("portal://flags")
    compose.onNodeWithTag("portal_flags", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("flag_block-images", useUnmergedTree = true).performScrollTo().performClick()
    compose.onNodeWithTag("flag_block-images_enabled", useUnmergedTree = true).performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("flags_reload", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(true, BrowserStore(context).loadSettings().experiments["block-images"])
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_flags.png")
  }

  @Test fun game_page_opens_from_the_address_bar() {
    openBrowserAt("portal://game")
    compose.onNodeWithTag("portal_game_page", useUnmergedTree = true).assertIsDisplayed()
    compose.onNodeWithTag("signal_game", useUnmergedTree = true).assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_game.png")
  }

  // ---- Google apps ----

  @Test fun google_apps_menu_opens_an_app() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_browser").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("google_apps").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("google_app_Gmail").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/browser_google_apps.png")
    compose.onNodeWithTag("google_app_Drive").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("browser_page").assertExists()
  }
}

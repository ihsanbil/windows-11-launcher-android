package com.bilhaqtech.win11launcher

import android.content.Context
import android.view.WindowManager
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class NightLightTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @After fun off() {
    NightLight.apply(context, false, NightLight.DEFAULT_STRENGTH)
    ShadowLooper.idleMainLooper()
  }

  private fun overlays(): List<android.view.View> =
    org.robolectric.shadow.api.Shadow.extract<org.robolectric.shadows.ShadowWindowManagerImpl>(context.getSystemService(WindowManager::class.java)).views.filter {
      (it.layoutParams as? WindowManager.LayoutParams)?.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    }

  @Test fun strength_maps_to_a_gentle_to_strong_tint() {
    assertEquals(0.10f, NightLight.tintAlpha(0f), 0.001f)
    assertEquals(0.50f, NightLight.tintAlpha(1f), 0.001f)
    assertTrue(NightLight.tintAlpha(0.5f) > NightLight.tintAlpha(0.2f))
    NightLight.saveStrength(context, 0.8f)
    assertEquals(0.8f, NightLight.savedStrength(context), 0.001f)
  }

  @Test fun covers_every_app_once_overlays_are_allowed() {
    ShadowSettings.setCanDrawOverlays(true)
    NightLight.apply(context, true, 0.5f)
    ShadowLooper.idleMainLooper()
    assertTrue(NightLight.systemWide.value)
    val layer = overlays().single()
    val params = layer.layoutParams as WindowManager.LayoutParams
    assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
    // Never in the way of a touch, and see-through enough for Android to pass touches on
    assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
    assertTrue(params.alpha <= 0.8f)

    NightLight.apply(context, false, 0.5f)
    ShadowLooper.idleMainLooper()
    assertFalse(NightLight.systemWide.value)
    assertTrue(overlays().isEmpty())
  }

  @Test fun without_overlay_access_the_desktop_tints_itself_and_says_so() {
    ShadowSettings.setCanDrawOverlays(false)
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_start_button").performClick()
    compose.onNodeWithText("Settings").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("settings_display").performClick()
    compose.onNodeWithTag("night_light_switch", useUnmergedTree = true).performScrollTo().assertIsOff().performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("night_light_switch", useUnmergedTree = true).assertIsOn()
    compose.onNodeWithText("Desktop only", useUnmergedTree = true).performScrollTo()
    assertFalse(NightLight.systemWide.value)
  }
}

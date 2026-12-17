package com.bilhaqtech.win11launcher

import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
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
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class SetupWizardTest {
  @get:Rule val compose = createComposeRule()
  private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

  @Test fun every_step_has_a_tutorial_and_a_way_to_turn_it_on() {
    SetupStep.entries.forEach { step ->
      listOf(true, false).forEach { id ->
        val t = setupText(step, id)
        assertTrue(t.title.isNotBlank() && t.why.isNotBlank() && t.steps.isNotEmpty())
      }
      if (step != SetupStep.SHIZUKU) assertTrue(step.grantCommand(context)!!.isNotBlank())
    }
    assertEquals("appops set ${context.packageName} GET_USAGE_STATS allow", SetupStep.USAGE.grantCommand(context))
    assertTrue(SetupStep.ACCESSIBILITY.grantCommand(context)!!.contains("WinPowerService"))
    assertFalse(SetupStep.SHIZUKU.done(context))
  }

  @Test fun the_desktop_waits_until_every_step_is_on() {
    var finished = 0
    var skipped = 0
    compose.setContent {
      Win11Theme {
        CompositionLocalProvider(LocalStrings provides IndonesianStrings) {
          androidx.compose.foundation.layout.Box(Modifier.background(Color(0xFF1B2030))) {
            SetupWizard(onFinish = { finished++ }, onSkip = { skipped++ })
          }
        }
      }
    }
    compose.onNodeWithTag("setup_step_shizuku").assertExists()
    compose.onNodeWithTag("setup_step_shizuku").performClick()
    compose.waitForIdle()
    compose.onNodeWithText("Di Shizuku ketuk Mulai", substring = true).assertExists()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_setup_wizard.png")
    // Not everything is on: starting is refused
    compose.onNodeWithTag("setup_finish").performClick()
    compose.waitForIdle()
    assertEquals(0, finished)
    compose.onNodeWithTag("setup_skip").performClick()
    assertEquals(1, skipped)
  }
}

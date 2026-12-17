package com.bilhaqtech.win11launcher

import android.content.Context
import android.media.AudioManager
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class AutomationTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()

  @Before fun clear() {
    Automation.save(context, emptyList())
    Automation.nightLightApplied()
  }

  private fun at(hour: Int, minute: Int, day: Int = 17) =
    Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, day, hour, minute, 0) }.time

  @Test fun rules_survive_save_and_reload() {
    val rules = listOf(
      AutomationRule(
        trigger = TriggerKind.TIME, triggerValue = "22:00",
        actions = listOf(RuleAction(ActionKind.NIGHT_LIGHT, "on"), RuleAction(ActionKind.OPEN_URL, "https://example.com")),
      ),
      AutomationRule(trigger = TriggerKind.CHARGER_ON, actions = listOf(RuleAction(ActionKind.VOLUME, "30")), enabled = false),
    )
    assertEquals(rules, Automation.parse(Automation.toJson(rules)))
    Automation.save(context, rules)
    Automation.load(context)
    assertEquals(rules, Automation.rules.value)
  }

  @Test fun a_time_rule_runs_once_a_day_at_its_minute() {
    Automation.save(context, listOf(
      AutomationRule(trigger = TriggerKind.TIME, triggerValue = "22:00", actions = listOf(RuleAction(ActionKind.NIGHT_LIGHT, "on")))
    ))
    Automation.onMinute(context, at(21, 59))
    assertNull(Automation.nightLight.value)
    Automation.onMinute(context, at(22, 0))
    assertEquals(true, Automation.nightLight.value)
    Automation.nightLightApplied()
    Automation.onMinute(context, at(22, 0)) // same day again: nothing
    assertNull(Automation.nightLight.value)
    Automation.onMinute(context, at(22, 0, day = 18))
    assertEquals(true, Automation.nightLight.value)
  }

  @Test fun battery_rule_fires_when_crossing_down_and_sets_volume() {
    Automation.save(context, listOf(
      AutomationRule(trigger = TriggerKind.BATTERY_BELOW, triggerValue = "20", actions = listOf(RuleAction(ActionKind.VOLUME, "0")))
    ))
    val audio = context.getSystemService(AudioManager::class.java)
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, 10, 0)
    Automation.onBattery(context, 25)
    Automation.onBattery(context, 21)
    assertEquals(10, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    Automation.onBattery(context, 19)
    assertEquals(0, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
  }

  @Test fun rules_are_made_in_settings_and_switch_night_light() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.SETTINGS) }
    compose.onNodeWithTag("settings_nav_apps").performClick()
    compose.onNodeWithTag("settings_automation").performClick()
    compose.onNodeWithTag("automation_add", useUnmergedTree = true).performScrollTo().performClick()
    compose.onNodeWithTag("trigger_CHARGER_ON").performClick()
    compose.onNodeWithTag("action_NIGHT_LIGHT").performClick()
    compose.onNodeWithTag("action_on").performClick()
    compose.onNodeWithTag("rule_save").performClick()
    compose.onAllNodesWithTag("rule_0", useUnmergedTree = true).assertCountEquals(1)
    assertEquals(TriggerKind.CHARGER_ON, Automation.rules.value.single().trigger)

    compose.runOnIdle { Automation.fire(context, TriggerKind.CHARGER_ON) }
    compose.waitForIdle()
    compose.onNodeWithTag("settings_nav_system").performClick()
    compose.onNodeWithTag("settings_display").performClick()
    compose.onNodeWithTag("night_light_switch", useUnmergedTree = true).performScrollTo().assertIsOn()
    assertNull(Automation.nightLight.value)
  }
}

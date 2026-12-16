package com.bilhaqtech.win11launcher

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.Calendar
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class CalendarPanelTest {
  @get:Rule val compose = createComposeRule()

  @Test fun month_grid_starts_on_the_first_weekday_and_fills_six_weeks() {
    // December 2026 starts on a Tuesday
    val sunday = MonthGrid.days(2026, Calendar.DECEMBER, Calendar.SUNDAY)
    assertEquals(42, sunday.size)
    assertEquals(CalendarDay(2026, Calendar.NOVEMBER, 29, inMonth = false), sunday[0])
    assertEquals(CalendarDay(2026, Calendar.DECEMBER, 1, inMonth = true), sunday[2])
    assertEquals(31, sunday.count { it.inMonth })
    assertEquals(CalendarDay(2027, Calendar.JANUARY, 9, inMonth = false), sunday.last())
    val monday = MonthGrid.days(2026, Calendar.DECEMBER, Calendar.MONDAY)
    assertEquals(CalendarDay(2026, Calendar.DECEMBER, 1, inMonth = true), monday[1])
    assertEquals(listOf("Su", "Mo", "Tu"), MonthGrid.weekdays(Locale.ENGLISH, Calendar.SUNDAY).take(3))
    assertEquals("Mo", MonthGrid.weekdays(Locale.ENGLISH, Calendar.MONDAY).first())
  }

  @Test fun clock_opens_notifications_and_calendar_tray_opens_quick_settings() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_clock").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("calendar_panel").assertIsDisplayed()
    compose.onNodeWithTag("calendar_today", useUnmergedTree = true).assertIsDisplayed()
    compose.onAllNodesWithTag("brightness_slider").assertCountEquals(0)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_calendar.png")

    // Paging changes the month, tapping the month title comes back to today
    val month = Calendar.getInstance()
    compose.onNodeWithTag("calendar_next", useUnmergedTree = true).performClick()
    compose.onAllNodesWithTag("calendar_today", useUnmergedTree = true).assertCountEquals(0)
    compose.onNodeWithTag("calendar_month", useUnmergedTree = true).performClick()
    compose.onNodeWithTag("calendar_today")
      .assertTextContains(month.get(Calendar.DAY_OF_MONTH).toString())

    compose.onNodeWithTag("taskbar_tray").performClick()
    compose.waitForIdle()
    compose.onAllNodesWithTag("calendar_panel").assertCountEquals(0)
    compose.onNodeWithTag("brightness_slider", useUnmergedTree = true).assertExists()
  }
}

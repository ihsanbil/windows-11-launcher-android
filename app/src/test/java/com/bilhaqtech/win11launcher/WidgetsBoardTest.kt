package com.bilhaqtech.win11launcher

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.bilhaqtech.win11launcher.ui.theme.Win11Theme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1333dp-h800dp-land-hdpi")
class WidgetsBoardTest {
  @get:Rule val compose = createComposeRule()

  @Test fun win_w_and_taskbar_open_the_board() {
    compose.setContent { Win11Theme { Windows11SimulatorApp() } }
    compose.onNodeWithTag("taskbar_widgets").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("widgets_board").assertIsDisplayed()
    compose.onNodeWithTag("widgets_add_empty").assertIsDisplayed()
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/megapad11_widgets_empty.png")
    compose.runOnIdle { Shortcuts.events.tryEmit(DesktopShortcut.WIDGETS) }
    compose.waitForIdle()
    compose.onAllNodesWithTag("widgets_board").assertCountEquals(0)
  }

  @Test fun picking_a_widget_adds_it_to_the_board() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val manager = shadowOf(AppWidgetManager.getInstance(context))
    val info = AppWidgetProviderInfo().apply {
      provider = ComponentName(context.packageName, "com.example.ClockWidget")
      minHeight = 200
    }
    manager.addInstalledProvider(info)
    manager.setAllowedToBindAppWidgets(true)

    compose.setContent { Win11Theme { WidgetsBoard(onClose = {}, maxHeight = 700.dp) } }
    compose.onNodeWithTag("widgets_add").performClick()
    compose.waitForIdle()
    compose.onNodeWithTag("widget_picker").assertIsDisplayed()
    compose.onNodeWithTag("widget_provider_com.example.ClockWidget").performClick()
    compose.waitForIdle()
    val ids = WidgetBoard.load(context)
    assertEquals(1, ids.size)
    compose.onRoot().captureRoboImage(filePath = "build/screenshots/widgets_added.png")
    compose.onNodeWithTag("widget_${ids[0]}").assertIsDisplayed()

    compose.onNodeWithTag("widget_more_${ids[0]}").performClick()
    compose.onNodeWithTag("widget_remove_${ids[0]}").performClick()
    compose.waitForIdle()
    assertEquals(emptyList<Int>(), WidgetBoard.load(context))
  }
}

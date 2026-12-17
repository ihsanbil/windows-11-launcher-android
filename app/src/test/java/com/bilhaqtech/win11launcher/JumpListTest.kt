package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.net.Uri
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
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
class JumpListTest {
  @get:Rule val compose = createComposeRule()
  private val context = ApplicationProvider.getApplicationContext<Context>()
  private val launcherApps = shadowOf(context.getSystemService(LauncherApps::class.java))

  private fun shortcut(id: String, label: String, rank: Int) =
    ShortcutInfo.Builder(context, id)
      .setShortLabel(label)
      .setRank(rank)
      .setIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/$id")))
      .build()

  @Test fun nothing_without_launcher_permission() {
    launcherApps.setHasShortcutHostPermission(false)
    launcherApps.addDynamicShortcut(shortcut("new_tab", "New tab", 0))
    assertEquals(emptyList<JumpTask>(), runBlocking { JumpList.load(context, context.packageName) })
  }

  // Robolectric cannot start shortcuts, so tapping one only checks that the menu closes
  @Test fun shortcuts_show_in_order() {
    launcherApps.setHasShortcutHostPermission(true)
    launcherApps.addDynamicShortcut(shortcut("compose", "Compose", 1))
    launcherApps.addDynamicShortcut(shortcut("inbox", "Inbox", 0))
    val tasks = runBlocking { JumpList.load(context, context.packageName) }
    assertEquals(listOf("Inbox", "Compose"), tasks.map { it.label })

    compose.setContent {
      var open by remember { mutableStateOf(true) }
      DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        JumpListEntries(context.packageName) { open = false }
      }
    }
    compose.waitUntil(5_000) { compose.onAllNodesWithTag("jump_inbox").fetchSemanticsNodes().isNotEmpty() }
    compose.onNodeWithTag("jump_compose").performClick()
    compose.onAllNodesWithTag("jump_inbox").assertCountEquals(0)
  }
}

package com.bilhaqtech.win11launcher

import android.content.Context
import android.graphics.Rect
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppTasksTest {
  @Test fun snapping_fills_half_or_all_of_the_space_above_the_taskbar() {
    assertEquals(Rect(0, 0, 960, 1128), snapBounds(SnapTarget.LEFT, 1920, 1200, 72))
    assertEquals(Rect(960, 0, 1920, 1128), snapBounds(SnapTarget.RIGHT, 1920, 1200, 72))
    assertEquals(Rect(0, 0, 1920, 1128), snapBounds(SnapTarget.MAXIMIZE, 1920, 1200, 72))
  }

  @Test fun dropping_a_title_bar_on_an_edge_picks_the_snap() {
    assertEquals(SnapTarget.LEFT, snapTargetForDrop(10f, 500f, 1920, 36f))
    assertEquals(SnapTarget.RIGHT, snapTargetForDrop(1900f, 500f, 1920, 36f))
    assertEquals(SnapTarget.MAXIMIZE, snapTargetForDrop(900f, 5f, 1920, 36f))
    assertNull(snapTargetForDrop(900f, 500f, 1920, 36f))
  }

  @Test fun task_ids_come_from_the_activity_records() {
    val dumpsys = """
      * Task{8b4f2a1 #57 type=standard A=10156:com.android.chrome U=0 visible=true mode=freeform}
        * Hist  #0: ActivityRecord{a3f12 u0 com.android.chrome/org.chromium.chrome.browser.ChromeTabbedActivity t57}
        * Hist  #0: ActivityRecord{bb001 u0 com.whatsapp/.HomeActivity t61}
        * Hist  #1: ActivityRecord{cc002 u0 com.android.chrome/.Other t70}
    """.trimIndent()
    assertEquals(mapOf("com.android.chrome" to 57, "com.whatsapp" to 61), parseTaskIds(dumpsys))
  }

  @Test fun windows_reopen_where_they_were_if_they_still_fit() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    WindowBoundsStore.remember(context, "com.example", Rect(100, 50, 900, 700))
    assertEquals(Rect(100, 50, 900, 700), WindowBoundsStore.recall(context, "com.example", 1920, 1200))
    // The screen turned to portrait: the old place no longer fits, so the app cascades instead
    assertNull(WindowBoundsStore.recall(context, "com.example", 800, 1280))
    assertNull(WindowBoundsStore.recall(context, "com.unknown", 1920, 1200))
  }
}
